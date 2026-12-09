package com.miguelaetxio.mia2f.data.study

import com.miguelaetxio.mia2f.data.course.Course
import com.miguelaetxio.mia2f.data.course.CourseUnit
import com.miguelaetxio.mia2f.data.log.AppLog
import com.miguelaetxio.mia2f.data.log.LogArea
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What the next class works on: the unit and the progress summary
 * sent to Gemini.
 * ---
 * Lo que trabaja la siguiente clase: la unidad y el resumen de
 * progreso que se envía a Gemini.
 */
data class StudyPlan(
    val unit: CourseUnit,
    val progressSummary: String,
)

/**
 * Chooses the unit of the next class: the first unit not passed yet
 * (rule of S4, ConceptProgressCalculator.passedUnits); if all are
 * passed, the unit with most recent errors (ties go to the earliest
 * unit).
 * ---
 * Elige la unidad de la siguiente clase: la primera unidad aún no
 * superada (regla de S4, ConceptProgressCalculator.passedUnits); si
 * están todas superadas, la de más errores recientes (a igualdad, la
 * primera).
 */
@Singleton
class StudyPlanner @Inject constructor(
    private val conceptProgressCalculator: ConceptProgressCalculator,
    private val conceptErrorDao: ConceptErrorDao,
) {

    suspend fun plan(course: Course): StudyPlan? {
        val units = course.units.sortedBy { it.number }
        if (units.isEmpty()) return null
        val progress = conceptProgressCalculator.calculate(course)
        val passed = conceptProgressCalculator.passedUnitIds(course)
        val recentErrors =
            conceptErrorDao.recent(course.id, RECENT_ERRORS_LIMIT)
        val unitOfConcept = units
            .flatMap { unit -> unit.concepts.map { it.id to unit } }
            .toMap()
        val unit = units.firstOrNull { it.id !in passed }
            ?: units.maxBy { unit ->
                recentErrors.count { unitOfConcept[it.conceptId] == unit }
            }
        AppLog.log(
            LogArea.STUDY,
            "Plan: unidad ${unit.number} (${unit.id}); unidades " +
                "superadas: ${passed.size}; estados del curso " +
                ConceptStatus.entries.joinToString(", ") { status ->
                    "${status.name}=" +
                        progress.values.count { it.status == status }
                },
        )
        return StudyPlan(
            unit = unit,
            progressSummary = summarize(course, unit, progress),
        )
    }

    /**
     * Concepts of the next review as a pseudo-unit: every concept
     * under watch (up to 8), topped up to 5 with correct or passed
     * concepts picked at random. Null if there is nothing to review.
     * ---
     * Conceptos de la siguiente prueba de repaso como pseudo-unidad:
     * todos los conceptos en observación (hasta 8), completados hasta
     * 5 con conceptos acertados o superados elegidos al azar. Null si
     * no hay nada que repasar.
     */
    suspend fun planReview(course: Course): CourseUnit? {
        val progress = conceptProgressCalculator.calculate(course)
        val concepts = course.units
            .sortedBy { it.number }
            .flatMap { it.concepts }
        fun withStatus(vararg statuses: ConceptStatus) = concepts
            .filter { concept ->
                progress[concept.id]?.status?.let { it in statuses } == true
            }
        val watched = withStatus(ConceptStatus.WATCHED)
            .take(REVIEW_MAX_CONCEPTS)
        val topUp = withStatus(ConceptStatus.CORRECT, ConceptStatus.PASSED)
            .shuffled()
            .take((REVIEW_MIN_CONCEPTS - watched.size).coerceAtLeast(0))
        val selected = (watched + topUp).toSet()
        AppLog.log(
            LogArea.STUDY,
            "Repaso: ${watched.size} en observación + ${topUp.size} de " +
                "relleno: " + selected.joinToString(", ") { it.id },
        )
        if (selected.isEmpty()) return null
        return CourseUnit(
            id = StudySession.REVIEW_UNIT_ID,
            number = 0,
            title = "Prueba de repaso",
            canDo = emptyList(),
            concepts = concepts.filter { it in selected },
        )
    }

    private fun summarize(
        course: Course,
        unit: CourseUnit,
        progress: Map<String, ConceptProgress>,
    ): String {
        val concepts = course.units
            .sortedBy { it.number }
            .flatMap { it.concepts }
        fun titlesWith(status: ConceptStatus): String = concepts
            .filter { progress[it.id]?.status == status }
            .joinToString("; ") { it.title }
            .ifEmpty { "ninguno" }
        val watchedLines = concepts
            .filter { progress[it.id]?.status == ConceptStatus.WATCHED }
            .joinToString("\n") { concept ->
                "- ${concept.title} (${concept.id}): " +
                    progress.getValue(concept.id).recentErrors
                        .joinToString(" | ")
            }
            .ifEmpty { "- ninguno" }
        val notWorked = unit.concepts
            .filter {
                progress[it.id]?.status == ConceptStatus.NOT_WORKED
            }
            .joinToString("; ") { "${it.title} (${it.id})" }
            .ifEmpty { "ninguno" }
        return "Conceptos de esta unidad aún sin practicar: " +
            "$notWorked\n" +
            "Conceptos en observación (errores aún sin superar), " +
            "con sus errores más recientes:\n$watchedLines\n" +
            "Conceptos superados: ${titlesWith(ConceptStatus.PASSED)}\n" +
            "Conceptos acertados sin errores: " +
            titlesWith(ConceptStatus.CORRECT)
    }

    private companion object {
        const val RECENT_ERRORS_LIMIT = 30
        const val REVIEW_MAX_CONCEPTS = 8
        const val REVIEW_MIN_CONCEPTS = 5
    }
}
