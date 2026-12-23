package tech.krvnium.campusbrain.ui.chat

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import tech.krvnium.campusbrain.data.settings.AiSettings
import tech.krvnium.campusbrain.data.settings.AiSettingsRepository
import tech.krvnium.campusbrain.data.settings.AuthMode
import tech.krvnium.campusbrain.domain.ai.AiError
import tech.krvnium.campusbrain.domain.ai.AiResult
import tech.krvnium.campusbrain.domain.ai.AskAcademicQuestionUseCase
import tech.krvnium.campusbrain.domain.ai.CandidateDeadline
import tech.krvnium.campusbrain.domain.ai.ChatCitation
import tech.krvnium.campusbrain.domain.ai.OpenRouterChatGateway
import tech.krvnium.campusbrain.domain.documents.AcademicDocument
import tech.krvnium.campusbrain.domain.documents.DocumentCategory
import tech.krvnium.campusbrain.domain.documents.DocumentRepository
import tech.krvnium.campusbrain.domain.documents.DocumentSearchResult
import tech.krvnium.campusbrain.domain.documents.ExtractedPage
import tech.krvnium.campusbrain.domain.documents.PdfImportResult
import tech.krvnium.campusbrain.domain.planner.PlannerTask
import tech.krvnium.campusbrain.domain.planner.ReminderPreference
import tech.krvnium.campusbrain.domain.planner.TaskRepository
import tech.krvnium.campusbrain.domain.planner.TaskConfirmationStatus
import tech.krvnium.campusbrain.domain.retrieval.RetrievedChunk
import tech.krvnium.campusbrain.domain.retrieval.RetrievedChunkMatchType

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun dailyLimitBlocksSendWithoutNetworkCall() = runTest {
        val now = 1_700_000_000_000L
        val settings = FakeSettingsRepository(
            AiSettings(
                authMode = AuthMode.PERSONAL_KEY,
                dailyLimitReached = true,
                lastRateLimitResetEpoch = now + 60_000L,
            ),
        )
        val gateway = ScriptedGateway(AiResult.Success("unused"))
        val viewModel = createViewModel(settings, gateway, FakeTaskRepository())

        viewModel.sendQuestion("What is the exam date?")
        advanceUntilIdle()

        assertEquals(0, gateway.calls)
        assertTrue(viewModel.uiState.value.error is AiError.DailyLimitReached)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun successfulResponseExposesCitationsAndCandidateDeadlines() = runTest {
        val settings = FakeSettingsRepository(AiSettings(authMode = AuthMode.PERSONAL_KEY))
        val gateway = ScriptedGateway(AiResult.Success(groundedResponse))
        val viewModel = createViewModel(settings, gateway, FakeTaskRepository())

        viewModel.sendQuestion("When is the exam?")
        advanceUntilIdle()

        val assistant = viewModel.uiState.value.messages.filterIsInstance<AssistantMessage>().single()
        assertEquals("Biology Notes", assistant.citations.single().documentTitle)
        assertEquals(7, assistant.citations.single().pageNumber)
        assertEquals(11L, assistant.citations.single().documentId)
        assertEquals("Biology exam", assistant.candidateDeadlines.single().candidate.title)
        assertEquals(CandidateSaveStatus.NOT_SAVED, assistant.candidateDeadlines.single().saveStatus)
    }

    @Test
    fun savingCandidateToReviewQueuePreservesRawDateAndSourceReference() = runTest {
        val settings = FakeSettingsRepository(AiSettings(authMode = AuthMode.PERSONAL_KEY))
        val tasks = FakeTaskRepository()
        val viewModel = createViewModel(settings, ScriptedGateway(AiResult.Success(groundedResponse)), tasks)

        viewModel.sendQuestion("When is the exam?")
        advanceUntilIdle()
        val candidate = viewModel.uiState.value.messages.filterIsInstance<AssistantMessage>()
            .single().candidateDeadlines.single().candidate

        viewModel.saveCandidateToReviewQueue(candidate)
        advanceUntilIdle()

        val saved = tasks.savedTasks.single()
        assertEquals("May 5 after midterms", saved.rawDateText)
        assertEquals("Biology Notes (p. 7)", saved.sourceReference)
        assertEquals(TaskConfirmationStatus.PENDING_CONFIRMATION, saved.confirmationStatus)
        val assistant = viewModel.uiState.value.messages.filterIsInstance<AssistantMessage>().single()
        assertEquals(CandidateSaveStatus.PENDING_REVIEW, assistant.candidateDeadlines.single().saveStatus)
    }

    @Test
    fun networkFailureDoesNotRetryUntilManualRetryIsCalled() = runTest {
        val settings = FakeSettingsRepository(AiSettings(authMode = AuthMode.PERSONAL_KEY))
        val gateway = ScriptedGateway(
            AiResult.Failure(AiError.NetworkError("offline")),
            AiResult.Failure(AiError.NetworkError("still offline")),
        )
        val viewModel = createViewModel(settings, gateway, FakeTaskRepository())

        viewModel.sendQuestion("What is the exam date?")
        advanceUntilIdle()
        assertEquals(1, gateway.calls)
        assertTrue(viewModel.uiState.value.canRetry)

        viewModel.retryLastFailedQuestion()
        advanceUntilIdle()

        assertEquals(2, gateway.calls)
        assertEquals(1, viewModel.uiState.value.messages.filterIsInstance<UserMessage>().size)
    }

    @Test
    fun dailyLimitFailureCannotBeManuallyRetried() = runTest {
        val settings = FakeSettingsRepository(AiSettings(authMode = AuthMode.PERSONAL_KEY))
        val gateway = ScriptedGateway(
            AiResult.Failure(AiError.DailyLimitReached(1_700_000_300_000L, "daily limit")),
        )
        val viewModel = createViewModel(settings, gateway, FakeTaskRepository())

        viewModel.sendQuestion("What is the exam date?")
        advanceUntilIdle()
        viewModel.retryLastFailedQuestion()
        advanceUntilIdle()

        assertEquals(1, gateway.calls)
        assertFalse(viewModel.uiState.value.canRetry)
        assertTrue(viewModel.uiState.value.dailyLimitReached)
    }

    private fun createViewModel(
        settings: FakeSettingsRepository,
        gateway: ScriptedGateway,
        tasks: FakeTaskRepository,
    ) = ChatViewModel(
        askAcademicQuestion = AskAcademicQuestionUseCase(
            apiKeyProvider = { "test-key" },
            settingsRepository = settings,
            retrieveChunks = { _, _ -> listOf(retrievedChunk) },
            gateway = gateway,
            nowEpochMillis = { 1_700_000_000_000L },
        ),
        aiSettingsRepository = settings,
        documentRepository = FakeDocumentRepository(),
        taskRepository = tasks,
    )

    private class ScriptedGateway(vararg results: AiResult<String>) : OpenRouterChatGateway {
        private val queuedResults = ArrayDeque(results.toList())
        var calls: Int = 0
            private set

        override suspend fun complete(
            apiKey: String,
            modelId: String,
            systemPrompt: String,
            userPrompt: String,
        ): AiResult<String> {
            calls += 1
            return queuedResults.removeFirstOrNull() ?: AiResult.Failure(AiError.UnknownError("No response configured."))
        }
    }

    private class FakeSettingsRepository(initial: AiSettings) : AiSettingsRepository {
        private val mutableSettings = MutableStateFlow(initial)
        override val settings: Flow<AiSettings> = mutableSettings

        override suspend fun setAuthMode(mode: AuthMode) {
            mutableSettings.value = mutableSettings.value.copy(
                authMode = mode,
                dailyLimitReached = false,
                lastRateLimitResetEpoch = 0L,
            )
        }

        override suspend fun setSelectedModelId(modelId: String) {
            mutableSettings.value = mutableSettings.value.copy(
                selectedModelId = modelId,
                dailyLimitReached = false,
                lastRateLimitResetEpoch = 0L,
            )
        }

        override suspend fun setDailyRequestTracking(lastResetEpoch: Long, limitReached: Boolean) {
            mutableSettings.value = mutableSettings.value.copy(
                lastRateLimitResetEpoch = lastResetEpoch,
                dailyLimitReached = limitReached,
            )
        }
    }

    private class FakeTaskRepository : TaskRepository {
        val savedTasks = mutableListOf<PlannerTask>()
        private var nextId = 1L
        var confirmedTasks: List<PlannerTask> = emptyList()

        override fun observeConfirmed(): Flow<List<PlannerTask>> = flowOf(confirmedTasks)
        override fun observePendingConfirmation(): Flow<List<PlannerTask>> = flowOf(emptyList())

        override suspend fun saveTask(task: PlannerTask): Long {
            val id = nextId++
            savedTasks += task.copy(id = id)
            return id
        }

        override suspend fun updateTask(task: PlannerTask) {
            val index = savedTasks.indexOfFirst { it.id == task.id }
            if (index >= 0) savedTasks[index] = task
        }

        override suspend fun deleteTask(id: Long) {
            savedTasks.removeAll { it.id == id }
        }
    }

    private class FakeDocumentRepository : DocumentRepository {
        override fun observeDocuments(category: DocumentCategory?): Flow<List<AcademicDocument>> = flowOf(emptyList())
        override fun search(query: String, category: DocumentCategory?): Flow<List<DocumentSearchResult>> = flowOf(emptyList())
        override suspend fun importPdf(uri: String, category: DocumentCategory): PdfImportResult = error("Not used")
        override suspend fun getPages(documentId: Long): List<ExtractedPage> = listOf(ExtractedPage(7, "Exact page text"))
        override suspend fun deleteDocument(documentId: Long) = Unit
        override suspend fun reprocessDocument(documentId: Long): PdfImportResult = error("Not used")
    }

    class MainDispatcherRule : TestWatcher() {
        private val dispatcher = UnconfinedTestDispatcher()

        override fun starting(description: Description) {
            Dispatchers.setMain(dispatcher)
        }

        override fun finished(description: Description) {
            Dispatchers.resetMain()
        }
    }

    private companion object {
        val candidate = CandidateDeadline(
            title = "Biology exam",
            isoDateOrNull = "2027-05-05",
            rawDateText = "May 5 after midterms",
            sourceDocument = "Biology Notes",
            pageNumber = 7,
            confidence = "medium",
            isAmbiguous = true,
        )
        val retrievedChunk = RetrievedChunk(
            chunkId = 4L,
            documentId = 11L,
            documentTitle = "Biology Notes",
            pageNumber = 7,
            text = "Exam date may be May 5 after midterms.",
            score = 1f,
            matchType = RetrievedChunkMatchType.HYBRID,
        )
        val groundedResponse = """The date is listed [Biology Notes, p. 7].
            |```campusbrain_deadlines
            |[{"title":"${candidate.title}","iso_date":"${candidate.isoDateOrNull}","raw_date_text":"${candidate.rawDateText}","source_document":"${candidate.sourceDocument}","page_number":${candidate.pageNumber},"confidence":"${candidate.confidence}","is_ambiguous":${candidate.isAmbiguous}}]
            |```
        """.trimMargin()
    }
}
