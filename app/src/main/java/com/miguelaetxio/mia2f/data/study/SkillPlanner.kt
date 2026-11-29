package com.miguelaetxio.mia2f.data.study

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
 * Chooses the second block of the class (Miguel Ángel's decision, S4):
 * the weakest skill, by the average grade of its last RECENT finished
 * practices; a skill never practised goes first. Ties keep the order
 * listening, reading, speaking.
 * ---
 * Elige el segundo bloque de la clase (decisión de Miguel Ángel, S4):
 * la destreza más floja, por la nota media de sus últimas RECENT
 * prácticas terminadas; una destreza nunca practicada va primero. A
 * igualdad, el orden es escucha, lectura y pronunciación.
 */
class SkillPlanner @Inject constructor(
    private val studySessionDao: StudySessionDao,
) {

    suspend fun weakest(): SkillBlock {
        val blocks = SKILLS.map { (kind, label) ->
            val done = studySessionDao.recentFinished(kind, RECENT)
                .filter { it.answered > 0 }
            SkillBlock(
                kind = kind,
                label = label,
                averagePercent = if (done.isEmpty()) null else
                    done.sumOf { it.correct * 100 / it.answered } / done.size,
            )
        }
        val chosen = blocks.minBy { it.averagePercent ?: -1 }
        AppLog.log(
            LogArea.STUDY,
            "Destreza más floja: ${chosen.kind}; medias " +
                blocks.joinToString { "${it.kind}=${it.averagePercent}" },
        )
        return chosen
    }

    private companion object {
        const val RECENT = 3
        val SKILLS = listOf(
            StudySession.KIND_LISTENING to "Comprensión oral",
            StudySession.KIND_READING to "Comprensión escrita",
            StudySession.KIND_PRONUNCIATION to "Expresión oral",
        )
    }
}
