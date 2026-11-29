package com.miguelaetxio.mia2f.data.study

/**
 * Grade levels agreed with Miguel Ángel in S4, by share of correct
 * exercises: pass from 60 %, very good from 70 %, excellent from 90 %.
 * ---
 * Calificaciones acordadas con Miguel Ángel en S4, por porcentaje de
 * ejercicios bien: aprobado desde el 60 %, notable desde el 70 % y
 * sobresaliente desde el 90 %.
 */
enum class GradeLevel(val label: String, val minPercent: Int) {
    FAIL("Suspenso", 0),
    PASS("Aprobado", 60),
    VERY_GOOD("Notable", 70),
    EXCELLENT("Sobresaliente", 90),
}

/**
 * Grade of a class, exam or review: correct exercises out of total.
 * passPercent is 60 for classes and 80 for the unit exam (S4).
 * ---
 * Nota de una clase, examen o repaso: ejercicios bien sobre el total.
 * passPercent es 60 en las clases y 80 en el examen de unidad (S4).
 */
data class Grade(
    val correct: Int,
    val total: Int,
    val passPercent: Int = CLASS_PASS_PERCENT,
) {

    val percent: Int = if (total == 0) 0 else correct * 100 / total

    // Comparación entera exacta: 3 de 5 es exactamente el 60 %.
    // ---
    // Exact integer comparison: 3 out of 5 is exactly 60 %.
    val level: GradeLevel = GradeLevel.entries.last { level ->
        total > 0 && correct * 100 >= level.minPercent * total ||
            level == GradeLevel.FAIL
    }

    val isPassed: Boolean =
        total > 0 && correct * 100 >= passPercent * total

    /**
     * Text shown to the student, e.g. «4 de 5 (80 %) · Notable».
     * ---
     * Texto que ve el alumno, p. ej. «4 de 5 (80 %) · Notable».
     */
    val text: String = "$correct de $total ($percent %) · ${level.label}"

    companion object {

        // Aprobado de una clase (S4).
        // ---
        // Pass mark of a class (S4).
        const val CLASS_PASS_PERCENT = 60

        // Aprobado del examen de unidad, para pasar de unidad (S4).
        // ---
        // Pass mark of the unit exam, to move to the next unit (S4).
        const val EXAM_PASS_PERCENT = 80

        /**
         * Grade of the given exercise results (null = not answered,
         * counts as wrong).
         * ---
         * Nota de los resultados dados (null = sin responder, cuenta
         * como mal).
         */
        fun of(
            results: List<Boolean?>,
            passPercent: Int = CLASS_PASS_PERCENT,
        ): Grade = Grade(results.count { it == true }, results.size,
            passPercent)
    }
}
