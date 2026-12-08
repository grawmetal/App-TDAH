package app.insistente.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

private fun granted(context: Context, p: String) =
    ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

/** Lee el estado real de cada permiso en el teléfono. */
fun readPermissions(context: Context): PermissionsState = PermissionsState(
    exactAlarms = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms(),
    fullScreen = Build.VERSION.SDK_INT < 34 ||
        context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent(),
    batteryUnrestricted = context.getSystemService(PowerManager::class.java)
        .isIgnoringBatteryOptimizations(context.packageName),
    notifications = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        granted(context, Manifest.permission.POST_NOTIFICATIONS),
    wifiNameAccess = granted(context, Manifest.permission.ACCESS_FINE_LOCATION) &&
        granted(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION),
    overlay = Settings.canDrawOverlays(context),
)

/** Un permiso de la lista, con su explicación corta y el botón que lleva al ajuste correcto. */
private data class PermissionRow(val label: String, val why: String, val ok: Boolean, val open: () -> Unit)

/**
 * Guía de permisos: se abre al inicio mientras falte alguno.
 * Cada botón lleva directo al ajuste de Android que hay que activar.
 */
@SuppressLint("BatteryLife")
@Composable
fun PermissionsGuideScreen(
    state: PermissionsState,
    requestNotifications: () -> Unit,
    requestLocation: () -> Unit,
    onContinue: () -> Unit,
) {
    val context = LocalContext.current
    val pkg = Uri.parse("package:${context.packageName}")
    fun go(intent: Intent) {
        runCatching { context.startActivity(intent) }
            .onFailure { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)) }
    }
    val rows = listOf(
        PermissionRow("Notificaciones", "Para que te lleguen los avisos.", state.notifications) { requestNotifications() },
        PermissionRow("Alarmas a la hora exacta", "Para que suene justo a la hora, no después.", state.exactAlarms) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) go(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg))
        },
        PermissionRow("Pantalla completa", "Para que la alarma tape la pantalla.", state.fullScreen) {
            if (Build.VERSION.SDK_INT >= 34) go(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg))
        },
        PermissionRow("Mostrar sobre otras apps", "Para que la alarma salga aunque estés usando el teléfono.", state.overlay) {
            go(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg))
        },
        PermissionRow("Batería sin restricciones", "Para que Android no \"duerma\" la app y las alarmas suenen.", state.batteryUnrestricted) {
            go(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg))
        },
        PermissionRow(
            "Ubicación (todo el tiempo)",
            "Solo para leer el nombre de tu Wi-Fi y saber si llegaste a casa. Elige \"Permitir todo el tiempo\".",
            state.wifiNameAccess,
        ) {
            if (!granted(context, Manifest.permission.ACCESS_FINE_LOCATION)) requestLocation()
            else go(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg))
        },
    )

    Column(
        Modifier.fillMaxSize().padding(20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Antes de empezar", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(top = 16.dp))
        Text("Activa estos permisos para que la alarma no falle. Toca cada botón y vuelve aquí.", fontSize = 19.sp)
        rows.forEach { r ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (r.ok) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.tertiaryContainer,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text((if (r.ok) "✓ " else "") + r.label, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Text(r.why, fontSize = 16.sp)
                    }
                    if (!r.ok) Button(onClick = r.open) { Text("Activar") }
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("En tu Nothing Phone, además:", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Ajustes → Apps → Insistente → Batería → \"Sin restricciones\". " +
                        "Y si aparece \"Inicio automático\", actívalo.",
                    fontSize = 16.sp,
                )
                TextButton(onClick = { go(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)) }) {
                    Text("Abrir ajustes de la app")
                }
            }
        }
        if (state.allOk) {
            Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().height(64.dp)) { Text("Listo, empezar", fontSize = 22.sp) }
        } else {
            OutlinedButton(onClick = onContinue, modifier = Modifier.fillMaxWidth().height(60.dp)) {
                Text("Seguir sin activar todo", fontSize = 19.sp)
            }
        }
    }
}

/** Aviso pequeño en la lista cuando falta algún permiso. */
@Composable
fun PermissionsBanner(state: PermissionsState, onOpen: () -> Unit) {
    if (state.allOk) return
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Faltan permisos: la alarma podría fallar.", fontSize = 17.sp, modifier = Modifier.weight(1f))
            Button(onClick = onOpen) { Text("Revisar") }
        }
    }
}
