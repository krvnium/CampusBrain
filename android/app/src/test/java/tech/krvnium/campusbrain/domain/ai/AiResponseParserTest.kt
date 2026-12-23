package tech.krvnium.campusbrain.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tech.krvnium.campusbrain.domain.retrieval.RetrievedChunk
import tech.krvnium.campusbrain.domain.retrieval.RetrievedChunkMatchType

class AiResponseParserTest {
    private val chunk = RetrievedChunk(
        chunkId = 1L,
        documentId = 42L,
        documentTitle = "Biology Notes",
        pageNumber = 7,
        text = "Exam date: May 5, 2027",
        score = 1f,
        matchType = RetrievedChunkMatchType.HYBRID,
    )

    @Test
    fun extractsDeadlineBlockAndMatchedCitation() {
        val raw = """The exam is on May 5 [Biology Notes, p. 7].
            |```campusbrain_deadlines
            |[{"title":"Biology exam","iso_date":"2027-05-05","raw_date_text":"May 5, 2027","source_document":"Biology Notes","page_number":7,"confidence":"high","is_ambiguous":false}]
            |```
        """.trimMargin()

        val response = AiResponseParser.parse(raw, listOf(chunk))

        assertEquals("The exam is on May 5 [Biology Notes, p. 7].", response.answerText)
        assertEquals(1, response.citations.size)
        assertEquals(42L, response.citations.single().documentId)
        assertEquals("2027-05-05", response.candidateDeadlines.single().isoDateOrNull)
        assertEquals("May 5, 2027", response.candidateDeadlines.single().rawDateText)
    }

    @Test
    fun preservesAmbiguousDeadlineWithNullIsoDate() {
        val raw = """Answer.
            |```campusbrain_deadlines
            |[{"title":"Final","iso_date":null,"raw_date_text":"next Friday","source_document":"Biology Notes","page_number":7,"confidence":"medium","is_ambiguous":true}]
            |```
        """.trimMargin()

        val response = AiResponseParser.parse(raw, listOf(chunk))

        assertNull(response.candidateDeadlines.single().isoDateOrNull)
        assertTrue(response.candidateDeadlines.single().isAmbiguous)
    }

    @Test
    fun malformedDeadlineJsonFallsBackToCleanAnswer() {
        val response = AiResponseParser.parse(
            "Answer text.\n```campusbrain_deadlines\n{invalid json}\n```",
            emptyList(),
        )

        assertEquals("Answer text.", response.answerText)
        assertEquals(emptyList<CandidateDeadline>(), response.candidateDeadlines)
    }

    @Test
    fun citationsAreUnique() {
        val response = AiResponseParser.parse(
            "[Biology Notes, p. 7] then [Biology Notes, p. 7]",
            listOf(chunk),
        )
        assertEquals(1, response.citations.size)
    }
}
