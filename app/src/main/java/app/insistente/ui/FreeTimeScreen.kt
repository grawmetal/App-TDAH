package app.insistente.ui

import androidx.compose.ui.Alignment
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.insistente.data.TaskEntity
import app.insistente.free.suggest
import app.insistente.morning.reasonHint

private val timeOptions = listOf(30 to "30 minutos", 120 to "2 horas", 240 to "Toda la tarde")

/** "Estoy libre, ¿qué hago?": preguntas cuánto tiempo tienes y te sugiere 1 o 2 tareas. */
@Composable
fun FreeTimeScreen(tasks: List<TaskEntity>, onStart: (TaskEntity) -> Unit, onBack: () -> Unit) {
    var minutes by remember { mutableStateOf<Int?>(null) }
    var skip by remember { mutableStateOf(emptySet<Long>()) }
    BackHandler { if (minutes != null) { minutes = null; skip = emptySet() } else onBack() }

    val m = minutes
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    AppHeader(if (m == null) "Estoy libre" else "Te sugiero", subtitle = if (m == null) "¿Cuánto tiempo tienes?" else null)
    // Las opciones van abajo, donde llega el pulgar.
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Bottom),
    ) {
        if (m == null) {
            timeOptions.forEach { (value, label) ->
                Button(onClick = { minutes = value }, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().height(72.dp)) {
                    Text(label, fontSize = Letra.titular)
                }
            }
        } else {
            val now = System.currentTimeMillis()
            val picks = suggest(tasks, m, now, skip)
            if (picks.isEmpty()) {
                Text(
                    if (skip.isEmpty()) "Nada cabe en ese tiempo. ¿Quieres ver tus tareas?"
                    else "Ya no hay más sugerencias. ¿Quieres ver tus tareas?",
                    fontSize = Letra.titular,
                )
                Button(onClick = onBack, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                    Text("Ver mis tareas", fontSize = Letra.titulo)
                }
            } else {
                picks.forEach { t ->
                    SoftCard {
                        run {
                            Text(t.nextStep?.takeIf { it.isNotBlank() } ?: t.title, fontSize = Letra.titular, fontWeight = FontWeight.SemiBold)
                            val why = reasonHint(t.reason)
                                ?: if (t.dueAt != null && t.dueAt < now) "Viene de antes. Buen momento para sacarla." else null
                            if (why != null) Text(why, fontSize = Letra.grande)
                            Button(onClick = { onStart(t) }, modifier = Modifier.fillMaxWidth().height(60.dp)) {
                                Text("Empezar", fontSize = Letra.titulo)
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = { skip = skip + picks.map { it.id } },
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                ) { Text("Otra sugerencia", fontSize = Letra.titulo) }
            }
        }
    }
    BottomActions { SoftButton("Volver", { if (minutes != null) { minutes = null; skip = emptySet() } else onBack() }) }
    }
}
