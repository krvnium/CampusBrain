package tech.krvnium.campusbrain.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenRouterErrorClassifierTest {
    @Test
    fun dailyFreeTierLimitIncludesParsedResetTime() {
        val resetEpochSeconds = 2_000_000_000L
        val result = OpenRouterErrorClassifier.classify(
            statusCode = 429,
            body = "free-models-per-day limit reached",
            headers = mapOf("X-RateLimit-Reset" to resetEpochSeconds.toString()),
            nowEpochMillis = 1_999_000_000_000L,
        )

        assertTrue(result is AiError.DailyLimitReached)
        assertEquals(resetEpochSeconds * 1_000L, (result as AiError.DailyLimitReached).resetEpochMillis)
    }

    @Test
    fun zeroRemainingWithLongResetIsDailyLimit() {
        val now = 1_700_000_000_000L
        val result = OpenRouterErrorClassifier.classify(
            statusCode = 429,
            body = "rate limit exceeded",
            headers = mapOf(
                "X-RateLimit-Remaining" to "0",
                "X-RateLimit-Reset" to ((now + 5 * 60_000L) / 1_000L).toString(),
            ),
            nowEpochMillis = now,
        )
        assertTrue(result is AiError.DailyLimitReached)
    }

    @Test
    fun perMinuteLimitUsesRetryAfter() {
        val result = OpenRouterErrorClassifier.classify(
            statusCode = 429,
            body = "free-models-per-min limit reached",
            headers = mapOf("Retry-After" to "30"),
            nowEpochMillis = 1_700_000_000_000L,
        )
        assertTrue(result is AiError.MinuteRateLimited)
        assertEquals(30, (result as AiError.MinuteRateLimited).retryAfterSeconds)
    }

    @Test
    fun generic429IsUpstreamBusy() {
        val result = OpenRouterErrorClassifier.classify(
            statusCode = 429,
            body = "shared provider is overloaded",
            headers = emptyMap(),
            nowEpochMillis = 1_700_000_000_000L,
        )
        assertTrue(result is AiError.UpstreamBusy)
    }

    @Test
    fun paymentAndAuthenticationErrorsAreClassified() {
        assertTrue(OpenRouterErrorClassifier.classify(402, "payment required", emptyMap(), 0L) is AiError.CreditsExhausted)
        assertTrue(OpenRouterErrorClassifier.classify(401, "unauthorized", emptyMap(), 0L) is AiError.InvalidApiKey)
        assertTrue(OpenRouterErrorClassifier.classify(403, "forbidden", emptyMap(), 0L) is AiError.InvalidApiKey)
    }
}
