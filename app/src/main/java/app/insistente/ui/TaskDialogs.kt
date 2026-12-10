package app.insistente.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.insistente.data.TaskEntity
import java.util.Calendar

/** "Avancé": qué hiciste y cuál es el siguiente paso pequeño. */
@Composable
fun AdvanceDialog(task: TaskEntity, onDismiss: () -> Unit, onSave: (note: String, nextStep: String) -> Unit) {
    var note by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Avancé en \"${task.title}\"") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(note, { note = it }, label = { Text("¿Qué hiciste?") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(next, { next = it }, label = { Text("Siguiente paso (algo de 2 minutos)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { onSave(note, next) }, enabled = next.isNotBlank()) { Text("Guardar", fontSize = Letra.grande) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** "Esperando a…": quién y qué día preguntar. */
@Composable
fun WaitDialog(task: TaskEntity, onDismiss: () -> Unit, onSave: (who: String, followUpAt: Long) -> Unit) {
    val context = LocalContext.current
    var who by remember { mutableStateOf(task.waitingFor ?: "") }
    var at by remember { mutableStateOf(tomorrowAt(10)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Esperando a alguien") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(who, { who = it }, label = { Text("¿A quién?") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("¿Cuándo te pregunto si ya respondió?", fontSize = Letra.grande)
                OutlinedButton(onClick = { pickDateTime(context, at) {
                    if (it > System.currentTimeMillis()) at = it
                    else android.widget.Toast.makeText(context, "Esa hora ya pasó. Elige una más tarde.", android.widget.Toast.LENGTH_LONG).show()
                } }) {
                    Text(formatWhen(at), fontSize = Letra.grande)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(who, at) }, enabled = who.isNotBlank()) { Text("Guardar", fontSize = Letra.grande) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

private fun tomorrowAt(hour: Int): Long = Calendar.getInstance().apply {
    add(Calendar.DAY_OF_YEAR, 1)
    set(Calendar.HOUR_OF_DAY, hour)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis
