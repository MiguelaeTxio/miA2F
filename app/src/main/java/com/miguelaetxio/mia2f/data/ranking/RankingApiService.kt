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
