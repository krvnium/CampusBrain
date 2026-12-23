package tech.krvnium.campusbrain.domain.retrieval

interface TextEmbeddingEngine {
    suspend fun embed(text: String): FloatArray?
}
