package com.miguelaetxio.mia2f.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.data.study.Grade
import com.miguelaetxio.mia2f.data.study.SessionSummary
import com.miguelaetxio.mia2f.ui.common.MarkdownText
import com.miguelaetxio.mia2f.ui.theme.GlassButtonBox
import com.miguelaetxio.mia2f.ui.theme.GlassHeader
import com.miguelaetxio.mia2f.ui.theme.GlassPanel
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors
import java.text.DateFormat
import java.util.Date

/**
 * List of classes and, when one is opened, its exercises with the
 * answer, the correction and the errors.
 * ---
 * Lista de clases y, al abrir una, sus ejercicios con la respuesta, la
 * corrección y los errores.
 */
@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    val id = openId
    if (id == null) {
        SessionList(viewModel, onBack, onOpen = { openId = it })
    } else {
        SessionDetail(viewModel, id, onBack = { openId = null })
    }
}

@Composable
private fun SessionList(
    viewModel: HistoryViewModel,
    onBack: () -> Unit,
    onOpen: (Long) -> Unit,
) {
    val sessions by viewModel.sessions.collectAsState()
    Frame(title = "Historial", onBack = onBack) {
        if (sessions.isEmpty()) {
            item {
                Text(
                    "Todavía no hay ninguna clase.",
                    color = Mia2fColors.TextSoft,
                )
            }
        }
        items(sessions, key = { it.id }) { session ->
            SessionCard(viewModel, session, onClick = { onOpen(session.id) })
        }
    }
}

// Cabecera fija y la lista debajo: lo único que se desplaza es la
// lista, que por naturaleza es larga (S5, H13).
// ---
// Fixed header and the list below: only the list scrolls, as it is
// long by nature (S5, H13).
@Composable
private fun Frame(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    content: LazyListScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        GlassHeader(title = title, onBack = onBack)
        subtitle?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = Mia2fColors.TextSoft,
            )
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
private fun SessionCard(
    viewModel: HistoryViewModel,
    session: SessionSummary,
    onClick: () -> Unit,
) {
    GlassButtonBox(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        accent = if (session.endedAt == null) Mia2fColors.Amber else
            Mia2fColors.Blue,
        strength = 0.8f,
        contentAlignment = Alignment.CenterStart,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                formatDate(session.startedAt),
                style = MaterialTheme.typography.bodySmall,
                color = Mia2fColors.TextSoft,
            )
            Text(
                viewModel.sessionTitle(session.kind, session.unitId),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                plural(session.answered, "ejercicio hecho",
                    "ejercicios hechos") + " · " +
                    plural(session.errors, "error", "errores") +
                    if (session.endedAt == null) " · sin terminar" else "",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (session.endedAt != null && session.answered > 0) {
                Text(
                    "Nota: " + Grade(session.correct, session.answered).text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Mia2fColors.Amber,
                )
            }
        }
    }
}

@Composable
private fun SessionDetail(
    viewModel: HistoryViewModel,
    sessionId: Long,
    onBack: () -> Unit,
) {
    val detailFlow = remember(sessionId) { viewModel.detail(sessionId) }
    val detail by detailFlow.collectAsState(initial = emptyList())
    val session = viewModel.sessions.collectAsState().value
        .firstOrNull { it.id == sessionId }
    Frame(
        title = session?.let { viewModel.sessionTitle(it.kind, it.unitId) }
            ?: "Clase",
        subtitle = session?.let { formatDate(it.startedAt) },
        onBack = onBack,
    ) {
        items(detail, key = { it.first.id }) { (exercise, errors) ->
            GlassPanel(
                modifier = Modifier.fillMaxWidth(),
                accent = if (errors.isEmpty()) Color.White else
                    Mia2fColors.Rose,
            ) {
                Text(
                    "Ejercicio ${exercise.position} · " +
                        viewModel.conceptTitle(exercise.conceptId),
                    style = MaterialTheme.typography.bodySmall,
                    color = Mia2fColors.TextSoft,
                )
                MarkdownText(exercise.prompt)
                Text(
                    "Tu respuesta: " +
                        (exercise.studentAnswer ?: "sin responder"),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                exercise.correction?.let { MarkdownText(it) }
                errors.forEach {
                    Text(
                        "• ${viewModel.conceptTitle(it.conceptId)}: " +
                            it.description,
                        color = Mia2fColors.Rose,
                    )
                }
            }
        }
    }
}

private fun plural(count: Int, one: String, many: String): String =
    "$count " + if (count == 1) one else many

private fun formatDate(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.SHORT)
        .format(Date(millis))
