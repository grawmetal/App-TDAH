package app.insistente

import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import app.insistente.ui.CelebrationOverlay
import app.insistente.focus.Foco
import app.insistente.widget.NextWidget
import app.insistente.day.DayReceiver
import app.insistente.day.DayScreen
import app.insistente.focus.FocusScreen
import app.insistente.focus.defaultFocusMinutes
import app.insistente.ui.Section
import app.insistente.ui.BottomNav
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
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
import app.insistente.ui.PermissionsGuideScreen
import app.insistente.ui.SettingsScreen
import app.insistente.ui.readPermissions

/** Las pantallas de la app. */
enum class Screen { DAY, LIST, FREE, ROUTINES, SETTINGS, PERMISSIONS, FOCUS }

class MainActivity : ComponentActivity() {
    private val vm: TaskViewModel by viewModels()

    /** Pedido de abrir el reloj (desde la alarma o el aviso de "se acabó el tiempo"). */
    private var openFocus by mutableIntStateOf(0)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(Foco.EXTRA_OPEN_FOCUS, false)) openFocus++
        if (intent.getBooleanExtra(DayReceiver.EXTRA_OPEN_DAY, false)) openDay++
    }

    /** Pedido de abrir "Tu día" (desde la pantalla de la mañana o el recordatorio). */
    private var openDay by mutableIntStateOf(0)

    /** Al salir de la app, el widget se pone al día con lo que cambiaste. */
    override fun onStop() {
        super.onStop()
        NextWidget.refresh(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.getBooleanExtra(Foco.EXTRA_OPEN_FOCUS, false)) openFocus++
        if (intent.getBooleanExtra(DayReceiver.EXTRA_OPEN_DAY, false)) openDay++
        setContent {
            InsistenteTheme {
                val context = LocalContext.current
                val tasks by vm.tasks.collectAsStateWithLifecycle()
                // Al abrir, si falta algún permiso, empieza en la guía de permisos.
                var screen by rememberSaveable {
                    mutableStateOf(if (readPermissions(context).allOk) Screen.LIST else Screen.PERMISSIONS)
                }
                BackHandler(enabled = screen != Screen.LIST) { screen = Screen.LIST }
                androidx.compose.runtime.LaunchedEffect(openDay) {
                    if (openDay > 0 && screen != Screen.PERMISSIONS) screen = Screen.DAY
                }
                androidx.compose.runtime.LaunchedEffect(openFocus) {
                    if (openFocus > 0 && Foco.get(context) != null) screen = Screen.FOCUS
                }
                val startFocus: (TaskEntity) -> Unit = { t ->
                    vm.startNow(t)
                    Foco.start(context, t.id, t.nextStep?.takeIf { it.isNotBlank() } ?: t.title, defaultFocusMinutes(t.duration?.minutes))
                    screen = Screen.FOCUS
                }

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
                val askLocation = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions(),
                ) { refresh++ }
                val requestLocation = {
                    askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
                val permissions = remember(refresh) { readPermissions(context) }

                var celebrating by remember { mutableStateOf<String?>(null) }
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

                // Tareas, Rutinas y Ajustes llevan el menú abajo, al alcance del pulgar.
                val section = when (screen) {
                    Screen.DAY -> Section.TODAY
                    Screen.LIST -> Section.TASKS
                    Screen.ROUTINES -> Section.ROUTINES
                    Screen.SETTINGS -> Section.SETTINGS
                    else -> null
                }
                Surface(Modifier.fillMaxSize(), color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
                  // En horizontal, la barra de botones y la cámara quedan a los lados: nada se mete debajo.
                  androidx.compose.foundation.layout.Column(
                      Modifier.fillMaxSize().windowInsetsPadding(
                          WindowInsets.safeDrawing.only(androidx.compose.foundation.layout.WindowInsetsSides.Horizontal),
                      ),
                  ) {
                  androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                    when (screen) {
                        Screen.LIST -> TaskListScreen(
                            tasks = tasks,
                            permissions = permissions,
                            onPermissions = { screen = Screen.PERMISSIONS },
                            onCreate = { title, due, reason, duration, important ->
                                vm.create(title, due, reason, duration, important)
                            },
                            onDelete = vm::delete,
                            onDone = { vm.markDone(it); celebrating = it.title },
                            onFree = { screen = Screen.FREE },
                            onAdvance = { advancing = it },
                            onWait = { waitingTask = it },
                            focusTitle = remember(screen) { Foco.get(context)?.title },
                            onFocus = { screen = Screen.FOCUS },
                        )
                        Screen.DAY -> DayScreen(onAllDone = { celebrating = "¡Tu día completo!" })
                        Screen.FOCUS -> FocusScreen(
                            onDone = { session ->
                                Foco.clear(context)
                                tasks.firstOrNull { it.id == session.taskId }?.let { vm.markDone(it) }
                                celebrating = session.title
                                screen = Screen.LIST
                            },
                            onExit = { screen = Screen.LIST },
                        )
                        Screen.ROUTINES -> RoutineEditScreen(onBack = { screen = Screen.LIST }, onCelebrate = { celebrating = it })
                        Screen.SETTINGS -> SettingsScreen(
                            onBack = { screen = Screen.LIST },
                            onPermissions = { screen = Screen.PERMISSIONS },
                        )
                        Screen.PERMISSIONS -> PermissionsGuideScreen(
                            state = permissions,
                            requestNotifications = requestNotifications,
                            requestLocation = requestLocation,
                            onContinue = { screen = Screen.LIST },
                        )
                        Screen.FREE -> FreeTimeScreen(
                            tasks = tasks,
                            onStart = startFocus,
                            onBack = { screen = Screen.LIST },
                        )
                    }
                  }
                  // Con el teclado abierto, el menú se esconde para dejar espacio a lo que escribes.
                  @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                  val imeOpen = WindowInsets.isImeVisible
                  if (section != null && !imeOpen) {
                      BottomNav(section) { picked ->
                          screen = when (picked) {
                              Section.TODAY -> Screen.DAY
                              Section.TASKS -> Screen.LIST
                              Section.ROUTINES -> Screen.ROUTINES
                              Section.SETTINGS -> Screen.SETTINGS
                          }
                      }
                  }
                  }
                  // El festejo va encima de todo y se quita solo.
                  celebrating?.let { title -> CelebrationOverlay(title) { celebrating = null } }
                }
            }
        }
    }
}
