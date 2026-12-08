package app.insistente

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.unit.sp
import app.insistente.data.TaskEntity
import app.insistente.data.TaskStatus
import app.insistente.ui.AdvanceDialog
import app.insistente.ui.WaitDialog
import app.insistente.ui.FreeTimeScreen
import app.insistente.ui.RoutineEditScreen
import app.insistente.ui.InsistenteTheme
import app.insistente.ui.TaskListScreen
import app.insistente.ui.TaskViewModel
import app.insistente.ui.missingPermissions

/** Las pantallas de la app. */
enum class Screen { LIST, FREE, ROUTINES }

class MainActivity : ComponentActivity() {
    private val vm: TaskViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            InsistenteTheme {
                val context = LocalContext.current
                val tasks by vm.tasks.collectAsStateWithLifecycle()
                var screen by rememberSaveable { mutableStateOf(Screen.LIST) }
                BackHandler(enabled = screen != Screen.LIST) { screen = Screen.LIST }

                // Cada vez que vuelves a la app se revisan otra vez los permisos.
                var refresh by remember { mutableIntStateOf(0) }
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
                val askNotifications = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { refresh++ }
                val requestNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                val missing = remember(refresh) { missingPermissions(context, requestNotifications) }

                var advancing by remember { mutableStateOf<TaskEntity?>(null) }
                var waitingTask by remember { mutableStateOf<TaskEntity?>(null) }
                advancing?.let { t ->
                    AdvanceDialog(t, onDismiss = { advancing = null }, onSave = { note, next ->
                        vm.advance(t, note, next); advancing = null
                    })
                }
                waitingTask?.let { t ->
                    WaitDialog(t, onDismiss = { waitingTask = null }, onSave = { who, at ->
                        vm.wait(t, who, at); waitingTask = null
                    })
                }

                Surface(Modifier.fillMaxSize()) {
                    when (screen) {
                        Screen.LIST -> TaskListScreen(
                            tasks = tasks,
                            missing = missing,
                            onCreate = { title, due, reason, duration, important ->
                                vm.create(title, due, reason, duration, important)
                            },
                            onDelete = vm::delete,
                            onDone = vm::markDone,
                            onFree = { screen = Screen.FREE },
                            topActions = {
                                TextButton(onClick = { screen = Screen.ROUTINES }) { Text("Rutinas", fontSize = 18.sp) }
                            },
                            taskExtras = { t ->
                                if (t.status != TaskStatus.TO_CONFIRM) {
                                    TextButton(onClick = { advancing = t }) { Text("Avancé", fontSize = 16.sp) }
                                    TextButton(onClick = { waitingTask = t }) { Text("Esperando a…", fontSize = 16.sp) }
                                }
                            },
                        )
                        Screen.ROUTINES -> RoutineEditScreen(onBack = { screen = Screen.LIST })
                        Screen.FREE -> FreeTimeScreen(
                            tasks = tasks,
                            onStart = { vm.startNow(it); screen = Screen.LIST },
                            onBack = { screen = Screen.LIST },
                        )
                    }
                }
            }
        }
    }
}
