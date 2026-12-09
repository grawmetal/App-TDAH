package app.insistente.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Delete
    suspend fun delete(task: TaskEntity)

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun byId(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks")
    suspend fun all(): List<TaskEntity>

    /** Sube el nivel de alarma solo si la tarea sigue pendiente. Devuelve 0 si ya la respondiste. */
    @Query("UPDATE tasks SET alertLevel = :level WHERE id = :id AND status = 'PENDING'")
    suspend fun setAlertLevelIfPending(id: Long, level: String): Int

    @Insert
    suspend fun addProgress(entry: ProgressEntry)
}
