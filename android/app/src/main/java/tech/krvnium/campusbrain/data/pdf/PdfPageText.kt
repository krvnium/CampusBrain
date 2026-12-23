package tech.krvnium.campusbrain.data.pdf

data class PdfPageText(
    val pageNumber: Int,
    val text: String,
)

sealed interface PdfExtractionResult {
    data class Success(
        val pageCount: Int,
        val pages: List<PdfPageText>,
    ) : PdfExtractionResult

    data class Failure(
        val errorMessage: String,
        val cause: Throwable? = null,
    ) : PdfExtractionResult
}
