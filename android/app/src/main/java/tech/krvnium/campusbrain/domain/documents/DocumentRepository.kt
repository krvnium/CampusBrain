package tech.krvnium.campusbrain.domain.documents

import kotlinx.coroutines.flow.Flow

enum class DocumentCategory(val displayName: String) {
    TIMETABLE("Timetable"),
    ACADEMIC_CALENDAR("Academic calendar"),
    NOTICE("Notice"),
    SYLLABUS("Syllabus"),
    ASSIGNMENT("Assignment"),
    EXAM("Exam"),
}

data class AcademicDocument(
    val id: Long,
    val title: String,
    val filePath: String,
    val contentHash: String,
    val category: DocumentCategory,
    val pageCount: Int,
    val importedAt: Long,
    val processingStatus: DocumentProcessingStatus,
    val errorMessage: String?,
)

data class DocumentSearchResult(
    val chunkId: Long,
    val documentId: Long,
    val documentTitle: String,
    val pageNumber: Int,
    val snippet: String,
)

data class ExtractedPage(
    val pageNumber: Int,
    val text: String,
)

sealed interface PdfImportResult {
    data class Imported(val document: AcademicDocument) : PdfImportResult
    data class Duplicate(val existingDocument: AcademicDocument) : PdfImportResult
    data class Failed(val message: String) : PdfImportResult
}

interface DocumentRepository {
    fun observeDocuments(category: DocumentCategory?): Flow<List<AcademicDocument>>

    fun search(
        query: String,
        category: DocumentCategory?,
    ): Flow<List<DocumentSearchResult>>

    suspend fun importPdf(uri: String, category: DocumentCategory): PdfImportResult

    suspend fun getPages(documentId: Long): List<ExtractedPage>

    suspend fun deleteDocument(documentId: Long)

    suspend fun reprocessDocument(documentId: Long): PdfImportResult
}
