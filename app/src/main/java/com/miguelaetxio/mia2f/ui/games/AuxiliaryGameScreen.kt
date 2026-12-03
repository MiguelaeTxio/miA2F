package com.miguelaetxio.mia2f.ui.games

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.data.games.AuxiliaryGame
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors

/**
 * "Être or avoir" game: the participle in big letters, the bank
 * running down and two big glass buttons (redesigned S5, H13).
 * ---
 * Juego «être o avoir»: el participio en grande, la banca bajando y
 * dos botones grandes de cristal (rediseñado S5, H13).
 */
@Composable
fun AuxiliaryGameScreen(
    onBack: () -> Unit,
    viewModel: AuxiliaryGameViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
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
    val countdown = (state as? AuxiliaryState.Countdown)?.step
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
    TimedGameFrame(
        title = "Être o avoir",
        background = playing?.let {
            timedBackground(it.lastWasRight, it.elapsed, it.capMillis)
        } ?: Color.Transparent,
        onBack = onBack,
    ) {
        when (val current = state) {
            is AuxiliaryState.Intro -> TimedIntro(
                summary = "Sale un participio con su infinitivo: pulsa " +
                    "con qué auxiliar va.",
                rules = listOf(
                    "⏱" to "${seconds(AuxiliaryGame.START_MILLIS)} s de " +
                        "banca para ${AuxiliaryGame.QUESTIONS} participios",
                    "➖" to "Lo que tardas se resta; si fallas, el doble",
                    "🔥" to "Tope por participio: " +
                        "${seconds(AuxiliaryGame.CAP_START_MILLIS)} s, " +
                        "baja ${seconds(AuxiliaryGame.CAP_STEP_MILLIS)} s " +
                        "por fallo (mín. " +
                        "${seconds(AuxiliaryGame.CAP_MIN_MILLIS)} s)",
                    "💥" to "${AuxiliaryGame.WRONG_STREAK_LIMIT} fallos " +
                        "seguidos: fin de la partida",
                ),
                record = if (current.bestRight > 0) {
                    "🏆 Récord: ${current.bestRight} de " +
                        "${AuxiliaryGame.QUESTIONS}"
                } else {
                    "Sin récord todavía"
                },
                onStart = viewModel::start,
            )
            is AuxiliaryState.Countdown -> TimedCountdown(current.step)
            is AuxiliaryState.Playing -> Playing(current, viewModel)
            is AuxiliaryState.Over -> TimedCredits(
                reason = current.reason,
                summary = listOf(
                    when (current.reason) {
                        EndReason.COMPLETED -> "¡Completado! Te sobran " +
                            "${seconds(current.millisLeft)} s."
                        EndReason.OUT_OF_TIME -> "Se acabó el tiempo."
                        EndReason.WRONG_STREAK ->
                            "${AuxiliaryGame.WRONG_STREAK_LIMIT} fallos " +
                                "seguidos."
                    },
                    "Aciertos: ${current.right}",
                    "Fallos: ${current.wrong}",
                    "Participios jugados: ${current.reached} de " +
                        "${AuxiliaryGame.QUESTIONS}",
                ),
                isRecord = current.isRecord,
                misses = current.misses.map {
                    "${it.infinitive} → ${it.text}: " +
                        if (it.isEtre) "être" else "avoir"
                },
                onAgain = viewModel::start,
                onRecords = viewModel::backToIntro,
            )
        }
    }
}

@Composable
private fun ColumnScope.Playing(
    state: AuxiliaryState.Playing,
    viewModel: AuxiliaryGameViewModel,
) {
    TimedScoreboard(
        number = state.number,
        total = AuxiliaryGame.QUESTIONS,
        right = state.right,
        wrong = state.wrong,
        capMillis = state.capMillis,
        millisLeft = state.millisLeft,
    )
    // El infinitivo deshace la ambigüedad: levé es avoir con lever
    // pero être con se lever.
    // ---
    // The infinitive removes the ambiguity: levé is avoir for lever
    // but être for se lever.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                state.participle.infinitive,
                fontSize = 22.sp,
                color = Mia2fColors.TextSoft,
            )
            Text(
                state.participle.text,
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
    }
    TimedVerdict(
        isRight = state.lastWasRight,
        text = when {
            state.lastWasRight == true -> "✓ Bien: "
            state.isTimeout -> "⏱ Tiempo: era con "
            else -> "✗ Era con "
        } + if (state.participle.isEtre) "être" else "avoir",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(true to "être", false to "avoir").forEach { (isEtre, label) ->
            AnswerPlaque(
                text = label,
                accent = if (isEtre) Mia2fColors.Blue else Mia2fColors.Amber,
                onClick = { viewModel.answer(isEtre) },
                enabled = state.lastWasRight == null,
                modifier = Modifier.weight(1f),
                height = 110.dp,
                fontSize = 30.sp,
            )
        }
    }
}

private const val TONE_VOLUME = 80
private const val RIGHT_TONE_MILLIS = 120
private const val WRONG_TONE_MILLIS = 250
private const val GO_TONE_MILLIS = 300
