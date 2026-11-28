package tech.krvnium.campusbrain.domain.documents

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class Sha256ContentHasherTest {
    @Test
    fun matchesKnownSha256Digest() {
        val digest = Sha256ContentHasher.hash(ByteArrayInputStream("abc".toByteArray()))

        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            digest,
        )
    }

    @Test
    fun identicalContentHasIdenticalHashAndDifferentContentDoesNot() {
        val first = "same PDF bytes".toByteArray()
        val second = "same PDF bytes".toByteArray()
        val other = "different PDF bytes".toByteArray()

        assertEquals(hash(first), hash(second))
        assertNotEquals(hash(first), hash(other))
    }

    @Test
    fun copyAndHashStreamsBytesWithoutChangingThem() {
        val source = "streamed document".toByteArray()
        val destination = ByteArrayOutputStream()

        val digest = Sha256ContentHasher.copyAndHash(ByteArrayInputStream(source), destination)

        assertEquals(source.toList(), destination.toByteArray().toList())
        assertEquals(hash(source), digest)
    }

    private fun hash(bytes: ByteArray): String =
        Sha256ContentHasher.hash(ByteArrayInputStream(bytes))
}
