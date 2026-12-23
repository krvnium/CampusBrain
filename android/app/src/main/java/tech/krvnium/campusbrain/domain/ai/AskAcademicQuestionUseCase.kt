package tech.krvnium.campusbrain.domain.ai

import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import tech.krvnium.campusbrain.data.settings.AiSettingsRepository
import tech.krvnium.campusbrain.data.settings.DEFAULT_MODEL_ID
import tech.krvnium.campusbrain.domain.retrieval.RetrievedChunk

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

        val chunks = retrieveChunks(question, MAX_RETRIEVED_CHUNKS)
        if (chunks.isEmpty()) return AiResult.Failure(AiError.NoDocumentsIndexed)

        val prompt = GroundedPromptBuilder.build(question, chunks)
        return when (val result = gateway.complete(apiKey, settings.selectedModelId.ifBlank { DEFAULT_MODEL_ID }, prompt.systemPrompt, prompt.userPrompt)) {
            is AiResult.Success -> {
                val parsed = AiResponseParser.parse(result.response, chunks)
                AiResult.Success(
                    GroundedAiResponse(
                        answerText = parsed.answerText,
                        citations = parsed.citations,
                        candidateDeadlines = parsed.candidateDeadlines,
                        modelId = settings.selectedModelId.ifBlank { DEFAULT_MODEL_ID },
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

    private fun nextUtcMidnight(now: Long): Long =
        Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC).toLocalDate().plusDays(1)
            .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private companion object {
        const val MAX_RETRIEVED_CHUNKS = 6
    }
}
