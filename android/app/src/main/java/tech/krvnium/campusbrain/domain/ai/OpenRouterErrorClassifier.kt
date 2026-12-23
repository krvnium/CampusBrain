package tech.krvnium.campusbrain.domain.ai

import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.ZonedDateTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object OpenRouterErrorClassifier {
    const val DAILY_LIMIT_MESSAGE = "Daily limit reached on OpenRouter free tier. Wait until reset or switch to a personal/paid key in Settings."
    const val UPSTREAM_BUSY_MESSAGE = "Model is temporarily busy upstream. Switch models or tap Retry manually."

    fun classify(
        statusCode: Int,
        body: String,
        headers: Map<String, String>,
        nowEpochMillis: Long,
    ): AiError? {
        if (statusCode in 200..299) return null
        val normalizedBody = body.lowercase()
        val resetEpochMillis = header(headers, "X-RateLimit-Reset")?.let(::parseResetEpochMillis)
        val remaining = header(headers, "X-RateLimit-Remaining")
        val retryAfterSeconds = header(headers, "Retry-After")?.let { parseRetryAfterSeconds(it, nowEpochMillis) }

        if (statusCode == 429) {
            val mentionsDailyLimit = listOf("per-day", "daily", "free-models-per-day").any(normalizedBody::contains)
            val resetWindowMillis = resetEpochMillis?.minus(nowEpochMillis)
            if (mentionsDailyLimit || (remaining == "0" && resetWindowMillis != null && resetWindowMillis > TWO_MINUTES_MILLIS)) {
                return AiError.DailyLimitReached(resetEpochMillis, DAILY_LIMIT_MESSAGE)
            }

            val mentionsMinuteLimit = listOf("per-min", "free-models-per-min").any(normalizedBody::contains)
            if (mentionsMinuteLimit || (retryAfterSeconds != null && retryAfterSeconds <= TWO_MINUTES_SECONDS)) {
                return AiError.MinuteRateLimited(
                    retryAfterSeconds = retryAfterSeconds,
                    message = "OpenRouter rate limit reached. Wait briefly before trying again.",
                )
            }

            return AiError.UpstreamBusy(UPSTREAM_BUSY_MESSAGE)
        }

        if (statusCode == 402) return AiError.CreditsExhausted(providerMessage(body, statusCode, "OpenRouter credits are exhausted."))
        if (statusCode == 401 || statusCode == 403) {
            return AiError.InvalidApiKey(providerMessage(body, statusCode, "OpenRouter rejected the API key."))
        }
        return AiError.UnknownError(providerMessage(body, statusCode, "OpenRouter request failed (HTTP $statusCode)."))
    }

    private fun header(headers: Map<String, String>, name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.trim()?.takeIf(String::isNotEmpty)

    private fun parseResetEpochMillis(value: String): Long? {
        value.toDoubleOrNull()?.let { numeric ->
            if (!numeric.isFinite() || numeric <= 0.0) return null
            return if (numeric >= MILLIS_EPOCH_THRESHOLD) numeric.toLong() else (numeric * 1_000.0).toLong()
        }
        return runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()
            ?: try {
                ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
            } catch (_: DateTimeParseException) {
                null
            }
    }

    private fun parseRetryAfterSeconds(value: String, nowEpochMillis: Long): Int? {
        value.toLongOrNull()?.let { return it.coerceAtLeast(0).coerceAtMost(Int.MAX_VALUE.toLong()).toInt() }
        val retryAt = runCatching { ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }
            .getOrNull() ?: return null
        return ((retryAt - nowEpochMillis).coerceAtLeast(0L) / 1_000L)
            .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    private fun providerMessage(body: String, statusCode: Int, fallback: String): String {
        val extracted = runCatching {
            Json.parseToJsonElement(body).jsonObject["error"]
                ?.let { error ->
                    runCatching { error.jsonObject["message"]?.jsonPrimitive?.content }.getOrNull()
                        ?: runCatching { error.jsonPrimitive.content }.getOrNull()
                }
        }.getOrNull()
        val concise = (extracted ?: body).trim().takeIf(String::isNotEmpty)
            ?.replace(Regex("\\s+"), " ")
            ?.take(MAX_PROVIDER_MESSAGE_LENGTH)
        return concise ?: fallback.ifBlank { "OpenRouter request failed (HTTP $statusCode)." }
    }

    private const val TWO_MINUTES_SECONDS = 120
    private const val TWO_MINUTES_MILLIS = TWO_MINUTES_SECONDS * 1_000L
    private const val MILLIS_EPOCH_THRESHOLD = 100_000_000_000.0
    private const val MAX_PROVIDER_MESSAGE_LENGTH = 200
}
