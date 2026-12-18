package app.insistente.ui

import android.app.KeyguardManager
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import kotlin.math.roundToInt

/** ¿El teléfono está bloqueado ahora? Se revisa cada vez que la pantalla vuelve al frente. */
@Composable
fun rememberIsLocked(): Boolean {
    val context = LocalContext.current
    fun check() = context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked ?: false
    var locked by remember { mutableStateOf(check()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { locked = check() }
    return locked
}

/**
 * Deslizar el círculo hasta el final para confirmar.
 * Es la forma única de confirmar "Ya lo hice" / "Ya la tomé": un toque accidental no confirma nada.
 * El dedo se sigue en TODA la barra (no solo en el círculo), y confirma en cuanto llega al final,
 * aunque no hayas soltado. Así no se puede quedar trabado al final sin hacer nada.
 */
@Composable
fun SwipeToConfirm(label: String, onConfirmed: () -> Unit, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val confirm by rememberUpdatedState(onConfirmed)
    var position by remember { mutableFloatStateOf(0f) }
    var done by remember { mutableStateOf(false) }
    var maxPx by remember { mutableIntStateOf(0) }
    var back by remember { mutableStateOf<Job?>(null) }
    val shape = MaterialTheme.shapes.large
    val thumb = 64.dp

    fun finish() {
        if (done) return
        done = true
        back?.cancel()
        position = maxPx.toFloat()
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        confirm()
    }

    fun release() {
        if (done) return
        if (swipeConfirmed(position, maxPx.toFloat())) { finish(); return }
        // No llegó: el círculo regresa solo al inicio.
        val from = position
        back = scope.launch {
            val a = Animatable(from)
            a.animateTo(0f, tween(250)) { if (!done) position = value }
        }
    }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(80.dp)
            .clip(shape)
            .border(BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface), shape)
            .background(MaterialTheme.colorScheme.surface)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { back?.cancel() },
                    onDragEnd = { release() },
                    onDragCancel = { release() },
                ) { change, delta ->
                    if (done) return@detectHorizontalDragGestures
                    change.consume()
                    position = (position + delta).coerceIn(0f, maxPx.toFloat())
                    if (maxPx > 0 && position >= maxPx * 0.95f) finish()
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        maxPx = with(density) { (maxWidth - thumb - 16.dp).toPx() }.roundToInt().coerceAtLeast(0)
        val progress = if (maxPx > 0) (position / maxPx).coerceIn(0f, 1f) else 0f
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
        Text(
            if (done) "Listo" else label,
            fontSize = Letra.titulo,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            // El texto se desvanece mientras el círculo avanza, para que no quede tapado.
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = thumb + 8.dp)
                .alpha(if (done) 1f else (1f - progress * 1.6f).coerceIn(0f, 1f)),
        )
        Box(
            Modifier
                .padding(start = 8.dp)
                .offset { IntOffset(position.roundToInt(), 0) }
                .size(thumb)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (done) "✓" else "→", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
        }
    }
}
