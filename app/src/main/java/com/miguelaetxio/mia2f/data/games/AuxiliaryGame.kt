package com.miguelaetxio.mia2f.data.games

/**
 * A past participle and whether it goes with être (else avoir).
 * ---
 * Un participio pasado y si va con être (si no, con avoir).
 */
data class Participle(val text: String, val isEtre: Boolean)

/**
 * "Être or avoir" game (S4, H11): fixed list, no Gemini, so it starts
 * at once and every participle has a single right answer. Verbs that
 * take both auxiliaries (passer, monter, descendre, sortir, rentrer,
 * retourner) and pronominal verbs are left out on purpose.
 * ---
 * Juego «Être o avoir» (S4, H11): lista fija, sin Gemini, para que
 * empiece al instante y cada participio tenga una sola respuesta. Se
 * dejan fuera a propósito los verbos que admiten los dos auxiliares
 * (passer, monter, descendre, sortir, rentrer, retourner) y los
 * pronominales.
 */
object AuxiliaryGame {

    // Decisión de Miguel Ángel (S4): 17 participios, banca de 10 s,
    // acertar resta el tiempo tardado y fallar el doble.
    // ---
    // Miguel Ángel's decision (S4): 17 participles, 10 s bank, a right
    // answer costs the time taken and a wrong one twice as much.
    const val QUESTIONS = 17
    const val START_MILLIS = 10_000L
    const val WRONG_FACTOR = 2

    private val ETRE = listOf(
        "allé", "venu", "arrivé", "parti", "entré", "resté", "tombé",
        "né", "mort", "devenu", "revenu", "parvenu", "intervenu",
        "redevenu",
    )

    private val AVOIR = listOf(
        "mangé", "fini", "pris", "fait", "vu", "eu", "été", "bu", "lu",
        "écrit", "dit", "mis", "voulu", "pu", "dû", "su", "ouvert",
        "reçu", "connu", "vécu", "choisi", "parlé", "acheté",
        "regardé", "attendu", "entendu", "perdu", "couru", "dormi",
        "compris", "appris", "offert", "suivi", "cru", "voyagé",
        "travaillé", "joué", "aimé", "rendu", "vendu",
    )

    /**
     * The participles of one game: about half with être, shuffled.
     * ---
     * Los participios de una partida: cerca de la mitad con être,
     * barajados.
     */
    fun newGame(): List<Participle> {
        val etre = ETRE.shuffled().take(QUESTIONS / 2)
        val avoir = AVOIR.shuffled().take(QUESTIONS - etre.size)
        return (
            etre.map { Participle(it, isEtre = true) } +
                avoir.map { Participle(it, isEtre = false) }
            ).shuffled()
    }
}
