package app.insistente.routine

import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import app.insistente.app
import app.insistente.routine.mark as markItem
import app.insistente.ui.SenalTheme
import androidx.compose.foundation.BorderStroke
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object RoutineActions {
    /** Marca un elemento. Devuelve el aviso a mostrar si ya estaba marcado hoy. */
    /** Un solo marcado a la vez: un doble toque rápido no guarda dos veces. */
    private val markLock = Mutex()

    suspend fun mark(context: Context, item: RoutineItem, outcome: Outcome): String? = markLock.withLock {
        val dao = context.app.db.routineDao()
        val now = System.currentTimeMillis()
        val day = routineDay(now, ZoneId.systemDefault())
        when (val r = markItem(item, outcome, dao.logs(day), day, now)) {
            is MarkResult.Marked -> {
                dao.insertLog(r.log)
                val routine = dao.byId(item.routineId)
                if (routine != null && isComplete(dao.items(routine.id), dao.logs(day), day)) {
                    RoutineReceiver.stop(context, routine)
                }
                null
            }
            is MarkResult.AlreadyMarked -> "Ya la marcaste hoy a las ${hhmm(r.at)}"
        }
    }

    /** "No estoy en casa": pausa la rutina hasta que te conectes al Wi-Fi de casa. */
    suspend fun pauseNotHome(context: Context, routine: RoutineEntity) {
        val day = routineDay(System.currentTimeMillis(), ZoneId.systemDefault())
        val paused = routine.copy(pausedUntilHome = true, pausedDay = day)
        context.app.db.routineDao().update(paused)
        RoutineReceiver.stop(context, paused)
        HomeWifi.registerCallback(context)
    }
}

private val hhmmFmt = DateTimeFormatter.ofPattern("HH:mm")
fun hhmm(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(hhmmFmt)

/**
 * La pantalla de la rutina: una casilla por elemento con "Tomada" y "Hoy no la tomo".
 * No se puede cerrar hasta marcarlos todos (o pausar con "No estoy en casa").
 */
class RoutineActivity : ComponentActivity() {
    private var ringtone: Ringtone? = null
    private var routineId by mutableLongStateOf(-1L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        routineId = intent.getLongExtra(RoutineReceiver.EXTRA_ROUTINE_ID, -1)
        setContent {
            SenalTheme {
                // key: si llega otra rutina, la pantalla se rehace para esa rutina.
                androidx.compose.runtime.key(routineId) {
                    RoutineScreen(routineId, onUserResponded = { stopSound() }, onClose = { finish() })
                }
            }
        }
    }

    /** Otra rutina sonó mientras esta pantalla estaba abierta: mostrar la nueva. */
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val id = intent.getLongExtra(RoutineReceiver.EXTRA_ROUTINE_ID, -1)
        if (id != -1L) routineId = id
        startSound()
    }

    override fun onStart() {
        super.onStart()
        lifecycleScope.launch {
            val r = app.db.routineDao().byId(routineId)
            if (r?.alertLevel != null) startSound()
        }
    }

    override fun onStop() {
        super.onStop()
        stopSound()
    }

    private fun startSound() {
        if (ringtone?.isPlaying == true) return
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        ringtone = RingtoneManager.getRingtone(this, uri)?.apply {
            audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
            isLooping = true
            play()
        }
    }

    private fun stopSound() {
        ringtone?.stop()
        ringtone = null
    }
}

@Composable
private fun RoutineScreen(routineId: Long, onUserResponded: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = context.app.db.routineDao()
    val day = remember { routineDay(System.currentTimeMillis(), ZoneId.systemDefault()) }
    val routines by remember { dao.observeAll() }.collectAsState(initial = null)
    val allItems by remember { dao.observeItems() }.collectAsState(initial = null)
    val logs by remember { dao.observeLogs(day) }.collectAsState(initial = null)
    var message by remember { mutableStateOf<String?>(null) }

    // Mientras falte algo, el botón "atrás" no la cierra.
    BackHandler { }

    val routine = routines?.firstOrNull { it.id == routineId }
    val items = allItems?.filter { it.routineId == routineId }
    val todayLogs = logs
    if (routines != null && routine == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    if (routine == null || items == null || todayLogs == null) return
    val complete = isComplete(items, todayLogs, day)
    LaunchedEffect(complete) {
        if (complete) { onUserResponded(); delay(1_500); onClose() }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(routine.name, style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(top = 24.dp))
            Text(if (complete) "¡Listo! Todo marcado." else "Marca cada una:", fontSize = 20.sp)
            message?.let { Text(it, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error) }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                items(items, key = { it.id }) { item ->
                    val log = todayLogs.firstOrNull { it.itemId == item.id }
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(item.name, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                            if (log != null) {
                                Text(
                                    (if (log.outcome == Outcome.TAKEN) "Tomada a las " else "Saltada hoy, a las ") + hhmm(log.at),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val onMark = { outcome: Outcome ->
                                    onUserResponded()
                                    scope.launch { message = RoutineActions.mark(context, item, outcome) }
                                    Unit
                                }
                                Button(onClick = { onMark(Outcome.TAKEN) }, modifier = Modifier.weight(1f).height(60.dp)) {
                                    Text("Tomada", fontSize = 20.sp)
                                }
                                OutlinedButton(onClick = { onMark(Outcome.SKIPPED) }, border = BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface), modifier = Modifier.weight(1f).height(60.dp)) {
                                    Text("Hoy no la tomo", fontSize = 17.sp)
                                }
                            }
                        }
                    }
                }
            }
            if (!complete && routine.canPauseNotHome) {
                OutlinedButton(
                    onClick = {
                        onUserResponded()
                        scope.launch { RoutineActions.pauseNotHome(context, routine); onClose() }
                    },
                    modifier = Modifier.fillMaxWidth().height(64.dp),
                ) { Text("No estoy en casa", fontSize = 21.sp) }
            }
        }
    }
}
