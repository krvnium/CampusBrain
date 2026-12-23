package tech.krvnium.campusbrain.domain.retrieval

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HybridChunkRankerTest {
    @Test
    fun ranksKeywordOnlyHits() {
        val ranked = HybridChunkRanker.rank(listOf(chunk(1)), emptyList())

        assertEquals(listOf(1L), ranked.map(RetrievedChunk::chunkId))
        assertEquals(RetrievedChunkMatchType.KEYWORD, ranked.single().matchType)
    }

    @Test
    fun ranksSemanticOnlyHits() {
        val ranked = HybridChunkRanker.rank(emptyList(), listOf(chunk(2)))

        assertEquals(listOf(2L), ranked.map(RetrievedChunk::chunkId))
        assertEquals(RetrievedChunkMatchType.SEMANTIC, ranked.single().matchType)
    }

    @Test
    fun combinedRrfEvidenceBoostsSharedChunk() {
        val keywordHits = listOf(chunk(1), chunk(3), chunk(2))
        val semanticHits = listOf(chunk(3), chunk(2), chunk(1))

        val ranked = HybridChunkRanker.rank(keywordHits, semanticHits)

        assertEquals(3L, ranked.first().chunkId)
        assertEquals(RetrievedChunkMatchType.HYBRID, ranked.first().matchType)
        assertTrue(ranked.first().score > ranked.last().score)
    }

    @Test
    fun deduplicatesChunkIdsAcrossAndWithinLists() {
        val ranked = HybridChunkRanker.rank(
            keywordHits = listOf(chunk(1), chunk(1)),
            semanticHits = listOf(chunk(1), chunk(2), chunk(2)),
        )

        assertEquals(2, ranked.size)
        assertEquals(1, ranked.count { it.chunkId == 1L })
        assertEquals(RetrievedChunkMatchType.HYBRID, ranked.first().matchType)
    }

    @Test
    fun emptyInputsReturnNoResults() {
        assertTrue(HybridChunkRanker.rank(emptyList(), emptyList()).isEmpty())
    }

    private fun chunk(id: Long) = RetrievedChunk(
        chunkId = id,
        documentId = id + 100,
        documentTitle = "Document $id",
        pageNumber = 1,
        text = "Chunk $id",
        score = 1f,
        matchType = RetrievedChunkMatchType.KEYWORD,
    )
}
