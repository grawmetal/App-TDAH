package app.insistente.ui

import android.app.KeyguardManager
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
 * Se usa con el teléfono bloqueado: un toque accidental (en el bolsillo) no confirma nada.
 */
@Composable
fun SwipeToConfirm(label: String, onConfirmed: () -> Unit, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val confirm by rememberUpdatedState(onConfirmed)
    val offset = remember { Animatable(0f) }
    var done by remember { mutableStateOf(false) }
    var maxPx by remember { mutableIntStateOf(0) }
    val shape = MaterialTheme.shapes.large
    val thumb = 64.dp

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(80.dp)
            .clip(shape)
            .border(BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface), shape)
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.CenterStart,
    ) {
        maxPx = with(density) { (maxWidth - thumb - 16.dp).toPx() }.roundToInt().coerceAtLeast(0)
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(if (maxPx > 0) (offset.value / maxPx).coerceIn(0f, 1f) else 0f)
                // Lo ya deslizado se aclara (no se ensucia): en la alarma queda crema sobre el amarillo.
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
        Text(
            if (done) "Listo" else label,
            fontSize = Letra.titulo,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.align(Alignment.Center).padding(start = thumb),
        )
        Box(
            Modifier
                .padding(start = 8.dp)
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .size(thumb)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .draggable(
                    enabled = !done,
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        scope.launch { offset.snapTo((offset.value + delta).coerceIn(0f, maxPx.toFloat())) }
                    },
                    onDragStopped = {
                        if (swipeConfirmed(offset.value, maxPx.toFloat())) {
                            offset.animateTo(maxPx.toFloat(), tween(150))
                            done = true
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            confirm()
                        } else {
                            offset.animateTo(0f, tween(300))
                        }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text("→", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
        }
    }
}
