package com.miguelaetxio.mia2f.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miguelaetxio.mia2f.ui.theme.FitText
import com.miguelaetxio.mia2f.ui.theme.GlassButtonBox
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors

/**
 * A unit as a glass plaque of a 3x4 grid (S5, H13): big number, short
 * title and a line below that each screen fills (concepts, state,
 * chosen ones). Temario, Mi progreso and Práctica libre share it.
 * ---
 * Una unidad como placa de cristal de una rejilla de 3x4 (S5, H13):
 * número grande, título corto y una línea debajo que rellena cada
 * pantalla (conceptos, estado, elegidos). La comparten Temario, Mi
 * progreso y Práctica libre.
 */
@Composable
fun UnitPlaque(
    number: Int,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Color.White,
    strength: Float = 0.8f,
    footer: @Composable ColumnScope.() -> Unit = {},
) {
    GlassButtonBox(
        onClick = onClick,
        modifier = modifier,
        accent = accent,
        corner = 18.dp,
        strength = strength,
        contentAlignment = Alignment.TopStart,
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                "$number",
                fontSize = 26.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Bold,
            )
            FitText(
                title,
                maxFontSize = 12.sp,
                minFontSize = 9.sp,
                maxLines = 3,
                color = Mia2fColors.Text,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Start,
            )
            footer()
        }
    }
}
