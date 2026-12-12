package com.miguelaetxio.mia2f.ui.lesson

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.miguelaetxio.mia2f.data.study.Grade
import com.miguelaetxio.mia2f.data.study.StudySession
import com.miguelaetxio.mia2f.ui.common.MarkdownText
import com.miguelaetxio.mia2f.ui.theme.GlassButtonBox
import com.miguelaetxio.mia2f.ui.theme.GlassHeader
import com.miguelaetxio.mia2f.ui.theme.GlassPanel
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors

/**
 * One class with Gemini: one exercise at a time, its correction, and
 * a summary at the end. Redesigned S5, H13: fixed header with a bar of
 * exercises, the exercise in a glass panel (only it scrolls if long)
 * and the answer with its button always at the bottom.
 * ---
 * Una clase con Gemini: un ejercicio cada vez, su corrección y un
 * resumen al final. Rediseñada S5, H13: cabecera fija con una barra de
 * ejercicios, el ejercicio en un panel de cristal (solo él se desplaza
 * si es largo) y la respuesta con su botón siempre abajo.
 */
@Composable
fun LessonScreen(
    onBack: () -> Unit,
    kind: String,
    practiceConceptIds: List<String> = emptyList(),
    onStartSkill: (String) -> Unit = {},
    viewModel: LessonViewModel = hiltViewModel(),
) {
    LaunchedEffect(viewModel) { viewModel.start(kind, practiceConceptIds) }
    val state by viewModel.state.collectAsState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val working = state as? LessonState.Working
        GlassHeader(
            title = working?.let {
                when (kind) {
                    StudySession.KIND_TEST -> "Examen · "
                    StudySession.KIND_WRITING -> "Redacción · "
                    StudySession.KIND_EXAM_WRITING -> "Examen · Redacción · "
                    else -> ""
                } + it.unitTitle
            } ?: titleFor(kind),
            onBack = onBack,
        )
        when (val current = state) {
            is LessonState.Loading -> Centered {
                CircularProgressIndicator(color = Mia2fColors.Text)
                Text(current.message, textAlign = TextAlign.Center)
            }
            is LessonState.Failed -> {
                Centered { Notice(current.message, isError = !current.isOffline) }
                ActionPlaque("Reintentar", Mia2fColors.Blue, viewModel::retry)
            }
            is LessonState.Working -> WorkingContent(
                state = current,
                kind = kind,
                languageName = viewModel.languageName,
                onSubmit = viewModel::submit,
                onNext = viewModel::next,
                onRetry = viewModel::retry,
            )
            is LessonState.Finished -> if (current.isRoundEnd) {
                RoundEndContent(
                    state = current,
                    onNextRound = viewModel::nextRound,
                    onEnd = viewModel::endPractice,
                )
            } else {
                FinishedContent(current, onBack, onStartSkill)
            }
        }
    }
}

private fun titleFor(kind: String): String = when (kind) {
    StudySession.KIND_TEST -> "Examen"
    StudySession.KIND_REVIEW -> "Repaso"
    StudySession.KIND_PRACTICE -> "Práctica libre"
    StudySession.KIND_WRITING -> "Redacción"
    StudySession.KIND_EXAM_WRITING -> "Examen · Redacción"
    else -> "Clase"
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
private fun ActionPlaque(
    text: String,
    accent: Color,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    GlassButtonBox(
        onClick = onClick,
        modifier = Modifier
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

/**
 * One segment per exercise: done, current and still to do.
 * ---
 * Un segmento por ejercicio: hechos, el actual y los que quedan.
 */
@Composable
private fun ExerciseBar(number: Int, total: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(total) { index ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .background(
                        when {
                            index + 1 < number -> Mia2fColors.Mint
                            index + 1 == number -> Mia2fColors.Text
                            else -> Color.White.copy(alpha = 0.2f)
                        },
                        RoundedCornerShape(3.dp),
                    ),
            )
        }
    }
}

@Composable
private fun ColumnScope.WorkingContent(
    state: LessonState.Working,
    kind: String,
    languageName: String,
    onSubmit: (String) -> Unit,
    onNext: () -> Unit,
    onRetry: () -> Unit,
) {
    // La respuesta se vacía al cambiar de ejercicio.
    // ---
    // The answer is cleared when the exercise changes.
    var answer by rememberSaveable(state.number) { mutableStateOf("") }
    ExerciseBar(state.number, state.total)
    Text(
        "Ejercicio ${state.number} de ${state.total} · " +
            state.conceptTitle,
        style = MaterialTheme.typography.bodySmall,
        color = Mia2fColors.TextSoft,
    )
    val correction = state.correction
    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        accent = when {
            correction == null -> Color.White
            correction.isCorrect -> Mia2fColors.Mint
            else -> Mia2fColors.Rose
        },
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state.isResumed) {
                Text(
                    "Retomas la clase donde la dejaste.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Mia2fColors.Amber,
                )
            }
            MarkdownText(state.prompt)
            if (correction != null) {
                Text(
                    if (correction.isCorrect) "✓ Correcto" else
                        "✗ Con errores",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (correction.isCorrect) Mia2fColors.Mint else
                        Mia2fColors.Rose,
                )
                MarkdownText(
                    "**Corrección:** ${correction.correctedAnswer}" +
                        "\n\n${correction.explanation}"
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
            label = { Text("Tu respuesta en $languageName") },
            enabled = correction == null && !state.isCorrecting,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    when {
        correction != null -> ActionPlaque(
            text = when {
                state.number < state.total -> "Siguiente  →"
                kind == StudySession.KIND_TEST -> "Terminar test"
                kind == StudySession.KIND_REVIEW -> "Terminar repaso"
                kind == StudySession.KIND_WRITING ||
                    kind == StudySession.KIND_EXAM_WRITING -> "Terminar"
                else -> "Terminar clase"
            },
            accent = Mia2fColors.Blue,
            onClick = onNext,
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
                        Box(modifier = Modifier.weight(1f)) {
                            ActionPlaque(
                                text = option,
                                accent = Mia2fColors.Blue,
                                onClick = { onSubmit(option) },
                            )
                        }
                    }
                }
            }
        }
        else -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(modifier = Modifier.weight(1f)) {
                ActionPlaque(
                    text = "Corregir",
                    accent = Mia2fColors.Mint,
                    onClick = { onSubmit(answer) },
                    enabled = answer.isNotBlank(),
                )
            }
            if (state.message != null) {
                Box(modifier = Modifier.weight(1f)) {
                    ActionPlaque("Reintentar", Mia2fColors.Amber, onRetry)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.FinishedContent(
    state: LessonState.Finished,
    onBack: () -> Unit,
    onStartSkill: (String) -> Unit,
) {
    val grade = Grade(
        state.correct,
        state.total,
        if (state.kind == StudySession.KIND_TEST ||
            state.kind == StudySession.KIND_EXAM_WRITING
        ) {
            Grade.EXAM_PASS_PERCENT
        } else {
            Grade.CLASS_PASS_PERCENT
        },
    )
    Text(
        when (state.kind) {
            StudySession.KIND_TEST -> "Parte escrita terminada"
            StudySession.KIND_REVIEW -> "Repaso terminado"
            StudySession.KIND_PRACTICE -> "Práctica terminada"
            StudySession.KIND_WRITING -> "Redacción terminada"
            StudySession.KIND_EXAM_WRITING -> "Redacción del examen terminada"
            else -> "Clase terminada"
        },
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
            Text(
                when {
                    state.kind == StudySession.KIND_TEST && grade.isPassed ->
                        "Parte escrita del examen aprobada. El examen sigue " +
                            "desde el inicio con la parte que te quede."
                    state.kind == StudySession.KIND_TEST ->
                        "Parte escrita no superada: hace falta un 80 %. " +
                            "Puedes repetir solo esta parte desde el inicio."
                    state.kind == StudySession.KIND_REVIEW ->
                        "Los conceptos fallados se volverán a repasar."
                    state.kind == StudySession.KIND_PRACTICE ->
                        "La práctica libre no cambia tu progreso en el curso."
                    state.kind == StudySession.KIND_EXAM_WRITING &&
                        grade.isPassed ->
                        "Redacción del examen aprobada. El examen sigue " +
                            "desde el inicio con la parte que te quede."
                    state.kind == StudySession.KIND_EXAM_WRITING ->
                        "Redacción no superada. Puedes repetir solo esta " +
                            "parte desde el inicio."
                    state.kind == StudySession.KIND_WRITING &&
                        grade.isPassed ->
                        "Redacción aprobada: cumple la tarea y se entiende."
                    state.kind == StudySession.KIND_WRITING ->
                        "Redacción no superada: revisa la corrección y " +
                            "vuelve a intentarlo en otra clase."
                    grade.isPassed ->
                        "Clase aprobada. Cuando hayas practicado todos los " +
                            "conceptos de la unidad y las cuatro destrezas, " +
                            "con la última clase aprobada, te tocará el " +
                            "examen de la unidad."
                    else ->
                        "Clase suspendida: hace falta un 60 % de aciertos. " +
                            "La siguiente clase sigue en esta unidad."
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            if (state.errors.isEmpty()) {
                Text("Sin errores en esta clase.", color = Mia2fColors.Mint)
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
    val skill = state.nextSkill
    if (skill != null) {
        // Segundo bloque de la clase: sin él la clase no está completa.
        // ---
        // Second block of the class: without it the class is not done.
        ActionPlaque(
            text = "La clase sigue: ${skill.label.lowercase()}  →",
            accent = Mia2fColors.Blue,
            onClick = { onStartSkill(skill.kind) },
        )
        ActionPlaque("Dejarlo para luego", Color.White, onBack)
    } else {
        ActionPlaque("Volver al inicio", Mia2fColors.Blue, onBack)
    }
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
 * End of a free-practice round: round grade, whole practice grade,
 * the round errors, and another round or finish.
 * ---
 * Fin de una ronda de práctica libre: nota de la ronda, nota de toda
 * la práctica, errores de la ronda, y otra ronda o terminar.
 */
@Composable
private fun ColumnScope.RoundEndContent(
    state: LessonState.Finished,
    onNextRound: () -> Unit,
    onEnd: () -> Unit,
) {
    val round = Grade(state.roundCorrect, state.roundTotal)
    Text(
        "Ronda terminada",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
    )
    Text(
        round.text,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        fontWeight = FontWeight.Bold,
        color = if (round.isPassed) Mia2fColors.Mint else Mia2fColors.Rose,
    )
    Text(
        "Toda la práctica: ${Grade(state.correct, state.total).text}",
        style = MaterialTheme.typography.titleMedium,
        color = Mia2fColors.TextSoft,
    )
    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.errors.isEmpty()) {
                Text("Sin errores en esta ronda.", color = Mia2fColors.Mint)
            } else {
                Text(
                    "Errores",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                state.errors.forEach { Text("• $it") }
                Text(
                    "La siguiente ronda insiste en lo que has fallado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Mia2fColors.TextSoft,
                )
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(modifier = Modifier.weight(1f)) {
            ActionPlaque("Otra ronda", Mia2fColors.Mint, onNextRound)
        }
        Box(modifier = Modifier.weight(1f)) {
            ActionPlaque("Terminar", Color.White, onEnd)
        }
    }
}
