package com.miguelaetxio.mia2f.data.games

/**
 * A subject whose gender and number leave no doubt.
 * ---
 * Un sujeto cuyo género y número no dejan duda.
 */
data class ConcordanceSubject(
    val text: String,
    val isFeminine: Boolean,
    val isPlural: Boolean,
)

/**
 * One "Concordances" question: "Elles sont ___" with three forms of the
 * same participle, one right.
 * ---
 * Una pregunta de «Concordancias»: «Elles sont ___» con tres formas del
 * mismo participio, una correcta.
 */
data class ConcordanceQuestion(
    val infinitive: String,
    val prompt: String,
    val answer: String,
    val options: List<String>,
)

/**
 * "Concordances" game (S5, H11): the être participles of "Être o avoir"
 * (the 17 of the rule and the pronominal verbs) agreeing with a subject
 * of clear gender and number. Fixed lists, no Gemini; same rules and
 * timing as "Être o avoir" (AuxiliaryGame).
 * ---
 * Juego «Concordancias» (S5, H11): los participios con être de «Être o
 * avoir» (los 17 de la regla y los pronominales) concordando con un
 * sujeto de género y número claros. Listas fijas, sin Gemini; mismas
 * reglas y tiempos que «Être o avoir» (AuxiliaryGame).
 */
object ConcordanceGame {

    // Partida de 50, como «Être o avoir» (Miguel Ángel, S4).
    // ---
    // A 50-question game, like "Être o avoir" (Miguel Ángel, S4).
    const val QUESTIONS = 50
    const val OPTIONS = 3

    // Tope inicial por frase más largo que en «Être o avoir»: hay que
    // leer una frase y elegir entre tres (Miguel Ángel, S5: «hiper
    // difícil»). Baja igual: 0,25 s por fallo hasta 0,5 s.
    // ---
    // Longer starting cap per sentence than in "Être o avoir": a
    // sentence to read and three options (Miguel Ángel, S5: "far too
    // hard"). It drops the same: 0.25 s per fault down to 0.5 s.
    const val CAP_START_MILLIS = 2_500L

    fun capFor(faults: Int): Long =
        (CAP_START_MILLIS - faults * AuxiliaryGame.CAP_STEP_MILLIS)
            .coerceAtLeast(AuxiliaryGame.CAP_MIN_MILLIS)

    // Solo il, elle, ils, elles y sujetos nominales (Miguel Ángel, S4):
    // nada de je, tu, nous ni vous. Sin sujetos mixtos.
    // ---
    // Only il, elle, ils, elles and noun subjects (Miguel Ángel, S4): no
    // je, tu, nous or vous. No mixed subjects.
    private val SUBJECTS = listOf(
        ConcordanceSubject("Il", isFeminine = false, isPlural = false),
        ConcordanceSubject("Paul", isFeminine = false, isPlural = false),
        ConcordanceSubject("Mon frère", isFeminine = false, isPlural = false),
        ConcordanceSubject("Le garçon", isFeminine = false, isPlural = false),
        ConcordanceSubject("Elle", isFeminine = true, isPlural = false),
        ConcordanceSubject("Marie", isFeminine = true, isPlural = false),
        ConcordanceSubject("Ma sœur", isFeminine = true, isPlural = false),
        ConcordanceSubject("La fille", isFeminine = true, isPlural = false),
        ConcordanceSubject("Ils", isFeminine = false, isPlural = true),
        ConcordanceSubject("Paul et Luc", isFeminine = false, isPlural = true),
        ConcordanceSubject("Mes frères", isFeminine = false, isPlural = true),
        ConcordanceSubject("Les garçons", isFeminine = false, isPlural = true),
        ConcordanceSubject("Elles", isFeminine = true, isPlural = true),
        ConcordanceSubject("Marie et Sophie", isFeminine = true, isPlural = true),
        ConcordanceSubject("Mes sœurs", isFeminine = true, isPlural = true),
        ConcordanceSubject("Les filles", isFeminine = true, isPlural = true),
    )

    /**
     * The four forms of a participle: masculine and feminine, singular
     * and plural. A masculine form ending in -s (assis) does not add
     * another -s, so it may give only three different texts.
     * ---
     * Las cuatro formas de un participio: masculino y femenino, singular
     * y plural. Un masculino acabado en -s (assis) no añade otra -s, así
     * que puede dar solo tres textos distintos.
     */
    fun formFor(participle: String, isFeminine: Boolean, isPlural: Boolean):
        String {
        val base = if (isFeminine) participle + "e" else participle
        return when {
            !isPlural -> base
            base.endsWith("s") -> base
            else -> base + "s"
        }
    }

    private fun allForms(participle: String): List<String> =
        listOf(false, true).flatMap { isFeminine ->
            listOf(false, true).map { isPlural ->
                formFor(participle, isFeminine, isPlural)
            }
        }.distinct()

    private fun isPronominal(infinitive: String) =
        infinitive.startsWith("se ") || infinitive.startsWith("s'")

    private fun question(
        infinitive: String,
        participle: String,
        subject: ConcordanceSubject,
    ): ConcordanceQuestion {
        val verb = when {
            isPronominal(infinitive) && subject.isPlural -> "se sont"
            isPronominal(infinitive) -> "s'est"
            subject.isPlural -> "sont"
            else -> "est"
        }
        val answer = formFor(participle, subject.isFeminine, subject.isPlural)
        val others = allForms(participle).filter { it != answer }
            .shuffled().take(OPTIONS - 1)
        return ConcordanceQuestion(
            infinitive = infinitive,
            prompt = "${subject.text} $verb",
            answer = answer,
            options = (others + answer).shuffled(),
        )
    }

    /**
     * The questions of one game: every être verb of "Être o avoir" once
     * (the 17 of the rule and the pronominal ones), the rest up to 50
     * a second time, chosen at random, each with a random subject, never
     * the same verb with the same subject twice; shuffled.
     * ---
     * Las preguntas de una partida: cada verbo con être de «Être o
     * avoir» una vez (los 17 de la regla y los pronominales), el resto
     * hasta 50 por segunda vez, al azar, cada uno con un sujeto al azar, sin
     * repetir verbo con el mismo sujeto; barajadas.
     */
    fun newGame(): List<ConcordanceQuestion> {
        val verbs = AuxiliaryGame.VANDERTRAMP + AuxiliaryGame.PRONOMINAL
        val picks = verbs + verbs.shuffled().take(QUESTIONS - verbs.size)
        val used = mutableSetOf<Pair<String, String>>()
        return picks.map { (infinitive, participle) ->
            val subject = SUBJECTS.shuffled()
                .first { (infinitive to it.text) !in used }
            used += infinitive to subject.text
            question(infinitive, participle, subject)
        }.shuffled()
    }
}
