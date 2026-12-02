package com.miguelaetxio.mia2f.ui.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.miguelaetxio.mia2f.data.course.Concept
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.data.course.CourseUnit
import com.miguelaetxio.mia2f.data.study.ConceptProgress
import com.miguelaetxio.mia2f.data.study.ConceptProgressCalculator
import com.miguelaetxio.mia2f.data.study.ConceptStatus
import com.miguelaetxio.mia2f.data.study.StudyPlanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * One concept of a unit with its state.
 * ---
 * Un concepto de una unidad con su estado.
 */
data class ConceptRow(
    val concept: Concept,
    val progress: ConceptProgress,
)

/**
 * Where a unit stands in the course (S4): passed, the one in progress
 * (what "Continue progress" works on) or still to do.
 * ---
 * Dónde está una unidad en el curso (S4): superada, la que está en
 * curso (la que trabaja «Continuar progreso») o por hacer.
 */
enum class UnitState { PASSED, CURRENT, PENDING }

/**
 * One unit with its state and the state of each of its concepts.
 * ---
 * Una unidad con su estado y el de cada uno de sus conceptos.
 */
data class UnitProgress(
    val unit: CourseUnit,
    val state: UnitState,
    val rows: List<ConceptRow>,
) {
    fun count(status: ConceptStatus): Int =
        rows.count { it.progress.status == status }
}

/**
 * Computes the state of every concept, unit by unit, each time the
 * screen opens and whenever the course changes.
 * ---
 * Calcula el estado de cada concepto, unidad por unidad, cada vez que
 * se abre la pantalla y cuando cambia el curso.
 */
@HiltViewModel
class ProgressViewModel @Inject constructor(
    courseRepository: CourseRepository,
    private val conceptProgressCalculator: ConceptProgressCalculator,
    private val studyPlanner: StudyPlanner,
) : ViewModel() {

    private val _units = MutableStateFlow<List<UnitProgress>?>(null)

    /**
     * Units with their concept states; null while computing.
     * ---
     * Unidades con el estado de sus conceptos; null mientras se
     * calcula.
     */
    val units: StateFlow<List<UnitProgress>?> = _units.asStateFlow()

    init {
        viewModelScope.launch {
            courseRepository.course.filterNotNull().collect { course ->
                val progress = conceptProgressCalculator.calculate(course)
                val passed = conceptProgressCalculator.passedUnitIds(course)
                val current = studyPlanner.plan(course)?.unit?.id
                _units.value = course.units
                    .sortedBy { it.number }
                    .map { unit ->
                        UnitProgress(
                            unit = unit,
                            state = when (unit.id) {
                                current -> UnitState.CURRENT
                                in passed -> UnitState.PASSED
                                else -> UnitState.PENDING
                            },
                            rows = unit.concepts.mapNotNull { concept ->
                                progress[concept.id]?.let {
                                    ConceptRow(concept, it)
                                }
                            },
                        )
                    }
            }
        }
    }
}
