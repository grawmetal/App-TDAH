package app.insistente.routine

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Una rutina (por ejemplo "Medicinas de la noche") que suena todos los días a la misma hora.
 * Si [everyHours] no es 0, se repite: por ejemplo cada 12 horas desde las 8:00 (8:00 y 20:00).
 */
@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val hour: Int,
    val minute: Int,
    /** Cada cuántas horas se repite en el día. 0 = una vez al día. */
    val everyHours: Int = 0,
    /** Se puede pausar con "No estoy en casa" y vuelve al llegar al Wi-Fi de casa. */
    val canPauseNotHome: Boolean = false,
    val pausedUntilHome: Boolean = false,
    /** La toma en que se pausó (para no sonar en la siguiente por algo de la anterior). */
    val pausedDay: Long? = null,
    val enabled: Boolean = true,
    /**
     * La toma en que dijiste "Voy a tomarla". En esa toma, la rutina vuelve en unos minutos
     * a preguntar "¿Ya la tomaste?" en vez de pedirte que empieces.
     */
    val goingSlot: Long? = null,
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

/**
 * Marca de un elemento en una toma: "Tomada" o "Hoy no la tomo", con su hora.
 * [routineDay] guarda la toma (ver [routineSlot]): el día, o el minuto de la toma si se repite.
 */
@Entity(tableName = "routine_logs")
data class RoutineLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long,
    val routineDay: Long,
    val outcome: Outcome,
    val at: Long,
)
