package tech.krvnium.campusbrain.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "chunk_embeddings",
    foreignKeys = [
        ForeignKey(
            entity = DocumentChunkEntity::class,
            parentColumns = ["id"],
            childColumns = ["chunkId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ChunkEmbeddingEntity(
    @PrimaryKey val chunkId: Long,
    val modelName: String,
    val dimensions: Int,
    val vectorBlob: ByteArray,
    val updatedAt: Long,
)
