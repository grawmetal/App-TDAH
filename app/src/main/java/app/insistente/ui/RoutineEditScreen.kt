package app.insistente.ui

import app.insistente.routine.RoutineActions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.background
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import app.insistente.routine.REPEAT_OPTIONS
import app.insistente.routine.routineTimesText
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.insistente.app
import app.insistente.routine.HomeWifi
import app.insistente.routine.RoutineEntity
import app.insistente.routine.RoutineReceiver
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Switch
import androidx.compose.ui.draw.alpha
import app.insistente.widget.NextWidget
import kotlinx.coroutines.launch

/** Lista de rutinas y editor. Los elementos los escribes tú; la app no sugiere medicinas ni dosis. */
@Composable
fun RoutineEditScreen(onBack: () -> Unit, onCelebrate: (String) -> Unit = {}) {
    val context = LocalContext.current
    val dao = context.app.db.routineDao()
    val routines by remember { dao.observeAll() }.collectAsState(initial = emptyList())
    val items by remember { dao.observeItems() }.collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf<RoutineEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    var askingEarly by remember { mutableStateOf<RoutineEntity?>(null) }

    if (creating || editing != null) {
        RoutineEditor(
            routine = editing,
            initialItems = editing?.let { r -> items.filter { it.routineId == r.id }.map { it.name } } ?: emptyList(),
            onDone = { creating = false; editing = null },
        )
        return
    }
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()
    askingEarly?.let { r ->
        ConfirmDoneDialog(
            title = r.name,
            heading = "Ya la tomé",
            question = "¿De verdad ya tomaste \"${r.name}\"?",
            swipeLabel = "Desliza: ya la tomé",
            onConfirmed = {
                askingEarly = null
                scope.launch {
                    val which = RoutineActions.takeEarly(context, r)
                    if (which != null) onCelebrate(r.name)
                    else android.widget.Toast.makeText(context, "Ya estaba marcada.", android.widget.Toast.LENGTH_LONG).show()
                }
            },
            onDismiss = { askingEarly = null },
        )
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AppHeader("Rutinas")
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (routines.isEmpty()) {
                Text(
                    "Aún no tienes rutinas. Por ejemplo: \"Medicinas de la noche\".",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp),
                )
            }
            routines.forEach { r ->
                SoftCard(onClick = { editing = r }) {
                    // Apagada: se ve más tenue, y en vez de la hora dice que no suena.
                    val dim = if (r.enabled) 1f else 0.5f
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (r.enabled) "A las " + routineTimesText(r) else "Apagada: no suena",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (r.enabled) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .background(
                                    if (r.enabled) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    MaterialTheme.shapes.small,
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                        Spacer(Modifier.weight(1f))
                        Switch(
                            checked = r.enabled,
                            onCheckedChange = { on -> scope.launch { RoutineActions.setEnabled(context, r, on) } },
                        )
                    }
                    Text(r.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.alpha(dim))
                    val names = items.filter { it.routineId == r.id }.joinToString(", ") { it.name }
                    Text(names, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.alpha(dim))
                    if (r.enabled && r.pausedUntilHome) Text("En pausa hasta que llegues a casa", style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Toca para editar", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                        // Sin esperar la alarma: si ya la tomaste, la marcas aquí (solo si está prendida).
                        if (r.enabled) FilledTonalButton(
                            onClick = { askingEarly = r },
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            ),
                        ) { Text("Ya la tomé", fontSize = Letra.grande) }
                    }
                }
            }
        }
        BottomActions(withNav = true) { BigButton("Nueva rutina", { creating = true }) }
    }
}

/** Tarjeta blanca, redonda, con un poco de sombra. */
@Composable
fun SoftCard(onClick: (() -> Unit)? = null, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    val elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    val inner: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
    if (onClick != null) Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, colors = colors, elevation = elevation) { inner() }
    else Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, colors = colors, elevation = elevation) { inner() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineEditor(routine: RoutineEntity?, initialItems: List<String>, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(routine?.name ?: "") }
    var hour by remember { mutableStateOf(routine?.hour ?: 21) }
    var minute by remember { mutableStateOf(routine?.minute ?: 0) }
    var everyHours by remember { mutableStateOf(routine?.everyHours ?: 0) }
    var canPause by remember { mutableStateOf(routine?.canPauseNotHome ?: false) }
    val itemNames = remember { mutableStateListOf<String>().apply { addAll(initialItems) } }
    var newItem by remember { mutableStateOf("") }
    var askingDelete by remember { mutableStateOf(false) }
    BackHandler(onBack = onDone)

    if (askingDelete && routine != null) {
        AlertDialog(
            onDismissRequest = { askingDelete = false },
            title = { Text("¿Borrar \"${routine.name}\"?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Se borra para siempre, con todo lo que incluye.", fontSize = Letra.grande)
                    if (routine.enabled) {
                        Text("Si solo quieres que deje de sonar por un tiempo, mejor apágala.", fontSize = Letra.normal)
                        OutlinedButton(
                            onClick = {
                                askingDelete = false
                                scope.launch { RoutineActions.setEnabled(context, routine, false); onDone() }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Mejor apagarla", fontSize = Letra.grande) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    askingDelete = false
                    scope.launch {
                        RoutineReceiver.cancelAll(context, routine.id)
                        context.app.db.routineDao().delete(routine.id)
                        RoutineReceiver.refreshGroup(context)
                        NextWidget.refresh(context)
                        onDone()
                    }
                }) { Text("Sí, borrarla", fontSize = Letra.grande, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { askingDelete = false }) { Text("No, dejarla", fontSize = Letra.grande) } },
        )
    }

    // imePadding: con el teclado abierto todo sube, y lo que escribes queda a la vista.
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        AppHeader(if (routine == null) "Nueva rutina" else "Editar rutina")
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SoftCard {
                OutlinedTextField(name, { name = it }, label = { Text("Nombre (ej. Medicinas de la noche)") }, singleLine = true,
                    shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth())
                SoftButton((if (everyHours > 0) "Primera toma: " else "Hora: ") + "%02d:%02d".format(hour, minute)) {
                    TimePickerDialog(context, { _, h, m -> hour = h; minute = m }, hour, minute, DateFormat.is24HourFormat(context)).show()
                }
            }

            // Una medicina cada 12 horas es una sola rutina que se repite, no dos.
            SoftCard {
                Text("¿Cada cuánto suena?", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    REPEAT_OPTIONS.forEach { h ->
                        FilterChip(
                            selected = everyHours == h,
                            onClick = { everyHours = h },
                            label = { Text(if (h == 0) "Una vez al día" else "Cada $h horas", fontSize = Letra.grande) },
                            shape = MaterialTheme.shapes.small,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.height(44.dp),
                        )
                    }
                }
                if (everyHours > 0) {
                    val preview = RoutineEntity(name = "", hour = hour, minute = minute, everyHours = everyHours)
                    Text("Sonará todos los días a las ${routineTimesText(preview)}.", style = MaterialTheme.typography.bodyLarge)
                }
            }

            SoftCard {
                Text("Qué incluye", style = MaterialTheme.typography.titleMedium)
                itemNames.forEachIndexed { i, n ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(n, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        TextButton(onClick = { itemNames.removeAt(i) }) { Text("Quitar", fontSize = Letra.normal) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(newItem, { newItem = it }, label = { Text("Agregar (ej. Urolix)") }, singleLine = true,
                        shape = MaterialTheme.shapes.small, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        if (newItem.isNotBlank()) { itemNames.add(newItem.trim()); newItem = "" }
                    }) { Text("Agregar", fontSize = Letra.grande) }
                }
            }

            SoftCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = canPause, onCheckedChange = { canPause = it })
                    Text("Puedo pausarla si no estoy en casa", style = MaterialTheme.typography.bodyLarge)
                }
                if (canPause) {
                    // El Wi-Fi de casa es uno solo para toda la app: si ya está, no hay que elegirlo otra vez.
                    val home = rememberHomeSsid()
                    if (home != null) Text("Volverá a sonar al conectarte a \"$home\". Se cambia en Ajustes.", style = MaterialTheme.typography.bodyMedium)
                    else HomeWifiSetting()
                }
            }

            if (routine != null) {
                // Borrar pide confirmación; si solo no quieres que suene, se ofrece apagarla.
                TextButton(onClick = { askingDelete = true }) {
                    Text("Borrar esta rutina", fontSize = Letra.grande, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        BottomActions {
            BigButton(
                "Guardar",
                onClick = {
                    scope.launch {
                        // Se parte de lo guardado ahora (no de cuando abriste el editor), para no pisar el estado de la alarma.
                        val base = routine?.let { context.app.db.routineDao().byId(it.id) } ?: RoutineEntity(name = "", hour = 0, minute = 0)
                        val toSave = base.copy(name = name.trim(), hour = hour, minute = minute, everyHours = everyHours, canPauseNotHome = canPause)
                        val names = (itemNames + listOfNotNull(newItem.trim().ifEmpty { null }))
                        val id = context.app.db.routineDao().save(toSave, names)
                        RoutineReceiver.scheduleDaily(context, toSave.copy(id = id))
                        if (canPause) HomeWifi.registerCallback(context)
                        onDone()
                    }
                },
                enabled = name.isNotBlank() && (itemNames.isNotEmpty() || newItem.isNotBlank()),
            )
            SoftButton("Volver sin guardar", onDone)
        }
    }
}
