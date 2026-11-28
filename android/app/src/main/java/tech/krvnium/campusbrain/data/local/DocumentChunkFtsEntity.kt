package tech.krvnium.campusbrain.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4

@Fts4(contentEntity = DocumentChunkEntity::class)
@Entity(tableName = "document_chunks_fts")
data class DocumentChunkFtsEntity(
    @ColumnInfo(name = "extractedText") val extractedText: String,
)
