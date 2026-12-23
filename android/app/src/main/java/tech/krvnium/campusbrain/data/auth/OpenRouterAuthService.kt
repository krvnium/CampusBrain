package tech.krvnium.campusbrain.data.auth

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import tech.krvnium.campusbrain.data.security.EncryptedApiKeyStore
import tech.krvnium.campusbrain.domain.auth.PkceGenerator

class OpenRouterAuthService(private val apiKeyStore: EncryptedApiKeyStore) {
    private val client = HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
        // Ktor does not install an automatic retry plugin; auth and key checks run once per action.
    }

    suspend fun authenticateWithLoopback(launchAuthUrl: (String) -> Unit) {
        withContext(Dispatchers.IO) {
            val verifier = PkceGenerator.generateVerifier()
            val challenge = PkceGenerator.challengeFor(verifier)
            ServerSocket(0, 1, InetAddress.getByName(LOOPBACK_HOST)).use { server ->
                server.soTimeout = LOOPBACK_TIMEOUT_MILLIS
                withContext(Dispatchers.Main) {
                    launchAuthUrl(buildLoopbackAuthUrl(server.localPort, challenge))
                }
                val socket = server.accept()
                val code = socket.use(::receiveLoopbackCode)
                exchangeCodeAndSave(code, verifier)
            }
        }
    }

    fun createHeadlessAuthSession(): HeadlessAuthSession {
        val verifier = PkceGenerator.generateVerifier()
        val challenge = PkceGenerator.challengeFor(verifier)
        return HeadlessAuthSession(
            authorizationUrl = buildHeadlessAuthUrl(challenge),
            verifier = verifier,
        )
    }

    suspend fun completeHeadlessAuth(code: String, verifier: String) {
        require(code.isNotBlank()) { "Enter the single-use code from OpenRouter." }
        exchangeCodeAndSave(code.trim(), verifier)
    }

    suspend fun checkKeyStatus(): OpenRouterKeyStatus {
        val key = apiKeyStore.read() ?: throw IllegalStateException("No OpenRouter key is connected.")
        val response = client.get(KEY_STATUS_URL) {
            bearerAuth(key)
        }
        check(response.status.value in 200..299) { "OpenRouter could not verify this key (HTTP ${response.status.value})." }
        return response.body<KeyStatusResponse>().data.toPublicStatus()
    }

    private suspend fun exchangeCodeAndSave(code: String, verifier: String) {
        val response = client.post(KEY_EXCHANGE_URL) {
            contentType(ContentType.Application.Json)
            setBody(
                ExchangeCodeRequest(
                    code = code,
                    codeVerifier = verifier,
                    codeChallengeMethod = "S256",
                ),
            )
        }
        check(response.status.value in 200..299) { "OpenRouter authorization failed (HTTP ${response.status.value})." }
        val key = response.body<ExchangeCodeResponse>().key
        require(key.startsWith("sk-or-v1-")) { "OpenRouter returned an invalid API key." }
        apiKeyStore.save(key)
    }

    private fun receiveLoopbackCode(socket: Socket): String {
        val requestLine = socket.getInputStream().bufferedReader(StandardCharsets.US_ASCII).readLine().orEmpty()
        val target = requestLine.split(' ').getOrNull(1)
        val code = target?.let(::parseLoopbackQuery)
        if (code == null) {
            writeResponse(socket, status = "400 Bad Request", message = "OpenRouter did not return an authorization code.")
            throw IllegalStateException("OpenRouter callback did not include a code.")
        }
        writeResponse(socket, status = "200 OK", message = SUCCESS_PAGE)
        return code
    }

    private fun writeResponse(socket: Socket, status: String, message: String) {
        val body = if (message == SUCCESS_PAGE) {
            "<!doctype html><html><head><meta charset=\"utf-8\"><title>CampusBrain</title></head>" +
                "<body><p>Connected to CampusBrain — you may close this tab</p></body></html>"
        } else {
            "<!doctype html><html><body><p>$message</p></body></html>"
        }
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        socket.getOutputStream().apply {
            write("HTTP/1.1 $status\r\n".toByteArray(StandardCharsets.US_ASCII))
            write("Content-Type: text/html; charset=UTF-8\r\n".toByteArray(StandardCharsets.US_ASCII))
            write("Connection: close\r\n".toByteArray(StandardCharsets.US_ASCII))
            write("Content-Length: ${bytes.size}\r\n\r\n".toByteArray(StandardCharsets.US_ASCII))
            write(bytes)
            flush()
        }
    }

    companion object {
        private const val LOOPBACK_HOST = "127.0.0.1"
        private const val LOOPBACK_TIMEOUT_MILLIS = 3 * 60 * 1000
        private const val KEY_EXCHANGE_URL = "https://openrouter.ai/api/v1/auth/keys"
        private const val KEY_STATUS_URL = "https://openrouter.ai/api/v1/key"
        private const val SUCCESS_PAGE = "connected"

        fun buildLoopbackAuthUrl(port: Int, challenge: String): String =
            "https://openrouter.ai/auth?callback_url=http://127.0.0.1:$port/callback" +
                "&code_challenge=$challenge&code_challenge_method=S256"

        fun buildHeadlessAuthUrl(challenge: String): String =
            "https://openrouter.ai/auth?code_challenge=$challenge" +
                "&code_challenge_method=S256&key_label=CampusBrain"

        fun parseLoopbackQuery(requestTarget: String): String? = runCatching {
            val query = requestTarget.substringAfter('?', missingDelimiterValue = "")
            query.split('&').firstNotNullOfOrNull { pair ->
                val key = URLDecoder.decode(pair.substringBefore('='), StandardCharsets.UTF_8)
                if (key != "code") return@firstNotNullOfOrNull null
                URLDecoder.decode(pair.substringAfter('=', missingDelimiterValue = ""), StandardCharsets.UTF_8)
                    .takeIf(String::isNotBlank)
            }
        }.getOrNull()
    }
}

data class HeadlessAuthSession(val authorizationUrl: String, val verifier: String)

data class OpenRouterKeyStatus(
    val label: String?,
    val limit: Double?,
    val limitRemaining: Double?,
    val isFreeTier: Boolean?,
)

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

private fun KeyStatusData.toPublicStatus() = OpenRouterKeyStatus(
    label = label,
    limit = limit,
    limitRemaining = limitRemaining,
    isFreeTier = isFreeTier,
)
