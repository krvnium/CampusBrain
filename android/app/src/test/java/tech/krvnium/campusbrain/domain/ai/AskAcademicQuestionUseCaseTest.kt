package tech.krvnium.campusbrain.domain.ai

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tech.krvnium.campusbrain.data.settings.AiSettings
import tech.krvnium.campusbrain.data.settings.AiSettingsRepository
import tech.krvnium.campusbrain.data.settings.AuthMode
import tech.krvnium.campusbrain.domain.retrieval.RetrievedChunk

class AskAcademicQuestionUseCaseTest {
    @Test
    fun activeDailyLockReturnsWithoutCallingGateway() = runBlocking {
        val now = 1_700_000_000_000L
        val settings = FakeSettings(AiSettings(dailyLimitReached = true, lastRateLimitResetEpoch = now + 60_000L))
        val gateway = CountingGateway(AiResult.Success("unused"))
        val useCase = useCase(settings, gateway, now) { _, _ -> listOf(fakeChunk()) }

        val result = useCase("What is the exam date?")

        assertTrue(result is AiResult.Failure && result.error is AiError.DailyLimitReached)
        assertEquals(0, gateway.calls)
    }

    @Test
    fun noLocalChunksReturnsWithoutCallingGateway() = runBlocking {
        val settings = FakeSettings(AiSettings())
        val gateway = CountingGateway(AiResult.Success("unused"))
        val useCase = useCase(settings, gateway, 1_700_000_000_000L) { _, _ -> emptyList() }

        val result = useCase("What is the exam date?")

        assertTrue(result is AiResult.Failure && result.error is AiError.NoDocumentsIndexed)
        assertEquals(0, gateway.calls)
    }

    @Test
    fun rateLimitResponseUsesOneGatewayCallAndPersistsDailyLock() = runBlocking {
        val now = 1_700_000_000_000L
        val settings = FakeSettings(AiSettings())
        val gateway = CountingGateway(AiResult.Failure(AiError.DailyLimitReached(null, "daily limit")))
        val useCase = useCase(settings, gateway, now) { _, _ -> listOf(fakeChunk()) }

        val result = useCase("What is the exam date?")

        assertTrue(result is AiResult.Failure && result.error is AiError.DailyLimitReached)
        assertEquals(1, gateway.calls)
        assertTrue(settings.value.dailyLimitReached)
        assertEquals(java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneOffset.UTC).toLocalDate().plusDays(1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(), settings.value.lastRateLimitResetEpoch)
    }

    private fun useCase(
        settings: FakeSettings,
        gateway: CountingGateway,
        now: Long,
        retrieve: suspend (String, Int) -> List<RetrievedChunk>,
    ) = AskAcademicQuestionUseCase(
        apiKeyProvider = { "test-key" },
        settingsRepository = settings,
        retrieveChunks = retrieve,
        gateway = gateway,
        nowEpochMillis = { now },
    )

    private fun fakeChunk() = RetrievedChunk(
        chunkId = 1L,
        documentId = 1L,
        documentTitle = "Notes",
        pageNumber = 1,
        text = "Exam date is Friday.",
        score = 1f,
        matchType = tech.krvnium.campusbrain.domain.retrieval.RetrievedChunkMatchType.KEYWORD,
    )

    private class FakeSettings(initial: AiSettings) : AiSettingsRepository {
        val state = MutableStateFlow(initial)
        val value get() = state.value
        override val settings: Flow<AiSettings> = state

        override suspend fun setAuthMode(mode: AuthMode) {
            state.value = state.value.copy(authMode = mode)
        }

        override suspend fun setSelectedModelId(modelId: String) {
            state.value = state.value.copy(selectedModelId = modelId)
        }

        override suspend fun setDailyRequestTracking(lastResetEpoch: Long, limitReached: Boolean) {
            state.value = state.value.copy(lastRateLimitResetEpoch = lastResetEpoch, dailyLimitReached = limitReached)
        }
    }

    private class CountingGateway(private val result: AiResult<String>) : OpenRouterChatGateway {
        var calls = 0
        override suspend fun complete(apiKey: String, modelId: String, systemPrompt: String, userPrompt: String): AiResult<String> {
            calls += 1
            return result
        }
    }
}
