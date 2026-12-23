package tech.krvnium.campusbrain.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface ChunkEmbeddingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(embedding: ChunkEmbeddingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(embeddings: List<ChunkEmbeddingEntity>)

    @Query(
        """
        SELECT
            chunk_embeddings.chunkId AS chunkId,
            document_chunks.documentId AS documentId,
            documents.title AS documentTitle,
            document_chunks.pageNumber AS pageNumber,
            document_chunks.extractedText AS text,
            chunk_embeddings.modelName AS modelName,
            chunk_embeddings.dimensions AS dimensions,
            chunk_embeddings.vectorBlob AS vectorBlob
        FROM chunk_embeddings
        INNER JOIN document_chunks ON document_chunks.id = chunk_embeddings.chunkId
        INNER JOIN documents ON documents.id = document_chunks.documentId
        ORDER BY chunk_embeddings.chunkId
        """,
    )
    suspend fun loadJoinedWithChunks(): List<EmbeddedChunkSearchRow>

    @Query(
        """
        SELECT document_chunks.*
        FROM document_chunks
        LEFT JOIN chunk_embeddings ON chunk_embeddings.chunkId = document_chunks.id
        WHERE chunk_embeddings.chunkId IS NULL
        ORDER BY document_chunks.documentId, document_chunks.pageNumber, document_chunks.chunkIndex
        """,
    )
    suspend fun findChunksMissingEmbeddings(): List<DocumentChunkEntity>
}
