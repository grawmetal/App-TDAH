package app.insistente.ui

import androidx.compose.foundation.background
import android.content.res.Configuration
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * El encabezado verde de cada pantalla, con esquinas redondas abajo.
 * Es bajito para no robar espacio; lo que se toca va abajo, donde llega el pulgar.
 */
@Composable
fun AppHeader(title: String, subtitle: String? = null, content: (@Composable ColumnScope.() -> Unit)? = null) {
    val landscape = isLandscape()
    Column(
        Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.primaryContainer,
                RoundedCornerShape(bottomStart = if (landscape) 24.dp else 32.dp, bottomEnd = if (landscape) 24.dp else 32.dp),
            )
            .statusBarsPadding()
            // En horizontal casi no hay alto: el encabezado se hace más bajito.
            .padding(start = 24.dp, end = 24.dp, top = if (landscape) 4.dp else 12.dp, bottom = if (landscape) 8.dp else 18.dp),
        verticalArrangement = Arrangement.spacedBy(if (landscape) 2.dp else 6.dp),
    ) {
        Text(
            title,
            style = if (landscape) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        if (subtitle != null) {
            Text(
                subtitle,
                style = if (landscape) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
            )
        }
        content?.invoke(this)
    }
}

/** Las secciones de la app, en el menú de abajo. */
enum class Section(val label: String, val icon: ImageVector) {
    TODAY("Hoy", Icons.Filled.CheckCircle),
    TASKS("Tareas", Icons.AutoMirrored.Filled.List),
    ROUTINES("Rutinas", Icons.Filled.Refresh),
    SETTINGS("Ajustes", Icons.Filled.Settings),
}

/** Menú de abajo: cambiar de sección sin estirar el dedo hasta arriba. */
@Composable
fun BottomNav(current: Section, onSelect: (Section) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
        Section.entries.forEach { s ->
            NavigationBarItem(
                selected = s == current,
                onClick = { onSelect(s) },
                icon = { Icon(s.icon, contentDescription = null) },
                label = { Text(s.label, fontSize = Letra.normal, fontWeight = FontWeight.Bold) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

/**
 * Los botones de una pantalla, pegados abajo. No los tapa la barra del sistema.
 * Para que suban con el teclado, la pantalla completa lleva imePadding().
 * [withNav]: si hay menú abajo, el menú ya deja el espacio de la barra del sistema.
 */
@Composable
fun BottomActions(withNav: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .then(if (withNav) Modifier else Modifier.windowInsetsPadding(WindowInsets.navigationBars))
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

/** Botón principal, grande y redondo. */
@Composable
fun BigButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().height(64.dp),
    ) { Text(text, fontSize = Letra.titulo, fontWeight = FontWeight.ExtraBold) }
}

/** Botón secundario: verde clarito, se nota menos que el principal. */
@Composable
fun SoftButton(text: String, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        modifier = Modifier.fillMaxWidth().height(56.dp),
    ) { Text(text, fontSize = Letra.grande, fontWeight = FontWeight.Bold) }
}

/** ¿El teléfono está acostado (horizontal)? */
@Composable
fun isLandscape(): Boolean = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

/**
 * Columna que se puede deslizar si no cabe, pero que mide al menos todo el alto disponible.
 * Así un Spacer(weight) o un acomodo "abajo" siguen funcionando, y nada se aplasta ni se corta.
 */
@Composable
fun ScrollColumn(
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(modifier) {
        val minH = maxHeight
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = minH),
            verticalArrangement = verticalArrangement,
            horizontalAlignment = horizontalAlignment,
            content = content,
        )
    }
}

/**
 * Pantallas que interrumpen (alarmas): en vertical, lo de arriba arriba y lo que toca + botones abajo,
 * al alcance del pulgar. En horizontal, dos columnas: lo que toca a la izquierda y los botones a la derecha.
 * Las dos partes se pueden deslizar, así nunca se esconde un botón.
 */
@Composable
fun AdaptivePane(
    modifier: Modifier = Modifier,
    spacing: Dp = 14.dp,
    top: @Composable ColumnScope.() -> Unit = {},
    info: @Composable ColumnScope.() -> Unit,
    actions: @Composable ColumnScope.() -> Unit,
) {
    if (isLandscape()) {
        Row(modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            ScrollColumn(Modifier.weight(1f).fillMaxHeight(), Arrangement.spacedBy(spacing / 2, Alignment.CenterVertically)) {
                top(); info()
            }
            ScrollColumn(Modifier.weight(1f).fillMaxHeight(), Arrangement.spacedBy(spacing, Alignment.CenterVertically), content = actions)
        }
    } else {
        ScrollColumn(modifier.fillMaxSize(), Arrangement.spacedBy(spacing)) {
            top()
            Spacer(Modifier.weight(1f))
            info()
            actions()
        }
    }
}
