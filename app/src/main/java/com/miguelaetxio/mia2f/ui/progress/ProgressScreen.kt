package com.miguelaetxio.mia2f.ui.progress

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.data.study.ConceptStatus

/**
 * "Mi progreso" by colour (Miguel Ángel, S4): the unit in progress
 * stands out, passed units are shown faded, units still to do are
 * grey, and every concept is a coloured tag of its state, so nothing
 * needs reading small numbers. Opening a unit lists its concepts and
 * the recent errors of those under watch.
 * ---
 * «Mi progreso» por colores (Miguel Ángel, S4): la unidad en curso
 * destaca, las superadas salen más tenues, las que quedan por hacer en
 * gris, y cada concepto es una etiqueta del color de su estado, sin
 * tener que leer números pequeños. Al abrir una unidad se ven sus
 * conceptos y los errores recientes de los que están en observación.
 */
@Composable
fun ProgressScreen(
    onBack: () -> Unit,
    viewModel: ProgressViewModel = hiltViewModel(),
) {
    val units by viewModel.units.collectAsState()
    var openUnitId by rememberSaveable { mutableStateOf<String?>(null) }
    LazyColumn(
        modifier = Modifier.padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TextButton(onClick = onBack) { Text("← Volver") }
            Text(
                "Mi progreso",
                style = MaterialTheme.typography.headlineMedium,
            )
            Legend()
            if (units == null) CircularProgressIndicator()
        }
        items(units.orEmpty(), key = { it.unit.id }) { unitProgress ->
            UnitCard(
                unitProgress = unitProgress,
                isOpen = openUnitId == unitProgress.unit.id,
                onToggle = {
                    openUnitId = if (openUnitId == unitProgress.unit.id) {
                        null
                    } else {
                        unitProgress.unit.id
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend() {
    FlowRow(
        modifier = Modifier.padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ConceptStatus.entries.forEach {
            Tag(statusLabel(it), statusColor(it), isFaded = false)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnitCard(
    unitProgress: UnitProgress,
    isOpen: Boolean,
    onToggle: () -> Unit,
) {
    val state = unitProgress.state
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
        colors = CardDefaults.cardColors(
            containerColor = when (state) {
                UnitState.CURRENT -> CURRENT_UNIT
                UnitState.PASSED -> PASSED_UNIT
                UnitState.PENDING -> PENDING_UNIT
            },
            // Fondos claros fijos: texto oscuro también en modo oscuro.
            // ---
            // Fixed light backgrounds: dark text in dark mode too.
            contentColor = Color.Black,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                when (state) {
                    UnitState.CURRENT -> "▶ EN CURSO"
                    UnitState.PASSED -> "✓ Superada"
                    UnitState.PENDING -> "Por hacer"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "Unidad ${unitProgress.unit.number}. " +
                    unitProgress.unit.title,
                style = MaterialTheme.typography.titleMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                unitProgress.rows.forEach {
                    Tag(
                        text = it.concept.title,
                        color = statusColor(it.progress.status),
                        isFaded = state == UnitState.PASSED,
                    )
                }
            }
            if (isOpen) {
                HorizontalDivider()
                unitProgress.rows.forEach { ConceptLine(it) }
            }
        }
    }
}

@Composable
private fun Tag(text: String, color: Color, isFaded: Boolean) {
    Surface(
        color = if (isFaded) color.copy(alpha = FADED) else color,
        contentColor = Color.White,
        shape = RoundedCornerShape(12.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun ConceptLine(row: ConceptRow) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(row.concept.title, style = MaterialTheme.typography.titleSmall)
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
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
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
private val BLUE = Color(0xFF1E88E5)
private val RED = Color(0xFFE53935)
private val GREEN = Color(0xFF43A047)
private val CURRENT_UNIT = Color(0xFFFFF59D)
private val PASSED_UNIT = Color(0xFFE8F5E9)
private val PENDING_UNIT = Color(0xFFEEEEEE)
private const val FADED = 0.45f
