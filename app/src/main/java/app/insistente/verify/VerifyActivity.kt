package app.insistente.verify

import app.insistente.ui.Letra
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.safeDrawingPadding
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.insistente.app
import app.insistente.data.TaskEntity
import app.insistente.ui.SenalTheme
import app.insistente.data.TaskStatus
import app.insistente.ui.CelebrationOverlay
import app.insistente.ui.SwipeToConfirm
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Pantalla "¿Seguro que lo hiciste?". En tareas muy importantes pide una foto antes de cerrar. */
class VerifyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Se ve igual que las alarmas (amarillo): todas las pantallas que interrumpen tienen el mismo look.
        forcedId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        setContent { SenalTheme { VerifyScreen(forcedId = forcedId, onNothingLeft = { finish() }) } }
    }

    /** Una tarea "por confirmar" que quieres cerrar ya desde la lista, sin esperar a que llegue la pregunta. */
    private var forcedId by mutableLongStateOf(-1L)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val id = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (id != -1L) forcedId = id
    }

    companion object {
        const val EXTRA_TASK_ID = "verifyTaskId"
    }
}

@Composable
private fun VerifyScreen(forcedId: Long, onNothingLeft: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val flow = remember { context.app.db.taskDao().observeAll() }
    val all by flow.collectAsState(initial = null)
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { delay(15_000); now = System.currentTimeMillis() }
    }
    // La tarea muy importante que está esperando su foto.
    var needsProof by remember { mutableStateOf<TaskEntity?>(null) }
    var celebrating by remember { mutableStateOf<String?>(null) }
    var askExtra by remember { mutableStateOf<TaskEntity?>(null) }
    // Se guarda aunque Android cierre la app mientras la cámara está abierta.
    var photoTaskId by rememberSaveable { mutableStateOf<Long?>(null) }
    var photoUri by rememberSaveable { mutableStateOf<String?>(null) }
    var cameraError by remember { mutableStateOf(false) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val id = photoTaskId
        val uri = photoUri
        photoTaskId = null
        photoUri = null
        if (ok && id != null && uri != null) {
            scope.launch {
                val fresh = context.app.db.taskDao().byId(id) ?: return@launch
                // El festejo va primero: si era la última, la pantalla espera a que termine antes de cerrar.
                celebrating = fresh.title
                VerifyActions.yes(context, fresh, uri)
            }
            needsProof = null
        }
    }

    val loaded = all ?: return
    // Las que ya toca preguntar, más la que pediste cerrar desde la lista (aunque todavía no toque).
    val due = dueVerifications(loaded, now).let { list ->
        val forced = loaded.firstOrNull { it.id == forcedId && it.status == TaskStatus.TO_CONFIRM }
        if (forced != null && list.none { it.id == forced.id }) listOf(forced) + list else list
    }
    // Si está el festejo, se espera a que termine antes de cerrar.
    LaunchedEffect(due.isEmpty(), celebrating) { if (due.isEmpty() && celebrating == null) onNothingLeft() }
    celebrating?.let { title ->
        CelebrationOverlay(title) { celebrating = null }
        return
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp)) {
            Spacer(Modifier.height(24.dp))
            Text("¿Seguro que lo hiciste?", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(16.dp))
            // Las tarjetas se acomodan abajo, donde llega el pulgar.
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Bottom)) {
                items(due, key = { it.id }) { task ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(task.title, fontSize = Letra.enorme, fontWeight = FontWeight.SemiBold)
                            if (needsProof?.id == task.id) {
                                Text("Esta es muy importante. Toma una foto como prueba.", fontSize = Letra.grande)
                                if (cameraError) Text("No se pudo abrir la cámara.", fontSize = Letra.grande, fontWeight = FontWeight.Bold)
                                Button(
                                    onClick = {
                                        val uri = ProofCapture.newPhotoUri(context, task.id)
                                        photoTaskId = task.id
                                        photoUri = uri.toString()
                                        // Sin app de cámara: queda la opción "No puedo tomar foto".
                                        cameraError = runCatching { camera.launch(uri) }.isFailure
                                    },
                                    modifier = Modifier.fillMaxWidth().height(64.dp),
                                ) { Text("Tomar foto", fontSize = Letra.titulo) }
                                TextButton(onClick = { askExtra = task }) { Text("No puedo tomar foto", fontSize = Letra.grande) }
                            } else {
                                val sayYes = {
                                    if (canClose(task)) { celebrating = task.title; scope.launch { VerifyActions.yes(context, task) } }
                                    else needsProof = task
                                    Unit
                                }
                                // Igual que en toda la app: se confirma deslizando, nunca con un toque.
                                SwipeToConfirm(label = "Desliza: ya lo hice", onConfirmed = sayYes)
                                OutlinedButton(
                                    onClick = { scope.launch { VerifyActions.no(context, task) } },
                                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface),
                                    modifier = Modifier.fillMaxWidth().height(64.dp),
                                ) { Text("Todavía no", fontSize = Letra.titulo, color = MaterialTheme.colorScheme.onSurface) }
                            }
                        }
                    }
                }
            }
        }
    }

    askExtra?.let { task ->
        AlertDialog(
            onDismissRequest = { askExtra = null },
            title = { Text("¿De verdad lo hiciste?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("\"${task.title}\" es muy importante. Confirma solo si de verdad está hecho.", fontSize = Letra.grande)
                    SwipeToConfirm(label = "Desliza: ya lo hice", onConfirmed = {
                        celebrating = task.title
                        scope.launch { VerifyActions.yes(context, task, ProofCapture.CONFIRMED_WITHOUT_PHOTO) }
                        askExtra = null
                        needsProof = null
                    })
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { askExtra = null }) { Text("Todavía no") } },
        )
    }
}
