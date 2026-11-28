package tech.krvnium.campusbrain.data.pdf

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PdfTextExtractor {
    suspend fun extract(file: File): PdfExtractionResult = withContext(Dispatchers.IO) {
        try {
            PDDocument.load(file).use { document ->
                val pages = (1..document.numberOfPages).map { pageNumber ->
                    val stripper = PDFTextStripper().apply {
                        setStartPage(pageNumber)
                        setEndPage(pageNumber)
                    }
                    PdfPageText(
                        pageNumber = pageNumber,
                        text = stripper.getText(document),
                    )
                }
                PdfExtractionResult.Success(
                    pageCount = document.numberOfPages,
                    pages = pages,
                )
            }
        } catch (_: InvalidPasswordException) {
            PdfExtractionResult.Failure("This PDF is password-protected and cannot be read.")
        } catch (_: IOException) {
            PdfExtractionResult.Failure("Could not read this PDF. It may be damaged or incomplete.")
        } catch (failure: IllegalArgumentException) {
            PdfExtractionResult.Failure(
                failure.message?.takeIf(String::isNotBlank)
                    ?: "Could not read this PDF. It may be damaged or incomplete.",
            )
        }
    }
}
