package com.miguelaetxio.mia2f.data.study

import com.miguelaetxio.mia2f.data.access.AccessRepository
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.data.log.AppLog
import com.miguelaetxio.mia2f.data.log.LogArea
import javax.inject.Inject

/**
 * Second block of a class: one of the skills besides writing.
 * averagePercent is null when it was never practised.
 * ---
 * Segundo bloque de una clase: una de las destrezas además de la
 * escritura. averagePercent es null si nunca se ha practicado.
 */
data class SkillBlock(
    val kind: String,
    val label: String,
    val averagePercent: Int?,
)

/**
 * Second block of every class (Miguel Ángel's decisions, S4): it is
 * part of the class, not a suggestion. The skill is the first one not
 * done yet in the unit (listening, reading, speaking); once all are
 * done, the weakest by the average grade of its last RECENT finished
 * practices. A block is pending while the last class ended after the
 * last skill practice ended (by end time: a resumed class keeps its
 * old id); derived from the record, so it also travels between
 * devices.
 * ---
 * Segundo bloque de cada clase (decisiones de Miguel Ángel, S4): forma
 * parte de la clase, no es una sugerencia. La destreza es la primera
 * aún no hecha en la unidad (escucha, lectura, pronunciación); con
 * todas hechas, la más floja por la nota media de sus últimas RECENT
 * prácticas terminadas. Hay un bloque pendiente mientras la última
 * clase haya terminado después que la última práctica de destreza
 * (por hora de fin: una clase retomada conserva su id antiguo); se
 * deduce del registro, así que también viaja entre dispositivos.
 */
class SkillPlanner @Inject constructor(
    private val studySessionDao: StudySessionDao,
    private val courseRepository: CourseRepository,
    private val accessRepository: AccessRepository,
) {

    // Sin IA (BÁSICA) solo las destrezas de comprensión (H15).
    // ---
    // Without AI (BASIC) only the comprehension skills (H15).
    private val skills: List<Pair<String, String>>
        get() = if (accessRepository.tier.hasAi) SKILLS else SKILLS.filter {
            it.first != StudySession.KIND_PRONUNCIATION &&
                it.first != StudySession.KIND_WRITING
        }

    // Cada curso lleva su propio registro (S6, H14).
    // ---
    // Each course keeps its own record (S6, H14).
    private val courseId: String
        get() = courseRepository.activeCourseId.value

    /**
     * The skill block for a class of unitId (logged if isLogged).
     * ---
     * El bloque de destreza para una clase de unitId (al log si
     * isLogged).
     */
    suspend fun choose(
        unitId: String,
        isLogged: Boolean = true,
    ): SkillBlock {
        val missing = skills.firstOrNull { (kind, _) ->
            !studySessionDao.hasFinished(kind, unitId)
        }
        val blocks = skills.map { (kind, label) ->
            val done = studySessionDao.recentFinished(kind, courseId, RECENT)
                .filter { it.answered > 0 }
            SkillBlock(
                kind = kind,
                label = label,
                averagePercent = if (done.isEmpty()) null else
                    done.sumOf { it.correct * 100 / it.answered } / done.size,
            )
        }
        val chosen = missing?.let { (kind, _) ->
            blocks.first { it.kind == kind }
        } ?: blocks.minBy { it.averagePercent ?: -1 }
        if (isLogged) AppLog.log(
            LogArea.STUDY,
            "Bloque de destreza para $unitId: ${chosen.kind} (" +
                (if (missing != null) "sin hacer en la unidad" else
                    "la más floja") + "); medias " +
                blocks.joinToString { "${it.kind}=${it.averagePercent}" },
        )
        return chosen
    }

    /**
     * The block still owed by the last finished class, or null.
     * ---
     * El bloque que aún debe la última clase terminada, o null.
     */
    suspend fun pending(): SkillBlock? {
        val lesson = studySessionDao
            .lastFinished(StudySession.KIND_LESSON, courseId) ?: return null
        val lessonEnd = lesson.endedAt ?: return null
        val lastSkillEnd = skills.mapNotNull { (kind, _) ->
            studySessionDao.lastFinished(kind, courseId)?.endedAt
        }.maxOrNull() ?: 0L
        return if (lessonEnd > lastSkillEnd) {
            choose(lesson.unitId, isLogged = false)
        } else {
            null
        }
    }

    private companion object {
        const val RECENT = 3
        val SKILLS = listOf(
            StudySession.KIND_LISTENING to "Comprensión oral",
            StudySession.KIND_READING to "Comprensión escrita",
            StudySession.KIND_PRONUNCIATION to "Expresión oral",
            StudySession.KIND_WRITING to "Expresión escrita",
        )
    }
}
