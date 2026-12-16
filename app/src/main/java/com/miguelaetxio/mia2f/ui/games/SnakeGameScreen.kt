package com.miguelaetxio.mia2f.ui.games

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.miguelaetxio.mia2f.data.games.Heading
import com.miguelaetxio.mia2f.data.games.SnakeGame
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors
import kotlin.math.abs

/**
 * The snake game (S7, H11): a Nokia screen, green with dark pixels,
 * the question and its numbered options above, and the 2-4-6-8 keypad
 * below; swiping on the board also turns.
 * ---
 * El juego de la serpiente (S7, H11): una pantalla de Nokia, verde con
 * píxeles oscuros, la pregunta y sus opciones numeradas encima, y el
 * teclado 2-4-6-8 debajo; deslizar sobre el tablero también gira.
 */
@Composable
fun SnakeGameScreen(
    onBack: () -> Unit,
    viewModel: SnakeGameViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) { viewModel.open() }
    val state by viewModel.state.collectAsState()
    val sounds = rememberGameSounds()
    val playing = state as? SnakeState.Playing
    LaunchedEffect(playing?.eventCount) {
        when (playing?.event) {
            SnakeEvent.RIGHT -> sounds.right()
            SnakeEvent.WRONG, SnakeEvent.CRASH -> sounds.wrong()
            null -> Unit
        }
    }
    val levelUp = levelUpShowing(playing?.level, sounds)
    val isOver = state is SnakeState.Over
    LaunchedEffect(isOver) { if (isOver) sounds.end() }
    PauseInBackground(viewModel::pause)
    TimedGameFrame(
        title = "Serpiente",
        background = Color.Transparent,
        onBack = onBack,
    ) {
        when (val current = state) {
            SnakeState.Loading -> Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = Mia2fColors.Text)
            }
            is SnakeState.Locked -> Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    current.message,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
            }
            is SnakeState.Intro -> TimedIntro(
                summary = "La serpiente de los Nokia de toda la vida, " +
                    "pero se come la respuesta correcta.",
                rules = listOf(
                    "🐍" to "Arriba hay una pregunta con sus opciones " +
                        "numeradas; en el tablero, los números son la " +
                        "comida",
                    "✅" to "Cómete el número de la respuesta correcta: " +
                        "creces y sumas un acierto",
                    "❤️" to "Tienes ${SnakeGame.LIVES} vidas: comer un " +
                        "número incorrecto o chocar con el borde o " +
                        "contigo misma quita una",
                    "⚡" to "Cada ${SnakeGame.RIGHT_PER_LEVEL} aciertos " +
                        "subes de nivel y la serpiente va más rápida",
                    "🎮" to "Desliza el dedo sobre la pantalla o usa las " +
                        "teclas 2, 4, 6 y 8; el 5 pausa",
                    "⏸️" to "Empieza quieta para que leas la pregunta: " +
                        "toca la pantalla o gira para arrancar",
                    "📚" to "${current.available} preguntas de las " +
                        "unidades que ya has alcanzado",
                ),
                record = recordText(current.best, "aciertos"),
                onStart = viewModel::start,
            )
            is SnakeState.Playing -> Playing(current, viewModel, levelUp)
            is SnakeState.Over -> TimedCredits(
                reason = EndReason.OUT_OF_TIME,
                summary = listOf(
                    "Sin vidas.",
                    "Nivel ${current.level} · aciertos: ${current.right}",
                    "Fallos: ${current.wrong}",
                ),
                isRecord = current.isRecord,
                misses = current.misses,
                onAgain = viewModel::start,
                onRecords = viewModel::backToIntro,
            )
        }
    }
}

@Composable
private fun ColumnScope.Playing(
    state: SnakeState.Playing,
    viewModel: SnakeGameViewModel,
    levelUp: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth().weight(1f),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatusRow(state)
        if (levelUp) {
            LevelUpBanner(state.level)
        } else {
            QuestionBlock(state)
        }
        Board(
            state = state,
            onTurn = viewModel::turn,
            onTap = viewModel::resume,
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
        Keypad(onTurn = viewModel::turn, onPause = viewModel::togglePause)
    }
}

@Composable
private fun StatusRow(state: SnakeState.Playing) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "❤️".repeat(state.lives) +
                "🖤".repeat(SnakeGame.LIVES - state.lives),
            fontSize = 18.sp,
        )
        Box(modifier = Modifier.weight(1f))
        Text(
            "Nivel ${state.level}  ·  ✓ ${state.right}  ·  ✗ ${state.wrong}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = Mia2fColors.Amber,
        )
    }
}

// La pregunta y sus opciones numeradas, en el orden de la comida.
// ---
// The question and its numbered options, in the order of the food.
@Composable
private fun QuestionBlock(state: SnakeState.Playing) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            state.question.prompt,
            fontSize = if (state.question.prompt.length <= 50) 20.sp
            else 16.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        val short = state.foods.all { it.option.length <= SHORT_OPTION }
        if (short) {
            state.foods.chunked(2).forEach { pair ->
                Row {
                    pair.forEach { food ->
                        OptionLine(food.number, food.option, Modifier.weight(1f))
                    }
                    if (pair.size == 1) Box(modifier = Modifier.weight(1f))
                }
            }
        } else {
            state.foods.forEach { OptionLine(it.number, it.option) }
        }
    }
}

@Composable
private fun OptionLine(number: Int, text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(LCD_PIXEL),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "$number",
                color = LCD_LIGHT,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
            )
        }
        Text(
            text,
            fontSize = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The Nokia screen: square cells, the snake in dark pixels with a
 * slightly lighter head, and each food with its number. Swipes turn;
 * a tap goes on when paused.
 * ---
 * La pantalla del Nokia: casillas cuadradas, la serpiente en píxeles
 * oscuros con la cabeza un poco más clara, y cada comida con su
 * número. Deslizar gira; un toque sigue cuando está en pausa.
 */
@Composable
private fun Board(
    state: SnakeState.Playing,
    onTurn: (Heading) -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val flash = remember { Animatable(0f) }
    LaunchedEffect(state.eventCount) {
        if (state.event != null) {
            flash.snapTo(1f)
            flash.animateTo(0f, tween(FLASH_MILLIS))
        }
    }
    val flashColor = when (state.event) {
        SnakeEvent.RIGHT -> Mia2fColors.Mint
        SnakeEvent.WRONG, SnakeEvent.CRASH, null -> Mia2fColors.Rose
    }
    val measurer = rememberTextMeasurer()
    val swipe = with(LocalDensity.current) { SWIPE_DP.dp.toPx() }
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val cell = minOf(
            maxWidth / (SnakeGame.COLUMNS + 1),
            maxHeight / (SnakeGame.ROWS + 1),
        )
        Box(
            modifier = Modifier
                .size(
                    width = cell * SnakeGame.COLUMNS + BEZEL * 2,
                    height = cell * SnakeGame.ROWS + BEZEL * 2,
                )
                .clip(RoundedCornerShape(10.dp))
                .background(LCD_LIGHT)
                .border(3.dp, LCD_FRAME, RoundedCornerShape(10.dp))
                .padding(BEZEL)
                .pointerInput(Unit) {
                    var dragged = Offset.Zero
                    detectDragGestures(
                        onDragStart = { dragged = Offset.Zero },
                    ) { change, amount ->
                        change.consume()
                        dragged += amount
                        val heading = when {
                            abs(dragged.x) < swipe && abs(dragged.y) < swipe ->
                                null
                            abs(dragged.x) > abs(dragged.y) ->
                                if (dragged.x > 0) Heading.RIGHT else Heading.LEFT
                            else ->
                                if (dragged.y > 0) Heading.DOWN else Heading.UP
                        }
                        if (heading != null) {
                            onTurn(heading)
                            dragged = Offset.Zero
                        }
                    }
                }
                .pointerInput(Unit) { detectTapGestures { onTap() } },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val side = size.width / SnakeGame.COLUMNS
                val gap = side * PIXEL_GAP
                val pixel = Size(side - gap, side - gap)
                val corner = CornerRadius(side * 0.12f)
                // Fondo de píxeles apagados, como el LCD de verdad.
                // ---
                // Background of unlit pixels, like the real LCD.
                for (x in 0 until SnakeGame.COLUMNS) {
                    for (y in 0 until SnakeGame.ROWS) {
                        drawRoundRect(
                            color = LCD_GHOST,
                            topLeft = Offset(x * side + gap / 2, y * side + gap / 2),
                            size = pixel,
                            cornerRadius = corner,
                        )
                    }
                }
                state.foods.forEach { food ->
                    val topLeft = Offset(food.cell.x * side, food.cell.y * side)
                    drawRoundRect(
                        color = LCD_PIXEL,
                        topLeft = topLeft + Offset(gap / 2, gap / 2),
                        size = pixel,
                        cornerRadius = CornerRadius(side * 0.3f),
                    )
                    val text = measurer.measure(
                        "${food.number}",
                        style = TextStyle(
                            color = LCD_LIGHT,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = (side * 0.62f).toSp(),
                        ),
                    )
                    drawText(
                        text,
                        topLeft = topLeft + Offset(
                            (side - text.size.width) / 2,
                            (side - text.size.height) / 2,
                        ),
                    )
                }
                state.body.forEachIndexed { index, part ->
                    drawRoundRect(
                        color = if (index == 0) LCD_HEAD else LCD_PIXEL,
                        topLeft = Offset(
                            part.x * side + gap / 2,
                            part.y * side + gap / 2,
                        ),
                        size = pixel,
                        cornerRadius = corner,
                    )
                }
                if (flash.value > 0f) {
                    drawRect(flashColor.copy(alpha = flash.value * FLASH_ALPHA))
                }
            }
            if (state.paused) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(6.dp))
                        .background(LCD_LIGHT.copy(alpha = 0.9f))
                        .border(2.dp, LCD_PIXEL, RoundedCornerShape(6.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        when {
                            state.waiting -> "LISTA"
                            state.event == SnakeEvent.CRASH -> "¡PUM!"
                            else -> "PAUSA"
                        },
                        color = LCD_PIXEL,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                    )
                    Text(
                        if (state.waiting) {
                            "Lee la pregunta y toca la pantalla, el 5 " +
                                "o una flecha"
                        } else {
                            "Toca la pantalla, el 5 o una flecha"
                        },
                        textAlign = TextAlign.Center,
                        color = LCD_PIXEL,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
}

// El teclado del Nokia: 2 arriba, 4 izquierda, 5 pausa, 6 derecha,
// 8 abajo.
// ---
// The Nokia keypad: 2 up, 4 left, 5 pause, 6 right, 8 down.
@Composable
private fun Keypad(onTurn: (Heading) -> Unit, onPause: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(modifier = Modifier.weight(1f))
            NokiaKey("2", "▲", { onTurn(Heading.UP) })
            Box(modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NokiaKey("4", "◀", { onTurn(Heading.LEFT) })
            NokiaKey("5", "⏸", onPause)
            NokiaKey("6", "▶", { onTurn(Heading.RIGHT) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(modifier = Modifier.weight(1f))
            NokiaKey("8", "▼", { onTurn(Heading.DOWN) })
            Box(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun RowScope.NokiaKey(number: String, sign: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .weight(1f)
            .height(KEY_HEIGHT.dp)
            .clip(RoundedCornerShape(KEY_HEIGHT.dp / 2))
            .background(KEY_FACE)
            .border(1.dp, KEY_EDGE, RoundedCornerShape(KEY_HEIGHT.dp / 2))
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            number,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(end = 6.dp),
        )
        Text(sign, fontSize = 13.sp, color = Mia2fColors.TextSoft)
    }
}

// Pausa al pasar a segundo plano (llamada, pantalla apagada…), como
// la música (AppMusic).
// ---
// Pauses when going to the background (call, screen off…), like the
// music (AppMusic).
@Composable
private fun PauseInBackground(onPause: () -> Unit) {
    val lifecycle = (LocalContext.current as? LifecycleOwner)?.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) onPause()
        }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }
}

private val BEZEL = 6.dp
private const val SWIPE_DP = 24
private const val PIXEL_GAP = 0.12f
private const val FLASH_MILLIS = 350
private const val FLASH_ALPHA = 0.45f
private const val KEY_HEIGHT = 44
private const val SHORT_OPTION = 14

// Colores del LCD del Nokia: fondo verde claro, píxeles casi negros.
// ---
// Nokia LCD colours: light green background, near-black pixels.
private val LCD_LIGHT = Color(0xFFC7F0D8)
private val LCD_GHOST = Color(0xFFB6DEC6)
private val LCD_PIXEL = Color(0xFF43523D)
private val LCD_HEAD = Color(0xFF2B3527)
private val LCD_FRAME = Color(0xFF1E2A1C)
private val KEY_FACE = Color(0xFF2A2F45)
private val KEY_EDGE = Color(0x55FFFFFF)
