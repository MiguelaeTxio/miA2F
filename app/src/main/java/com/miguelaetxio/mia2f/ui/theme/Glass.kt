package com.miguelaetxio.mia2f.ui.theme

import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Bevelled glass plaque (S5, H13): translucent fill tinted with the
 * accent, a sheen on the upper half, a bright outer edge top left
 * fading bottom right and a reversed inner edge, which gives the bevel.
 * ---
 * Placa de cristal biselado (S5, H13): relleno translúcido teñido con
 * el acento, un brillo en la mitad de arriba, un borde exterior claro
 * arriba a la izquierda que se apaga abajo a la derecha y un borde
 * interior al revés, que da el bisel.
 */
fun Modifier.glass(
    accent: Color = Color.White,
    corner: Dp = 22.dp,
    strength: Float = 1f,
): Modifier = drawWithCache {
    val radius = CornerRadius(corner.toPx())
    val outer = 1.2.dp.toPx()
    val inset = 3.dp.toPx()
    val fill = Brush.verticalGradient(
        listOf(
            accent.copy(alpha = 0.22f * strength),
            accent.copy(alpha = 0.07f * strength),
        ),
    )
    val sheen = Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.14f),
        0.5f to Color.White.copy(alpha = 0.02f),
        0.5001f to Color.Transparent,
    )
    val edge = Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.80f),
        0.35f to Color.White.copy(alpha = 0.18f),
        0.7f to Color.White.copy(alpha = 0.05f),
        1f to accent.copy(alpha = 0.35f),
        start = Offset.Zero,
        end = Offset(size.width, size.height),
    )
    val innerEdge = Brush.linearGradient(
        0f to Color.Black.copy(alpha = 0.25f),
        0.6f to Color.Transparent,
        1f to Color.White.copy(alpha = 0.30f),
        start = Offset.Zero,
        end = Offset(size.width, size.height),
    )
    onDrawBehind {
        drawRoundRect(fill, cornerRadius = radius)
        drawRoundRect(sheen, cornerRadius = radius)
        drawRoundRect(
            innerEdge,
            topLeft = Offset(inset, inset),
            size = Size(size.width - 2 * inset, size.height - 2 * inset),
            cornerRadius = CornerRadius(radius.x - inset),
            style = Stroke(width = 1.dp.toPx()),
        )
        drawRoundRect(
            edge,
            topLeft = Offset(outer / 2, outer / 2),
            size = Size(size.width - outer, size.height - outer),
            cornerRadius = radius,
            style = Stroke(width = outer),
        )
    }
}

/**
 * Text that never spills out of its plaque (S8, H13): it wraps up to
 * maxLines and, if it still does not fit the room it is given, shrinks
 * step by step down to minFontSize. The line height follows the size.
 * ---
 * Texto que nunca se sale de su placa (S8, H13): se parte hasta
 * maxLines y, si aun así no cabe en el sitio que recibe, se encoge
 * poco a poco hasta minFontSize. El interlineado sigue al tamaño.
 */
@Composable
fun FitText(
    text: String,
    modifier: Modifier = Modifier,
    maxFontSize: TextUnit = 19.sp,
    minFontSize: TextUnit = 11.sp,
    maxLines: Int = 3,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign = TextAlign.Center,
) {
    val resolved = color.takeOrElse {
        style.color.takeOrElse { LocalContentColor.current }
    }
    BasicText(
        text = text,
        modifier = modifier,
        style = style.merge(
            TextStyle(
                color = resolved,
                fontSize = maxFontSize,
                fontWeight = fontWeight ?: style.fontWeight,
                textAlign = textAlign,
                lineHeight = 1.15.em,
            ),
        ),
        overflow = TextOverflow.Ellipsis,
        maxLines = maxLines,
        autoSize = TextAutoSize.StepBased(
            minFontSize = minFontSize,
            maxFontSize = maxFontSize,
            stepSize = 1.sp,
        ),
    )
}

/**
 * A still glass panel to group content.
 * ---
 * Un panel de cristal quieto para agrupar contenido.
 */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    accent: Color = Color.White,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .glass(accent = accent, strength = 0.6f)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/**
 * A glass plaque you press: sinks slightly while held.
 * ---
 * Una placa de cristal que se pulsa: se hunde un poco mientras se
 * mantiene.
 */
@Composable
fun GlassButtonBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Mia2fColors.Blue,
    enabled: Boolean = true,
    corner: Dp = 22.dp,
    strength: Float = 1f,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .graphicsLayer {
                val scale = if (isPressed) 0.97f else 1f
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.4f
            }
            .glass(accent = accent, corner = corner, strength = strength)
            .clip(RoundedCornerShape(corner))
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = Color.White),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * A tile of a menu grid: icon, title and an optional line below.
 * ---
 * Una placa de una rejilla de menú: icono, título y una línea opcional
 * debajo.
 */
@Composable
fun GlassTile(
    icon: String,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    accent: Color = Mia2fColors.Blue,
    enabled: Boolean = true,
) {
    GlassButtonBox(
        onClick = onClick,
        modifier = modifier,
        accent = accent,
        enabled = enabled,
        contentAlignment = Alignment.CenterStart,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(icon, fontSize = 26.sp)
            FitText(
                title,
                maxFontSize = 16.sp,
                minFontSize = 11.sp,
                maxLines = 2,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Start,
            )
            subtitle?.let {
                FitText(
                    it,
                    maxFontSize = 12.sp,
                    minFontSize = 9.sp,
                    maxLines = 2,
                    color = Mia2fColors.TextSoft,
                    textAlign = TextAlign.Start,
                )
            }
        }
    }
}

/**
 * Header of an inner screen: a round glass back button and the title,
 * so going back is always one tap at the same place.
 * ---
 * Cabecera de una pantalla interior: un botón redondo de cristal para
 * volver y el título, para que volver sea siempre un toque en el mismo
 * sitio.
 */
@Composable
fun GlassHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassButtonBox(
            onClick = onBack,
            modifier = Modifier.size(48.dp),
            accent = Color.White,
            corner = 24.dp,
        ) {
            Text("←", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.size(14.dp))
        FitText(
            title,
            modifier = Modifier.weight(1f),
            maxFontSize = 24.sp,
            minFontSize = 14.sp,
            maxLines = 2,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Start,
        )
        trailing()
    }
}

/**
 * A grid of plaques that shares out the height it is given, so a menu
 * of units or options fits in one screen without scrolling.
 * ---
 * Una rejilla de placas que reparte el alto que recibe, para que un
 * menú de unidades u opciones quepa en una pantalla sin desplazar.
 */
@Composable
fun PlaqueGrid(
    count: Int,
    columns: Int,
    modifier: Modifier = Modifier,
    spacing: Dp = 10.dp,
    item: @Composable (index: Int, modifier: Modifier) -> Unit,
) {
    val rows = (count + columns - 1) / columns
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) {
        repeat(rows) { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(spacing),
            ) {
                repeat(columns) { column ->
                    val index = row * columns + column
                    val cell = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                    if (index < count) item(index, cell) else Box(cell)
                }
            }
        }
    }
}

/**
 * A row of glass tabs: each section of a screen one tap away, instead
 * of stacking them and scrolling.
 * ---
 * Una fila de pestañas de cristal: cada sección de una pantalla a un
 * toque, en vez de apilarlas y desplazar.
 */
@Composable
fun GlassTabs(
    tabs: List<Pair<String, String>>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tabs.forEachIndexed { index, (icon, label) ->
            val isSelected = index == selected
            GlassButtonBox(
                onClick = { onSelect(index) },
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp),
                accent = if (isSelected) Mia2fColors.Blue else Color.White,
                corner = 16.dp,
                strength = if (isSelected) 2.4f else 0.6f,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(icon, fontSize = 20.sp)
                    FitText(
                        label,
                        modifier = Modifier.padding(horizontal = 2.dp),
                        maxFontSize = 11.sp,
                        minFontSize = 8.sp,
                        maxLines = 1,
                        fontWeight = if (isSelected) FontWeight.Bold else
                            FontWeight.Normal,
                    )
                }
            }
        }
    }
}
