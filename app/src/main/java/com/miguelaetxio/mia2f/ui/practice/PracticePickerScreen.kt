package com.miguelaetxio.mia2f.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.ui.common.UnitPlaque
import com.miguelaetxio.mia2f.ui.course.CourseViewModel
import com.miguelaetxio.mia2f.ui.theme.GlassButtonBox
import com.miguelaetxio.mia2f.ui.theme.GlassHeader
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors
import com.miguelaetxio.mia2f.ui.theme.PlaqueGrid

/**
 * Free practice (S4, H10; redesigned S5, H13): the units as a grid of
 * plaques with how many concepts are chosen in each; a unit opens its
 * concepts as plaques that toggle with one tap. The "Practise" plaque
 * stays at the bottom, always in reach.
 * ---
 * Práctica libre (S4, H10; rediseñada S5, H13): las unidades como una
 * rejilla de placas con cuántos conceptos hay elegidos en cada una; una
 * unidad abre sus conceptos como placas que se marcan con un toque. La
 * placa «Practicar» se queda abajo, siempre a mano.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PracticePickerScreen(
    onBack: () -> Unit,
    onStart: (List<String>) -> Unit,
    viewModel: CourseViewModel = hiltViewModel(),
) {
    val course by viewModel.course.collectAsState()
    var selected by rememberSaveable { mutableStateOf(listOf<String>()) }
    var openUnitId by rememberSaveable { mutableStateOf<String?>(null) }
    val units = course?.units.orEmpty()
    val open = units.firstOrNull { it.id == openUnitId }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (open == null) {
            GlassHeader(title = "Práctica libre", onBack = onBack)
            Text(
                "Elige conceptos de cualquier unidad. Rondas de 10 " +
                    "ejercicios; la siguiente insiste en lo fallado. No " +
                    "cambia tu progreso del curso.",
                style = MaterialTheme.typography.bodySmall,
                color = Mia2fColors.TextSoft,
            )
            PlaqueGrid(
                count = units.size,
                columns = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) { index, cell ->
                val unit = units[index]
                val chosen = unit.concepts.count { it.id in selected }
                UnitPlaque(
                    number = unit.number,
                    title = unit.title,
                    onClick = { openUnitId = unit.id },
                    modifier = cell,
                    accent = if (chosen > 0) Mia2fColors.Mint else
                        Color.White,
                    strength = if (chosen > 0) 2f else 0.7f,
                ) {
                    Text(
                        if (chosen == 0) "${unit.concepts.size} conceptos"
                        else "✓ $chosen elegidos",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (chosen > 0) Mia2fColors.Mint else
                            Mia2fColors.TextSoft,
                    )
                }
            }
        } else {
            GlassHeader(
                title = "Unidad ${open.number}",
                onBack = { openUnitId = null },
            )
            Text(
                open.title + " · toca para elegir",
                style = MaterialTheme.typography.titleMedium,
            )
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                open.concepts.forEach { concept ->
                    val isChosen = concept.id in selected
                    GlassButtonBox(
                        onClick = {
                            selected = if (isChosen) selected - concept.id
                            else selected + concept.id
                        },
                        accent = if (isChosen) Mia2fColors.Mint else
                            Color.White,
                        strength = if (isChosen) 2.4f else 0.7f,
                        corner = 16.dp,
                    ) {
                        Text(
                            (if (isChosen) "✓ " else "") + concept.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isChosen) FontWeight.Bold else
                                FontWeight.Normal,
                            modifier = Modifier.padding(
                                horizontal = 14.dp,
                                vertical = 12.dp,
                            ),
                        )
                    }
                }
            }
        }
        GlassButtonBox(
            onClick = { onStart(selected) },
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp),
            accent = Mia2fColors.Mint,
            enabled = selected.isNotEmpty(),
        ) {
            Text(
                if (selected.isEmpty()) "Elige algún concepto" else
                    "▶  Practicar (${selected.size})",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
