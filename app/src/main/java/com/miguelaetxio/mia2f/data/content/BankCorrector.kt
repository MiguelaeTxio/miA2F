package com.miguelaetxio.mia2f.data.content

import com.miguelaetxio.mia2f.data.gemini.AnswerCorrection
import com.miguelaetxio.mia2f.data.gemini.CorrectionError
import com.miguelaetxio.mia2f.data.gemini.SlipReport
import com.miguelaetxio.mia2f.data.gemini.SlipType

/**
 * Corrects bank exercises on the phone, without Gemini (H15). Returns
 * the same AnswerCorrection as Gemini, so saving, error records and
 * slip notes work as before.
 *
 * - "choice": right if the chosen option is the right one; a wrong one
 *   shows its own explanation and the right answer.
 * - "gap": right if it matches an accepted answer. Punctuation,
 *   capitals, spaces, apostrophes and hyphens are minor slips that are
 *   pointed out and never count (S4). A different letter or accent is
 *   an error: in French one letter is often agreement (allé / allée),
 *   so a typo cannot be told apart without a teacher.
 * ---
 * Corrige en el móvil los ejercicios del banco, sin Gemini (H15).
 * Devuelve el mismo AnswerCorrection que Gemini, así que el guardado,
 * el registro de errores y las notas de despistes siguen igual.
 *
 * - «choice»: bien si la opción elegida es la correcta; una incorrecta
 *   muestra su propia explicación y la respuesta correcta.
 * - «gap»: bien si coincide con una respuesta aceptada. Puntuación,
 *   mayúsculas, espacios, apóstrofos y guiones son despistes leves que
 *   se señalan y nunca cuentan (S4). Una letra o una tilde distinta es
 *   error: en francés una letra suele ser concordancia (allé / allée),
 *   y sin profesor no se distingue de una errata.
 */
object BankCorrector {

    private const val PUNCTUATION = ".,;:!?¿¡…"
    private val APOSTROPHES = setOf('\'', '’', '‘', '`', '´')
    private val QUOTES = setOf('"', '«', '»', '“', '”')

    /**
     * Corrects the option chosen in a 4-option exercise or question.
     * ---
     * Corrige la opción elegida en un ejercicio o pregunta de 4
     * opciones.
     */
    fun correctChoice(
        conceptId: String,
        options: List<BankOption>,
        chosen: String,
    ): AnswerCorrection {
        val right = options.firstOrNull { it.correct == true }
        val picked = options.firstOrNull { it.text == chosen }
        val rightText = right?.text.orEmpty()
        if (picked?.correct == true) {
            return AnswerCorrection(
                isCorrect = true,
                correctedAnswer = rightText,
                explanation = right?.why ?: "¡Bien!",
                errors = emptyList(),
            )
        }
        val why = picked?.why ?: "No es la respuesta correcta."
        return AnswerCorrection(
            isCorrect = false,
            correctedAnswer = rightText,
            explanation = "«$chosen»: $why",
            errors = listOf(CorrectionError(conceptId, why)),
        )
    }

    /**
     * Corrects a written answer to a gap exercise.
     * ---
     * Corrige una respuesta escrita a un ejercicio de hueco.
     */
    fun correctGap(exercise: BankExercise, answer: String): AnswerCorrection {
        val accepted = exercise.answers.orEmpty()
        val best = accepted.firstOrNull().orEmpty()
        val explanation = exercise.explanation.orEmpty()
        val exact = accepted.firstOrNull { it.trim() == answer.trim() }
        if (exact != null) {
            return AnswerCorrection(
                isCorrect = true,
                correctedAnswer = exact,
                explanation = explanation,
                errors = emptyList(),
            )
        }
        val match = accepted.firstOrNull { core(it) == core(answer) }
        if (match != null) {
            return AnswerCorrection(
                isCorrect = true,
                correctedAnswer = match,
                explanation = explanation,
                errors = emptyList(),
                slips = slips(answer.trim(), match.trim()),
            )
        }
        return AnswerCorrection(
            isCorrect = false,
            correctedAnswer = best,
            explanation = explanation,
            errors = listOf(
                CorrectionError(
                    exercise.conceptId,
                    "Escribió «${answer.trim()}» en lugar de «$best».",
                )
            ),
        )
    }

    // Lo que cuenta: letras y tildes; fuera puntuación, mayúsculas,
    // comillas, guiones y espacios de más; todos los apóstrofos iguales.
    // ---
    // What counts: letters and accents; punctuation, capitals, quotes,
    // hyphens and extra spaces removed; all apostrophes the same.
    private fun core(text: String): String = text
        .map { if (it in APOSTROPHES) '\'' else it }
        .filter { it !in PUNCTUATION && it !in QUOTES }
        .joinToString("")
        .replace('-', ' ')
        .lowercase()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .joinToString(" ")

    private fun slips(answer: String, right: String): List<SlipReport> {
        fun differs(keep: (Char) -> Boolean) =
            answer.filter(keep) != right.filter(keep)
        val found = mutableListOf<SlipReport>()
        if (differs { it in PUNCTUATION }) {
            found += SlipReport(SlipType.PUNCTUATION, "es «$right»")
        }
        if (differs { it == '-' }) {
            found += SlipReport(SlipType.HYPHEN, "es «$right»")
        }
        if (differs { it in APOSTROPHES || it in QUOTES }) {
            found += SlipReport(SlipType.QUOTES, "es «$right»")
        }
        if (differs { it.isUpperCase() }) {
            found += SlipReport(SlipType.CAPITALS, "es «$right»")
        }
        if (found.isEmpty()) {
            found += SlipReport(SlipType.SPACING, "es «$right»")
        }
        return found
    }
}
