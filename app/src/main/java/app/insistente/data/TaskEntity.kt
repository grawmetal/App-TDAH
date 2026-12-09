package app.insistente.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import app.insistente.alarm.Level

/** Por qué me importa la tarea. */
enum class Reason { MONEY, CLIENT, BAND, BELONGINGS, OTHER }

enum class TaskStatus { PENDING, IN_PROGRESS, WAITING, TO_CONFIRM, DONE }

/** Cuánto tardo. */
enum class Duration(val minutes: Int) { MIN_15(15), HOUR_1(60), AFTERNOON(240) }

/** Qué tanto insiste la alarma. */
enum class Intensity { SOFT, MEDIUM, STRONG }

/**
 * Una tarea. Solo el título es obligatorio.
 * Todos los tiempos son milisegundos desde 1970 (epoch millis).
 */
@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val reason: Reason? = null,
    val duration: Duration? = null,
    val dueAt: Long? = null,
    val nextStep: String? = null,
    val important: Boolean = false,
    val status: TaskStatus = TaskStatus.PENDING,
    val waitingFor: String? = null,
    val followUpAt: Long? = null,
    val confirmAt: Long? = null,
    val proofUri: String? = null,
    val lastNudgedAt: Long? = null,
    val createdAt: Long,
    /** Nivel de alarma en el que va ahora (null = no está sonando). */
    val alertLevel: Level? = null,
)

/** Historial corto de avances de una tarea. */
@Entity(tableName = "progress")
data class ProgressEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val at: Long,
    val note: String,
)
