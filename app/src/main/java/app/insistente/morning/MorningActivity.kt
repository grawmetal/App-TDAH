package app.insistente.morning

import app.insistente.day.DayReceiver
import app.insistente.ui.Letra
import androidx.compose.foundation.layout.safeDrawingPadding
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.insistente.MainActivity
import app.insistente.app
import app.insistente.data.TaskEntity
import app.insistente.ui.InsistenteTheme
import app.insistente.ui.formatWhen
import java.time.ZoneId

/** La pantalla de la mañana: sale sola con lo del día. Se cierra tocando una tarea o "Ya la vi". */
class MorningActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        val undatedIds = intent.getLongArrayExtra(EXTRA_UNDATED)?.toSet() ?: emptySet()
        setContent {
            InsistenteTheme {
                MorningScreen(
                    undatedIds = undatedIds,
                    onOpenTask = {
                        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        finish()
                    },
                    onSeen = { finish() },
                    onPlanDay = {
                        startActivity(
                            Intent(this, MainActivity::class.java)
                                .putExtra(DayReceiver.EXTRA_OPEN_DAY, true)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                        )
                        finish()
                    },
                )
            }
        }
    }

    companion object {
        const val EXTRA_UNDATED = "undated"
    }
}

@Composable
private fun MorningScreen(undatedIds: Set<Long>, onOpenTask: () -> Unit, onSeen: () -> Unit, onPlanDay: () -> Unit) {
    val context = LocalContext.current
    val flow = remember { context.app.db.taskDao().observeAll() }
    val all by flow.collectAsState(initial = null)
    val tasks = all ?: return
    // "Hoy" y seguimientos se calculan al momento; las sin fecha son las que se eligieron al sonar.
    val m = buildMorning(tasks, System.currentTimeMillis(), ZoneId.systemDefault(), Int.MAX_VALUE)
    val undated = tasks.filter { it.id in undatedIds }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.primaryContainer) {
        Column(Modifier.safeDrawingPadding().padding(20.dp)) {
            Text("Buenos días", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(top = 24.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f).padding(vertical = 16.dp),
            ) {
                if (m.due.isNotEmpty()) {
                    item { Section("Para hoy") }
                    items(m.due, key = { "d${it.id}" }) { MorningCard(it, it.dueAt?.let { d -> formatWhen(d) }, onOpenTask) }
                }
                if (m.followUps.isNotEmpty()) {
                    item { Section("Preguntar hoy") }
                    items(m.followUps, key = { "f${it.id}" }) {
                        MorningCard(it, it.waitingFor?.let { w -> "¿Ya te respondió $w?" }, onOpenTask)
                    }
                }
                if (undated.isNotEmpty()) {
                    item { Section("No lo olvides") }
                    items(undated, key = { "u${it.id}" }) { MorningCard(it, reasonHint(it.reason), onOpenTask) }
                }
            }
            Button(onClick = onPlanDay, modifier = Modifier.fillMaxWidth().height(72.dp)) {
                Text("Anotar mi día", fontSize = Letra.titular)
            }
            androidx.compose.material3.TextButton(onClick = onSeen, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("Ya la vi", fontSize = Letra.grande)
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, fontSize = Letra.titulo, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun MorningCard(task: TaskEntity, detail: String?, onOpen: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Column(Modifier.padding(16.dp)) {
            Text(task.nextStep?.takeIf { it.isNotBlank() } ?: task.title, fontSize = Letra.titulo, fontWeight = FontWeight.SemiBold)
            if (detail != null) Text(detail, fontSize = Letra.grande)
        }
    }
}
