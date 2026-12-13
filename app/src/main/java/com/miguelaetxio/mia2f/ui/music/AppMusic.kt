package com.miguelaetxio.mia2f.ui.music

import android.media.MediaPlayer
import androidx.annotation.RawRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.miguelaetxio.mia2f.R

/**
 * The app's soundtracks (Miguel Ángel, S6): original loops composed
 * and synthesised for the app (tools/music, no third-party material).
 * ---
 * Las bandas sonoras de la app (Miguel Ángel, S6): bucles originales
 * compuestos y sintetizados para la app (tools/music, sin material de
 * terceros).
 */
enum class MusicTrack(@RawRes val res: Int) {
    // Vals de café musette para el menú.
    // ---
    // Café-musette waltz for the menu.
    MENU(R.raw.menu_music),

    // Jazz «sigiloso» para la sección de juegos.
    // ---
    // "Sneaky" jazz for the games section.
    GAMES(R.raw.games_music),
}

/**
 * Plays track in a loop, quietly; null is silence (lessons and
 * exercises, which have their own audio). Changing track switches the
 * music; keeping it (games list to a game) does not restart it. It
 * pauses when the app goes to the background.
 * ---
 * Reproduce track en bucle, bajo; null es silencio (clases y
 * ejercicios, que tienen su propio audio). Cambiar de pista cambia la
 * música; mantenerla (de la lista de juegos a un juego) no la
 * reinicia. Se pausa cuando la app pasa a segundo plano.
 */
@Composable
fun AppMusic(track: MusicTrack?) {
    val context = LocalContext.current
    val lifecycle = (context as? LifecycleOwner)?.lifecycle
    DisposableEffect(track, lifecycle) {
        val player = track?.let {
            runCatching {
                MediaPlayer.create(context, it.res)?.apply {
                    isLooping = true
                    setVolume(VOLUME, VOLUME)
                }
            }.getOrNull()
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> player?.start()
                Lifecycle.Event.ON_PAUSE -> player?.pause()
                else -> Unit
            }
        }
        if (lifecycle == null) player?.start()
        lifecycle?.addObserver(observer)
        onDispose {
            lifecycle?.removeObserver(observer)
            player?.release()
        }
    }
}

/**
 * Whether the game sound effects (beeps) are on, from Settings (S6).
 * ---
 * Si los sonidos de los juegos (pitidos) están activados, según
 * Ajustes (S6).
 */
val LocalSoundEffects = compositionLocalOf { true }

private const val VOLUME = 0.35f
