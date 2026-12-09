package com.miguelaetxio.mia2f.data.games

/**
 * The matching games of the Games section (S4, H11).
 * ---
 * Los juegos de parejas de la sección Juegos (S4, H11).
 */
enum class GameKind(val title: String, val description: String) {
    RELATED(
        "Relacionados",
        "Un verbo con el sustantivo relacionado con esa acción.",
    ),
    BILINGUAL(
        "Bilingües",
        "Una palabra en castellano con la misma en el idioma del curso.",
    ),
    PARTICIPLES(
        "Participios",
        "Un verbo irregular con su participio pasado.",
    ),
}

/**
 * One left-right pair of a game.
 * ---
 * Una pareja izquierda-derecha de un juego.
 */
data class GamePair(val left: String, val right: String)

/**
 * One round of a game: how many rows and how many seconds.
 * ---
 * Una tanda de un juego: cuántas filas y cuántos segundos.
 */
data class GameRound(val rows: Int, val seconds: Int) {

    /**
     * Points of the round: matches per minute (S4).
     * ---
     * Puntos de la tanda: aciertos por minuto (S4).
     */
    fun points(matches: Int): Int = matches * SECONDS_PER_MINUTE / seconds

    companion object {
        private const val SECONDS_PER_MINUTE = 60

        // Decisión de Miguel Ángel (S4): 5 filas en 1 minuto, 7 en 30
        // segundos y 10 en 10 segundos. S6: la primera tanda baja a 40
        // segundos («En relacionados la primera tanda son muchos
        // segundos [...] es necesario que se esté alerta desde el
        // principio»).
        // ---
        // Miguel Ángel's decision (S4): 5 rows in 1 minute, 7 in 30
        // seconds and 10 in 10 seconds. S6: the first round drops to 40
        // seconds, to be alert from the start.
        val ROUNDS = listOf(
            GameRound(rows = 5, seconds = 40),
            GameRound(rows = 7, seconds = 30),
            GameRound(rows = 10, seconds = 10),
        )
    }
}
