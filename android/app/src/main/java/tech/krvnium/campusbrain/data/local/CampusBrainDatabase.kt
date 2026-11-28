package tech.krvnium.campusbrain.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        DocumentEntity::class,
        DocumentChunkEntity::class,
        DocumentChunkFtsEntity::class,
        TaskEntity::class,
        SubjectEntity::class,
        AttendanceRecordEntity::class,
        ImportedMessageEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class CampusBrainDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun documentChunkDao(): DocumentChunkDao
    abstract fun subjectDao(): SubjectDao
    abstract fun attendanceRecordDao(): AttendanceRecordDao
    abstract fun taskDao(): TaskDao
}
