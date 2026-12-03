package com.miguelaetxio.mia2f.data.games

import android.content.Context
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
     * "Être or avoir": best time left (ms) after the 17 participles,
     * 0 if never completed.
     * ---
     * «Être o avoir»: mejor tiempo sobrante (ms) tras los 17
     * participios, 0 si nunca se ha completado.
     */
    fun bestAuxiliaryLeft(): Long = prefs.getLong(KEY_AUX_LEFT, 0L)

    /**
     * "Être or avoir": furthest participle reached (1-based).
     * ---
     * «Être o avoir»: participio más lejano alcanzado (desde 1).
     */
    fun bestAuxiliaryReached(): Int = prefs.getInt(KEY_AUX_REACHED, 0)

    /**
     * Saves an "être or avoir" game; true if it beats the record:
     * more time left when completed, or further reached otherwise.
     * ---
     * Guarda una partida de «être o avoir»; true si bate el récord:
     * más tiempo sobrante si se completó, o más lejos si no.
     */
    fun saveAuxiliary(reached: Int, millisLeft: Long): Boolean {
        val bestReached = bestAuxiliaryReached()
        val bestLeft = bestAuxiliaryLeft()
        val isRecord = reached > bestReached ||
            (reached == bestReached && millisLeft > bestLeft)
        if (isRecord) {
            prefs.edit()
                .putInt(KEY_AUX_REACHED, reached)
                .putLong(KEY_AUX_LEFT, millisLeft)
                .apply()
        }
        return isRecord
    }

    private fun saveIfBetter(key: String, points: Int): Boolean {
        if (points <= prefs.getInt(key, 0)) return false
        prefs.edit().putInt(key, points).apply()
        return true
    }

    private fun gameKey(kind: GameKind) = "game_${kind.name}"

    private fun roundKey(kind: GameKind, round: Int) =
        "round_${kind.name}_$round"

    private companion object {
        const val PREFS_NAME = "game_records"
        const val KEY_AUX_LEFT = "auxiliary_left_50cap"
        const val KEY_AUX_REACHED = "auxiliary_reached_50cap"
    }
}
