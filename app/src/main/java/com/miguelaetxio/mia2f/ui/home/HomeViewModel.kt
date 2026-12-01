package com.miguelaetxio.mia2f.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.data.course.CourseUnit
import com.miguelaetxio.mia2f.data.study.ConceptProgressCalculator
import com.miguelaetxio.mia2f.data.study.SkillBlock
import com.miguelaetxio.mia2f.data.study.SkillPlanner
import com.miguelaetxio.mia2f.data.study.StudySessionDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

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
) : ViewModel() {

    /**
     * True once 3 classes have been finished since the last review.
     * ---
     * True cuando se han terminado 3 clases desde el último repaso.
     */
    val isReviewDue: StateFlow<Boolean> = studySessionDao
        .observeLessonsSinceReview()
        .map { it >= LESSONS_PER_REVIEW }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /**
     * Unit whose exam is due (80 % to move on, S4), or null. Recomputed
     * whenever the class record or the course change.
     * ---
     * Unidad a la que ya le toca el examen (80 % para avanzar, S4), o
     * null. Se recalcula cuando cambian las clases o el temario.
     */
    val examReadyUnit: StateFlow<CourseUnit?> = combine(
        courseRepository.course,
        studySessionDao.observeSummaries(),
    ) { course, _ -> course }
        .mapLatest { course ->
            course?.let { conceptProgressCalculator.examReadyUnit(it) }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * Skill block still owed by the last class (S4), or null: «Start
     * class» goes there first.
     * ---
     * Bloque de destreza que aún debe la última clase (S4), o null:
     * «Empezar clase» va primero ahí.
     */
    val pendingSkill: StateFlow<SkillBlock?> = studySessionDao
        .observeSummaries()
        .mapLatest { skillPlanner.pending() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private companion object {
        const val LESSONS_PER_REVIEW = 3
    }
}
