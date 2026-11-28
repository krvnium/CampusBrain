package tech.krvnium.campusbrain.domain.documents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextChunkerTest {
    @Test
    fun shortTextProducesOneOneBasedChunkForItsPhysicalPage() {
        val chunks = TextChunker.chunk(pageNumber = 4, text = "Course notice")

        assertEquals(1, chunks.size)
        assertEquals(4, chunks.single().pageNumber)
        assertEquals(1, chunks.single().chunkIndex)
        assertEquals("Course notice", chunks.single().extractedText)
    }

    @Test
    fun longTextOverlapsAndReassemblesWithoutDuplicateCharacters() {
        val text = "0123456789".repeat(240)
        val chunks = TextChunker.chunk(pageNumber = 7, text = text)

        assertEquals(listOf(1, 2, 3), chunks.map { it.chunkIndex })
        assertTrue(chunks.all { it.pageNumber == 7 })
        assertEquals(listOf(1200, 1200, 400), chunks.map { it.extractedText.length })
        assertEquals(text.substring(1000, 2200), chunks[1].extractedText)
        assertEquals(text, TextChunker.reassemble(chunks))
    }

    @Test
    fun blankPageProducesNoChunksAndDoesNotInventPageNumbers() {
        assertTrue(TextChunker.chunk(pageNumber = 2, text = "  \n\t").isEmpty())
    }
}
