package com.miguelaetxio.mia2f.data.ranking

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * Leaderboard API (S8, H16), served by CampuStudiOnline on
 * PythonAnywhere (its H40, app mia2f_ranking).
 * ---
 * API de clasificaciones (S8, H16), servida por CampuStudiOnline en
 * PythonAnywhere (su H40, app mia2f_ranking).
 */
interface RankingApiService {

    @POST("mia2f/api/register/")
    suspend fun register(@Body body: RegisterRequest): Response<RegisterReply>

    @POST("mia2f/api/scores/")
    suspend fun scores(@Body body: ScoresRequest): Response<ScoresReply>

    @GET("mia2f/api/ranking/")
    suspend fun ranking(
        @Query("game") game: String,
        @Query("scope") scope: String,
        @Query("player_id") playerId: String,
    ): Response<RankingReply>

    // Avisos push (S8): identificador de Firebase de este móvil.
    // ---
    // Push notifications (S8): Firebase id of this phone.
    @POST("mia2f/api/push-token/")
    suspend fun pushToken(@Body body: PushTokenRequest): Response<ScoresReply>

    // Racha para los recordatorios por push (S8).
    // ---
    // Streak for the push reminders (S8).
    @POST("mia2f/api/streak/")
    suspend fun streak(@Body body: StreakRequest): Response<StreakReply>

    // Recordman de todos los juegos: puntos por puesto más niveles.
    // ---
    // Recordman of every game: points by position plus levels.
    @GET("mia2f/api/overall/")
    suspend fun overall(
        @Query("games") games: String,
        @Query("scope") scope: String,
        @Query("player_id") playerId: String,
    ): Response<RankingReply>
}

/**
 * Duels (S8, H16): same server, «/mia2f/api/duel/…».
 * ---
 * Duelos (S8, H16): mismo servidor, «/mia2f/api/duel/…».
 */
interface DuelApiService {

    @POST("mia2f/api/duel/search/")
    suspend fun search(@Body body: DuelRequest): Response<DuelView>

    @POST("mia2f/api/duel/challenge/")
    suspend fun challenge(@Body body: DuelRequest): Response<DuelView>

    @POST("mia2f/api/duel/incoming/")
    suspend fun incoming(@Body body: DuelRequest): Response<IncomingReply>

    @POST("mia2f/api/duel/accept/")
    suspend fun accept(@Body body: DuelRequest): Response<DuelView>

    @POST("mia2f/api/duel/state/")
    suspend fun state(@Body body: DuelRequest): Response<DuelView>

    @POST("mia2f/api/duel/round/")
    suspend fun round(@Body body: DuelRequest): Response<DuelView>

    @POST("mia2f/api/duel/cancel/")
    suspend fun cancel(@Body body: DuelRequest): Response<DuelView>

    @GET("mia2f/api/duel/ranking/")
    suspend fun ranking(
        @Query("player_id") playerId: String,
    ): Response<DuelRankingReply>
}

data class DuelOffer(
    val course: String,
    val reached: Int,
    val games: Map<String, Int>,
)

data class DuelRequest(
    val player_id: String,
    val token: String,
    val offer: DuelOffer? = null,
    val alias: String? = null,
    val duel_id: String? = null,
    val round: Int? = null,
    val score: Int? = null,
)

data class DuelRoundView(val you: Int?, val rival: Int?)

data class DuelWins(val you: Int, val rival: Int)

data class DuelView(
    val duel_id: String,
    val status: String,
    val rival: String?,
    val game: String?,
    val unit: Int,
    val seed: Long,
    val round: Int?,
    val rounds: List<DuelRoundView>?,
    val wins: DuelWins?,
    val result: String?,
    val abandon: Boolean?,
    val seconds_left: Int,
)

data class IncomingChallenge(
    val duel_id: String,
    val from: String,
    val course: String?,
    val seconds_left: Int,
)

data class IncomingReply(val challenges: List<IncomingChallenge>?)

data class DuelRankingRow(
    val position: Int,
    val alias: String,
    val won: Int,
    val drawn: Int,
    val lost: Int,
    val me: Boolean,
)

data class DuelRankingReply(
    val table: List<DuelRankingRow>?,
    val players: List<String>?,
)

data class RegisterRequest(
    val player_id: String,
    val alias: String,
    val signature: String?,
    val qr: String?,
)

data class RegisterReply(
    val token: String?,
    val group: String?,
    val alias: String?,
)

data class ScoresRequest(
    val player_id: String,
    val token: String,
    val scores: Map<String, Int>,
)

data class ScoresReply(val saved: Int?)

data class StreakRequest(
    val player_id: String,
    val token: String,
    val active_days: List<String>,
    val earned_days: List<String>,
    val reminders: Boolean,
    val zone: String,
)

data class StreakReply(val push: Boolean?)

data class PushTokenRequest(
    val player_id: String,
    val token: String,
    val push_token: String,
)

data class RankingRow(
    val position: Int,
    val alias: String?,
    val score: Int,
    val me: Boolean,
)

data class RankingMe(
    val position: Int,
    val score: Int,
    // Solo en la conjunta: puntos por puesto y nivel de cada juego.
    // ---
    // Overall only: points by position and level of each game.
    val games: Map<String, GamePoints>? = null,
)

data class GamePoints(val position: Int, val level: Int)

data class RankingReply(
    val game: String?,
    val scope: String?,
    val group: String?,
    val total: Int?,
    val top: List<RankingRow>?,
    val me: RankingMe?,
)

data class ErrorReply(val error: String?)
