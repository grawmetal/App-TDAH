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
import app.insistente.ui.FreeTimeScreen
import app.insistente.ui.InsistenteTheme
import app.insistente.ui.TaskListScreen
import app.insistente.ui.TaskViewModel
import app.insistente.ui.missingPermissions

/** Las pantallas de la app. */
enum class Screen { LIST, FREE }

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
                        )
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
