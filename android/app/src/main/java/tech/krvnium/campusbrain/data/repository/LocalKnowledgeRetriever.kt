package tech.krvnium.campusbrain.data.repository

import kotlinx.coroutines.CancellationException
import tech.krvnium.campusbrain.data.embeddings.MediaPipeTextEmbedder
import tech.krvnium.campusbrain.data.local.ChunkEmbeddingDao
import tech.krvnium.campusbrain.data.local.DocumentChunkDao
import tech.krvnium.campusbrain.data.local.DocumentSearchHit
import tech.krvnium.campusbrain.domain.documents.FtsQuerySanitizer
import tech.krvnium.campusbrain.domain.retrieval.CosineSimilarity
import tech.krvnium.campusbrain.domain.retrieval.HybridChunkRanker
import tech.krvnium.campusbrain.domain.retrieval.RetrievedChunk
import tech.krvnium.campusbrain.domain.retrieval.RetrievedChunkMatchType
import tech.krvnium.campusbrain.domain.retrieval.TextEmbeddingEngine
import tech.krvnium.campusbrain.domain.retrieval.VectorCodec

class LocalKnowledgeRetriever(
    private val documentChunkDao: DocumentChunkDao,
    private val chunkEmbeddingDao: ChunkEmbeddingDao,
    private val embeddingEngine: TextEmbeddingEngine,
    private val backfillMissingEmbeddings: suspend () -> Unit,
) {
    suspend fun retrieve(query: String, limit: Int = DEFAULT_LIMIT): List<RetrievedChunk> {
        if (limit <= 0) return emptyList()
        val matchQuery = FtsQuerySanitizer.sanitize(query) ?: return emptyList()

        try {
            backfillMissingEmbeddings()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Keyword search remains available if local backfill cannot complete.
        }

        val keywordHits = try {
            documentChunkDao.searchForRetrieval(matchQuery).map { it.toRetrievedChunk() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }

        val queryEmbedding = try {
            embeddingEngine.embed(query)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        val semanticHits = if (queryEmbedding == null) {
            emptyList()
        } else {
            try {
                chunkEmbeddingDao.loadJoinedWithChunks()
                    .asSequence()
                    .filter { it.modelName == MediaPipeTextEmbedder.MODEL_NAME }
                    .mapNotNull { row ->
                        if (row.dimensions != queryEmbedding.size) return@mapNotNull null
                        val vector = VectorCodec.decode(row.vectorBlob)
                        if (vector.size != row.dimensions) return@mapNotNull null
                        RetrievedChunk(
                            chunkId = row.chunkId,
                            documentId = row.documentId,
                            documentTitle = row.documentTitle,
                            pageNumber = row.pageNumber,
                            text = row.text,
                            score = CosineSimilarity.calculate(queryEmbedding, vector),
                            matchType = RetrievedChunkMatchType.SEMANTIC,
                        )
                    }
                    .sortedWith(compareByDescending<RetrievedChunk> { it.score }.thenBy { it.chunkId })
                    .toList()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptyList()
            }
        }

        return HybridChunkRanker.rank(keywordHits, semanticHits, limit)
    }

    private fun DocumentSearchHit.toRetrievedChunk() = RetrievedChunk(
        chunkId = chunkId,
        documentId = documentId,
        documentTitle = documentTitle,
        pageNumber = pageNumber,
        text = snippet,
        score = 0f,
        matchType = RetrievedChunkMatchType.KEYWORD,
    )

    companion object {
        private const val DEFAULT_LIMIT = 20
    }
}
