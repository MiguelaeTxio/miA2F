package com.miguelaetxio.mia2f.ui.lesson

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.data.study.Grade
import com.miguelaetxio.mia2f.data.study.StudySession
import com.miguelaetxio.mia2f.ui.common.MarkdownText

/**
 * One class with Gemini: one exercise at a time, its correction, and
 * a summary at the end.
 * ---
 * Una clase con Gemini: un ejercicio cada vez, su corrección y un
 * resumen al final.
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
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text("← Volver") }
        when (val current = state) {
            is LessonState.Loading -> {
                CircularProgressIndicator()
                Text(current.message)
            }
            is LessonState.Failed -> {
                Notice(current.message, isError = !current.isOffline)
                Button(onClick = viewModel::retry) { Text("Reintentar") }
            }
            is LessonState.Working -> WorkingContent(
                state = current,
                kind = kind,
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

@Composable
private fun WorkingContent(
    state: LessonState.Working,
    kind: String,
    onSubmit: (String) -> Unit,
    onNext: () -> Unit,
    onRetry: () -> Unit,
) {
    // La respuesta se vacía al cambiar de ejercicio.
    // ---
    // The answer is cleared when the exercise changes.
    var answer by rememberSaveable(state.number) { mutableStateOf("") }
    Text(
        (if (kind == StudySession.KIND_TEST) "Examen · " else "") +
            state.unitTitle,
        style = MaterialTheme.typography.titleLarge,
    )
    Text(
        "Ejercicio ${state.number} de ${state.total} · " +
            state.conceptTitle,
        style = MaterialTheme.typography.bodySmall,
    )
    if (state.isResumed) {
        Text(
            "Retomas la clase donde la dejaste.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    MarkdownText(state.prompt)
    OutlinedTextField(
        value = answer,
        onValueChange = { answer = it },
        label = { Text("Tu respuesta en francés") },
        enabled = state.correction == null && !state.isCorrecting,
        modifier = Modifier.fillMaxWidth(),
    )
    val correction = state.correction
    when {
        correction != null -> {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        if (correction.isCorrect) "Correcto" else
                            "Con errores",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (correction.isCorrect) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                    MarkdownText(
                        "**Corrección:** ${correction.correctedAnswer}" +
                            "\n\n${correction.explanation}"
                    )
                }
            }
            Button(onClick = onNext) {
                Text(
                    when {
                        state.number < state.total -> "Siguiente"
                        kind == StudySession.KIND_TEST -> "Terminar test"
                        kind == StudySession.KIND_REVIEW ->
                            "Terminar repaso"
                        else -> "Terminar clase"
                    }
                )
            }
        }
        state.isCorrecting -> {
            CircularProgressIndicator()
            Text("Corrigiendo…")
        }
        else -> {
            Button(
                onClick = { onSubmit(answer) },
                enabled = answer.isNotBlank(),
            ) {
                Text("Corregir")
            }
            state.message?.let {
                Notice(it, isError = !state.isOffline)
                Button(onClick = onRetry) { Text("Reintentar") }
            }
        }
    }
}

@Composable
private fun FinishedContent(
    state: LessonState.Finished,
    onBack: () -> Unit,
    onStartSkill: (String) -> Unit,
) {
    Text(
        when (state.kind) {
            StudySession.KIND_TEST -> "Examen terminado"
            StudySession.KIND_REVIEW -> "Repaso terminado"
            StudySession.KIND_PRACTICE -> "Práctica terminada"
            else -> "Clase terminada"
        },
        style = MaterialTheme.typography.headlineSmall,
    )
    Text(state.unitTitle, style = MaterialTheme.typography.titleMedium)
    val grade = Grade(
        state.correct,
        state.total,
        if (state.kind == StudySession.KIND_TEST) {
            Grade.EXAM_PASS_PERCENT
        } else {
            Grade.CLASS_PASS_PERCENT
        },
    )
    Text(
        "Nota: ${grade.text}",
        style = MaterialTheme.typography.titleMedium,
        color = if (grade.isPassed) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.error
        },
    )
    Text(
        when {
            state.kind == StudySession.KIND_TEST && grade.isPassed ->
                "Examen aprobado: la unidad queda superada y la " +
                    "siguiente clase pasa a la unidad siguiente."
            state.kind == StudySession.KIND_TEST ->
                "Examen no superado: para pasar de unidad hace falta " +
                    "un 80 %. Las próximas clases siguen en esta unidad " +
                    "e insisten en lo que has fallado."
            state.kind == StudySession.KIND_REVIEW ->
                "Los conceptos fallados se volverán a repasar."
            state.kind == StudySession.KIND_PRACTICE ->
                "La práctica libre no cambia tu progreso en el curso."
            grade.isPassed ->
                "Clase aprobada. Cuando hayas practicado todos los " +
                    "conceptos de la unidad y las cuatro destrezas, con " +
                    "la última clase aprobada, te tocará el examen de " +
                    "la unidad."
            else ->
                "Clase suspendida: hace falta un 60 % de aciertos. La " +
                    "siguiente clase sigue en esta unidad."
        },
        style = MaterialTheme.typography.bodyMedium,
    )
    state.nextSkill?.let { skill ->
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "La clase sigue: ${skill.label}",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "Segundo bloque de la clase: sin él la clase no " +
                        "está completa.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(onClick = { onStartSkill(skill.kind) }) {
                    Text("Continuar: ${skill.label.lowercase()}")
                }
            }
        }
    }
    if (state.errors.isEmpty()) {
        Text("Sin errores en esta clase.")
    } else {
        Text("Errores:", style = MaterialTheme.typography.titleSmall)
        state.errors.forEach { Text("• $it") }
    }
    if (state.nextSkill == null) {
        Button(onClick = onBack) { Text("Volver al inicio") }
    } else {
        OutlinedButton(onClick = onBack) { Text("Dejarlo para luego") }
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
private fun RoundEndContent(
    state: LessonState.Finished,
    onNextRound: () -> Unit,
    onEnd: () -> Unit,
) {
    Text("Ronda terminada", style = MaterialTheme.typography.headlineSmall)
    val round = Grade(state.roundCorrect, state.roundTotal)
    Text(
        "Nota de la ronda: ${round.text}",
        style = MaterialTheme.typography.titleMedium,
        color = if (round.isPassed) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.error
        },
    )
    Text(
        "Toda la práctica: ${Grade(state.correct, state.total).text}",
        style = MaterialTheme.typography.bodyMedium,
    )
    if (state.errors.isEmpty()) {
        Text("Sin errores en esta ronda.")
    } else {
        Text("Errores:", style = MaterialTheme.typography.titleSmall)
        state.errors.forEach { Text("• $it") }
        Text(
            "La siguiente ronda insiste en lo que has fallado.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
    Button(onClick = onNextRound) { Text("Otra ronda") }
    OutlinedButton(onClick = onEnd) { Text("Terminar práctica") }
}
