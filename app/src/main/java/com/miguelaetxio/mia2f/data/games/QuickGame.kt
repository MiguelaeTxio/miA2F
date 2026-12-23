package com.miguelaetxio.mia2f.data.games

import kotlin.random.Random

import com.miguelaetxio.mia2f.data.content.BankExercise
import com.miguelaetxio.mia2f.data.content.QuickItem
import com.miguelaetxio.mia2f.data.course.CourseGame

/**
 * What a quick-choice game is: its id, how it shows on the Games
 * screen and its pace. The ones of the course come from course.json;
 * "Contrarreloj" (the bank exercises) is the app's own and works with
 * any course.
 * ---
 * Qué es un juego de elección rápida: su id, cómo se ve en la pantalla
 * de Juegos y su ritmo. Los del curso vienen de course.json;
 * «Contrarreloj» (los ejercicios del banco) es de la app y sirve para
 * cualquier curso.
 */
data class QuickGameInfo(
    val id: String,
    val title: String,
    val icon: String,
    val description: String,
    val pace: GamePace,
    val isListening: Boolean,
    val group: String? = null,
)

/**
 * One question on screen: options already shuffled; why explains the
 * answer (item games) and whyWrong each wrong option (bank exercises).
 * ---
 * Una pregunta en pantalla: opciones ya barajadas; why explica la
 * respuesta (juegos de ítems) y whyWrong cada opción incorrecta
 * (ejercicios del banco).
 */
data class QuickQuestion(
    val prompt: String,
    val hint: String?,
    val say: String?,
    val options: List<String>,
    val answer: String,
    val why: String?,
    val whyWrong: Map<String, String> = emptyMap(),
) {
    /**
     * The prompt with the answer in its gap, or prompt → answer.
     * ---
     * El enunciado con la respuesta en su hueco, o enunciado → respuesta.
     */
    fun solved(): String =
        if (GAP in prompt) {
            // «de l' eau» → «de l'eau»: la respuesta con apóstrofo va
            // pegada a la palabra siguiente.
            // ---
            // "de l' eau" → "de l'eau": an answer ending in an
            // apostrophe is joined to the next word.
            prompt.replace(GAP, answer).let { filled ->
                if (answer.endsWith("'")) {
                    filled.replace("$answer ", answer)
                } else {
                    filled
                }
            }
        } else {
            "$prompt → $answer"
        }

    private companion object {
        const val GAP = "___"
    }
}

/**
 * "Elige rápido" games (S7, H11; Miguel Ángel: «Todos»): a question
 * with 2 to 4 buttons against the shared clock (TimeBank), levels,
 * sounds and records like the other games. Every question comes from
 * miCursos, so nothing here is tied to one language (§4.9).
 * ---
 * Juegos «Elige rápido» (S7, H11; Miguel Ángel: «Todos»): una pregunta
 * con 2 a 4 botones contra el reloj común (TimeBank), con niveles,
 * sonidos y récords como los demás juegos. Toda pregunta sale de
 * miCursos, así que nada de aquí está atado a un idioma (§4.9).
 */
object QuickGame {

    // Partida de 50, como «Être o avoir» y «Concordancias».
    // ---
    // A 50-question game, like "Être o avoir" and "Concordances".
    const val QUESTIONS = 50

    // Por debajo de esto el juego no se abre: se repetiría demasiado.
    // ---
    // Below this the game does not open: it would repeat too much.
    const val MIN_QUESTIONS = 12

    const val BANK_ID = "bank"

    /**
     * The app's own game: the course's 4-option exercises.
     * ---
     * El juego propio de la app: los ejercicios de 4 opciones del curso.
     */
    val BANK = QuickGameInfo(
        id = BANK_ID,
        title = "Contrarreloj",
        icon = "⏱️",
        description = "Los ejercicios del curso contra el reloj",
        pace = GamePace.BANK,
        isListening = false,
    )

    /**
     * A game of the course as the app plays it.
     * ---
     * Un juego del curso tal como lo juega la app.
     */
    fun info(game: CourseGame): QuickGameInfo = QuickGameInfo(
        id = game.id,
        title = game.title,
        icon = game.icon,
        description = game.description,
        pace = when (game.pace) {
            PACE_READ -> GamePace.READ
            PACE_LISTEN -> GamePace.READ
            else -> GamePace.QUICK
        },
        isListening = game.pace == PACE_LISTEN,
        group = game.group,
    )

    /**
     * A question from an item of the course.
     * ---
     * Una pregunta a partir de un ítem del curso.
     */
    fun fromItem(item: QuickItem): QuickQuestion? {
        val options = item.options.map { it.trim() }
            .filter { it.isNotEmpty() }.distinct()
        val answer = item.answer.trim()
        if (answer !in options || options.size < 2) return null
        return QuickQuestion(
            prompt = item.prompt.trim(),
            hint = item.hint?.trim()?.ifEmpty { null },
            say = item.say?.trim()?.ifEmpty { null },
            options = options.shuffled(),
            answer = answer,
            why = item.why?.trim()?.ifEmpty { null },
        )
    }

    /**
     * A question from a 4-option exercise of the bank.
     * ---
     * Una pregunta a partir de un ejercicio de 4 opciones del banco.
     */
    fun fromExercise(exercise: BankExercise): QuickQuestion? {
        if (!exercise.isChoice) return null
        val options = exercise.options.orEmpty()
        val right = options.singleOrNull { it.correct == true } ?: return null
        return QuickQuestion(
            prompt = exercise.prompt.trim(),
            hint = null,
            say = null,
            options = options.map { it.text.trim() }.shuffled(),
            answer = right.text.trim(),
            why = null,
            whyWrong = options.filter { it.correct != true }
                .associate { it.text.trim() to it.why.orEmpty().trim() },
        )
    }

    /**
     * The questions of one game: QUESTIONS drawn from the pool, all
     * different while there are enough, and then repeated shuffled
     * without the same one twice in a row.
     * ---
     * Las preguntas de una partida: QUESTIONS sacadas del conjunto,
     * todas distintas mientras haya, y luego repetidas barajadas sin la
     * misma dos veces seguidas.
     */
    fun newGame(
        pool: List<QuickQuestion>,
        random: Random = Random.Default,
    ): List<QuickQuestion> {
        if (pool.isEmpty()) return emptyList()
        val picks = mutableListOf<QuickQuestion>()
        while (picks.size < QUESTIONS) {
            val round = pool.shuffled(random).toMutableList()
            if (picks.isNotEmpty() && round.size > 1 &&
                round.first().prompt == picks.last().prompt
            ) {
                round.add(round.removeAt(0))
            }
            picks += round.take(QUESTIONS - picks.size)
        }
        // En los duelos (S8) el azar lleva semilla: los dos rivales
        // reciben las mismas preguntas con las opciones en el mismo orden.
        // ---
        // In duels (S8) chance has a seed: both rivals get the same
        // questions with the options in the same order.
        return picks.map {
            it.copy(options = it.options.sorted().shuffled(random))
        }
    }

    private const val PACE_READ = "read"
    private const val PACE_LISTEN = "listen"
}
