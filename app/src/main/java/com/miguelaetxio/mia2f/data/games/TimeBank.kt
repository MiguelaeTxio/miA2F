package com.miguelaetxio.mia2f.data.games

/**
 * The clock shared by every game (S6, H11, Miguel Ángel): it starts
 * with 10 s and keeps running while you think. A right answer given in
 * t seconds adds (3 - t) s, so answering fast earns time and slow
 * answers cost it; a wrong one takes away twice the time taken. The
 * game ends when the clock reaches zero.
 * ---
 * El reloj común de todos los juegos (S6, H11, Miguel Ángel): empieza
 * con 10 s y sigue corriendo mientras piensas. Un acierto en t segundos
 * suma (3 - t) s, así que contestar rápido da tiempo y tardar lo
 * quita; un fallo resta el doble del tiempo tardado. La partida acaba
 * cuando el reloj llega a cero.
 */
object TimeBank {

    // 10 s de salida (Miguel Ángel, S6: «5 segundos es demasiado poco»).
    // ---
    // 10 s to start (Miguel Ángel, S6: 5 s was far too little).
    const val START_MILLIS = 10_000L
    const val REFERENCE_MILLIS = 3_000L
    const val WRONG_FACTOR = 2

    // Por debajo de esto: pitidos y pantalla tiñéndose de rojo.
    // ---
    // Below this: beeps and the screen turning red.
    const val LOW_MILLIS = 3_000L

    /**
     * Clock after an answer: bank is what it had when the question
     * appeared and elapsed the time taken (already run off the clock).
     * ---
     * Reloj tras una respuesta: bank es lo que tenía al aparecer la
     * pregunta y elapsed el tiempo tardado (ya corrido en el reloj).
     */
    fun afterAnswer(bank: Long, elapsed: Long, isRight: Boolean): Long {
        val left = bank - elapsed
        return if (isRight) {
            left + (REFERENCE_MILLIS - elapsed)
        } else {
            left - WRONG_FACTOR * elapsed
        }
    }
}
