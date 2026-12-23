package com.miguelaetxio.mia2f.ui.games

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.data.games.QuickGame
import com.miguelaetxio.mia2f.data.games.TimeBank
import com.miguelaetxio.mia2f.data.games.QuickGameInfo
import com.miguelaetxio.mia2f.ui.common.VoiceNotice
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors

/**
 * An "Elige rápido" game (S7, H11): the question in big letters (or
 * said by the phone's voice in the listening games), the clock running
 * down and 2 to 4 glass plaques, with the frame, sounds and credits of
 * the other games.
 * ---
 * Un juego «Elige rápido» (S7, H11): la pregunta en grande (o dicha por
 * la voz del móvil en los juegos de oído), el reloj bajando y de 2 a 4
 * placas de cristal, con el marco, los sonidos y los créditos de los
 * demás juegos.
 */
@Composable
fun QuickGameScreen(
    gameId: String,
    onBack: () -> Unit,
    viewModel: QuickGameViewModel = hiltViewModel(),
    duel: DuelRoundSpec? = null,
    onDuelRoundOver: (score: Int) -> Unit = {},
) {
    LaunchedEffect(gameId) {
        if (duel != null) {
            viewModel.openDuel(gameId, duel.unit, duel.seed, duel.round)
        } else {
            viewModel.open(gameId)
        }
    }
    val state by viewModel.state.collectAsState()
    // En duelo no hay portada: la ronda arranca sola y su puntuación se
    // manda al terminar.
    // ---
    // In a duel there is no intro: the round starts by itself and its
    // score is sent when it ends.
    LaunchedEffect(state is QuickState.Intro) {
        if (duel != null && state is QuickState.Intro) viewModel.start()
    }
    LaunchedEffect(state is QuickState.Over) {
        val over = state as? QuickState.Over
        if (duel != null && over != null) {
            onDuelRoundOver(TimeBank.score(over.level, over.right))
        }
    }
    val info by viewModel.info.collectAsState()
    val voiceStatus by viewModel.voiceStatus.collectAsState()
    val sounds = rememberGameSounds()
    CountdownSounds((state as? QuickState.Countdown)?.step, sounds)
    val playing = state as? QuickState.Playing
    LaunchedEffect(playing?.number, playing?.lastWasRight) {
        when (playing?.lastWasRight) {
            true -> sounds.right()
            false -> sounds.wrong()
            null -> Unit
        }
    }
    LowTimeTicks(playing?.millisLeft, sounds)
    val levelUp = levelUpShowing(playing?.level, sounds)
    val isOver = state is QuickState.Over
    LaunchedEffect(isOver) { if (isOver) sounds.end() }
    TimedGameFrame(
        title = info.title,
        background = playing?.let {
            timedBackground(it.lastWasRight, it.millisLeft, levelUp)
        } ?: Color.Transparent,
        onBack = onBack,
    ) {
        if (info.isListening) {
            VoiceNotice(
                status = voiceStatus,
                languageName = viewModel.languageName,
                unavailableMessage = "Sin la voz del móvil este juego " +
                    "no se puede jugar.",
                onRecheck = viewModel::recheckVoice,
            )
        }
        when (val current = state) {
            QuickState.Loading -> Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = Mia2fColors.Text)
            }
            is QuickState.Locked -> Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    current.message,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
            }
            is QuickState.Intro -> TimedIntro(
                summary = info.description + ".",
                rules = timeBankRules(info.pace) + (
                    "🏁" to "${QuickGame.QUESTIONS} preguntas o hasta " +
                        "que se acabe el tiempo"
                ) + listOfNotNull(
                    ("🔊" to "Escucha y pulsa lo que has oído; toca el " +
                        "altavoz para oírlo otra vez").takeIf {
                        info.isListening
                    },
                    "📚" to "${current.available} preguntas de las " +
                        "unidades que ya has alcanzado",
                ),
                record = recordText(current.best, "aciertos"),
                onStart = viewModel::start,
            )
            is QuickState.Countdown -> TimedCountdown(current.step)
            is QuickState.Playing ->
                Playing(current, info, viewModel, levelUp)
            is QuickState.Over -> TimedCredits(
                reason = current.reason,
                summary = listOf(
                    when (current.reason) {
                        EndReason.COMPLETED -> "¡Completado! Te sobran " +
                            "${seconds(current.millisLeft)} s."
                        EndReason.OUT_OF_TIME -> "Se acabó el tiempo."
                    },
                    "Nivel ${current.level} · aciertos: ${current.right}",
                    "Fallos: ${current.wrong}",
                    "Preguntas jugadas: ${current.reached} de " +
                        "${QuickGame.QUESTIONS}",
                ),
                isRecord = current.isRecord,
                misses = current.misses,
                onAgain = viewModel::start,
                onRecords = viewModel::backToIntro,
                onContinue = if (duel != null) onBack else null,
            )
        }
    }
}

/**
 * What a duel round needs: units, shared seed and round number.
 * ---
 * Lo que necesita una ronda de duelo: unidades, semilla común y número
 * de ronda.
 */
data class DuelRoundSpec(val unit: Int, val seed: Long, val round: Int)

@Composable
private fun ColumnScope.Playing(
    state: QuickState.Playing,
    info: QuickGameInfo,
    viewModel: QuickGameViewModel,
    levelUp: Boolean,
) {
    val question = state.question
    val answered = state.lastWasRight != null
    TimedScoreboard(
        number = state.number,
        total = QuickGame.QUESTIONS,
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
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            question.hint?.let {
                Text(
                    it,
                    fontSize = 20.sp,
                    color = Mia2fColors.TextSoft,
                    textAlign = TextAlign.Center,
                )
            }
            // En los juegos de oído el enunciado se ve al contestar.
            // ---
            // In the listening games the prompt shows once answered.
            if (info.isListening && !answered) {
                AnswerPlaque(
                    text = "🔊",
                    accent = Mia2fColors.Cyan,
                    onClick = viewModel::replay,
                    height = 96.dp,
                    fontSize = 44.sp,
                )
            } else {
                val text = if (answered) question.solved() else
                    question.prompt
                val size = promptSize(text)
                Text(
                    text,
                    fontSize = size,
                    lineHeight = size * 1.15f,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }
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
            } + question.answer,
        )
    }
    Options(question.options, answered) { viewModel.answer(it) }
}

// Cuatro opciones cortas van en rejilla de 2 × 2; si no, una debajo de
// otra a lo ancho, para que quepan las largas.
// ---
// Four short options go in a 2 × 2 grid; otherwise one under another,
// full width, so the long ones fit.
@Composable
private fun Options(
    options: List<String>,
    answered: Boolean,
    onAnswer: (String) -> Unit,
) {
    val longest = options.maxOfOrNull { it.length } ?: 0
    val size = optionSize(longest)
    val accents = listOf(
        Mia2fColors.Blue, Mia2fColors.Violet, Mia2fColors.Rose,
        Mia2fColors.Mint,
    )
    if (options.size == GRID_OPTIONS && longest <= GRID_MAX_CHARS) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            options.chunked(2).forEachIndexed { row, pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEachIndexed { column, option ->
                        AnswerPlaque(
                            text = option,
                            accent = accents[row * 2 + column],
                            onClick = { onAnswer(option) },
                            modifier = Modifier.weight(1f),
                            enabled = !answered,
                            height = 76.dp,
                            fontSize = size,
                        )
                    }
                }
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            options.forEachIndexed { index, option ->
                AnswerPlaque(
                    text = option,
                    accent = accents[index % accents.size],
                    onClick = { onAnswer(option) },
                    enabled = !answered,
                    height = if (options.size > 3) 60.dp else 70.dp,
                    fontSize = size,
                )
            }
        }
    }
}

private fun promptSize(text: String): TextUnit = when {
    text.length <= SHORT_PROMPT -> 34.sp
    text.length <= MEDIUM_PROMPT -> 26.sp
    else -> 20.sp
}

private fun optionSize(longest: Int): TextUnit = when {
    longest <= SHORT_OPTION -> 24.sp
    longest <= MEDIUM_OPTION -> 20.sp
    else -> 16.sp
}

private const val GRID_OPTIONS = 4
private const val GRID_MAX_CHARS = 9
private const val SHORT_PROMPT = 24
private const val MEDIUM_PROMPT = 60
private const val SHORT_OPTION = 12
private const val MEDIUM_OPTION = 24
