package com.miguelaetxio.mia2f.data.study

import com.miguelaetxio.mia2f.data.gemini.AnswerCorrection
import com.miguelaetxio.mia2f.data.log.AppLog
import com.miguelaetxio.mia2f.data.log.LogArea
import javax.inject.Inject

/**
 * Writing slips (punctuation, capitals, a mistyped letter...) are
 * pointed out but never make an exercise wrong, however often they
 * come up: Miguel Ángel's decision in S4, replacing the S3 rule that
 * made the third repeat a serious fault.
 * ---
 * Los despistes de escritura (puntuación, mayúsculas, una letra mal
 * tecleada...) se señalan pero nunca dejan mal un ejercicio, por
 * mucho que se repitan: decisión de Miguel Ángel en S4, que sustituye
 * la regla de S3 por la que la tercera vez era falta grave.
 */
class WritingSlipPolicy @Inject constructor(
    private val writingSlipDao: WritingSlipDao,
) {

    /**
     * Records the slips of the answer and returns the correction with
     * the slip notes appended. The result of the exercise does not
     * change.
     * ---
     * Registra los despistes de la respuesta y devuelve la corrección
     * con las notas de los despistes al final. El resultado del
     * ejercicio no cambia.
     */
    suspend fun apply(
        exercise: Exercise,
        correction: AnswerCorrection,
    ): AnswerCorrection {
        if (correction.slips.isEmpty()) return correction
        val rows = correction.slips.groupBy { it.type }.map { (type, list) ->
            WritingSlip(
                sessionId = exercise.sessionId,
                exerciseId = exercise.id,
                type = type.name,
                description = list.joinToString("; ") { it.description },
                isSerious = false,
            )
        }
        writingSlipDao.insertAll(rows)
        AppLog.log(
            LogArea.STUDY,
            "Despistes en el ejercicio ${exercise.id}: " +
                rows.joinToString { it.type },
        )
        val notes = correction.slips.groupBy { it.type }.map { (type, list) ->
            "Detalle de escritura (${type.label}, no cuenta para la " +
                "nota): " + list.joinToString("; ") { it.description }
        }
        return correction.copy(
            explanation = correction.explanation + "\n\n" +
                notes.joinToString("\n\n"),
        )
    }
}
