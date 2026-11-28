package tech.krvnium.campusbrain.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "imported_messages",
    indices = [Index(value = ["providerMessageId"], unique = true)],
)
data class ImportedMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val providerMessageId: String,
    val sender: String,
    val subject: String,
    val receivedAt: Long,
    val extractedContent: String,
    val processingStatus: String,
)
