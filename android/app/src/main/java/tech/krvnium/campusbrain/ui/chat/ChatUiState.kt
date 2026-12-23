package tech.krvnium.campusbrain.ui.chat

import tech.krvnium.campusbrain.data.settings.DEFAULT_MODEL_ID
import tech.krvnium.campusbrain.domain.ai.AiError
import tech.krvnium.campusbrain.domain.ai.CandidateDeadline
import tech.krvnium.campusbrain.domain.ai.ChatCitation

sealed interface ChatMessage {
    val id: Long
}

data class UserMessage(
    override val id: Long,
    val text: String,
) : ChatMessage

data class AssistantMessage(
    override val id: Long,
    val answerText: String,
    val citations: List<ChatCitation>,
    val candidateDeadlines: List<CandidateDeadlineCardState>,
    val modelId: String,
    val isLocalGuardrailMessage: Boolean = false,
    val originalQuery: String? = null,
    val askAnywayUsed: Boolean = false,
) : ChatMessage

data class CandidateDeadlineCardState(
    val candidate: CandidateDeadline,
    val saveStatus: CandidateSaveStatus = CandidateSaveStatus.NOT_SAVED,
    val savedTaskId: Long? = null,
)

enum class CandidateSaveStatus {
    NOT_SAVED,
    PENDING_REVIEW,
    CONFIRMED,
}

data class CitationPreview(
    val citation: ChatCitation,
    val pageText: String? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val isLoading: Boolean = false,
    val error: AiError? = null,
    val failedQuestion: String? = null,
    val isKeyConfigured: Boolean = false,
    val selectedModelId: String = DEFAULT_MODEL_ID,
    val dailyLimitReached: Boolean = false,
    val dailyLimitResetEpoch: Long? = null,
    val selectedCitationPreview: CitationPreview? = null,
    val potentialDuplicateTaskIds: Set<Long> = emptySet(),
    val candidateActionError: String? = null,
) {
    val canRetry: Boolean
        get() = !isLoading && !dailyLimitReached && failedQuestion != null && when (error) {
            is AiError.MinuteRateLimited,
            is AiError.UpstreamBusy,
            is AiError.NetworkError -> true
            else -> false
        }
}
