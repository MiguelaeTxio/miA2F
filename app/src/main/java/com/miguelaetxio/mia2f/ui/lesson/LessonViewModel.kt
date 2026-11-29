package com.miguelaetxio.mia2f.ui.lesson

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.miguelaetxio.mia2f.data.backup.ProgressBackupRepository
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.data.course.CourseUnit
import com.miguelaetxio.mia2f.data.gemini.AnswerCorrection
import com.miguelaetxio.mia2f.data.gemini.GeminiRepository
import com.miguelaetxio.mia2f.data.gemini.GeneratedExercise
import com.miguelaetxio.mia2f.data.gemini.TeacherResult
import com.miguelaetxio.mia2f.data.study.ConceptError
import com.miguelaetxio.mia2f.data.study.ConceptErrorDao
import com.miguelaetxio.mia2f.data.study.Exercise
import com.miguelaetxio.mia2f.data.study.ExerciseDao
import com.miguelaetxio.mia2f.data.study.StudyPlanner
import com.miguelaetxio.mia2f.data.study.StudySession
import com.miguelaetxio.mia2f.data.study.StudySessionDao
import com.miguelaetxio.mia2f.data.study.WritingSlipPolicy
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * What the class screen shows.
 * ---
 * Lo que muestra la pantalla de clase.
 */
sealed class LessonState {
    data class Loading(val message: String) : LessonState()

    data class Failed(
        val message: String,
        val isOffline: Boolean,
    ) : LessonState()

    data class Working(
        val unitTitle: String,
        val number: Int,
        val total: Int,
        val conceptTitle: String,
        val prompt: String,
        val correction: AnswerCorrection?,
        val isCorrecting: Boolean,
        val message: String?,
        val isOffline: Boolean,
    ) : LessonState()

    data class Finished(
        val unitTitle: String,
        val kind: String,
        val correct: Int,
        val total: Int,
        val errors: List<String>,
    ) : LessonState()
}

/**
 * Runs one class: plans the unit, gets the exercises from Gemini,
 * saves each correction in Room as soon as it arrives, and closes the
 * class at the end.
 * ---
 * Lleva una clase: planifica la unidad, pide los ejercicios a Gemini,
 * guarda cada corrección en Room en cuanto llega y cierra la clase al
 * final.
 */
@HiltViewModel
class LessonViewModel @Inject constructor(
    private val courseRepository: CourseRepository,
    private val studyPlanner: StudyPlanner,
    private val geminiRepository: GeminiRepository,
    private val studySessionDao: StudySessionDao,
    private val exerciseDao: ExerciseDao,
    private val conceptErrorDao: ConceptErrorDao,
    private val progressBackupRepository: ProgressBackupRepository,
    private val writingSlipPolicy: WritingSlipPolicy,
) : ViewModel() {

    private val _state =
        MutableStateFlow<LessonState>(LessonState.Loading(PLANNING))
    val state: StateFlow<LessonState> = _state.asStateFlow()

    private var unit: CourseUnit? = null
    private var sessionId: Long? = null
    private var exercises: List<Exercise> = emptyList()
    private var current = 0
    private val corrections = mutableMapOf<Int, AnswerCorrection>()
    private var lastAnswer: String? = null
    private var started = false
    private var kind = StudySession.KIND_LESSON

    /**
     * Starts the class once. kind is a StudySession kind: a lesson, a
     * unit exam (one exercise per concept, passed with 80 % right,
     * see Grade) or a review (one exercise per concept to review).
     * ---
     * Empieza la clase una sola vez. kind es un tipo de StudySession:
     * una clase, un examen de unidad (un ejercicio por concepto,
     * aprobado con un 80 % de aciertos, ver Grade) o una prueba de
     * repaso (un ejercicio por concepto que repasar).
     */
    fun start(kind: String) {
        if (started) return
        started = true
        this.kind = kind
        load()
    }

    /**
     * Retries what failed: starting the class or the last correction.
     * ---
     * Reintenta lo que falló: empezar la clase o la última corrección.
     */
    fun retry() {
        val answer = lastAnswer
        if (sessionId == null) load() else if (answer != null) {
            submit(answer)
        }
    }

    private fun load() {
        viewModelScope.launch {
            _state.value = LessonState.Loading(PLANNING)
            val course = courseRepository.course.value
            if (course == null) {
                _state.value = LessonState.Failed(
                    "No hay temario guardado todavía.", isOffline = false,
                )
                return@launch
            }
            val result: TeacherResult<List<GeneratedExercise>>
            val planned: CourseUnit
            if (kind == StudySession.KIND_REVIEW) {
                planned = studyPlanner.planReview(course) ?: run {
                    _state.value = LessonState.Failed(
                        "Todavía no hay conceptos trabajados que repasar.",
                        isOffline = false,
                    )
                    return@launch
                }
                _state.value =
                    LessonState.Loading("Preparando la prueba de repaso…")
                result = geminiRepository.generateReview(planned.concepts)
            } else {
                val plan = studyPlanner.plan(course) ?: run {
                    _state.value = LessonState.Failed(
                        "El temario no tiene unidades.", isOffline = false,
                    )
                    return@launch
                }
                planned = plan.unit
                val isTest = kind == StudySession.KIND_TEST
                _state.value = LessonState.Loading(
                    (if (isTest) "Preparando el examen de la unidad " else
                        "Preparando los ejercicios de la unidad ") +
                        "${planned.number}: ${planned.title}…"
                )
                result = if (isTest) {
                    geminiRepository.generateTest(planned)
                } else {
                    geminiRepository.generateExercises(
                        planned, plan.progressSummary,
                    )
                }
            }
            when (result) {
                is TeacherResult.Success -> begin(planned, result.value)
                is TeacherResult.Error -> _state.value =
                    LessonState.Failed(result.message, isOffline = false)
                TeacherResult.Offline -> _state.value = LessonState.Failed(
                    "Sin conexión: la clase necesita Internet para " +
                        "hablar con Gemini.",
                    isOffline = true,
                )
            }
        }
    }

    private suspend fun begin(
        courseUnit: CourseUnit,
        generated: List<GeneratedExercise>,
    ) {
        val id = studySessionDao.insert(
            StudySession(
                unitId = courseUnit.id,
                startedAt = System.currentTimeMillis(),
                kind = kind,
            )
        )
        val rows = generated.mapIndexed { index, exercise ->
            Exercise(
                sessionId = id,
                position = index + 1,
                conceptId = exercise.conceptId,
                prompt = exercise.prompt,
            )
        }
        val ids = exerciseDao.insertAll(rows)
        unit = courseUnit
        sessionId = id
        exercises = rows.mapIndexed { index, row -> row.copy(id = ids[index]) }
        current = 0
        showCurrent(isCorrecting = false, message = null, isOffline = false)
    }

    /**
     * Sends the answer to the current exercise for correction.
     * ---
     * Envía a corregir la respuesta al ejercicio actual.
     */
    fun submit(answer: String) {
        val courseUnit = unit ?: return
        val exercise = exercises.getOrNull(current) ?: return
        val text = answer.trim()
        if (text.isEmpty() || current in corrections) return
        lastAnswer = text
        showCurrent(isCorrecting = true, message = null, isOffline = false)
        viewModelScope.launch {
            when (
                val result = geminiRepository.correctAnswer(
                    courseUnit,
                    GeneratedExercise(exercise.conceptId, exercise.prompt),
                    text,
                )
            ) {
                is TeacherResult.Success -> save(
                    exercise,
                    text,
                    writingSlipPolicy.apply(exercise, result.value),
                )
                is TeacherResult.Error -> showCurrent(
                    isCorrecting = false,
                    message = result.message,
                    isOffline = false,
                )
                TeacherResult.Offline -> showCurrent(
                    isCorrecting = false,
                    message = "Sin conexión: la respuesta se corregirá " +
                        "cuando vuelva Internet. Pulsa «Reintentar».",
                    isOffline = true,
                )
            }
        }
    }

    private suspend fun save(
        exercise: Exercise,
        answer: String,
        correction: AnswerCorrection,
    ) {
        val saved = exercise.copy(
            studentAnswer = answer,
            correction = "**Corrección:** ${correction.correctedAnswer}" +
                "\n\n${correction.explanation}",
            isCorrect = correction.isCorrect,
        )
        exerciseDao.update(saved)
        conceptErrorDao.insertAll(
            correction.errors.map {
                ConceptError(
                    sessionId = exercise.sessionId,
                    exerciseId = exercise.id,
                    conceptId = it.conceptId,
                    description = it.description,
                )
            }
        )
        exercises = exercises.map { if (it.id == saved.id) saved else it }
        corrections[current] = correction
        lastAnswer = null
        showCurrent(isCorrecting = false, message = null, isOffline = false)
    }

    /**
     * Moves to the next exercise, or closes the class after the last.
     * ---
     * Pasa al siguiente ejercicio, o cierra la clase tras el último.
     */
    fun next() {
        if (current !in corrections) return
        if (current + 1 < exercises.size) {
            current += 1
            showCurrent(
                isCorrecting = false, message = null, isOffline = false,
            )
        } else {
            finish()
        }
    }

    private fun finish() {
        val id = sessionId ?: return
        val courseUnit = unit ?: return
        viewModelScope.launch {
            studySessionDao.finish(id, System.currentTimeMillis())
            // La copia la hace el inicio en cuanto se vuelve a él.
            // ---
            // The home screen makes the copy as soon as it shows up.
            progressBackupRepository.markPending()
            val titleOf = courseUnit.concepts.associate { it.id to it.title }
            _state.value = LessonState.Finished(
                unitTitle = heading(courseUnit),
                kind = kind,
                correct = corrections.values.count { it.isCorrect },
                total = exercises.size,
                errors = corrections.values.flatMap { it.errors }.map {
                    "${titleOf[it.conceptId] ?: it.conceptId}: " +
                        it.description
                },
            )
        }
    }

    private fun showCurrent(
        isCorrecting: Boolean,
        message: String?,
        isOffline: Boolean,
    ) {
        val courseUnit = unit ?: return
        val exercise = exercises.getOrNull(current) ?: return
        _state.value = LessonState.Working(
            unitTitle = heading(courseUnit),
            number = current + 1,
            total = exercises.size,
            conceptTitle = courseUnit.concepts
                .firstOrNull { it.id == exercise.conceptId }?.title
                ?: exercise.conceptId,
            prompt = exercise.prompt,
            correction = corrections[current],
            isCorrecting = isCorrecting,
            message = message,
            isOffline = isOffline,
        )
    }

    private fun heading(courseUnit: CourseUnit): String =
        if (courseUnit.id == StudySession.REVIEW_UNIT_ID) {
            courseUnit.title
        } else {
            "Unidad ${courseUnit.number}: ${courseUnit.title}"
        }

    private companion object {
        const val PLANNING = "Preparando la clase…"
    }
}
