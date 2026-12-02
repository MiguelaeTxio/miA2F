package com.miguelaetxio.mia2f.data.games

/**
 * A past participle and whether it goes with être (else avoir).
 * ---
 * Un participio pasado y si va con être (si no, con avoir).
 */
data class Participle(val text: String, val isEtre: Boolean)

/**
 * "Être or avoir" game (S4, H11): fixed lists, no Gemini, so it starts
 * at once. Every game has the 17 classic être participles ("maison
 * d'être"; sortir, monter, descendre, passer, rentrer and retourner
 * count as être, their intransitive use studied at A2) plus 17 avoir
 * participles that change each game, shuffled. No pronominal verbs.
 * ---
 * Juego «Être o avoir» (S4, H11): listas fijas, sin Gemini, para que
 * empiece al instante. Cada partida lleva los 17 participios clásicos
 * de être («maison d'être»; sortir, monter, descendre, passer,
 * rentrer y retourner cuentan como être, su uso intransitivo que se
 * estudia en A2) y 17 de avoir que cambian en cada partida,
 * barajados. Sin verbos pronominales.
 */
object AuxiliaryGame {

    // Decisión de Miguel Ángel (S4): los 17 de être y otros 17 de
    // avoir; acertar resta el tiempo tardado y fallar el doble. Banca
    // de 20 s: el mismo ritmo que 10 s para 17 (unos 0,59 s cada uno).
    // ---
    // Miguel Ángel's decision (S4): the 17 être ones and 17 more with
    // avoir; a right answer costs the time taken and a wrong one twice
    // as much. 20 s bank: the same pace as 10 s for 17 (about 0.59 s
    // each).
    const val AVOIR_PER_GAME = 17
    const val START_MILLIS = 20_000L
    const val WRONG_FACTOR = 2

    private val ETRE = listOf(
        "allé", "venu", "arrivé", "parti", "entré", "sorti", "monté",
        "descendu", "né", "mort", "resté", "tombé", "retourné", "passé",
        "devenu", "revenu", "rentré",
    )

    // Participios por partida: los 17 de être y AVOIR_PER_GAME de avoir.
    // ---
    // Participles per game: the 17 être ones and AVOIR_PER_GAME avoir.
    val QUESTIONS = ETRE.size + AVOIR_PER_GAME

    private val AVOIR = listOf(
        "mangé", "fini", "pris", "fait", "vu", "eu", "été", "bu", "lu",
        "écrit", "dit", "mis", "voulu", "pu", "dû", "su", "ouvert",
        "reçu", "connu", "vécu", "choisi", "parlé", "acheté",
        "regardé", "attendu", "entendu", "perdu", "couru", "dormi",
        "compris", "appris", "offert", "suivi", "cru", "voyagé",
        "travaillé", "joué", "aimé", "rendu", "vendu",
    )

    /**
     * The participles of one game: all the être ones and a different
     * set of avoir ones each time, shuffled.
     * ---
     * Los participios de una partida: todos los de être y unos de
     * avoir distintos cada vez, barajados.
     */
    fun newGame(): List<Participle> = (
        ETRE.map { Participle(it, isEtre = true) } +
            AVOIR.shuffled().take(AVOIR_PER_GAME)
                .map { Participle(it, isEtre = false) }
        ).shuffled()
}
