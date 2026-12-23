package tech.krvnium.campusbrain.data.repository

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.room.withTransaction
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import tech.krvnium.campusbrain.data.embeddings.MediaPipeTextEmbedder
import tech.krvnium.campusbrain.data.local.CampusBrainDatabase
import tech.krvnium.campusbrain.data.local.ChunkEmbeddingDao
import tech.krvnium.campusbrain.data.local.ChunkEmbeddingEntity
import tech.krvnium.campusbrain.data.local.DocumentChunkDao
import tech.krvnium.campusbrain.data.local.DocumentChunkEntity
import tech.krvnium.campusbrain.data.local.DocumentDao
import tech.krvnium.campusbrain.data.local.DocumentEntity
import tech.krvnium.campusbrain.data.local.DocumentSearchHit
import tech.krvnium.campusbrain.data.pdf.LocalDocumentStorage
import tech.krvnium.campusbrain.data.pdf.PdfExtractionResult
import tech.krvnium.campusbrain.data.pdf.PdfTextExtractor
import tech.krvnium.campusbrain.data.pdf.StagedPdf
import tech.krvnium.campusbrain.domain.documents.AcademicDocument
import tech.krvnium.campusbrain.domain.documents.DocumentCategory
import tech.krvnium.campusbrain.domain.documents.DocumentProcessingStatus
import tech.krvnium.campusbrain.domain.documents.DocumentRepository
import tech.krvnium.campusbrain.domain.documents.DocumentSearchResult
import tech.krvnium.campusbrain.domain.documents.ExtractedPage
import tech.krvnium.campusbrain.domain.documents.FtsQuerySanitizer
import tech.krvnium.campusbrain.domain.documents.PdfImportResult
import tech.krvnium.campusbrain.domain.documents.PdfImportStatus
import tech.krvnium.campusbrain.domain.documents.TextChunker
import tech.krvnium.campusbrain.domain.retrieval.TextEmbeddingEngine
import tech.krvnium.campusbrain.domain.retrieval.VectorCodec

class DocumentRepositoryImpl(
    private val contentResolver: ContentResolver,
    private val database: CampusBrainDatabase,
    private val documentDao: DocumentDao,
    private val documentChunkDao: DocumentChunkDao,
    private val chunkEmbeddingDao: ChunkEmbeddingDao,
    private val embeddingEngine: TextEmbeddingEngine,
    private val storage: LocalDocumentStorage,
    private val pdfTextExtractor: PdfTextExtractor,
    private val documentsDirectory: File,
) : DocumentRepository {
    override fun observeDocuments(category: DocumentCategory?): Flow<List<AcademicDocument>> =
        documentDao.observeDocuments(category?.name).map { documents ->
            documents.map(DocumentEntity::toDomain)
        }

    override fun search(
        query: String,
        category: DocumentCategory?,
    ): Flow<List<DocumentSearchResult>> {
        val matchQuery = FtsQuerySanitizer.sanitize(query) ?: return flowOf(emptyList())
        return documentChunkDao.search(matchQuery, category?.name).map { hits ->
            hits.map(DocumentSearchHit::toDomain)
        }
    }

    override suspend fun importPdf(uri: String, category: DocumentCategory): PdfImportResult =
        withContext(Dispatchers.IO) {
            importPdfFromUri(uri, category)
        }

    override suspend fun getPages(documentId: Long): List<ExtractedPage> = withContext(Dispatchers.IO) {
        val document = documentDao.findById(documentId) ?: return@withContext emptyList()
        val chunksByPage = documentChunkDao.getForDocument(documentId)
            .groupBy(DocumentChunkEntity::pageNumber)
        (1..document.pageCount).map { pageNumber ->
            val drafts = chunksByPage[pageNumber].orEmpty().map { chunk ->
                tech.krvnium.campusbrain.domain.documents.DocumentChunkDraft(
                    pageNumber = chunk.pageNumber,
                    chunkIndex = chunk.chunkIndex,
                    extractedText = chunk.extractedText,
                )
            }
            ExtractedPage(pageNumber, TextChunker.reassemble(drafts))
        }
    }

    override suspend fun deleteDocument(documentId: Long) = withContext(Dispatchers.IO) {
        val document = documentDao.findById(documentId) ?: return@withContext
        val file = File(document.filePath)
        val pendingDeletion = if (file.isFile) {
            storage.stageForDeletion(file, documentsDirectory)
        } else {
            null
        }

        try {
            database.withTransaction {
                documentDao.delete(document)
            }
        } catch (failure: Exception) {
            if (pendingDeletion != null) {
                try {
                    storage.restore(pendingDeletion)
                } catch (restoreFailure: Exception) {
                    failure.addSuppressed(restoreFailure)
                }
            }
            throw failure
        }

        if (pendingDeletion != null) storage.finalizeDeletion(pendingDeletion)
    }

    suspend fun backfillMissingEmbeddings() = withContext(Dispatchers.IO) {
        indexChunksBestEffort(chunkEmbeddingDao.findChunksMissingEmbeddings())
    }

    override suspend fun reprocessDocument(documentId: Long): PdfImportResult =
        withContext(Dispatchers.IO) {
            val document = documentDao.findById(documentId)
                ?: return@withContext PdfImportResult.Failed("Document no longer exists.")
            val file = File(document.filePath)
            if (!file.isFile) {
                val failed = document.copy(
                    processingStatus = DocumentProcessingStatus.FAILED.name,
                    errorMessage = "The stored PDF is missing; import it again.",
                )
                documentDao.update(failed)
                return@withContext PdfImportResult.Failed(failed.errorMessage!!)
            }
            processDocument(document, file)
        }

    private suspend fun importPdfFromUri(uriString: String, category: DocumentCategory): PdfImportResult {
        var stagedPdf: StagedPdf? = null
        var finalFile: File? = null
        var persistedDocument: DocumentEntity? = null
        var displayName = uriString.substringAfterLast('/').ifBlank { "Selected document" }
        try {
            val uri = Uri.parse(uriString)
            displayName = resolveDisplayName(uri)
            val preferredExtension = resolvePreferredExtension(uri, displayName)
            val input = contentResolver.openInputStream(uri)
                ?: throw IOException("Could not open the selected file.")
            stagedPdf = storage.stage(input, displayName, documentsDirectory, preferredExtension)

            documentDao.findByContentHash(stagedPdf.contentHash)?.let { existing ->
                storage.discard(stagedPdf)
                return PdfImportResult.Duplicate(existing.toDomain())
            }

            finalFile = storage.promote(stagedPdf)
            val newDocument = DocumentEntity(
                title = stagedPdf.displayName,
                filePath = finalFile.path,
                contentHash = stagedPdf.contentHash,
                category = category.name,
                pageCount = 0,
                importedAt = System.currentTimeMillis(),
                processingStatus = DocumentProcessingStatus.PROCESSING.name,
            )
            val insertedId = documentDao.insert(newDocument)
            if (insertedId == -1L) {
                storage.deleteStored(finalFile, documentsDirectory)
                finalFile = null
                val duplicate = documentDao.findByContentHash(stagedPdf.contentHash)
                return duplicate?.let { PdfImportResult.Duplicate(it.toDomain()) }
                    ?: throw IOException("A duplicate document was detected; try importing again.")
            }

            val processingDocument = newDocument.copy(id = insertedId)
            persistedDocument = processingDocument
            return when (val result = processDocument(processingDocument, finalFile)) {
                is PdfImportResult.Failed -> PdfImportResult.Failed("$displayName: ${result.message}")
                else -> result
            }
        } catch (cancelled: CancellationException) {
            stagedPdf?.let { runCatching { storage.discard(it) } }
            if (persistedDocument == null) {
                finalFile?.let { runCatching { storage.deleteStored(it, documentsDirectory) } }
            } else {
                withContext(NonCancellable) {
                    runCatching {
                        documentDao.update(
                            persistedDocument.copy(
                                processingStatus = DocumentProcessingStatus.FAILED.name,
                                errorMessage = "Import was cancelled. Reprocess this document to try again.",
                            ),
                        )
                    }
                }
            }
            throw cancelled
        } catch (failure: Exception) {
            Log.e("CampusBrainImport", "Import failed for $displayName", failure)
            stagedPdf?.let { runCatching { storage.discard(it) } }
            if (persistedDocument == null) {
                finalFile?.let { runCatching { storage.deleteStored(it, documentsDirectory) } }
            } else {
                val failed = persistedDocument.copy(
                    processingStatus = DocumentProcessingStatus.FAILED.name,
                    errorMessage = "$displayName: ${failure.message ?: failure.javaClass.simpleName}",
                )
                runCatching { documentDao.update(failed) }
            }
            return PdfImportResult.Failed("$displayName: ${failure.message ?: failure.javaClass.simpleName}")
        }
    }

    private suspend fun processDocument(document: DocumentEntity, file: File): PdfImportResult {
        val processing = document.copy(
            processingStatus = DocumentProcessingStatus.PROCESSING.name,
            errorMessage = null,
        )
        return try {
            documentDao.update(processing)
            when (val extraction = pdfTextExtractor.extract(file)) {
                is PdfExtractionResult.Failure -> {
                    Log.e(
                        "CampusBrainImport",
                        "Import failed for ${document.title}",
                        extraction.cause ?: IllegalStateException(extraction.errorMessage),
                    )
                    val failed = processing.copy(
                        processingStatus = DocumentProcessingStatus.FAILED.name,
                        errorMessage = extraction.errorMessage,
                    )
                    documentDao.update(failed)
                    PdfImportResult.Failed(extraction.errorMessage)
                }
                is PdfExtractionResult.Success -> {
                    val classification = PdfImportStatus.classify(extraction.pages.map { it.text })
                    val updated = processing.copy(
                        pageCount = extraction.pageCount,
                        processingStatus = classification.status.name,
                        errorMessage = classification.errorMessage,
                    )
                    val chunks = if (classification.status == DocumentProcessingStatus.READY) {
                        extraction.pages.flatMap { page ->
                            TextChunker.chunk(page.pageNumber, page.text).map { chunk ->
                                DocumentChunkEntity(
                                    documentId = document.id,
                                    pageNumber = chunk.pageNumber,
                                    chunkIndex = chunk.chunkIndex,
                                    extractedText = chunk.extractedText,
                                )
                            }
                        }
                    } else {
                        emptyList()
                    }

                    if (classification.status == DocumentProcessingStatus.SCANNED_OR_EMPTY) {
                        val failureMessage = "On-device OCR did not recognize readable text in this document."
                        val failed = updated.copy(errorMessage = failureMessage)
                        Log.e(
                            "CampusBrainImport",
                            "Import failed for ${document.title}",
                            IllegalStateException(failureMessage),
                        )
                        database.withTransaction {
                            documentChunkDao.deleteForDocument(document.id)
                            documentDao.update(failed)
                        }
                        return PdfImportResult.Failed(failureMessage)
                    }

                    database.withTransaction {
                        documentChunkDao.deleteForDocument(document.id)
                        if (chunks.isNotEmpty()) documentChunkDao.insertAll(chunks)
                        documentDao.update(updated)
                    }
                    indexChunksBestEffort(documentChunkDao.getForDocument(document.id))
                    PdfImportResult.Imported(updated.toDomain())
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Log.e("CampusBrainImport", "Import failed for ${document.title}", failure)
            val failed = processing.copy(
                processingStatus = DocumentProcessingStatus.FAILED.name,
                errorMessage = failure.message ?: failure.javaClass.simpleName,
            )
            runCatching { documentDao.update(failed) }
            PdfImportResult.Failed(failed.errorMessage!!)
        }
    }

    private suspend fun indexChunksBestEffort(chunks: List<DocumentChunkEntity>) {
        for (chunk in chunks) {
            val vector = try {
                embeddingEngine.embed(chunk.extractedText)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return
            } ?: return

            try {
                chunkEmbeddingDao.upsert(
                    ChunkEmbeddingEntity(
                        chunkId = chunk.id,
                        modelName = MediaPipeTextEmbedder.MODEL_NAME,
                        dimensions = vector.size,
                        vectorBlob = VectorCodec.encode(vector),
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return
            }
        }
    }

    private fun resolvePreferredExtension(uri: Uri, displayName: String): String? {
        val mimeType = contentResolver.getType(uri)?.substringBefore(';')?.lowercase()
        if (mimeType == "application/pdf") return ".pdf"
        if (mimeType?.startsWith("image/") == true) {
            return when (mimeType) {
                "image/jpeg", "image/jpg" -> ".jpg"
                "image/png" -> ".png"
                "image/webp" -> ".webp"
                "image/heic", "image/heif" -> ".heic"
                "image/bmp", "image/x-ms-bmp" -> ".bmp"
                else -> extensionFromName(displayName)?.takeUnless { it == ".pdf" } ?: ".jpg"
            }
        }
        return extensionFromName(displayName)
            ?: extensionFromName(uri.lastPathSegment.orEmpty())
    }

    private fun extensionFromName(name: String): String? {
        val extension = name.substringAfterLast('.', "").substringBefore('?').lowercase()
        return extension.takeIf { it in SUPPORTED_DOCUMENT_EXTENSIONS }?.let { ".$it" }
    }

    private fun resolveDisplayName(uri: Uri): String {
        val projection = arrayOf(OpenableColumns.DISPLAY_NAME)
        val fromProvider = contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameColumn >= 0 && cursor.moveToFirst()) cursor.getString(nameColumn) else null
        }
        return fromProvider ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Untitled.pdf"
    }

    private companion object {
        val SUPPORTED_DOCUMENT_EXTENSIONS = setOf("pdf", "jpg", "jpeg", "png", "webp", "heic", "bmp")
    }
}

private fun DocumentEntity.toDomain(): AcademicDocument = AcademicDocument(
    id = id,
    title = title,
    filePath = filePath,
    contentHash = contentHash,
    category = DocumentCategory.valueOf(category),
    pageCount = pageCount,
    importedAt = importedAt,
    processingStatus = DocumentProcessingStatus.valueOf(processingStatus),
    errorMessage = errorMessage,
)

private fun DocumentSearchHit.toDomain(): DocumentSearchResult = DocumentSearchResult(
    chunkId = chunkId,
    documentId = documentId,
    documentTitle = documentTitle,
    pageNumber = pageNumber,
    snippet = snippet,
)
