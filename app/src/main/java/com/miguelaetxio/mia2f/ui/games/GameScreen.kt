package com.miguelaetxio.mia2f.ui.games

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.data.games.GameKind
import com.miguelaetxio.mia2f.data.games.GameRound

/**
 * One matching game: round intro, timed board, round result and game
 * result with records.
 * ---
 * Una partida de parejas: presentación de la tanda, tablero con
 * tiempo, resultado de la tanda y de la partida con récords.
 */
@Composable
fun GameScreen(
    kind: GameKind,
    onBack: () -> Unit,
    viewModel: GameViewModel = hiltViewModel(),
) {
    LaunchedEffect(viewModel) { viewModel.start(kind) }
    val state by viewModel.state.collectAsState()
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) { Text("← Volver") }
        Text(kind.title, style = MaterialTheme.typography.headlineSmall)
        when (val current = state) {
            is GameState.Loading -> {
                CircularProgressIndicator()
                Text(current.message)
            }
            is GameState.Failed -> {
                Text(
                    current.message,
                    color = if (current.isOffline) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
                Button(onClick = viewModel::retry) { Text("Reintentar") }
            }
            is GameState.RoundIntro -> {
                Text(
                    "Tanda ${current.round + 1} de ${GameRound.ROUNDS.size}",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text("${current.rows} filas en ${current.seconds} segundos.")
                Text(
                    if (current.bestRound == 0) "Sin récord en esta tanda" else
                        "Récord de esta tanda: ${current.bestRound} puntos",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (current.round > 0) {
                    Text("Llevas ${current.total} puntos.")
                }
                Button(onClick = viewModel::startRound) { Text("¡Empezar!") }
            }
            is GameState.Playing -> Board(current, viewModel)
            is GameState.RoundOver -> {
                Text(
                    "Tanda ${current.round + 1} terminada",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    "${current.matches} aciertos · ${current.points} " +
                        "puntos (aciertos por minuto)",
                    style = MaterialTheme.typography.titleMedium,
                )
                if (current.isRecord) {
                    Text(
                        "¡Récord nuevo en esta tanda!",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Text("Total de la partida: ${current.total} puntos.")
                Button(onClick = viewModel::nextRound) {
                    Text(if (current.isLast) "Ver resultado" else
                        "Siguiente tanda")
                }
            }
            is GameState.GameOver -> {
                Text(
                    "Partida terminada",
                    style = MaterialTheme.typography.titleLarge,
                )
                current.roundPoints.forEachIndexed { index, points ->
                    Text("Tanda ${index + 1}: $points puntos")
                }
                Text(
                    "Total: ${current.total} puntos",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    if (current.isRecord) "¡Récord nuevo de la partida!" else
                        "Récord de la partida: ${current.best} puntos",
                    color = if (current.isRecord) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                Button(onClick = onBack) { Text("Volver a Juegos") }
            }
        }
    }
}

@Composable
private fun Board(state: GameState.Playing, viewModel: GameViewModel) {
    val seconds = (state.millisLeft + 999) / 1000
    Text(
        "Tanda ${state.round + 1} · ${seconds} s · ${state.matches} aciertos",
        style = MaterialTheme.typography.titleMedium,
        color = if (seconds <= LOW_TIME) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurface
        },
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(true, false).forEach { isLeft ->
            val tiles = if (isLeft) state.left else state.right
            val selected = if (isLeft) state.selectedLeft else
                state.selectedRight
            val wrong = if (isLeft) state.wrongLeft else state.wrongRight
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                tiles.forEachIndexed { index, tile ->
                    if (tile == null) {
                        Spacer(modifier = Modifier.height(TILE_HEIGHT.dp))
                    } else {
                        Tile(
                            text = tile.text,
                            isSelected = index == selected,
                            isWrong = index == wrong,
                            onClick = { viewModel.tap(isLeft, index) },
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
) {
    val modifier = Modifier
        .fillMaxWidth()
        .height(TILE_HEIGHT.dp)
    val label: @Composable () -> Unit = {
        Text(
            text,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
    when {
        isWrong -> Button(
            onClick = onClick,
            modifier = modifier,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
            ),
        ) { label() }
        isSelected -> Button(onClick = onClick, modifier = modifier) {
            label()
        }
        else -> OutlinedButton(onClick = onClick, modifier = modifier) {
            label()
        }
    }
}

private const val TILE_HEIGHT = 48
private const val LOW_TIME = 5L
