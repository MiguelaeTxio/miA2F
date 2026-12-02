package com.miguelaetxio.mia2f.ui.games

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    Column(
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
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
                        "si fallas se resta el doble.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    when {
                        current.bestLeft > 0 ->
                            "Récord: te sobraron " +
                                "${seconds(current.bestLeft)} s"
                        current.bestReached > 0 ->
                            "Récord: llegaste al participio " +
                                "${current.bestReached} de " +
                                "${AuxiliaryGame.QUESTIONS}"
                        else -> "Sin récord todavía"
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
            "${state.right} bien · ${state.wrong} mal",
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
            (if (isRight) "✓ Bien: " else "✗ Era con ") +
                if (state.participle.isEtre) "être" else "avoir",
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

private fun seconds(millis: Long): String =
    String.format(Locale.getDefault(), "%.1f", millis / 1000.0)

private const val LOW_MILLIS = 3000L
private const val BUTTON_HEIGHT = 88
