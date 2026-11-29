package com.miguelaetxio.mia2f.data.gemini

/**
 * Checks Gemini's writing slips against the real text (S4): a slip
 * always shows as a difference between the answer and the corrected
 * answer in the characters of its type. If those characters are the
 * same in both, the slip is made up and is dropped. Spacing and
 * mistyped letters cannot be isolated from real errors, so they are
 * only dropped when both texts are identical.
 * ---
 * Comprueba los despistes de Gemini contra el texto real (S4): un
 * despiste siempre se ve como una diferencia entre la respuesta y la
 * corrección en los caracteres de su tipo. Si esos caracteres son los
 * mismos en las dos, el despiste es inventado y se descarta. Los
 * espacios y las letras mal tecleadas no se pueden aislar de los
 * errores reales, así que solo se descartan si los dos textos son
 * idénticos.
 */
object SlipCheck {

    private const val PUNCTUATION = ".,;:!?¿¡…"
    private const val QUOTES = "'’‘\"«»“”"

    /**
     * True if the slip can really be in the answer.
     * ---
     * True si el despiste puede estar de verdad en la respuesta.
     */
    fun isPossible(
        slip: SlipType,
        answer: String,
        corrected: String,
    ): Boolean {
        if (answer == corrected) return false
        fun same(keep: (Char) -> Boolean): Boolean =
            answer.filter(keep) == corrected.filter(keep)
        return when (slip) {
            SlipType.PUNCTUATION -> !same { it in PUNCTUATION }
            SlipType.HYPHEN -> !same { it == '-' }
            SlipType.QUOTES -> !same { it in QUOTES }
            SlipType.CAPITALS -> !same { it.isUpperCase() }
            SlipType.SPACING, SlipType.LETTER -> true
        }
    }
}
