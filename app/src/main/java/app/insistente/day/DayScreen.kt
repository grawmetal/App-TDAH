package app.insistente.day

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.insistente.app
import app.insistente.widget.NextWidget
import app.insistente.ui.AppHeader
import app.insistente.ui.BigButton
import app.insistente.ui.BottomActions
import app.insistente.ui.Festejo
import app.insistente.ui.Letra
import app.insistente.ui.Senal
import app.insistente.ui.SoftButton
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch

/**
 * "Tu día": en la mañana anotas lo que quieres hacer hoy y lo vas palomeando.
 * Lo que no acabes pasa solo a Mis tareas a las 9 de la noche.
 */
@Composable
fun DayScreen(onAllDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = context.app.db.dayDao()
    val zone = ZoneId.systemDefault()
    val day = remember { planningDay(System.currentTimeMillis(), zone) }
    val items by remember(day) { dao.observeDay(day.toEpochDay()) }.collectAsState(initial = null)
    var adding by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<DayItem?>(null) }
    // Si abriste Tu día, el recordatorio de arriba ya no hace falta.
    androidx.compose.runtime.LaunchedEffect(Unit) { DayReceiver.clearNudge(context) }
    val list = items ?: return
    val done = list.count { it.doneAt != null }

    fun add() {
        val t = text.trim()
        if (t.isEmpty()) return
        text = ""
        scope.launch { dao.insert(DayItem(day = day.toEpochDay(), title = t, createdAt = System.currentTimeMillis())) }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        AppHeader("Tu día", daySubtitle(day, done, list.size, LocalDate.now(zone)))
        LazyColumn(
            Modifier.weight(1f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Bottom),
            contentPadding = PaddingValues(top = 16.dp, bottom = 12.dp),
        ) {
            if (list.isEmpty()) {
                item {
                    Text(
                        "¿Qué quieres hacer hoy? Anota 3 o 4 cosas, no más. Lo que no acabes no se pierde: pasa a Mis tareas.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(8.dp),
                    )
                }
            } else {
                item {
                    Column(
                        Modifier.fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium)
                            .padding(vertical = 6.dp),
                    ) {
                        list.forEach { item -> DayRow(item, onToggle = {
                            scope.launch {
                                val nowDone = item.doneAt == null
                                dao.update(item.copy(doneAt = if (nowDone) System.currentTimeMillis() else null))
                                DayReceiver.refreshNudge(context)
                                NextWidget.refresh(context)
                                if (nowDone) {
                                    // Palomeaste la última: festejo completo. Si no, solo el sonidito.
                                    if (list.all { it.id == item.id || it.doneAt != null }) onAllDone()
                                    else if (Festejo.enabled(context)) Festejo.playSound(context)
                                }
                            }
                        }, onLongPress = { toDelete = item }) }
                    }
                }
                item {
                    Text(
                        "A las 9 de la noche, lo que falte pasa a Mis tareas. Sin problema.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth()
                            .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f), MaterialTheme.shapes.medium)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }
        BottomActions(withNav = true) {
            if (adding) {
                // El teclado se abre solo: tocas "Agregar algo para hoy" y ya puedes escribir.
                val focus = remember { FocusRequester() }
                val keyboard = LocalSoftwareKeyboardController.current
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    focus.requestFocus()
                    keyboard?.show()
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("Ejemplo: mandar la factura") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { add() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
                BigButton("Agregar", { add() }, enabled = text.isNotBlank())
                TextButton(onClick = { adding = false; text = "" }, modifier = Modifier.fillMaxWidth()) {
                    Text("Listo, ya anoté", fontSize = Letra.grande)
                }
            } else {
                SoftButton("Agregar algo para hoy") { adding = true }
            }
        }
    }

    toDelete?.let { item ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("¿Quitar \"${item.title}\" de hoy?") },
            confirmButton = {
                TextButton(onClick = { scope.launch { dao.delete(item) }; toDelete = null }) { Text("Quitar", fontSize = Letra.grande) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("No, dejarla", fontSize = Letra.grande) } },
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun DayRow(item: DayItem, onToggle: () -> Unit, onLongPress: () -> Unit) {
    val done = item.doneAt != null
    Row(
        Modifier.fillMaxWidth()
            .combinedClickable(onClick = onToggle, onLongClick = onLongPress)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = done,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(checkedColor = Senal.Marino),
        )
        Text(
            item.title,
            style = if (done) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleMedium,
            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            textDecoration = if (done) TextDecoration.LineThrough else null,
        )
    }
}
