package com.miguelaetxio.mia2f.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.data.study.ConceptStatus
import com.miguelaetxio.mia2f.ui.common.UnitPlaque
import com.miguelaetxio.mia2f.ui.streak.StreakCalendar
import com.miguelaetxio.mia2f.ui.theme.GlassHeader
import com.miguelaetxio.mia2f.ui.theme.GlassPanel
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors
import com.miguelaetxio.mia2f.ui.theme.PlaqueGrid

/**
 * "Mi progreso" by colour (Miguel Ángel, S4; redesigned S5, H13): the
 * twelve units as a grid of glass plaques in one screen. The unit in
 * progress glows amber, passed ones mint, pending ones stay faint, and
 * each plaque shows one dot per concept in the colour of its state.
 * Opening a unit lists its concepts and the recent errors of those
 * under watch.
 * ---
 * «Mi progreso» por colores (Miguel Ángel, S4; rediseñado S5, H13): las
 * doce unidades como una rejilla de placas de cristal en una pantalla.
 * La unidad en curso brilla en ámbar, las superadas en verde, las
 * pendientes quedan tenues, y cada placa lleva un punto por concepto
 * del color de su estado. Al abrir una unidad se ven sus conceptos y
 * los errores recientes de los que están en observación.
 */
@Composable
fun ProgressScreen(
    onBack: () -> Unit,
    viewModel: ProgressViewModel = hiltViewModel(),
) {
    val units by viewModel.units.collectAsState()
    var openUnitId by rememberSaveable { mutableStateOf<String?>(null) }
    val open = units?.firstOrNull { it.unit.id == openUnitId }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (open == null) {
            GlassHeader(title = "Mi progreso", onBack = onBack)
            // Racha del mes (S8, H16).
            // ---
            // Streak of the month (S8, H16).
            StreakCalendar()
            Legend()
            val list = units
            if (list == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Mia2fColors.Text)
                }
            } else {
                PlaqueGrid(
                    count = list.size,
                    columns = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) { index, cell ->
                    val unitProgress = list[index]
                    UnitPlaque(
                        number = unitProgress.unit.number,
                        title = unitProgress.unit.title,
                        onClick = { openUnitId = unitProgress.unit.id },
                        modifier = cell,
                        accent = accentFor(unitProgress.state),
                        strength = when (unitProgress.state) {
                            UnitState.CURRENT -> 2.2f
                            UnitState.PASSED -> 1.2f
                            UnitState.PENDING -> 0.5f
                        },
                    ) {
                        Dots(unitProgress)
                    }
                }
            }
        } else {
            GlassHeader(
                title = "Unidad ${open.unit.number}",
                onBack = { openUnitId = null },
            )
            Text(
                open.unit.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                stateLabel(open.state),
                style = MaterialTheme.typography.labelLarge,
                color = accentFor(open.state),
                fontWeight = FontWeight.Bold,
            )
            GlassPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                accent = accentFor(open.state),
            ) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    open.rows.forEach { ConceptLine(it) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend() {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ConceptStatus.entries.forEach {
            Tag(statusLabel(it), statusColor(it))
        }
    }
}

/**
 * One dot per concept, in the colour of its state.
 * ---
 * Un punto por concepto, del color de su estado.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Dots(unitProgress: UnitProgress) {
    FlowRow(
        modifier = Modifier.padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        unitProgress.rows.forEach {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(statusColor(it.progress.status), CircleShape),
            )
        }
    }
}

@Composable
private fun Tag(text: String, color: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = Color.White,
        modifier = Modifier
            .background(color.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun ConceptLine(row: ConceptRow) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp, end = 10.dp)
                .size(10.dp)
                .background(statusColor(row.progress.status), CircleShape),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                row.concept.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                statusLabel(row.progress.status),
                style = MaterialTheme.typography.labelMedium,
                color = statusColor(row.progress.status),
            )
            if (row.progress.status == ConceptStatus.WATCHED) {
                row.progress.recentErrors.forEach {
                    Text(
                        "• $it",
                        style = MaterialTheme.typography.bodySmall,
                        color = Mia2fColors.TextSoft,
                    )
                }
            }
        }
    }
}

private fun stateLabel(state: UnitState): String = when (state) {
    UnitState.CURRENT -> "▶ EN CURSO"
    UnitState.PASSED -> "✓ Superada"
    UnitState.PENDING -> "Por hacer"
}

private fun accentFor(state: UnitState): Color = when (state) {
    UnitState.CURRENT -> Mia2fColors.Amber
    UnitState.PASSED -> Mia2fColors.Mint
    UnitState.PENDING -> Color.White
}

private fun statusLabel(status: ConceptStatus): String = when (status) {
    ConceptStatus.NOT_WORKED -> "Sin trabajar"
    ConceptStatus.CORRECT -> "Acertado"
    ConceptStatus.WATCHED -> "Con errores"
    ConceptStatus.PASSED -> "Superado"
}

private fun statusColor(status: ConceptStatus): Color = when (status) {
    ConceptStatus.NOT_WORKED -> GREY
    ConceptStatus.CORRECT -> BLUE
    ConceptStatus.WATCHED -> RED
    ConceptStatus.PASSED -> GREEN
}

private val GREY = Color(0xFF9E9E9E)
private val BLUE = Color(0xFF5B9BFF)
private val RED = Color(0xFFFF5C6C)
private val GREEN = Color(0xFF3DDB8A)
