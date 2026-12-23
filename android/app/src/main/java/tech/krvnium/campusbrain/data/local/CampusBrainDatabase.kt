package tech.krvnium.campusbrain.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DocumentEntity::class,
        DocumentChunkEntity::class,
        ChunkEmbeddingEntity::class,
        DocumentChunkFtsEntity::class,
        TaskEntity::class,
        SubjectEntity::class,
        AttendanceRecordEntity::class,
        ImportedMessageEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class CampusBrainDatabase : RoomDatabase() {
    abstract fun chunkEmbeddingDao(): ChunkEmbeddingDao

    abstract fun documentDao(): DocumentDao
    abstract fun documentChunkDao(): DocumentChunkDao
    abstract fun subjectDao(): SubjectDao
    abstract fun attendanceRecordDao(): AttendanceRecordDao
    abstract fun taskDao(): TaskDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `chunk_embeddings` (
                        `chunkId` INTEGER NOT NULL,
                        `modelName` TEXT NOT NULL,
                        `dimensions` INTEGER NOT NULL,
                        `vectorBlob` BLOB NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`chunkId`),
                        FOREIGN KEY(`chunkId`) REFERENCES `document_chunks`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
            }
        }
    }
}
