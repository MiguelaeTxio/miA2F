package com.miguelaetxio.mia2f.ui.games

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.miguelaetxio.mia2f.data.games.AuxiliaryGame
import com.miguelaetxio.mia2f.data.games.GameRecordStore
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
    data class Intro(val bestReached: Int, val bestLeft: Long) :
        AuxiliaryState()

    /**
     * lastWasRight is null while answering, or the result of the last
     * answer during the short pause between participles (clock
     * stopped). elapsed is the time on this participle, for the red
     * shift; isTimeout, that the cap ran out.
     * ---
     * lastWasRight es null mientras se contesta, o el resultado de la
     * última respuesta durante la pausa breve entre participios (reloj
     * parado). elapsed es el tiempo en este participio, para el
     * corrimiento al rojo; isTimeout, que se agotó el tope.
     */
    data class Playing(
        val number: Int,
        val participle: Participle,
        val millisLeft: Long,
        val right: Int,
        val wrong: Int,
        val lastWasRight: Boolean?,
        val elapsed: Long = 0L,
        val capMillis: Long = AuxiliaryGame.CAP_START_MILLIS,
        val isTimeout: Boolean = false,
    ) : AuxiliaryState()

    data class Over(
        val isCompleted: Boolean,
        val reached: Int,
        val right: Int,
        val wrong: Int,
        val millisLeft: Long,
        val isRecord: Boolean,
    ) : AuxiliaryState()
}

/**
 * Runs one "être or avoir" game (S4, H11): a 10 s bank; each
 * participle's clock runs from when it appears until the button is
 * pressed, and that time comes off the bank (twice as much if wrong).
 * The game ends after 17 participles or when the bank runs out.
 * ---
 * Lleva una partida de «être o avoir» (S4, H11): banca de 10 s; el
 * reloj de cada participio corre desde que aparece hasta que se pulsa,
 * y ese tiempo se resta de la banca (el doble si se falla). La partida
 * acaba tras 17 participios o cuando se agota la banca.
 */
@HiltViewModel
class AuxiliaryGameViewModel @Inject constructor(
    private val recordStore: GameRecordStore,
) : ViewModel() {

    private val _state = MutableStateFlow<AuxiliaryState>(intro())
    val state: StateFlow<AuxiliaryState> = _state.asStateFlow()

    private var participles: List<Participle> = emptyList()
    private var index = 0
    private var bank = AuxiliaryGame.START_MILLIS
    private var shownAt = 0L
    private var right = 0
    private var wrong = 0
    private var clock: Job? = null

    /**
     * Starts a new game.
     * ---
     * Empieza una partida nueva.
     */
    fun start() {
        participles = AuxiliaryGame.newGame()
        index = 0
        bank = AuxiliaryGame.START_MILLIS
        right = 0
        wrong = 0
        show()
    }

    /**
     * Answers the current participle: isEtre for the être button.
     * ---
     * Contesta el participio actual: isEtre para el botón être.
     */
    fun answer(isEtre: Boolean) {
        val playing = _state.value as? AuxiliaryState.Playing ?: return
        if (playing.lastWasRight != null) return
        val elapsed = (System.currentTimeMillis() - shownAt)
            .coerceAtMost(playing.capMillis)
        resolve(
            playing,
            isRight = isEtre == playing.participle.isEtre,
            elapsed = elapsed,
            isTimeout = false,
        )
    }

    // Acierto, fallo o tope agotado (que cuenta como fallo).
    // ---
    // Right, wrong or cap run out (which counts as wrong).
    private fun resolve(
        playing: AuxiliaryState.Playing,
        isRight: Boolean,
        elapsed: Long,
        isTimeout: Boolean,
    ) {
        clock?.cancel()
        if (isRight) right += 1 else wrong += 1
        bank -= if (isRight) elapsed else elapsed * AuxiliaryGame.WRONG_FACTOR
        if (bank <= 0) {
            end(isCompleted = false)
            return
        }
        _state.value = playing.copy(
            millisLeft = bank,
            right = right,
            wrong = wrong,
            lastWasRight = isRight,
            elapsed = elapsed,
            isTimeout = isTimeout,
        )
        viewModelScope.launch {
            delay(PAUSE)
            index += 1
            if (index < participles.size) show() else end(isCompleted = true)
        }
    }

    /**
     * Back to the intro (records).
     * ---
     * Vuelta a la presentación (récords).
     */
    fun backToIntro() {
        clock?.cancel()
        _state.value = intro()
    }

    private fun show() {
        shownAt = System.currentTimeMillis()
        _state.value = AuxiliaryState.Playing(
            number = index + 1,
            participle = participles[index],
            millisLeft = bank,
            right = right,
            wrong = wrong,
            lastWasRight = null,
            capMillis = AuxiliaryGame.capFor(wrong),
        )
        clock?.cancel()
        clock = viewModelScope.launch {
            while (true) {
                delay(TICK)
                val elapsed = System.currentTimeMillis() - shownAt
                val left = bank - elapsed
                if (left <= 0) {
                    bank = 0
                    end(isCompleted = false)
                    break
                }
                val playing = _state.value as? AuxiliaryState.Playing ?: break
                if (elapsed >= playing.capMillis) {
                    resolve(
                        playing,
                        isRight = false,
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

    private fun end(isCompleted: Boolean) {
        clock?.cancel()
        val reached = if (isCompleted) participles.size else index + 1
        val left = bank.coerceAtLeast(0)
        val isRecord = recordStore.saveAuxiliary(
            reached = reached,
            millisLeft = if (isCompleted) left else 0L,
        )
        AppLog.log(
            LogArea.STUDY,
            "Juego être/avoir: $reached/${participles.size}, $right " +
                "bien, $wrong mal, quedan $left ms" +
                if (isRecord) " (récord)" else "",
        )
        _state.value = AuxiliaryState.Over(
            isCompleted = isCompleted,
            reached = reached,
            right = right,
            wrong = wrong,
            millisLeft = left,
            isRecord = isRecord,
        )
    }

    private fun intro() = AuxiliaryState.Intro(
        bestReached = recordStore.bestAuxiliaryReached(),
        bestLeft = recordStore.bestAuxiliaryLeft(),
    )

    private companion object {
        const val TICK = 50L
        const val PAUSE = 600L
    }
}
