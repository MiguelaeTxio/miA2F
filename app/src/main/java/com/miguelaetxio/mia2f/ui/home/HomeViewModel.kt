package com.miguelaetxio.mia2f.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.miguelaetxio.mia2f.data.access.AccessRepository
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.data.course.CourseUnit
import com.miguelaetxio.mia2f.data.study.ConceptProgressCalculator
import com.miguelaetxio.mia2f.data.study.SkillBlock
import com.miguelaetxio.mia2f.data.study.SkillPlanner
import com.miguelaetxio.mia2f.data.study.StudySession
import com.miguelaetxio.mia2f.data.study.StudySessionDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * The exam due: its unit and the kinds of the parts already passed.
 * ---
 * El examen que toca: su unidad y los tipos de las partes ya aprobadas.
 */
data class ExamStatus(val unit: CourseUnit, val passedKinds: Set<String>)

/**
 * Home screen state from the class record.
 * ---
 * Estado del inicio a partir del registro de clases.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    studySessionDao: StudySessionDao,
    courseRepository: CourseRepository,
    conceptProgressCalculator: ConceptProgressCalculator,
    skillPlanner: SkillPlanner,
    private val accessRepository: AccessRepository,
) : ViewModel() {

    /**
     * Exam parts of this version (without AI, no writing or speaking;
     * H15).
     * ---
     * Partes del examen de esta versión (sin IA, ni redacción ni
     * expresión oral; H15).
     */
    val examParts: List<Pair<String, String>>
        get() = StudySession.examParts(accessRepository.tier.hasAi)

    /**
     * True once 3 classes have been finished since the last review.
     * ---
     * True cuando se han terminado 3 clases desde el último repaso.
     */
    val isReviewDue: StateFlow<Boolean> = courseRepository.activeCourseId
        .flatMapLatest { studySessionDao.observeLessonsSinceReview(it) }
        .map { it >= LESSONS_PER_REVIEW }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /**
     * Exam due (four parts, 80 % each, S4) with the parts already
     * passed, or null. Recomputed whenever the class record or the
     * course change.
     * ---
     * Examen que ya toca (cuatro partes, 80 % cada una, S4) con las
     * partes ya aprobadas, o null. Se recalcula cuando cambian las
     * clases o el temario.
     */
    val examStatus: StateFlow<ExamStatus?> = combine(
        courseRepository.course,
        courseRepository.activeCourseId
            .flatMapLatest { studySessionDao.observeSummaries(it) },
    ) { course, _ -> course }
        .mapLatest { course ->
            val unit = course?.let {
                conceptProgressCalculator.examReadyUnit(it)
            } ?: return@mapLatest null
            ExamStatus(
                unit = unit,
                passedKinds = conceptProgressCalculator
                    .examPartsPassed(course)
                    .filter { it.first == unit.id }
                    .map { it.second }
                    .toSet(),
            )
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * Skill block still owed by the last class (S4), or null:
     * "Continue progress" goes there first.
     * ---
     * Bloque de destreza que aún debe la última clase (S4), o null:
     * «Continuar progreso» va primero ahí.
     */
    val pendingSkill: StateFlow<SkillBlock?> = courseRepository
        .activeCourseId
        .flatMapLatest { studySessionDao.observeSummaries(it) }
        .mapLatest { skillPlanner.pending() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private companion object {
        const val LESSONS_PER_REVIEW = 3
    }
}
