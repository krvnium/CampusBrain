package tech.krvnium.campusbrain.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String? = null,
    val dueDateEpoch: Long? = null,
    val rawDateText: String? = null,
    val sourceReference: String? = null,
    val status: String,
    val confirmationStatus: String,
    val reminderPreference: String,
)
