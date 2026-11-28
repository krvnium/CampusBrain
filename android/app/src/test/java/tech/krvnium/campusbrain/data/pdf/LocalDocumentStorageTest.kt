package tech.krvnium.campusbrain.data.pdf

import java.io.ByteArrayInputStream
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalDocumentStorageTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val storage = LocalDocumentStorage()

    @Test
    fun stagesBytesAndPromotesToGeneratedPdfPath() {
        val directory = temporaryFolder.newFolder("documents")
        val bytes = ByteArray(24_000) { (it % 239).toByte() }

        val staged = storage.stage(ByteArrayInputStream(bytes), "exam notice.pdf", directory)

        assertTrue(staged.temporaryFile.isFile)
        assertEquals("exam notice.pdf", staged.displayName)
        assertEquals(expectedSha256(bytes), staged.contentHash)

        val finalFile = storage.promote(staged)
        assertFalse(staged.temporaryFile.exists())
        assertEquals("pdf", finalFile.extension)
        assertEquals(bytes.toList(), finalFile.readBytes().toList())
    }

    @Test
    fun duplicateBytesHaveTheSameHashAndDiscardRemovesTheirStagedCopy() {
        val directory = temporaryFolder.newFolder("documents")
        val content = "same local PDF bytes".toByteArray()
        val first = storage.stage(ByteArrayInputStream(content), "first.pdf", directory)
        val duplicate = storage.stage(ByteArrayInputStream(content), "copy.pdf", directory)
        val different = storage.stage(ByteArrayInputStream("other".toByteArray()), "other.pdf", directory)

        assertEquals(first.contentHash, duplicate.contentHash)
        assertNotEquals(first.contentHash, different.contentHash)
        assertTrue(duplicate.temporaryFile.exists())

        storage.discard(duplicate)

        assertFalse(duplicate.temporaryFile.exists())
        storage.discard(first)
        storage.discard(different)
    }

    private fun expectedSha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
            "%02x".format(it.toInt() and 0xff)
        }
}
