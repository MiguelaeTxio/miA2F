package com.miguelaetxio.mia2f.ui.games

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.data.games.GameKind
import com.miguelaetxio.mia2f.data.content.ContentRepository
import com.miguelaetxio.mia2f.data.games.GamePair
import com.miguelaetxio.mia2f.data.games.GameClock
import com.miguelaetxio.mia2f.data.games.GamePace
import com.miguelaetxio.mia2f.data.games.GameRecordStore
import com.miguelaetxio.mia2f.data.games.TimeBank
import com.miguelaetxio.mia2f.data.gemini.GeminiRepository
import com.miguelaetxio.mia2f.data.gemini.TeacherResult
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
 * One button of the board: the pair it belongs to and its text.
 * ---
 * Un botón del tablero: la pareja a la que pertenece y su texto.
 */
data class GameTile(val pair: Int, val text: String)

/**
 * What the game screen shows.
 * ---
 * Lo que muestra la pantalla del juego.
 */
sealed class GameState {
    data class Loading(val message: String) : GameState()

    data class Failed(val message: String, val isOffline: Boolean) :
        GameState()

    data class Countdown(val step: Int) : GameState()

    data class Intro(val best: Int) : GameState()

    data class Playing(
        val left: List<GameTile?>,
        val right: List<GameTile?>,
        val selectedLeft: Int?,
        val selectedRight: Int?,
        val wrongLeft: Int?,
        val wrongRight: Int?,
        val millisLeft: Long,
        val level: Int,
        val matches: Int,
        val misses: Int = 0,
        // Destello (S6): true al acertar, false al fallar, null sin él.
        // ---
        // Flash (S6): true when right, false when wrong, null without.
        val flash: Boolean? = null,
    ) : GameState()

    data class GameOver(
        val level: Int,
        val matches: Int,
        val misses: Int,
        val best: Int,
        val isRecord: Boolean,
    ) : GameState()
}

/**
 * Runs one matching game (S4, H11) with the shared clock (TimeBank,
 * S6): one board of two columns that never empties (when only 2 pairs
 * are left, the gaps are refilled with new pairs) and the game goes on
 * until the clock runs out. Each pair tried is an answer, timed from
 * the previous one. The record is the most pairs in one game.
 * ---
 * Lleva una partida de parejas (S4, H11) con el reloj común (TimeBank,
 * S6): un tablero de dos columnas que nunca se vacía (cuando solo
 * quedan 2 parejas, los huecos se rellenan con parejas nuevas) y la
 * partida sigue hasta que se agota el reloj. Cada pareja intentada es
 * una respuesta, cronometrada desde la anterior. El récord es el mayor
 * número de parejas en una partida.
 */
@HiltViewModel
class GameViewModel @Inject constructor(
    private val courseRepository: CourseRepository,
    private val studyPlanner: StudyPlanner,
    private val geminiRepository: GeminiRepository,
    private val recordStore: GameRecordStore,
    private val contentRepository: ContentRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<GameState>(
        GameState.Loading(PREPARING),
    )
    val state: StateFlow<GameState> = _state.asStateFlow()

    private var kind = GameKind.BILINGUAL
    private var started = false
    private var pairs: List<GamePair> = emptyList()
    private var queue = ArrayDeque<Int>()
    private var time = GameClock()
    private var answeredAt = 0L
    private var timer: Job? = null
    private var wrongClear: Job? = null
    private var countdown: Job? = null

    /**
     * Starts once: takes the pairs from the dictionaries of the units
     * already reached (H15), or asks Gemini while they have none.
     * ---
     * Empieza una sola vez: toma las parejas de los diccionarios de las
     * unidades ya alcanzadas (H15), o las pide a Gemini mientras no los
     * tengan.
     */
    fun start(kind: GameKind) {
        if (started) return
        started = true
        this.kind = kind
        load()
    }

    /**
     * Retries loading the pairs.
     * ---
     * Reintenta cargar las parejas.
     */
    fun retry() {
        load()
    }

    /**
     * Starts a game from the intro: countdown, then the board.
     * ---
     * Empieza una partida desde la presentación: cuenta atrás y luego
     * el tablero.
     */
    fun startGame() {
        if (_state.value !is GameState.Intro &&
            _state.value !is GameState.GameOver
        ) {
            return
        }
        countdown?.cancel()
        countdown = viewModelScope.launch {
            for (step in 1..COUNTDOWN_STEPS) {
                _state.value = GameState.Countdown(step)
                delay(COUNTDOWN_STEP_MILLIS)
            }
            beginGame()
        }
    }

    private fun beginGame() {
        queue = ArrayDeque(pairs.indices.shuffled())
        time = GameClock()
        answeredAt = System.currentTimeMillis()
        _state.value = newBoard(matches = 0, misses = 0)
        timer?.cancel()
        timer = viewModelScope.launch {
            while (true) {
                val left =
                    time.millis - (System.currentTimeMillis() - answeredAt)
                val playing = _state.value as? GameState.Playing ?: break
                if (left <= 0) {
                    endGame(playing)
                    break
                }
                _state.value = playing.copy(millisLeft = left)
                delay(TICK)
            }
        }
    }

    /**
     * Taps a tile of the left (isLeft) or right column.
     * ---
     * Pulsa un botón de la columna izquierda (isLeft) o derecha.
     */
    fun tap(isLeft: Boolean, index: Int) {
        val playing = _state.value as? GameState.Playing ?: return
        val column = if (isLeft) playing.left else playing.right
        if (column.getOrNull(index) == null) return
        val selected = if (isLeft) {
            playing.copy(selectedLeft = index)
        } else {
            playing.copy(selectedRight = index)
        }
        val l = selected.selectedLeft
        val r = selected.selectedRight
        if (l == null || r == null) {
            _state.value = selected
            return
        }
        val leftTile = selected.left[l]
        val rightTile = selected.right[r]
        val isRight = leftTile != null && leftTile.pair == rightTile?.pair
        val now = System.currentTimeMillis()
        val level = time.level
        time = TimeBank.afterAnswer(
            time, now - answeredAt, isRight, GamePace.PAIRS,
        )
        answeredAt = now
        if (time.millis <= 0) {
            endGame(
                if (isRight) {
                    selected.copy(matches = selected.matches + 1)
                } else {
                    selected.copy(misses = selected.misses + 1)
                },
            )
            return
        }
        if (time.level > level) {
            // Nivel nuevo: tablero nuevo, de 10 filas desde el nivel 2.
            // ---
            // New level: a new board, of 10 rows from level 2.
            _state.value = newBoard(
                matches = selected.matches + 1,
                misses = selected.misses,
            ).copy(flash = true)
        } else if (isRight) {
            _state.value = refill(
                selected.copy(
                    left = selected.left.toMutableList().also {
                        it[l] = null
                    },
                    right = selected.right.toMutableList().also {
                        it[r] = null
                    },
                    selectedLeft = null,
                    selectedRight = null,
                    matches = selected.matches + 1,
                    millisLeft = time.millis,
                    flash = true,
                )
            )
        } else {
            _state.value = selected.copy(
                selectedLeft = null,
                selectedRight = null,
                wrongLeft = l,
                wrongRight = r,
                misses = selected.misses + 1,
                millisLeft = time.millis,
                flash = false,
            )
        }
        wrongClear?.cancel()
        wrongClear = viewModelScope.launch {
            delay(WRONG_FLASH)
            (_state.value as? GameState.Playing)?.let {
                _state.value = it.copy(
                    wrongLeft = null,
                    wrongRight = null,
                    flash = null,
                )
            }
        }
    }

    private fun newBoard(matches: Int, misses: Int): GameState.Playing {
        val onBoard = (_state.value as? GameState.Playing)
            ?.left?.filterNotNull()?.map { it.pair }?.toSet().orEmpty()
        val ids = take(rowsFor(time.level), onBoard)
        return GameState.Playing(
            left = ids.map { GameTile(it, pairs[it].left) }.shuffled(),
            right = ids.map { GameTile(it, pairs[it].right) }.shuffled(),
            selectedLeft = null,
            selectedRight = null,
            wrongLeft = null,
            wrongRight = null,
            millisLeft = time.millis,
            level = time.level,
            matches = matches,
            misses = misses,
        )
    }

    private fun rowsFor(level: Int): Int =
        if (level == 1) ROWS else ROWS * 2

    private fun load() {
        viewModelScope.launch {
            _state.value = GameState.Loading(PREPARING)
            val course = courseRepository.course.value
            if (course == null) {
                _state.value = GameState.Failed(
                    "No hay temario guardado todavía.", isOffline = false,
                )
                return@launch
            }
            // Vocabulario de las unidades ya alcanzadas.
            // ---
            // Vocabulary of the units already reached.
            val reached = studyPlanner.plan(course)?.unit?.number ?: 1
            val fromDictionary = dictionaryPairs(
                contentRepository.units(
                    course,
                    course.units.filter { it.number <= reached }
                        .map { it.id },
                ).flatMap { it.pairs?.get(dictionaryKey()).orEmpty() },
            )
            if (fromDictionary.size >= MIN_DICTIONARY_PAIRS) {
                pairs = fromDictionary
                showIntro()
                return@launch
            }
            val scope = course.units
                .filter { it.number <= reached }
                .sortedBy { it.number }
                .joinToString("\n") { unit ->
                    "- Unidad ${unit.number}: ${unit.title} (" +
                        unit.concepts.joinToString("; ") { it.title } + ")"
                }
            when (
                val result = geminiRepository.generateGamePairs(kind, scope)
            ) {
                is TeacherResult.Success -> {
                    pairs = result.value
                    showIntro()
                }
                is TeacherResult.Error -> _state.value =
                    GameState.Failed(result.message, isOffline = false)
                TeacherResult.Offline -> _state.value = GameState.Failed(
                    "Sin conexión: el juego necesita Internet para " +
                        "preparar las palabras.",
                    isOffline = true,
                )
            }
        }
    }

    private fun dictionaryKey(): String = when (kind) {
        GameKind.RELATED -> "related"
        GameKind.BILINGUAL -> "bilingual"
        GameKind.PARTICIPLES -> "participles"
        GameKind.FEMININE -> "feminine"
        GameKind.OPPOSITES -> "opposites"
    }

    // Una muestra al azar distinta en cada partida, sin dos parejas que
    // compartan palabra (el tablero sería ambiguo), hasta
    // MAX_DICTIONARY_PAIRS.
    // ---
    // A different random sample each game, with no two pairs sharing a
    // word (the board would be ambiguous), up to MAX_DICTIONARY_PAIRS.
    private fun dictionaryPairs(raw: List<List<String>>): List<GamePair> {
        val lefts = mutableSetOf<String>()
        val rights = mutableSetOf<String>()
        return raw.shuffled()
            .filter { it.size == 2 }
            .mapNotNull { (left, right) ->
                val l = left.trim().lowercase()
                val r = right.trim().lowercase()
                if (l in lefts || r in rights) return@mapNotNull null
                lefts += l
                rights += r
                GamePair(left.trim(), right.trim())
            }
            .take(MAX_DICTIONARY_PAIRS)
    }

    private fun showIntro() {
        _state.value = GameState.Intro(best = recordStore.bestGame(kind))
    }

    // Cuando quedan 2 parejas, los huecos se llenan con parejas nuevas
    // (decisión de Miguel Ángel, S4).
    // ---
    // When 2 pairs are left, the gaps are filled with new pairs
    // (Miguel Ángel's decision, S4).
    private fun refill(playing: GameState.Playing): GameState.Playing {
        if (playing.left.count { it != null } > PAIRS_LEFT_TO_REFILL) {
            return playing
        }
        val onBoard = playing.left.filterNotNull().map { it.pair }.toSet()
        val leftGaps = playing.left.indices.filter { playing.left[it] == null }
        val rightGaps =
            playing.right.indices.filter { playing.right[it] == null }
        val ids = take(leftGaps.size, onBoard)
        val left = playing.left.toMutableList()
        val right = playing.right.toMutableList()
        ids.zip(leftGaps.shuffled()).forEach { (id, slot) ->
            left[slot] = GameTile(id, pairs[id].left)
        }
        ids.zip(rightGaps.shuffled()).forEach { (id, slot) ->
            right[slot] = GameTile(id, pairs[id].right)
        }
        return playing.copy(left = left, right = right)
    }

    // Siguientes parejas sin repetir las que están en el tablero; si
    // se acaban, se vuelven a barajar todas.
    // ---
    // Next pairs, never one already on the board; when they run out,
    // all are shuffled again.
    private fun take(count: Int, onBoard: Set<Int> = emptySet()): List<Int> {
        val chosen = mutableListOf<Int>()
        var reshuffled = false
        while (chosen.size < count) {
            if (queue.isEmpty()) {
                if (reshuffled) break
                reshuffled = true
                queue = ArrayDeque(
                    pairs.indices.filter { it !in onBoard }.shuffled(),
                )
            }
            val next = queue.removeFirstOrNull() ?: break
            if (next !in onBoard && next !in chosen) chosen += next
        }
        return chosen
    }

    private fun endGame(playing: GameState.Playing) {
        timer?.cancel()
        wrongClear?.cancel()
        val isRecord = recordStore.saveGame(
            kind, TimeBank.score(time.level, playing.matches),
        )
        AppLog.log(
            LogArea.STUDY,
            "Juego ${kind.name}: nivel ${time.level}, " +
                "${playing.matches} parejas, " +
                "${playing.misses} fallos" + if (isRecord) " (récord)" else "",
        )
        _state.value = GameState.GameOver(
            level = time.level,
            matches = playing.matches,
            misses = playing.misses,
            best = recordStore.bestGame(kind),
            isRecord = isRecord,
        )
    }

    private companion object {
        const val PREPARING = "Preparando las palabras…"
        const val TICK = 50L
        const val WRONG_FLASH = 400L
        const val COUNTDOWN_STEPS = 3
        const val COUNTDOWN_STEP_MILLIS = 800L
        const val PAIRS_LEFT_TO_REFILL = 2

        // 5 filas en el nivel 1 y el doble desde el 2 (Miguel Ángel, S6);
        // más de 10 no caben sin desplazar.
        // ---
        // 5 rows on level 1 and twice as many from level 2 (Miguel
        // Ángel, S6); more than 10 do not fit without scrolling.
        const val ROWS = 5

        // Lo mismo que se pedía a Gemini (S4): entre 20 utilizables y 60.
        // ---
        // The same as asked of Gemini (S4): from 20 usable up to 60.
        const val MIN_DICTIONARY_PAIRS = 20
        const val MAX_DICTIONARY_PAIRS = 60
    }
}
