package app.insistente.ui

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
    taskExtras: @Composable (TaskEntity) -> Unit = {},
    topActions: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    var creating by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<TaskEntity?>(null) }

    Scaffold(
        bottomBar = {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onFree,
                    modifier = Modifier.fillMaxWidth().height(64.dp),
                ) { Text("Estoy libre, ¿qué hago?", fontSize = 21.sp) }
                Button(
                    onClick = { creating = true },
                    modifier = Modifier.fillMaxWidth().height(72.dp),
                ) { Text("Nueva tarea", fontSize = 24.sp) }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Mis tareas", fontSize = 32.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                topActions()
            }
            Spacer(Modifier.height(12.dp))
            PermissionsBanner(permissions, onPermissions)
            if (tasks.isEmpty()) {
                Spacer(Modifier.height(32.dp))
                Text("No tienes tareas. Toca \"Nueva tarea\" para agregar una.", fontSize = 20.sp)
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 12.dp)) {
                items(tasks, key = { it.id }) { t ->
                    TaskCard(t, onDone = { onDone(t) }, onDelete = { toDelete = t }, extras = { taskExtras(t) })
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
    toDelete?.let { t ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("¿Borrar \"${t.title}\"?") },
            confirmButton = { TextButton(onClick = { onDelete(t); toDelete = null }) { Text("Borrar") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("No") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskCard(t: TaskEntity, onDone: () -> Unit, onDelete: () -> Unit, extras: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(t.title, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            if (!t.nextStep.isNullOrBlank()) Text("Siguiente paso: ${t.nextStep}", fontSize = 18.sp)
            val info = listOfNotNull(
                t.dueAt?.let { formatWhen(it) },
                if (t.status == TaskStatus.IN_PROGRESS) "En avance" else null,
                if (t.status == TaskStatus.TO_CONFIRM) "Por confirmar" else null,
                if (t.status == TaskStatus.WAITING) "Esperando a ${t.waitingFor}" + (t.followUpAt?.let { " (preguntar ${formatWhen(it)})" } ?: "") else null,
                if (t.important) "Muy importante" else null,
            ).joinToString(" · ")
            if (info.isNotEmpty()) Text(info, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                extras()
                TextButton(onClick = onDelete) { Text("Borrar", fontSize = 16.sp) }
                if (t.status != TaskStatus.TO_CONFIRM) {
                    TextButton(onClick = onDone) { Text("Ya lo hice", fontSize = 16.sp) }
                }
            }
        }
    }
}
