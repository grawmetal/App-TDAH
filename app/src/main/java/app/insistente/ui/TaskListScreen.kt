package app.insistente.ui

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
    onRoutines: () -> Unit,
    onSettings: () -> Unit,
) {
    var creating by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<TaskEntity?>(null) }
    var confirmingDone by remember { mutableStateOf<TaskEntity?>(null) }
    val holdToConfirm = rememberHoldToConfirm()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column(
                Modifier.background(MaterialTheme.colorScheme.background).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onFree,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().height(64.dp),
                ) { Text("Estoy libre, ¿qué hago?", fontSize = 21.sp) }
                Button(
                    onClick = { creating = true },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().height(72.dp),
                ) { Text("Nueva tarea", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold) }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Mis tareas", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = onRoutines) { Text("Rutinas", fontSize = 18.sp) }
                TextButton(onClick = onSettings) { Text("Ajustes", fontSize = 18.sp) }
            }
            if (tasks.isNotEmpty()) {
                Text(
                    if (tasks.size == 1) "1 pendiente" else "${tasks.size} pendientes",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(12.dp))
            PermissionsBanner(permissions, onPermissions)
            if (tasks.isEmpty()) {
                Spacer(Modifier.height(40.dp))
                Text("Nada pendiente.", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Cuando te acuerdes de algo, toca \"Nueva tarea\" y escribe solo el nombre. Lo demás es opcional.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp),
            ) {
                items(tasks, key = { it.id }) { t ->
                    TaskCard(
                        t,
                        onDone = { if (holdToConfirm) confirmingDone = t else onDone(t) },
                        onDelete = { toDelete = t },
                        onAdvance = { onAdvance(t) },
                        onWait = { onWait(t) },
                    )
                }
            }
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

/** Qué color lleva la franja de la izquierda: dice de un vistazo en qué estado está la tarea. */
@Composable
private fun stripeColor(t: TaskEntity, now: Long): Color = when {
    t.status == TaskStatus.TO_CONFIRM -> MaterialTheme.colorScheme.outline
    t.status == TaskStatus.WAITING -> MaterialTheme.colorScheme.outline
    t.dueAt != null && t.dueAt < now -> Senal.Luz
    t.status == TaskStatus.IN_PROGRESS -> MaterialTheme.colorScheme.tertiary
    else -> Color.Transparent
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
    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(8.dp).fillMaxHeight().background(stripeColor(t, now)))
            Column(Modifier.padding(start = 14.dp, end = 8.dp, top = 14.dp, bottom = 8.dp)) {
                Text(t.title, style = MaterialTheme.typography.titleLarge)
                if (!t.nextStep.isNullOrBlank()) {
                    Text("Siguiente paso: ${t.nextStep}", style = MaterialTheme.typography.bodyLarge)
                }
                val estado = when (t.status) {
                    TaskStatus.IN_PROGRESS -> "En avance"
                    TaskStatus.TO_CONFIRM -> "Por confirmar"
                    TaskStatus.WAITING -> "Esperando a ${t.waitingFor}" +
                        (t.followUpAt?.let { ", preguntar ${formatWhen(it)}" } ?: "")
                    else -> null
                }
                val cuando = t.dueAt?.let { (if (it < now) "Se pasó: " else "") + formatWhen(it) }
                listOfNotNull(cuando, estado, if (t.important) "Muy importante, pide prueba" else null).forEach {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        TextButton(onClick = { menu = true }) { Text("Más…", fontSize = 17.sp) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            if (t.status != TaskStatus.TO_CONFIRM) {
                                DropdownMenuItem(
                                    text = { Text("Avancé un poco", fontSize = 18.sp) },
                                    onClick = { menu = false; onAdvance() },
                                )
                                DropdownMenuItem(
                                    text = { Text("Esperando a alguien", fontSize = 18.sp) },
                                    onClick = { menu = false; onWait() },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Borrar", fontSize = 18.sp, color = MaterialTheme.colorScheme.error) },
                                onClick = { menu = false; onDelete() },
                            )
                        }
                    }
                    if (t.status != TaskStatus.TO_CONFIRM) {
                        FilledTonalButton(onClick = onDone, shape = MaterialTheme.shapes.small) {
                            Text("Ya lo hice", fontSize = 17.sp)
                        }
                    }
                }
            }
        }
    }
}
