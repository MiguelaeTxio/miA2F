package com.miguelaetxio.mia2f.ui.pronunciation

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.data.speech.VoiceRecorder
import com.miguelaetxio.mia2f.data.speech.VoiceStatus
import com.miguelaetxio.mia2f.data.study.Grade
import com.miguelaetxio.mia2f.ui.common.MarkdownText
import com.miguelaetxio.mia2f.ui.common.VoiceNotice
import com.miguelaetxio.mia2f.ui.listening.ExamPartResult
import com.miguelaetxio.mia2f.ui.theme.GlassButtonBox
import com.miguelaetxio.mia2f.ui.theme.GlassHeader
import com.miguelaetxio.mia2f.ui.theme.GlassPanel
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors

/**
 * Pronunciation practice: listen to the model sentence, record it and
 * read Gemini's comment on the recording. Redesigned S5, H13: the
 * sentence in big letters in a glass panel, listening buttons below
 * and the record plaque always at the bottom, under the thumb.
 * ---
 * Práctica de pronunciación: escuchar la frase modelo, grabarla y leer
 * el comentario de Gemini sobre la grabación. Rediseñada S5, H13: la
 * frase en grande en un panel de cristal, los botones de escuchar
 * debajo y la placa de grabar siempre abajo, bajo el pulgar.
 */
@Composable
fun PronunciationScreen(
    onBack: () -> Unit,
    isExam: Boolean = false,
    viewModel: PronunciationViewModel = hiltViewModel(),
) {
    LaunchedEffect(viewModel) { viewModel.start(isExam) }
    val state by viewModel.state.collectAsState()
    val voiceStatus by viewModel.voiceStatus.collectAsState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val working = state as? PronunciationState.Working
        GlassHeader(
            title = if (isExam) "Examen · Expresión oral" else
                "Pronunciación" + (working?.let { " · ${it.unitTitle}" } ?: ""),
            onBack = onBack,
        )
        VoiceNotice(
            status = voiceStatus,
            languageName = viewModel.languageName,
            unavailableMessage = "Este móvil no tiene voz en " +
                "${viewModel.languageName}: puedes leer la frase y " +
                "grabarla igualmente.",
            onRecheck = viewModel::recheckVoice,
        )
        when (val current = state) {
            is PronunciationState.Loading -> Box(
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
            is PronunciationState.Failed -> {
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
            is PronunciationState.Working -> WorkingContent(
                state = current,
                canListen = voiceStatus == VoiceStatus.READY,
                viewModel = viewModel,
            )
            is PronunciationState.Finished ->
                FinishedContent(current, onBack)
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
    height: Dp = 60.dp,
) {
    GlassButtonBox(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        accent = accent,
        enabled = enabled,
    ) {
        Text(text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ColumnScope.WorkingContent(
    state: PronunciationState.Working,
    canListen: Boolean,
    viewModel: PronunciationViewModel,
) {
    val context = LocalContext.current
    var hasMic by rememberSaveable {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var micDenied by rememberSaveable { mutableStateOf(false) }
    val askMic = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMic = granted
        micDenied = !granted
    }
    Text(
        "Frase ${state.number} de ${state.total} · ${state.conceptTitle}",
        style = MaterialTheme.typography.bodySmall,
        color = Mia2fColors.TextSoft,
    )
    val feedback = state.feedback
    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        accent = when {
            feedback == null || !feedback.isAssessed -> Mia2fColors.Violet
            feedback.isCorrect -> Mia2fColors.Mint
            else -> Mia2fColors.Rose
        },
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                state.sentence,
                fontSize = 26.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (feedback != null && !feedback.isAssessed) {
                Text(
                    "Grabada",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Mia2fColors.Violet,
                )
                MarkdownText(feedback.explanation)
            } else if (feedback != null) {
                Text(
                    if (feedback.isCorrect) "✓ Bien dicha" else
                        "✗ Hay cosas que mejorar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (feedback.isCorrect) Mia2fColors.Mint else
                        Mia2fColors.Rose,
                )
                Text(
                    "Se oye: ${feedback.heard}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Mia2fColors.TextSoft,
                )
                MarkdownText(feedback.explanation)
            }
            if (!hasMic && feedback == null) {
                Text(
                    "Para grabarte, miA2F necesita el micrófono. La " +
                        "grabación solo se envía a Gemini para comentarla " +
                        "y se borra en cuanto responde.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (micDenied) {
                    Notice(
                        "Sin el permiso de micrófono no se puede grabar. " +
                            "Si no vuelve a salir la pregunta, actívalo en " +
                            "los ajustes del móvil, en la app miA2F.",
                        isError = true,
                    )
                }
            }
            state.message?.let { Notice(it, isError = true) }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ActionPlaque(
            text = "🔊  Escuchar",
            accent = Mia2fColors.Blue,
            onClick = { viewModel.listen(slow = false) },
            modifier = Modifier.weight(1f),
            enabled = canListen,
            height = 52.dp,
        )
        ActionPlaque(
            text = "🐢  Despacio",
            accent = Mia2fColors.Violet,
            onClick = { viewModel.listen(slow = true) },
            modifier = Modifier.weight(1f),
            enabled = canListen,
            height = 52.dp,
        )
    }
    // BÁSICA (H15): oír la propia grabación o grabar de nuevo.
    // ---
    // BASIC (H15): hear one's own recording or record again.
    if (feedback != null && !feedback.isAssessed) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionPlaque(
                text = "▶  Mi grabación",
                accent = Mia2fColors.Mint,
                onClick = viewModel::playRecording,
                modifier = Modifier.weight(1f),
                height = 52.dp,
            )
            ActionPlaque(
                text = "🎙  Otra vez",
                accent = Mia2fColors.Amber,
                onClick = viewModel::recordAgain,
                modifier = Modifier.weight(1f),
                height = 52.dp,
            )
        }
    }
    when {
        feedback != null -> ActionPlaque(
            text = if (state.number < state.total) "Siguiente  →" else
                "Terminar",
            accent = Mia2fColors.Blue,
            onClick = viewModel::next,
            height = 72.dp,
        )
        state.phase == RecordPhase.SENDING -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp),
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
                Text("Gemini está escuchando tu grabación…")
            }
        }
        !hasMic -> ActionPlaque(
            text = "🎙  Permitir el micrófono",
            accent = Mia2fColors.Amber,
            onClick = { askMic.launch(Manifest.permission.RECORD_AUDIO) },
            height = 72.dp,
        )
        state.phase == RecordPhase.RECORDING -> {
            Text(
                "Grabando… di la frase y pulsa «Parar» (como mucho " +
                    "${VoiceRecorder.MAX_DURATION_MS / 1000} s).",
                style = MaterialTheme.typography.bodyMedium,
                color = Mia2fColors.Rose,
            )
            ActionPlaque(
                text = "⏹  Parar",
                accent = Mia2fColors.Rose,
                onClick = viewModel::stopRecording,
                height = 72.dp,
            )
        }
        else -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionPlaque(
                text = "🎙  Grabar",
                accent = Mia2fColors.Rose,
                onClick = viewModel::startRecording,
                modifier = Modifier.weight(1f),
                height = 72.dp,
            )
            if (state.canResend) {
                ActionPlaque(
                    text = "Reenviar",
                    accent = Mia2fColors.Amber,
                    onClick = viewModel::resend,
                    modifier = Modifier.weight(1f),
                    height = 72.dp,
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.FinishedContent(
    state: PronunciationState.Finished,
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
        if (state.isExam) "Parte oral terminada" else "Práctica terminada",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
    )
    Text(
        state.unitTitle,
        style = MaterialTheme.typography.titleMedium,
        color = Mia2fColors.TextSoft,
    )
    if (!state.isAssessed) {
        Text(
            "Has practicado ${state.total} frases. En tu versión la " +
                "pronunciación no se evalúa: compárate siempre con el " +
                "modelo.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(modifier = Modifier.weight(1f))
        ActionPlaque("Volver al inicio", Mia2fColors.Blue, onBack)
        return
    }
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
