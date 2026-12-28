package com.miguelaetxio.mia2f.data.streak

import android.content.Context
import com.miguelaetxio.mia2f.data.games.TimeBank
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Streak data that is not in the class history (S8, H16): days with a
 * finished game and shields earned. It travels in the progress copy
 * (StreakBackup) and merges by union, like the classes.
 * ---
 * Datos de la racha que no están en el historial de clases (S8, H16):
 * días con una partida terminada y comodines ganados. Viaja en la copia
 * del progreso (StreakBackup) y se combina por unión, como las clases.
 */
data class StreakBackup(
    val gameDays: List<String>?,
    val earned: List<String>?,
) {
    companion object {
        fun union(a: StreakBackup?, b: StreakBackup?): StreakBackup? {
            if (a == null) return b
            if (b == null) return a
            return StreakBackup(
                gameDays = (a.gameDays.orEmpty() + b.gameDays.orEmpty())
                    .distinct().sorted(),
                earned = (a.earned.orEmpty() + b.earned.orEmpty())
                    .distinct().sorted(),
            )
        }
    }
}

/**
 * Keeps the game days, the shields earned and the reminder setting.
 * ---
 * Guarda los días con partida, los comodines ganados y el ajuste del
 * aviso.
 */
@Singleton
class StreakStore @Inject constructor(
    @ApplicationContext context: Context,
) {

    private val prefs =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _changes = MutableStateFlow(0)

    /**
     * Ticks on every change, to recompute the streak.
     * ---
     * Avanza con cada cambio, para recalcular la racha.
     */
    val changes: StateFlow<Int> = _changes.asStateFlow()

    private val _earnedEvents = MutableSharedFlow<String>(
        extraBufferCapacity = 4,
    )

    /**
     * Why a shield was just earned, for the banner.
     * ---
     * Por qué se acaba de ganar un comodín, para el aviso.
     */
    val earnedEvents: SharedFlow<String> = _earnedEvents.asSharedFlow()

    private val _reminderOn =
        MutableStateFlow(prefs.getBoolean(KEY_REMINDER, true))

    /**
     * Evening reminder on or off (Settings → Sound).
     * ---
     * Aviso de la tarde activado o no (Ajustes → Sonido).
     */
    val reminderOn: StateFlow<Boolean> = _reminderOn.asStateFlow()

    fun setReminder(on: Boolean) {
        prefs.edit().putBoolean(KEY_REMINDER, on).apply()
        _reminderOn.value = on
    }

    /**
     * Streak as it was at the last evening reminder: tells the morning
     * one whether it was lost.
     * ---
     * Racha tal como estaba en el último aviso de la tarde: le dice al
     * de la mañana si se perdió.
     */
    var lastStreak: Int
        get() = prefs.getInt(KEY_LAST_STREAK, 0)
        set(value) = prefs.edit().putInt(KEY_LAST_STREAK, value).apply()

    /**
     * The server sends the reminders by push (S8): the phone's own
     * jobs keep running but do not notify.
     * ---
     * El servidor manda los recordatorios por push (S8): los trabajos
     * del móvil siguen corriendo pero no avisan.
     */
    var serverReminders: Boolean
        get() = prefs.getBoolean(KEY_SERVER_REMINDERS, false)
        set(value) = prefs.edit()
            .putBoolean(KEY_SERVER_REMINDERS, value).apply()

    var notificationAsked: Boolean
        get() = prefs.getBoolean(KEY_ASKED, false)
        set(value) = prefs.edit().putBoolean(KEY_ASKED, value).apply()

    fun gameDays(): Set<LocalDate> =
        prefs.getStringSet(KEY_GAME_DAYS, emptySet()).orEmpty()
            .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
            .toSet()

    fun earnedDays(): List<LocalDate> =
        prefs.getStringSet(KEY_EARNED, emptySet()).orEmpty()
            .mapNotNull { entry ->
                runCatching {
                    LocalDate.parse(entry.substringBefore(SEPARATOR))
                }.getOrNull()
            }

    /**
     * A game has finished (GameRecordStore, every game): today counts,
     * and a shield is earned for beating a record or for reaching level
     * 3 or 5 for the first time.
     * ---
     * Ha terminado una partida (GameRecordStore, todos los juegos): hoy
     * cuenta, y se gana un comodín por batir un récord o por llegar por
     * primera vez al nivel 3 o al 5.
     */
    fun onGameFinished(recordKey: String, oldBest: Int, score: Int) {
        val today = LocalDate.now().toString()
        val days = prefs.getStringSet(KEY_GAME_DAYS, emptySet()).orEmpty()
        val earned = prefs.getStringSet(KEY_EARNED, emptySet()).orEmpty()
        val reasons = mutableListOf<Pair<String, String>>()
        // El primer récord de cada juego no cuenta: si no, cada juego
        // nuevo daría un comodín al estrenarlo.
        // ---
        // The first record of each game does not count: otherwise each
        // new game would give a shield on its first play.
        if (oldBest > 0 && score > oldBest) {
            reasons += "record$SEPARATOR$recordKey$SEPARATOR$score" to
                "¡Nuevo récord!"
        }
        if (score >= TimeBank.SCORE_PER_LEVEL) {
            LEVEL_MILESTONES.forEach { level ->
                if (TimeBank.levelOf(score) >= level &&
                    TimeBank.levelOf(oldBest) < level
                ) {
                    reasons += "level$SEPARATOR$recordKey$SEPARATOR$level" to
                        "¡Nivel $level alcanzado!"
                }
            }
        }
        val newEntries = reasons.map { "$today$SEPARATOR${it.first}" }
            .filter { it !in earned }
        prefs.edit()
            .putStringSet(KEY_GAME_DAYS, days + today)
            .putStringSet(KEY_EARNED, earned + newEntries)
            .apply()
        _changes.value++
        reasons.filter { "$today$SEPARATOR${it.first}" in newEntries }
            .forEach { _earnedEvents.tryEmit(it.second) }
    }

    fun backup(): StreakBackup = StreakBackup(
        gameDays = prefs.getStringSet(KEY_GAME_DAYS, emptySet()).orEmpty()
            .sorted(),
        earned = prefs.getStringSet(KEY_EARNED, emptySet()).orEmpty()
            .sorted(),
    )

    /**
     * Adds a copy's data to the local one (never removes anything).
     * ---
     * Añade los datos de una copia a los locales (nunca quita nada).
     */
    fun mergeIn(backup: StreakBackup?) {
        val merged = StreakBackup.union(backup(), backup) ?: return
        prefs.edit()
            .putStringSet(KEY_GAME_DAYS, merged.gameDays.orEmpty().toSet())
            .putStringSet(KEY_EARNED, merged.earned.orEmpty().toSet())
            .apply()
        _changes.value++
    }

    private companion object {
        const val PREFS_NAME = "streak"
        const val KEY_GAME_DAYS = "game_days"
        const val KEY_EARNED = "earned"
        const val KEY_REMINDER = "reminder"
        const val KEY_ASKED = "notification_asked"
        const val KEY_SERVER_REMINDERS = "server_reminders"
        const val KEY_LAST_STREAK = "last_streak"
        const val SEPARATOR = "|"
        val LEVEL_MILESTONES = listOf(3, 5)
    }
}
