package com.miguelaetxio.mia2f.data.sound

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Music and sound effects on or off (Miguel Ángel, S6), saved on this
 * phone; both on by default.
 * ---
 * Música y efectos de sonido activados o no (Miguel Ángel, S6),
 * guardados en este móvil; los dos activados por defecto.
 */
@Singleton
class SoundSettings @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _music = MutableStateFlow(prefs.getBoolean(KEY_MUSIC, true))
    val music: StateFlow<Boolean> = _music.asStateFlow()

    private val _effects =
        MutableStateFlow(prefs.getBoolean(KEY_EFFECTS, true))
    val effects: StateFlow<Boolean> = _effects.asStateFlow()

    /**
     * Turns the soundtracks on or off.
     * ---
     * Activa o desactiva las bandas sonoras.
     */
    fun setMusic(on: Boolean) {
        prefs.edit().putBoolean(KEY_MUSIC, on).apply()
        _music.value = on
    }

    /**
     * Turns the game sounds (beeps) on or off.
     * ---
     * Activa o desactiva los sonidos de los juegos (pitidos).
     */
    fun setEffects(on: Boolean) {
        prefs.edit().putBoolean(KEY_EFFECTS, on).apply()
        _effects.value = on
    }

    private companion object {
        const val PREFS_NAME = "sound"
        const val KEY_MUSIC = "music"
        const val KEY_EFFECTS = "effects"
    }
}
