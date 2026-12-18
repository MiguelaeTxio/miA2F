package com.miguelaetxio.mia2f.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miguelaetxio.mia2f.ui.theme.FitText
import com.miguelaetxio.mia2f.ui.theme.GlassButtonBox
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors

/**
 * Longest option that still goes two per row; longer ones take the
 * whole width.
 * ---
 * Opción más larga que aún va de dos en dos; las más largas ocupan
 * todo el ancho.
 */
private const val SHORT_OPTION_LENGTH = 16

/**
 * Plaque with a text that grows with it (S8, H13): at least 60 dp
 * high, taller if the text needs it, and the text shrinks before it is
 * cut.
 * ---
 * Placa con un texto que crece con ella (S8, H13): 60 dp de alto como
 * mínimo, más si el texto lo necesita, y el texto se encoge antes de
 * cortarse.
 */
@Composable
fun TextPlaque(
    text: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    GlassButtonBox(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp),
        accent = accent,
        enabled = enabled,
    ) {
        FitText(
            text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            maxFontSize = 19.sp,
            minFontSize = 12.sp,
            maxLines = 4,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * Choose-among-4 answers (S8, H13): two per row when all are short,
 * one per row otherwise, so no answer is cut.
 * ---
 * Respuestas de elegir entre 4 (S8, H13): de dos en dos si todas son
 * cortas y una por fila si no, para que ninguna se corte.
 */
@Composable
fun OptionPlaques(
    options: List<String>,
    onChoose: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val perRow = if (options.all { it.length <= SHORT_OPTION_LENGTH }) 2
    else 1
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        options.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { option ->
                    TextPlaque(
                        text = option,
                        accent = Mia2fColors.Blue,
                        onClick = { onChoose(option) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
