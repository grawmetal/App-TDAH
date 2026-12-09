package app.insistente.ui

/** Una tarea nueva es válida si el título tiene al menos una letra o signo (no solo espacios). */
fun validateNewTask(title: String): Boolean = title.isNotBlank()
