package app.insistente.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.insistente.app
import app.insistente.routine.HomeWifi
import kotlinx.coroutines.launch

/** El Wi-Fi de casa se guarda una sola vez para toda la app (lo usan todas las rutinas). */
@Composable
fun rememberHomeSsid(): String? {
    val context = LocalContext.current
    val settings by remember { context.app.settingsStore.settings }.collectAsState(initial = null)
    return settings?.homeSsid
}

/** Muestra el Wi-Fi de casa guardado y el botón para elegir el Wi-Fi actual. */
@Composable
fun HomeWifiSetting() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val home = rememberHomeSsid()
    var msg by remember { mutableStateOf<String?>(null) }

    suspend fun saveNow() {
        msg = HomeWifi.saveCurrentAsHome(context)?.let { "Guardado: \"$it\" es tu casa." }
            ?: "No estás conectado a un Wi-Fi (o la ubicación está apagada)."
        HomeWifi.registerCallback(context)
    }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) scope.launch { saveNow() }
        else msg = "Sin permiso de ubicación Android no deja leer el nombre del Wi-Fi."
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(if (home != null) "Tu casa: \"$home\"" else "Aún no eliges el Wi-Fi de tu casa.", fontSize = Letra.grande)
        Text("Hazlo una vez, estando en casa. Sirve para todas las rutinas.", fontSize = Letra.normal)
        OutlinedButton(onClick = {
            if (HomeWifi.hasLocationPermission(context)) scope.launch { saveNow() }
            else askLocation.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }) { Text(if (home != null) "Cambiar al Wi-Fi de ahora" else "Usar este Wi-Fi como mi casa", fontSize = Letra.grande) }
        msg?.let { Text(it, fontSize = Letra.normal) }
    }
}
