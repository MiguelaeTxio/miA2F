package com.miguelaetxio.mia2f.ui.course

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.data.course.Concept
import com.miguelaetxio.mia2f.data.course.CourseUnit
import com.miguelaetxio.mia2f.ui.common.UnitPlaque
import com.miguelaetxio.mia2f.ui.theme.GlassHeader
import com.miguelaetxio.mia2f.ui.theme.GlassPanel
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors
import com.miguelaetxio.mia2f.ui.theme.PlaqueGrid

/**
 * Read-only syllabus (redesigned S5, H13): the units as a grid of
 * glass plaques that fits in one screen; a unit opens as pages you
 * swipe (objectives, then one page per concept) instead of a long
 * list.
 * ---
 * Temario de solo lectura (rediseñado S5, H13): las unidades como una
 * rejilla de placas de cristal que cabe en una pantalla; una unidad se
 * abre como páginas que se pasan con el dedo (objetivos y luego una
 * página por concepto) en vez de una lista larga.
 */
@Composable
fun CourseScreen(
    onBack: () -> Unit,
    viewModel: CourseViewModel = hiltViewModel(),
) {
    val course by viewModel.course.collectAsState()
    var openUnitId by rememberSaveable { mutableStateOf<String?>(null) }
    val open = course?.units?.firstOrNull { it.id == openUnitId }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (open == null) {
            GlassHeader(title = course?.title ?: "Temario", onBack = onBack)
            Text(
                course?.let { "Versión ${it.version} del temario · toca " +
                    "una unidad" }
                    ?: "El temario aún no se ha descargado.",
                style = MaterialTheme.typography.bodySmall,
                color = Mia2fColors.TextSoft,
            )
            val units = course?.units.orEmpty()
            PlaqueGrid(
                count = units.size,
                columns = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) { index, cell ->
                val unit = units[index]
                UnitPlaque(
                    number = unit.number,
                    title = unit.title,
                    onClick = { openUnitId = unit.id },
                    modifier = cell,
                    accent = Mia2fColors.Mint,
                ) {
                    Text(
                        "${unit.concepts.size} conceptos",
                        style = MaterialTheme.typography.labelSmall,
                        color = Mia2fColors.TextSoft,
                    )
                }
            }
        } else {
            UnitPages(unit = open, onBack = { openUnitId = null })
        }
    }
}

@Composable
private fun ColumnScope.UnitPages(
    unit: CourseUnit,
    onBack: () -> Unit,
) {
    GlassHeader(title = "Unidad ${unit.number}", onBack = onBack)
    Text(
        unit.title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
    )
    val pages = 1 + unit.concepts.size
    val pager = rememberPagerState(pageCount = { pages })
    HorizontalPager(
        state = pager,
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        pageSpacing = 12.dp,
    ) { page ->
        GlassPanel(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (page == 0) {
                    Text(
                        "Al terminar la unidad…",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    unit.canDo.forEach {
                        Text(
                            "• ${it.text}",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    Text(
                        "Desliza para ver los ${unit.concepts.size} " +
                            "conceptos →",
                        style = MaterialTheme.typography.bodySmall,
                        color = Mia2fColors.TextSoft,
                    )
                } else {
                    ConceptPage(unit.concepts[page - 1])
                }
            }
        }
    }
    // Puntos de página: dónde estás dentro de la unidad.
    // ---
    // Page dots: where you are within the unit.
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
    ) {
        repeat(pages) { index ->
            Box(
                modifier = Modifier
                    .padding(3.dp)
                    .size(if (index == pager.currentPage) 10.dp else 7.dp)
                    .background(
                        if (index == pager.currentPage) Mia2fColors.Text
                        else Color.White.copy(alpha = 0.3f),
                        CircleShape,
                    ),
            )
        }
    }
}

@Composable
private fun ConceptPage(concept: Concept) {
    Text(
        typeLabel(concept.type),
        style = MaterialTheme.typography.labelLarge,
        color = Mia2fColors.Mint,
    )
    Text(
        concept.title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
    )
    Text(concept.explanation, style = MaterialTheme.typography.bodyLarge)
    concept.examples.forEach {
        Text(
            it,
            style = MaterialTheme.typography.bodyLarge,
            fontStyle = FontStyle.Italic,
            color = Mia2fColors.TextSoft,
        )
    }
}

private fun typeLabel(type: String): String = when (type) {
    "grammar" -> "Gramática"
    "vocabulary" -> "Vocabulario"
    "communication" -> "Comunicación"
    "phonetics" -> "Fonética"
    else -> type
}
