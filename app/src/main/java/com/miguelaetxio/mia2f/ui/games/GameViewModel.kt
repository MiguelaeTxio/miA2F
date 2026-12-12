package com.miguelaetxio.mia2f.ui.games

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.data.games.GameKind
import com.miguelaetxio.mia2f.data.content.ContentRepository
import com.miguelaetxio.mia2f.data.games.GamePair
import com.miguelaetxio.mia2f.data.games.GameRecordStore
import com.miguelaetxio.mia2f.data.games.GameRound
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

    data class RoundIntro(
        val round: Int,
        val rows: Int,
        val seconds: Int,
        val bestRound: Int,
        val total: Int,
    ) : GameState()

    data class Playing(
        val round: Int,
        val left: List<GameTile?>,
        val right: List<GameTile?>,
        val selectedLeft: Int?,
        val selectedRight: Int?,
        val wrongLeft: Int?,
        val wrongRight: Int?,
        val millisLeft: Long,
        val matches: Int,
        val totalMillis: Long = millisLeft,
        val misses: Int = 0,
        // Destello (S6): true al acertar, false al fallar, null sin él.
        // ---
        // Flash (S6): true when right, false when wrong, null without.
        val flash: Boolean? = null,
    ) : GameState()

    data class RoundOver(
        val round: Int,
        val matches: Int,
        val points: Int,
        val isRecord: Boolean,
        val total: Int,
        val isLast: Boolean,
    ) : GameState()

    data class GameOver(
        val roundPoints: List<Int>,
        val total: Int,
        val best: Int,
        val isRecord: Boolean,
    ) : GameState()
}

/**
 * Runs one matching game (S4, H11): three timed rounds of a two-column
 * board; matched tiles leave a gap and, when only 2 pairs are left,
 * the gaps are refilled with new pairs. Points are matches per minute
 * of each round; records are kept per game and per round. Since S6
 * each round starts with a countdown and every match or miss flashes
 * the screen, to keep the pressure on.
 * ---
 * Lleva una partida de parejas (S4, H11): tres tandas cronometradas de
 * un tablero de dos columnas; cada pareja acertada deja hueco y,
 * cuando solo quedan 2 parejas, los huecos se rellenan con parejas
 * nuevas. Los puntos son aciertos por minuto de cada tanda; hay
 * récords por juego y por tanda. Desde S6 cada tanda empieza con cuenta
 * atrás y cada acierto o fallo hace destellar la pantalla, para
 * mantener la presión.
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
    private var round = 0
    private val roundPoints = mutableListOf<Int>()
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
     * Starts the round shown in the intro.
     * ---
     * Empieza la tanda que muestra la presentación.
     */
    fun startRound() {
        if (_state.value !is GameState.RoundIntro) return
        countdown?.cancel()
        countdown = viewModelScope.launch {
            for (step in 1..COUNTDOWN_STEPS) {
                _state.value = GameState.Countdown(step)
                delay(COUNTDOWN_STEP_MILLIS)
            }
            beginRound()
        }
    }

    private fun beginRound() {
        val setup = GameRound.ROUNDS[round]
        val ids = take(setup.rows)
        val endAt = System.currentTimeMillis() + setup.seconds * MILLIS
        _state.value = GameState.Playing(
            round = round,
            left = ids.map { GameTile(it, pairs[it].left) }.shuffled(),
            right = ids.map { GameTile(it, pairs[it].right) }.shuffled(),
            selectedLeft = null,
            selectedRight = null,
            wrongLeft = null,
            wrongRight = null,
            millisLeft = setup.seconds * MILLIS,
            matches = 0,
        )
        timer?.cancel()
        timer = viewModelScope.launch {
            while (true) {
                val left = endAt - System.currentTimeMillis()
                val playing = _state.value as? GameState.Playing ?: break
                if (left <= 0) {
                    endRound(playing.matches)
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
        if (leftTile != null && leftTile.pair == rightTile?.pair) {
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

    /**
     * After a round: the next round's intro, or the end of the game.
     * ---
     * Tras una tanda: la presentación de la siguiente, o el final.
     */
    fun nextRound() {
        round += 1
        if (round < GameRound.ROUNDS.size) showIntro() else endGame()
    }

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
                queue = ArrayDeque(pairs.indices.shuffled())
                round = 0
                roundPoints.clear()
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
                    queue = ArrayDeque(pairs.indices.shuffled())
                    round = 0
                    roundPoints.clear()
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
        val setup = GameRound.ROUNDS[round]
        _state.value = GameState.RoundIntro(
            round = round,
            rows = setup.rows,
            seconds = setup.seconds,
            bestRound = recordStore.bestRound(kind, round),
            total = roundPoints.sum(),
        )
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

    private fun endRound(matches: Int) {
        val setup = GameRound.ROUNDS[round]
        val points = setup.points(matches)
        roundPoints += points
        val isRecord = recordStore.saveRound(kind, round, points)
        AppLog.log(
            LogArea.STUDY,
            "Juego ${kind.name}, tanda ${round + 1}: $matches aciertos, " +
                "$points puntos" + if (isRecord) " (récord)" else "",
        )
        _state.value = GameState.RoundOver(
            round = round,
            matches = matches,
            points = points,
            isRecord = isRecord,
            total = roundPoints.sum(),
            isLast = round == GameRound.ROUNDS.lastIndex,
        )
    }

    private fun endGame() {
        val total = roundPoints.sum()
        val isRecord = recordStore.saveGame(kind, total)
        _state.value = GameState.GameOver(
            roundPoints = roundPoints.toList(),
            total = total,
            best = recordStore.bestGame(kind),
            isRecord = isRecord,
        )
    }

    private companion object {
        const val PREPARING = "Preparando las palabras…"
        const val MILLIS = 1000L
        const val TICK = 100L
        const val WRONG_FLASH = 400L
        const val COUNTDOWN_STEPS = 3
        const val COUNTDOWN_STEP_MILLIS = 800L
        const val PAIRS_LEFT_TO_REFILL = 2

        // Lo mismo que se pedía a Gemini (S4): entre 20 utilizables y 60.
        // ---
        // The same as asked of Gemini (S4): from 20 usable up to 60.
        const val MIN_DICTIONARY_PAIRS = 20
        const val MAX_DICTIONARY_PAIRS = 60
    }
}
