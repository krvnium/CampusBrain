package tech.krvnium.campusbrain.domain.ai

import android.util.Log
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import tech.krvnium.campusbrain.data.settings.AiSettingsRepository
import tech.krvnium.campusbrain.data.settings.DEFAULT_MODEL_ID
import tech.krvnium.campusbrain.domain.retrieval.RetrievedChunk

data class RoutedChatResponse(
    val content: String,
    val actualModel: String?,
)

interface OpenRouterRoutedChatGateway : OpenRouterChatGateway {
    suspend fun completeWithModel(
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String,
    ): AiResult<RoutedChatResponse>
}

class AskAcademicQuestionUseCase(
    private val apiKeyProvider: suspend () -> String?,
    private val settingsRepository: AiSettingsRepository,
    private val retrieveChunks: suspend (query: String, limit: Int) -> List<RetrievedChunk>,
    private val gateway: OpenRouterChatGateway,
    private val nowEpochMillis: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(question: String): AiResult<GroundedAiResponse> {
        val apiKey = apiKeyProvider()?.takeIf(String::isNotBlank)
            ?: return AiResult.Failure(AiError.InvalidApiKey("Add or connect an OpenRouter API key in Settings."))
        val now = nowEpochMillis()
        val settings = settingsRepository.settings.first()
        if (settings.dailyLimitReached && settings.lastRateLimitResetEpoch > now) {
            return AiResult.Failure(
                AiError.DailyLimitReached(
                    resetEpochMillis = settings.lastRateLimitResetEpoch,
                    message = OpenRouterErrorClassifier.DAILY_LIMIT_MESSAGE,
                ),
            )
        }
        if (settings.dailyLimitReached) settingsRepository.setDailyRequestTracking(0L, false)

        val modelId = settings.selectedModelId.ifBlank { DEFAULT_MODEL_ID }
        val retrievalStarted = System.nanoTime()
        val chunks = retrieveChunks(question, MAX_RETRIEVED_CHUNKS)
        val retrievalMs = elapsedMillis(retrievalStarted)
        if (chunks.isEmpty()) {
            logLatency(retrievalMs, 0L, modelId, modelId)
            return AiResult.Failure(AiError.NoDocumentsIndexed)
        }

        val prompt = GroundedPromptBuilder.build(question, chunks)
        val networkStarted = System.nanoTime()
        val result: AiResult<RoutedChatResponse> = when (gateway) {
            is OpenRouterRoutedChatGateway -> gateway.completeWithModel(
                apiKey,
                modelId,
                prompt.systemPrompt,
                prompt.userPrompt,
            )
            else -> when (val response = gateway.complete(apiKey, modelId, prompt.systemPrompt, prompt.userPrompt)) {
                is AiResult.Success -> AiResult.Success(RoutedChatResponse(response.response, modelId))
                is AiResult.Failure -> response
            }
        }
        val networkMs = elapsedMillis(networkStarted)
        val actualModel = (result as? AiResult.Success)
            ?.response?.actualModel?.takeIf(String::isNotBlank) ?: modelId
        logLatency(retrievalMs, networkMs, modelId, actualModel)

        return when (result) {
            is AiResult.Success -> {
                val parsed = AiResponseParser.parse(result.response.content, chunks)
                AiResult.Success(
                    GroundedAiResponse(
                        answerText = parsed.answerText,
                        citations = parsed.citations,
                        candidateDeadlines = parsed.candidateDeadlines,
                        modelId = actualModel,
                        retrievedChunkCount = chunks.size,
                    ),
                )
            }
            is AiResult.Failure -> {
                val error = result.error
                if (error is AiError.DailyLimitReached) {
                    val reset = error.resetEpochMillis ?: nextUtcMidnight(now)
                    settingsRepository.setDailyRequestTracking(reset, true)
                    AiResult.Failure(error.copy(resetEpochMillis = reset))
                } else {
                    result
                }
            }
        }
    }

    private fun elapsedMillis(startedNanos: Long): Long =
        ((System.nanoTime() - startedNanos) / 1_000_000L).coerceAtLeast(0L)

    private fun logLatency(retrievalMs: Long, networkMs: Long, modelId: String, actualModel: String) {
        runCatching {
            Log.i(
                "CampusBrainAI",
                "retrieval=${retrievalMs}ms network=${networkMs}ms requestedModel=$modelId actualModel=$actualModel",
            )
        }
    }

    private fun nextUtcMidnight(now: Long): Long =
        Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC).toLocalDate().plusDays(1)
            .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private companion object {
        const val MAX_RETRIEVED_CHUNKS = 6
    }
}
