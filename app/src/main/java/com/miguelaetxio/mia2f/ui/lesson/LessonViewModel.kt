package com.miguelaetxio.mia2f.ui.lesson

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.miguelaetxio.mia2f.data.backup.ProgressBackupRepository
import com.miguelaetxio.mia2f.data.content.BankCorrector
import com.miguelaetxio.mia2f.data.content.BankExercise
import com.miguelaetxio.mia2f.data.content.BankLessonBuilder
import com.miguelaetxio.mia2f.data.content.BankPicker
import com.miguelaetxio.mia2f.data.content.ContentRepository
import com.miguelaetxio.mia2f.data.course.Course
import com.miguelaetxio.mia2f.data.course.CourseLanguage
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.data.course.CourseUnit
import com.miguelaetxio.mia2f.data.gemini.AnswerCorrection
import com.miguelaetxio.mia2f.data.gemini.GeminiRepository
import com.miguelaetxio.mia2f.data.gemini.GeneratedExercise
import com.miguelaetxio.mia2f.data.gemini.TeacherResult
import com.miguelaetxio.mia2f.data.log.AppLog
import com.miguelaetxio.mia2f.data.log.LogArea
import com.miguelaetxio.mia2f.data.study.ConceptError
import com.miguelaetxio.mia2f.data.study.ConceptErrorDao
import com.miguelaetxio.mia2f.data.study.Exercise
import com.miguelaetxio.mia2f.data.study.ExerciseDao
import com.miguelaetxio.mia2f.data.study.ConceptProgressCalculator
import com.miguelaetxio.mia2f.data.study.SkillBlock
import com.miguelaetxio.mia2f.data.study.SkillPlanner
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
        val isResumed: Boolean = false,
        // Las 4 opciones, ya barajadas, si es de elegir (H15); null si
        // se responde escribiendo.
        // ---
        // The 4 options, already shuffled, if it is a choice (H15);
        // null if answered by writing.
        val options: List<String>? = null,
    ) : LessonState()

    /**
     * End of a class, or of a practice round when isRoundEnd (the
     * practice stays open: another round or finish). roundCorrect and
     * roundTotal are those of the last round; correct and total, of
     * the whole session.
     * ---
     * Fin de una clase, o de una ronda de práctica si isRoundEnd (la
     * práctica sigue abierta: otra ronda o terminar). roundCorrect y
     * roundTotal son los de la última ronda; correct y total, los de
     * toda la sesión.
     */
    data class Finished(
        val unitTitle: String,
        val kind: String,
        val correct: Int,
        val total: Int,
        val errors: List<String>,
        val isRoundEnd: Boolean = false,
        val roundCorrect: Int = 0,
        val roundTotal: Int = 0,
        val nextSkill: SkillBlock? = null,
    ) : LessonState()
}

/**
 * Runs one class: plans the unit, takes the exercises from the
 * miCursos bank and corrects them on the phone (H15), or from Gemini
 * while a unit has no bank yet; saves each correction in Room as soon
 * as it arrives, and closes the class at the end.
 * ---
 * Lleva una clase: planifica la unidad, toma los ejercicios del banco
 * de miCursos y los corrige en el móvil (H15), o de Gemini mientras
 * una unidad no tenga banco; guarda cada corrección en Room en cuanto
 * llega y cierra la clase al final.
 */
@HiltViewModel
class LessonViewModel @Inject constructor(
    private val courseRepository: CourseRepository,
    private val studyPlanner: StudyPlanner,
    private val conceptProgressCalculator: ConceptProgressCalculator,
    private val geminiRepository: GeminiRepository,
    private val studySessionDao: StudySessionDao,
    private val exerciseDao: ExerciseDao,
    private val conceptErrorDao: ConceptErrorDao,
    private val progressBackupRepository: ProgressBackupRepository,
    private val writingSlipPolicy: WritingSlipPolicy,
    private val skillPlanner: SkillPlanner,
    private val bankLessonBuilder: BankLessonBuilder,
    private val contentRepository: ContentRepository,
) : ViewModel() {

    private val _state =
        MutableStateFlow<LessonState>(LessonState.Loading(PLANNING))
    val state: StateFlow<LessonState> = _state.asStateFlow()

    /**
     * Course language in Spanish ("francés"), for the answer field.
     * ---
     * Idioma del curso en castellano («francés»), para el campo de
     * respuesta.
     */
    val languageName: String
        get() = CourseLanguage.of(courseRepository.course.value).name

    private var unit: CourseUnit? = null
    private var sessionId: Long? = null
    private var exercises: List<Exercise> = emptyList()
    private var current = 0
    private val corrections = mutableMapOf<Int, AnswerCorrection>()
    private var lastAnswer: String? = null
    private var started = false
    private var kind = StudySession.KIND_LESSON
    private var isResumed = false
    private var practiceIds: List<String> = emptyList()

    // Ejercicios del banco de la sesión, por id, y el orden barajado de
    // las opciones de cada posición (para que no cambie al redibujar).
    // ---
    // Bank exercises of the session, by id, and the shuffled option
    // order of each position (so it does not change on redraw).
    private var bank: Map<String, BankExercise> = emptyMap()
    private val optionOrder = mutableMapOf<Int, List<String>>()

    // Extensión pedida en la redacción en curso (H15).
    // ---
    // Length asked for in the current writing task (H15).
    private var writingWords: IntRange? = null

    // Índice del primer ejercicio de la ronda de práctica en curso.
    // ---
    // Index of the first exercise of the current practice round.
    private var roundStart = 0
    private var isRoundRequested = false

    /**
     * Starts the class once. kind is a StudySession kind: a lesson, a
     * unit exam (one exercise per concept, passed with 80 % right,
     * see Grade) or a review (one exercise per concept to review).
     * ---
     * Empieza la clase una sola vez. kind es un tipo de StudySession:
     * una clase, un examen de unidad (un ejercicio por concepto,
     * aprobado con un 80 % de aciertos, ver Grade) o una prueba de
     * repaso (un ejercicio por concepto que repasar). Con
     * KIND_PRACTICE, practiceConceptIds son los conceptos elegidos
     * para la práctica libre (S4, H10).
     */
    fun start(kind: String, practiceConceptIds: List<String> = emptyList()) {
        if (started) return
        started = true
        this.kind = kind
        practiceIds = practiceConceptIds
        load()
    }

    /**
     * Retries what failed: starting the class or the last correction.
     * ---
     * Reintenta lo que falló: empezar la clase o la última corrección.
     */
    fun retry() {
        val answer = lastAnswer
        when {
            sessionId == null -> load()
            isRoundRequested -> nextRound()
            answer != null -> submit(answer)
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
            // Decisión de Miguel Ángel (S4): si se salió a mitad, la
            // clase se retoma donde se dejó.
            // ---
            // Miguel Ángel's decision (S4): a class left halfway is
            // resumed where it was left.
            val pending = studySessionDao.latestUnfinished(kind, course.id)
            if (pending != null && resume(course, pending)) return@launch
            if (isWriting) {
                beginWriting(course)
                return@launch
            }
            val result: TeacherResult<List<GeneratedExercise>>
            val planned: CourseUnit
            if (kind == StudySession.KIND_PRACTICE) {
                planned = practiceUnit(course) ?: run {
                    _state.value = LessonState.Failed(
                        "No hay conceptos elegidos para practicar.",
                        isOffline = false,
                    )
                    return@launch
                }
                _state.value =
                    LessonState.Loading("Preparando la práctica…")
                if (beginFromBank(course, planned)) return@launch
                result = geminiRepository.generatePractice(
                    planned.concepts, emptyList(),
                )
            } else if (kind == StudySession.KIND_REVIEW) {
                planned = studyPlanner.planReview(course) ?: run {
                    _state.value = LessonState.Failed(
                        "Todavía no hay conceptos trabajados que repasar.",
                        isOffline = false,
                    )
                    return@launch
                }
                _state.value =
                    LessonState.Loading("Preparando la prueba de repaso…")
                if (beginFromBank(course, planned)) return@launch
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
                // Siempre las cuatro destrezas (Miguel Ángel, S4): sin
                // atajos al examen.
                // ---
                // Always the four skills (Miguel Ángel, S4): no
                // shortcut to the exam.
                val examUnit = conceptProgressCalculator.examReadyUnit(course)
                if (isTest && examUnit?.id != planned.id) {
                    _state.value = LessonState.Failed(
                        "El examen de la unidad solo se puede hacer tras " +
                            "practicar todos sus conceptos y las cuatro " +
                            "destrezas, con la última clase aprobada.",
                        isOffline = false,
                    )
                    return@launch
                }
                _state.value = LessonState.Loading(
                    (if (isTest) "Preparando el examen de la unidad " else
                        "Preparando los ejercicios de la unidad ") +
                        "${planned.number}: ${planned.title}…"
                )
                if (beginFromBank(course, planned)) return@launch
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

    private val isWriting: Boolean
        get() = kind == StudySession.KIND_WRITING ||
            kind == StudySession.KIND_EXAM_WRITING

    /**
     * Writing (H15): one task of the planned unit from the bank, at
     * random without repeating until all are used; exam tasks for the
     * exam part. While the unit has no task, a generic one from its
     * goals. Corrected by Gemini.
     * ---
     * Redacción (H15): una tarea de la unidad planificada del banco, al
     * azar sin repetir hasta usarlas todas; las de examen para la parte
     * del examen. Mientras la unidad no tenga tareas, una genérica a
     * partir de sus objetivos. La corrige Gemini.
     */
    private suspend fun beginWriting(course: Course) {
        val plan = studyPlanner.plan(course) ?: run {
            _state.value = LessonState.Failed(
                "El temario no tiene unidades.", isOffline = false,
            )
            return
        }
        val planned = plan.unit
        val isExam = kind == StudySession.KIND_EXAM_WRITING
        if (isExam && conceptProgressCalculator.examReadyUnit(course)?.id !=
            planned.id
        ) {
            _state.value = LessonState.Failed(
                "Esta parte del examen solo se puede hacer cuando el " +
                    "examen de la unidad está disponible.",
                isOffline = false,
            )
            return
        }
        val tasks = contentRepository.unit(course, planned.id)?.writing
            .orEmpty()
            .filter { (it.exam == true) == isExam }
        val task = if (tasks.isEmpty()) null else {
            val id = BankPicker.pick(
                tasks.map { it.id }, exerciseDao.bankUses(course.id), 1,
            ).first()
            tasks.first { it.id == id }
        }
        val words = task?.let { it.minWords..it.maxWords }
            ?: GENERIC_MIN_WORDS..GENERIC_MAX_WORDS
        writingWords = words
        val text = task?.prompt ?: (
            "Escribe un texto en $languageName sobre esta situación: " +
                (planned.canDo.firstOrNull()?.text ?: planned.title) + "."
            )
        begin(
            planned,
            listOf(
                GeneratedExercise(
                    task?.conceptIds?.firstOrNull()
                        ?: planned.concepts.first().id,
                    "$text\n\n_Entre ${words.first} y ${words.last} " +
                        "palabras._",
                )
            ),
            task?.let { listOf(it.id) },
        )
    }

    // Con banco, la sesión empieza sin esperar a Gemini (H15).
    // ---
    // With a bank, the session starts without waiting for Gemini (H15).
    private suspend fun beginFromBank(
        course: Course,
        courseUnit: CourseUnit,
    ): Boolean {
        val picked = bankLessonBuilder.build(course, courseUnit, kind)
            ?: return false
        bank = picked.associateBy { it.id }
        begin(
            courseUnit,
            picked.map { GeneratedExercise(it.conceptId, it.prompt) },
            picked.map { it.id },
        )
        return true
    }

    private suspend fun begin(
        courseUnit: CourseUnit,
        generated: List<GeneratedExercise>,
        bankIds: List<String>? = null,
    ) {
        val id = studySessionDao.insert(
            StudySession(
                unitId = courseUnit.id,
                startedAt = System.currentTimeMillis(),
                courseId = courseRepository.activeCourseId.value,
                kind = kind,
            )
        )
        val rows = generated.mapIndexed { index, exercise ->
            Exercise(
                sessionId = id,
                position = index + 1,
                conceptId = exercise.conceptId,
                prompt = exercise.prompt,
                bankId = bankIds?.getOrNull(index),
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
     * Resumes an unfinished class at its first unanswered exercise
     * (or closes it if all are answered). False if it is not resumed:
     * no exercises, or a class or exam of a unit other than the one
     * the planner would choose now (old abandoned classes).
     * ---
     * Retoma una clase sin terminar en su primer ejercicio sin
     * responder (o la cierra si están todos respondidos). False si no
     * se retoma: sin ejercicios, o clase o examen de una unidad
     * distinta de la que elegiría ahora el planificador (clases
     * antiguas abandonadas).
     */
    private suspend fun resume(
        course: Course,
        session: StudySession,
    ): Boolean {
        val rows = exerciseDao.bySession(session.id)
        if (rows.isEmpty()) return false
        val courseUnit = if (kind == StudySession.KIND_PRACTICE) {
            // Solo si sus conceptos están entre los elegidos ahora.
            // ---
            // Only if its concepts are among the ones chosen now.
            if (rows.any { it.conceptId !in practiceIds }) return false
            practiceUnit(course) ?: return false
        } else if (kind == StudySession.KIND_REVIEW) {
            val ids = rows.map { it.conceptId }.toSet()
            CourseUnit(
                id = StudySession.REVIEW_UNIT_ID,
                number = 0,
                title = "Prueba de repaso",
                canDo = emptyList(),
                concepts = course.units
                    .sortedBy { it.number }
                    .flatMap { it.concepts }
                    .filter { it.id in ids },
            )
        } else {
            studyPlanner.plan(course)?.unit
                ?.takeIf { it.id == session.unitId }
                ?: return false
        }
        val bankConcepts = rows.filter { it.bankId != null }
            .map { it.conceptId }
        if (bankConcepts.isNotEmpty()) {
            bank = bankLessonBuilder.bankFor(course, bankConcepts)
        }
        unit = courseUnit
        sessionId = session.id
        exercises = rows
        isResumed = true
        AppLog.log(
            LogArea.STUDY,
            "Clase ${session.id} ($kind) retomada: " +
                "${rows.count { it.isCorrect != null }}/${rows.size} " +
                "respondidos",
        )
        val firstPending = rows.indexOfFirst { it.isCorrect == null }
        // Las rondas de práctica son de PRACTICE_ROUND ejercicios.
        // ---
        // Practice rounds have PRACTICE_ROUND exercises.
        roundStart = ((if (firstPending == -1) rows.size - 1 else
            firstPending) / PRACTICE_ROUND) * PRACTICE_ROUND
        if (firstPending == -1) {
            current = rows.size - 1
            if (kind == StudySession.KIND_PRACTICE) showRoundEnd() else {
                finish()
            }
        } else {
            current = firstPending
            showCurrent(
                isCorrecting = false, message = null, isOffline = false,
            )
        }
        return true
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
        val fromBank = exercise.bankId?.let { bank[it] }
        if (fromBank != null) {
            // Corrección en el móvil, sin red (H15).
            // ---
            // Correction on the phone, no network (H15).
            val correction = if (fromBank.isChoice) {
                BankCorrector.correctChoice(
                    fromBank.conceptId, fromBank.options.orEmpty(), text,
                )
            } else {
                BankCorrector.correctGap(fromBank, text)
            }
            viewModelScope.launch {
                save(
                    exercise, text,
                    writingSlipPolicy.apply(exercise, correction),
                )
            }
            return
        }
        viewModelScope.launch {
            when (
                val result = geminiRepository.correctAnswer(
                    courseUnit,
                    GeneratedExercise(exercise.conceptId, exercise.prompt),
                    text,
                    writingWords = if (isWriting) {
                        writingWords
                            ?: GENERIC_MIN_WORDS..GENERIC_MAX_WORDS
                    } else {
                        null
                    },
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
            isResumed = false
            showCurrent(
                isCorrecting = false, message = null, isOffline = false,
            )
        } else if (kind == StudySession.KIND_PRACTICE) {
            showRoundEnd()
        } else {
            finish()
        }
    }

    /**
     * Free practice: asks for another round that insists on the errors
     * of the last one, and appends it to the same session.
     * ---
     * Práctica libre: pide otra ronda que insiste en los errores de la
     * anterior y la añade a la misma sesión.
     */
    fun nextRound() {
        val id = sessionId ?: return
        val courseUnit = unit ?: return
        isRoundRequested = true
        viewModelScope.launch {
            _state.value = LessonState.Loading("Preparando otra ronda…")
            val roundIds = exercises.drop(roundStart).map { it.id }.toSet()
            val roundErrors = conceptErrorDao.bySession(id)
                .filter { it.exerciseId in roundIds }
            val focus = roundErrors.map { it.description }
            val course = courseRepository.course.value
            val picked = course?.let {
                bankLessonBuilder.build(
                    it, courseUnit, kind,
                    focus = roundErrors.map { e -> e.conceptId }.toSet(),
                    exclude = exercises.mapNotNull { e -> e.bankId }.toSet(),
                )
            }
            if (picked != null) {
                bank = bank + picked.associateBy { it.id }
                appendRound(
                    id,
                    picked.map { GeneratedExercise(it.conceptId, it.prompt) },
                    picked.map { it.id },
                )
                return@launch
            }
            when (
                val result = geminiRepository.generatePractice(
                    courseUnit.concepts, focus,
                )
            ) {
                is TeacherResult.Success -> appendRound(id, result.value, null)
                is TeacherResult.Error -> _state.value =
                    LessonState.Failed(result.message, isOffline = false)
                TeacherResult.Offline -> _state.value = LessonState.Failed(
                    "Sin conexión: la práctica necesita Internet para " +
                        "hablar con Gemini.",
                    isOffline = true,
                )
            }
        }
    }

    private suspend fun appendRound(
        id: Long,
        generated: List<GeneratedExercise>,
        bankIds: List<String>?,
    ) {
        val first = exercises.size
        val rows = generated.mapIndexed { index, exercise ->
            Exercise(
                sessionId = id,
                position = first + index + 1,
                conceptId = exercise.conceptId,
                prompt = exercise.prompt,
                bankId = bankIds?.getOrNull(index),
            )
        }
        val ids = exerciseDao.insertAll(rows)
        exercises = exercises + rows.mapIndexed { index, row ->
            row.copy(id = ids[index])
        }
        isRoundRequested = false
        isResumed = false
        roundStart = first
        current = first
        showCurrent(isCorrecting = false, message = null, isOffline = false)
    }

    /**
     * Free practice: closes the session.
     * ---
     * Práctica libre: cierra la sesión.
     */
    fun endPractice() {
        finish()
    }

    private fun showRoundEnd() {
        val id = sessionId ?: return
        val courseUnit = unit ?: return
        viewModelScope.launch {
            val saved = exerciseDao.bySession(id)
            val round = saved.drop(roundStart)
            val roundIds = round.map { it.id }.toSet()
            val titleOf = courseUnit.concepts.associate { it.id to it.title }
            _state.value = LessonState.Finished(
                unitTitle = heading(courseUnit),
                kind = kind,
                correct = saved.count { it.isCorrect == true },
                total = saved.size,
                errors = conceptErrorDao.bySession(id)
                    .filter { it.exerciseId in roundIds }
                    .map {
                        "${titleOf[it.conceptId] ?: it.conceptId}: " +
                            it.description
                    },
                isRoundEnd = true,
                roundCorrect = round.count { it.isCorrect == true },
                roundTotal = round.size,
            )
        }
    }

    /**
     * Pseudo-unit with the concepts chosen for free practice, in
     * course order. Null if none of them is in the course.
     * ---
     * Pseudo-unidad con los conceptos elegidos para la práctica libre,
     * en el orden del temario. Null si ninguno está en el temario.
     */
    private fun practiceUnit(course: Course): CourseUnit? {
        val concepts = course.units
            .sortedBy { it.number }
            .flatMap { it.concepts }
            .filter { it.id in practiceIds }
        if (concepts.isEmpty()) return null
        return CourseUnit(
            id = StudySession.PRACTICE_UNIT_ID,
            number = 0,
            title = "Práctica libre",
            canDo = emptyList(),
            concepts = concepts,
        )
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
            // Desde Room, para contar también lo hecho antes de
            // retomar la clase.
            // ---
            // From Room, so what was done before resuming also counts.
            val saved = exerciseDao.bySession(id)
            _state.value = LessonState.Finished(
                unitTitle = heading(courseUnit),
                kind = kind,
                correct = saved.count { it.isCorrect == true },
                total = saved.size,
                errors = conceptErrorDao.bySession(id).map {
                    "${titleOf[it.conceptId] ?: it.conceptId}: " +
                        it.description
                },
                // Tras la escritura, el bloque de destreza de la clase
                // (S4, H09).
                // ---
                // After writing, the skill block of the class (S4, H09).
                nextSkill = if (kind == StudySession.KIND_LESSON) {
                    skillPlanner.choose(courseUnit.id)
                } else {
                    null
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
            isResumed = isResumed,
            options = exercise.bankId?.let { bank[it] }
                ?.takeIf { it.isChoice }
                ?.let { choice ->
                    optionOrder.getOrPut(current) {
                        BankPicker.shuffleOptions(choice.options.orEmpty())
                            .map { it.text }
                    }
                },
        )
    }

    private fun heading(courseUnit: CourseUnit): String =
        if (courseUnit.id == StudySession.REVIEW_UNIT_ID ||
            courseUnit.id == StudySession.PRACTICE_UNIT_ID
        ) {
            courseUnit.title
        } else {
            "Unidad ${courseUnit.number}: ${courseUnit.title}"
        }

    private companion object {
        const val PLANNING = "Preparando la clase…"
        const val PRACTICE_ROUND = 10

        // Extensión de la tarea genérica, mientras la unidad no tenga
        // tareas en el banco (redacción breve de A2).
        // ---
        // Length of the generic task, while the unit has no task in the
        // bank (short A2 writing).
        const val GENERIC_MIN_WORDS = 40
        const val GENERIC_MAX_WORDS = 60
    }
}
