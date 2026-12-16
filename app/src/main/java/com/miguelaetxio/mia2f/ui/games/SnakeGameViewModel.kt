package com.miguelaetxio.mia2f.ui.games

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.miguelaetxio.mia2f.data.content.ContentRepository
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.data.games.Cell
import com.miguelaetxio.mia2f.data.games.Food
import com.miguelaetxio.mia2f.data.games.GameRecordStore
import com.miguelaetxio.mia2f.data.games.Heading
import com.miguelaetxio.mia2f.data.games.QuickGame
import com.miguelaetxio.mia2f.data.games.QuickQuestion
import com.miguelaetxio.mia2f.data.games.SnakeGame
import com.miguelaetxio.mia2f.data.games.SnakeStep
import com.miguelaetxio.mia2f.data.games.TimeBank
import com.miguelaetxio.mia2f.data.log.AppLog
import com.miguelaetxio.mia2f.data.log.LogArea
import com.miguelaetxio.mia2f.data.study.StudyPlanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * What happened last, for the sound and the flash of the board.
 * ---
 * Qué pasó lo último, para el sonido y el destello del tablero.
 */
enum class SnakeEvent { RIGHT, WRONG, CRASH }

/**
 * What the snake screen shows.
 * ---
 * Lo que muestra la pantalla de la serpiente.
 */
sealed class SnakeState {
    data object Loading : SnakeState()

    data class Locked(val message: String) : SnakeState()

    data class Intro(val best: Int, val available: Int) : SnakeState()

    data class Playing(
        val body: List<Cell>,
        val foods: List<Food>,
        val question: QuickQuestion,
        val right: Int,
        val wrong: Int,
        val lives: Int,
        val level: Int,
        val paused: Boolean,
        // Al empezar (Miguel Ángel, S7): quieta hasta que se lea la
        // pregunta.
        // ---
        // At the start (Miguel Ángel, S7): still until the question
        // has been read.
        val waiting: Boolean,
        val event: SnakeEvent?,
        // Sube en cada suceso, para que el sonido suene aunque se
        // repita el mismo.
        // ---
        // Goes up on every event, so the sound plays even when the
        // same one repeats.
        val eventCount: Int,
    ) : SnakeState()

    data class Over(
        val level: Int,
        val right: Int,
        val wrong: Int,
        val isRecord: Boolean,
        val misses: List<String>,
    ) : SnakeState()
}

/**
 * Runs the snake game (S7, H11): the classic loop, one step every few
 * milliseconds; the questions are the bank's choice exercises of the
 * units already reached, like "Contrarreloj", so it works with every
 * course.
 * ---
 * Lleva el juego de la serpiente (S7, H11): el bucle de siempre, un
 * paso cada pocos milisegundos; las preguntas son los ejercicios de
 * opciones del banco de las unidades ya alcanzadas, como en
 * «Contrarreloj», así que sirve para cualquier curso.
 */
@HiltViewModel
class SnakeGameViewModel @Inject constructor(
    private val courseRepository: CourseRepository,
    private val contentRepository: ContentRepository,
    private val studyPlanner: StudyPlanner,
    private val recordStore: GameRecordStore,
) : ViewModel() {

    private val _state = MutableStateFlow<SnakeState>(SnakeState.Loading)
    val state: StateFlow<SnakeState> = _state.asStateFlow()

    private var started = false
    private var pool: List<QuickQuestion> = emptyList()
    private var questions: List<QuickQuestion> = emptyList()
    private var index = 0
    private var heading = Heading.RIGHT
    private val turns = ArrayDeque<Heading>()
    private var loop: Job? = null
    private val misses = mutableListOf<String>()

    /**
     * Loads the questions once.
     * ---
     * Carga las preguntas una sola vez.
     */
    fun open() {
        if (started) return
        started = true
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val course = courseRepository.course.value
        if (course == null) {
            _state.value = SnakeState.Locked("No hay temario guardado todavía.")
            return
        }
        val units = course.units.sortedBy { it.number }
        val reached = studyPlanner.plan(course)?.unit?.number ?: 1
        val contents = contentRepository.units(course, units.map { it.id })
            .associateBy { it.unitId }
        val perUnit = units.map { unit ->
            unit.number to contents[unit.id]?.exercises.orEmpty()
                .mapNotNull(QuickGame::fromExercise)
                .filter(SnakeGame::fits)
        }
        pool = perUnit.filter { it.first <= reached }.flatMap { it.second }
        if (pool.size >= QuickGame.MIN_QUESTIONS) {
            showIntro()
            return
        }
        var total = 0
        val opensAt = perUnit.firstOrNull { (_, list) ->
            total += list.size
            total >= QuickGame.MIN_QUESTIONS
        }?.first
        _state.value = SnakeState.Locked(
            if (opensAt == null) {
                "Este curso aún no tiene preguntas para la serpiente."
            } else {
                "La serpiente se abre al llegar a la unidad $opensAt " +
                    "(ahora vas por la $reached)."
            },
        )
    }

    fun start() {
        loop?.cancel()
        questions = QuickGame.newGame(pool)
        index = 0
        misses.clear()
        heading = Heading.RIGHT
        turns.clear()
        val body = SnakeGame.startBody()
        val question = questions.first()
        // Sin cuenta atrás (Miguel Ángel, S7): la partida empieza en
        // pausa para leer la pregunta, y arranca con un toque o un giro.
        // ---
        // No countdown (Miguel Ángel, S7): the game starts paused to
        // read the question, and goes with a tap or a turn.
        _state.value = SnakeState.Playing(
            body = body,
            foods = SnakeGame.placeFoods(body, question.options),
            question = question,
            right = 0,
            wrong = 0,
            lives = SnakeGame.LIVES,
            level = 1,
            paused = true,
            waiting = true,
            event = null,
            eventCount = 0,
        )
        runLoop()
    }

    /**
     * A turn from a swipe or a key. Up to two are kept, so a quick
     * double turn is not lost; turning back on itself is ignored.
     * ---
     * Un giro por deslizar o por tecla. Se guardan hasta dos, para no
     * perder un doble giro rápido; volverse sobre sí misma se ignora.
     */
    fun turn(to: Heading) {
        val playing = _state.value as? SnakeState.Playing ?: return
        // En pausa, un giro arranca ya en esa dirección.
        // ---
        // When paused, a turn starts moving that way at once.
        if (playing.paused) {
            if (!to.isOpposite(heading)) heading = to
            turns.clear()
            resume()
            return
        }
        val last = turns.lastOrNull() ?: heading
        if (to == last || to.isOpposite(last)) return
        if (turns.size < MAX_TURNS) turns.addLast(to)
    }

    fun togglePause() {
        val playing = _state.value as? SnakeState.Playing ?: return
        _state.value = playing.copy(
            paused = !playing.paused,
            waiting = false,
            event = null,
        )
    }

    /**
     * Goes on after a pause or a crash (a tap on the board).
     * ---
     * Sigue tras una pausa o un choque (un toque en el tablero).
     */
    fun resume() {
        val playing = _state.value as? SnakeState.Playing ?: return
        if (playing.paused) {
            _state.value = playing.copy(
                paused = false,
                waiting = false,
                event = null,
            )
        }
    }

    /**
     * Pauses when the app goes to the background.
     * ---
     * Pausa cuando la app pasa a segundo plano.
     */
    fun pause() {
        val playing = _state.value as? SnakeState.Playing ?: return
        if (!playing.paused) _state.value = playing.copy(paused = true)
    }

    fun backToIntro() {
        loop?.cancel()
        showIntro()
    }

    private fun runLoop() {
        loop?.cancel()
        loop = viewModelScope.launch {
            while (true) {
                val playing = _state.value as? SnakeState.Playing ?: break
                delay(SnakeGame.tickMillis(playing.level))
                val now = _state.value as? SnakeState.Playing ?: break
                if (now.paused) continue
                advance(now)
            }
        }
    }

    private fun advance(playing: SnakeState.Playing) {
        turns.removeFirstOrNull()?.let { heading = it }
        when (val step = SnakeGame.step(playing.body, heading, playing.foods)) {
            is SnakeStep.Moved ->
                _state.value = playing.copy(body = step.body, event = null)
            is SnakeStep.Ate -> eat(playing, step)
            SnakeStep.Crashed -> crash(playing)
        }
    }

    private fun eat(playing: SnakeState.Playing, step: SnakeStep.Ate) {
        val question = playing.question
        val isRight = step.food.option == question.answer
        val body = if (isRight) {
            step.body
        } else {
            // Comer mal no hace crecer: pierde la casilla ganada y una
            // más, sin bajar de la longitud inicial.
            // ---
            // Eating wrong does not grow: it loses the square gained
            // and one more, never below the starting length.
            step.body.take(
                (step.body.size - 2).coerceAtLeast(SnakeGame.START_LENGTH),
            )
        }
        if (!isRight) misses += missLine(question, step.food.option)
        val right = playing.right + if (isRight) 1 else 0
        val wrong = playing.wrong + if (isRight) 0 else 1
        val lives = playing.lives - if (isRight) 0 else 1
        if (lives <= 0) {
            end(playing.level, right, wrong)
            return
        }
        val next = nextQuestion()
        _state.value = playing.copy(
            body = body,
            foods = SnakeGame.placeFoods(body, next.options),
            question = next,
            right = right,
            wrong = wrong,
            lives = lives,
            level = SnakeGame.levelOf(right),
            event = if (isRight) SnakeEvent.RIGHT else SnakeEvent.WRONG,
            eventCount = playing.eventCount + 1,
        )
    }

    // Choque: una vida menos y vuelta a empezar en el centro con la
    // misma pregunta y la comida en otro sitio.
    // ---
    // Crash: one life less and back to the middle with the same
    // question and the food somewhere else.
    private fun crash(playing: SnakeState.Playing) {
        val lives = playing.lives - 1
        if (lives <= 0) {
            end(playing.level, playing.right, playing.wrong)
            return
        }
        heading = Heading.RIGHT
        turns.clear()
        val body = SnakeGame.startBody()
        _state.value = playing.copy(
            body = body,
            foods = SnakeGame.placeFoods(body, playing.question.options),
            lives = lives,
            paused = true,
            event = SnakeEvent.CRASH,
            eventCount = playing.eventCount + 1,
        )
    }

    private fun nextQuestion(): QuickQuestion {
        index += 1
        if (index >= questions.size) {
            questions = QuickGame.newGame(pool)
            index = 0
        }
        return questions[index]
    }

    private fun missLine(question: QuickQuestion, chosen: String): String {
        val why = question.whyWrong[chosen]?.ifEmpty { null } ?: question.why
        return question.solved() + (why?.let { ". $it" } ?: "")
    }

    private fun end(level: Int, right: Int, wrong: Int) {
        loop?.cancel()
        val isRecord = recordStore.saveQuick(
            SnakeGame.ID,
            TimeBank.score(level, right),
        )
        AppLog.log(
            LogArea.STUDY,
            "Juego ${SnakeGame.ID}: $right bien, $wrong mal, nivel " +
                "$level" + if (isRecord) " (récord)" else "",
        )
        _state.value = SnakeState.Over(
            level = level,
            right = right,
            wrong = wrong,
            isRecord = isRecord,
            misses = misses.toList(),
        )
    }

    private fun showIntro() {
        _state.value = SnakeState.Intro(
            best = recordStore.bestQuick(SnakeGame.ID),
            available = pool.size,
        )
    }

    private companion object {
        const val MAX_TURNS = 2
    }
}
