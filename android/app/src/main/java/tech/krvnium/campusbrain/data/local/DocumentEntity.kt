package tech.krvnium.campusbrain.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "documents",
    indices = [Index(value = ["contentHash"], unique = true)],
)
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val filePath: String,
    val contentHash: String,
    val category: String,
    val pageCount: Int,
    val importedAt: Long,
    val processingStatus: String,
    val errorMessage: String? = null,
)
