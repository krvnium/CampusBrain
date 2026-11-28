package tech.krvnium.campusbrain.domain.documents

data class DocumentChunkDraft(
    val pageNumber: Int,
    val chunkIndex: Int,
    val extractedText: String,
)

object TextChunker {
    const val CHUNK_SIZE = 1200
    const val OVERLAP_SIZE = 200

    fun chunk(pageNumber: Int, text: String): List<DocumentChunkDraft> {
        require(pageNumber >= 1) { "PDF page numbers are 1-based." }
        if (text.isBlank()) return emptyList()

        val chunks = mutableListOf<DocumentChunkDraft>()
        var start = 0
        var chunkIndex = 1
        while (start < text.length) {
            val end = minOf(start + CHUNK_SIZE, text.length)
            chunks += DocumentChunkDraft(
                pageNumber = pageNumber,
                chunkIndex = chunkIndex,
                extractedText = text.substring(start, end),
            )
            if (end == text.length) break
            start = end - OVERLAP_SIZE
            chunkIndex += 1
        }
        return chunks
    }

    fun reassemble(chunks: List<DocumentChunkDraft>): String {
        if (chunks.isEmpty()) return ""
        val ordered = chunks.sortedBy(DocumentChunkDraft::chunkIndex)
        val pageNumber = ordered.first().pageNumber
        require(ordered.all { it.pageNumber == pageNumber }) {
            "Chunks from different pages cannot be reassembled together."
        }
        require(ordered.map(DocumentChunkDraft::chunkIndex) == (1..ordered.size).toList()) {
            "Page chunk indexes must be contiguous and start at 1."
        }

        return buildString {
            append(ordered.first().extractedText)
            ordered.drop(1).forEach { chunk ->
                append(chunk.extractedText.drop(minOf(OVERLAP_SIZE, chunk.extractedText.length)))
            }
        }
    }
}
