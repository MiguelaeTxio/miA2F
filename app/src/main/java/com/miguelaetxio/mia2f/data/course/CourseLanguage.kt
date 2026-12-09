package com.miguelaetxio.mia2f.data.course

import java.util.Locale

/**
 * Teaching sheet of a course (optional "teaching" object of
 * course.json, S6, H14): what changes with the language and the level
 * and cannot be deduced from the language code. Every field is
 * optional.
 * ---
 * Ficha didáctica de un curso (objeto opcional «teaching» de
 * course.json, S6, H14): lo que cambia con el idioma y el nivel y no
 * se deduce del código de idioma. Todos los campos son opcionales.
 */
data class CourseTeaching(
    val languageName: String? = null,
    val voiceLocale: String? = null,
    val examReference: String? = null,
    val comprehensionQuestionsIn: String? = null,
)

/**
 * Everything the app needs to speak about the course language:
 * resolved from the course, with sensible defaults for what its
 * teaching sheet leaves out. Prompts, voice and screen texts take it
 * from here, never from a fixed "French A2" (MASTER_DOCUMENT §4.9).
 * ---
 * Todo lo que la app necesita para hablar del idioma del curso:
 * resuelto a partir del curso, con valores razonables para lo que su
 * ficha didáctica no diga. Prompts, voz y textos de pantalla lo toman
 * de aquí, nunca de un «francés A2» fijo (MASTER_DOCUMENT §4.9).
 *
 * @property code ISO 639-1 code of the studied language ("fr").
 * @property name Its name in Spanish, lowercase ("francés").
 * @property level CEFR level ("A2").
 * @property voiceLocale Locale of the device voice ("fr-FR").
 * @property examReference Official exam the course prepares for, or a
 *   generic description ("DELF A2" / "el examen oficial de nivel B1").
 * @property questionsInTarget Whether comprehension questions and
 *   answers go in the studied language (true) or in Spanish (false).
 */
data class CourseLanguage(
    val code: String,
    val name: String,
    val level: String,
    val voiceLocale: Locale,
    val examReference: String,
    val questionsInTarget: Boolean,
) {

    /**
     * "francés A2", for prompts and screens.
     * ---
     * «francés A2», para prompts y pantallas.
     */
    val nameAndLevel: String
        get() = "$name $level"

    companion object {

        private val SPANISH = Locale.forLanguageTag("es")

        /**
         * Language of a course; with no course yet, the default course
         * (fr-a2), the only one before H14.
         * ---
         * Idioma de un curso; sin curso todavía, el curso por defecto
         * (fr-a2), el único antes de H14.
         */
        fun of(course: Course?): CourseLanguage {
            val code = course?.language ?: DEFAULT_LANGUAGE
            val level = course?.level ?: DEFAULT_LEVEL
            val teaching = course?.teaching ?: CourseTeaching()
            val fallbackName = Locale.forLanguageTag(code)
                .getDisplayLanguage(SPANISH)
                .lowercase(SPANISH)
            return CourseLanguage(
                code = code,
                name = teaching.languageName?.takeIf { it.isNotBlank() }
                    ?: fallbackName,
                level = level,
                voiceLocale = Locale.forLanguageTag(
                    teaching.voiceLocale?.takeIf { it.isNotBlank() }
                        ?: code
                ),
                examReference = teaching.examReference
                    ?.takeIf { it.isNotBlank() }
                    ?: "el examen oficial de nivel $level",
                questionsInTarget =
                    teaching.comprehensionQuestionsIn != QUESTIONS_IN_SPANISH,
            )
        }

        private const val DEFAULT_LANGUAGE = "fr"
        private const val DEFAULT_LEVEL = "A2"
        private const val QUESTIONS_IN_SPANISH = "instruction"
    }
}
