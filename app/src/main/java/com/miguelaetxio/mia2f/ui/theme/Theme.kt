package com.miguelaetxio.mia2f.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Palette of the glass look (S5, H13): night blue to violet, with the
 * French blue and a rose as the light that shines through the glass.
 * ---
 * Paleta del aspecto de cristal (S5, H13): de azul noche a violeta, con
 * el azul francés y un rosa como la luz que atraviesa el cristal.
 */
object Mia2fColors {
    val Night = Color(0xFF0A0F2E)
    val Indigo = Color(0xFF161A4D)
    val Plum = Color(0xFF2A1450)
    val Blue = Color(0xFF5B7CFF)
    val Rose = Color(0xFFFF5C8A)
    val Amber = Color(0xFFFFB547)
    val Mint = Color(0xFF3DDBB1)
    val Violet = Color(0xFFA77BFF)
    val Cyan = Color(0xFF41C9F2)
    val Text = Color(0xFFEFF1FF)
    val TextSoft = Color(0xFFB8BEE6)
}

// Fondo transparente: el degradado lo pinta la raíz, y así lo ven
// también las pantallas aún no rediseñadas. Las superficies que deben
// tapar (diálogos, menús) son opacas; las tarjetas, translúcidas.
// ---
// Transparent background: the root paints the gradient, so screens
// not yet redesigned see it too. Surfaces that must cover (dialogs,
// menus) are opaque; cards are translucent.
private val GlassScheme = darkColorScheme(
    primary = Mia2fColors.Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2B3A8C),
    onPrimaryContainer = Color.White,
    secondary = Mia2fColors.Rose,
    onSecondary = Color.White,
    secondaryContainer = Color(0x40FF5C8A),
    onSecondaryContainer = Color.White,
    tertiary = Mia2fColors.Amber,
    onTertiary = Color(0xFF2A1A00),
    tertiaryContainer = Color(0x40FFB547),
    onTertiaryContainer = Color.White,
    error = Color(0xFFFF6B6B),
    onError = Color.White,
    errorContainer = Color(0x40FF6B6B),
    onErrorContainer = Color.White,
    background = Color.Transparent,
    onBackground = Mia2fColors.Text,
    surface = Color.Transparent,
    onSurface = Mia2fColors.Text,
    surfaceVariant = Color(0x26FFFFFF),
    onSurfaceVariant = Mia2fColors.TextSoft,
    surfaceContainerLowest = Color(0x0DFFFFFF),
    surfaceContainerLow = Color(0x14FFFFFF),
    surfaceContainer = Color(0xFF1A1E4A),
    surfaceContainerHigh = Color(0xFF1C2052),
    surfaceContainerHighest = Color(0x1FFFFFFF),
    outline = Color(0x66FFFFFF),
    outlineVariant = Color(0x33FFFFFF),
    inverseSurface = Mia2fColors.Text,
    inverseOnSurface = Mia2fColors.Night,
)

/**
 * App theme: dark glass scheme over the gradient background.
 * ---
 * Tema de la app: esquema de cristal oscuro sobre el fondo degradado.
 */
@Composable
fun Mia2fTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = GlassScheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Transparent,
            contentColor = Mia2fColors.Text,
        ) {
            AppBackground { content() }
        }
    }
}

/**
 * The gradient with soft halos of light behind all the glass.
 * ---
 * El degradado con halos de luz difusos detrás de todo el cristal.
 */
@Composable
fun AppBackground(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        listOf(Mia2fColors.Night, Mia2fColors.Indigo,
                            Mia2fColors.Plum),
                    ),
                )
                halo(Mia2fColors.Blue, 0.10f, 0.08f, 0.75f, 0.55f)
                halo(Mia2fColors.Violet, 0.95f, 0.45f, 0.60f, 0.35f)
                halo(Mia2fColors.Rose, 0.20f, 0.95f, 0.70f, 0.30f)
            },
        content = content,
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.halo(
    color: Color,
    x: Float,
    y: Float,
    radius: Float,
    alpha: Float,
) {
    val center = Offset(size.width * x, size.height * y)
    val r = size.width * radius
    drawCircle(
        Brush.radialGradient(
            listOf(color.copy(alpha = alpha), Color.Transparent),
            center = center,
            radius = r,
        ),
        radius = r,
        center = center,
    )
}
