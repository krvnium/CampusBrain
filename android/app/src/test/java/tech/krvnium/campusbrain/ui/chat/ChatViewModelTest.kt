package tech.krvnium.campusbrain.ui.chat

import java.lang.reflect.Proxy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tech.krvnium.campusbrain.data.settings.AiSettings
import tech.krvnium.campusbrain.data.settings.AiSettingsRepository
import tech.krvnium.campusbrain.data.settings.AuthMode
import tech.krvnium.campusbrain.domain.ai.AiError
import tech.krvnium.campusbrain.domain.ai.AiResult
import tech.krvnium.campusbrain.domain.ai.AskAcademicQuestionUseCase
import tech.krvnium.campusbrain.domain.ai.GroundedAiResponse
import tech.krvnium.campusbrain.domain.ai.OpenRouterChatGateway
import tech.krvnium.campusbrain.domain.documents.DocumentRepository
import tech.krvnium.campusbrain.domain.planner.TaskRepository

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {
    @Test
    fun blockedTutoringPromptUsesNoRequestUntilAskAnywayIsTappedOnce() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val settingsRepository = FakeAiSettingsRepository()
            var requestCount = 0
            var requestedQuery: String? = null
            val viewModel = createViewModel(settingsRepository) { query ->
                requestCount++
                requestedQuery = query
                AiResult.Failure(AiError.NoDocumentsIndexed)
            }

            val query = "teach me module 2"
            viewModel.sendQuestion(query)

            val initialMessages = viewModel.uiState.value.messages
            val guardrail = initialMessages.filterIsInstance<AssistantMessage>().single()
            assertEquals(0, requestCount)
            assertEquals(2, initialMessages.size)
            assertTrue(guardrail.isLocalGuardrailMessage)
            assertEquals(query, guardrail.originalQuery)
            assertFalse(guardrail.askAnywayUsed)
            assertTrue(guardrail.answerText.contains("academic organizer"))

            viewModel.askAnyway(guardrail.id.toString())
            assertTrue(viewModel.uiState.value.isLoading)
            advanceUntilIdle()

            assertEquals(1, requestCount)
            assertEquals(query, requestedQuery)
            assertTrue(
                (viewModel.uiState.value.messages.single { it.id == guardrail.id } as AssistantMessage).askAnywayUsed,
            )
            assertEquals(1, viewModel.uiState.value.messages.filterIsInstance<UserMessage>().size)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun retryClearsErrorLoadsOnceAndDoesNotDuplicateUserMessage() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val settingsRepository = FakeAiSettingsRepository()
            val secondRequest = CompletableDeferred<Unit>()
            var requestCount = 0
            val viewModel = createViewModel(settingsRepository) {
                requestCount++
                if (requestCount == 2) secondRequest.await()
                AiResult.Failure(AiError.NetworkError("Temporary network error"))
            }

            viewModel.sendQuestion("when is the exam?")
            advanceUntilIdle()
            assertEquals(1, requestCount)
            assertTrue(viewModel.uiState.value.error is AiError.NetworkError)
            assertEquals(1, viewModel.uiState.value.messages.filterIsInstance<UserMessage>().size)

            viewModel.retryLastFailedQuestion()
            assertNull(viewModel.uiState.value.error)
            assertTrue(viewModel.uiState.value.isLoading)
            assertEquals(1, requestCount)
            assertEquals(1, viewModel.uiState.value.messages.filterIsInstance<UserMessage>().size)

            secondRequest.complete(Unit)
            advanceUntilIdle()
            assertEquals(2, requestCount)
            assertFalse(viewModel.uiState.value.isLoading)
            assertTrue(viewModel.uiState.value.error is AiError.NetworkError)
            assertEquals(1, viewModel.uiState.value.messages.filterIsInstance<UserMessage>().size)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun createViewModel(
        settingsRepository: FakeAiSettingsRepository,
        ask: suspend (String) -> AiResult<GroundedAiResponse>,
    ): ChatViewModel {
        val useCase = AskAcademicQuestionUseCase(
            apiKeyProvider = { null },
            settingsRepository = settingsRepository,
            retrieveChunks = { _, _ -> emptyList() },
            gateway = unusedProxy(OpenRouterChatGateway::class.java),
        )
        return ChatViewModel(
            askAcademicQuestion = useCase,
            aiSettingsRepository = settingsRepository,
            documentRepository = unusedProxy(DocumentRepository::class.java),
            taskRepository = unusedProxy(TaskRepository::class.java),
        ).also { it.askQuestionOverride = ask }
    }

    private inline fun <reified T> unusedProxy(type: Class<T>): T {
        val proxy = Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, _, _ -> null }
        return type.cast(proxy)
    }

    private class FakeAiSettingsRepository : AiSettingsRepository {
        override val settings: StateFlow<AiSettings> = MutableStateFlow(
            AiSettings(authMode = AuthMode.PERSONAL_KEY),
        )

        override suspend fun setAuthMode(mode: AuthMode) = Unit
        override suspend fun setSelectedModelId(modelId: String) = Unit
        override suspend fun setDailyRequestTracking(lastResetEpoch: Long, limitReached: Boolean) = Unit
    }
}
