package app.insistente.ui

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
import kotlinx.coroutines.launch

/** Lista de rutinas y editor. Los elementos los escribes tú; la app no sugiere medicinas ni dosis. */
@Composable
fun RoutineEditScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val dao = context.app.db.routineDao()
    val routines by remember { dao.observeAll() }.collectAsState(initial = emptyList())
    val items by remember { dao.observeItems() }.collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf<RoutineEntity?>(null) }
    var creating by remember { mutableStateOf(false) }

    if (creating || editing != null) {
        RoutineEditor(
            routine = editing,
            initialItems = editing?.let { r -> items.filter { it.routineId == r.id }.map { it.name } } ?: emptyList(),
            onDone = { creating = false; editing = null },
        )
        return
    }
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) { Text("Volver", fontSize = 18.sp) }
        Text("Rutinas", style = MaterialTheme.typography.headlineLarge)
        if (routines.isEmpty()) Text("Aún no tienes rutinas. Por ejemplo: \"Medicinas de la noche\".", fontSize = 19.sp)
        routines.forEach { r ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(r.name, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    val names = items.filter { it.routineId == r.id }.joinToString(", ") { it.name }
                    Text("A las " + routineTimesText(r), fontSize = 17.sp)
                    Text(names, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (r.pausedUntilHome) Text("En pausa hasta que llegues a casa", fontSize = 17.sp)
                    TextButton(onClick = { editing = r }) { Text("Editar", fontSize = 17.sp) }
                }
            }
        }
        Button(onClick = { creating = true }, modifier = Modifier.fillMaxWidth().height(64.dp)) {
            Text("Nueva rutina", fontSize = 22.sp)
        }
    }
}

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
    BackHandler(onBack = onDone)

    Column(
        Modifier.fillMaxSize().padding(20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onDone) { Text("Volver", fontSize = 18.sp) }
        Text(if (routine == null) "Nueva rutina" else "Editar rutina", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(name, { name = it }, label = { Text("Nombre (ej. Medicinas de la noche)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedButton(onClick = {
            TimePickerDialog(context, { _, h, m -> hour = h; minute = m }, hour, minute, DateFormat.is24HourFormat(context)).show()
        }) { Text((if (everyHours > 0) "Primera toma: " else "Hora: ") + "%02d:%02d".format(hour, minute), fontSize = 19.sp) }

        // Una medicina cada 12 horas es una sola rutina que se repite, no dos.
        Text("¿Cada cuánto suena?", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Column(Modifier.selectableGroup()) {
            REPEAT_OPTIONS.forEach { h ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .selectable(selected = everyHours == h, onClick = { everyHours = h }, role = Role.RadioButton),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = everyHours == h, onClick = null)
                    Text(if (h == 0) "Una vez al día" else "Cada $h horas", fontSize = 18.sp, modifier = Modifier.padding(start = 12.dp))
                }
            }
        }
        if (everyHours > 0) {
            val preview = RoutineEntity(name = "", hour = hour, minute = minute, everyHours = everyHours)
            Text("Sonará todos los días a las ${routineTimesText(preview)}.", fontSize = 17.sp)
        }

        Text("Elementos", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        itemNames.forEachIndexed { i, n ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(n, fontSize = 19.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { itemNames.removeAt(i) }) { Text("Quitar") }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(newItem, { newItem = it }, label = { Text("Agregar elemento") }, singleLine = true, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                if (newItem.isNotBlank()) { itemNames.add(newItem.trim()); newItem = "" }
            }) { Text("Agregar", fontSize = 17.sp) }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = canPause, onCheckedChange = { canPause = it })
            Text("Puedo pausarla si no estoy en casa", fontSize = 18.sp)
        }
        if (canPause) {
            // El Wi-Fi de casa es uno solo para toda la app: si ya está, no hay que elegirlo otra vez.
            val home = rememberHomeSsid()
            if (home != null) Text("Volverá a sonar al conectarte a \"$home\". Se cambia en Ajustes.", fontSize = 16.sp)
            else HomeWifiSetting()
        }

        Button(
            onClick = {
                scope.launch {
                    val base = routine ?: RoutineEntity(name = "", hour = 0, minute = 0)
                    val toSave = base.copy(name = name.trim(), hour = hour, minute = minute, everyHours = everyHours, canPauseNotHome = canPause)
                    val names = (itemNames + listOfNotNull(newItem.trim().ifEmpty { null }))
                    val id = context.app.db.routineDao().save(toSave, names)
                    RoutineReceiver.scheduleDaily(context, toSave.copy(id = id))
                    if (canPause) HomeWifi.registerCallback(context)
                    onDone()
                }
            },
            enabled = name.isNotBlank() && (itemNames.isNotEmpty() || newItem.isNotBlank()),
            modifier = Modifier.fillMaxWidth().height(64.dp),
        ) { Text("Guardar", fontSize = 22.sp) }

        if (routine != null) {
            TextButton(onClick = {
                scope.launch {
                    RoutineReceiver.cancelAll(context, routine.id)
                    context.app.db.routineDao().delete(routine.id)
                    onDone()
                }
            }) { Text("Borrar esta rutina", fontSize = 17.sp) }
        }
    }
}
