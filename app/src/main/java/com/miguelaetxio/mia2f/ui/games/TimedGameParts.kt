package com.miguelaetxio.mia2f.ui.games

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miguelaetxio.mia2f.ui.theme.GlassButtonBox
import com.miguelaetxio.mia2f.ui.theme.GlassHeader
import com.miguelaetxio.mia2f.ui.theme.GlassPanel
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors
import java.util.Locale
import kotlinx.coroutines.delay

// Piezas comunes de los juegos contra la banca, «Être o avoir» y
// «Concordancias» (S5, H13): mismo marco, introducción, cuenta atrás,
// marcador, botones de respuesta y créditos, con el estilo de cristal y
// sin desplazar la pantalla.
// ---
// Shared parts of the games against the bank, "Être o avoir" and
// "Concordances" (S5, H13): same frame, intro, countdown, scoreboard,
// answer buttons and credits, in the glass style and with no screen
// scrolling.

/**
 * Screen frame: tinted background, header with back, content filling
 * the rest of the height.
 * ---
 * Marco de pantalla: fondo teñido, cabecera con volver y el contenido
 * llenando el resto del alto.
 */
@Composable
internal fun TimedGameFrame(
    title: String,
    background: Color,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        GlassHeader(title = title, onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

/**
 * Intro: the rules as short lines with an icon each, the record, and
 * the start plaque at the bottom, within reach of the thumb.
 * ---
 * Introducción: las reglas en líneas cortas con un icono cada una, el
 * récord y la placa de empezar abajo, al alcance del pulgar.
 */
@Composable
internal fun ColumnScope.TimedIntro(
    summary: String,
    rules: List<Pair<String, String>>,
    record: String,
    onStart: () -> Unit,
) {
    Text(
        summary,
        style = MaterialTheme.typography.bodyLarge,
        color = Mia2fColors.TextSoft,
    )
    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        rules.forEach { (icon, text) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(icon, fontSize = 20.sp, modifier = Modifier.padding(end = 12.dp))
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    Text(
        record,
        style = MaterialTheme.typography.titleMedium,
        color = Mia2fColors.Amber,
        fontWeight = FontWeight.SemiBold,
    )
    Box(modifier = Modifier.weight(1f))
    AnswerPlaque(
        text = "¡Empezar!",
        accent = Mia2fColors.Mint,
        onClick = onStart,
        height = 76.dp,
        fontSize = 26.sp,
    )
}

/**
 * "Preparados, listos, ¡ya!" in the middle of the screen.
 * ---
 * «Preparados, listos, ¡ya!» en el centro de la pantalla.
 */
@Composable
internal fun ColumnScope.TimedCountdown(step: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            when (step) {
                1 -> "Preparados…"
                2 -> "Listos…"
                else -> "¡YA!"
            },
            fontSize = 56.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * Scoreboard while playing: position, right and wrong, the cap, and
 * the bank in big figures.
 * ---
 * Marcador mientras se juega: posición, aciertos y fallos, el tope y
 * la banca en grande.
 */
@Composable
internal fun TimedScoreboard(
    number: Int,
    total: Int,
    right: Int,
    wrong: Int,
    capMillis: Long,
    millisLeft: Long,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "$number de $total",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                "✓ $right   ✗ $wrong   tope ${seconds(capMillis)} s",
                style = MaterialTheme.typography.bodyMedium,
                color = Mia2fColors.TextSoft,
            )
        }
        Text(
            "${seconds(millisLeft)} s",
            fontSize = 40.sp,
            fontWeight = FontWeight.Bold,
            color = if (millisLeft <= LOW_MILLIS) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

/**
 * The verdict line after each answer.
 * ---
 * La línea de veredicto tras cada respuesta.
 */
@Composable
internal fun TimedVerdict(isRight: Boolean?, text: String) {
    // Hueco fijo aunque no haya veredicto, para que nada salte.
    // ---
    // Fixed slot even with no verdict, so nothing jumps.
    Box(modifier = Modifier.height(28.dp)) {
        if (isRight != null) {
            Text(
                text,
                color = if (isRight) Mia2fColors.Mint else
                    MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/**
 * A big glass answer plaque.
 * ---
 * Una placa grande de cristal para responder.
 */
@Composable
internal fun AnswerPlaque(
    text: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 80.dp,
    fontSize: TextUnit = 26.sp,
) {
    GlassButtonBox(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        accent = accent,
        enabled = enabled,
    ) {
        Text(
            text,
            fontSize = fontSize,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * End-of-game credits (Miguel Ángel, S4): the lines appear one by one;
 * what to review goes in its own glass panel, which scrolls inside if
 * it is long, never the whole screen.
 * ---
 * Créditos de fin de partida (Miguel Ángel, S4): las líneas aparecen
 * una a una; lo que hay que repasar va en su propio panel de cristal,
 * que se desplaza por dentro si es largo, nunca la pantalla entera.
 */
@Composable
internal fun ColumnScope.TimedCredits(
    reason: EndReason,
    summary: List<String>,
    isRecord: Boolean,
    misses: List<String>,
    onAgain: () -> Unit,
    onRecords: () -> Unit,
) {
    val lines = summary + listOfNotNull("¡Récord nuevo!".takeIf { isRecord })
    var shown by remember(summary, misses) { mutableIntStateOf(0) }
    LaunchedEffect(summary, misses) {
        while (shown <= lines.size) {
            delay(CREDIT_LINE_MILLIS)
            shown += 1
        }
    }
    Text(
        if (reason == EndReason.COMPLETED) "FIN" else "GAME OVER",
        fontSize = 44.sp,
        fontWeight = FontWeight.Bold,
        color = if (reason == EndReason.COMPLETED) {
            Mia2fColors.Mint
        } else {
            MaterialTheme.colorScheme.error
        },
    )
    lines.take(shown).forEachIndexed { index, line ->
        Text(
            line,
            style = if (index == 1) {
                MaterialTheme.typography.headlineSmall
            } else {
                MaterialTheme.typography.titleMedium
            },
            color = if (line == "¡Récord nuevo!") {
                Mia2fColors.Amber
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        if (misses.isNotEmpty() && shown > lines.size) {
            GlassPanel(
                modifier = Modifier.fillMaxSize(),
                accent = Mia2fColors.Rose,
            ) {
                Text(
                    "Para repasar",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    misses.forEach {
                        Text(it, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AnswerPlaque(
            text = "Otra partida",
            accent = Mia2fColors.Mint,
            onClick = onAgain,
            modifier = Modifier.weight(1f),
            height = 64.dp,
            fontSize = 18.sp,
        )
        AnswerPlaque(
            text = "Récords",
            accent = Color.White,
            onClick = onRecords,
            modifier = Modifier.weight(1f),
            height = 64.dp,
            fontSize = 18.sp,
        )
    }
}

// Corrimiento al rojo mientras corre el tope; al resolver, destello
// verde (acierto) o rojo (fallo o tope) durante la pausa.
// ---
// Red shift while the cap runs; once resolved, a green (right) or red
// (wrong or timeout) flash during the pause.
internal fun timedBackground(
    lastWasRight: Boolean?,
    elapsed: Long,
    capMillis: Long,
): Color = when (lastWasRight) {
    true -> FLASH_GREEN
    false -> FLASH_RED
    null -> lerp(
        Color.Transparent,
        FLASH_RED,
        (elapsed.toFloat() / capMillis).coerceIn(0f, 1f) * MAX_SHIFT,
    )
}

internal fun seconds(millis: Long): String =
    String.format(Locale.getDefault(), "%.1f", millis / 1000.0)

private const val LOW_MILLIS = 3000L
private const val MAX_SHIFT = 0.85f
private const val CREDIT_LINE_MILLIS = 400L
private val FLASH_RED = Color(0xFFE53935).copy(alpha = 0.75f)
private val FLASH_GREEN = Color(0xFF43A047).copy(alpha = 0.75f)
