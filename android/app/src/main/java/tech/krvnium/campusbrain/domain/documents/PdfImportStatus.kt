package tech.krvnium.campusbrain.domain.documents

enum class DocumentProcessingStatus {
    PROCESSING,
    READY,
    SCANNED_OR_EMPTY,
    FAILED,
}

data class PdfImportClassification(
    val status: DocumentProcessingStatus,
    val errorMessage: String? = null,
)

object PdfImportStatus {
    const val SCANNED_OR_EMPTY_MESSAGE =
        "Scanned or image-only PDF detected; OCR/vision extraction required"

    fun classify(pageTexts: Iterable<String>): PdfImportClassification =
        if (pageTexts.any(String::isNotBlank)) {
            PdfImportClassification(DocumentProcessingStatus.READY)
        } else {
            PdfImportClassification(
                status = DocumentProcessingStatus.SCANNED_OR_EMPTY,
                errorMessage = SCANNED_OR_EMPTY_MESSAGE,
            )
        }

    fun failed(message: String): PdfImportClassification =
        PdfImportClassification(
            status = DocumentProcessingStatus.FAILED,
            errorMessage = message.ifBlank { "The PDF could not be read." },
        )
}
