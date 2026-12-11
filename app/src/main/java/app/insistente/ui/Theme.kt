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
 * Idea del diseño: los colores que eligió Jean.
 * Lila, azul marino, periwinkle y turquesa sobre un fondo casi blanco, con tarjetas blancas.
 * El amarillo es solo para lo importante: alarmas, rutinas y tareas que se pasaron.
 */
object Senal {
    val Lila = Color(0xFF8981D5)        // encabezados
    val Marino = Color(0xFF264173)      // botones principales y texto fuerte
    val Periwinkle = Color(0xFF94A5DB)  // botones secundarios y menú
    val Turquesa = Color(0xFF88D7CD)    // etiquetas tranquilas
    val Fondo = Color(0xFFF4FAFB)       // fondo de la app
    val Negro = Color(0xFF000000)       // texto
    val Tarjeta = Color(0xFFFFFFFF)
    val TintaSuave = Color(0xFF3F4A66)  // texto secundario
    val Luz = Color(0xFFFFD23F)         // amarillo de alerta: combina con el lila (su opuesto) y el turquesa
    val Hecho = Color(0xFF1E7368)       // turquesa oscuro, para texto de "hecho"
    val Aviso = Color(0xFFB3261E)       // errores

    // Nombres que usan otras pantallas
    val Tinta = Marino
    val Papel = Fondo

    // Modo oscuro
    val Noche = Color(0xFF0E1630)
    val NocheTarjeta = Color(0xFF1A2547)
}

private val Atkinson = FontFamily(
    Font(R.font.atkinson_next_regular, FontWeight.Normal),
    Font(R.font.atkinson_next_bold, FontWeight.Bold),
    Font(R.font.atkinson_next_bold, FontWeight.SemiBold),
    Font(R.font.atkinson_next_extrabold, FontWeight.ExtraBold),
)

private val Claro = lightColorScheme(
    primary = Senal.Marino,
    onPrimary = Color.White,
    // El encabezado: lila con letra negra (se lee mejor que blanca sobre lila).
    primaryContainer = Senal.Lila,
    onPrimaryContainer = Senal.Negro,
    secondary = Senal.Marino,
    onSecondary = Color.White,
    secondaryContainer = Senal.Periwinkle,
    onSecondaryContainer = Senal.Negro,
    tertiary = Senal.Hecho,
    onTertiary = Color.White,
    tertiaryContainer = Senal.Turquesa,
    onTertiaryContainer = Senal.Negro,
    background = Senal.Fondo,
    onBackground = Senal.Negro,
    surface = Senal.Fondo,
    onSurface = Senal.Negro,
    surfaceVariant = Color(0xFFE3E8F5),
    onSurfaceVariant = Senal.TintaSuave,
    surfaceContainerLowest = Senal.Tarjeta,
    surfaceContainerLow = Senal.Tarjeta,
    surfaceContainer = Senal.Tarjeta,
    surfaceContainerHigh = Senal.Tarjeta,
    surfaceContainerHighest = Senal.Tarjeta,
    // Bordes de botones y campos: periwinkle más oscuro, para que se vean bien (contraste 4:1).
    outline = Color(0xFF6475AE),
    outlineVariant = Color(0xFFDCE3F2),
    error = Senal.Aviso,
    errorContainer = Senal.Luz,
    onErrorContainer = Senal.Negro,
)

private val Oscuro = darkColorScheme(
    // De noche: fondo marino oscuro, botones lila claro. El amarillo sigue solo para lo importante.
    primary = Color(0xFFB3ADEB),
    onPrimary = Senal.Noche,
    primaryContainer = Senal.Marino,
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFB8C4EC),
    onSecondary = Senal.Noche,
    secondaryContainer = Color(0xFF34447A),
    onSecondaryContainer = Color.White,
    tertiary = Senal.Turquesa,
    onTertiary = Senal.Noche,
    tertiaryContainer = Color(0xFF1E4F4A),
    onTertiaryContainer = Color(0xFFDDF5F1),
    background = Senal.Noche,
    onBackground = Color(0xFFEAF0FA),
    surface = Senal.Noche,
    onSurface = Color(0xFFEAF0FA),
    surfaceVariant = Senal.NocheTarjeta,
    onSurfaceVariant = Color(0xFFB9C3DD),
    surfaceContainerLowest = Senal.NocheTarjeta,
    surfaceContainerLow = Senal.NocheTarjeta,
    surfaceContainer = Senal.NocheTarjeta,
    surfaceContainerHigh = Senal.NocheTarjeta,
    surfaceContainerHighest = Senal.NocheTarjeta,
    outline = Color(0xFF6D7BA8),
    outlineVariant = Color(0xFF2A365C),
    error = Color(0xFFFF8A80),
    errorContainer = Senal.Luz,
    onErrorContainer = Senal.Negro,
)

/**
 * Escala de tamaños de letra. Toda la app usa solo estos pasos, para que se vea pareja.
 * Son los mismos tamaños que la tipografía del tema (Tipos).
 */
object Letra {
    val chica = 13.sp    // notas pequeñas y discretas
    val normal = 15.sp   // texto secundario
    val grande = 16.sp   // texto principal y botones chicos
    val titulo = 18.sp   // títulos de tarjeta y botones grandes
    val titular = 20.sp  // botones muy grandes
    val enorme = 24.sp   // lo más importante de la pantalla
}

private fun estilo(size: Int, weight: FontWeight, line: Float = 1.3f) =
    TextStyle(fontFamily = Atkinson, fontWeight = weight, fontSize = size.sp, lineHeight = (size * line).sp)

// Letra un poco más chica (Jean la sentía muy grande), pero sigue siendo cómoda de leer.
private val Tipos = Typography(
    displayLarge = estilo(36, FontWeight.ExtraBold, 1.1f),
    displayMedium = estilo(32, FontWeight.ExtraBold, 1.12f),
    displaySmall = estilo(28, FontWeight.ExtraBold, 1.15f),
    headlineLarge = estilo(26, FontWeight.ExtraBold, 1.18f),
    headlineMedium = estilo(24, FontWeight.ExtraBold, 1.2f),
    headlineSmall = estilo(20, FontWeight.Bold, 1.25f),
    titleLarge = estilo(18, FontWeight.Bold, 1.3f),
    titleMedium = estilo(16, FontWeight.Bold),
    titleSmall = estilo(15, FontWeight.Bold),
    bodyLarge = estilo(16, FontWeight.Normal, 1.4f),
    bodyMedium = estilo(15, FontWeight.Normal, 1.4f),
    bodySmall = estilo(13, FontWeight.Normal, 1.4f),
    labelLarge = estilo(16, FontWeight.Bold, 1.2f),
    labelMedium = estilo(14, FontWeight.Bold, 1.2f),
    labelSmall = estilo(12, FontWeight.Bold, 1.2f),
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
