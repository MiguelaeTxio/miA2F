package com.miguelaetxio.mia2f.data.content

import com.miguelaetxio.mia2f.data.course.Course
import com.miguelaetxio.mia2f.data.course.CourseUnit
import com.miguelaetxio.mia2f.data.log.AppLog
import com.miguelaetxio.mia2f.data.log.LogArea
import com.miguelaetxio.mia2f.data.study.ConceptProgressCalculator
import com.miguelaetxio.mia2f.data.study.ConceptStatus
import com.miguelaetxio.mia2f.data.study.ExerciseDao
import com.miguelaetxio.mia2f.data.study.StudySession
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds a class, exam, review or practice round from the bank of
 * miCursos, without Gemini (H15). Returns null when the concepts have
 * no bank yet, so the caller can fall back to Gemini while the content
 * is being written.
 *
 * How many per concept: in a class, 2, and 3 for those not worked yet
 * or under watch, between MIN_LESSON and MAX_LESSON in all (the same
 * range Gemini used); in an exam and a review, 1 per concept; in a
 * practice round, PRACTICE_ROUND shared out, first the concepts failed
 * in the previous round.
 * ---
 * Prepara una clase, examen, repaso o ronda de práctica con el banco
 * de miCursos, sin Gemini (H15). Devuelve null si los conceptos aún no
 * tienen banco, para que quien llama recurra a Gemini mientras se
 * escribe el contenido.
 *
 * Cuántos por concepto: en una clase, 2, y 3 para los aún sin
 * practicar o en observación, entre MIN_LESSON y MAX_LESSON en total
 * (el mismo margen que usaba Gemini); en un examen y un repaso, 1 por
 * concepto; en una ronda de práctica, PRACTICE_ROUND repartidos,
 * primero los conceptos fallados en la ronda anterior.
 */
@Singleton
class BankLessonBuilder @Inject constructor(
    private val contentRepository: ContentRepository,
    private val exerciseDao: ExerciseDao,
    private val conceptProgressCalculator: ConceptProgressCalculator,
) {

    /**
     * The bank exercises of the given concepts, by id.
     * ---
     * Los ejercicios del banco de los conceptos dados, por id.
     */
    suspend fun bankFor(
        course: Course,
        conceptIds: Collection<String>,
    ): Map<String, BankExercise> {
        val wanted = conceptIds.toSet()
        val unitIds = course.units
            .filter { unit -> unit.concepts.any { it.id in wanted } }
            .map { it.id }
        return contentRepository.units(course, unitIds)
            .flatMap { it.exercises.orEmpty() }
            .filter { it.conceptId in wanted }
            .associateBy { it.id }
    }

    /**
     * Exercises for a session of kind over the unit's concepts; null if
     * none of them has a bank. focus: concepts to insist on (practice).
     * exclude: bank ids already used in this session.
     * ---
     * Ejercicios para una sesión de tipo kind sobre los conceptos de la
     * unidad; null si ninguno tiene banco. focus: conceptos en los que
     * insistir (práctica). exclude: ids del banco ya usados en esta
     * sesión.
     */
    suspend fun build(
        course: Course,
        unit: CourseUnit,
        kind: String,
        focus: Set<String> = emptySet(),
        exclude: Set<String> = emptySet(),
    ): List<BankExercise>? {
        val bank = bankFor(course, unit.concepts.map { it.id })
        val byConcept = bank.values.groupBy { it.conceptId }
        val concepts = unit.concepts.filter { byConcept[it.id] != null }
        if (concepts.isEmpty()) return null
        val counts = when (kind) {
            StudySession.KIND_TEST, StudySession.KIND_REVIEW ->
                concepts.associate { it.id to 1 }
            StudySession.KIND_PRACTICE -> practiceCounts(
                concepts.map { it.id }, focus,
            )
            else -> lessonCounts(course, concepts.map { it.id })
        }
        val uses = exerciseDao.bankUses(course.id)
        val perConcept = concepts.map { concept ->
            BankPicker.pick(
                candidates = byConcept.getValue(concept.id).map { it.id },
                uses = uses,
                count = counts[concept.id] ?: 0,
                exclude = exclude,
            ).map { bank.getValue(it) }
        }
        // Intercalados por turno, para no encadenar el mismo concepto.
        // ---
        // Interleaved in turns, so the same concept is not chained.
        val picked = (0 until (perConcept.maxOfOrNull { it.size } ?: 0))
            .flatMap { turn -> perConcept.mapNotNull { it.getOrNull(turn) } }
        AppLog.log(
            LogArea.STUDY,
            "Banco ($kind, ${unit.id}): ${picked.size} ejercicios de " +
                "${concepts.size} conceptos; sin banco: " +
                (unit.concepts.size - concepts.size),
        )
        return picked.ifEmpty { null }
    }

    private suspend fun lessonCounts(
        course: Course,
        conceptIds: List<String>,
    ): Map<String, Int> {
        val progress = conceptProgressCalculator.calculate(course)
        val counts = conceptIds.associateWith { id ->
            when (progress[id]?.status) {
                ConceptStatus.NOT_WORKED, ConceptStatus.WATCHED, null -> 3
                else -> 2
            }
        }.toMutableMap()
        // Dentro del margen: se sube o se baja de uno en uno, por turno.
        // ---
        // Within the range: up or down one at a time, taking turns.
        var index = 0
        while (counts.values.sum() < MIN_LESSON) {
            val id = conceptIds[index % conceptIds.size]
            counts[id] = counts.getValue(id) + 1
            index += 1
        }
        index = 0
        while (counts.values.sum() > MAX_LESSON &&
            counts.values.any { it > 1 }
        ) {
            val id = conceptIds[conceptIds.size - 1 - index % conceptIds.size]
            if (counts.getValue(id) > 1) counts[id] = counts.getValue(id) - 1
            index += 1
        }
        return counts
    }

    private fun practiceCounts(
        conceptIds: List<String>,
        focus: Set<String>,
    ): Map<String, Int> {
        val order = conceptIds.filter { it in focus } +
            conceptIds.filter { it !in focus }
        val counts = conceptIds.associateWith { 0 }.toMutableMap()
        repeat(PRACTICE_ROUND) { turn ->
            val id = order[turn % order.size]
            counts[id] = counts.getValue(id) + 1
        }
        return counts
    }

    companion object {
        const val MIN_LESSON = 8
        const val MAX_LESSON = 20
        const val PRACTICE_ROUND = 10
    }
}
