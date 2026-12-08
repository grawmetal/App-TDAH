package app.insistente.alarm

import app.insistente.data.Intensity

/** Escalones de la alarma, de más suave a más insistente. */
enum class Level { NOTIFY, LOUD, FULLSCREEN, REPEAT }

/** Un escalón y cuánto esperar desde el escalón anterior. */
data class EscalationStep(val level: Level, val delayMs: Long)

/**
 * La "escalera": cómo sube la alarma si no respondes.
 * Fuerte viene del diseño. Media y suave son más lentas.
 */
object EscalationPlanner {
    private const val MIN = 60_000L

    fun ladder(i: Intensity): List<EscalationStep> = when (i) {
        Intensity.STRONG -> steps(loudAfter = 2, fullscreenAfter = 3, repeatEvery = 3)
        Intensity.MEDIUM -> steps(loudAfter = 3, fullscreenAfter = 5, repeatEvery = 5)
        Intensity.SOFT -> steps(loudAfter = 5, fullscreenAfter = 10, repeatEvery = 10)
    }

    /** Qué sigue después de [current]. Si no ha sonado nada aún (null), empieza con NOTIFY ya. */
    fun next(i: Intensity, current: Level?): EscalationStep? {
        val l = ladder(i)
        if (current == null) return l.first()
        if (current == Level.REPEAT) return l.last()
        val idx = l.indexOfFirst { it.level == current }
        return l.getOrNull(idx + 1)
    }

    private fun steps(loudAfter: Int, fullscreenAfter: Int, repeatEvery: Int) = listOf(
        EscalationStep(Level.NOTIFY, 0),
        EscalationStep(Level.LOUD, loudAfter * MIN),
        EscalationStep(Level.FULLSCREEN, fullscreenAfter * MIN),
        EscalationStep(Level.REPEAT, repeatEvery * MIN),
    )
}
