package com.miguelaetxio.mia2f.data.games

import android.content.Context
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.data.streak.StreakStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Best scores of each game on this phone.
 * Plain SharedPreferences; not part of the progress backup.
 * ---
 * Récords de cada juego en este móvil.
 * SharedPreferences normales; no entran en la copia de progreso.
 */
@Singleton
class GameRecordStore @Inject constructor(
    @ApplicationContext context: Context,
    private val courseRepository: CourseRepository,
    private val streakStore: StreakStore,
) {

    private val prefs =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Best score of a matching game (TimeBank.score: level and pairs),
     * 0 if never played.
     * ---
     * Récord de un juego de parejas (TimeBank.score: nivel y parejas),
     * 0 si nunca se ha jugado.
     */
    fun bestGame(kind: GameKind): Int = prefs.getInt(gameKey(kind), 0)

    /**
     * Saves a matching game score if it beats the record. True if so.
     * ---
     * Guarda la puntuación de una partida de parejas si bate el récord.
     * True si lo bate.
     */
    fun saveGame(kind: GameKind, score: Int): Boolean =
        saveIfBetter(gameKey(kind), score)

    /**
     * "Être or avoir": best score (TimeBank.score: level and right
     * answers; Miguel Ángel, S4: the record is about getting them
     * right).
     * ---
     * «Être o avoir»: récord (TimeBank.score: nivel y aciertos; Miguel
     * Ángel, S4: el récord es acertar).
     */
    fun bestAuxiliary(): Int = prefs.getInt(KEY_AUX, 0)

    /**
     * Saves an "être or avoir" score; true if it beats the record.
     * ---
     * Guarda una puntuación de «être o avoir»; true si bate el récord.
     */
    fun saveAuxiliary(score: Int): Boolean = saveIfBetter(KEY_AUX, score)

    /**
     * "Concordances": best score, with its own key.
     * ---
     * «Concordancias»: récord, con su propia clave.
     */
    fun bestConcordance(): Int = prefs.getInt(KEY_CONCORD, 0)

    /**
     * Saves a "Concordances" score; true if it beats the record.
     * ---
     * Guarda una puntuación de «Concordancias»; true si bate el récord.
     */
    fun saveConcordance(score: Int): Boolean =
        saveIfBetter(KEY_CONCORD, score)

    /**
     * "Elige rápido" game (S7, H11): best score, per course and game.
     * ---
     * Juego «Elige rápido» (S7, H11): récord, por curso y juego.
     */
    fun bestQuick(gameId: String): Int = prefs.getInt(quickKey(gameId), 0)

    /**
     * Saves an "Elige rápido" score; true if it beats the record.
     * ---
     * Guarda una puntuación de «Elige rápido»; true si bate el récord.
     */
    fun saveQuick(gameId: String, score: Int): Boolean =
        saveIfBetter(quickKey(gameId), score)

    /**
     * Every best score of this phone, by record key: what goes to the
     * leaderboards (S8, H16). The key already carries the course.
     * ---
     * Todos los récords de este móvil, por clave: lo que va a las
     * clasificaciones (S8, H16). La clave ya lleva el curso.
     */
    fun allBests(): Map<String, Int> = prefs.all
        .mapNotNull { (key, value) -> (value as? Int)?.let { key to it } }
        .filter { it.second > 0 && it.first.endsWith(LEVEL_SUFFIX) }
        .toMap()

    fun gameRecordKey(kind: GameKind) = gameKey(kind)

    fun quickRecordKey(gameId: String) = quickKey(gameId)

    val auxiliaryRecordKey: String get() = KEY_AUX

    val concordanceRecordKey: String get() = KEY_CONCORD

    private fun quickKey(gameId: String) =
        "quick_${courseRepository.activeCourseId.value}_${gameId}_level"

    private fun saveIfBetter(key: String, points: Int): Boolean {
        val old = prefs.getInt(key, 0)
        // Toda partida terminada pasa por aquí: cuenta para la racha y
        // puede dar un comodín (S8, H16).
        // ---
        // Every finished game goes through here: it counts for the
        // streak and may give a shield (S8, H16).
        streakStore.onGameFinished(key, old, points)
        if (points <= old) return false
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

    // Claves nuevas con los niveles (S6): la puntuación guarda nivel y
    // número juntos (TimeBank.score), no comparable con la de antes.
    // ---
    // New keys with levels (S6): the score keeps level and count
    // together (TimeBank.score), not comparable with the earlier one.
    private fun gameKey(kind: GameKind) =
        "game_$coursePrefix${kind.name}_level"

    private companion object {
        const val PREFS_NAME = "game_records"
        const val KEY_AUX = "auxiliary_level"
        const val KEY_CONCORD = "concordance_level"

        // Solo las claves con niveles (desde S6): las anteriores no son
        // comparables.
        // ---
        // Only the keys with levels (since S6): older ones are not
        // comparable.
        const val LEVEL_SUFFIX = "_level"
    }
}
