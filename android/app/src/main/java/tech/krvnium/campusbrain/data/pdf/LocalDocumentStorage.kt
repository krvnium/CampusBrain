package tech.krvnium.campusbrain.data.pdf

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import tech.krvnium.campusbrain.domain.documents.Sha256ContentHasher

class StagedPdf internal constructor(
    val temporaryFile: File,
    val displayName: String,
    val contentHash: String,
)

class PendingDocumentDeletion internal constructor(
    val originalFile: File,
    val pendingFile: File,
)

class LocalDocumentStorage {
    fun stage(input: InputStream, displayName: String, documentsDirectory: File): StagedPdf {
        if (!documentsDirectory.exists() && !documentsDirectory.mkdirs()) {
            throw IOException("Could not create the local documents directory.")
        }
        if (!documentsDirectory.isDirectory) {
            throw IOException("The local documents path is not a directory.")
        }

        val temporaryFile = File.createTempFile("import-", ".part", documentsDirectory)
        try {
            val contentHash = input.use { source ->
                FileOutputStream(temporaryFile).use { destination ->
                    Sha256ContentHasher.copyAndHash(source, destination)
                }
            }
            return StagedPdf(
                temporaryFile = temporaryFile,
                displayName = displayName.toSafeDisplayName(),
                contentHash = contentHash,
            )
        } catch (failure: Throwable) {
            temporaryFile.delete()
            throw failure
        }
    }

    fun promote(stagedPdf: StagedPdf): File {
        val parent = stagedPdf.temporaryFile.canonicalFile.parentFile
            ?: throw IOException("The staged PDF has no parent directory.")
        val finalFile = File(parent, "${UUID.randomUUID()}.pdf")
        if (!stagedPdf.temporaryFile.renameTo(finalFile)) {
            throw IOException("Could not move the staged PDF into local storage.")
        }
        return finalFile
    }

    fun discard(stagedPdf: StagedPdf) {
        if (stagedPdf.temporaryFile.exists() && !stagedPdf.temporaryFile.delete()) {
            throw IOException("Could not remove the temporary PDF copy.")
        }
    }

    fun deleteStored(file: File, documentsDirectory: File) {
        val directory = documentsDirectory.canonicalFile
        val storedFile = file.canonicalFile
        if (storedFile.parentFile != directory) {
            throw IOException("Refusing to delete a file outside local document storage.")
        }
        if (storedFile.exists() && !storedFile.delete()) {
            throw IOException("Could not remove the stored PDF.")
        }
    }

    fun stageForDeletion(file: File, documentsDirectory: File): PendingDocumentDeletion {
        val directory = documentsDirectory.canonicalFile
        val storedFile = file.canonicalFile
        if (storedFile.parentFile != directory) {
            throw IOException("Refusing to delete a file outside local document storage.")
        }
        if (!storedFile.isFile) {
            throw IOException("The stored PDF is missing or is not a regular file.")
        }

        val pendingFile = File(directory, ".delete-${UUID.randomUUID()}.pending")
        if (!storedFile.renameTo(pendingFile)) {
            throw IOException("Could not stage the PDF for deletion.")
        }
        return PendingDocumentDeletion(storedFile, pendingFile)
    }

    fun restore(pendingDeletion: PendingDocumentDeletion) {
        if (!pendingDeletion.pendingFile.exists()) return
        if (!pendingDeletion.pendingFile.renameTo(pendingDeletion.originalFile)) {
            throw IOException("Could not restore the PDF after the database delete failed.")
        }
    }

    fun finalizeDeletion(pendingDeletion: PendingDocumentDeletion) {
        if (pendingDeletion.pendingFile.exists() && !pendingDeletion.pendingFile.delete()) {
            throw IOException("Could not remove the staged PDF after deleting its database row.")
        }
    }

    private fun String.toSafeDisplayName(): String =
        substringAfterLast('/').substringAfterLast('\\').trim().ifBlank { "Untitled.pdf" }
}
