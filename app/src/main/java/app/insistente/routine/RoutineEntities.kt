package app.insistente.routine

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Una rutina (por ejemplo "Medicinas de la noche") que suena todos los días a la misma hora. */
@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val hour: Int,
    val minute: Int,
    /** Se puede pausar con "No estoy en casa" y vuelve al llegar al Wi-Fi de casa. */
    val canPauseNotHome: Boolean = false,
    val pausedUntilHome: Boolean = false,
    /** El día de rutina en que se pausó (para no sonar al día siguiente por algo de ayer). */
    val pausedDay: Long? = null,
    val enabled: Boolean = true,
    /** Escalón de alarma en el que va hoy (null = no está sonando). */
    val alertLevel: String? = null,
)

/** Un elemento de la rutina. El nombre lo escribe la persona; la app no sugiere nada. */
@Entity(tableName = "routine_items")
data class RoutineItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long,
    val name: String,
)

enum class Outcome { TAKEN, SKIPPED }

/** Marca de un elemento en un día: "Tomada" o "Hoy no la tomo", con su hora. */
@Entity(tableName = "routine_logs")
data class RoutineLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long,
    val routineDay: Long,
    val outcome: Outcome,
    val at: Long,
)
