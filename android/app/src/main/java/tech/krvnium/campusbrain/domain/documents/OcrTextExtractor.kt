package tech.krvnium.campusbrain.domain.documents

import java.io.File

interface OcrTextExtractor {
    suspend fun extractTextFromImageFile(file: File): String

    suspend fun extractTextFromImageBytes(imageBytes: ByteArray): String
}
