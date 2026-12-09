package app.insistente.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.insistente.app
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.launch

/**
 * Botón que hay que mantener oprimido [holdMs] (10 s) para confirmar.
 * Si sueltas antes, no pasa nada: tiempo para pensarlo y arrepentirte.
 */
@Composable
fun HoldToConfirm(
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    holdMs: Long = HOLD_TO_CONFIRM_MS,
) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    var holding by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    val confirm by rememberUpdatedState(onConfirmed)
    val shape = MaterialTheme.shapes.large

    Box(
        modifier
            .fillMaxWidth()
            .height(80.dp)
            .clip(shape)
            .border(BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface), shape)
            .background(MaterialTheme.colorScheme.surface)
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    if (done) return@detectTapGestures
                    holding = true
                    val job = scope.launch {
                        val left = ((1f - progress.value) * holdMs).toInt().coerceAtLeast(1)
                        progress.animateTo(1f, tween(left, easing = LinearEasing))
                        done = true
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        confirm()
                    }
                    tryAwaitRelease()
                    holding = false
                    if (!done) {
                        job.cancel()
                        scope.launch { progress.animateTo(0f, tween(400)) }
                    }
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(progress.value)
                .background(MaterialTheme.colorScheme.primary),
        )
        val label = when {
            done -> "Listo"
            holding -> "Sigue oprimiendo… ${holdSecondsLeft(progress.value, holdMs)} s"
            else -> "Mantén oprimido ${holdMs / 1000} segundos"
        }
        // El texto se dibuja dos veces: oscuro sobre el fondo y claro encima del relleno.
        // Así cada letra se lee siempre, aunque el relleno vaya justo a la mitad.
        Text(
            label,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Box(
            Modifier
                .matchParentSize()
                .drawWithContent {
                    clipRect(right = size.width * progress.value) { this@drawWithContent.drawContent() }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

/** ¿Está activado "mantener oprimido para confirmar" en Ajustes? */
@Composable
fun rememberHoldToConfirm(): Boolean {
    val context = androidx.compose.ui.platform.LocalContext.current
    val settings by remember { context.app.settingsStore.settings }.collectAsState(initial = null)
    return settings?.holdToConfirm ?: true
}

/** Confirmar con un gesto largo: deslizar si el teléfono está bloqueado, mantener oprimido si no. */
@Composable
fun ConfirmByGesture(onConfirmed: () -> Unit, swipeLabel: String = "Desliza para confirmar") {
    if (rememberIsLocked()) SwipeToConfirm(label = swipeLabel, onConfirmed = onConfirmed)
    else HoldToConfirm(onConfirmed = onConfirmed)
}

/** Paso de confirmación de "Ya lo hice": explica, pide mantener oprimido y deja arrepentirse. */
@Composable
fun ConfirmDoneStep(title: String, onConfirmed: () -> Unit, onCancel: () -> Unit) {
    // Con el teléfono bloqueado se confirma deslizando: evita toques accidentales.
    val locked = rememberIsLocked()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("¿De verdad hiciste \"$title\"?", style = MaterialTheme.typography.titleLarge)
        if (locked) {
            Text("Para confirmarlo, desliza el círculo hasta el final.", style = MaterialTheme.typography.bodyLarge)
            SwipeToConfirm(label = "Desliza para confirmar", onConfirmed = onConfirmed)
        } else {
            Text("Para confirmarlo, mantén oprimido el botón. Si te arrepientes, suéltalo.", style = MaterialTheme.typography.bodyLarge)
            HoldToConfirm(onConfirmed = onConfirmed)
        }
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
            Text("Me arrepentí, todavía no", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Lo mismo, en un cuadro, para la lista de tareas. */
@Composable
fun ConfirmDoneDialog(title: String, onConfirmed: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ya lo hice") },
        text = { ConfirmDoneStep(title, onConfirmed, onDismiss) },
        confirmButton = {},
    )
}
