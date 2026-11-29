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
 * Grade of a class, test or review: correct exercises out of total.
 * ---
 * Nota de una clase, test o repaso: ejercicios bien sobre el total.
 */
data class Grade(val correct: Int, val total: Int) {

    val percent: Int = if (total == 0) 0 else correct * 100 / total

    // Comparación entera exacta: 3 de 5 es exactamente el 60 %.
    // ---
    // Exact integer comparison: 3 out of 5 is exactly 60 %.
    val level: GradeLevel = GradeLevel.entries.last { level ->
        total > 0 && correct * 100 >= level.minPercent * total ||
            level == GradeLevel.FAIL
    }

    val isPassed: Boolean = level != GradeLevel.FAIL

    /**
     * Text shown to the student, e.g. «4 de 5 (80 %) · Notable».
     * ---
     * Texto que ve el alumno, p. ej. «4 de 5 (80 %) · Notable».
     */
    val text: String = "$correct de $total ($percent %) · ${level.label}"

    companion object {

        /**
         * Grade of the given exercise results (null = not answered,
         * counts as wrong).
         * ---
         * Nota de los resultados dados (null = sin responder, cuenta
         * como mal).
         */
        fun of(results: List<Boolean?>): Grade =
            Grade(results.count { it == true }, results.size)
    }
}
