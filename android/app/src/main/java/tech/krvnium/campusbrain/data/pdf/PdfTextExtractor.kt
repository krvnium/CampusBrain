package tech.krvnium.campusbrain.data.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tech.krvnium.campusbrain.domain.documents.OcrTextExtractor
import kotlin.math.roundToInt

class PdfTextExtractor(
    private val ocrTextExtractor: OcrTextExtractor? = null,
) {
    suspend fun extract(file: File): PdfExtractionResult = withContext(Dispatchers.IO) {
        try {
            if (file.extension.lowercase() in IMAGE_EXTENSIONS) {
                val ocr = ocrTextExtractor
                    ?: throw IllegalStateException("Offline image OCR is not configured.")
                return@withContext PdfExtractionResult.Success(
                    pageCount = 1,
                    pages = listOf(PdfPageText(1, ocr.extractTextFromImageFile(file))),
                )
            }

            val extractedPages = PDDocument.load(file).use { document ->
                (1..document.numberOfPages).map { pageNumber ->
                    val stripper = PDFTextStripper().apply {
                        setStartPage(pageNumber)
                        setEndPage(pageNumber)
                    }
                    PdfPageText(
                        pageNumber = pageNumber,
                        text = stripper.getText(document),
                    )
                }
            }
            val ocr = ocrTextExtractor
            if (ocr == null || extractedPages.none { it.text.trim().length < MIN_PDF_TEXT_CHARS }) {
                return@withContext PdfExtractionResult.Success(extractedPages.size, extractedPages)
            }

            val pagesWithOcr = extractScannedPages(file, extractedPages, ocr)
            PdfExtractionResult.Success(extractedPages.size, pagesWithOcr)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: InvalidPasswordException) {
            PdfExtractionResult.Failure(
                "This PDF is password-protected and cannot be read.",
                failure,
            )
        } catch (failure: IOException) {
            PdfExtractionResult.Failure(
                failure.message?.takeIf(String::isNotBlank) ?: "Could not read the selected file.",
                failure,
            )
        } catch (failure: Exception) {
            PdfExtractionResult.Failure(
                failure.message?.takeIf(String::isNotBlank) ?: failure.javaClass.simpleName,
                failure,
            )
        }
    }

    private suspend fun extractScannedPages(
        file: File,
        textPages: List<PdfPageText>,
        ocr: OcrTextExtractor,
    ): List<PdfPageText> {
        val pages = textPages.toMutableList()
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                for (index in 0 until minOf(renderer.pageCount, pages.size)) {
                    if (pages[index].text.trim().length >= MIN_PDF_TEXT_CHARS) continue

                    val page = renderer.openPage(index)
                    try {
                        val scale = minOf(1f, MAX_RENDER_WIDTH.toFloat() / page.width.coerceAtLeast(1))
                        val width = (page.width * scale).roundToInt().coerceAtLeast(1)
                        val height = (page.height * scale).roundToInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        try {
                            bitmap.eraseColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val imageBytes = ByteArrayOutputStream().use { output ->
                                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                                    throw IOException("Could not encode the rendered PDF page for OCR.")
                                }
                                output.toByteArray()
                            }
                            pages[index] = pages[index].copy(text = ocr.extractTextFromImageBytes(imageBytes))
                        } finally {
                            bitmap.recycle()
                        }
                    } finally {
                        page.close()
                    }
                }
            }
        }
        return pages
    }

    private companion object {
        const val MIN_PDF_TEXT_CHARS = 20
        const val MAX_RENDER_WIDTH = 1600
        val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "heic", "bmp")
    }
}
