package com.miguelaetxio.mia2f.ui.games

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.data.games.AuxiliaryGame
import com.miguelaetxio.mia2f.data.games.ConcordanceGame
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * "Concordances" game: subject + être + gap in big letters, the bank
 * running down and three buttons with forms of the same participle.
 * Same look, sounds and credits as "Être o avoir".
 * ---
 * Juego «Concordancias»: sujeto + être + hueco en grande, la banca
 * bajando y tres botones con formas del mismo participio. Mismo
 * aspecto, sonidos y créditos que «Être o avoir».
 */
@Composable
fun ConcordanceGameScreen(
    onBack: () -> Unit,
    viewModel: ConcordanceGameViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val normal = MaterialTheme.colorScheme.background
    val tones = remember {
        runCatching {
            ToneGenerator(AudioManager.STREAM_MUSIC, TONE_VOLUME)
        }.getOrNull()
    }
    DisposableEffect(tones) { onDispose { tones?.release() } }
    val countdown = (state as? ConcordanceState.Countdown)?.step
    LaunchedEffect(countdown) {
        when (countdown) {
            null -> Unit
            3 -> tones?.startTone(
                ToneGenerator.TONE_PROP_BEEP2, GO_TONE_MILLIS,
            )
            else -> tones?.startTone(
                ToneGenerator.TONE_PROP_BEEP, RIGHT_TONE_MILLIS,
            )
        }
    }
    val playing = state as? ConcordanceState.Playing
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
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text("← Volver") }
        Text("Concordancias", style = MaterialTheme.typography.headlineSmall)
        when (val current = state) {
            is ConcordanceState.Intro -> {
                Text(
                    "Sale un sujeto con être («Elles sont ___», «Elle " +
                        "s'est ___») y pulsas la forma del participio " +
                        "que concuerda con él: masculino o femenino, " +
                        "singular o plural. Tienes " +
                        "${seconds(AuxiliaryGame.START_MILLIS)} s para " +
                        "${ConcordanceGame.QUESTIONS} frases: lo que " +
                        "tardas en contestar se resta del tiempo, y si " +
                        "fallas se resta el doble. Cada frase tiene un " +
                        "tope de " +
                        "${seconds(ConcordanceGame.CAP_START_MILLIS)} s " +
                        "(el fondo se va poniendo rojo): si se agota, " +
                        "es fallo. Cada fallo baja el tope " +
                        "${seconds(AuxiliaryGame.CAP_STEP_MILLIS)} s, " +
                        "hasta ${seconds(AuxiliaryGame.CAP_MIN_MILLIS)} " +
                        "s. Con ${AuxiliaryGame.WRONG_STREAK_LIMIT} " +
                        "fallos seguidos se acaba la partida. El récord " +
                        "es el número de aciertos.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    if (current.bestRight > 0) {
                        "Récord: ${current.bestRight} aciertos de " +
                            "${ConcordanceGame.QUESTIONS}"
                    } else {
                        "Sin récord todavía"
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                Button(onClick = viewModel::start) { Text("¡Empezar!") }
            }
            is ConcordanceState.Playing -> Playing(current, viewModel)
            is ConcordanceState.Countdown -> Text(
                when (current.step) {
                    1 -> "Preparados…"
                    2 -> "Listos…"
                    else -> "¡YA!"
                },
                fontSize = 56.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(vertical = 48.dp),
            )
            is ConcordanceState.Over -> Credits(current, viewModel)
        }
    }
}

@Composable
private fun Credits(
    state: ConcordanceState.Over,
    viewModel: ConcordanceGameViewModel,
) {
    val lines = buildList {
        add(
            when (state.reason) {
                EndReason.COMPLETED -> "¡Completado! Te sobran " +
                    "${seconds(state.millisLeft)} s."
                EndReason.OUT_OF_TIME -> "Se acabó el tiempo."
                EndReason.WRONG_STREAK ->
                    "${AuxiliaryGame.WRONG_STREAK_LIMIT} fallos seguidos."
            }
        )
        add("Aciertos: ${state.right}")
        add("Fallos: ${state.wrong}")
        add(
            "Frases jugadas: ${state.reached} de " +
                "${ConcordanceGame.QUESTIONS}"
        )
        if (state.isRecord) add("¡Récord nuevo!")
        if (state.misses.isNotEmpty()) {
            add("Para repasar:")
            state.misses.forEach {
                add("${it.prompt} ${it.answer} (${it.infinitive})")
            }
        }
    }
    var shown by remember(state) { mutableIntStateOf(0) }
    LaunchedEffect(state) {
        while (shown < lines.size) {
            delay(CREDIT_LINE_MILLIS)
            shown += 1
        }
    }
    Text(
        if (state.reason == EndReason.COMPLETED) "FIN" else "GAME OVER",
        fontSize = 44.sp,
        fontWeight = FontWeight.Bold,
        color = if (state.reason == EndReason.COMPLETED) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.error
        },
    )
    lines.take(shown).forEachIndexed { index, line ->
        Text(
            line,
            style = if (index == 1) {
                MaterialTheme.typography.headlineSmall
            } else {
                MaterialTheme.typography.titleMedium
            },
            color = if (line == "¡Récord nuevo!") {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
    Button(onClick = viewModel::start) { Text("Otra partida") }
    TextButton(onClick = viewModel::backToIntro) { Text("Ver récords") }
}

@Composable
private fun Playing(
    state: ConcordanceState.Playing,
    viewModel: ConcordanceGameViewModel,
) {
    Text(
        "${state.number} de ${ConcordanceGame.QUESTIONS} · " +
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
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(
            state.question.infinitive,
            fontSize = 20.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "${state.question.prompt} " +
                if (state.lastWasRight == null) "___" else state.question.answer,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    state.lastWasRight?.let { isRight ->
        Text(
            when {
                isRight -> "✓ Bien: "
                state.isTimeout -> "⏱ Tiempo: era "
                else -> "✗ Era "
            } + state.question.answer,
            color = if (isRight) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.error
            },
            style = MaterialTheme.typography.titleMedium,
        )
    }
    // Tres botones a lo ancho, uno debajo de otro: las formas largas
    // (réveillées) no caben en tres columnas.
    // ---
    // Three full-width buttons, one under another: the long forms
    // (réveillées) do not fit in three columns.
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        state.question.options.forEach { option ->
            Button(
                onClick = { viewModel.answer(option) },
                enabled = state.lastWasRight == null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(BUTTON_HEIGHT.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                ),
            ) {
                Text(option, fontSize = 26.sp)
            }
        }
    }
}

private fun backgroundFor(state: ConcordanceState, normal: Color): Color {
    val playing = state as? ConcordanceState.Playing ?: return normal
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
private const val BUTTON_HEIGHT = 72
private const val MAX_SHIFT = 0.85f
private const val TONE_VOLUME = 80
private const val RIGHT_TONE_MILLIS = 120
private const val WRONG_TONE_MILLIS = 250
private const val GO_TONE_MILLIS = 300
private const val CREDIT_LINE_MILLIS = 400L
private val FLASH_RED = Color(0xFFE53935)
private val FLASH_GREEN = Color(0xFF43A047)
