package app.insistente.routine

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RoutineDao {
    @Insert
    suspend fun insert(r: RoutineEntity): Long

    @Update
    suspend fun update(r: RoutineEntity)

    @Query("SELECT * FROM routines WHERE id = :id")
    suspend fun byId(id: Long): RoutineEntity?

    @Query("SELECT * FROM routines ORDER BY hour, minute")
    suspend fun all(): List<RoutineEntity>

    @Query("SELECT * FROM routines ORDER BY hour, minute")
    fun observeAll(): Flow<List<RoutineEntity>>

    @Query("SELECT * FROM routine_items WHERE routineId = :routineId ORDER BY id")
    suspend fun items(routineId: Long): List<RoutineItem>

    @Query("SELECT * FROM routine_items ORDER BY id")
    fun observeItems(): Flow<List<RoutineItem>>

    @Insert
    suspend fun insertItems(items: List<RoutineItem>)

    @Query("DELETE FROM routine_items WHERE routineId = :routineId")
    suspend fun deleteItems(routineId: Long)

    @Query("DELETE FROM routine_items WHERE id IN (:ids)")
    suspend fun deleteItemsById(ids: List<Long>)

    @Query("DELETE FROM routines WHERE id = :id")
    suspend fun deleteRoutine(id: Long)

    @Query("SELECT * FROM routine_logs WHERE routineDay = :day")
    suspend fun logs(day: Long): List<RoutineLog>

    @Query("SELECT * FROM routine_logs WHERE routineDay = :day")
    fun observeLogs(day: Long): Flow<List<RoutineLog>>

    @Insert
    suspend fun insertLog(log: RoutineLog)

    /** Guarda la rutina y reemplaza sus elementos. Devuelve el id de la rutina. */
    @Transaction
    suspend fun save(r: RoutineEntity, itemNames: List<String>): Long {
        val id = if (r.id == 0L) insert(r) else { update(r); r.id }
        // Los elementos que no cambiaron conservan su id (y sus marcas de hoy).
        val diff = diffItems(items(id), itemNames, id)
        if (diff.toDelete.isNotEmpty()) deleteItemsById(diff.toDelete.map { it.id })
        if (diff.toInsert.isNotEmpty()) insertItems(diff.toInsert)
        return id
    }

    @Transaction
    suspend fun delete(id: Long) {
        deleteItems(id)
        deleteRoutine(id)
    }
}
