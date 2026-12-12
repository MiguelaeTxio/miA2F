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
import com.miguelaetxio.mia2f.data.games.GameKind
import com.miguelaetxio.mia2f.data.games.GameRound
import com.miguelaetxio.mia2f.ui.theme.GlassButtonBox
import com.miguelaetxio.mia2f.ui.theme.GlassPanel
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors

/**
 * One matching game: round intro, timed board, round result and game
 * result with records. Glass style, no scrolling (S5, H13).
 * ---
 * Una partida de parejas: presentación de la tanda, tablero con
 * tiempo, resultado de la tanda y de la partida con récords. Estilo de
 * cristal, sin desplazar (S5, H13).
 */
@Composable
fun GameScreen(
    kind: GameKind,
    onBack: () -> Unit,
    viewModel: GameViewModel = hiltViewModel(),
) {
    LaunchedEffect(viewModel) { viewModel.start(kind) }
    val state by viewModel.state.collectAsState()
    // Presión desde el principio (S6): cuenta atrás con pitidos,
    // pitido al acertar y al fallar, tic en los últimos segundos y aviso
    // al acabar la tanda; la pantalla se tiñe de rojo según corre el
    // tiempo y destella verde o roja con cada intento.
    // ---
    // Pressure from the start (S6): countdown with beeps, a beep when
    // right and when wrong, a tick in the last seconds and an alert when
    // the round ends; the screen turns red as time runs and flashes
    // green or red with each try.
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
    val roundOver = (state as? GameState.RoundOver)?.round
    LaunchedEffect(roundOver) { if (roundOver != null) sounds.end() }
    TimedGameFrame(
        title = kind.title,
        background = playing?.let {
            timedBackground(
                lastWasRight = it.flash,
                elapsed = it.totalMillis - it.millisLeft,
                capMillis = it.totalMillis,
            )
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
            is GameState.RoundIntro -> {
                Centered {
                    Text(
                        "Tanda ${current.round + 1} de " +
                            "${GameRound.ROUNDS.size}",
                        fontSize = 34.sp,
                        lineHeight = 39.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "${current.rows} filas en ${current.seconds} " +
                            "segundos",
                        style = MaterialTheme.typography.titleLarge,
                        color = Mia2fColors.TextSoft,
                    )
                    Text(
                        if (current.bestRound == 0) {
                            "Sin récord en esta tanda"
                        } else {
                            "🏆 Récord de la tanda: ${current.bestRound} " +
                                "puntos"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = Mia2fColors.Amber,
                    )
                    if (current.round > 0) {
                        Text(
                            "Llevas ${current.total} puntos",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
                AnswerPlaque(
                    text = "¡Empezar!",
                    accent = Mia2fColors.Mint,
                    onClick = viewModel::startRound,
                    height = 76.dp,
                )
            }
            is GameState.Playing -> Board(current, viewModel)
            is GameState.RoundOver -> {
                Centered {
                    Text(
                        "Tanda ${current.round + 1} terminada",
                        fontSize = 30.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "${current.matches} aciertos · ${current.points} " +
                            "puntos",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        "(aciertos por minuto)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Mia2fColors.TextSoft,
                    )
                    if (current.isRecord) {
                        Text(
                            "¡Récord nuevo en esta tanda!",
                            color = Mia2fColors.Amber,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Text(
                        "Total de la partida: ${current.total} puntos",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                AnswerPlaque(
                    text = if (current.isLast) "Ver resultado" else
                        "Siguiente tanda",
                    accent = Mia2fColors.Mint,
                    onClick = viewModel::nextRound,
                    height = 76.dp,
                    fontSize = 22.sp,
                )
            }
            is GameState.GameOver -> {
                Centered {
                    Text(
                        "Partida terminada",
                        fontSize = 32.sp,
                        lineHeight = 37.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    GlassPanel {
                        current.roundPoints.forEachIndexed { index, points ->
                            Text(
                                "Tanda ${index + 1}: $points puntos",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                    Text(
                        "Total: ${current.total} puntos",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (current.isRecord) {
                            "¡Récord nuevo de la partida!"
                        } else {
                            "🏆 Récord de la partida: ${current.best} puntos"
                        },
                        color = Mia2fColors.Amber,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                AnswerPlaque(
                    text = "Volver a Juegos",
                    accent = Color.White,
                    onClick = onBack,
                    height = 64.dp,
                    fontSize = 20.sp,
                )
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
private fun ColumnScope.Board(state: GameState.Playing, viewModel: GameViewModel) {
    val seconds = (state.millisLeft + 999) / 1000
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Tanda ${state.round + 1} · ✓ ${state.matches}",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        Text(
            "$seconds s",
            fontSize = 34.sp,
            lineHeight = 39.sp,
            fontWeight = FontWeight.Bold,
            color = if (seconds <= LOW_TIME) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
    // Las fichas reparten el alto disponible (hasta un máximo), así
    // que las 10 filas de la última tanda caben sin desplazar.
    // ---
    // The tiles share out the available height (up to a maximum), so
    // the 10 rows of the last round fit without scrolling.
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
        Text(
            text,
            fontSize = 14.sp,
            fontWeight = if (isSelected) FontWeight.Bold else
                FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}

private const val TILE_HEIGHT = 52
private const val LOW_TIME = 5L
