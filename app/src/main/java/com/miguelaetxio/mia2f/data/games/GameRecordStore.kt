package com.miguelaetxio.mia2f.data.games

import android.content.Context
import com.miguelaetxio.mia2f.data.course.CourseRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Best scores of each game on this phone: whole game and each round.
 * Plain SharedPreferences; not part of the progress backup.
 * ---
 * Récords de cada juego en este móvil: partida y cada tanda.
 * SharedPreferences normales; no entran en la copia de progreso.
 */
@Singleton
class GameRecordStore @Inject constructor(
    @ApplicationContext context: Context,
    private val courseRepository: CourseRepository,
) {

    private val prefs =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Best whole-game score, 0 if never played.
     * ---
     * Récord de partida, 0 si nunca se ha jugado.
     */
    fun bestGame(kind: GameKind): Int = prefs.getInt(gameKey(kind), 0)

    /**
     * Best score of a round (index from 0), 0 if never played.
     * ---
     * Récord de una tanda (índice desde 0), 0 si nunca se ha jugado.
     */
    fun bestRound(kind: GameKind, round: Int): Int =
        prefs.getInt(roundKey(kind, round), 0)

    /**
     * Saves the game score if it beats the record. True if it did.
     * ---
     * Guarda la puntuación de la partida si bate el récord. True si
     * lo bate.
     */
    fun saveGame(kind: GameKind, points: Int): Boolean =
        saveIfBetter(gameKey(kind), points)

    /**
     * Saves a round score if it beats the record. True if it did.
     * ---
     * Guarda la puntuación de una tanda si bate el récord. True si lo
     * bate.
     */
    fun saveRound(kind: GameKind, round: Int, points: Int): Boolean =
        saveIfBetter(roundKey(kind, round), points)

    /**
     * "Être or avoir": most right answers in one game (Miguel Ángel,
     * S4: the record is about getting them right, not going far).
     * ---
     * «Être o avoir»: más aciertos en una partida (Miguel Ángel, S4:
     * el récord es acertar, no llegar lejos).
     */
    fun bestAuxiliaryRight(): Int = prefs.getInt(KEY_AUX_RIGHT, 0)

    /**
     * Saves an "être or avoir" game; true if it beats the record.
     * ---
     * Guarda una partida de «être o avoir»; true si bate el récord.
     */
    fun saveAuxiliary(right: Int): Boolean =
        saveIfBetter(KEY_AUX_RIGHT, right)

    /**
     * "Concordances": most right answers in one game, with its own key.
     * ---
     * «Concordancias»: más aciertos en una partida, con su propia clave.
     */
    fun bestConcordanceRight(): Int = prefs.getInt(KEY_CONCORD_RIGHT, 0)

    /**
     * Saves a "Concordances" game; true if it beats the record.
     * ---
     * Guarda una partida de «Concordancias»; true si bate el récord.
     */
    fun saveConcordance(right: Int): Boolean =
        saveIfBetter(KEY_CONCORD_RIGHT, right)

    private fun saveIfBetter(key: String, points: Int): Boolean {
        if (points <= prefs.getInt(key, 0)) return false
        prefs.edit().putInt(key, points).apply()
        return true
    }

    // Los juegos de parejas sirven para cualquier curso: récords por
    // curso (S6, H14). Los de fr-a2 conservan su clave de antes.
    // ---
    // Pair games work for any course: records per course (S6, H14).
    // Those of fr-a2 keep their old key.
    private val coursePrefix: String
        get() = courseRepository.activeCourseId.value.let {
            if (it == CourseRepository.DEFAULT_COURSE_ID) "" else "${it}_"
        }

    private fun gameKey(kind: GameKind) = "game_$coursePrefix${kind.name}"

    private fun roundKey(kind: GameKind, round: Int) =
        "round_$coursePrefix${kind.name}_$round"

    private companion object {
        const val PREFS_NAME = "game_records"
        const val KEY_AUX_RIGHT = "auxiliary_right_50cap"
        const val KEY_CONCORD_RIGHT = "concordance_right_50cap"
    }
}
