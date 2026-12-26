package app.insistente.alert

import app.insistente.ui.Letra
import app.insistente.MainActivity
import app.insistente.focus.Foco
import app.insistente.focus.defaultFocusMinutes
import app.insistente.ui.Senal
import app.insistente.ui.tomorrowSameTime
import app.insistente.alarm.EscalationPlanner
import app.insistente.ui.CelebrationOverlay
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.safeDrawingPadding
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import app.insistente.ui.ConfirmDoneStep
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import app.insistente.app
import app.insistente.data.TaskEntity
import app.insistente.ui.SenalTheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import app.insistente.ui.isLandscape
import app.insistente.ui.AdaptivePane
import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.BorderStroke
import app.insistente.ui.pickDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * La pantalla completa de la alarma. Sale encima de todo, incluso con el teléfono bloqueado.
 * Muestra todas las tareas que deben sonar, cada una con solo tres botones.
 */
class AlertActivity : ComponentActivity() {
    private val sound by lazy { AlarmSound(this, AlarmKind.TASK) }

    /** Cada vez que llega "Ya lo hice" desde la notificación, la pantalla abre directo el paso de deslizar. */
    private var confirmRequest by mutableIntStateOf(0)

    /** Vienes a decir "Ya lo hice": la pantalla no suena. */
    private var quiet = false

    private fun readConfirm(intent: android.content.Intent?) {
        if (intent?.getBooleanExtra(EXTRA_CONFIRM, false) == true) {
            quiet = true
            stopSound()
            confirmRequest++
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        readConfirm(intent)

        setContent {
            SenalTheme {
                AlertScreen(
                    confirmRequest = confirmRequest,
                    onUserResponded = { stopSound() },
                    onNothingLeft = { finish() },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        sound.attach()
        lifecycleScope.launch {
            val due = groupDue(app.db.taskDao().all(), System.currentTimeMillis())
            if (due.isEmpty()) finish() else startSound()
            // Ya la estás viendo: el aviso de arriba deja de sonar (si sonaba sin parar por estar viendo un video).
            AlertNotifier.show(this@AlertActivity, null, alert = false)
        }
    }

    /** Volvió a sonar mientras la pantalla estaba abierta: que vuelva el sonido. */
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_CONFIRM, false)) { readConfirm(intent); return }
        quiet = false
        sound.resetSilence()
        lifecycleScope.launch {
            if (groupDue(app.db.taskDao().all(), System.currentTimeMillis()).isNotEmpty()) startSound()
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
            val first = groupDue(app.db.taskDao().all(), System.currentTimeMillis()).firstOrNull() ?: return@launch
            sound.start(Avisos.count(this@AlertActivity, Avisos.taskKey(first)).coerceAtLeast(1))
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
        const val EXTRA_CONFIRM = "confirm"
    }
}

@Composable
private fun AlertScreen(confirmRequest: Int, onUserResponded: () -> Unit, onNothingLeft: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tasksFlow = remember { context.app.db.taskDao().observeAll() }
    val all by tasksFlow.collectAsState(initial = null)
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val errors = remember { mutableStateMapOf<Long, String>() }

    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            now = System.currentTimeMillis()
        }
    }

    var celebrating by remember { mutableStateOf<String?>(null) }
    var handledConfirm by remember { mutableIntStateOf(0) }
    val loaded = all ?: return
    val due = groupDue(loaded, now)
    LaunchedEffect(due.isEmpty(), celebrating) {
        if (due.isEmpty() && celebrating == null) onNothingLeft()
    }
    celebrating?.let { title ->
        CelebrationOverlay(title) { celebrating = null }
        return
    }
    if (due.isEmpty()) return

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 20.dp)) {
            // Una a la vez: aunque haya varias, solo ves la primera. Al responderla, aparece la siguiente.
            val task = due.first()
            val aviso = Avisos.count(context, Avisos.taskKey(task)).coerceAtLeast(1)
            val landscape = isLandscape()
            val top: @Composable ColumnScope.() -> Unit = {
                if (!landscape) Spacer(Modifier.height(32.dp))
                Text("Te toca", style = MaterialTheme.typography.titleLarge)
                Text(
                    avisoLabel(aviso) + if (due.size > 1) ". Después vienen ${due.size - 1} más." else ".",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            // La tarea y sus botones se acomodan abajo, donde llega el pulgar (en horizontal, a la derecha).
            run {
                androidx.compose.runtime.key(task.id) {
                    AlertCard(
                        task = task,
                        // Solo la tarea de arriba (la que nombra el aviso), y una sola vez por cada toque.
                        confirmNow = confirmRequest > handledConfirm,
                        onConfirmHandled = { handledConfirm = confirmRequest },
                        top = top,
                        stuck = aviso >= EscalationPlanner.CALM_AFTER_AVISOS,
                        error = errors[task.id],
                        onFirstStep = { step ->
                            onUserResponded()
                            scope.launch { AlertActions.startWithFirstStep(context, task, step) }
                            openFocus(context, task, step.trim())
                        },
                        onTomorrow = {
                            onUserResponded()
                            scope.launch {
                                val fresh = context.app.db.taskDao().byId(task.id) ?: return@launch
                                AlertActions.postpone(context, fresh, tomorrowSameTime(fresh.dueAt, System.currentTimeMillis()))
                            }
                        },
                        onStart = {
                            onUserResponded()
                            scope.launch { AlertActions.startNow(context, task) }
                            openFocus(context, task, task.nextStep?.takeIf { it.isNotBlank() } ?: task.title)
                        },
                        onDone = {
                            onUserResponded()
                            celebrating = task.title
                            scope.launch { AlertActions.markDone(context, task) }
                        },
                        onAskDone = onUserResponded,
                        onPostpone = {
                            onUserResponded()
                            pickDateTime(context, System.currentTimeMillis()) { picked ->
                                scope.launch {
                                    val fresh = context.app.db.taskDao().byId(task.id) ?: return@launch
                                    val ok = AlertActions.postpone(context, fresh, picked)
                                    if (ok) errors.remove(task.id) else errors[task.id] = "Esa hora ya pasó. Elige una más tarde."
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

/**
 * Una tarea que suena. El texto es lo más grande de la pantalla.
 * "Empezar ahora" es el botón fuerte; "Ya lo hice" es más discreto a propósito,
 * para que no se toque por reflejo solo para callar la alarma.
 */
@Composable
private fun AlertCard(
    task: TaskEntity,
    confirmNow: Boolean,
    onConfirmHandled: () -> Unit,
    top: @Composable ColumnScope.() -> Unit,
    stuck: Boolean,
    error: String?,
    onFirstStep: (String) -> Unit,
    onTomorrow: () -> Unit,
    onStart: () -> Unit,
    onDone: () -> Unit,
    onAskDone: () -> Unit,
    onPostpone: () -> Unit,
) {
    // "Ya lo hice" no cierra al tocarlo: abre un paso donde hay que deslizar para confirmar.
    var confirming by remember { mutableStateOf(false) }
    // Llegaste con "Ya lo hice" desde la notificación: directo a deslizar.
    LaunchedEffect(confirmNow) { if (confirmNow) { onAskDone(); confirming = true; onConfirmHandled() } }
    if (stuck && !confirming) {
        StuckCard(task, top, error, onStart, onFirstStep, onPostpone, onTomorrow, onDone = {
            onAskDone()
            confirming = true
        })
        return
    }
    AdaptivePane(top = top, info = {
        Text(AlertNotifier.displayText(task), style = MaterialTheme.typography.displayMedium)
        if (!task.nextStep.isNullOrBlank()) Text("Es parte de: ${task.title}", style = MaterialTheme.typography.bodyLarge)
    }, actions = {
        Button(
            onClick = onStart,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().height(80.dp),
        ) { Text("Empezar ahora", fontSize = Letra.enorme, fontWeight = FontWeight.ExtraBold) }
        if (confirming) {
            ConfirmDoneStep(
                title = task.title,
                onConfirmed = onDone,
                onCancel = { confirming = false },
            )
        } else {
            OutlinedButton(
                onClick = {
                    onAskDone()
                    confirming = true
                },
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.fillMaxWidth().height(64.dp),
            ) { Text("Ya lo hice", fontSize = Letra.titulo, color = MaterialTheme.colorScheme.onSurface) }
        }
        TextButton(onClick = onPostpone, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text("Posponer a otra hora…", fontSize = Letra.grande, color = MaterialTheme.colorScheme.onSurface)
        }
        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error, fontSize = Letra.grande, fontWeight = FontWeight.Bold)
        }
    })
}

/**
 * Después de muchos avisos sin respuesta, la alarma no grita más: pregunta qué pasa.
 * Casi siempre es que la tarea es muy grande o la hora no sirve.
 */
@Composable
private fun StuckCard(
    task: TaskEntity,
    top: @Composable ColumnScope.() -> Unit,
    error: String?,
    onStart: () -> Unit,
    onFirstStep: (String) -> Unit,
    onPostpone: () -> Unit,
    onTomorrow: () -> Unit,
    onDone: () -> Unit,
) {
    var askingStep by remember { mutableStateOf(false) }
    AdaptivePane(spacing = 12.dp, top = top, info = {
        Text(AlertNotifier.displayText(task), style = MaterialTheme.typography.titleLarge)
        Text("Llevas rato sin poder. ¿Qué pasa?", style = MaterialTheme.typography.displaySmall)
    }, actions = {
        ChoiceButton("Es muy grande: ¿cuál es el primer paso?") { askingStep = true }
        ChoiceButton("Cámbiala de hora", onPostpone)
        ChoiceButton("Hoy no, pásala a mañana", onTomorrow)
        Button(
            onClick = onStart,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().height(72.dp),
        ) { Text("Empezar ahora", fontSize = Letra.enorme, fontWeight = FontWeight.ExtraBold) }
        TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
            Text("Ya lo hice", fontSize = Letra.grande, color = MaterialTheme.colorScheme.onSurface)
        }
        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error, fontSize = Letra.grande, fontWeight = FontWeight.Bold)
        }
    })
    if (askingStep) {
        var step by remember { mutableStateOf("") }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { askingStep = false },
            title = { Text("¿Qué es lo más chiquito que puedes hacer ya?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Algo de 2 minutos. Ejemplo: \"abrir la plantilla\".", fontSize = Letra.normal)
                    androidx.compose.material3.OutlinedTextField(
                        value = step,
                        onValueChange = { step = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = step.isNotBlank(), onClick = { askingStep = false; onFirstStep(step) }) {
                    Text("Empezar con eso", fontSize = Letra.grande)
                }
            },
            dismissButton = { TextButton(onClick = { askingStep = false }) { Text("Volver", fontSize = Letra.grande) } },
        )
    }
}

/** Opción clara y tranquila: fondo blanco, texto marino, a lo ancho. */
@Composable
private fun ChoiceButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = Senal.Tarjeta,
            contentColor = Senal.Marino,
        ),
        modifier = Modifier.fillMaxWidth().height(56.dp),
    ) { Text(text, fontSize = Letra.grande, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth()) }
}

/** "Empezar ahora": arranca el reloj y abre la app en él. */
private fun openFocus(context: android.content.Context, task: TaskEntity, title: String) {
    Foco.start(context, task.id, title, defaultFocusMinutes(task.duration?.minutes))
    runCatching {
        context.startActivity(
            android.content.Intent(context, MainActivity::class.java)
                .putExtra(Foco.EXTRA_OPEN_FOCUS, true)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
    }
}
