package com.miguelaetxio.mia2f.data.content

/**
 * Fixed unit content of miCursos (format v1, H15; see
 * miCursos/README.md, "content"): written once, reviewed and fixed,
 * so the app does not ask Gemini for every exercise. Field names must
 * match the JSON exactly; every list is optional (Gson leaves missing
 * ones null, hence the nullable types).
 * ---
 * Contenido fijo de una unidad de miCursos (formato v1, H15; ver
 * miCursos/README.md, «content»): escrito una vez, revisado y fijo,
 * para que la app no pida a Gemini cada ejercicio. Los nombres de
 * campo deben coincidir exactamente con el JSON; todas las listas son
 * opcionales (Gson deja a null las que faltan, de ahí los tipos
 * anulables).
 */
data class UnitContent(
    val schemaVersion: Int,
    val unitId: String,
    val version: Int,
    val exercises: List<BankExercise>? = null,
    val comprehension: List<ComprehensionText>? = null,
    val pairs: Map<String, List<List<String>>>? = null,
    val pronunciation: List<BankSentence>? = null,
    val writing: List<WritingTask>? = null,
    val games: List<QuickItem>? = null,
)

/**
 * One question of a quick-choice game (S7, H11): game is the id of
 * the game in the course; prompt may carry a ___ gap; hint is a short
 * line above it; say, if present, is read by the phone's voice
 * instead of showing the prompt until the answer; answer is one of the
 * 2 to 4 options; why explains it.
 * ---
 * Una pregunta de un juego de elección rápida (S7, H11): game es el id
 * del juego en el curso; prompt puede llevar un hueco ___; hint es una
 * línea corta encima; say, si está, lo lee la voz del móvil en vez de
 * mostrar el enunciado hasta contestar; answer es una de las 2 a 4
 * opciones; why lo explica.
 */
data class QuickItem(
    val id: String,
    val game: String,
    val conceptId: String,
    val prompt: String,
    val hint: String? = null,
    val say: String? = null,
    val options: List<String>,
    val answer: String,
    val why: String? = null,
)

/**
 * One bank exercise: "choice" (4 options, one right, each wrong one
 * with its explanation) or "gap" (one ___ blank, accepted answers and
 * explanation).
 * ---
 * Un ejercicio del banco: «choice» (4 opciones, una correcta, cada
 * incorrecta con su explicación) o «gap» (un hueco ___, respuestas
 * aceptadas y explicación).
 */
data class BankExercise(
    val id: String,
    val conceptId: String,
    val type: String,
    val prompt: String,
    val options: List<BankOption>? = null,
    val answers: List<String>? = null,
    val explanation: String? = null,
) {
    val isChoice: Boolean
        get() = type == TYPE_CHOICE

    companion object {
        const val TYPE_CHOICE = "choice"
        const val TYPE_GAP = "gap"
    }
}

data class BankOption(
    val text: String,
    val correct: Boolean? = null,
    val why: String? = null,
)

/**
 * A listening dialogue (lines, read by the phone's voice) or a reading
 * text, with 4-option questions.
 * ---
 * Un diálogo de Escuchar (líneas, que lee la voz del móvil) o un texto
 * de Leer, con preguntas de 4 opciones.
 */
data class ComprehensionText(
    val id: String,
    val kind: String,
    val title: String,
    val lines: List<ComprehensionLine>? = null,
    val text: String? = null,
    val questions: List<ComprehensionQuestion>,
) {
    companion object {
        const val KIND_LISTENING = "listening"
        const val KIND_READING = "reading"
    }
}

data class ComprehensionLine(
    val speaker: String,
    val text: String,
)

data class ComprehensionQuestion(
    val id: String,
    val conceptId: String,
    val prompt: String,
    val options: List<BankOption>,
)

data class BankSentence(
    val id: String,
    val conceptId: String,
    val sentence: String,
)

data class WritingTask(
    val id: String,
    val prompt: String,
    val minWords: Int,
    val maxWords: Int,
    val conceptIds: List<String>,
    val exam: Boolean? = null,
)
