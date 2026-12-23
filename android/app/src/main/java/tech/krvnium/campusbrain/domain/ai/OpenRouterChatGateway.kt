package tech.krvnium.campusbrain.domain.ai

interface OpenRouterChatGateway {
    suspend fun complete(
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String,
    ): AiResult<String>
}
