package com.miguelaetxio.mia2f.data.study

import com.miguelaetxio.mia2f.data.access.AccessRepository
import com.miguelaetxio.mia2f.data.course.Course
import com.miguelaetxio.mia2f.data.course.CourseUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Where the student stands on one course concept.
 * ---
 * En qué punto está el alumno en un concepto del curso.
 */
enum class ConceptStatus {
    /** Never answered correctly. / Nunca acertado. */
    NOT_WORKED,

    /** Answered correctly, no error ever. / Acertado, sin ningún error. */
    CORRECT,

    /** Has errors, not yet cleared. / Con errores, aún sin superar. */
    WATCHED,

    /** Errors cleared. / Errores superados. */
    PASSED,
}

/**
 * State of one concept, with its most recent errors (newest first).
 * ---
 * Estado de un concepto, con sus errores más recientes (el último
 * primero).
 */
data class ConceptProgress(
    val conceptId: String,
    val status: ConceptStatus,
    val recentErrors: List<String>,
)

/**
 * Gives every course concept its state with the FrancaisA2 criterion:
 * an error is only cleared when, after the last class with an error
 * on that concept, the concept was answered correctly without errors
 * in at least two different classes. A passed unit exam (80 %, S4)
 * clears the concepts of its unit from then on, except those with an
 * error in that test or in a later class.
 * ---
 * Da a cada concepto del curso su estado con el criterio de
 * FrancaisA2: un error solo se supera cuando, después de la última
 * clase con error de ese concepto, se acertó sin error en al menos dos
 * clases distintas. Un examen de unidad aprobado (80 %, S4) da por
 * superados los conceptos de su unidad desde entonces, salvo los que
 * tengan un error en ese test o en una clase posterior.
 */
@Singleton
class ConceptProgressCalculator @Inject constructor(
    private val exerciseDao: ExerciseDao,
    private val conceptErrorDao: ConceptErrorDao,
    private val accessRepository: AccessRepository,
) {

    // Sin IA (BÁSICA), ni redacción ni expresión oral cuentan (H15).
    // ---
    // Without AI (BASIC), neither writing nor speaking count (H15).
    private val hasAi: Boolean
        get() = accessRepository.tier.hasAi

    /**
     * State of every concept of the course, keyed by concept id.
     * ---
     * Estado de cada concepto del curso, por identificador.
     */
    suspend fun calculate(course: Course): Map<String, ConceptProgress> =
        compute(
            course,
            exerciseDao.outcomes(course.id),
            conceptErrorDao.allForProgress(course.id),
        )

    /**
     * Ids of the units already passed (see passedUnits).
     * ---
     * Identificadores de las unidades ya superadas (ver passedUnits).
     */
    suspend fun passedUnitIds(course: Course): Set<String> =
        passedUnits(course, exerciseDao.outcomes(course.id), hasAi)

    /**
     * The unit whose exam is due (see examReadyUnit), or null.
     * ---
     * La unidad cuyo examen ya toca (ver examReadyUnit), o null.
     */
    suspend fun examReadyUnit(course: Course): CourseUnit? =
        examReadyUnit(course, exerciseDao.outcomes(course.id), hasAi)

    /**
     * Exam parts already passed (see examPartsPassed).
     * ---
     * Partes de examen ya aprobadas (ver examPartsPassed).
     */
    suspend fun examPartsPassed(course: Course): Set<Pair<String, String>> =
        examPartsPassed(exerciseDao.outcomes(course.id), hasAi)

    companion object {

        const val CLEAN_SESSIONS_TO_PASS = 2
        const val RECENT_ERRORS_PER_CONCEPT = 3

        /**
         * Pure calculation. Class ids grow with time, so a higher id
         * means a later class.
         * ---
         * Cálculo puro. Los identificadores de clase crecen con el
         * tiempo: un id mayor es una clase posterior.
         */
        fun compute(
            course: Course,
            outcomes: List<ExerciseOutcome>,
            errors: List<ConceptError>,
        ): Map<String, ConceptProgress> {
            val errorsByConcept = errors.groupBy { it.conceptId }
            val correctByConcept = outcomes
                .filter { it.isCorrect == true }
                .groupBy({ it.conceptId }, { it.sessionId })
            val lastPassedTestOfUnit = outcomes
                .filter { it.kind == StudySession.KIND_TEST }
                .groupBy { it.sessionId }
                .filterValues { rows ->
                    rows.all { it.isCorrect != null } &&
                        Grade.of(
                            rows.map { it.isCorrect },
                            Grade.EXAM_PASS_PERCENT,
                        ).isPassed
                }
                .map { (sessionId, rows) -> rows.first().unitId to sessionId }
                .groupBy({ it.first }, { it.second })
                .mapValues { (_, ids) -> ids.max() }
            return course.units.flatMap { unit ->
                val passedTest = lastPassedTestOfUnit[unit.id]
                unit.concepts.map { concept ->
                    val conceptErrors = errorsByConcept[concept.id].orEmpty()
                    val correctSessions =
                        correctByConcept[concept.id].orEmpty().toSet()
                    val lastError = conceptErrors.maxOfOrNull { it.sessionId }
                    val status = when {
                        passedTest != null &&
                            (lastError == null || lastError < passedTest) ->
                            ConceptStatus.PASSED
                        lastError == null && correctSessions.isEmpty() ->
                            ConceptStatus.NOT_WORKED
                        lastError == null -> ConceptStatus.CORRECT
                        correctSessions.count { it > lastError } >=
                            CLEAN_SESSIONS_TO_PASS -> ConceptStatus.PASSED
                        else -> ConceptStatus.WATCHED
                    }
                    concept.id to ConceptProgress(
                        conceptId = concept.id,
                        status = status,
                        recentErrors = conceptErrors
                            .sortedByDescending { it.id }
                            .take(RECENT_ERRORS_PER_CONCEPT)
                            .map { it.description },
                    )
                }
            }.toMap()
        }

        /**
         * Units passed with Miguel Ángel's S4 rule: a unit is passed
         * when each of the four exam parts (written, reading,
         * listening, speaking) has a finished attempt with 80 %; a
         * failed part is retaken alone. A unit before one that already
         * has answered classes also counts as passed: from S4 on that
         * only happens after its exam, and it keeps the progress made
         * under the earlier rules. A session counts as finished when
         * all its exercises are answered.
         * ---
         * Unidades superadas con la regla de Miguel Ángel de S4: una
         * unidad se supera cuando cada una de las cuatro partes del
         * examen (escrita, lectura, escucha, pronunciación) tiene un
         * intento terminado con un 80 %; una parte suspendida se
         * repite sola. Una unidad anterior a otra que ya tiene clases
         * respondidas también cuenta como superada: desde S4 eso solo
         * ocurre tras su examen, y así se conserva el avance hecho con
         * las reglas anteriores. Una sesión cuenta como terminada
         * cuando tiene todos sus ejercicios respondidos.
         */
        fun passedUnits(
            course: Course,
            outcomes: List<ExerciseOutcome>,
            hasAi: Boolean = true,
        ): Set<String> {
            val passedParts = examPartsPassed(outcomes, hasAi)
            val numberOf = course.units.associate { it.id to it.number }
            val furthestLesson = outcomes
                .filter {
                    it.kind == StudySession.KIND_LESSON &&
                        it.isCorrect != null
                }
                .mapNotNull { numberOf[it.unitId] }
                .maxOrNull() ?: 0
            val legacy = legacyPassedUnits(outcomes)
            return course.units
                .filter { unit ->
                    StudySession.examParts(hasAi).all { (kind, _) ->
                        (unit.id to kind) in passedParts
                    } || unit.id in legacy || unit.number < furthestLesson
                }
                .map { it.id }
                .toSet()
        }

        /**
         * Exam parts passed (80 %), as (unit id, kind) pairs.
         * ---
         * Partes de examen aprobadas (80 %), como pares (unidad, tipo).
         */
        fun examPartsPassed(
            outcomes: List<ExerciseOutcome>,
            hasAi: Boolean = true,
        ): Set<Pair<String, String>> =
            StudySession.examParts(hasAi).flatMap { (kind, _) ->
                finished(outcomes, kind).values
                    .filter { rows ->
                        Grade.of(
                            rows.map { it.isCorrect },
                            Grade.EXAM_PASS_PERCENT,
                        ).isPassed
                    }
                    .map { it.first().unitId to kind }
            }.toSet()

        /**
         * First unit not passed yet, if its exam is due: every concept
         * of the unit practised at least once, the last finished class
         * of the unit passed (60 %) and the four skills done in the
         * unit (listening, reading and speaking finished at least once
         * each; Miguel Ángel, S4). Null otherwise.
         * ---
         * Primera unidad aún no superada, si ya le toca el examen:
         * todos los conceptos de la unidad practicados al menos una
         * vez, la última clase terminada de la unidad aprobada (60 %)
         * y las cuatro destrezas hechas en la unidad (escucha, lectura
         * y pronunciación terminadas al menos una vez cada una; Miguel
         * Ángel, S4). Null si no.
         */
        fun examReadyUnit(
            course: Course,
            outcomes: List<ExerciseOutcome>,
            hasAi: Boolean = true,
        ): CourseUnit? {
            val passed = passedUnits(course, outcomes, hasAi)
            val unit = course.units.sortedBy { it.number }
                .firstOrNull { it.id !in passed } ?: return null
            val practised = outcomes
                .filter { it.isCorrect != null }
                .map { it.conceptId }
                .toSet()
            // Por hora de fin: una clase retomada conserva su id (S4).
            // ---
            // By end time: a resumed class keeps its id (S4).
            val lastLesson = finished(outcomes, StudySession.KIND_LESSON)
                .filterValues { it.first().unitId == unit.id }
                .values
                .maxByOrNull { it.first().endedAt ?: 0L }
            val skillsDone = skillKinds(hasAi).all { kind ->
                finished(outcomes, kind).values.any {
                    it.first().unitId == unit.id
                }
            }
            val isReady = unit.concepts.all { it.id in practised } &&
                lastLesson != null &&
                Grade.of(lastLesson.map { it.isCorrect }).isPassed &&
                skillsDone
            return if (isReady) unit else null
        }

        /**
         * Units whose exam was passed with the four parts it had before
         * the writing part (H15): every part passed in an attempt that
         * ended before WRITING_PART_SINCE. Their progress is kept.
         * ---
         * Unidades cuyo examen se aprobó con las cuatro partes que tenía
         * antes de la redacción (H15): cada parte aprobada en un intento
         * terminado antes de WRITING_PART_SINCE. Se conserva su avance.
         */
        private fun legacyPassedUnits(
            outcomes: List<ExerciseOutcome>,
        ): Set<String> {
            val before = outcomes.filter {
                (it.endedAt ?: Long.MAX_VALUE) < WRITING_PART_SINCE
            }
            val passed = examPartsPassed(before)
            return passed.map { it.first }.toSet().filter { unitId ->
                StudySession.EXAM_PARTS
                    .filter { it.first != StudySession.KIND_EXAM_WRITING }
                    .all { (kind, _) -> (unitId to kind) in passed }
            }.toSet()
        }

        // 2026-12-12 23:00 (Madrid): entrada de la redacción en el
        // examen (H15).
        // ---
        // 2026-12-12 23:00 (Madrid): writing joins the exam (H15).
        private const val WRITING_PART_SINCE = 1_797_112_800_000L

        private val SKILL_KINDS = listOf(
            StudySession.KIND_LISTENING,
            StudySession.KIND_READING,
            StudySession.KIND_PRONUNCIATION,
            StudySession.KIND_WRITING,
        )

        // Sin IA solo cuentan las de comprensión (H15).
        // ---
        // Without AI only comprehension counts (H15).
        private fun skillKinds(hasAi: Boolean): List<String> =
            if (hasAi) SKILL_KINDS else SKILL_KINDS.filter {
                it != StudySession.KIND_PRONUNCIATION &&
                    it != StudySession.KIND_WRITING
            }

        private fun finished(
            outcomes: List<ExerciseOutcome>,
            kind: String,
        ): Map<Long, List<ExerciseOutcome>> = outcomes
            .filter { it.kind == kind }
            .groupBy { it.sessionId }
            .filterValues { rows -> rows.all { it.isCorrect != null } }
    }
}
