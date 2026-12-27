package com.miguelaetxio.mia2f.data.ranking

import android.content.Context
import com.google.firebase.messaging.FirebaseMessaging
import com.google.gson.Gson
import com.miguelaetxio.mia2f.data.access.AccessRepository
import com.miguelaetxio.mia2f.data.games.GameRecordStore
import com.miguelaetxio.mia2f.data.log.AppLog
import com.miguelaetxio.mia2f.data.log.LogArea
import com.miguelaetxio.mia2f.data.streak.StreakStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import retrofit2.Response
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Who this phone is in the leaderboards: only the alias is shown.
 * ---
 * Quién es este móvil en las clasificaciones: solo se ve el alias.
 */
data class RankingProfile(
    val alias: String? = null,
    val group: String? = null,
) {
    val isRegistered: Boolean get() = alias != null
}

/**
 * Result of a request, with the server's message when it fails.
 * ---
 * Resultado de una petición, con el mensaje del servidor si falla.
 */
sealed class RankingResult<out T> {
    data class Ok<T>(val value: T) : RankingResult<T>()
    data class Failed(val message: String) : RankingResult<Nothing>()
}

/**
 * Leaderboards of all users (S8, H16): sign-up with an alias, upload
 * of the best scores after every game, and the top of each game.
 * ---
 * Clasificaciones de todos los usuarios (S8, H16): alta con alias,
 * subida de los récords tras cada partida y la cabeza de cada juego.
 */
@OptIn(FlowPreview::class)
@Singleton
class RankingRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val api: RankingApiService,
    private val accessRepository: AccessRepository,
    private val recordStore: GameRecordStore,
    streakStore: StreakStore,
) {

    private val prefs =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _profile = MutableStateFlow(
        RankingProfile(
            alias = prefs.getString(KEY_ALIAS, null),
            group = prefs.getString(KEY_GROUP, null),
        )
    )
    val profile: StateFlow<RankingProfile> = _profile.asStateFlow()

    // Id de esta instalación: aleatorio, sin nada personal.
    // ---
    // Id of this install: random, nothing personal.
    private val playerId: String
        get() = prefs.getString(KEY_PLAYER_ID, null) ?: UUID.randomUUID()
            .toString().replace("-", "")
            .also { prefs.edit().putString(KEY_PLAYER_ID, it).apply() }

    init {
        refreshPushToken()
        // Cada partida terminada (StreakStore avanza) sube los récords.
        // ---
        // Every finished game (StreakStore ticks) uploads the records.
        scope.launch {
            streakStore.changes.drop(1).debounce(UPLOAD_DELAY_MILLIS)
                .collect { uploadBests() }
        }
    }

    /**
     * Signs up (or renames) with an alias, then uploads every record.
     * ---
     * Da de alta (o renombra) con un alias y sube todos los récords.
     */
    suspend fun register(alias: String): RankingResult<Unit> {
        val id = playerId
        val proof = accessRepository.rankingProof(id)
            ?: return RankingResult.Failed(
                "Este móvil no guarda su QR de acceso (se activó antes de " +
                    "las clasificaciones). Vuelve a activarlo con el QR."
            )
        val reply = call {
            api.register(RegisterRequest(id, alias.trim(), proof.signature,
                proof.qr))
        }
        if (reply is RankingResult.Failed) return reply
        val body = (reply as RankingResult.Ok).value
        val token = body.token
            ?: return RankingResult.Failed("Respuesta no válida.")
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_ALIAS, body.alias ?: alias.trim())
            .putString(KEY_GROUP, body.group)
            .apply()
        _profile.value = RankingProfile(body.alias ?: alias.trim(), body.group)
        AppLog.log(LogArea.APP, "Clasificaciones: alta (${body.group})")
        uploadBests()
        refreshPushToken()
        return RankingResult.Ok(Unit)
    }

    /**
     * Asks Firebase for this phone's id and gives it to the server, so
     * duel notices arrive with the app closed (S8). Without sign-up or
     * without Firebase, nothing happens.
     * ---
     * Pide a Firebase el identificador de este móvil y se lo da al
     * servidor, para que los avisos de duelo lleguen con la app cerrada
     * (S8). Sin alta o sin Firebase, no pasa nada.
     */
    fun refreshPushToken() {
        if (prefs.getString(KEY_TOKEN, null) == null) return
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { id ->
                scope.launch { sendPushToken(id) }
            }
        }
    }

    suspend fun sendPushToken(pushToken: String) {
        val token = prefs.getString(KEY_TOKEN, null) ?: return
        if (pushToken == prefs.getString(KEY_PUSH_SENT, null)) return
        val result = call {
            api.pushToken(PushTokenRequest(playerId, token, pushToken))
        }
        if (result is RankingResult.Ok) {
            prefs.edit().putString(KEY_PUSH_SENT, pushToken).apply()
            AppLog.log(LogArea.APP, "Clasificaciones: aviso push activado")
        }
    }

    /**
     * Uploads every best score; the server keeps the highest.
     * ---
     * Sube todos los récords; el servidor se queda con el más alto.
     */
    suspend fun uploadBests() {
        val token = prefs.getString(KEY_TOKEN, null) ?: return
        val bests = recordStore.allBests()
        if (bests.isEmpty()) return
        val result = call {
            api.scores(ScoresRequest(playerId, token, bests))
        }
        if (result is RankingResult.Failed) {
            AppLog.log(LogArea.APP, "Clasificaciones: subida fallida: " +
                result.message)
        }
    }

    suspend fun ranking(
        recordKey: String,
        everybody: Boolean,
    ): RankingResult<RankingReply> = call {
        api.ranking(recordKey, if (everybody) "all" else "group", playerId)
    }

    /**
     * Id and token of this phone for the duels; null without sign-up.
     * ---
     * Id y token de este móvil para los duelos; null sin alta.
     */
    fun credentials(): Pair<String, String>? =
        prefs.getString(KEY_TOKEN, null)?.let { playerId to it }

    suspend fun overall(
        recordKeys: List<String>,
        everybody: Boolean,
    ): RankingResult<RankingReply> = call {
        api.overall(recordKeys.joinToString(","),
            if (everybody) "all" else "group", playerId)
    }

    internal suspend fun <T> call(
        request: suspend () -> Response<T>,
    ): RankingResult<T> = try {
        val response = request()
        val body = response.body()
        if (response.isSuccessful && body != null) {
            RankingResult.Ok(body)
        } else {
            val message = runCatching {
                gson.fromJson(response.errorBody()?.string(),
                    ErrorReply::class.java)?.error
            }.getOrNull()
            RankingResult.Failed(message ?: "El servidor no responde " +
                "(${response.code()}).")
        }
    } catch (e: Exception) {
        RankingResult.Failed("Sin conexión con las clasificaciones.")
    }

    private companion object {
        const val PREFS_NAME = "ranking"
        const val KEY_PLAYER_ID = "player_id"
        const val KEY_TOKEN = "token"
        const val KEY_ALIAS = "alias"
        const val KEY_GROUP = "group"
        const val KEY_PUSH_SENT = "push_sent"
        const val UPLOAD_DELAY_MILLIS = 2_000L
    }
}
