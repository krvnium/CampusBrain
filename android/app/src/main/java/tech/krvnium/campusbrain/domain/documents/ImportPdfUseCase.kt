package tech.krvnium.campusbrain.domain.documents

class ImportPdfUseCase(
    private val documentRepository: DocumentRepository,
) {
    suspend operator fun invoke(uri: String, category: DocumentCategory): PdfImportResult =
        documentRepository.importPdf(uri, category)
}
