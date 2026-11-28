package tech.krvnium.campusbrain.domain.documents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PdfImportStatusTest {
    @Test
    fun validTextProducesReadyStatus() {
        val result = PdfImportStatus.classify(listOf("", "Exam schedule"))

        assertEquals(DocumentProcessingStatus.READY, result.status)
        assertNull(result.errorMessage)
    }

    @Test
    fun noExtractableTextUsesScannedOrEmptyStatusAndExactMessage() {
        val result = PdfImportStatus.classify(listOf("", " \n ", "\t"))

        assertEquals(DocumentProcessingStatus.SCANNED_OR_EMPTY, result.status)
        assertEquals(
            "Scanned or image-only PDF detected; OCR/vision extraction required",
            result.errorMessage,
        )
    }

    @Test
    fun parserFailureUsesDistinctFailedStatus() {
        val result = PdfImportStatus.failed("The PDF could not be opened.")

        assertEquals(DocumentProcessingStatus.FAILED, result.status)
        assertEquals("The PDF could not be opened.", result.errorMessage)
    }
}
