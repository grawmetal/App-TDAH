package app.insistente.alert

/** Posponer solo vale si la nueva hora todavía no llega. */
fun isValidPostpone(newTimeMs: Long, nowMs: Long): Boolean = newTimeMs > nowMs
