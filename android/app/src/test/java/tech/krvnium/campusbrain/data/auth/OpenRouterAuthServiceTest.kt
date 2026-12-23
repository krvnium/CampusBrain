package tech.krvnium.campusbrain.data.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import tech.krvnium.campusbrain.ui.settings.SettingsUiState
import tech.krvnium.campusbrain.ui.settings.missingVerifierUiState

class OpenRouterAuthServiceTest {
    private val challenge = "challenge_value-123"

    @Test
    fun oauthUrlUsesEncodedGitHubPagesCallbackAndPkceParameters() {
        assertEquals(
            "https://openrouter.ai/auth?callback_url=https%3A%2F%2Fkrvnium.github.io%2FCampusBrain%2Foauth-callback.html" +
                "&code_challenge=$challenge&code_challenge_method=S256",
            OpenRouterAuthService.buildOAuthUrl(challenge),
        )
    }

    @Test
    fun extractorHandlesWhitespaceWrappedCallbackUrl() {
        assertEquals(
            "abc123",
            OpenRouterAuthService.extractCodeFromInput("  https://openrouter.ai/\ncallback?\ncode=abc123&state=x  "),
        )
    }

    @Test
    fun extractorHandlesCampusBrainDeepLink() {
        assertEquals(
            "abc123",
            OpenRouterAuthService.extractCodeFromInput("campusbrain://oauth/callback?code=abc123"),
        )
    }

    @Test
    fun extractorHandlesHttpsCallbackUrl() {
        assertEquals(
            "abc123",
            OpenRouterAuthService.extractCodeFromInput("https://example.test/?code=abc123"),
        )
    }

    @Test
    fun extractorHandlesLoopbackCallbackUrlFromExistingOAuthSessions() {
        assertEquals(
            "abc123",
            OpenRouterAuthService.extractCodeFromInput("http://127.0.0.1:48123/callback?code=abc123&state=x"),
        )
    }

    @Test
    fun extractorAcceptsRawCode() {
        assertEquals("abc123", OpenRouterAuthService.extractCodeFromInput(" abc\n123 "))
    }

    @Test
    fun missingVerifierProducesVisibleSettingsErrorState() {
        val state = missingVerifierUiState(SettingsUiState(isWorking = true))

        assertEquals(false, state.isWorking)
        assertEquals(true, state.isError)
        assertEquals(
            "No active OAuth session found. Tap 'Connect with OpenRouter (OAuth)' first, then return or paste the code.",
            state.message,
        )
    }

    @Test
    fun invalidInputReturnsNull() {
        assertNull(OpenRouterAuthService.extractCodeFromInput("https://example.test/?error=denied"))
    }
}
