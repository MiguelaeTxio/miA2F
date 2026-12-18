package com.miguelaetxio.mia2f.ui.games

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.data.games.GamePace
import com.miguelaetxio.mia2f.data.games.GameKind
import com.miguelaetxio.mia2f.data.games.TimeBank
import com.miguelaetxio.mia2f.ui.theme.FitText
import com.miguelaetxio.mia2f.ui.theme.GlassButtonBox
import com.miguelaetxio.mia2f.ui.theme.GlassPanel
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors

/**
 * One matching game: intro with the rules and the record, the board
 * against the shared clock and the result. Glass style, no scrolling
 * (S5, H13; one game against the clock since S6).
 * ---
 * Una partida de parejas: presentación con las reglas y el récord, el
 * tablero contra el reloj común y el resultado. Estilo de cristal, sin
 * desplazar (S5, H13; una partida contra el reloj desde S6).
 */
@Composable
fun GameScreen(
    kind: GameKind,
    onBack: () -> Unit,
    viewModel: GameViewModel = hiltViewModel(),
) {
    LaunchedEffect(viewModel) { viewModel.start(kind) }
    val state by viewModel.state.collectAsState()
    // Igual que en todos los juegos (S6): tres pitidos de salida,
    // pitido al acertar y al fallar, pitidos con menos de 3 s y aviso
    // al acabar; la pantalla se tiñe de rojo con menos de 3 s y
    // destella verde o roja con cada intento.
    // ---
    // The same as in every game (S6): three starting beeps, a beep when
    // right and when wrong, beeps under 3 s and an alert at the end;
    // the screen turns red under 3 s and flashes green or red with each
    // try.
    val sounds = rememberGameSounds()
    CountdownSounds((state as? GameState.Countdown)?.step, sounds)
    val playing = state as? GameState.Playing
    LaunchedEffect(playing?.matches, playing?.misses) {
        when (playing?.flash) {
            true -> sounds.right()
            false -> sounds.wrong()
            null -> Unit
        }
    }
    LowTimeTicks(playing?.millisLeft, sounds)
    val levelUp = levelUpShowing(playing?.level, sounds)
    val isOver = state is GameState.GameOver
    LaunchedEffect(isOver) { if (isOver) sounds.end() }
    TimedGameFrame(
        title = kind.title,
        background = playing?.let {
            timedBackground(it.flash, it.millisLeft, levelUp)
        } ?: Color.Transparent,
        onBack = onBack,
    ) {
        when (val current = state) {
            is GameState.Countdown -> TimedCountdown(current.step)
            is GameState.Loading -> Centered {
                CircularProgressIndicator(color = Mia2fColors.Text)
                Text(current.message, textAlign = TextAlign.Center)
            }
            is GameState.Failed -> {
                Centered {
                    Text(
                        current.message,
                        textAlign = TextAlign.Center,
                        color = if (current.isOffline) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                }
                AnswerPlaque(
                    text = "Reintentar",
                    accent = Mia2fColors.Blue,
                    onClick = viewModel::retry,
                    height = 64.dp,
                    fontSize = 20.sp,
                )
            }
            is GameState.Intro -> TimedIntro(
                summary = kind.description,
                rules = timeBankRules(GamePace.PAIRS) + (
                    "🔁" to "El tablero se rellena: sigue hasta que se " +
                        "acabe el tiempo"
                ),
                record = recordText(current.best, "parejas"),
                onStart = viewModel::startGame,
            )
            is GameState.Playing -> Board(current, viewModel, levelUp)
            is GameState.GameOver -> {
                Centered {
                    Text(
                        "GAME OVER",
                        fontSize = 44.sp,
                        lineHeight = 51.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        "Nivel ${current.level} · ${current.matches} parejas",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "Fallos: ${current.misses}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        if (current.isRecord) {
                            "¡Récord nuevo!"
                        } else {
                            recordText(current.best, "parejas")
                        },
                        color = Mia2fColors.Amber,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AnswerPlaque(
                        text = "Otra partida",
                        accent = Mia2fColors.Mint,
                        onClick = viewModel::startGame,
                        modifier = Modifier.weight(1f),
                        height = 64.dp,
                        fontSize = 18.sp,
                    )
                    AnswerPlaque(
                        text = "Volver a Juegos",
                        accent = Color.White,
                        onClick = onBack,
                        modifier = Modifier.weight(1f),
                        height = 64.dp,
                        fontSize = 18.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Centered(content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
private fun ColumnScope.Board(
    state: GameState.Playing,
    viewModel: GameViewModel,
    levelUp: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (levelUp) {
                "¡Nivel ${state.level}!"
            } else {
                "Nivel ${state.level} · ✓ ${state.matches}   ✗ ${state.misses}"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (levelUp) FontWeight.Bold else FontWeight.Normal,
            color = if (levelUp) Mia2fColors.Amber else
                MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            "${seconds(state.millisLeft)} s",
            fontSize = 40.sp,
            lineHeight = 46.sp,
            fontWeight = FontWeight.Bold,
            color = if (state.millisLeft < TimeBank.LOW_MILLIS) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
    // Las fichas reparten el alto disponible (hasta un máximo), así
    // que el tablero cabe sin desplazar.
    // ---
    // The tiles share out the available height (up to a maximum), so
    // the board fits without scrolling.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        listOf(true, false).forEach { isLeft ->
            val tiles = if (isLeft) state.left else state.right
            val selected = if (isLeft) state.selectedLeft else
                state.selectedRight
            val wrong = if (isLeft) state.wrongLeft else state.wrongRight
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tiles.forEachIndexed { index, tile ->
                    val slot = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .height(TILE_HEIGHT.dp)
                    if (tile == null) {
                        Spacer(modifier = slot)
                    } else {
                        Tile(
                            text = tile.text,
                            isSelected = index == selected,
                            isWrong = index == wrong,
                            onClick = { viewModel.tap(isLeft, index) },
                            modifier = slot,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Tile(
    text: String,
    isSelected: Boolean,
    isWrong: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    GlassButtonBox(
        onClick = onClick,
        modifier = modifier,
        accent = when {
            isWrong -> Mia2fColors.Rose
            isSelected -> Mia2fColors.Blue
            else -> Color.White
        },
        corner = 16.dp,
        // La ficha elegida o fallada, mucho más intensa que el resto.
        // ---
        // The chosen or wrong tile, much more intense than the rest.
        strength = if (isWrong || isSelected) 2.6f else 0.7f,
    ) {
        FitText(
            text,
            modifier = Modifier.padding(horizontal = 6.dp),
            maxFontSize = 14.sp,
            minFontSize = 9.sp,
            maxLines = 2,
            fontWeight = if (isSelected) FontWeight.Bold else
                FontWeight.Normal,
        )
    }
}

private const val TILE_HEIGHT = 52
