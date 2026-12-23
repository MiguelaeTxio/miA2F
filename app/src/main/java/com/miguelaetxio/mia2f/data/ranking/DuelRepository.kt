package com.miguelaetxio.mia2f.data.ranking

import com.miguelaetxio.mia2f.data.content.ContentRepository
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.data.games.QuickGame
import com.miguelaetxio.mia2f.data.log.AppLog
import com.miguelaetxio.mia2f.data.log.LogArea
import com.miguelaetxio.mia2f.data.study.StudyPlanner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Duels (S8, H16): search for a rival of the group, challenge an alias,
 * accept a challenge, follow the state and send each round. The server
 * is CampuStudiOnline (its H40); the app polls it.
 * ---
 * Duelos (S8, H16): buscar rival del grupo, retar a un alias, aceptar
 * un reto, seguir el estado y mandar cada ronda. El servidor es
 * CampuStudiOnline (su H40); la app lo consulta cada poco.
 */
@Singleton
class DuelRepository @Inject constructor(
    private val api: DuelApiService,
    private val ranking: RankingRepository,
    private val courseRepository: CourseRepository,
    private val contentRepository: ContentRepository,
    private val studyPlanner: StudyPlanner,
) {

    private val _active = MutableStateFlow<DuelView?>(null)

    /**
     * The duel on screen (searching, challenge, playing or just over).
     * ---
     * El duelo en pantalla (buscando, reto, en juego o recién acabado).
     */
    val active: StateFlow<DuelView?> = _active.asStateFlow()

    private val _incoming = MutableStateFlow<IncomingChallenge?>(null)

    /**
     * A challenge waiting for this player (banner over every screen).
     * ---
     * Un reto que espera a este jugador (aviso sobre cualquier
     * pantalla).
     */
    val incoming: StateFlow<IncomingChallenge?> = _incoming.asStateFlow()

    val isRegistered: Boolean get() = ranking.credentials() != null

    private val _openRequested = MutableStateFlow(false)

    /**
     * A challenge was accepted from the banner: open the duels screen.
     * ---
     * Se aceptó un reto desde el aviso: abrir la pantalla de duelos.
     */
    val openRequested: StateFlow<Boolean> = _openRequested.asStateFlow()

    fun requestOpen() {
        _openRequested.value = true
    }

    fun consumeOpen() {
        _openRequested.value = false
    }

    fun close() {
        _active.value = null
    }

    suspend fun search(): RankingResult<DuelView> = withOffer { id, token, offer ->
        api.search(DuelRequest(id, token, offer = offer))
    }

    suspend fun challenge(alias: String): RankingResult<DuelView> =
        withOffer { id, token, offer ->
            api.challenge(DuelRequest(id, token, offer = offer, alias = alias))
        }

    suspend fun accept(duelId: String): RankingResult<DuelView> =
        withOffer { id, token, offer ->
            api.accept(DuelRequest(id, token, offer = offer, duel_id = duelId))
        }.also { _incoming.value = null }

    fun decline() {
        _incoming.value = null
    }

    suspend fun refresh(): RankingResult<DuelView>? {
        val duel = _active.value ?: return null
        val (id, token) = ranking.credentials() ?: return null
        return track(ranking.call {
            api.state(DuelRequest(id, token, duel_id = duel.duel_id))
        })
    }

    suspend fun sendRound(round: Int, score: Int): RankingResult<DuelView>? {
        val duel = _active.value ?: return null
        val (id, token) = ranking.credentials() ?: return null
        AppLog.log(LogArea.APP, "Duelo: ronda $round, $score puntos")
        return track(ranking.call {
            api.round(DuelRequest(id, token, duel_id = duel.duel_id,
                round = round, score = score))
        })
    }

    suspend fun cancel() {
        val duel = _active.value ?: return
        val (id, token) = ranking.credentials() ?: return
        track(ranking.call {
            api.cancel(DuelRequest(id, token, duel_id = duel.duel_id))
        })
    }

    /**
     * Looks for challenges to this player (polled while the app is
     * open).
     * ---
     * Mira si hay retos para este jugador (se consulta con la app
     * abierta).
     */
    suspend fun checkIncoming() {
        val (id, token) = ranking.credentials() ?: return
        if (_active.value != null) return
        val reply = ranking.call { api.incoming(DuelRequest(id, token)) }
        if (reply is RankingResult.Ok) {
            _incoming.value = reply.value.challenges?.firstOrNull()
        }
    }

    suspend fun table(): RankingResult<DuelRankingReply>? {
        val (id, _) = ranking.credentials() ?: return null
        return ranking.call { api.ranking(id) }
    }

    private fun track(
        result: RankingResult<DuelView>,
    ): RankingResult<DuelView> {
        if (result is RankingResult.Ok) _active.value = result.value
        return result
    }

    private suspend fun withOffer(
        request: suspend (String, String, DuelOffer) ->
        retrofit2.Response<DuelView>,
    ): RankingResult<DuelView> {
        val (id, token) = ranking.credentials()
            ?: return RankingResult.Failed(
                "Antes, entra en las clasificaciones (🏆) con tu alias."
            )
        val offer = offer()
            ?: return RankingResult.Failed("No hay curso cargado.")
        return track(ranking.call { request(id, token, offer) })
    }

    /**
     * What this phone can play: course and content version (only the
     * same questions are paired), unit reached and, for each «Elige
     * rápido» game, the unit where it opens.
     * ---
     * Lo que puede jugar este móvil: curso y versión del contenido (solo
     * se empareja con las mismas preguntas), unidad alcanzada y, para
     * cada juego de «Elige rápido», la unidad en que se abre.
     */
    private suspend fun offer(): DuelOffer? {
        val course = courseRepository.course.value ?: return null
        val units = course.units.sortedBy { it.number }
        val contents = contentRepository.units(course, units.map { it.id })
            .associateBy { it.unitId }
        val ids = listOf(QuickGame.BANK_ID) +
            course.games.orEmpty().map { it.id }
        val games = ids.mapNotNull { gameId ->
            var total = 0
            units.firstOrNull { unit ->
                val content = contents[unit.id]
                total += when {
                    content == null -> 0
                    gameId == QuickGame.BANK_ID -> content.exercises.orEmpty()
                        .mapNotNull(QuickGame::fromExercise).size
                    else -> content.games.orEmpty()
                        .filter { it.game == gameId }
                        .mapNotNull(QuickGame::fromItem).size
                }
                total >= QuickGame.MIN_QUESTIONS
            }?.let { gameId to it.number }
        }.toMap()
        return DuelOffer(
            course = "${course.id}@${course.version}",
            reached = studyPlanner.plan(course)?.unit?.number ?: 1,
            games = games,
        )
    }
}
