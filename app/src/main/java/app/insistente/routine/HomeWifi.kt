package app.insistente.routine

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat
import app.insistente.app
import kotlinx.coroutines.flow.first

/** Reconoce el Wi-Fi de tu casa por su nombre. Android pide permiso de ubicación para leerlo. */
object HomeWifi {
    fun hasLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Nombre del Wi-Fi al que estás conectado ahora, o null si no se puede saber. */
    @Suppress("DEPRECATION")
    fun currentSsid(context: Context): String? {
        if (!hasLocationPermission(context)) return null
        val wm = context.applicationContext.getSystemService(WifiManager::class.java) ?: return null
        val raw = wm.connectionInfo?.ssid ?: return null
        val name = raw.trim('"')
        return name.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
    }

    /** "Usar este Wi-Fi como mi casa". Devuelve el nombre guardado, o null si no hay Wi-Fi. */
    suspend fun saveCurrentAsHome(context: Context): String? {
        val ssid = currentSsid(context) ?: return null
        val store = context.app.settingsStore
        store.update(store.settings.first().copy(homeSsid = ssid))
        return ssid
    }

    /** Pide a Android que avise a la app cada vez que te conectas a un Wi-Fi (aunque la app esté cerrada). */
    fun registerCallback(context: Context) {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return
        val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
        val pi = PendingIntent.getBroadcast(
            context, 20,
            Intent(context, WifiReceiver::class.java).setAction(WifiReceiver.ACTION_WIFI),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        runCatching { cm.registerNetworkCallback(request, pi) }
    }
}
