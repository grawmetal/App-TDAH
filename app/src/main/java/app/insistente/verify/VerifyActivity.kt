package app.insistente.verify

import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.insistente.app
import app.insistente.data.TaskEntity
import app.insistente.ui.InsistenteTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Pantalla "¿Seguro que lo hiciste?". En tareas muy importantes pide una foto antes de cerrar. */
class VerifyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { InsistenteTheme { VerifyScreen(onNothingLeft = { finish() }) } }
    }
}

@Composable
private fun VerifyScreen(onNothingLeft: () -> Unit) {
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
    var askExtra by remember { mutableStateOf<TaskEntity?>(null) }
    var pendingPhoto by remember { mutableStateOf<Pair<TaskEntity, Uri>?>(null) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val p = pendingPhoto
        pendingPhoto = null
        if (ok && p != null) {
            scope.launch { VerifyActions.yes(context, p.first, p.second.toString()) }
            needsProof = null
        }
    }

    val loaded = all ?: return
    val due = dueVerifications(loaded, now)
    LaunchedEffect(due.isEmpty()) { if (due.isEmpty()) onNothingLeft() }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.padding(20.dp)) {
            Spacer(Modifier.height(24.dp))
            Text("¿Seguro que lo hiciste?", fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                items(due, key = { it.id }) { task ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(task.title, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
                            if (needsProof?.id == task.id) {
                                Text("Esta es muy importante. Toma una foto como prueba.", fontSize = 19.sp)
                                Button(
                                    onClick = {
                                        val uri = ProofCapture.newPhotoUri(context, task.id)
                                        pendingPhoto = task to uri
                                        camera.launch(uri)
                                    },
                                    modifier = Modifier.fillMaxWidth().height(64.dp),
                                ) { Text("Tomar foto", fontSize = 22.sp) }
                                TextButton(onClick = { askExtra = task }) { Text("No puedo tomar foto", fontSize = 17.sp) }
                            } else {
                                Button(
                                    onClick = {
                                        if (canClose(task)) scope.launch { VerifyActions.yes(context, task) }
                                        else needsProof = task
                                    },
                                    modifier = Modifier.fillMaxWidth().height(64.dp),
                                ) { Text("Sí, lo hice", fontSize = 22.sp) }
                                OutlinedButton(
                                    onClick = { scope.launch { VerifyActions.no(context, task) } },
                                    modifier = Modifier.fillMaxWidth().height(64.dp),
                                ) { Text("No, todavía no", fontSize = 22.sp) }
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
            text = { Text("\"${task.title}\" es muy importante. Confirma solo si de verdad está hecho.", fontSize = 18.sp) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { VerifyActions.yes(context, task, ProofCapture.CONFIRMED_WITHOUT_PHOTO) }
                    askExtra = null
                    needsProof = null
                }) { Text("Sí, de verdad") }
            },
            dismissButton = { TextButton(onClick = { askExtra = null }) { Text("Volver") } },
        )
    }
}
