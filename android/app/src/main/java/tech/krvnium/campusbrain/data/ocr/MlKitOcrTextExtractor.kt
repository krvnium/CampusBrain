package tech.krvnium.campusbrain.data.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import tech.krvnium.campusbrain.domain.documents.OcrTextExtractor

class MlKitOcrTextExtractor(context: Context) : OcrTextExtractor {
    private val appContext = context.applicationContext
    private val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    override suspend fun extractTextFromImageFile(file: File): String {
        val image = try {
            InputImage.fromFilePath(appContext, Uri.fromFile(file))
        } catch (filePathFailure: Exception) {
            val bitmap = BitmapFactory.decodeFile(file.absolutePath)
                ?: throw IllegalArgumentException(
                    "Could not decode image file ${file.name}.",
                    filePathFailure,
                )
            return try {
                recognize(InputImage.fromBitmap(bitmap, 0))
            } finally {
                bitmap.recycle()
            }
        }
        return recognize(image)
    }

    override suspend fun extractTextFromImageBytes(imageBytes: ByteArray): String {
        val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
            ?: throw IllegalArgumentException("Could not decode the rendered PDF page.")
        return try {
            recognize(InputImage.fromBitmap(bitmap, 0))
        } finally {
            bitmap.recycle()
        }
    }

    private suspend fun recognize(image: InputImage): String = suspendCancellableCoroutine { continuation ->
        textRecognizer.process(image)
            .addOnSuccessListener { result ->
                if (continuation.isActive) continuation.resume(result.text)
            }
            .addOnFailureListener { failure ->
                if (continuation.isActive) continuation.resumeWithException(failure)
            }
    }
}
