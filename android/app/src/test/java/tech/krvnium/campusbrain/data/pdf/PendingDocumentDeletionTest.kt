package tech.krvnium.campusbrain.data.pdf

import java.io.ByteArrayInputStream
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PendingDocumentDeletionTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val storage = LocalDocumentStorage()

    @Test
    fun stagedDeleteCanRestoreFileWhenDatabaseDeleteFails() {
        val directory = temporaryFolder.newFolder("documents")
        val staged = storage.stage(ByteArrayInputStream(byteArrayOf(1, 2, 3)), "notice.pdf", directory)
        val stored = storage.promote(staged)

        val pending = storage.stageForDeletion(stored, directory)
        assertFalse(stored.exists())
        assertTrue(pending.pendingFile.isFile)

        storage.restore(pending)

        assertTrue(stored.isFile)
        assertFalse(pending.pendingFile.exists())
    }

    @Test
    fun stagedDeleteCanBeFinalizedAfterDatabaseDeleteSucceeds() {
        val directory = temporaryFolder.newFolder("documents")
        val staged = storage.stage(ByteArrayInputStream(byteArrayOf(4, 5, 6)), "notice.pdf", directory)
        val stored = storage.promote(staged)
        val pending = storage.stageForDeletion(stored, directory)

        storage.finalizeDeletion(pending)

        assertFalse(stored.exists())
        assertFalse(pending.pendingFile.exists())
    }
}
