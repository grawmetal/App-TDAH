package app.insistente.ui

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import app.insistente.alert.AvisoLog
import app.insistente.alert.Sonido
import app.insistente.alert.Sonidos
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.insistente.app
import app.insistente.data.Intensity
import app.insistente.data.Settings
import app.insistente.morning.MorningReceiver
import kotlinx.coroutines.launch

/** Ajustes: qué tan fuerte insiste, hora de la mañana, verificación y recordatorios. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onPermissions: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = context.app.settingsStore
    val current by remember { store.settings }.collectAsState(initial = null)
    BackHandler(onBack = onBack)
    val s = current ?: return
    fun save(new: Settings) = scope.launch {
        store.update(new)
        MorningReceiver.schedule(context, new)
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    AppHeader("Ajustes")
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {

        Text("¿Qué tanto insiste la alarma?", fontSize = Letra.titulo, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Intensity.SOFT to "Suave", Intensity.MEDIUM to "Media", Intensity.STRONG to "Fuerte").forEach { (i, label) ->
                FilterChip(selected = s.intensity == i, onClick = { save(s.copy(intensity = i)) }, label = { Text(label, fontSize = Letra.grande) })
            }
        }
        Text(
            when (s.intensity) {
                Intensity.STRONG -> "Pantalla completa a los 5 min. Repite cada 3 min."
                Intensity.MEDIUM -> "Pantalla completa a los 8 min. Repite cada 5 min."
                Intensity.SOFT -> "Pantalla completa a los 15 min. Repite cada 10 min."
            },
            fontSize = Letra.normal,
        )

        Text("Pantalla de la mañana", fontSize = Letra.titulo, fontWeight = FontWeight.SemiBold)
        OutlinedButton(onClick = {
            TimePickerDialog(context, { _, h, m -> save(s.copy(morningHour = h, morningMinute = m)) },
                s.morningHour, s.morningMinute, DateFormat.is24HourFormat(context)).show()
        }) { Text("%02d:%02d".format(s.morningHour, s.morningMinute), fontSize = Letra.grande) }

        Text("Preguntar \"¿Seguro que lo hiciste?\" después de", fontSize = Letra.titulo, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 10, 15, 30).forEach { m ->
                FilterChip(selected = s.verifyMinutes == m, onClick = { save(s.copy(verifyMinutes = m)) }, label = { Text("$m min", fontSize = Letra.grande) })
            }
        }

        Text("Recordarme tareas sin fecha cada", fontSize = Letra.titulo, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 2, 3, 7).forEach { d ->
                FilterChip(
                    selected = s.nudgeEveryDays == d,
                    onClick = { save(s.copy(nudgeEveryDays = d)) },
                    label = { Text(if (d == 1) "1 día" else "$d días", fontSize = Letra.grande) },
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Resumen de noche", fontSize = Letra.titulo, fontWeight = FontWeight.SemiBold)
                Text("A las 9 pm, lo que tienes mañana.", fontSize = Letra.normal)
            }
            Switch(checked = s.nightSummary, onCheckedChange = { save(s.copy(nightSummary = it)) })
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Confirmar \"Ya lo hice\" manteniendo oprimido", fontSize = Letra.titulo, fontWeight = FontWeight.SemiBold)
                Text("Hay que dejar el dedo 10 segundos. Te da tiempo de pensarlo.", fontSize = Letra.normal)
            }
            Switch(checked = s.holdToConfirm, onCheckedChange = { save(s.copy(holdToConfirm = it)) })
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("En silencio, solo vibrar", fontSize = Letra.titulo, fontWeight = FontWeight.SemiBold)
                Text("Si el celular está en silencio o vibración, la alarma no suena: vibra y sale en pantalla.", fontSize = Letra.normal)
            }
            Switch(checked = s.respectSilent, onCheckedChange = { save(s.copy(respectSilent = it)) })
        }

        Text("Así suena cada aviso", fontSize = Letra.titulo, fontWeight = FontWeight.SemiBold)
        Text(if (s.rotateSounds) "Los sonidos de esta semana. La próxima cambian." else "Siempre los mismos.", fontSize = Letra.normal)
        listOf(1 to "Aviso 1", 2 to "Aviso 2", 3 to "Aviso 3 en adelante").forEach { (n, label) ->
            val sonido = Sonidos.para(n, s.rotateSounds)
            OutlinedButton(onClick = { previewSound(context, sonido) }, modifier = Modifier.fillMaxWidth()) {
                Text("Oír $label: ${sonido.name}", fontSize = Letra.grande, modifier = Modifier.fillMaxWidth())
            }
        }
        Text("Volumen de la alarma", fontSize = Letra.titulo, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "Bajo", 1 to "Medio", 2 to "Alto").forEach { (v, label) ->
                FilterChip(selected = s.alarmVolume == v, onClick = { save(s.copy(alarmVolume = v)) }, label = { Text(label, fontSize = Letra.grande) })
            }
        }
        Text(
            "La alarma empieza bajito y sube poco a poco hasta este tope. Con los botones de volumen la callas. " +
                "Los avisos 1 y 2 usan el volumen de notificaciones del teléfono.",
            fontSize = Letra.normal,
        )

        ToggleRow("Cambiar sonidos cada semana", "Para que tu cerebro no se acostumbre y los siga oyendo.", s.rotateSounds) {
            save(s.copy(rotateSounds = it))
        }

        ToggleRow("Aviso suave 10 min antes", "Sin sonido fuerte, solo una vibración corta. Así la alarma no te toma por sorpresa.", s.preAlert) {
            save(s.copy(preAlert = it))
        }

        ToggleRow("Festejo al terminar", "Un sonido corto y una palomita cuando acabas algo.", s.celebrate) {
            save(s.copy(celebrate = it))
        }

        Text("Wi-Fi de casa", fontSize = Letra.titulo, fontWeight = FontWeight.SemiBold)
        HomeWifiSetting()

        OutlinedButton(onClick = onPermissions) { Text("Revisar permisos", fontSize = Letra.grande) }

        // Modo de revisión (temporal): versión e historial de avisos. Quitar antes de la versión para amigos.
        val version = remember {
            runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
        }
        Text("Revisión (temporal)", fontSize = Letra.titulo, fontWeight = FontWeight.SemiBold)
        Text("Versión de la app: $version", fontSize = Letra.grande)
        var showLog by remember { mutableStateOf(false) }
        OutlinedButton(onClick = { showLog = true }) { Text("Ver historial de avisos", fontSize = Letra.grande) }
        if (showLog) {
            var lines by remember { mutableStateOf(AvisoLog.read(context)) }
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showLog = false },
                title = { Text("Historial de avisos") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Lo más nuevo arriba. Sirve para ver si la app avisa de más.", fontSize = Letra.normal)
                        if (lines.isEmpty()) Text("Todavía no hay avisos guardados.", fontSize = Letra.grande)
                        lines.forEach { Text(it, fontSize = Letra.chica) }
                    }
                },
                confirmButton = { TextButton(onClick = { showLog = false }) { Text("Cerrar", fontSize = Letra.grande) } },
                dismissButton = {
                    TextButton(onClick = { AvisoLog.clear(context); lines = emptyList() }) {
                        Text("Borrar historial", fontSize = Letra.grande)
                    }
                },
            )
        }
    }
    }
}

/** Un ajuste de sí/no: título, explicación corta y el interruptor a la derecha. */
@Composable
private fun ToggleRow(title: String, detail: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = Letra.titulo, fontWeight = FontWeight.SemiBold)
            if (detail != null) Text(detail, fontSize = Letra.normal)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Oír un sonido de aviso en Ajustes (suena una vez). */
private fun previewSound(context: android.content.Context, s: Sonido) {
    runCatching {
        android.media.MediaPlayer.create(context.applicationContext, s.res)?.apply {
            setOnCompletionListener { it.release() }
            start()
        }
    }
}
