package tech.krvnium.campusbrain.data.pdf

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import tech.krvnium.campusbrain.domain.documents.Sha256ContentHasher

class StagedPdf internal constructor(
    val temporaryFile: File,
    val displayName: String,
    val contentHash: String,
    val fileExtension: String,
)

class PendingDocumentDeletion internal constructor(
    val originalFile: File,
    val pendingFile: File,
)

class LocalDocumentStorage {
    fun stage(input: InputStream, displayName: String, documentsDirectory: File): StagedPdf =
        stage(input, displayName, documentsDirectory, ".pdf")

    fun stage(
        input: InputStream,
        displayName: String,
        documentsDirectory: File,
        preferredExtension: String?,
    ): StagedPdf {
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
                fileExtension = preferredExtension?.toSafeExtension()
                    ?: temporaryFile.detectFileExtension(),
            )
        } catch (failure: Throwable) {
            temporaryFile.delete()
            throw failure
        }
    }

    fun promote(stagedPdf: StagedPdf): File {
        val parent = stagedPdf.temporaryFile.canonicalFile.parentFile
            ?: throw IOException("The staged PDF has no parent directory.")
        val finalFile = File(parent, "${UUID.randomUUID()}${stagedPdf.fileExtension}")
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

    private fun String.toSafeExtension(): String {
        val extension = lowercase().removePrefix(".")
        return if (extension in SUPPORTED_EXTENSIONS) ".$extension" else ".jpg"
    }

    private fun File.detectFileExtension(): String {
        val header = FileInputStream(this).use { input ->
            val bytes = ByteArray(12)
            var length = 0
            while (length < bytes.size) {
                val count = input.read(bytes, length, bytes.size - length)
                if (count <= 0) break
                length += count
            }
            bytes.copyOf(length)
        }
        return when {
            header.startsWith(PDF_HEADER) -> ".pdf"
            header.startsWith(PNG_HEADER) -> ".png"
            header.startsWith(JPEG_HEADER) -> ".jpg"
            header.startsWith(BMP_HEADER) -> ".bmp"
            header.size >= 12 && header.startsWith(RIFF_HEADER) &&
                header.copyOfRange(8, 12).contentEquals(WEBP_HEADER) -> ".webp"
            header.size >= 12 && header.copyOfRange(4, 8).contentEquals(FTYP_HEADER) -> {
                val brand = String(header, 8, 4, Charsets.US_ASCII)
                if (brand.startsWith("hei") || brand == "mif1" || brand == "msf1") ".heic" else ".jpg"
            }
            else -> ".jpg"
        }
    }

    private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
        size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

    private companion object {
        val SUPPORTED_EXTENSIONS = setOf("pdf", "jpg", "jpeg", "png", "webp", "heic", "bmp")
        val PDF_HEADER = "%PDF".toByteArray(Charsets.US_ASCII)
        val PNG_HEADER = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)
        val JPEG_HEADER = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
        val BMP_HEADER = "BM".toByteArray(Charsets.US_ASCII)
        val RIFF_HEADER = "RIFF".toByteArray(Charsets.US_ASCII)
        val WEBP_HEADER = "WEBP".toByteArray(Charsets.US_ASCII)
        val FTYP_HEADER = "ftyp".toByteArray(Charsets.US_ASCII)
    }
}
