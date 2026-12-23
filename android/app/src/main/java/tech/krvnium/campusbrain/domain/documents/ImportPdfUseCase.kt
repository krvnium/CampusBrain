package tech.krvnium.campusbrain.domain.documents

class ImportPdfUseCase(
    private val documentRepository: DocumentRepository,
) {
    suspend operator fun invoke(uri: String, category: DocumentCategory): PdfImportResult =
        documentRepository.importPdf(uri, category)

    suspend operator fun invoke(
        uris: List<String>,
        category: DocumentCategory,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> },
    ): List<PdfImportResult> {
        val results = mutableListOf<PdfImportResult>()
        for ((index, uri) in uris.withIndex()) {
            onProgress(index + 1, uris.size)
            results += documentRepository.importPdf(uri, category)
        }
        return results
    }
}
