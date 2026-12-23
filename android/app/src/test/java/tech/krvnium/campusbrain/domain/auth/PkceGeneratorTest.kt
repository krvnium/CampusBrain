package tech.krvnium.campusbrain.domain.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PkceGeneratorTest {
    @Test
    fun challengeForMatchesRfc7636S256Vector() {
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"

        val actual = PkceGenerator.challengeFor(verifier)
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", actual)
    }

    @Test
    fun generatedVerifierEncodes64RandomBytesAsUrlSafeBase64WithoutPadding() {
        val verifier = PkceGenerator.generateVerifier()

        assertEquals(86, verifier.length)
        assertTrue(verifier.matches(Regex("^[A-Za-z0-9_-]+$")))
        assertFalse(verifier.contains('='))
        assertEquals(86, PkceGenerator.generateVerifier().length)
    }
}
