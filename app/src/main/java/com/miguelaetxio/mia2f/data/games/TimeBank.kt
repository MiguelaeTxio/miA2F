package com.miguelaetxio.mia2f.data.games

/**
 * The clock shared by every game (S6, H11, Miguel Ángel): it starts
 * with 10 s and keeps running while you think. A right answer given in
 * t seconds adds (reference - t) s (GamePace), so answering fast earns time and slow
 * answers cost it; a wrong one takes away a fixed 1 s (S6: with twice
 * the time taken, one slow mistake ended the game). The game ends when
 * the clock reaches zero.
 * ---
 * El reloj común de todos los juegos (S6, H11, Miguel Ángel): empieza
 * con 10 s y sigue corriendo mientras piensas. Un acierto en t segundos
 * suma (referencia - t) s (GamePace), así que contestar rápido da tiempo y tardar lo
 * quita; un fallo resta 1 s fijo (S6: con el doble de lo tardado, un
 * solo fallo lento sacaba de la partida). La partida acaba cuando el
 * reloj llega a cero.
 */
object TimeBank {

    // 10 s de salida (Miguel Ángel, S6: «5 segundos es demasiado poco»).
    // ---
    // 10 s to start (Miguel Ángel, S6: 5 s was far too little).
    const val START_MILLIS = 10_000L
    const val WRONG_PENALTY_MILLIS = 1_000L

    // Niveles (Miguel Ángel, S6): al llegar a 20 s se sube de nivel y
    // el reloj vuelve a 10 s. En cada nivel el fallo resta el doble que
    // en el anterior; en las parejas, además, el tablero pasa de 5 a 10
    // filas en el nivel 2 y desde el 3 el acierto suma menos (2,5 s y
    // luego 2 s de referencia).
    // ---
    // Levels (Miguel Ángel, S6): reaching 20 s goes up a level and the
    // clock goes back to 10 s. On each level a wrong answer costs twice
    // as much as on the one before; in the pair games, besides, the
    // board goes from 5 to 10 rows on level 2 and from level 3 a right
    // answer adds less (2.5 s and then 2 s of reference).
    const val LEVEL_UP_MILLIS = 20_000L
    private const val MAX_DOUBLINGS = 20
    private const val SCORE_PER_LEVEL = 10_000

    // Por debajo de esto: pitidos y pantalla tiñéndose de rojo.
    // ---
    // Below this: beeps and the screen turning red.
    const val LOW_MILLIS = 3_000L

    /**
     * Fixed time a wrong answer takes away on a level (from 1): 1 s,
     * doubling on each level.
     * ---
     * Tiempo fijo que resta un fallo en un nivel (desde 1): 1 s, que se
     * dobla en cada nivel.
     */
    fun wrongPenalty(level: Int): Long =
        WRONG_PENALTY_MILLIS shl (level - 1).coerceIn(0, MAX_DOUBLINGS)

    /**
     * What a right answer is measured against on a level, by game.
     * ---
     * Con qué se mide un acierto en un nivel, según el juego.
     */
    fun referenceMillis(level: Int, pace: GamePace): Long =
        pace.references[(level - 1).coerceIn(0, pace.references.lastIndex)]

    /**
     * Clock after an answer: bank is what it had when the question
     * appeared and elapsed the time taken (already run off the clock).
     * Reaching LEVEL_UP_MILLIS with a right answer goes up a level and
     * back to START_MILLIS.
     * ---
     * Reloj tras una respuesta: bank es lo que tenía al aparecer la
     * pregunta y elapsed el tiempo tardado (ya corrido en el reloj).
     * Llegar a LEVEL_UP_MILLIS con un acierto sube de nivel y vuelve a
     * START_MILLIS.
     */
    fun afterAnswer(
        clock: GameClock,
        elapsed: Long,
        isRight: Boolean,
        pace: GamePace,
    ): GameClock {
        val left = clock.millis - elapsed
        if (!isRight) {
            return clock.copy(
                millis = left - wrongPenalty(clock.level),
            )
        }
        val millis = left + (referenceMillis(clock.level, pace) - elapsed)
        return if (millis >= LEVEL_UP_MILLIS) {
            GameClock(START_MILLIS, clock.level + 1)
        } else {
            clock.copy(millis = millis)
        }
    }

    /**
     * Record score: the level first, then the count (Miguel Ángel, S6).
     * ---
     * Puntuación de récord: primero el nivel, luego el número (Miguel
     * Ángel, S6).
     */
    fun score(level: Int, count: Int): Int = level * SCORE_PER_LEVEL + count

    fun levelOf(score: Int): Int = score / SCORE_PER_LEVEL

    fun countOf(score: Int): Int = score % SCORE_PER_LEVEL
}

/**
 * The clock of a game: time left and level reached (from 1).
 * ---
 * El reloj de una partida: tiempo que queda y nivel alcanzado (desde 1).
 */
data class GameClock(
    val millis: Long = TimeBank.START_MILLIS,
    val level: Int = 1,
)

/**
 * Reference of a right answer for each level (the last one repeats):
 * a right answer in t seconds adds (reference - t).
 * ---
 * Referencia del acierto en cada nivel (la última se repite): un
 * acierto en t segundos suma (referencia - t).
 */
enum class GamePace(val references: List<Long>) {
    // Desde el nivel 3, 2,5 s y luego 2 s (Miguel Ángel, S6).
    // ---
    // From level 3, 2.5 s and then 2 s (Miguel Ángel, S6).
    PAIRS(listOf(3_000L, 3_000L, 2_500L, 2_000L)),

    CONCORDANCE(listOf(3_000L)),

    // Dos botones y respuesta casi refleja: con 3 s era demasiado fácil
    // (Miguel Ángel, S6). Empieza en 2 s y baja como en las parejas.
    // ---
    // Two buttons and an almost reflex answer: with 3 s it was far too
    // easy (Miguel Ángel, S6). It starts at 2 s and drops like the pairs.
    AUXILIARY(listOf(2_000L, 2_000L, 1_500L, 1_000L)),

    // Juegos «Elige rápido» (S7, decisión del modelo, a ajustar al
    // probar): respuesta corta como en las parejas; frase que hay que
    // leer entera, algo más; ejercicio completo del banco, con cuatro
    // opciones largas, más aún.
    // ---
    // "Elige rápido" games (S7, the model's decision, to tune when
    // tried): short answer, like the pairs; a whole sentence to read, a
    // bit more; a full bank exercise with four long options, more still.
    QUICK(listOf(3_000L, 3_000L, 2_500L, 2_000L)),
    READ(listOf(4_000L, 4_000L, 3_500L, 3_000L)),
    BANK(listOf(6_000L, 6_000L, 5_000L, 4_000L)),
}

