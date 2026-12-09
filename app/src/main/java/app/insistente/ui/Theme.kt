package app.insistente.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.insistente.R

/**
 * Idea del diseño: "luz de escena".
 * La app es tranquila (papel frío y tinta azul) mientras no pasa nada.
 * Cuando es hora de algo, la pantalla entera se pinta del color de la señal (amarillo),
 * como la luz que avisa al músico que le toca. Ese es el único momento fuerte.
 */
object Senal {
    val Tinta = Color(0xFF1A1D33)      // texto y botones principales
    val TintaSuave = Color(0xFF5A6080) // texto secundario
    val Papel = Color(0xFFEEF1F5)      // fondo de la app
    val Tarjeta = Color(0xFFFFFFFF)
    val Luz = Color(0xFFFFC21A)        // la señal: alarmas y rutinas
    val Hecho = Color(0xFF1C7A52)      // tomada / hecha
    val Aviso = Color(0xFFB3261E)      // errores

    // Modo oscuro
    val Noche = Color(0xFF14162A)
    val NocheTarjeta = Color(0xFF23263F)
}

private val Atkinson = FontFamily(
    Font(R.font.atkinson_next_regular, FontWeight.Normal),
    Font(R.font.atkinson_next_bold, FontWeight.Bold),
    Font(R.font.atkinson_next_bold, FontWeight.SemiBold),
    Font(R.font.atkinson_next_extrabold, FontWeight.ExtraBold),
)

private val Claro = lightColorScheme(
    primary = Senal.Tinta,
    onPrimary = Senal.Papel,
    primaryContainer = Senal.Papel,
    onPrimaryContainer = Senal.Tinta,
    secondary = Senal.Tinta,
    onSecondary = Senal.Papel,
    secondaryContainer = Color(0xFFDDE2EC),
    onSecondaryContainer = Senal.Tinta,
    tertiary = Senal.Hecho,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE9A8),
    onTertiaryContainer = Senal.Tinta,
    background = Senal.Papel,
    onBackground = Senal.Tinta,
    surface = Senal.Papel,
    onSurface = Senal.Tinta,
    surfaceVariant = Color(0xFFDDE2EC),
    onSurfaceVariant = Senal.TintaSuave,
    surfaceContainerLowest = Senal.Tarjeta,
    surfaceContainerLow = Senal.Tarjeta,
    surfaceContainer = Senal.Tarjeta,
    surfaceContainerHigh = Senal.Tarjeta,
    surfaceContainerHighest = Senal.Tarjeta,
    outline = Color(0xFF9AA0B8),
    outlineVariant = Color(0xFFD3D8E3),
    error = Senal.Aviso,
    errorContainer = Senal.Luz,
    onErrorContainer = Senal.Tinta,
)

private val Oscuro = darkColorScheme(
    // De noche los botones normales son claros, no amarillos: el amarillo queda solo para "te toca".
    primary = Senal.Papel,
    onPrimary = Senal.Tinta,
    primaryContainer = Senal.Noche,
    onPrimaryContainer = Senal.Papel,
    secondary = Senal.Papel,
    onSecondary = Senal.Tinta,
    secondaryContainer = Senal.NocheTarjeta,
    onSecondaryContainer = Senal.Papel,
    tertiary = Color(0xFF5FD39C),
    onTertiary = Senal.Tinta,
    tertiaryContainer = Color(0xFF3A3420),
    onTertiaryContainer = Senal.Papel,
    background = Senal.Noche,
    onBackground = Senal.Papel,
    surface = Senal.Noche,
    onSurface = Senal.Papel,
    surfaceVariant = Senal.NocheTarjeta,
    onSurfaceVariant = Color(0xFFB4B9D0),
    surfaceContainerLowest = Senal.NocheTarjeta,
    surfaceContainerLow = Senal.NocheTarjeta,
    surfaceContainer = Senal.NocheTarjeta,
    surfaceContainerHigh = Senal.NocheTarjeta,
    surfaceContainerHighest = Senal.NocheTarjeta,
    outline = Color(0xFF6E7393),
    outlineVariant = Color(0xFF33375A),
    error = Color(0xFFFF8A80),
    errorContainer = Senal.Luz,
    onErrorContainer = Senal.Tinta,
)

private fun estilo(size: Int, weight: FontWeight, line: Float = 1.3f) =
    TextStyle(fontFamily = Atkinson, fontWeight = weight, fontSize = size.sp, lineHeight = (size * line).sp)

private val Tipos = Typography(
    displayLarge = estilo(44, FontWeight.ExtraBold, 1.1f),
    displayMedium = estilo(40, FontWeight.ExtraBold, 1.1f),
    displaySmall = estilo(36, FontWeight.ExtraBold, 1.12f),
    headlineLarge = estilo(32, FontWeight.ExtraBold, 1.15f),
    headlineMedium = estilo(28, FontWeight.ExtraBold, 1.18f),
    headlineSmall = estilo(24, FontWeight.Bold, 1.2f),
    titleLarge = estilo(22, FontWeight.Bold, 1.25f),
    titleMedium = estilo(18, FontWeight.Bold),
    titleSmall = estilo(16, FontWeight.Bold),
    bodyLarge = estilo(18, FontWeight.Normal, 1.4f),
    bodyMedium = estilo(16, FontWeight.Normal, 1.4f),
    bodySmall = estilo(14, FontWeight.Normal, 1.4f),
    labelLarge = estilo(18, FontWeight.Bold, 1.2f),
    labelMedium = estilo(16, FontWeight.Bold, 1.2f),
    labelSmall = estilo(14, FontWeight.Bold, 1.2f),
)

private val Formas = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun InsistenteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Oscuro else Claro,
        typography = Tipos,
        shapes = Formas,
        content = content,
    )
}

/** Tema de las pantallas que suenan: siempre el amarillo de la señal con tinta, de día o de noche. */
@Composable
fun SenalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Claro.copy(
            primary = Senal.Tinta,
            onPrimary = Senal.Luz,
            background = Senal.Luz,
            surface = Senal.Luz,
            onSurface = Senal.Tinta,
            onSurfaceVariant = Senal.Tinta,
            outline = Senal.Tinta,
            surfaceContainerLowest = Color(0xFFFFF4D1),
            surfaceContainerLow = Color(0xFFFFF4D1),
            surfaceContainer = Color(0xFFFFF4D1),
            surfaceContainerHigh = Color(0xFFFFF4D1),
            surfaceContainerHighest = Color(0xFFFFF4D1),
            error = Color(0xFF8C1D18),
        ),
        typography = Tipos,
        shapes = Formas,
        content = content,
    )
}
