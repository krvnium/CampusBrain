package tech.krvnium.campusbrain.domain.documents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FtsQuerySanitizerTest {
    @Test
    fun wrapsTermsAndSplitsHyphenatedInput() {
        assertEquals(
            "\"mid\" AND \"semester\" AND \"exam\"",
            FtsQuerySanitizer.sanitize("mid-semester exam"),
        )
    }

    @Test
    fun queryOperatorsAndQuotesAreTreatedAsOrdinarySearchTerms() {
        assertEquals(
            "\"OR\" AND \"notice\" AND \"final\"",
            FtsQuerySanitizer.sanitize("OR notice \"final\""),
        )
    }

    @Test
    fun retainsUnicodeWords() {
        assertEquals("\"École\" AND \"हिंदी\"", FtsQuerySanitizer.sanitize("École हिंदी"))
    }

    @Test
    fun punctuationOnlyInputReturnsNull() {
        assertNull(FtsQuerySanitizer.sanitize("--- !!! \"\""))
    }
}
