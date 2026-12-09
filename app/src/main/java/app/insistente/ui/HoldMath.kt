package app.insistente.ui

import kotlin.math.ceil

/** Cuánto hay que mantener oprimido para confirmar "Ya lo hice": largo a propósito, para pensarlo. */
const val HOLD_TO_CONFIRM_MS = 10_000L

/** Segundos que faltan, redondeando hacia arriba. */
fun holdSecondsLeft(progress: Float, holdMs: Long): Int =
    ceil((1f - progress.coerceIn(0f, 1f)) * holdMs / 1000.0).toInt()
