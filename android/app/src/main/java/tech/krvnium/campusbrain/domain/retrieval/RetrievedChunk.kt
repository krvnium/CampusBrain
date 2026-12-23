package tech.krvnium.campusbrain.domain.retrieval

enum class RetrievedChunkMatchType {
    KEYWORD,
    SEMANTIC,
    HYBRID,
}

data class RetrievedChunk(
    val chunkId: Long,
    val documentId: Long,
    val documentTitle: String,
    val pageNumber: Int,
    val text: String,
    val score: Float,
    val matchType: RetrievedChunkMatchType,
)
