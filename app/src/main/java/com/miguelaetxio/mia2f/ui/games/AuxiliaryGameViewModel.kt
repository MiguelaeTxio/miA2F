package com.miguelaetxio.mia2f.ui.games

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.miguelaetxio.mia2f.data.games.AuxiliaryGame
import com.miguelaetxio.mia2f.data.games.GameClock
import com.miguelaetxio.mia2f.data.games.GamePace
import com.miguelaetxio.mia2f.data.games.GameRecordStore
import com.miguelaetxio.mia2f.data.games.TimeBank
import com.miguelaetxio.mia2f.data.games.Participle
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
 * What the "être or avoir" screen shows.
 * ---
 * Lo que muestra la pantalla de «être o avoir».
 */
sealed class AuxiliaryState {
    data class Intro(val best: Int) : AuxiliaryState()

    /**
     * "Preparados, listos, ¡ya!" before the first participle; step
     * goes 1, 2, 3.
     * ---
     * «Preparados, listos, ¡ya!» antes del primer participio; step va
     * 1, 2, 3.
     */
    data class Countdown(val step: Int) : AuxiliaryState()

    /**
     * lastWasRight is null while answering, or the result of the last
     * answer during the short pause between participles (clock
     * stopped).
     * ---
     * lastWasRight es null mientras se contesta, o el resultado de la
     * última respuesta durante la pausa breve entre participios (reloj
     * parado).
     */
    data class Playing(
        val number: Int,
        val participle: Participle,
        val millisLeft: Long,
        val level: Int,
        val right: Int,
        val wrong: Int,
        val lastWasRight: Boolean?,
    ) : AuxiliaryState()

    /**
     * End of the game; misses are the participles got wrong, for the
     * end credits.
     * ---
     * Fin de partida; misses son los participios fallados, para los
     * créditos finales.
     */
    data class Over(
        val reason: EndReason,
        val level: Int,
        val reached: Int,
        val right: Int,
        val wrong: Int,
        val millisLeft: Long,
        val isRecord: Boolean,
        val misses: List<Participle>,
    ) : AuxiliaryState()
}

enum class EndReason { COMPLETED, OUT_OF_TIME }

/**
 * Runs one "être or avoir" game (S4, H11) with the shared clock
 * (TimeBank, S6): it runs while each participle is on screen and stops
 * during the short pause after answering. The game ends after all the
 * participles or when the clock runs out.
 * ---
 * Lleva una partida de «être o avoir» (S4, H11) con el reloj común
 * (TimeBank, S6): corre mientras el participio está en pantalla y se
 * para en la pausa breve tras contestar. La partida acaba tras todos
 * los participios o cuando se agota el reloj.
 */
@HiltViewModel
class AuxiliaryGameViewModel @Inject constructor(
    private val recordStore: GameRecordStore,
) : ViewModel() {

    private val _state = MutableStateFlow<AuxiliaryState>(intro())
    val state: StateFlow<AuxiliaryState> = _state.asStateFlow()

    private var participles: List<Participle> = emptyList()
    private var index = 0
    private var time = GameClock()
    private var shownAt = 0L
    private var right = 0
    private var wrong = 0
    private val misses = mutableListOf<Participle>()
    private var clock: Job? = null
    private var countdown: Job? = null

    /**
     * Starts a new game.
     * ---
     * Empieza una partida nueva.
     */
    fun start() {
        participles = AuxiliaryGame.newGame()
        index = 0
        time = GameClock()
        right = 0
        wrong = 0
        misses.clear()
        clock?.cancel()
        countdown?.cancel()
        countdown = viewModelScope.launch {
            for (step in 1..COUNTDOWN_STEPS) {
                _state.value = AuxiliaryState.Countdown(step)
                delay(COUNTDOWN_STEP_MILLIS)
            }
            show()
        }
    }

    /**
     * Answers the current participle: isEtre for the être button.
     * ---
     * Contesta el participio actual: isEtre para el botón être.
     */
    fun answer(isEtre: Boolean) {
        val playing = _state.value as? AuxiliaryState.Playing ?: return
        if (playing.lastWasRight != null) return
        val elapsed = System.currentTimeMillis() - shownAt
        resolve(
            playing,
            isRight = isEtre == playing.participle.isEtre,
            elapsed = elapsed,
        )
    }

    // Acierto o fallo, con el reloj común (TimeBank).
    // ---
    // Right or wrong, with the shared clock (TimeBank).
    private fun resolve(
        playing: AuxiliaryState.Playing,
        isRight: Boolean,
        elapsed: Long,
    ) {
        clock?.cancel()
        if (isRight) {
            right += 1
        } else {
            wrong += 1
            misses += playing.participle
        }
        time = TimeBank.afterAnswer(
            time, elapsed, isRight, GamePace.AUXILIARY,
        )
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
        )
        viewModelScope.launch {
            delay(PAUSE)
            index += 1
            when {
                index < participles.size -> show()
                else -> end(EndReason.COMPLETED)
            }
        }
    }

    /**
     * Back to the intro (records).
     * ---
     * Vuelta a la presentación (récords).
     */
    fun backToIntro() {
        clock?.cancel()
        countdown?.cancel()
        _state.value = intro()
    }

    private fun show() {
        shownAt = System.currentTimeMillis()
        _state.value = AuxiliaryState.Playing(
            number = index + 1,
            participle = participles[index],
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
                val elapsed = System.currentTimeMillis() - shownAt
                val left = time.millis - elapsed
                if (left <= 0) {
                    time = time.copy(millis = 0)
                    end(EndReason.OUT_OF_TIME)
                    break
                }
                val playing = _state.value as? AuxiliaryState.Playing ?: break
                _state.value = playing.copy(millisLeft = left)
            }
        }
    }

    private fun end(reason: EndReason) {
        clock?.cancel()
        val reached = when (reason) {
            EndReason.COMPLETED -> participles.size
            EndReason.OUT_OF_TIME -> index + 1
        }
        val left = time.millis.coerceAtLeast(0)
        val isRecord =
            recordStore.saveAuxiliary(TimeBank.score(time.level, right))
        AppLog.log(
            LogArea.STUDY,
            "Juego être/avoir: $reached/${participles.size}, $right " +
                "bien, $wrong mal, nivel ${time.level}, quedan $left ms, " +
                "fin $reason" +
                if (isRecord) " (récord)" else "",
        )
        _state.value = AuxiliaryState.Over(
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

    private fun intro() = AuxiliaryState.Intro(
        best = recordStore.bestAuxiliary(),
    )

    private companion object {
        const val TICK = 50L
        const val PAUSE = 600L
        const val COUNTDOWN_STEPS = 3
        const val COUNTDOWN_STEP_MILLIS = 800L
    }
}
