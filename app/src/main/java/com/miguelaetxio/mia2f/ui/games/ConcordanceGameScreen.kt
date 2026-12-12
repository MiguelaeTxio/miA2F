package com.miguelaetxio.mia2f.ui.games

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.data.games.AuxiliaryGame
import com.miguelaetxio.mia2f.data.games.ConcordanceGame
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors

/**
 * "Concordances" game: subject + être + gap in big letters, the bank
 * running down and three glass plaques with forms of the same
 * participle (redesigned S5, H13).
 * ---
 * Juego «Concordancias»: sujeto + être + hueco en grande, la banca
 * bajando y tres placas de cristal con formas del mismo participio
 * (rediseñado S5, H13).
 */
@Composable
fun ConcordanceGameScreen(
    onBack: () -> Unit,
    viewModel: ConcordanceGameViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val sounds = rememberGameSounds()
    CountdownSounds((state as? ConcordanceState.Countdown)?.step, sounds)
    val playing = state as? ConcordanceState.Playing
    LaunchedEffect(playing?.number, playing?.lastWasRight) {
        when (playing?.lastWasRight) {
            true -> sounds.right()
            false -> sounds.wrong()
            null -> Unit
        }
    }
    LowTimeTicks(playing?.millisLeft, sounds)
    TimedGameFrame(
        title = "Concordancias",
        background = playing?.let {
            timedBackground(it.lastWasRight, it.elapsed, it.capMillis)
        } ?: Color.Transparent,
        onBack = onBack,
    ) {
        when (val current = state) {
            is ConcordanceState.Intro -> TimedIntro(
                summary = "Sale un sujeto con être («Elles sont ___») y " +
                    "pulsas la forma del participio que concuerda.",
                rules = listOf(
                    "⏱" to "${seconds(AuxiliaryGame.START_MILLIS)} s de " +
                        "banca para ${ConcordanceGame.QUESTIONS} frases",
                    "➖" to "Lo que tardas se resta; si fallas, el doble",
                    "🔥" to "Tope por frase: " +
                        "${seconds(ConcordanceGame.CAP_START_MILLIS)} s, " +
                        "baja ${seconds(AuxiliaryGame.CAP_STEP_MILLIS)} s " +
                        "por fallo (mín. " +
                        "${seconds(AuxiliaryGame.CAP_MIN_MILLIS)} s)",
                    "💥" to "${AuxiliaryGame.WRONG_STREAK_LIMIT} fallos " +
                        "seguidos: fin de la partida",
                ),
                record = if (current.bestRight > 0) {
                    "🏆 Récord: ${current.bestRight} de " +
                        "${ConcordanceGame.QUESTIONS}"
                } else {
                    "Sin récord todavía"
                },
                onStart = viewModel::start,
            )
            is ConcordanceState.Countdown -> TimedCountdown(current.step)
            is ConcordanceState.Playing -> Playing(current, viewModel)
            is ConcordanceState.Over -> TimedCredits(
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
                    "Frases jugadas: ${current.reached} de " +
                        "${ConcordanceGame.QUESTIONS}",
                ),
                isRecord = current.isRecord,
                misses = current.misses.map {
                    "${it.prompt} ${it.answer} (${it.infinitive})"
                },
                onAgain = viewModel::start,
                onRecords = viewModel::backToIntro,
            )
        }
    }
}

@Composable
private fun ColumnScope.Playing(
    state: ConcordanceState.Playing,
    viewModel: ConcordanceGameViewModel,
) {
    TimedScoreboard(
        number = state.number,
        total = ConcordanceGame.QUESTIONS,
        right = state.right,
        wrong = state.wrong,
        capMillis = state.capMillis,
        millisLeft = state.millisLeft,
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                state.question.infinitive,
                fontSize = 20.sp,
                color = Mia2fColors.TextSoft,
            )
            Text(
                "${state.question.prompt} " +
                    if (state.lastWasRight == null) "___" else
                        state.question.answer,
                fontSize = 34.sp,
                lineHeight = 39.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
    }
    TimedVerdict(
        isRight = state.lastWasRight,
        text = when {
            state.lastWasRight == true -> "✓ Bien: "
            state.isTimeout -> "⏱ Tiempo: era "
            else -> "✗ Era "
        } + state.question.answer,
    )
    // Tres placas a lo ancho, una debajo de otra: las formas largas
    // (réveillées) no caben en tres columnas.
    // ---
    // Three full-width plaques, one under another: the long forms
    // (réveillées) do not fit in three columns.
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        state.question.options.forEach { option ->
            AnswerPlaque(
                text = option,
                accent = Mia2fColors.Blue,
                onClick = { viewModel.answer(option) },
                enabled = state.lastWasRight == null,
                height = 72.dp,
                fontSize = 26.sp,
            )
        }
    }
}

