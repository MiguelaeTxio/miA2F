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
