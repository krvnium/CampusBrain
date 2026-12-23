package tech.krvnium.campusbrain.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentChunkDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(chunks: List<DocumentChunkEntity>): List<Long>

    @Query("SELECT * FROM document_chunks WHERE documentId = :documentId ORDER BY pageNumber, chunkIndex")
    suspend fun getForDocument(documentId: Long): List<DocumentChunkEntity>

    @Query(
        """
        SELECT * FROM document_chunks
        WHERE documentId = :documentId AND pageNumber = :pageNumber
        ORDER BY chunkIndex
        """,
    )
    suspend fun getForPage(documentId: Long, pageNumber: Int): List<DocumentChunkEntity>

    @Query("DELETE FROM document_chunks WHERE documentId = :documentId")
    suspend fun deleteForDocument(documentId: Long)

    @Query(
        """
        SELECT
            document_chunks.id AS chunkId,
            document_chunks.documentId AS documentId,
            documents.title AS documentTitle,
            document_chunks.pageNumber AS pageNumber,
            snippet(document_chunks_fts, 0, '', '', '…', 18) AS snippet
        FROM document_chunks_fts
        INNER JOIN document_chunks
            ON document_chunks.id = document_chunks_fts.rowid
        INNER JOIN documents
            ON documents.id = document_chunks.documentId
        WHERE document_chunks_fts MATCH :matchQuery
            AND (:category IS NULL OR documents.category = :category)
        ORDER BY documents.importedAt DESC, document_chunks.pageNumber ASC, document_chunks.chunkIndex ASC
        """,
    )
    fun search(matchQuery: String, category: String?): Flow<List<DocumentSearchHit>>

    @Query(
        """
        SELECT
            document_chunks.id AS chunkId,
            document_chunks.documentId AS documentId,
            documents.title AS documentTitle,
            document_chunks.pageNumber AS pageNumber,
            document_chunks.extractedText AS snippet
        FROM document_chunks_fts
        INNER JOIN document_chunks
            ON document_chunks.id = document_chunks_fts.rowid
        INNER JOIN documents
            ON documents.id = document_chunks.documentId
        WHERE document_chunks_fts MATCH :matchQuery
        ORDER BY documents.importedAt DESC, document_chunks.pageNumber ASC, document_chunks.chunkIndex ASC
        """,
    )
    suspend fun searchForRetrieval(matchQuery: String): List<DocumentSearchHit>
}
