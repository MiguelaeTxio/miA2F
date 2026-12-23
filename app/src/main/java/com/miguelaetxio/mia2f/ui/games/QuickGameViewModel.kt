package com.miguelaetxio.mia2f.ui.games

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.miguelaetxio.mia2f.data.content.ContentRepository
import com.miguelaetxio.mia2f.data.content.UnitContent
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.data.games.GameClock
import com.miguelaetxio.mia2f.data.games.GameRecordStore
import com.miguelaetxio.mia2f.data.games.QuickGame
import com.miguelaetxio.mia2f.data.games.QuickGameInfo
import com.miguelaetxio.mia2f.data.games.QuickQuestion
import com.miguelaetxio.mia2f.data.games.TimeBank
import com.miguelaetxio.mia2f.data.log.AppLog
import com.miguelaetxio.mia2f.data.log.LogArea
import com.miguelaetxio.mia2f.data.speech.CourseVoice
import com.miguelaetxio.mia2f.data.speech.VoiceStatus
import com.miguelaetxio.mia2f.data.study.StudyPlanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.random.Random
import javax.inject.Inject

/**
 * What an "Elige rápido" screen shows.
 * ---
 * Lo que muestra una pantalla de «Elige rápido».
 */
sealed class QuickState {
    data object Loading : QuickState()

    /**
     * Not enough questions yet in the units reached.
     * ---
     * Aún no hay preguntas suficientes en las unidades alcanzadas.
     */
    data class Locked(val message: String) : QuickState()

    data class Intro(val best: Int, val available: Int) : QuickState()

    data class Countdown(val step: Int) : QuickState()

    data class Playing(
        val number: Int,
        val question: QuickQuestion,
        val millisLeft: Long,
        val level: Int,
        val right: Int,
        val wrong: Int,
        val lastWasRight: Boolean?,
        val chosen: String? = null,
    ) : QuickState()

    data class Over(
        val reason: EndReason,
        val level: Int,
        val reached: Int,
        val right: Int,
        val wrong: Int,
        val millisLeft: Long,
        val isRecord: Boolean,
        val misses: List<String>,
    ) : QuickState()
}

/**
 * Runs one "Elige rápido" game (S7, H11) with the shared clock
 * (TimeBank), like "Concordancias": its questions come from the units
 * already reached, the bank exercises for "Contrarreloj" and the
 * course's game items for the rest. Listening games say each question
 * with the phone's voice.
 * ---
 * Lleva una partida de «Elige rápido» (S7, H11) con el reloj común
 * (TimeBank), como «Concordancias»: las preguntas salen de las
 * unidades ya alcanzadas, los ejercicios del banco en «Contrarreloj» y
 * los ítems de juego del curso en los demás. Los juegos de oído dicen
 * cada pregunta con la voz del móvil.
 */
@HiltViewModel
class QuickGameViewModel @Inject constructor(
    private val courseRepository: CourseRepository,
    private val contentRepository: ContentRepository,
    private val studyPlanner: StudyPlanner,
    private val recordStore: GameRecordStore,
    private val voice: CourseVoice,
) : ViewModel() {

    private val _state = MutableStateFlow<QuickState>(QuickState.Loading)
    val state: StateFlow<QuickState> = _state.asStateFlow()

    val voiceStatus: StateFlow<VoiceStatus> = voice.status

    val languageName: String
        get() = voice.languageName

    /**
     * Re-checks the voice, e.g. after installing it.
     * ---
     * Vuelve a comprobar la voz, p. ej. tras instalarla.
     */
    fun recheckVoice() = voice.start()

    private val _info = MutableStateFlow(QuickGame.BANK)
    val info: StateFlow<QuickGameInfo> = _info.asStateFlow()

    private var started = false
    private var pool: List<QuickQuestion> = emptyList()
    private var questions: List<QuickQuestion> = emptyList()
    private var index = 0
    private var time = GameClock()
    private var shownAt = 0L
    private var right = 0
    private var wrong = 0
    private val misses = mutableListOf<String>()
    private var clock: Job? = null
    private var countdown: Job? = null

    /**
     * Loads the game once: its questions from the units reached.
     * ---
     * Carga el juego una sola vez: sus preguntas de las unidades
     * alcanzadas.
     */
    fun open(gameId: String) {
        if (started) return
        started = true
        viewModelScope.launch { load(gameId) }
    }

    // Duelo (S8, H16): unidades del rival menos avanzado y semilla común.
    // ---
    // Duel (S8, H16): units of the less advanced rival and shared seed.
    private var duelSeed: Long? = null
    private var duelRound = 0

    /**
     * Opens the game for a duel round: questions of the units up to
     * [unit] and chance fixed by [seed] and [round], the same for both
     * rivals.
     * ---
     * Abre el juego para una ronda de duelo: preguntas de las unidades
     * hasta [unit] y azar fijado por [seed] y [round], el mismo para los
     * dos rivales.
     */
    fun openDuel(gameId: String, unit: Int, seed: Long, round: Int) {
        if (started) return
        started = true
        duelSeed = seed
        duelRound = round
        viewModelScope.launch { load(gameId, unit) }
    }

    private suspend fun load(gameId: String, unitLimit: Int? = null) {
        val course = courseRepository.course.value
        if (course == null) {
            _state.value = QuickState.Locked(
                "No hay temario guardado todavía.",
            )
            return
        }
        val info = if (gameId == QuickGame.BANK_ID) {
            QuickGame.BANK
        } else {
            course.games.orEmpty().firstOrNull { it.id == gameId }
                ?.let(QuickGame::info)
        }
        if (info == null) {
            _state.value = QuickState.Locked("Este juego ya no está en el curso.")
            return
        }
        _info.value = info
        if (info.isListening) voice.start()
        val units = course.units.sortedBy { it.number }
        val reached = unitLimit
            ?: studyPlanner.plan(course)?.unit?.number ?: 1
        val contents = contentRepository.units(course, units.map { it.id })
            .associateBy { it.unitId }
        val perUnit = units.map { unit ->
            unit.number to contents[unit.id]?.let { questionsOf(it, gameId) }
                .orEmpty()
        }
        pool = perUnit.filter { it.first <= reached }.flatMap { it.second }
        if (pool.size >= QuickGame.MIN_QUESTIONS) {
            showIntro()
            return
        }
        // Primera unidad con la que ya habría preguntas suficientes.
        // ---
        // First unit with which there would be enough questions.
        var total = 0
        val opensAt = perUnit.firstOrNull { (_, list) ->
            total += list.size
            total >= QuickGame.MIN_QUESTIONS
        }?.first
        _state.value = QuickState.Locked(
            if (opensAt == null) {
                "Este curso aún no tiene preguntas para este juego."
            } else {
                "Este juego se abre al llegar a la unidad $opensAt " +
                    "(ahora vas por la $reached)."
            },
        )
    }

    private fun questionsOf(content: UnitContent, gameId: String) =
        if (gameId == QuickGame.BANK_ID) {
            content.exercises.orEmpty().mapNotNull(QuickGame::fromExercise)
        } else {
            content.games.orEmpty().filter { it.game == gameId }
                .mapNotNull(QuickGame::fromItem)
        }

    fun start() {
        val random = duelSeed?.let { Random(it * DUEL_SEED_MIX + duelRound) }
            ?: Random.Default
        questions = QuickGame.newGame(pool, random)
        index = 0
        time = GameClock()
        right = 0
        wrong = 0
        misses.clear()
        clock?.cancel()
        countdown?.cancel()
        countdown = viewModelScope.launch {
            for (step in 1..COUNTDOWN_STEPS) {
                _state.value = QuickState.Countdown(step)
                delay(COUNTDOWN_STEP_MILLIS)
            }
            show()
        }
    }

    /**
     * Answers the current question with the text on the button.
     * ---
     * Contesta la pregunta actual con el texto del botón.
     */
    fun answer(option: String) {
        val playing = _state.value as? QuickState.Playing ?: return
        if (playing.lastWasRight != null) return
        clock?.cancel()
        val elapsed = System.currentTimeMillis() - shownAt
        val question = playing.question
        val isRight = option == question.answer
        if (isRight) {
            right += 1
        } else {
            wrong += 1
            misses += missLine(question, option)
        }
        time = TimeBank.afterAnswer(time, elapsed, isRight, _info.value.pace)
        if (time.millis <= 0) {
            end(EndReason.OUT_OF_TIME)
            return
        }
        _state.value = playing.copy(
            millisLeft = time.millis,
            level = time.level,
            right = right,
            wrong = wrong,
            lastWasRight = isRight,
            chosen = option,
        )
        viewModelScope.launch {
            delay(PAUSE)
            index += 1
            when {
                index < questions.size -> show()
                else -> end(EndReason.COMPLETED)
            }
        }
    }

    /**
     * Says the current question again (listening games).
     * ---
     * Vuelve a decir la pregunta actual (juegos de oído).
     */
    fun replay() {
        val playing = _state.value as? QuickState.Playing ?: return
        playing.question.say?.let { voice.speak(it, slow = false) }
    }

    fun backToIntro() {
        clock?.cancel()
        countdown?.cancel()
        voice.stop()
        showIntro()
    }

    private fun missLine(question: QuickQuestion, chosen: String): String {
        val why = question.whyWrong[chosen]?.ifEmpty { null } ?: question.why
        return question.solved() +
            (question.hint?.let { " ($it)" } ?: "") +
            (why?.let { ". $it" } ?: "")
    }

    private fun show() {
        val question = questions[index]
        question.say?.let { voice.speak(it, slow = false) }
        shownAt = System.currentTimeMillis()
        _state.value = QuickState.Playing(
            number = index + 1,
            question = question,
            millisLeft = time.millis,
            level = time.level,
            right = right,
            wrong = wrong,
            lastWasRight = null,
        )
        clock?.cancel()
        clock = viewModelScope.launch {
            while (true) {
                delay(TICK)
                val left = time.millis - (System.currentTimeMillis() - shownAt)
                if (left <= 0) {
                    time = time.copy(millis = 0)
                    end(EndReason.OUT_OF_TIME)
                    break
                }
                val playing = _state.value as? QuickState.Playing ?: break
                _state.value = playing.copy(millisLeft = left)
            }
        }
    }

    private fun end(reason: EndReason) {
        clock?.cancel()
        voice.stop()
        val reached = when (reason) {
            EndReason.COMPLETED -> questions.size
            EndReason.OUT_OF_TIME -> index + 1
        }
        val left = time.millis.coerceAtLeast(0)
        val gameId = _info.value.id
        val isRecord =
            recordStore.saveQuick(gameId, TimeBank.score(time.level, right))
        AppLog.log(
            LogArea.STUDY,
            "Juego $gameId: $reached/${questions.size}, $right bien, " +
                "$wrong mal, nivel ${time.level}, quedan $left ms, " +
                "fin $reason" + if (isRecord) " (récord)" else "",
        )
        _state.value = QuickState.Over(
            reason = reason,
            level = time.level,
            reached = reached,
            right = right,
            wrong = wrong,
            millisLeft = left,
            isRecord = isRecord,
            misses = misses.toList(),
        )
    }

    private fun showIntro() {
        _state.value = QuickState.Intro(
            best = recordStore.bestQuick(_info.value.id),
            available = pool.size,
        )
    }

    override fun onCleared() {
        voice.shutdown()
    }

    private companion object {
        const val DUEL_SEED_MIX = 31L
        const val TICK = 50L
        const val PAUSE = 600L
        const val COUNTDOWN_STEPS = 3
        const val COUNTDOWN_STEP_MILLIS = 800L
    }
}
