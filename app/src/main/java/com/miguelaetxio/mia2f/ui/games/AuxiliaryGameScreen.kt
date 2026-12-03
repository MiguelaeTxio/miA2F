package com.miguelaetxio.mia2f.ui.games

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.data.games.AuxiliaryGame
import java.util.Locale

/**
 * "Être or avoir" game: the participle in big letters, the bank
 * running down and two big buttons.
 * ---
 * Juego «être o avoir»: el participio en grande, la banca bajando y
 * dos botones grandes.
 */
@Composable
fun AuxiliaryGameScreen(
    onBack: () -> Unit,
    viewModel: AuxiliaryGameViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val normal = MaterialTheme.colorScheme.background
    // Pitido corto al acertar y otro distinto al fallar (Miguel Ángel,
    // S4). Si el sistema no da el generador de tonos, sin sonido.
    // ---
    // Short beep when right and a different one when wrong (Miguel
    // Ángel, S4). If the system gives no tone generator, no sound.
    val tones = remember {
        runCatching {
            ToneGenerator(AudioManager.STREAM_MUSIC, TONE_VOLUME)
        }.getOrNull()
    }
    DisposableEffect(tones) { onDispose { tones?.release() } }
    val playing = state as? AuxiliaryState.Playing
    LaunchedEffect(playing?.number, playing?.lastWasRight) {
        when (playing?.lastWasRight) {
            true -> tones?.startTone(
                ToneGenerator.TONE_PROP_BEEP, RIGHT_TONE_MILLIS,
            )
            false -> tones?.startTone(
                ToneGenerator.TONE_SUP_ERROR, WRONG_TONE_MILLIS,
            )
            null -> Unit
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundFor(state, normal))
            .padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text("← Volver") }
        Text("Être o avoir", style = MaterialTheme.typography.headlineSmall)
        when (val current = state) {
            is AuxiliaryState.Intro -> {
                Text(
                    "Sale un participio con su infinitivo y pulsas con " +
                        "qué auxiliar va: los de la regla de Dr. y Mrs. " +
                        "Vandertramp, pronominales y verbos con avoir. " +
                        "Tienes ${seconds(AuxiliaryGame.START_MILLIS)} s " +
                        "para ${AuxiliaryGame.QUESTIONS} participios: lo " +
                        "que tardas en contestar se resta del tiempo, y " +
                        "si fallas se resta el doble. Cada participio " +
                        "tiene un tope de " +
                        "${seconds(AuxiliaryGame.CAP_START_MILLIS)} s " +
                        "(el fondo se va poniendo rojo): si se agota, " +
                        "es fallo. Cada fallo baja el tope " +
                        "${seconds(AuxiliaryGame.CAP_STEP_MILLIS)} s, " +
                        "hasta ${seconds(AuxiliaryGame.CAP_MIN_MILLIS)} " +
                        "s. El récord es el número de aciertos.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    if (current.bestRight > 0) {
                        "Récord: ${current.bestRight} aciertos de " +
                            "${AuxiliaryGame.QUESTIONS}"
                    } else {
                        "Sin récord todavía"
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                Button(onClick = viewModel::start) { Text("¡Empezar!") }
            }
            is AuxiliaryState.Playing -> Playing(current, viewModel)
            is AuxiliaryState.Over -> {
                Text(
                    if (current.isCompleted) "¡Completado!" else
                        "Se acabó el tiempo",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    if (current.isCompleted) {
                        "Te sobran ${seconds(current.millisLeft)} s."
                    } else {
                        "Llegaste al participio ${current.reached} de " +
                            "${AuxiliaryGame.QUESTIONS}."
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                Text("${current.right} bien · ${current.wrong} mal")
                if (current.isRecord) {
                    Text(
                        "¡Récord nuevo!",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Button(onClick = viewModel::start) { Text("Otra partida") }
                TextButton(onClick = viewModel::backToIntro) {
                    Text("Ver récords")
                }
            }
        }
    }
}

@Composable
private fun Playing(
    state: AuxiliaryState.Playing,
    viewModel: AuxiliaryGameViewModel,
) {
    Text(
        "${state.number} de ${AuxiliaryGame.QUESTIONS} · " +
            "${state.right} bien · ${state.wrong} mal · " +
            "tope ${seconds(state.capMillis)} s",
        style = MaterialTheme.typography.bodyMedium,
    )
    Text(
        "${seconds(state.millisLeft)} s",
        fontSize = 40.sp,
        fontWeight = FontWeight.Bold,
        color = if (state.millisLeft <= LOW_MILLIS) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurface
        },
    )
    // El infinitivo deshace la ambigüedad: levé es avoir con lever
    // pero être con se lever.
    // ---
    // The infinitive removes the ambiguity: levé is avoir for lever
    // but être for se lever.
    Column(modifier = Modifier.padding(vertical = 16.dp)) {
        Text(
            state.participle.infinitive,
            fontSize = 22.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            state.participle.text,
            fontSize = 44.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    state.lastWasRight?.let { isRight ->
        Text(
            when {
                isRight -> "✓ Bien: "
                state.isTimeout -> "⏱ Tiempo: era con "
                else -> "✗ Era con "
            } + if (state.participle.isEtre) "être" else "avoir",
            color = if (isRight) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.error
            },
            style = MaterialTheme.typography.titleMedium,
        )
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(true to "être", false to "avoir").forEach { (isEtre, label) ->
            Button(
                onClick = { viewModel.answer(isEtre) },
                enabled = state.lastWasRight == null,
                modifier = Modifier
                    .weight(1f)
                    .height(BUTTON_HEIGHT.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isEtre) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.tertiary
                    },
                ),
            ) {
                Text(label, fontSize = 24.sp)
            }
        }
    }
}

// Corrimiento al rojo mientras corre el tope del participio; al
// resolverlo, destello verde (acierto) o rojo (fallo o tope) durante
// la pausa, y vuelta al color normal con el siguiente participio.
// ---
// Red shift while the participle's cap runs; once resolved, a green
// (right) or red (wrong or timeout) flash during the pause, and back
// to the normal colour with the next participle.
private fun backgroundFor(state: AuxiliaryState, normal: Color): Color {
    val playing = state as? AuxiliaryState.Playing ?: return normal
    return when (playing.lastWasRight) {
        true -> FLASH_GREEN
        false -> FLASH_RED
        null -> lerp(
            normal,
            FLASH_RED,
            (playing.elapsed.toFloat() / playing.capMillis)
                .coerceIn(0f, 1f) * MAX_SHIFT,
        )
    }
}

private fun seconds(millis: Long): String =
    String.format(Locale.getDefault(), "%.1f", millis / 1000.0)

private const val LOW_MILLIS = 3000L
private const val BUTTON_HEIGHT = 88
private const val MAX_SHIFT = 0.85f
private const val TONE_VOLUME = 80
private const val RIGHT_TONE_MILLIS = 120
private const val WRONG_TONE_MILLIS = 250
private val FLASH_RED = Color(0xFFE53935)
private val FLASH_GREEN = Color(0xFF43A047)
