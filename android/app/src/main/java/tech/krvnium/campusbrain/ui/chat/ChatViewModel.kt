package tech.krvnium.campusbrain.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tech.krvnium.campusbrain.data.settings.AiSettingsRepository
import tech.krvnium.campusbrain.data.settings.AuthMode
import tech.krvnium.campusbrain.domain.ai.AiError
import tech.krvnium.campusbrain.domain.ai.AcademicScopeDecision
import tech.krvnium.campusbrain.domain.ai.AcademicScopeGuard
import tech.krvnium.campusbrain.domain.ai.AiResult
import tech.krvnium.campusbrain.domain.ai.AskAcademicQuestionUseCase
import tech.krvnium.campusbrain.domain.ai.CandidateDeadline
import tech.krvnium.campusbrain.domain.ai.ChatCitation
import tech.krvnium.campusbrain.domain.ai.GroundedAiResponse
import tech.krvnium.campusbrain.domain.ai.OpenRouterErrorClassifier
import tech.krvnium.campusbrain.domain.documents.DocumentRepository
import tech.krvnium.campusbrain.domain.planner.PlannerTask
import tech.krvnium.campusbrain.domain.planner.ReminderPreference
import tech.krvnium.campusbrain.domain.planner.TaskConfirmationStatus
import tech.krvnium.campusbrain.domain.planner.TaskDeduplicator
import tech.krvnium.campusbrain.domain.planner.TaskRepository
import tech.krvnium.campusbrain.domain.planner.TaskStatus

class ChatViewModel(
    private val askAcademicQuestion: AskAcademicQuestionUseCase,
    private val aiSettingsRepository: AiSettingsRepository,
    private val documentRepository: DocumentRepository,
    private val taskRepository: TaskRepository,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(ChatUiState())
    val uiState = mutableUiState.asStateFlow()

    private var nextMessageId = 0L
    private var questionJob: Job? = null
    internal var askQuestionOverride: (suspend (String) -> AiResult<GroundedAiResponse>)? = null

    init {
        viewModelScope.launch {
            aiSettingsRepository.settings.collect { settings ->
                mutableUiState.update { current ->
                    val clearDailyLimitError = !settings.dailyLimitReached && current.error is AiError.DailyLimitReached
                    current.copy(
                        isKeyConfigured = settings.authMode != AuthMode.NONE,
                        selectedModelId = settings.selectedModelId,
                        dailyLimitReached = settings.dailyLimitReached,
                        dailyLimitResetEpoch = if (settings.dailyLimitReached) {
                            settings.lastRateLimitResetEpoch.takeIf { it > 0L }
                        } else {
                            null
                        },
                        error = if (clearDailyLimitError) null else current.error,
                        failedQuestion = if (clearDailyLimitError) null else current.failedQuestion,
                    )
                }
            }
        }
    }

    fun sendQuestion(query: String, bypassScopeGuard: Boolean = false) {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isBlank()) return
        val current = mutableUiState.value
        if (current.isLoading) return
        if (!bypassScopeGuard && AcademicScopeGuard.evaluate(trimmedQuery) is AcademicScopeDecision.BlockedTutoring) {
            val userMessage = UserMessage(nextMessageId++, trimmedQuery)
            val guardrailMessage = AssistantMessage(
                id = nextMessageId++,
                answerText = LOCAL_GUARDRAIL_MESSAGE,
                citations = emptyList(),
                candidateDeadlines = emptyList(),
                modelId = "CampusBrain",
                isLocalGuardrailMessage = true,
                originalQuery = trimmedQuery,
            )
            mutableUiState.update { state ->
                state.copy(
                    messages = state.messages + userMessage + guardrailMessage,
                    error = null,
                    failedQuestion = null,
                )
            }
            return
        }
        if (current.dailyLimitReached) {
            mutableUiState.update {
                it.copy(
                    error = AiError.DailyLimitReached(
                        resetEpochMillis = it.dailyLimitResetEpoch,
                        message = OpenRouterErrorClassifier.DAILY_LIMIT_MESSAGE,
                    ),
                    failedQuestion = null,
                )
            }
            return
        }
        requestQuestion(trimmedQuery, appendUserMessage = true)
    }

    fun retryLastFailedQuestion() {
        val current = mutableUiState.value
        if (!current.canRetry) return
        val question = current.failedQuestion ?: return
        requestQuestion(question, appendUserMessage = false)
    }

    fun askAnyway(messageId: String) {
        val id = messageId.toLongOrNull() ?: return
        val current = mutableUiState.value
        if (current.isLoading || current.dailyLimitReached) return
        val guardrail = current.messages.filterIsInstance<AssistantMessage>()
            .firstOrNull { it.id == id && it.isLocalGuardrailMessage && !it.askAnywayUsed }
            ?: return
        val originalQuery = guardrail.originalQuery ?: return

        mutableUiState.update { state ->
            state.copy(
                messages = state.messages.map { message ->
                    if (message.id == id && message is AssistantMessage) message.copy(askAnywayUsed = true)
                    else message
                },
            )
        }
        requestQuestion(originalQuery, appendUserMessage = false)
    }

    private fun requestQuestion(question: String, appendUserMessage: Boolean) {
        if (mutableUiState.value.isLoading) return
        val userMessage = if (appendUserMessage) UserMessage(nextMessageId++, question) else null
        mutableUiState.update { current ->
            val messages = userMessage?.let { current.messages + it } ?: current.messages
            current.copy(
                messages = messages,
                isLoading = true,
                error = null,
                failedQuestion = question,
            )
        }
        questionJob = viewModelScope.launch {
            val result = try {
                askQuestionOverride?.invoke(question) ?: askAcademicQuestion(question)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                AiResult.Failure(AiError.UnknownError(failure.message ?: "The question could not be completed."))
            }
            val assistantMessage = when (result) {
                is AiResult.Success -> result.response.toAssistantMessage(nextMessageId++)
                is AiResult.Failure -> null
            }
            mutableUiState.update { current ->
                when (result) {
                    is AiResult.Success -> current.copy(
                        messages = current.messages + requireNotNull(assistantMessage),
                        isLoading = false,
                        error = null,
                        failedQuestion = null,
                    )
                    is AiResult.Failure -> current.copy(
                        isLoading = false,
                        error = result.error,
                        failedQuestion = question,
                    )
                }
            }
        }
    }

    fun closeCitation() {
        mutableUiState.update { it.copy(selectedCitationPreview = null) }
    }

    fun openCitation(citation: ChatCitation) {
        val documentId = citation.documentId
        if (documentId == null) {
            mutableUiState.update {
                it.copy(
                    selectedCitationPreview = CitationPreview(
                        citation = citation,
                        errorMessage = "This citation is not linked to an indexed document.",
                    ),
                )
            }
            return
        }

        mutableUiState.update {
            it.copy(selectedCitationPreview = CitationPreview(citation = citation, isLoading = true))
        }
        viewModelScope.launch {
            try {
                val pageText = documentRepository.getPages(documentId)
                    .firstOrNull { it.pageNumber == citation.pageNumber }
                    ?.text
                mutableUiState.update { current ->
                    if (current.selectedCitationPreview?.citation != citation) current
                    else current.copy(
                        selectedCitationPreview = if (pageText == null) {
                            CitationPreview(citation, errorMessage = "No extracted text is available for this page.")
                        } else {
                            CitationPreview(citation, pageText = pageText)
                        },
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                mutableUiState.update { current ->
                    if (current.selectedCitationPreview?.citation != citation) current
                    else current.copy(
                        selectedCitationPreview = CitationPreview(
                            citation = citation,
                            errorMessage = failure.message ?: "The cited page could not be loaded.",
                        ),
                    )
                }
            }
        }
    }

    fun saveCandidateToReviewQueue(candidate: CandidateDeadline) {
        if (candidateSaveStatus(candidate) != CandidateSaveStatus.NOT_SAVED) return
        viewModelScope.launch {
            mutableUiState.update { it.copy(candidateActionError = null) }
            try {
                val taskId = taskRepository.saveTask(candidate.toPlannerTask(
                    id = 0L,
                    dueDateEpoch = candidate.toDueDateEpoch(),
                    reminderPreference = ReminderPreference.NONE,
                    confirmationStatus = TaskConfirmationStatus.PENDING_CONFIRMATION,
                ))
                updateCandidateCard(candidate, CandidateSaveStatus.PENDING_REVIEW, taskId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                mutableUiState.update { it.copy(candidateActionError = failure.message ?: "Could not save this deadline for review.") }
            }
        }
    }

    fun confirmCandidateDeadline(
        candidate: CandidateDeadline,
        editedTitle: String,
        dueDateEpoch: Long?,
        reminderPreference: ReminderPreference,
    ) {
        viewModelScope.launch {
            mutableUiState.update { it.copy(candidateActionError = null) }
            try {
                val existingTaskId = savedTaskId(candidate)
                val task = candidate.toPlannerTask(
                    id = existingTaskId ?: 0L,
                    dueDateEpoch = dueDateEpoch,
                    reminderPreference = reminderPreference,
                    confirmationStatus = TaskConfirmationStatus.CONFIRMED,
                    title = editedTitle,
                )
                val duplicateTaskIds = findPotentialDuplicateTaskIds(task)
                mutableUiState.update { it.copy(potentialDuplicateTaskIds = duplicateTaskIds) }
                val savedId = if (existingTaskId == null) {
                    taskRepository.saveTask(task)
                } else {
                    taskRepository.updateTask(task)
                    existingTaskId
                }
                updateCandidateCard(candidate, CandidateSaveStatus.CONFIRMED, savedId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                mutableUiState.update { it.copy(candidateActionError = failure.message ?: "Could not confirm this deadline.") }
            }
        }
    }

    private suspend fun findPotentialDuplicateTaskIds(candidateTask: PlannerTask): Set<Long> {
        val provisionalId = Long.MAX_VALUE
        val existingTasks = taskRepository.observeConfirmed().first()
        return TaskDeduplicator.findDuplicates(existingTasks + candidateTask.copy(id = provisionalId))
            .mapNotNull { pair ->
                when (provisionalId) {
                    pair.first -> pair.second
                    pair.second -> pair.first
                    else -> null
                }
            }
            .toSet()
    }

    fun clearChat() {
        questionJob?.cancel()
        questionJob = null
        mutableUiState.update {
            it.copy(
                messages = emptyList(),
                isLoading = false,
                error = null,
                failedQuestion = null,
                selectedCitationPreview = null,
                potentialDuplicateTaskIds = emptySet(),
                candidateActionError = null,
            )
        }
    }

    private fun candidateSaveStatus(candidate: CandidateDeadline): CandidateSaveStatus? =
        mutableUiState.value.messages.filterIsInstance<AssistantMessage>()
            .flatMap(AssistantMessage::candidateDeadlines)
            .firstOrNull { it.candidate == candidate }
            ?.saveStatus

    private fun savedTaskId(candidate: CandidateDeadline): Long? =
        mutableUiState.value.messages.filterIsInstance<AssistantMessage>()
            .flatMap(AssistantMessage::candidateDeadlines)
            .firstOrNull { it.candidate == candidate }
            ?.savedTaskId

    private fun updateCandidateCard(candidate: CandidateDeadline, status: CandidateSaveStatus, taskId: Long) {
        mutableUiState.update { current ->
            current.copy(
                messages = current.messages.map { message ->
                    if (message !is AssistantMessage) message
                    else message.copy(
                        candidateDeadlines = message.candidateDeadlines.map { card ->
                            if (card.candidate == candidate) card.copy(saveStatus = status, savedTaskId = taskId) else card
                        },
                    )
                },
            )
        }
    }

    private fun CandidateDeadline.toPlannerTask(
        id: Long,
        dueDateEpoch: Long?,
        reminderPreference: ReminderPreference,
        confirmationStatus: TaskConfirmationStatus,
        title: String = this.title,
    ) = PlannerTask(
        id = id,
        title = title,
        description = null,
        dueDateEpoch = dueDateEpoch,
        rawDateText = rawDateText,
        sourceReference = sourceReference(),
        status = TaskStatus.PENDING,
        confirmationStatus = confirmationStatus,
        reminderPreference = reminderPreference,
    )

    private fun CandidateDeadline.toDueDateEpoch(): Long? {
        if (isAmbiguous) return null
        val isoDate = isoDateOrNull ?: return null
        return runCatching {
            LocalDate.parse(isoDate).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrNull()
    }

    private fun CandidateDeadline.sourceReference(): String =
        pageNumber?.let { "$sourceDocument (p. $it)" } ?: sourceDocument

    private fun tech.krvnium.campusbrain.domain.ai.GroundedAiResponse.toAssistantMessage(id: Long) =
        AssistantMessage(
            id = id,
            answerText = answerText,
            citations = citations,
            candidateDeadlines = candidateDeadlines.map(::CandidateDeadlineCardState),
            modelId = modelId,
        )
}

private const val LOCAL_GUARDRAIL_MESSAGE = "CampusBrain is an academic organizer for your uploaded documents, syllabus structure, and deadlines—not a full tutor. Skipping this request saves your daily OpenRouter quota. Try asking what subtopics or dates are listed in your files, or tap Ask anyway below."
