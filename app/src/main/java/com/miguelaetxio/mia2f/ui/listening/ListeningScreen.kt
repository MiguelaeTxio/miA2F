package com.miguelaetxio.mia2f.ui.listening

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.data.speech.VoiceStatus
import com.miguelaetxio.mia2f.data.study.Grade
import com.miguelaetxio.mia2f.ui.common.MarkdownText
import com.miguelaetxio.mia2f.ui.common.VoiceNotice
import com.miguelaetxio.mia2f.ui.theme.GlassButtonBox
import com.miguelaetxio.mia2f.ui.theme.GlassHeader
import com.miguelaetxio.mia2f.ui.theme.GlassPanel
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors

/**
 * Listening practice: hear the dialogue (text hidden), answer the
 * comprehension questions one by one, and see the transcript at the
 * end. With isReading, reading comprehension: the text is shown
 * instead of played (S4, H09). Glass style with no screen scrolling
 * (S5, H13).
 * ---
 * Práctica de escucha: oír el diálogo (con el texto oculto), contestar
 * las preguntas de comprensión una a una y ver la transcripción al
 * final. Con isReading, comprensión escrita: el texto se muestra en
 * vez de reproducirse (S4, H09). Estilo de cristal sin desplazar la
 * pantalla (S5, H13).
 */
@Composable
fun ListeningScreen(
    onBack: () -> Unit,
    isReading: Boolean = false,
    isExam: Boolean = false,
    viewModel: ListeningViewModel = hiltViewModel(),
) {
    LaunchedEffect(viewModel) { viewModel.start(isReading, isExam) }
    val state by viewModel.state.collectAsState()
    val voiceStatus by viewModel.voiceStatus.collectAsState()
    val isSpeaking by viewModel.isSpeaking.collectAsState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val working = state as? ListeningState.Working
        GlassHeader(
            title = (if (isExam) "Examen · " else "") +
                (if (isReading) "Lectura" else "Escucha") +
                (working?.let { " · ${it.unitTitle}" } ?: ""),
            onBack = onBack,
        )
        when (val current = state) {
            is ListeningState.Loading -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(color = Mia2fColors.Text)
                    Text(current.message, textAlign = TextAlign.Center)
                }
            }
            is ListeningState.Failed -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Notice(current.message, isError = !current.isOffline)
                }
                ActionPlaque("Reintentar", Mia2fColors.Blue, viewModel::retry)
            }
            is ListeningState.Working -> {
                if (isReading) {
                    // El texto ocupa lo que sobra y se desplaza solo él.
                    // ---
                    // The text takes the room left and only it scrolls.
                    GlassPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        Text(
                            current.readingText.joinToString(" "),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.verticalScroll(
                                rememberScrollState(),
                            ),
                        )
                    }
                } else {
                    VoiceNotice(
                        status = voiceStatus,
                        languageName = viewModel.languageName,
                        unavailableMessage = "Este móvil no tiene voz " +
                            "en ${viewModel.languageName}, así que no " +
                            "puede leer el diálogo.",
                        onRecheck = viewModel::recheckVoice,
                    )
                    Player(
                        canPlay = voiceStatus == VoiceStatus.READY,
                        isSpeaking = isSpeaking,
                        viewModel = viewModel,
                    )
                }
                QuestionContent(current, viewModel, isReading)
            }
            is ListeningState.Finished -> FinishedContent(current, onBack)
        }
    }
}

@Composable
private fun ActionPlaque(
    text: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    GlassButtonBox(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp),
        accent = accent,
        enabled = enabled,
    ) {
        Text(
            text,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

@Composable
private fun Player(
    canPlay: Boolean,
    isSpeaking: Boolean,
    viewModel: ListeningViewModel,
) {
    Text(
        "Escucha el diálogo las veces que quieras; el texto sale al " +
            "terminar.",
        style = MaterialTheme.typography.bodySmall,
        color = Mia2fColors.TextSoft,
    )
    if (isSpeaking) {
        ActionPlaque("⏹  Parar", Mia2fColors.Rose, viewModel::stopPlaying)
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionPlaque(
                text = "▶  Escuchar",
                accent = Mia2fColors.Blue,
                onClick = { viewModel.play(slow = false) },
                modifier = Modifier.weight(1f),
                enabled = canPlay,
            )
            ActionPlaque(
                text = "🐢  Despacio",
                accent = Mia2fColors.Violet,
                onClick = { viewModel.play(slow = true) },
                modifier = Modifier.weight(1f),
                enabled = canPlay,
            )
        }
    }
}

@Composable
private fun ColumnScope.QuestionContent(
    state: ListeningState.Working,
    viewModel: ListeningViewModel,
    isReading: Boolean,
) {
    // La respuesta se vacía al cambiar de pregunta.
    // ---
    // The answer is cleared when the question changes.
    var answer by rememberSaveable(state.number) { mutableStateOf("") }
    val correction = state.correction
    // En lectura el texto ya se lleva el alto que sobra; en escucha, la
    // pregunta.
    // ---
    // In reading the text already takes the spare height; in
    // listening, the question does.
    GlassPanel(
        modifier = if (isReading) {
            Modifier.fillMaxWidth()
        } else {
            Modifier
                .fillMaxWidth()
                .weight(1f)
        },
        accent = when {
            correction == null -> Color.White
            correction.isCorrect -> Mia2fColors.Mint
            else -> Mia2fColors.Rose
        },
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Pregunta ${state.number} de ${state.total}",
                style = MaterialTheme.typography.bodySmall,
                color = Mia2fColors.TextSoft,
            )
            Text(
                state.question,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (correction != null) {
                Text(
                    if (correction.isCorrect) "✓ Correcto" else
                        "✗ No del todo",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (correction.isCorrect) Mia2fColors.Mint else
                        Mia2fColors.Rose,
                )
                MarkdownText(
                    "**Respuesta esperada:** " +
                        "${correction.correctedAnswer}\n\n" +
                        correction.explanation
                )
            }
            if (correction == null && !state.isCorrecting) {
                state.message?.let { Notice(it, isError = !state.isOffline) }
            }
        }
    }
    val options = state.options
    if (options == null) {
        OutlinedTextField(
            value = answer,
            onValueChange = { answer = it },
            label = { Text("Tu respuesta en ${viewModel.answerLanguage}") },
            enabled = correction == null && !state.isCorrecting,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    when {
        correction != null -> ActionPlaque(
            text = if (state.number < state.total) "Siguiente  →" else
                "Terminar",
            accent = Mia2fColors.Blue,
            onClick = viewModel::next,
        )
        state.isCorrecting -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(
                    color = Mia2fColors.Text,
                    modifier = Modifier.size(24.dp),
                )
                Text("Corrigiendo…")
            }
        }
        // Elegir entre 4 (H15): un toque responde, de dos en dos.
        // ---
        // Choose among 4 (H15): one tap answers, two per row.
        options != null -> Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            options.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { option ->
                        ActionPlaque(
                            text = option,
                            accent = Mia2fColors.Blue,
                            onClick = { viewModel.submit(option) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        else -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionPlaque(
                text = "Corregir",
                accent = Mia2fColors.Mint,
                onClick = { viewModel.submit(answer) },
                modifier = Modifier.weight(1f),
                enabled = answer.isNotBlank(),
            )
            if (state.message != null) {
                ActionPlaque(
                    text = "Reintentar",
                    accent = Mia2fColors.Amber,
                    onClick = viewModel::retry,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.FinishedContent(
    state: ListeningState.Finished,
    onBack: () -> Unit,
) {
    val grade = Grade(
        state.correct,
        state.total,
        if (state.isExam) {
            Grade.EXAM_PASS_PERCENT
        } else {
            Grade.CLASS_PASS_PERCENT
        },
    )
    Text(
        if (state.isReading) "Lectura terminada" else "Escucha terminada",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
    )
    Text(
        state.unitTitle,
        style = MaterialTheme.typography.titleMedium,
        color = Mia2fColors.TextSoft,
    )
    Text(
        grade.text,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        fontWeight = FontWeight.Bold,
        color = if (grade.isPassed) Mia2fColors.Mint else Mia2fColors.Rose,
    )
    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        accent = if (grade.isPassed) Mia2fColors.Mint else Mia2fColors.Rose,
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.isExam) {
                ExamPartResult(grade.isPassed)
            }
            if (state.errors.isEmpty()) {
                Text("Sin errores en esta práctica.", color = Mia2fColors.Mint)
            } else {
                Text(
                    "Errores",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                state.errors.forEach { Text("• $it") }
            }
            Text(
                if (state.isReading) "El texto" else "El diálogo",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (state.isReading) {
                Text(
                    state.lines.joinToString(" ") { it.text },
                    style = MaterialTheme.typography.bodyLarge,
                )
            } else {
                state.lines.forEach {
                    Text(
                        "${ListeningViewModel.speakerName(it.speaker)}: " +
                            it.text,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
    ActionPlaque("Volver al inicio", Mia2fColors.Blue, onBack)
}

@Composable
private fun Notice(message: String, isError: Boolean) {
    if (isError) {
        Text(message, color = MaterialTheme.colorScheme.error)
    } else {
        Text(message, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * Result line of an exam part (80 %, S4).
 * ---
 * Línea de resultado de una parte del examen (80 %, S4).
 */
@Composable
fun ExamPartResult(isPassed: Boolean) {
    Text(
        if (isPassed) {
            "Parte del examen aprobada. El examen sigue desde el inicio " +
                "con la parte que te quede."
        } else {
            "Parte del examen no superada: hace falta un 80 %. Puedes " +
                "repetir solo esta parte desde el inicio."
        },
        style = MaterialTheme.typography.bodyMedium,
    )
}
