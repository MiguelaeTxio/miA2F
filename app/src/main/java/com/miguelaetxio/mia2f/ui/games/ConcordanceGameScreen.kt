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
import com.miguelaetxio.mia2f.data.games.GamePace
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
    val levelUp = levelUpShowing(playing?.level, sounds)
    val isOver = state is ConcordanceState.Over
    LaunchedEffect(isOver) { if (isOver) sounds.end() }
    TimedGameFrame(
        title = "Concordancias",
        background = playing?.let {
            timedBackground(it.lastWasRight, it.millisLeft, levelUp)
        } ?: Color.Transparent,
        onBack = onBack,
    ) {
        when (val current = state) {
            is ConcordanceState.Intro -> TimedIntro(
                summary = "Sale un sujeto con être («Elles sont ___») y " +
                    "pulsas la forma del participio que concuerda.",
                rules = timeBankRules(GamePace.CONCORDANCE) + (
                    "🏁" to "${ConcordanceGame.QUESTIONS} frases o hasta " +
                        "que se acabe el tiempo"
                ),
                record = recordText(current.best, "aciertos"),
                onStart = viewModel::start,
            )
            is ConcordanceState.Countdown -> TimedCountdown(current.step)
            is ConcordanceState.Playing -> Playing(current, viewModel, levelUp)
            is ConcordanceState.Over -> TimedCredits(
                reason = current.reason,
                summary = listOf(
                    when (current.reason) {
                        EndReason.COMPLETED -> "¡Completado! Te sobran " +
                            "${seconds(current.millisLeft)} s."
                        EndReason.OUT_OF_TIME -> "Se acabó el tiempo."
                    },
                    "Nivel ${current.level} · aciertos: ${current.right}",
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
    levelUp: Boolean,
) {
    TimedScoreboard(
        number = state.number,
        total = ConcordanceGame.QUESTIONS,
        level = state.level,
        right = state.right,
        wrong = state.wrong,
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
    if (levelUp) {
        LevelUpBanner(state.level)
    } else {
        TimedVerdict(
            isRight = state.lastWasRight,
            text = when {
                state.lastWasRight == true -> "✓ Bien: "
                else -> "✗ Era "
            } + state.question.answer,
        )
    }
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

