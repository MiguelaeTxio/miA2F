package com.miguelaetxio.mia2f.ui.games

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.miguelaetxio.mia2f.data.games.AuxiliaryGame
import com.miguelaetxio.mia2f.data.games.ConcordanceGame
import com.miguelaetxio.mia2f.data.games.ConcordanceQuestion
import com.miguelaetxio.mia2f.data.games.GameRecordStore
import com.miguelaetxio.mia2f.data.log.AppLog
import com.miguelaetxio.mia2f.data.log.LogArea
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * What the "Concordances" screen shows.
 * ---
 * Lo que muestra la pantalla de «Concordancias».
 */
sealed class ConcordanceState {
    data class Intro(val bestRight: Int) : ConcordanceState()

    /**
     * "Preparados, listos, ¡ya!"; step goes 1, 2, 3.
     * ---
     * «Preparados, listos, ¡ya!»; step va 1, 2, 3.
     */
    data class Countdown(val step: Int) : ConcordanceState()

    /**
     * chosen is null while answering, or the button pressed (empty if
     * the cap ran out) during the short pause between questions.
     * ---
     * chosen es null mientras se contesta, o el botón pulsado (vacío si
     * se agotó el tope) durante la pausa breve entre preguntas.
     */
    data class Playing(
        val number: Int,
        val question: ConcordanceQuestion,
        val millisLeft: Long,
        val right: Int,
        val wrong: Int,
        val lastWasRight: Boolean?,
        val chosen: String? = null,
        val elapsed: Long = 0L,
        val capMillis: Long = ConcordanceGame.CAP_START_MILLIS,
        val isTimeout: Boolean = false,
    ) : ConcordanceState()

    data class Over(
        val reason: EndReason,
        val reached: Int,
        val right: Int,
        val wrong: Int,
        val millisLeft: Long,
        val isRecord: Boolean,
        val misses: List<ConcordanceQuestion>,
    ) : ConcordanceState()
}

/**
 * Runs one "Concordances" game (S5, H11) with the rules of "Être o
 * avoir": 30 s bank, time taken comes off it (twice if wrong), a
 * per-question cap that drops with every fault, three faults in a row
 * end the game.
 * ---
 * Lleva una partida de «Concordancias» (S5, H11) con las reglas de
 * «Être o avoir»: banca de 30 s, lo tardado se resta (el doble si se
 * falla), tope por pregunta que baja con cada fallo, tres fallos
 * seguidos acaban la partida.
 */
@HiltViewModel
class ConcordanceGameViewModel @Inject constructor(
    private val recordStore: GameRecordStore,
) : ViewModel() {

    private val _state = MutableStateFlow<ConcordanceState>(intro())
    val state: StateFlow<ConcordanceState> = _state.asStateFlow()

    private var questions: List<ConcordanceQuestion> = emptyList()
    private var index = 0
    private var bank = AuxiliaryGame.START_MILLIS
    private var shownAt = 0L
    private var right = 0
    private var wrong = 0
    private var streak = 0
    private val misses = mutableListOf<ConcordanceQuestion>()
    private var clock: Job? = null
    private var countdown: Job? = null

    fun start() {
        questions = ConcordanceGame.newGame()
        index = 0
        bank = AuxiliaryGame.START_MILLIS
        right = 0
        wrong = 0
        streak = 0
        misses.clear()
        clock?.cancel()
        countdown?.cancel()
        countdown = viewModelScope.launch {
            for (step in 1..COUNTDOWN_STEPS) {
                _state.value = ConcordanceState.Countdown(step)
                delay(COUNTDOWN_STEP_MILLIS)
            }
            show()
        }
    }

    /**
     * Answers the current question with the form on the button.
     * ---
     * Contesta la pregunta actual con la forma del botón.
     */
    fun answer(option: String) {
        val playing = _state.value as? ConcordanceState.Playing ?: return
        if (playing.lastWasRight != null) return
        val elapsed = (System.currentTimeMillis() - shownAt)
            .coerceAtMost(playing.capMillis)
        resolve(
            playing,
            chosen = option,
            elapsed = elapsed,
            isTimeout = false,
        )
    }

    private fun resolve(
        playing: ConcordanceState.Playing,
        chosen: String,
        elapsed: Long,
        isTimeout: Boolean,
    ) {
        clock?.cancel()
        val isRight = !isTimeout && chosen == playing.question.answer
        if (isRight) {
            right += 1
            streak = 0
        } else {
            wrong += 1
            streak += 1
            misses += playing.question
        }
        bank -= if (isRight) elapsed else elapsed * AuxiliaryGame.WRONG_FACTOR
        if (bank <= 0) {
            end(EndReason.OUT_OF_TIME)
            return
        }
        _state.value = playing.copy(
            millisLeft = bank,
            right = right,
            wrong = wrong,
            lastWasRight = isRight,
            chosen = chosen,
            elapsed = elapsed,
            isTimeout = isTimeout,
        )
        viewModelScope.launch {
            delay(PAUSE)
            index += 1
            when {
                streak >= AuxiliaryGame.WRONG_STREAK_LIMIT ->
                    end(EndReason.WRONG_STREAK)
                index < questions.size -> show()
                else -> end(EndReason.COMPLETED)
            }
        }
    }

    fun backToIntro() {
        clock?.cancel()
        countdown?.cancel()
        _state.value = intro()
    }

    private fun show() {
        shownAt = System.currentTimeMillis()
        _state.value = ConcordanceState.Playing(
            number = index + 1,
            question = questions[index],
            millisLeft = bank,
            right = right,
            wrong = wrong,
            lastWasRight = null,
            capMillis = ConcordanceGame.capFor(wrong),
        )
        clock?.cancel()
        clock = viewModelScope.launch {
            while (true) {
                delay(TICK)
                val elapsed = System.currentTimeMillis() - shownAt
                val left = bank - elapsed
                if (left <= 0) {
                    bank = 0
                    end(EndReason.OUT_OF_TIME)
                    break
                }
                val playing = _state.value as? ConcordanceState.Playing ?: break
                if (elapsed >= playing.capMillis) {
                    resolve(
                        playing,
                        chosen = "",
                        elapsed = playing.capMillis,
                        isTimeout = true,
                    )
                    break
                }
                _state.value = playing.copy(
                    millisLeft = left,
                    elapsed = elapsed,
                )
            }
        }
    }

    private fun end(reason: EndReason) {
        clock?.cancel()
        val reached = when (reason) {
            EndReason.COMPLETED -> questions.size
            EndReason.WRONG_STREAK -> index
            EndReason.OUT_OF_TIME -> index + 1
        }
        val left = bank.coerceAtLeast(0)
        val isRecord = recordStore.saveConcordance(right)
        AppLog.log(
            LogArea.STUDY,
            "Juego concordancias: $reached/${questions.size}, $right " +
                "bien, $wrong mal, quedan $left ms, fin $reason" +
                if (isRecord) " (récord)" else "",
        )
        _state.value = ConcordanceState.Over(
            reason = reason,
            reached = reached,
            right = right,
            wrong = wrong,
            millisLeft = left,
            isRecord = isRecord,
            misses = misses.toList(),
        )
    }

    private fun intro() = ConcordanceState.Intro(
        bestRight = recordStore.bestConcordanceRight(),
    )

    private companion object {
        const val TICK = 50L
        const val PAUSE = 600L
        const val COUNTDOWN_STEPS = 3
        const val COUNTDOWN_STEP_MILLIS = 800L
    }
}
