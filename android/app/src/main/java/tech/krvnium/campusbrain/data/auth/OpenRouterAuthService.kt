package tech.krvnium.campusbrain.data.auth

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import java.net.URLDecoder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import tech.krvnium.campusbrain.data.security.EncryptedApiKeyStore
import tech.krvnium.campusbrain.data.settings.AiSettingsRepository
import tech.krvnium.campusbrain.domain.auth.PkceGenerator

class OpenRouterAuthService(
    private val apiKeyStore: EncryptedApiKeyStore,
    private val settingsRepository: AiSettingsRepository,
) {
    private val client = HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
    }

    private val mutableStatus = MutableStateFlow(OpenRouterAuthStatus())
    val status: StateFlow<OpenRouterAuthStatus> = mutableStatus.asStateFlow()

    suspend fun createOAuthSession(): OAuthAuthSession {
        val verifier = PkceGenerator.generateVerifier()
        settingsRepository.setPendingCodeVerifier(verifier)
        val challenge = PkceGenerator.challengeFor(verifier)
        mutableStatus.value = OpenRouterAuthStatus(isWaitingForCallback = true)
        return OAuthAuthSession(authorizationUrl = buildOAuthUrl(challenge))
    }

    suspend fun getPendingVerifier(): String? = settingsRepository.getPendingCodeVerifier()

    suspend fun completePendingAuth(codeOrUrl: String) {
        val code = extractCodeFromInput(codeOrUrl)
            ?: throw IllegalArgumentException("Enter a callback URL or OAuth code.")
        val verifier = settingsRepository.getPendingCodeVerifier()
            ?: throw IllegalStateException(MISSING_VERIFIER_MESSAGE)

        exchangeCodeAndSave(code, verifier)
        settingsRepository.clearPendingCodeVerifier()
        mutableStatus.value = OpenRouterAuthStatus(message = CONNECTED_MESSAGE)
    }

    suspend fun clearPendingAuth() {
        settingsRepository.clearPendingCodeVerifier()
        mutableStatus.value = OpenRouterAuthStatus()
    }

    suspend fun checkKeyStatus(): OpenRouterKeyStatus {
        val key = apiKeyStore.read() ?: throw IllegalStateException("No OpenRouter key is connected.")
        val response = client.get(KEY_STATUS_URL) { bearerAuth(key) }
        check(response.status.value in 200..299) {
            "OpenRouter could not verify this key (HTTP ${response.status.value})."
        }
        return response.body<KeyStatusResponse>().data.toPublicStatus()
    }

    private suspend fun exchangeCodeAndSave(code: String, verifier: String) {
        mutableStatus.value = OpenRouterAuthStatus(isWorking = true)
        try {
            val response = client.post(KEY_EXCHANGE_URL) {
                contentType(ContentType.Application.Json)
                setBody(ExchangeCodeRequest(code = code, codeVerifier = verifier, codeChallengeMethod = "S256"))
            }
            if (response.status.value !in 200..299) {
                val responseText = response.bodyAsText()
                throw IllegalStateException(
                    errorMessage(responseText, response.status.value),
                )
            }

            val key = response.body<ExchangeCodeResponse>().key
            require(key.startsWith("sk-or-v1-")) { "OpenRouter returned an invalid API key." }
            apiKeyStore.save(key)
            mutableStatus.value = OpenRouterAuthStatus(message = CONNECTED_MESSAGE)
        } catch (failure: Exception) {
            mutableStatus.value = OpenRouterAuthStatus(message = failure.message ?: "OpenRouter connection failed.")
            throw failure
        }
    }

    companion object {
        const val MISSING_VERIFIER_MESSAGE =
            "No active OAuth session found. Tap 'Connect with OpenRouter (OAuth)' first, then return or paste the code."
        const val CONNECTED_MESSAGE = "Connected via OpenRouter"
        private const val CALLBACK_URL_ENCODED =
            "https%3A%2F%2Fkrvnium.github.io%2FCampusBrain%2Foauth-callback.html"
        private const val KEY_EXCHANGE_URL = "https://openrouter.ai/api/v1/auth/keys"
        private const val KEY_STATUS_URL = "https://openrouter.ai/api/v1/key"

        fun buildOAuthUrl(challenge: String): String =
            "https://openrouter.ai/auth?callback_url=$CALLBACK_URL_ENCODED" +
                "&code_challenge=$challenge&code_challenge_method=S256"

        fun extractCodeFromInput(input: String): String? {
            val normalized = input.replace("\\s+".toRegex(), "")
            if (normalized.isBlank()) return null

            val isCallbackUrl = CALLBACK_SCHEMES.any { normalized.startsWith(it, ignoreCase = true) }
            if (!isCallbackUrl) return normalized

            val query = normalized.substringAfter('?', missingDelimiterValue = "").substringBefore('#')
            if (query.isBlank()) return null
            return runCatching {
                query.split('&').firstNotNullOfOrNull { pair ->
                    val key = URLDecoder.decode(pair.substringBefore('='), Charsets.UTF_8.name())
                    if (key != "code") return@firstNotNullOfOrNull null
                    URLDecoder.decode(pair.substringAfter('=', missingDelimiterValue = ""), Charsets.UTF_8.name())
                        .takeIf(String::isNotBlank)
                }
            }.getOrNull()
        }

        private fun errorMessage(responseText: String, statusCode: Int): String {
            val body = responseText.trim()
            val parsed = runCatching {
                val root = Json.parseToJsonElement(body).jsonObject
                val error = root["error"]
                when (error) {
                    is JsonPrimitive -> error.content
                    is JsonObject -> error["message"]?.jsonPrimitive?.content
                    else -> root["message"]?.jsonPrimitive?.content
                }
            }.getOrNull()?.takeIf(String::isNotBlank)
            return parsed ?: body.takeIf(String::isNotBlank)
                ?: "OpenRouter authorization failed (HTTP $statusCode)."
        }

        private val CALLBACK_SCHEMES = listOf("https://", "http://", "campusbrain://")
    }
}

data class OpenRouterAuthStatus(
    val isWorking: Boolean = false,
    val isWaitingForCallback: Boolean = false,
    val message: String? = null,
)

data class OAuthAuthSession(val authorizationUrl: String)
data class OpenRouterKeyStatus(val label: String?, val limit: Double?, val limitRemaining: Double?, val isFreeTier: Boolean?)

@Serializable
private data class ExchangeCodeRequest(
    val code: String,
    @SerialName("code_verifier") val codeVerifier: String,
    @SerialName("code_challenge_method") val codeChallengeMethod: String,
)

@Serializable
private data class ExchangeCodeResponse(val key: String)

@Serializable
private data class KeyStatusResponse(val data: KeyStatusData)

@Serializable
private data class KeyStatusData(
    val label: String? = null,
    val limit: Double? = null,
    @SerialName("limit_remaining") val limitRemaining: Double? = null,
    @SerialName("is_free_tier") val isFreeTier: Boolean? = null,
)

private fun KeyStatusData.toPublicStatus() = OpenRouterKeyStatus(label, limit, limitRemaining, isFreeTier)
