package tech.krvnium.campusbrain.domain.retrieval

object HybridChunkRanker {
    fun rank(
        keywordHits: List<RetrievedChunk>,
        semanticHits: List<RetrievedChunk>,
        limit: Int = 20,
        rrfConstant: Int = 60,
    ): List<RetrievedChunk> {
        if (limit <= 0) return emptyList()

        val accumulated = LinkedHashMap<Long, RankedHit>()
        addRankedHits(accumulated, keywordHits, RetrievedChunkMatchType.KEYWORD, rrfConstant)
        addRankedHits(accumulated, semanticHits, RetrievedChunkMatchType.SEMANTIC, rrfConstant)

        return accumulated.values
            .sortedWith(compareByDescending<RankedHit> { it.score }.thenBy { it.chunk.chunkId })
            .take(limit)
            .map { ranked ->
                ranked.chunk.copy(
                    score = ranked.score.toFloat(),
                    matchType = when {
                        ranked.keyword && ranked.semantic -> RetrievedChunkMatchType.HYBRID
                        ranked.semantic -> RetrievedChunkMatchType.SEMANTIC
                        else -> RetrievedChunkMatchType.KEYWORD
                    },
                )
            }
    }

    private fun addRankedHits(
        accumulated: MutableMap<Long, RankedHit>,
        hits: List<RetrievedChunk>,
        matchType: RetrievedChunkMatchType,
        rrfConstant: Int,
    ) {
        val uniqueHits = hits.distinctBy(RetrievedChunk::chunkId)
        uniqueHits.forEachIndexed { index, hit ->
            val contribution = 1.0 / (rrfConstant + index + 1)
            val existing = accumulated[hit.chunkId]
            if (existing == null) {
                accumulated[hit.chunkId] = RankedHit(
                    chunk = hit,
                    score = contribution,
                    keyword = matchType == RetrievedChunkMatchType.KEYWORD,
                    semantic = matchType == RetrievedChunkMatchType.SEMANTIC,
                )
            } else {
                accumulated[hit.chunkId] = existing.copy(
                    chunk = if (matchType == RetrievedChunkMatchType.KEYWORD) hit else existing.chunk,
                    score = existing.score + contribution,
                    keyword = existing.keyword || matchType == RetrievedChunkMatchType.KEYWORD,
                    semantic = existing.semantic || matchType == RetrievedChunkMatchType.SEMANTIC,
                )
            }
        }
    }

    private data class RankedHit(
        val chunk: RetrievedChunk,
        val score: Double,
        val keyword: Boolean,
        val semantic: Boolean,
    )
}
