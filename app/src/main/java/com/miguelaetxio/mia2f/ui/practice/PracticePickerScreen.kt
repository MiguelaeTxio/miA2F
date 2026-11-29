package com.miguelaetxio.mia2f.ui.practice

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.data.course.CourseUnit
import com.miguelaetxio.mia2f.ui.course.CourseViewModel

/**
 * Free practice (S4, H10): the student picks concepts from any unit of
 * the course, even ones not reached yet, and starts practising them.
 * ---
 * Práctica libre (S4, H10): el alumno elige conceptos de cualquier
 * unidad del temario, aunque aún no haya llegado a ellos, y empieza a
 * practicarlos.
 */
@Composable
fun PracticePickerScreen(
    onBack: () -> Unit,
    onStart: (List<String>) -> Unit,
    viewModel: CourseViewModel = hiltViewModel(),
) {
    val course by viewModel.course.collectAsState()
    var selected by rememberSaveable { mutableStateOf(listOf<String>()) }
    var openUnitId by rememberSaveable { mutableStateOf<String?>(null) }
    LazyColumn(
        modifier = Modifier.padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TextButton(onClick = onBack) { Text("← Volver") }
            Text(
                "Práctica libre",
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                "Elige uno o varios conceptos de cualquier unidad. Cada " +
                    "ronda trae 10 ejercicios y la siguiente insiste en " +
                    "lo que hayas fallado. No cambia tu progreso en el " +
                    "curso.",
                style = MaterialTheme.typography.bodySmall,
            )
            Button(
                onClick = { onStart(selected) },
                enabled = selected.isNotEmpty(),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                Text(
                    if (selected.isEmpty()) "Elige algún concepto" else
                        "Practicar (${selected.size})"
                )
            }
        }
        items(course?.units.orEmpty(), key = { it.id }) { unit ->
            UnitPicker(
                unit = unit,
                isOpen = openUnitId == unit.id,
                selected = selected,
                onToggleUnit = {
                    openUnitId = if (openUnitId == unit.id) null else unit.id
                },
                onToggleConcept = { id ->
                    selected = if (id in selected) {
                        selected - id
                    } else {
                        selected + id
                    }
                },
            )
        }
    }
}

@Composable
private fun UnitPicker(
    unit: CourseUnit,
    isOpen: Boolean,
    selected: List<String>,
    onToggleUnit: () -> Unit,
    onToggleConcept: (String) -> Unit,
) {
    val chosen = unit.concepts.count { it.id in selected }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                "Unidad ${unit.number}. ${unit.title}",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.clickable(onClick = onToggleUnit),
            )
            Text(
                if (chosen == 0) "${unit.concepts.size} conceptos" else
                    "$chosen de ${unit.concepts.size} elegidos",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.clickable(onClick = onToggleUnit),
            )
            if (isOpen) {
                unit.concepts.forEach { concept ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleConcept(concept.id) },
                    ) {
                        Checkbox(
                            checked = concept.id in selected,
                            onCheckedChange = { onToggleConcept(concept.id) },
                        )
                        Text(
                            concept.title,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}
