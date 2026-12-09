package app.insistente.routine

data class ItemsDiff(val toDelete: List<RoutineItem>, val toInsert: List<RoutineItem>)

/**
 * Al editar una rutina, los elementos que siguen igual conservan su id.
 * Así las marcas de hoy no se pierden y el aviso "Ya la marcaste" sigue funcionando.
 */
fun diffItems(old: List<RoutineItem>, newNames: List<String>, routineId: Long): ItemsDiff {
    val remaining = old.toMutableList()
    val toInsert = mutableListOf<RoutineItem>()
    for (name in newNames) {
        val match = remaining.firstOrNull { it.name == name }
        if (match != null) remaining.remove(match) else toInsert += RoutineItem(routineId = routineId, name = name)
    }
    return ItemsDiff(toDelete = remaining, toInsert = toInsert)
}
