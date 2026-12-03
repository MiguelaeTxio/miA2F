package com.miguelaetxio.mia2f.ui.games

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.miguelaetxio.mia2f.data.games.GameKind
import com.miguelaetxio.mia2f.data.games.GameRecordStore
import com.miguelaetxio.mia2f.data.games.GameRound
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * Gives the Games section access to the records.
 * ---
 * Da a la sección Juegos acceso a los récords.
 */
@HiltViewModel
class GamesViewModel @Inject constructor(
    val recordStore: GameRecordStore,
) : ViewModel()

/**
 * Games section (S4, H11): the three matching games, how they work
 * and their records.
 * ---
 * Sección Juegos (S4, H11): los tres juegos de parejas, cómo funcionan
 * y sus récords.
 */
@Composable
fun GamesScreen(
    onBack: () -> Unit,
    onPlay: (GameKind) -> Unit,
    onPlayAuxiliary: () -> Unit,
    onPlayConcordance: () -> Unit,
    viewModel: GamesViewModel = hiltViewModel(),
) {
    Column(
        modifier = Modifier
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text("← Volver") }
        Text("Juegos", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Empareja los botones de las dos columnas antes de que se " +
                "acabe el tiempo. Tres tandas: " +
                GameRound.ROUNDS.joinToString(", ") {
                    "${it.rows} filas en ${it.seconds} s"
                } + ". Los puntos son aciertos por minuto; cuando " +
                "quedan 2 parejas entran parejas nuevas.",
            style = MaterialTheme.typography.bodySmall,
        )
        GameKind.entries.forEach { kind ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        kind.title,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        kind.description,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    val best = viewModel.recordStore.bestGame(kind)
                    Text(
                        if (best == 0) "Sin récord todavía" else
                            "Récord: $best puntos",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(onClick = { onPlay(kind) }) { Text("Jugar") }
                }
            }
        }
        // Juego distinto: participio y auxiliar contra la banca (S4).
        // ---
        // A different game: participle and auxiliary against the bank.
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Être o avoir",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    "Sale un participio y pulsas con qué auxiliar va. " +
                        "Lo que tardas se resta de tu tiempo; fallar " +
                        "resta el doble, y cada participio tiene un " +
                        "tope que baja con cada fallo.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                val bestRight =
                    viewModel.recordStore.bestAuxiliaryRight()
                Text(
                    if (bestRight > 0) {
                        "Récord: $bestRight aciertos"
                    } else {
                        "Sin récord todavía"
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                Button(onClick = onPlayAuxiliary) { Text("Jugar") }
            }
        }
        // Concordancia del participio con être, mismas reglas (S5).
        // ---
        // Participle agreement with être, same rules (S5).
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Concordancias",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    "Sale un sujeto con être y pulsas la forma del " +
                        "participio que concuerda: «Elles sont allées». " +
                        "Mismas reglas de tiempo que «Être o avoir».",
                    style = MaterialTheme.typography.bodyMedium,
                )
                val bestRight =
                    viewModel.recordStore.bestConcordanceRight()
                Text(
                    if (bestRight > 0) {
                        "Récord: $bestRight aciertos"
                    } else {
                        "Sin récord todavía"
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                Button(onClick = onPlayConcordance) { Text("Jugar") }
            }
        }
    }
}
