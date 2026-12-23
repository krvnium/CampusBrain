package tech.krvnium.campusbrain.data.ai

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import tech.krvnium.campusbrain.domain.ai.AiError
import tech.krvnium.campusbrain.domain.ai.AiResult
import tech.krvnium.campusbrain.domain.ai.OpenRouterChatGateway
import tech.krvnium.campusbrain.domain.ai.OpenRouterErrorClassifier

class OpenRouterChatClient(
    private val client: HttpClient = HttpClient(OkHttp) {
        engine {
            config {
                retryOnConnectionFailure(false)
            }
        }
    },
) : OpenRouterChatGateway {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun complete(
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String,
    ): AiResult<String> = try {
        val response = client.post(CHAT_COMPLETIONS_URL) {
            header(HttpHeaders.Authorization, "Bearer $apiKey")
            header("HTTP-Referer", HTTP_REFERER)
            header("X-Title", APP_TITLE)
            contentType(ContentType.Application.Json)
            setBody(
                json.encodeToString(
                    ChatCompletionRequest(
                        model = modelId,
                        messages = listOf(
                            ChatMessage(role = "system", content = systemPrompt),
                            ChatMessage(role = "user", content = userPrompt),
                        ),
                        temperature = 0.2,
                    ),
                ),
            )
        }
        val responseText = response.bodyAsText()
        if (response.status.value !in 200..299) {
            val error = OpenRouterErrorClassifier.classify(
                statusCode = response.status.value,
                body = responseText,
                headers = listOf("Retry-After", "X-RateLimit-Remaining", "X-RateLimit-Reset")
                    .mapNotNull { name -> response.headers[name]?.let { name to it } }
                    .toMap(),
                nowEpochMillis = System.currentTimeMillis(),
            ) ?: AiError.UnknownError("OpenRouter request failed (HTTP ${response.status.value}).")
            AiResult.Failure(error)
        } else {
            val content = runCatching {
                json.parseToJsonElement(responseText)
                    .jsonObject["choices"]!!.jsonArray.first().jsonObject["message"]!!
                    .jsonObject["content"]!!.jsonPrimitive.content
            }.getOrElse {
                return AiResult.Failure(AiError.UnknownError("OpenRouter returned an unreadable chat response."))
            }
            AiResult.Success(content)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        val message = failure.message?.takeIf(String::isNotBlank) ?: "OpenRouter request failed."
        if (failure is IOException || failure is HttpRequestTimeoutException) {
            AiResult.Failure(AiError.NetworkError(message))
        } else {
            AiResult.Failure(AiError.UnknownError(message))
        }
    }

    fun close() = client.close()

    @Serializable
    private data class ChatCompletionRequest(
        val model: String,
        val messages: List<ChatMessage>,
        val temperature: Double,
    )

    @Serializable
    private data class ChatMessage(val role: String, val content: String)

    private companion object {
        const val CHAT_COMPLETIONS_URL = "https://openrouter.ai/api/v1/chat/completions"
        const val HTTP_REFERER = "https://github.com/krvnium/CampusBrain"
        const val APP_TITLE = "CampusBrain"
    }
}
