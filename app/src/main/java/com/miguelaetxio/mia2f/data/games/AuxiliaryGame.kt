package com.miguelaetxio.mia2f.data.games

/**
 * A past participle with its infinitive, and whether it goes with
 * être (else avoir). The infinitive is shown so that every item has a
 * single answer: "levé" is avoir for lever but être for se lever.
 * ---
 * Un participio pasado con su infinitivo, y si va con être (si no, con
 * avoir). El infinitivo se muestra para que cada uno tenga una sola
 * respuesta: «levé» es avoir con lever pero être con se lever.
 */
data class Participle(
    val infinitive: String,
    val text: String,
    val isEtre: Boolean,
)

/**
 * "Être or avoir" game (S4, H11): fixed lists, no Gemini, so it starts
 * at once. Every game has the 17 classic être verbs ("Dr and Mrs
 * Vandertramp"; sortir, monter, descendre, passer, rentrer and
 * retourner count as être, their intransitive use studied at A2), some
 * pronominal verbs (always être) and as many avoir verbs as être ones,
 * changing each game, shuffled.
 * ---
 * Juego «Être o avoir» (S4, H11): listas fijas, sin Gemini, para que
 * empiece al instante. Cada partida lleva los 17 verbos clásicos de
 * être («Dr. y Mrs. Vandertramp»; sortir, monter, descendre, passer,
 * rentrer y retourner cuentan como être, su uso intransitivo de A2),
 * algunos pronominales (siempre être) y tantos de avoir como de être,
 * distintos en cada partida, barajados.
 */
object AuxiliaryGame {

    // Decisiones de Miguel Ángel (S4): los 17 de la regla siempre, más
    // pronominales; acertar resta el tiempo tardado y fallar el doble.
    // Del modelo: 8 pronominales y tantos de avoir como de être (50 en
    // total), banca de 30 s, el mismo ritmo que 10 s para 17 (unos
    // 0,6 s por participio).
    // ---
    // Miguel Ángel's decisions (S4): always the 17 of the rule, plus
    // pronominal verbs; a right answer costs the time taken and a
    // wrong one twice as much. The model's: 8 pronominal and as many
    // avoir as être (50 in all), 30 s bank, the same pace as 10 s for
    // 17 (about 0.6 s per participle).
    const val PRONOMINAL_PER_GAME = 8
    const val START_MILLIS = 30_000L
    const val WRONG_FACTOR = 2

    // Tope por participio (Miguel Ángel, S4): pasado, cuenta como
    // fallo. Empieza en 1,75 s y cada fallo (error o tope agotado) lo
    // baja 0,25 s para el resto de la partida, con suelo de 0,5 s.
    // ---
    // Per-participle cap (Miguel Ángel, S4): past it, it counts as a
    // wrong answer. Starts at 1.75 s and every fault (wrong answer or
    // timeout) lowers it by 0.25 s for the rest of the game, down to
    // 0.5 s.
    // Tres fallos seguidos (errores o topes) acaban la partida.
    // ---
    // Three faults in a row (wrong answers or timeouts) end the game.
    const val WRONG_STREAK_LIMIT = 3

    const val CAP_START_MILLIS = 1_750L
    const val CAP_STEP_MILLIS = 250L
    const val CAP_MIN_MILLIS = 500L

    fun capFor(faults: Int): Long =
        (CAP_START_MILLIS - faults * CAP_STEP_MILLIS)
            .coerceAtLeast(CAP_MIN_MILLIS)

    private val VANDERTRAMP = listOf(
        "aller" to "allé", "venir" to "venu", "arriver" to "arrivé",
        "partir" to "parti", "entrer" to "entré", "sortir" to "sorti",
        "monter" to "monté", "descendre" to "descendu",
        "naître" to "né", "mourir" to "mort", "rester" to "resté",
        "tomber" to "tombé", "retourner" to "retourné",
        "passer" to "passé", "devenir" to "devenu",
        "revenir" to "revenu", "rentrer" to "rentré",
    )

    private val PRONOMINAL = listOf(
        "se lever" to "levé", "se laver" to "lavé",
        "se coucher" to "couché", "se réveiller" to "réveillé",
        "s'habiller" to "habillé", "se promener" to "promené",
        "se dépêcher" to "dépêché", "s'amuser" to "amusé",
        "se reposer" to "reposé", "s'appeler" to "appelé",
        "se souvenir" to "souvenu", "s'asseoir" to "assis",
        "se taire" to "tu", "se marier" to "marié",
        "s'installer" to "installé", "se tromper" to "trompé",
    )

    private val AVOIR = listOf(
        "manger" to "mangé", "finir" to "fini", "prendre" to "pris",
        "faire" to "fait", "voir" to "vu", "avoir" to "eu",
        "être" to "été", "boire" to "bu", "lire" to "lu",
        "écrire" to "écrit", "dire" to "dit", "mettre" to "mis",
        "vouloir" to "voulu", "pouvoir" to "pu", "devoir" to "dû",
        "savoir" to "su", "ouvrir" to "ouvert", "recevoir" to "reçu",
        "connaître" to "connu", "vivre" to "vécu",
        "choisir" to "choisi", "parler" to "parlé",
        "acheter" to "acheté", "regarder" to "regardé",
        "attendre" to "attendu", "entendre" to "entendu",
        "perdre" to "perdu", "courir" to "couru", "dormir" to "dormi",
        "comprendre" to "compris", "apprendre" to "appris",
        "offrir" to "offert", "suivre" to "suivi", "croire" to "cru",
        "voyager" to "voyagé", "travailler" to "travaillé",
        "jouer" to "joué", "aimer" to "aimé", "rendre" to "rendu",
        "vendre" to "vendu",
    )

    // Participios por partida: los de être y los mismos de avoir.
    // ---
    // Participles per game: the être ones and as many avoir ones.
    val QUESTIONS = (VANDERTRAMP.size + PRONOMINAL_PER_GAME) * 2

    /**
     * The participles of one game: the 17 of the rule, some pronominal
     * verbs and as many avoir verbs, different each time, shuffled.
     * ---
     * Los participios de una partida: los 17 de la regla, algunos
     * pronominales y otros tantos de avoir, distintos cada vez,
     * barajados.
     */
    fun newGame(): List<Participle> {
        val etre = VANDERTRAMP +
            PRONOMINAL.shuffled().take(PRONOMINAL_PER_GAME)
        val avoir = AVOIR.shuffled().take(etre.size)
        return (
            etre.map { (inf, part) -> Participle(inf, part, isEtre = true) } +
                avoir.map { (inf, part) ->
                    Participle(inf, part, isEtre = false)
                }
            ).shuffled()
    }
}
