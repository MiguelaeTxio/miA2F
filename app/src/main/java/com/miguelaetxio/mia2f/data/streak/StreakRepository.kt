package com.miguelaetxio.mia2f.data.streak

import com.miguelaetxio.mia2f.data.study.StudySessionDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A moment worth a banner: the day's flame lit or a shield earned.
 * ---
 * Un momento que merece aviso: la llama del día encendida o un
 * comodín ganado.
 */
data class StreakEvent(val icon: String, val text: String)

/**
 * The streak (S8, H16) from the finished classes (Room) and the games
 * and shields (StreakStore). Recomputed on every change and when the
 * day changes.
 * ---
 * La racha (S8, H16) a partir de las clases terminadas (Room) y de las
 * partidas y comodines (StreakStore). Se recalcula con cada cambio y al
 * cambiar el día.
 */
@Singleton
class StreakRepository @Inject constructor(
    studySessionDao: StudySessionDao,
    private val store: StreakStore,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val today = flow {
        while (true) {
            emit(LocalDate.now())
            delay(DAY_CHECK_MILLIS)
        }
    }.distinctUntilChanged()

    val status: StateFlow<StreakStatus> = combine(
        studySessionDao.observeEndTimes(),
        store.changes,
        today,
    ) { endTimes, _, day ->
        compute(endTimes, day)
    }.stateIn(scope, SharingStarted.Eagerly, StreakStatus())

    private val _events = MutableSharedFlow<StreakEvent>(
        extraBufferCapacity = 4,
    )

    /**
     * Banners for the whole app (MainActivity).
     * ---
     * Avisos para toda la app (MainActivity).
     */
    val events: SharedFlow<StreakEvent> = _events.asSharedFlow()

    init {
        scope.launch {
            store.earnedEvents.collect { reason ->
                _events.emit(StreakEvent("🛡️", "$reason Comodín ganado"))
            }
        }
        // Solo cuando la llama se enciende con la app abierta, no al
        // arrancar con el día ya hecho.
        // ---
        // Only when the flame lights with the app open, not when
        // starting with the day already done.
        scope.launch {
            var previous = StreakStatus()
            status.collect { now ->
                if (previous.loaded && !previous.activeToday &&
                    now.activeToday
                ) {
                    _events.emit(
                        StreakEvent("🔥", "¡Racha de ${now.current} " +
                            if (now.current == 1) "día!" else "días!")
                    )
                }
                previous = now
            }
        }
    }

    /**
     * The streak right now, for the reminder (no flow running).
     * ---
     * La racha en este momento, para el aviso (sin flujo en marcha).
     */
    fun currentStatus(endTimes: List<Long>): StreakStatus =
        compute(endTimes, LocalDate.now())

    private fun compute(endTimes: List<Long>, day: LocalDate): StreakStatus {
        val zone = ZoneId.systemDefault()
        val classDays = endTimes.map {
            Instant.ofEpochMilli(it).atZone(zone).toLocalDate()
        }
        return StreakCalculator.compute(
            activeDays = (classDays + store.gameDays()).toSet(),
            earnedOn = store.earnedDays(),
            today = day,
        ).copy(loaded = true)
    }

    private companion object {
        const val DAY_CHECK_MILLIS = 60_000L
    }
}
