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
 * Idea del diseño: "salvia".
 * La app es calmada: verde salvia, crema y tarjetas blancas con mucho aire, como una libreta tranquila.
 * Cuando es hora de algo, la pantalla entera se pinta de amarillo (la señal). Ese es el único momento fuerte.
 */
object Senal {
    val Salvia = Color(0xFF5E8473)      // encabezados y botones principales
    val SalviaOscura = Color(0xFF3F5E51) // texto sobre crema, botón presionado
    val SalviaClara = Color(0xFFDCE7E1)  // fondos suaves, botón secundario
    val Crema = Color(0xFFF4ECDD)        // etiquetas y elegido
    val Fondo = Color(0xFFF5F6F3)        // fondo de la app
    val Tarjeta = Color(0xFFFFFFFF)
    val Tinta = Color(0xFF1F2B26)        // texto
    val TintaSuave = Color(0xFF5B6964)   // texto secundario
    val Luz = Color(0xFFFFC21A)          // la señal: alarmas y rutinas
    val Hecho = Color(0xFF2F7D5B)        // tomada / hecha
    val Aviso = Color(0xFFB3261E)        // errores

    // Compatibilidad con pantallas que usan estos nombres
    val Papel = Fondo

    // Modo oscuro
    val Noche = Color(0xFF151B18)
    val NocheTarjeta = Color(0xFF222B27)
    val NocheSalvia = Color(0xFF2E4A3F)
}

private val Atkinson = FontFamily(
    Font(R.font.atkinson_next_regular, FontWeight.Normal),
    Font(R.font.atkinson_next_bold, FontWeight.Bold),
    Font(R.font.atkinson_next_bold, FontWeight.SemiBold),
    Font(R.font.atkinson_next_extrabold, FontWeight.ExtraBold),
)

private val Claro = lightColorScheme(
    primary = Senal.Salvia,
    onPrimary = Color.White,
    primaryContainer = Senal.Salvia,
    onPrimaryContainer = Color.White,
    secondary = Senal.SalviaOscura,
    onSecondary = Color.White,
    secondaryContainer = Senal.SalviaClara,
    onSecondaryContainer = Senal.SalviaOscura,
    tertiary = Senal.Hecho,
    onTertiary = Color.White,
    tertiaryContainer = Senal.Crema,
    onTertiaryContainer = Senal.SalviaOscura,
    background = Senal.Fondo,
    onBackground = Senal.Tinta,
    surface = Senal.Fondo,
    onSurface = Senal.Tinta,
    surfaceVariant = Senal.SalviaClara,
    onSurfaceVariant = Senal.TintaSuave,
    surfaceContainerLowest = Senal.Tarjeta,
    surfaceContainerLow = Senal.Tarjeta,
    surfaceContainer = Senal.Tarjeta,
    surfaceContainerHigh = Senal.Tarjeta,
    surfaceContainerHighest = Senal.Tarjeta,
    outline = Color(0xFF8FA39A),
    outlineVariant = Color(0xFFE2E7E3),
    error = Senal.Aviso,
    errorContainer = Senal.Luz,
    onErrorContainer = Senal.Tinta,
)

private val Oscuro = darkColorScheme(
    // De noche los botones son salvia claro, no amarillos: el amarillo queda solo para "te toca".
    primary = Color(0xFF9CC3B1),
    onPrimary = Senal.Noche,
    primaryContainer = Senal.NocheSalvia,
    onPrimaryContainer = Color(0xFFE6EFEA),
    secondary = Color(0xFFB9D3C7),
    onSecondary = Senal.Noche,
    secondaryContainer = Senal.NocheSalvia,
    onSecondaryContainer = Color(0xFFE6EFEA),
    tertiary = Color(0xFF7FD3A9),
    onTertiary = Senal.Noche,
    tertiaryContainer = Color(0xFF3A3427),
    onTertiaryContainer = Color(0xFFF4ECDD),
    background = Senal.Noche,
    onBackground = Color(0xFFE9EEEB),
    surface = Senal.Noche,
    onSurface = Color(0xFFE9EEEB),
    surfaceVariant = Senal.NocheTarjeta,
    onSurfaceVariant = Color(0xFFB2C0BA),
    surfaceContainerLowest = Senal.NocheTarjeta,
    surfaceContainerLow = Senal.NocheTarjeta,
    surfaceContainer = Senal.NocheTarjeta,
    surfaceContainerHigh = Senal.NocheTarjeta,
    surfaceContainerHighest = Senal.NocheTarjeta,
    outline = Color(0xFF6C7F77),
    outlineVariant = Color(0xFF2F3A35),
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
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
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
