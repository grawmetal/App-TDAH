package app.insistente.ui

import app.insistente.verify.VerifyActivity
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus

@Composable
fun TaskListScreen(
    tasks: List<TaskEntity>,
    permissions: PermissionsState,
    onPermissions: () -> Unit,
    onCreate: (String, Long?, app.insistente.data.Reason?, app.insistente.data.Duration?, Boolean) -> Unit,
    onDelete: (TaskEntity) -> Unit,
    onDone: (TaskEntity) -> Unit,
    onFree: () -> Unit,
    onAdvance: (TaskEntity) -> Unit,
    onWait: (TaskEntity) -> Unit,
    focusTitle: String? = null,
    onFocus: () -> Unit = {},
) {
    var creating by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<TaskEntity?>(null) }
    var confirmingDone by remember { mutableStateOf<TaskEntity?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AppHeader(
            title = "Mis tareas",
            subtitle = when (tasks.size) {
                0 -> "Nada pendiente"
                1 -> "1 pendiente"
                else -> "${tasks.size} pendientes"
            },
        )
        LazyColumn(
            Modifier.weight(1f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp),
        ) {
            item { PermissionsBanner(permissions, onPermissions) }
            if (focusTitle != null) {
                item {
                    Row(
                        Modifier.fillMaxWidth()
                            .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.medium)
                            .padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Estás en: $focusTitle", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = onFocus) { Text("Ver reloj", fontSize = Letra.grande) }
                    }
                }
            }
            val now = System.currentTimeMillis()
            val carried = tasks.count { lateKind(it.dueAt, now) == Late.CARRIED }
            if (carried > 0) {
                item {
                    Column(
                        Modifier.fillMaxWidth()
                            .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f), MaterialTheme.shapes.medium)
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                    ) {
                        Text(greeting(now), style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (carried == 1) "Quedó 1 cosa de días pasados. Sin problema: ya está aquí, para hoy."
                            else "Quedaron $carried cosas de días pasados. Sin problema: ya están aquí, para hoy.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            if (tasks.isEmpty()) {
                item {
                    Text(
                        "Cuando te acuerdes de algo, toca \"Nueva tarea\" y escribe solo el nombre. Lo demás es opcional.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(8.dp),
                    )
                }
            }
            items(tasks, key = { it.id }) { t ->
                TaskCard(
                    t,
                    onDone = {
                        // "Por confirmar": se cierra ya, en la pantalla de "¿Seguro que lo hiciste?" (sin esperar la pregunta).
                        if (t.status == TaskStatus.TO_CONFIRM) {
                            context.startActivity(
                                android.content.Intent(context, VerifyActivity::class.java)
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                    .putExtra(VerifyActivity.EXTRA_TASK_ID, t.id),
                            )
                        } else confirmingDone = t
                    },
                    onDelete = { toDelete = t },
                    onAdvance = { onAdvance(t) },
                    onWait = { onWait(t) },
                )
            }
        }
        BottomActions(withNav = true) {
            SoftButton("Estoy libre, ¿qué hago?", onFree)
            BigButton("Nueva tarea", { creating = true })
        }
    }

    if (creating) {
        CreateTaskSheet(
            onDismiss = { creating = false },
            onSave = { title, due, reason, duration, important ->
                onCreate(title, due, reason, duration, important)
                creating = false
            },
        )
    }
    confirmingDone?.let { t ->
        ConfirmDoneDialog(
            title = t.title,
            onConfirmed = { onDone(t); confirmingDone = null },
            onDismiss = { confirmingDone = null },
        )
    }
    toDelete?.let { t ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("¿Borrar \"${t.title}\"?") },
            text = { Text("No se puede deshacer.") },
            confirmButton = { TextButton(onClick = { onDelete(t); toDelete = null }) { Text("Borrar", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("No, dejarla") } },
        )
    }
}

/** Etiqueta del estado: dice de un vistazo cómo va la tarea. "Ya es hora" = amarillo (la señal). Nada de rojo ni culpa. */
@Composable
private fun StatusChip(text: String, overdue: Boolean) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = if (overdue) Senal.Tinta else MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = Modifier
            .background(
                if (overdue) Senal.Luz else MaterialTheme.colorScheme.tertiaryContainer,
                MaterialTheme.shapes.small,
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun TaskCard(
    t: TaskEntity,
    onDone: () -> Unit,
    onDelete: () -> Unit,
    onAdvance: () -> Unit,
    onWait: () -> Unit,
) {
    val now = System.currentTimeMillis()
    var menu by remember { mutableStateOf(false) }
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(start = 18.dp, end = 10.dp, top = 16.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val late = lateKind(t.dueAt, now)
            val chip = when {
                t.status == TaskStatus.TO_CONFIRM -> "Por confirmar"
                t.status == TaskStatus.WAITING -> "Esperando"
                late == Late.TODAY -> "Ya es hora"
                late == Late.CARRIED -> carriedLabel(t.dueAt!!, now)
                t.status == TaskStatus.IN_PROGRESS -> "En avance"
                else -> null
            }
            if (chip != null) { StatusChip(chip, chip == "Ya es hora"); Spacer(Modifier.height(4.dp)) }
            Text(t.title, style = MaterialTheme.typography.titleLarge)
            if (!t.nextStep.isNullOrBlank()) {
                Text("Siguiente paso: ${t.nextStep}", style = MaterialTheme.typography.bodyLarge)
            }
            val detalle = when (t.status) {
                TaskStatus.WAITING -> "A ${t.waitingFor}" + (t.followUpAt?.let { ", preguntar ${formatWhen(it)}" } ?: "")
                else -> null
            }
            val cuando = t.dueAt?.let { formatWhen(it) }
            listOfNotNull(cuando, detalle, if (t.important) "Muy importante, pide prueba" else null).forEach {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    TextButton(onClick = { menu = true }) { Text("Más…", fontSize = Letra.grande) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (t.status != TaskStatus.TO_CONFIRM) {
                            DropdownMenuItem(
                                text = { Text("Avancé un poco", fontSize = Letra.grande) },
                                onClick = { menu = false; onAdvance() },
                            )
                            DropdownMenuItem(
                                text = { Text("Esperando a alguien", fontSize = Letra.grande) },
                                onClick = { menu = false; onWait() },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Borrar", fontSize = Letra.grande, color = MaterialTheme.colorScheme.error) },
                            onClick = { menu = false; onDelete() },
                        )
                    }
                }
                run {
                    FilledTonalButton(
                        onClick = onDone,
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                    ) { Text("Ya lo hice", fontSize = Letra.grande) }
                }
            }
        }
    }
}
