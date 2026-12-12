package app.insistente.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.insistente.data.Duration
import app.insistente.data.Reason

private val reasonLabels = listOf(
    Reason.MONEY to "Dinero",
    Reason.CLIENT to "Cliente",
    Reason.BAND to "Banda",
    Reason.BELONGINGS to "Mis cosas",
    Reason.OTHER to "Otro",
)
private val durationLabels = listOf(
    Duration.MIN_15 to "15 min",
    Duration.HOUR_1 to "1 hora",
    Duration.AFTERNOON to "Una tarde",
)

/** Cuadro para crear tarea: solo pide el título. Lo demás está escondido en "Más opciones". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateTaskSheet(
    onDismiss: () -> Unit,
    onSave: (title: String, dueAt: Long?, reason: Reason?, duration: Duration?, important: Boolean) -> Unit,
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var more by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf<Reason?>(null) }
    var duration by remember { mutableStateOf<Duration?>(null) }
    var dueAt by remember { mutableStateOf<Long?>(null) }
    var important by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    val save = { if (validateNewTask(title)) onSave(title, dueAt, reason, duration, important) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva tarea", fontSize = Letra.titular) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("¿Qué tienes que hacer?") },
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = Letra.titulo),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { save() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
                if (!more) {
                    TextButton(onClick = { more = true }) { Text("Más opciones", fontSize = Letra.grande) }
                } else {
                    Text("¿Cuándo?", fontSize = Letra.grande)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            pickDateTime(context, dueAt ?: (System.currentTimeMillis() + 60 * 60_000)) { dueAt = it }
                        }) { Text(dueAt?.let { formatWhen(it) } ?: "Elegir día y hora", fontSize = Letra.normal) }
                        if (dueAt != null) TextButton(onClick = { dueAt = null }) { Text("Quitar") }
                    }
                    Text("¿Por qué me importa?", fontSize = Letra.grande)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        reasonLabels.forEach { (r, label) ->
                            FilterChip(
                                selected = reason == r,
                                onClick = { reason = if (reason == r) null else r },
                                label = { Text(label, fontSize = Letra.normal) },
                            )
                        }
                    }
                    Text("¿Cuánto tardo?", fontSize = Letra.grande)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        durationLabels.forEach { (d, label) ->
                            FilterChip(
                                selected = duration == d,
                                onClick = { duration = if (duration == d) null else d },
                                label = { Text(label, fontSize = Letra.normal) },
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Muy importante (pide prueba)", fontSize = Letra.grande, modifier = Modifier.weight(1f))
                        Switch(checked = important, onCheckedChange = { important = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = save, enabled = validateNewTask(title)) { Text("Guardar", fontSize = Letra.grande) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", fontSize = Letra.grande) }
        },
    )
}
