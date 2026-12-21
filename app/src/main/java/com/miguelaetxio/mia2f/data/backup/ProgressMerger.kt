package com.miguelaetxio.mia2f.data.backup

import com.miguelaetxio.mia2f.data.streak.StreakBackup
import com.miguelaetxio.mia2f.data.study.ConceptError
import com.miguelaetxio.mia2f.data.study.Exercise
import com.miguelaetxio.mia2f.data.study.StudySession
import com.miguelaetxio.mia2f.data.study.WritingSlip

/**
 * Joins the progress of two devices instead of replacing one with the
 * other (S4, H12). A class is the same on both when its start time,
 * kind, unit and course match. For each exercise position the answered version
 * wins (this device's if both are answered), with its errors and
 * slips. The result is renumbered in chronological order, because the
 * H04 criterion orders classes by id; so both devices end up with the
 * same ids.
 * ---
 * Junta el progreso de dos dispositivos en vez de sustituir uno por
 * otro (S4, H12). Una clase es la misma en los dos cuando coinciden su
 * hora de inicio, su tipo, su unidad y su curso. En cada posición de ejercicio
 * gana la versión respondida (la de este dispositivo si lo están las
 * dos), con sus errores y despistes. El resultado se renumera en orden
 * cronológico, porque el criterio de H04 ordena las clases por id; así
 * los dos dispositivos acaban con los mismos id.
 */
object ProgressMerger {

    /**
     * Union of local and remote (remote may be null: then local is
     * only renumbered).
     * ---
     * Unión de local y remota (remota puede ser null: entonces local
     * solo se renumera).
     */
    fun merge(local: ProgressBackup, remote: ProgressBackup?): ProgressBackup {
        val sides = listOfNotNull(Side(local), remote?.let { Side(it) })
        val keys = sides.flatMap { it.sessionsByKey.values }
            .sortedWith(compareBy({ it.startedAt }, { key(it) }))
            .map { key(it) }
            .distinct()
        val sessions = mutableListOf<StudySession>()
        val exercises = mutableListOf<Exercise>()
        val errors = mutableListOf<ConceptError>()
        val slips = mutableListOf<WritingSlip>()
        keys.forEach { key ->
            val versions = sides.mapNotNull { side ->
                side.sessionsByKey[key]?.let { side to it }
            }
            val sessionId = sessions.size + 1L
            val first = versions.first().second
            sessions += first.copy(
                id = sessionId,
                endedAt = versions.firstNotNullOfOrNull { it.second.endedAt },
            )
            val positions = versions
                .flatMap { (side, s) -> side.exercisesOf(s.id) }
                .map { it.position }
                .distinct()
                .sorted()
            positions.forEach { position ->
                val candidates = versions.mapNotNull { (side, s) ->
                    side.exercisesOf(s.id)
                        .firstOrNull { it.position == position }
                        ?.let { side to it }
                }
                val (side, chosen) = candidates
                    .firstOrNull { it.second.isCorrect != null }
                    ?: candidates.first()
                val exerciseId = exercises.size + 1L
                exercises +=
                    chosen.copy(id = exerciseId, sessionId = sessionId)
                side.errorsOf(chosen.id).forEach {
                    errors += it.copy(
                        id = errors.size + 1L,
                        sessionId = sessionId,
                        exerciseId = exerciseId,
                    )
                }
                side.slipsOf(chosen.id).forEach {
                    slips += it.copy(
                        id = slips.size + 1L,
                        sessionId = sessionId,
                        exerciseId = exerciseId,
                    )
                }
            }
        }
        return local.copy(
            studentName = local.studentName ?: remote?.studentName,
            sessions = sessions,
            exercises = exercises,
            errors = errors,
            writingSlips = slips,
            streak = StreakBackup.union(local.streak, remote?.streak),
        )
    }

    // El curso también forma parte de la clave (S6, H14).
    // ---
    // The course is part of the key too (S6, H14).
    private fun key(session: StudySession): String =
        "${session.startedAt}|${session.kind}|${session.unitId}|" +
            session.courseId

    private class Side(backup: ProgressBackup) {
        val sessionsByKey = backup.sessions.associateBy { key(it) }
        private val exercises = backup.exercises.groupBy { it.sessionId }
        private val errors = backup.errors.groupBy { it.exerciseId }
        private val slips =
            backup.writingSlips.orEmpty().groupBy { it.exerciseId }

        fun exercisesOf(sessionId: Long) = exercises[sessionId].orEmpty()
        fun errorsOf(exerciseId: Long) = errors[exerciseId].orEmpty()
        fun slipsOf(exerciseId: Long) = slips[exerciseId].orEmpty()
    }
}
