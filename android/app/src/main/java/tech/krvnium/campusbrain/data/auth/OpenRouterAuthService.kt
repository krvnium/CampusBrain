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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutableStatus = MutableStateFlow(OpenRouterAuthStatus())
    val status: StateFlow<OpenRouterAuthStatus> = mutableStatus.asStateFlow()

    @Volatile
    private var pendingVerifier: String? = null

    fun createLoopbackSession(): LoopbackAuthSession {
        val verifier = PkceGenerator.generateVerifier()
        pendingVerifier = verifier
        val challenge = PkceGenerator.challengeFor(verifier)
        return LoopbackAuthSession(challenge = challenge, verifier = verifier)
    }

    fun getPendingVerifier(): String? = pendingVerifier

    fun beginLoopbackAuth(session: LoopbackAuthSession, launchAuthUrl: (String) -> Unit) {
        appScope.launch {
            try {
                ServerSocket(0, 1, InetAddress.getByName(LOOPBACK_HOST)).use { server ->
                    server.soTimeout = LOOPBACK_TIMEOUT_MILLIS
                    withContext(Dispatchers.Main) {
                        launchAuthUrl(buildLoopbackAuthUrl(server.localPort, session.challenge))
                    }
                    mutableStatus.value = OpenRouterAuthStatus(isWaitingForCallback = true)

                    while (server.isBound) {
                        val socket = try {
                            server.accept()
                        } catch (_: java.net.SocketTimeoutException) {
                            mutableStatus.value = OpenRouterAuthStatus(message = "OpenRouter callback timed out.")
                            break
                        }
                        val code = socket.use(::receiveLoopbackCode)
                        if (code != null) {
                            exchangeCodeAndSave(code, session.verifier)
                            pendingVerifier = null
                            break
                        }
                    }
                }
            } catch (failure: Exception) {
                mutableStatus.value = OpenRouterAuthStatus(message = failure.message ?: "OpenRouter connection failed.")
            }
        }
    }

    fun createHeadlessAuthSession(): HeadlessAuthSession {
        val verifier = PkceGenerator.generateVerifier()
        pendingVerifier = verifier
        val challenge = PkceGenerator.challengeFor(verifier)
        return HeadlessAuthSession(
            authorizationUrl = buildHeadlessAuthUrl(challenge),
            verifier = verifier,
        )
    }

    suspend fun completeHeadlessAuth(code: String, verifier: String) {
        val extracted = extractCodeFromInput(code)
            ?: throw IllegalArgumentException("Enter a callback URL or OAuth code.")
        exchangeCodeAndSave(extracted, verifier)
        pendingVerifier = null
    }

    suspend fun completeLoopbackOrFallback(codeOrUrl: String) {
        val verifier = pendingVerifier ?: throw IllegalStateException("Start OpenRouter connection again.")
        val code = extractCodeFromInput(codeOrUrl)
            ?: throw IllegalArgumentException("Enter a callback URL or OAuth code.")
        exchangeCodeAndSave(code, verifier)
        pendingVerifier = null
        mutableStatus.value = OpenRouterAuthStatus(message = "Connected via OAuth.")
    }

    suspend fun checkKeyStatus(): OpenRouterKeyStatus {
        val key = apiKeyStore.read() ?: throw IllegalStateException("No OpenRouter key is connected.")
        val response = client.get(KEY_STATUS_URL) { bearerAuth(key) }
        check(response.status.value in 200..299) { "OpenRouter could not verify this key (HTTP ${response.status.value})." }
        return response.body<KeyStatusResponse>().data.toPublicStatus()
    }

    private suspend fun exchangeCodeAndSave(code: String, verifier: String) {
        mutableStatus.value = OpenRouterAuthStatus(isWorking = true)
        val response = client.post(KEY_EXCHANGE_URL) {
            contentType(ContentType.Application.Json)
            setBody(ExchangeCodeRequest(code = code, codeVerifier = verifier, codeChallengeMethod = "S256"))
        }
        check(response.status.value in 200..299) { "OpenRouter authorization failed (HTTP ${response.status.value})." }
        val key = response.body<ExchangeCodeResponse>().key
        require(key.startsWith("sk-or-v1-")) { "OpenRouter returned an invalid API key." }
        apiKeyStore.save(key)
        mutableStatus.value = OpenRouterAuthStatus(message = "Connected via OAuth.")
    }

    private fun receiveLoopbackCode(socket: Socket): String? {
        val requestText = socket.getInputStream().bufferedReader(StandardCharsets.US_ASCII).use { reader ->
            buildString {
                repeat(12) {
                    val line = reader.readLine() ?: return@repeat
                    appendLine(line)
                    if (line.isBlank()) return@repeat
                }
            }
        }
        val code = parseLoopbackRequest(requestText)
        if (code != null) {
            writeResponse(socket, status = "200 OK", message = SUCCESS_PAGE)
        } else {
            // Ignore empty/preconnect, favicon, and unrelated requests; keep listening.
        }
        return code
    }

    private fun writeResponse(socket: Socket, status: String, message: String) {
        val body = """<!doctype html><html><head><meta charset="utf-8"><meta http-equiv="refresh" content="0;url=campusbrain://auth/openrouter-done"><title>CampusBrain</title></head><body><p>Connected! Returning to CampusBrain…</p><p><a href="campusbrain://auth/openrouter-done">Return to CampusBrain</a></p></body></html>"""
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
        private const val LOOPBACK_TIMEOUT_MILLIS = 300_000
        private const val KEY_EXCHANGE_URL = "https://openrouter.ai/api/v1/auth/keys"
        private const val KEY_STATUS_URL = "https://openrouter.ai/api/v1/key"
        private const val SUCCESS_PAGE = "connected"

        fun buildLoopbackAuthUrl(port: Int, challenge: String): String =
            "https://openrouter.ai/auth?callback_url=http://127.0.0.1:$port/callback" +
                "&code_challenge=$challenge&code_challenge_method=S256"

        fun buildHeadlessAuthUrl(challenge: String): String =
            "https://openrouter.ai/auth?code_challenge=$challenge" +
                "&code_challenge_method=S256&key_label=CampusBrain"

        fun parseLoopbackRequest(requestText: String): String? {
            val requestLine = requestText.lineSequence().firstOrNull()?.trim().orEmpty()
            val parts = requestLine.split(' ').filter(String::isNotBlank)
            if (parts.size < 2 || parts[0] != "GET") return null
            val target = parts[1]
            if (target.startsWith("/favicon.ico")) return null
            val path = target.substringBefore('?')
            if (path != "/callback") return null
            return parseLoopbackQuery(target)
        }

        fun parseLoopbackQuery(requestTarget: String): String? = runCatching {
            val query = requestTarget.substringAfter('?', missingDelimiterValue = "")
            query.split('&').firstNotNullOfOrNull { pair ->
                val key = URLDecoder.decode(pair.substringBefore('='), StandardCharsets.UTF_8)
                if (key != "code") return@firstNotNullOfOrNull null
                URLDecoder.decode(pair.substringAfter('=', missingDelimiterValue = ""), StandardCharsets.UTF_8)
                    .takeIf(String::isNotBlank)
            }
        }.getOrNull()

        fun extractCodeFromInput(input: String): String? {
            val trimmed = input.trim()
            if (trimmed.isBlank()) return null
            val fromUrl = runCatching {
                val marker = trimmed.indexOf('?')
                if (marker >= 0) parseLoopbackQuery(trimmed.substring(marker)) else null
            }.getOrNull()
            return fromUrl ?: trimmed.takeIf { !it.contains("?") && !it.contains("=") && !it.contains("/") }
        }
    }
}

data class OpenRouterAuthStatus(
    val isWorking: Boolean = false,
    val isWaitingForCallback: Boolean = false,
    val message: String? = null,
)

data class LoopbackAuthSession(val challenge: String, val verifier: String)
data class HeadlessAuthSession(val authorizationUrl: String, val verifier: String)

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
