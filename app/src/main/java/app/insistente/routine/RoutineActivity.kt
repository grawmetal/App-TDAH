package app.insistente.routine

import app.insistente.ui.CelebrationOverlay
import androidx.compose.ui.Alignment
import app.insistente.ui.Letra
import androidx.compose.foundation.layout.safeDrawingPadding
import android.content.Context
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
import app.insistente.alert.AlarmSound
import app.insistente.alert.AlarmKind
import app.insistente.alert.Avisos
import app.insistente.alarm.Level
import app.insistente.ui.rememberHomeSsid
import app.insistente.ui.ConfirmByGesture
import app.insistente.ui.ConfirmDoneDialog
import app.insistente.ui.SwipeToConfirm
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import app.insistente.routine.mark as markItem
import app.insistente.ui.SenalTheme
import app.insistente.widget.NextWidget
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.ColumnScope
import app.insistente.ui.isLandscape
import app.insistente.ui.ScrollColumn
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
        val routine = dao.byId(item.routineId) ?: return@withLock null
        val day = routineSlot(routine, now, ZoneId.systemDefault())
        when (val r = markItem(item, outcome, dao.logs(day), day, now)) {
            is MarkResult.Marked -> {
                dao.insertLog(r.log)
                if (isComplete(dao.items(routine.id), dao.logs(day), day)) {
                    RoutineReceiver.stop(context, routine)
                }
                null
            }
            is MarkResult.AlreadyMarked ->
                (if (routine.everyHours > 0) "Ya la marcaste en esta toma, a las " else "Ya la marcaste hoy a las ") + hhmm(r.at)
        }
    }

    /**
     * "Voy a tomarla": calla la rutina y en unos minutos vuelve a preguntar "¿Ya la tomaste?".
     * También sirve para "Todavía no" en esa pregunta: otros minutos y vuelve a preguntar.
     */
    suspend fun goingToTake(context: Context, routine: RoutineEntity) {
        val dao = context.app.db.routineDao()
        val fresh = dao.byId(routine.id) ?: return
        val slot = routineSlot(fresh, System.currentTimeMillis(), ZoneId.systemDefault())
        val going = fresh.copy(goingSlot = slot)
        dao.update(going)
        RoutineReceiver.stop(context, going)
        RoutineReceiver.scheduleRing(
            context, routine.id, Level.NOTIFY, System.currentTimeMillis() + CONFIRM_AFTER_MINUTES * 60_000L,
        )
    }

    /**
     * Apagar o prender una rutina sin borrarla. Apagada no suena, no avisa antes y no sale en el widget.
     * Si estaba sonando, se calla en ese momento.
     */
    suspend fun setEnabled(context: Context, routine: RoutineEntity, on: Boolean) {
        val dao = context.app.db.routineDao()
        val fresh = dao.byId(routine.id) ?: return
        val updated = if (on) fresh.copy(enabled = true)
        else fresh.copy(enabled = false, alertLevel = null, pausedUntilHome = false, pausedDay = null)
        dao.update(updated)
        RoutineReceiver.scheduleDaily(context, updated)
        if (!on) RoutineReceiver.stop(context, updated)
        NextWidget.refresh(context)
    }

    /**
     * "Ya la tomé" desde la lista, sin esperar la alarma.
     * Devuelve el nombre de la toma que se marcó ("de las 20:00"), o null si no había nada que marcar.
     */
    suspend fun takeEarly(context: Context, routine: RoutineEntity): String? = markLock.withLock {
        val dao = context.app.db.routineDao()
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val items = dao.items(routine.id)
        val current = routineSlot(routine, now, zone)
        val slot = takeEarlySlot(routine, now, zone, pendingItems(items, dao.logs(current), current).isNotEmpty())
            ?: return@withLock null
        val pending = pendingItems(items, dao.logs(slot), slot)
        if (pending.isEmpty()) return@withLock null
        for (item in pending) dao.insertLog(RoutineLog(itemId = item.id, routineDay = slot, outcome = Outcome.TAKEN, at = now))
        // Si estaba sonando por esta toma, se calla.
        if (slot == current) RoutineReceiver.stop(context, routine)
        slotName(routine, slot, zone)
    }

    /** "Ahora no puedo": calla la rutina y vuelve a sonar en [minutes] minutos. */
    suspend fun snooze(context: Context, routine: RoutineEntity, minutes: Int) {
        RoutineReceiver.stop(context, routine)
        RoutineReceiver.scheduleRing(context, routine.id, Level.NOTIFY, System.currentTimeMillis() + minutes * 60_000L)
    }

    /** "No estoy en casa": pausa la rutina hasta que te conectes al Wi-Fi de casa. */
    suspend fun pauseNotHome(context: Context, routine: RoutineEntity) {
        val slot = routineSlot(routine, System.currentTimeMillis(), ZoneId.systemDefault())
        val paused = routine.copy(pausedUntilHome = true, pausedDay = slot)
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
    private val sound by lazy { AlarmSound(this, AlarmKind.ROUTINE) }
    private var routineId by mutableLongStateOf(-1L)

    /** Llegaste con "Ya la tomé" desde el aviso: la pantalla no suena. */
    private var quiet = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        routineId = intent.getLongExtra(RoutineReceiver.EXTRA_ROUTINE_ID, -1)
        quiet = intent.getBooleanExtra(EXTRA_QUIET, false)
        setContent {
            SenalTheme {
                // key: si llega otra rutina, la pantalla se rehace para esa rutina.
                androidx.compose.runtime.key(routineId) {
                    RoutineScreen(routineId, onUserResponded = { stopSound() }, onClose = { closeOrNext() })
                }
            }
        }
    }

    /** Si otra rutina sigue sonando (iban juntas en el aviso), se muestra; si no, se cierra. Una por una. */
    private fun closeOrNext() {
        lifecycleScope.launch {
            val next = RoutineReceiver.ringingGroup(this@RoutineActivity).firstOrNull { it.first.id != routineId }
            if (next != null) { routineId = next.first.id; startSound() } else finish()
        }
    }

    /** Otra rutina sonó mientras esta pantalla estaba abierta: mostrar la nueva. */
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        sound.resetSilence()
        setIntent(intent)
        quiet = intent.getBooleanExtra(EXTRA_QUIET, false)
        if (quiet) sound.stop()
        val id = intent.getLongExtra(RoutineReceiver.EXTRA_ROUTINE_ID, -1)
        // Si cambia a otra rutina, el sonido de la anterior se apaga; la nueva suena solo si de verdad está sonando.
        if (id != -1L && id != routineId) { sound.stop(); routineId = id }
        startSound()
    }

    override fun onStart() {
        super.onStart()
        sound.attach()
        lifecycleScope.launch {
            startSound()
            // Ya la estás viendo: el aviso de arriba deja de sonar.
            RoutineReceiver.refreshGroup(this@RoutineActivity)
        }
    }

    override fun onStop() {
        super.onStop()
        sound.detach()
    }

    override fun onDestroy() {
        sound.detach()
        super.onDestroy()
    }

    private fun startSound() {
        if (quiet) return
        lifecycleScope.launch {
            // Solo suena si la rutina de verdad está sonando: no para "¿Ya la tomaste?" (es un aviso suave),
            // ni si está apagada o en pausa.
            val r = app.db.routineDao().byId(routineId) ?: return@launch
            if (r.alertLevel == null || !r.enabled || r.pausedUntilHome) return@launch
            val aviso = Avisos.count(this@RoutineActivity, Avisos.routineKey(r.id, routineSlot(r, System.currentTimeMillis(), ZoneId.systemDefault())))
            sound.start(aviso.coerceAtLeast(1))
        }
    }

    /** Botones de volumen: callan la alarma al instante, sin marcar nada, para decidir con calma. */
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        if ((keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP) && sound.playing) {
            sound.silence()
            android.widget.Toast.makeText(this, "Alarma callada. Decide con calma.", android.widget.Toast.LENGTH_SHORT).show()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }


    private fun stopSound() = sound.stop()

    companion object {
        const val EXTRA_QUIET = "quiet"
    }
}

@Composable
private fun RoutineScreen(routineId: Long, onUserResponded: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = context.app.db.routineDao()
    val routines by remember { dao.observeAll() }.collectAsState(initial = null)
    val allItems by remember { dao.observeItems() }.collectAsState(initial = null)
    // La toma se fija al abrir la pantalla (una vez que se sabe qué rutina es).
    val loadedRoutine = routines?.firstOrNull { it.id == routineId }
    val day = remember(loadedRoutine?.everyHours, loadedRoutine?.hour, loadedRoutine?.minute) {
        loadedRoutine?.let { routineSlot(it, System.currentTimeMillis(), ZoneId.systemDefault()) }
    }
    val logsFlow: kotlinx.coroutines.flow.Flow<List<RoutineLog>?> = remember(day) {
        if (day != null) dao.observeLogs(day) else kotlinx.coroutines.flow.flowOf(null)
    }
    val logs by logsFlow.collectAsState(initial = null)
    var message by remember { mutableStateOf<String?>(null) }
    var skipping by remember { mutableStateOf<RoutineItem?>(null) }
    var taking by remember { mutableStateOf<RoutineItem?>(null) }
    var snoozing by remember { mutableStateOf(false) }
    val homeSsid = rememberHomeSsid()

    // Mientras falte algo, el botón "atrás" no la cierra.
    BackHandler { }

    val routine = routines?.firstOrNull { it.id == routineId }
    val items = allItems?.filter { it.routineId == routineId }
    val todayLogs = logs
    if (routines != null && routine == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    if (routine == null || items == null || todayLogs == null || day == null) return
    val repeats = routine.everyHours > 0
    val complete = isComplete(items, todayLogs, day)
    val confirming = isConfirming(routine, day)
    val pendingCount = items.count { i -> todayLogs.none { it.itemId == i.id } }
    val one = pendingCount <= 1
    // Al terminar: festejo si tomaste algo; si todo fue "no la tomo", se cierra sin festejo.
    if (complete) {
        LaunchedEffect(Unit) { onUserResponded() }
        if (todayLogs.any { it.outcome == Outcome.TAKEN }) {
            CelebrationOverlay(routine.name) { onClose() }
        } else {
            LaunchedEffect(Unit) { delay(800); onClose() }
        }
        return
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        val landscape = isLandscape()
        val header: @Composable ColumnScope.() -> Unit = {
                Text(routine.name, style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(top = if (landscape) 0.dp else 24.dp))
                // Si sonaban varias rutinas juntas, se ven una por una.
                val others = routines.orEmpty().count { it.id != routine.id && it.alertLevel != null && it.enabled && !it.pausedUntilHome }
                if (others > 0) Text(if (others == 1) "Después viene 1 rutina más." else "Después vienen $others rutinas más.", style = MaterialTheme.typography.bodyLarge)
                Text(
                    when {
                        complete -> "¡Listo! Todo marcado."
                        confirming -> if (one) "¿Ya la tomaste?" else "¿Ya las tomaste? Marca cada una:"
                        else -> "Te toca:"
                    },
                    style = MaterialTheme.typography.titleLarge,
                )
                message?.let { Text(it, fontSize = Letra.grande, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error) }
        }
        val list: @Composable ColumnScope.() -> Unit = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                    items(items, key = { it.id }) { item ->
                        val log = todayLogs.firstOrNull { it.itemId == item.id }
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(item.name, fontSize = Letra.titulo, fontWeight = FontWeight.SemiBold)
                                if (log != null) {
                                    Text(
                                        (if (log.outcome == Outcome.TAKEN) "Tomada a las " else if (repeats) "Saltada esta vez, a las " else "Saltada hoy, a las ") + hhmm(log.at),
                                        fontSize = Letra.grande,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                // Primero "Voy a tomarla" (abajo); la marca llega después, con la pregunta.
                                // La pantalla ya pregunta "¿Ya la tomaste?": se contesta deslizando, como en toda la app.
                                if (confirming && log == null) {
                                    SwipeToConfirm(label = "Desliza: ya la tomé", onConfirmed = {
                                        onUserResponded()
                                        scope.launch { message = RoutineActions.mark(context, item, Outcome.TAKEN) }
                                    })
                                }
                                if (log == null) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        // Saltar es discreto y pide confirmación: no se toca por nervios.
                                        TextButton(onClick = { onUserResponded(); skipping = item }, modifier = Modifier.weight(1f)) {
                                            Text(if (repeats) "Esta vez no la tomo…" else "Hoy no la tomo…", fontSize = Letra.normal, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        // Con varias medicinas: marca solo las que ya tomaste; las demás siguen insistiendo.
                                        if (!confirming) {
                                            androidx.compose.material3.FilledTonalButton(
                                                onClick = { onUserResponded(); taking = item },
                                                shape = MaterialTheme.shapes.small,
                                            ) { Text("Ya la tomé", fontSize = Letra.grande) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
        }
        val buttons: @Composable ColumnScope.() -> Unit = {
                if (!complete && !confirming) {
                    Button(
                        onClick = {
                            onUserResponded()
                            scope.launch { RoutineActions.goingToTake(context, routine); onClose() }
                        },
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth().height(80.dp),
                    ) { Text(if (one) "Voy a tomarla" else "Voy a tomarlas", fontSize = Letra.enorme, fontWeight = FontWeight.ExtraBold) }
                    Text(
                        "En $CONFIRM_AFTER_MINUTES minutos te pregunto si ya la${if (one) "" else "s"} tomaste.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (!complete && confirming) {
                    OutlinedButton(
                        onClick = {
                            onUserResponded()
                            scope.launch { RoutineActions.goingToTake(context, routine); onClose() }
                        },
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier.fillMaxWidth().height(64.dp),
                    ) { Text("Todavía no, pregúntame en $CONFIRM_AFTER_MINUTES min", fontSize = Letra.grande, color = MaterialTheme.colorScheme.onSurface) }
                }
                if (!complete) {
                    OutlinedButton(
                        onClick = { onUserResponded(); snoozing = true },
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier.fillMaxWidth().height(64.dp),
                    ) { Text("Ahora no puedo", fontSize = Letra.titulo, color = MaterialTheme.colorScheme.onSurface) }
                }
        }
        // En horizontal: la lista a la izquierda y los botones a la derecha (se pueden deslizar).
        if (landscape) {
            Row(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) { header(); list() }
                ScrollColumn(Modifier.weight(1f).fillMaxHeight(), Arrangement.spacedBy(12.dp, Alignment.CenterVertically), content = buttons)
            }
        } else {
            Column(Modifier.safeDrawingPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { header(); list(); buttons() }
        }
    }

    taking?.let { item ->
        ConfirmDoneDialog(
            title = item.name,
            heading = "Ya la tomé",
            question = "¿De verdad ya tomaste \"${item.name}\"?",
            swipeLabel = "Desliza: ya la tomé",
            onConfirmed = {
                taking = null
                scope.launch { message = RoutineActions.mark(context, item, Outcome.TAKEN) }
            },
            onDismiss = { taking = null },
        )
    }

    skipping?.let { item ->
        AlertDialog(
            onDismissRequest = { skipping = null },
            title = { Text(if (repeats) "¿Seguro que esta vez no tomas \"${item.name}\"?" else "¿Seguro que hoy no tomas \"${item.name}\"?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Si solo no puedes ahora, mejor usa \"Ahora no puedo\".", fontSize = Letra.grande)
                    ConfirmByGesture(onConfirmed = {
                        scope.launch { message = RoutineActions.mark(context, item, Outcome.SKIPPED) }
                        skipping = null
                    })
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { skipping = null }) { Text("Volver", fontSize = Letra.grande) } },
        )
    }

    if (snoozing) {
        AlertDialog(
            onDismissRequest = { snoozing = false },
            title = { Text("¿Cuándo te lo recuerdo?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SNOOZE_OPTIONS.map { it to snoozeLabel(it) }.forEach { (min, label) ->
                        Button(
                            onClick = {
                                snoozing = false
                                scope.launch { RoutineActions.snooze(context, routine, min); onClose() }
                            },
                            modifier = Modifier.fillMaxWidth().height(60.dp),
                        ) { Text(label, fontSize = Letra.titulo) }
                    }
                    if (homeSsid != null) {
                        Button(
                            onClick = {
                                snoozing = false
                                scope.launch { RoutineActions.pauseNotHome(context, routine); onClose() }
                            },
                            modifier = Modifier.fillMaxWidth().height(60.dp),
                        ) { Text("Al llegar a casa", fontSize = Letra.titulo) }
                    } else {
                        Text("Para \"Al llegar a casa\", elige tu Wi-Fi en Ajustes.", fontSize = Letra.normal)
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { snoozing = false }) { Text("Volver", fontSize = Letra.grande) } },
        )
    }
}
