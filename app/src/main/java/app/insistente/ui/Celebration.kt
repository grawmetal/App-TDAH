package app.insistente.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.insistente.R
import app.insistente.app
import java.time.LocalDate
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * El pequeño festejo al terminar algo: un sonido corto y una palomita que aparece.
 * Ese premio rápido ayuda a que el cerebro quiera repetirlo.
 */
object Festejo {
    private fun prefs(context: Context) = context.applicationContext
        .createDeviceProtectedStorageContext()
        .getSharedPreferences("festejo", Context.MODE_PRIVATE)

    /** Cuántas cosas llevas hoy. */
    fun countToday(context: Context): Int = prefs(context).getInt(LocalDate.now().toString(), 0)

    /** Suma una cosa hecha hoy y devuelve el total del día. */
    fun addToday(context: Context): Int {
        val key = LocalDate.now().toString()
        val p = prefs(context)
        val n = p.getInt(key, 0) + 1
        // Solo se guarda el día de hoy.
        p.edit().clear().putInt(key, n).apply()
        return n
    }

    suspend fun enabled(context: Context): Boolean = context.app.settingsStore.settings.first().celebrate

    /** Suena solo con el celular en modo normal (nunca en silencio ni en vibración). */
    fun playSound(context: Context) {
        val ringer = context.getSystemService(AudioManager::class.java)?.ringerMode ?: return
        if (ringer != AudioManager.RINGER_MODE_NORMAL) return
        runCatching {
            MediaPlayer.create(
                context.applicationContext,
                R.raw.festejo,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
                0,
            )?.apply {
                setOnCompletionListener { it.release() }
                start()
            }
        }
    }
}

/**
 * Pantalla del festejo: dura poco más de un segundo y se quita sola (o al tocarla).
 * Si en Ajustes apagaste el festejo, se salta enseguida.
 */
@Composable
fun CelebrationOverlay(title: String, onFinished: () -> Unit) {
    val context = LocalContext.current
    val circle = remember { Animatable(0f) }
    val check = remember { Animatable(0f) }
    val burst = remember { Animatable(0f) }
    val count = remember { Festejo.addToday(context) }
    val landscape = isLandscape()
    // Se cierra una sola vez, aunque toques la pantalla justo cuando se quita sola.
    var finished by remember { mutableStateOf(false) }
    val finish = { if (!finished) { finished = true; onFinished() } }

    LaunchedEffect(Unit) {
        if (!Festejo.enabled(context)) { finish(); return@LaunchedEffect }
        Festejo.playSound(context)
        launch { circle.animateTo(1f, tween(280, easing = FastOutSlowInEasing)) }
        launch { delay(120); check.animateTo(1f, tween(320, easing = FastOutSlowInEasing)) }
        launch { delay(180); burst.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
        delay(1600)
        finish()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Senal.Marino)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { finish() }
            .padding(if (landscape) 16.dp else 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(Modifier.size(if (landscape) 140.dp else 220.dp)) {
            val c = Offset(size.width / 2, size.height / 2)
            val r = size.minDimension * 0.30f
            // Puntitos que salen hacia afuera, con los colores de la app.
            val colors = listOf(Senal.Luz, Senal.Turquesa, Senal.Lila)
            if (burst.value > 0f) {
                for (i in 0 until 12) {
                    val a = Math.toRadians(i * 30.0 + 15).toFloat()
                    val dist = r * (1.15f + 0.55f * burst.value)
                    drawCircle(
                        colors[i % 3].copy(alpha = 1f - burst.value * 0.7f),
                        radius = 6.dp.toPx() * (1f - burst.value * 0.4f),
                        center = Offset(c.x + cos(a) * dist, c.y + sin(a) * dist),
                    )
                }
            }
            drawCircle(Senal.Turquesa, radius = r * circle.value, center = c)
            if (check.value > 0f) {
                val p1 = Offset(c.x - r * 0.42f, c.y + r * 0.02f)
                val p2 = Offset(c.x - r * 0.12f, c.y + r * 0.32f)
                val p3 = Offset(c.x + r * 0.48f, c.y - r * 0.34f)
                val t = check.value
                val path = Path().apply {
                    moveTo(p1.x, p1.y)
                    if (t < 0.35f) {
                        val k = t / 0.35f
                        lineTo(p1.x + (p2.x - p1.x) * k, p1.y + (p2.y - p1.y) * k)
                    } else {
                        lineTo(p2.x, p2.y)
                        val k = (t - 0.35f) / 0.65f
                        lineTo(p2.x + (p3.x - p2.x) * k, p2.y + (p3.y - p2.y) * k)
                    }
                }
                drawPath(path, Senal.Marino, style = Stroke(width = r * 0.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("¡Listo!", style = MaterialTheme.typography.displaySmall, color = Senal.Tarjeta, textAlign = TextAlign.Center)
        Text(title, style = MaterialTheme.typography.bodyLarge, color = Senal.Tarjeta.copy(alpha = 0.9f), textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        Text(
            if (count == 1) "Tu primera cosa hecha hoy" else "Hoy llevas $count cosas hechas",
            style = MaterialTheme.typography.bodyMedium,
            color = Senal.Tarjeta.copy(alpha = 0.75f),
        )
    }
}
