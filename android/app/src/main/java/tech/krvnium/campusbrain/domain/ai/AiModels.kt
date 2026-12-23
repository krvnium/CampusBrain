package tech.krvnium.campusbrain.domain.ai

sealed interface AiError {
    data class DailyLimitReached(val resetEpochMillis: Long?, val message: String) : AiError
    data class MinuteRateLimited(val retryAfterSeconds: Int?, val message: String) : AiError
    data class UpstreamBusy(val message: String) : AiError
    data class CreditsExhausted(val message: String) : AiError
    data class InvalidApiKey(val message: String) : AiError
    data object NoDocumentsIndexed : AiError
    data class NetworkError(val message: String) : AiError
    data class UnknownError(val message: String) : AiError
}

data class ChatCitation(
    val documentId: Long?,
    val documentTitle: String,
    val pageNumber: Int,
)

data class CandidateDeadline(
    val title: String,
    val isoDateOrNull: String?,
    val rawDateText: String,
    val sourceDocument: String,
    val pageNumber: Int?,
    val confidence: String,
    val isAmbiguous: Boolean,
)

data class GroundedAiResponse(
    val answerText: String,
    val citations: List<ChatCitation>,
    val candidateDeadlines: List<CandidateDeadline>,
    val modelId: String,
    val retrievedChunkCount: Int,
)

sealed interface AiResult<out T> {
    data class Success<T>(val response: T) : AiResult<T>
    data class Failure(val error: AiError) : AiResult<Nothing>
}
