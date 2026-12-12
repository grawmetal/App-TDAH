package app.insistente.day

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Una cosa de "Tu día": lo que quieres hacer HOY.
 * [day] = el día (número de días desde 1970, LocalDate.toEpochDay()).
 */
@Entity(tableName = "day_items")
data class DayItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: Long,
    val title: String,
    val doneAt: Long? = null,
    val createdAt: Long,
)

@Dao
interface DayDao {
    @Insert suspend fun insert(item: DayItem): Long
    @Update suspend fun update(item: DayItem)
    @Delete suspend fun delete(item: DayItem)

    @Query("SELECT * FROM day_items WHERE day = :day ORDER BY createdAt")
    fun observeDay(day: Long): Flow<List<DayItem>>

    @Query("SELECT * FROM day_items WHERE day = :day ORDER BY createdAt")
    suspend fun forDay(day: Long): List<DayItem>

    /** Lo que quedó sin hacer en días anteriores a [day]. */
    @Query("SELECT * FROM day_items WHERE day < :day AND doneAt IS NULL")
    suspend fun undoneBefore(day: Long): List<DayItem>

    /** Lo de días pasados ya no se usa: se borra (lo pendiente ya pasó a Mis tareas). */
    @Query("DELETE FROM day_items WHERE day < :day")
    suspend fun deleteBefore(day: Long)
}
