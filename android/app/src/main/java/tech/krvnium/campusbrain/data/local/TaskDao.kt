package tech.krvnium.campusbrain.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("""
        SELECT * FROM tasks
        WHERE confirmationStatus = 'CONFIRMED'
        ORDER BY status ASC, dueDateEpoch IS NULL ASC, dueDateEpoch ASC, id ASC
    """)
    fun observeConfirmed(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE confirmationStatus = 'PENDING_CONFIRMATION' ORDER BY dueDateEpoch IS NULL ASC, dueDateEpoch ASC, id ASC")
    fun observePendingConfirmation(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE status != 'COMPLETED' AND status != 'DISMISSED' AND confirmationStatus = 'CONFIRMED'")
    suspend fun getActiveConfirmed(): List<TaskEntity>

    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Delete
    suspend fun delete(task: TaskEntity)
}
