package tech.krvnium.campusbrain.domain.ai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import tech.krvnium.campusbrain.domain.retrieval.RetrievedChunk

data class ParsedAiResponse(
    val answerText: String,
    val citations: List<ChatCitation>,
    val candidateDeadlines: List<CandidateDeadline>,
)

object AiResponseParser {
    private val deadlineBlock = Regex("```campusbrain_deadlines\\s*([\\s\\S]*?)\\s*```")
    private val citationPattern = Regex("\\[([^,\\]]+),\\s*p\\.\\s*(\\d+)\\]")
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(rawResponse: String, retrievedChunks: List<RetrievedChunk>): ParsedAiResponse {
        val block = deadlineBlock.find(rawResponse)
        val answerText = deadlineBlock.replace(rawResponse, "").trim()
        val deadlines = block?.groupValues?.getOrNull(1)?.let(::parseDeadlines).orEmpty()
        val citations = citationPattern.findAll(answerText)
            .mapNotNull { match ->
                val title = match.groupValues[1].trim()
                val pageNumber = match.groupValues[2].toIntOrNull() ?: return@mapNotNull null
                val source = retrievedChunks.firstOrNull {
                    it.documentTitle.equals(title, ignoreCase = true) && it.pageNumber == pageNumber
                }
                ChatCitation(
                    documentId = source?.documentId,
                    documentTitle = title,
                    pageNumber = pageNumber,
                )
            }
            .distinctBy { Triple(it.documentTitle.lowercase(), it.pageNumber, it.documentId) }
            .toList()
        return ParsedAiResponse(answerText, citations, deadlines)
    }

    private fun parseDeadlines(jsonText: String): List<CandidateDeadline> = try {
        json.decodeFromString<List<DeadlineJson>>(jsonText).map { deadline ->
            CandidateDeadline(
                title = deadline.title,
                isoDateOrNull = deadline.isoDate,
                rawDateText = deadline.rawDateText,
                sourceDocument = deadline.sourceDocument,
                pageNumber = deadline.pageNumber,
                confidence = deadline.confidence,
                isAmbiguous = deadline.isAmbiguous,
            )
        }
    } catch (_: Exception) {
        emptyList()
    }

    @Serializable
    private data class DeadlineJson(
        val title: String = "",
        @SerialName("iso_date") val isoDate: String? = null,
        @SerialName("raw_date_text") val rawDateText: String = "",
        @SerialName("source_document") val sourceDocument: String = "",
        @SerialName("page_number") val pageNumber: Int? = null,
        val confidence: String = "",
        @SerialName("is_ambiguous") val isAmbiguous: Boolean = false,
    )
}
