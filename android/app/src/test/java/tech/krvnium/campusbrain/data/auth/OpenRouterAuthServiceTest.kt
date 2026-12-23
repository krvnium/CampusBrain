package tech.krvnium.campusbrain.data.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenRouterAuthServiceTest {
    private val challenge = "challenge_value-123"

    @Test
    fun loopbackAuthUrlContainsCallbackAndPkceParameters() {
        assertEquals(
            "https://openrouter.ai/auth?callback_url=http://127.0.0.1:48123/callback" +
                "&code_challenge=$challenge&code_challenge_method=S256",
            OpenRouterAuthService.buildLoopbackAuthUrl(port = 48123, challenge = challenge),
        )
    }

    @Test
    fun headlessAuthUrlContainsPkceAndCampusBrainLabel() {
        assertEquals(
            "https://openrouter.ai/auth?code_challenge=$challenge" +
                "&code_challenge_method=S256&key_label=CampusBrain",
            OpenRouterAuthService.buildHeadlessAuthUrl(challenge),
        )
    }

    @Test
    fun loopbackParserExtractsAndDecodesCodeQueryParameter() {
        assertEquals(
            "single use/code+value",
            OpenRouterAuthService.parseLoopbackQuery("/callback?state=x&code=single%20use%2Fcode%2Bvalue"),
        )
    }

    @Test
    fun loopbackParserReturnsNullWhenCodeIsMissing() {
        assertNull(OpenRouterAuthService.parseLoopbackQuery("/callback?error=denied"))
    }

    @Test
    fun loopbackParserIgnoresFaviconAndPreconnectRequests() {
        assertNull(OpenRouterAuthService.parseLoopbackRequest("GET /favicon.ico HTTP/1.1\r\nHost: 127.0.0.1\r\n"))
        assertNull(OpenRouterAuthService.parseLoopbackRequest("GET / HTTP/1.1\r\nHost: 127.0.0.1\r\n"))
    }

    @Test
    fun pastedFallbackExtractsCodeFromCallbackUrl() {
        assertEquals(
            "abc123",
            OpenRouterAuthService.extractCodeFromInput("http://127.0.0.1:48123/callback?code=abc123&state=x"),
        )
    }

    @Test
    fun pastedFallbackAcceptsRawCode() {
        assertEquals("abc123", OpenRouterAuthService.extractCodeFromInput("abc123"))
    }
}
