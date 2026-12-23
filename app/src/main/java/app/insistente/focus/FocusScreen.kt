package app.insistente.focus

import app.insistente.ui.ConfirmDoneDialog
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.ColumnScope
import app.insistente.ui.isLandscape
import app.insistente.ui.ScrollColumn
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.insistente.ui.AppHeader
import app.insistente.ui.BigButton
import app.insistente.ui.BottomActions
import app.insistente.ui.Letra
import app.insistente.ui.Senal
import app.insistente.ui.SoftButton
import kotlinx.coroutines.delay

/**
 * El reloj que se vacía: ves cuánto tiempo te queda, porque con TDAH el tiempo cuesta "sentirlo".
 * Si te pasas, sigue contando hacia arriba, sin regaños.
 */
@Composable
fun FocusScreen(onDone: (FocusSession) -> Unit, onExit: () -> Unit) {
    // Igual que en toda la app: "Ya lo hice" se confirma deslizando.
    var confirming by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var session by remember { mutableStateOf(Foco.get(context)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { delay(1_000); now = System.currentTimeMillis() }
    }
    BackHandler(onBack = onExit)
    val s = session ?: run { LaunchedEffect(Unit) { onExit() }; return }

    val remaining = focusRemainingMs(s, now)
    val fraction = focusFraction(s, now)
    val elapsedMin = focusElapsedMs(s, now) / 60_000

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AppHeader(
            title = s.title,
            subtitle = when {
                s.pausedAt != null -> "En pausa"
                elapsedMin < 1 -> "Acabas de empezar"
                else -> "Empezaste hace $elapsedMin min"
            },
        )
        val landscape = isLandscape()
        val clock: @Composable (Modifier) -> Unit = { mod ->
        Column(
            mod.fillMaxWidth().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val face = MaterialTheme.colorScheme.surfaceContainer
            val center = MaterialTheme.colorScheme.background
            val ring = MaterialTheme.colorScheme.onSurface
            Box(Modifier.size(if (landscape) 170.dp else 260.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 4.dp.toPx()
                    val r = size.minDimension / 2 - stroke
                    val c = Offset(size.width / 2, size.height / 2)
                    drawCircle(face, radius = r, center = c)
                    // La parte turquesa es el tiempo que queda; se va comiendo como un reloj.
                    drawArc(
                        color = if (remaining < 0) Senal.Luz else Senal.Turquesa,
                        startAngle = -90f + 360f * (1f - fraction),
                        sweepAngle = 360f * fraction,
                        useCenter = true,
                        topLeft = Offset(c.x - r, c.y - r),
                        size = Size(r * 2, r * 2),
                    )
                    drawCircle(ring, radius = r, center = c, style = Stroke(stroke))
                    drawCircle(center, radius = r * 0.6f, center = c)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(focusClock(remaining), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(if (remaining < 0) "de más" else "quedan", style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text(
                if (remaining < 0) "Se acabó el tiempo. Si sigues, no pasa nada."
                else "Tú elegiste ${s.minutes} min. No pasa nada si te pasas.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = if (landscape) 8.dp else 16.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                FOCUS_OPTIONS.forEach { m ->
                    FilterChip(
                        selected = s.minutes == m,
                        onClick = { Foco.setMinutes(context, m); session = Foco.get(context) },
                        label = { Text("$m min", fontSize = Letra.normal) },
                    )
                }
            }
        }
        }
        val buttons: @Composable ColumnScope.() -> Unit = {
            SoftButton(if (s.pausedAt != null) "Seguir" else "Pausar") {
                if (s.pausedAt != null) Foco.resume(context) else Foco.pause(context)
                session = Foco.get(context)
            }
            BigButton("Ya lo hice", { confirming = true })
            TextButton(onClick = { Foco.clear(context); onExit() }, modifier = Modifier.fillMaxWidth()) {
                Text("Dejarlo por ahora", fontSize = Letra.grande, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // En horizontal: el reloj a la izquierda y los botones a la derecha.
        if (landscape) {
            Row(Modifier.weight(1f).fillMaxWidth().padding(end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                clock(Modifier.weight(1f))
                ScrollColumn(Modifier.weight(1f).fillMaxHeight(), Arrangement.spacedBy(10.dp, Alignment.CenterVertically), content = buttons)
            }
        } else {
            clock(Modifier.weight(1f))
            BottomActions(content = buttons)
        }
    }
    if (confirming) {
        ConfirmDoneDialog(
            title = s.title,
            onConfirmed = { confirming = false; onDone(s) },
            onDismiss = { confirming = false },
        )
    }
}
