package app.insistente.ui

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

/** Un permiso que falta, con el botón que lleva directo al ajuste. */
data class MissingPermission(val label: String, val open: (Context) -> Unit)

/** Revisa los permisos que la alarma necesita para sonar y salir en pantalla completa. */
fun missingPermissions(context: Context, requestNotifications: () -> Unit): List<MissingPermission> {
    val out = mutableListOf<MissingPermission>()
    val pkg = Uri.parse("package:${context.packageName}")
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
        out += MissingPermission("Notificaciones") { requestNotifications() }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        !context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    ) {
        out += MissingPermission("Alarmas a la hora exacta") {
            it.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg))
        }
    }
    if (Build.VERSION.SDK_INT >= 34 &&
        !context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
    ) {
        out += MissingPermission("Alarma en pantalla completa") {
            it.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg))
        }
    }
    if (!Settings.canDrawOverlays(context)) {
        out += MissingPermission("Mostrar sobre otras apps") {
            it.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg))
        }
    }
    return out
}

@Composable
fun PermissionsBanner(missing: List<MissingPermission>, context: Context) {
    if (missing.isEmpty()) return
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Para que la alarma no falle, activa:", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            missing.forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.label, fontSize = 17.sp, modifier = Modifier.weight(1f))
                    Button(onClick = { p.open(context) }) { Text("Activar") }
                }
            }
        }
    }
}
