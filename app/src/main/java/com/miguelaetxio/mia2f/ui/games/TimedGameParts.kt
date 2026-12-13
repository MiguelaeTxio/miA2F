package com.miguelaetxio.mia2f.ui.games

import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.miguelaetxio.mia2f.R
import com.miguelaetxio.mia2f.data.games.GamePace
import com.miguelaetxio.mia2f.data.games.TimeBank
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
    GameMusic()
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
            lineHeight = 64.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * Scoreboard while playing: position, right and wrong, and the clock
 * in big figures.
 * ---
 * Marcador mientras se juega: posición, aciertos y fallos, y el reloj
 * en grande.
 */
@Composable
internal fun TimedScoreboard(
    number: Int,
    total: Int,
    level: Int,
    right: Int,
    wrong: Int,
    millisLeft: Long,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Nivel $level · $number de $total",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                "✓ $right   ✗ $wrong",
                style = MaterialTheme.typography.bodyMedium,
                color = Mia2fColors.TextSoft,
            )
        }
        Text(
            "${seconds(millisLeft)} s",
            fontSize = 40.sp,
            lineHeight = 46.sp,
            fontWeight = FontWeight.Bold,
            color = if (millisLeft < TimeBank.LOW_MILLIS) {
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
            lineHeight = fontSize * 1.15f,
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
        lineHeight = 51.sp,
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

/**
 * Background music of every game (Miguel Ángel, S6): an original cool
 * jazz loop made for the app (tools/music/games_music.py, no third-party
 * material), quiet under the beeps. It pauses when the app goes to the
 * background and stops when the game screen closes.
 * ---
 * Música de fondo de todos los juegos (Miguel Ángel, S6): un bucle
 * original de jazz hecho para la app (tools/music/games_music.py, sin
 * material de terceros), bajo, por debajo de los pitidos. Se pausa
 * cuando la app pasa a segundo plano y se para al cerrar la pantalla
 * del juego.
 */
@Composable
internal fun GameMusic() {
    val context = LocalContext.current
    val player = remember {
        runCatching {
            MediaPlayer.create(context, R.raw.games_music)?.apply {
                isLooping = true
                setVolume(MUSIC_VOLUME, MUSIC_VOLUME)
            }
        }.getOrNull()
    }
    val lifecycle = (context as? LifecycleOwner)?.lifecycle
    DisposableEffect(player, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> player?.start()
                Lifecycle.Event.ON_PAUSE -> player?.pause()
                else -> Unit
            }
        }
        player?.start()
        lifecycle?.addObserver(observer)
        onDispose {
            lifecycle?.removeObserver(observer)
            player?.release()
        }
    }
}

/**
 * Sounds of every game (S4; shared by all since S6): right, wrong, the
 * three equal countdown beeps, the beeps of the last seconds and the
 * end of the time. No tone generator from the system, no sound.
 * ---
 * Sonidos de todos los juegos (S4; comunes desde S6): acierto, fallo,
 * los tres pitidos iguales de la cuenta atrás, los pitidos de los
 * últimos segundos y el final del tiempo. Si el sistema no da
 * generador de tonos, sin sonido.
 */
internal class GameSounds(private val tones: ToneGenerator?) {
    fun right() = play(ToneGenerator.TONE_PROP_BEEP, RIGHT_TONE_MILLIS)
    fun wrong() = play(ToneGenerator.TONE_SUP_ERROR, WRONG_TONE_MILLIS)
    fun step() = play(ToneGenerator.TONE_PROP_BEEP, STEP_TONE_MILLIS)
    fun tick() = play(ToneGenerator.TONE_PROP_BEEP, TICK_TONE_MILLIS)
    fun end() = play(ToneGenerator.TONE_CDMA_ABBR_ALERT, END_TONE_MILLIS)

    private fun play(tone: Int, millis: Int) {
        tones?.startTone(tone, millis)
    }
}

/**
 * Game sounds for the screen, released when it closes.
 * ---
 * Sonidos del juego para la pantalla, liberados al cerrarla.
 */
@Composable
internal fun rememberGameSounds(): GameSounds {
    val tones = remember {
        runCatching {
            ToneGenerator(AudioManager.STREAM_MUSIC, TONE_VOLUME)
        }.getOrNull()
    }
    DisposableEffect(tones) { onDispose { tones?.release() } }
    return remember(tones) { GameSounds(tones) }
}

/**
 * The countdown (Miguel Ángel, S6): three equal beeps, one per step,
 * evenly spaced ("pi, pi, pi").
 * ---
 * La cuenta atrás (Miguel Ángel, S6): tres pitidos iguales, uno por
 * paso, con el mismo tiempo entre ellos («pi, pi, pi»).
 */
@Composable
internal fun CountdownSounds(step: Int?, sounds: GameSounds) {
    LaunchedEffect(step) {
        if (step != null) sounds.step()
    }
}

/**
 * A beep each second while less than 3 s are left (Miguel Ángel, S6),
 * in every game. millisLeft is null when not playing.
 * ---
 * Un pitido cada segundo mientras quedan menos de 3 s (Miguel Ángel,
 * S6), en todos los juegos. millisLeft es null cuando no se juega.
 */
@Composable
internal fun LowTimeTicks(millisLeft: Long?, sounds: GameSounds) {
    val secondsLeft = millisLeft
        ?.takeIf { it in 1L until TimeBank.LOW_MILLIS }
        ?.let { (it + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND }
    LaunchedEffect(secondsLeft) {
        if (secondsLeft != null) sounds.tick()
    }
}

// Igual en todos los juegos (S6): la pantalla se tiñe de rojo cuando
// quedan menos de 3 s, más cuanto menos queda; al contestar, destello
// verde (acierto) o rojo (fallo).
// ---
// The same in every game (S6): the screen turns red when less than 3 s
// are left, more the less is left; on answering, a green (right) or
// red (wrong) flash.
internal fun timedBackground(
    lastWasRight: Boolean?,
    millisLeft: Long,
    isLevelUp: Boolean = false,
): Color = when {
    isLevelUp -> FLASH_GOLD
    else -> plainBackground(lastWasRight, millisLeft)
}

private fun plainBackground(
    lastWasRight: Boolean?,
    millisLeft: Long,
): Color = when (lastWasRight) {
    true -> FLASH_GREEN
    false -> FLASH_RED
    null -> lerp(
        Color.Transparent,
        FLASH_RED,
        (1f - millisLeft.toFloat() / TimeBank.LOW_MILLIS)
            .coerceIn(0f, 1f) * MAX_SHIFT,
    )
}

/**
 * The rules of the shared clock, the same in every game's intro; the
 * pair games also say how the board and the reference change.
 * ---
 * Las reglas del reloj común, iguales en la presentación de todos los
 * juegos; los de parejas dicen además cómo cambian el tablero y la
 * referencia.
 */
internal fun timeBankRules(pace: GamePace): List<Pair<String, String>> {
    val first = pace.references.first()
    val shrinks = pace.references.distinct().size > 1
    return listOf(
        "⏱" to "Empiezas con ${seconds(TimeBank.START_MILLIS)} s y el " +
            "reloj no se para",
        "✅" to "Acertar suma ${seconds(first)} s menos lo que tardas: " +
            "si eres rápido, ganas tiempo",
        "❌" to "Fallar resta " +
            "${seconds(TimeBank.WRONG_PENALTY_MILLIS)} s",
        "⬆️" to "Al llegar a ${seconds(TimeBank.LEVEL_UP_MILLIS)} s " +
            "subes de nivel, vuelves a " +
            "${seconds(TimeBank.START_MILLIS)} s y fallar resta el doble " +
            "que antes" +
            (if (pace == GamePace.PAIRS) "; en el nivel 2 el tablero " +
                "pasa a 10 filas" else "") +
            (if (shrinks) "; desde el nivel 3 acertar suma menos" else ""),
    )
}

/**
 * A record as shown everywhere: level first, then the count.
 * ---
 * Un récord tal como se muestra en todas partes: primero el nivel,
 * luego el número.
 */
internal fun recordText(score: Int, unit: String): String =
    if (score <= 0) {
        "Sin récord todavía"
    } else {
        "🏆 Récord: nivel ${TimeBank.levelOf(score)} · " +
            "${TimeBank.countOf(score)} $unit"
    }

/**
 * Level-up announcement (S6): a gold flash, three quick beeps and
 * "¡Nivel N!" for a moment. Returns true while it shows.
 * ---
 * Aviso de subida de nivel (S6): destello dorado, tres pitidos rápidos
 * y «¡Nivel N!» un momento. Devuelve true mientras se ve.
 */
@Composable
internal fun levelUpShowing(level: Int?, sounds: GameSounds): Boolean {
    var shownFor by remember { mutableIntStateOf(1) }
    var showing by remember { mutableStateOf(false) }
    LaunchedEffect(level) {
        if (level == null || level <= shownFor) {
            if (level != null) shownFor = level
            return@LaunchedEffect
        }
        shownFor = level
        showing = true
        repeat(LEVEL_UP_BEEPS) {
            sounds.step()
            delay(LEVEL_UP_BEEP_MILLIS)
        }
        delay(LEVEL_UP_MILLIS)
        showing = false
    }
    return showing
}

/**
 * The "¡Nivel N!" banner, in the slot of the verdict line (same
 * height, so nothing jumps).
 * ---
 * El cartel «¡Nivel N!», en el hueco de la línea de veredicto (mismo
 * alto, para que nada salte).
 */
@Composable
internal fun LevelUpBanner(level: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "¡Nivel $level!",
            fontSize = 22.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.Bold,
            color = Mia2fColors.Amber,
        )
    }
}

internal fun seconds(millis: Long): String =
    String.format(Locale.getDefault(), "%.1f", millis / 1000.0)

private const val TONE_VOLUME = 80
private const val MUSIC_VOLUME = 0.35f
private const val RIGHT_TONE_MILLIS = 120
private const val WRONG_TONE_MILLIS = 250
private const val STEP_TONE_MILLIS = 150
private const val TICK_TONE_MILLIS = 100
private const val END_TONE_MILLIS = 600
private const val MILLIS_PER_SECOND = 1000L
private const val MAX_SHIFT = 0.85f
private const val CREDIT_LINE_MILLIS = 400L
private const val LEVEL_UP_BEEPS = 3
private const val LEVEL_UP_BEEP_MILLIS = 150L
private const val LEVEL_UP_MILLIS = 900L
private val FLASH_RED = Color(0xFFE53935).copy(alpha = 0.75f)
private val FLASH_GREEN = Color(0xFF43A047).copy(alpha = 0.75f)
private val FLASH_GOLD = Color(0xFFFFB300).copy(alpha = 0.6f)
