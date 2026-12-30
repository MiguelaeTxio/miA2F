package com.miguelaetxio.mia2f.data.ranking

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.miguelaetxio.mia2f.data.log.AppLog
import com.miguelaetxio.mia2f.data.log.LogArea
import com.miguelaetxio.mia2f.data.streak.StreakReminder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Push notifications of the duels (S8, H16), sent by the server
 * (CampuStudiOnline H40) even with the app closed. They come as data
 * (kind, title, text) and are shown here, on the «Duelos» channel; the
 * ids match the local ones, so a push and a local notice of the same
 * event replace each other instead of piling up.
 * ---
 * Avisos push de los duelos (S8, H16), que manda el servidor
 * (CampuStudiOnline H40) aunque la app esté cerrada. Llegan como datos
 * (kind, title, text) y se muestran aquí, en el canal «Duelos»; los ids
 * coinciden con los locales, así que un push y un aviso local del mismo
 * hecho se sustituyen en vez de amontonarse.
 */
@AndroidEntryPoint
class PushService : FirebaseMessagingService() {

    @Inject
    lateinit var rankingRepository: RankingRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        AppLog.log(LogArea.APP, "Avisos push: identificador nuevo")
        scope.launch { rankingRepository.sendPushToken(token) }
    }

    /**
     * With the app in front (or for data-only messages). With the app
     * closed, the system shows the notice by itself on «Duelos».
     * ---
     * Con la app delante (o mensajes solo de datos). Con la app
     * cerrada, el sistema muestra el aviso solo, en «Duelos».
     */
    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        AppLog.log(LogArea.APP, "Avisos push: recibido ${data["kind"]}")
        val title = data["title"] ?: message.notification?.title ?: return
        val text = data["text"] ?: message.notification?.body.orEmpty()
        when (data["kind"]) {
            KIND_STREAK -> StreakReminder.post(
                applicationContext, StreakReminder.CHANNEL_STREAK,
                StreakReminder.streakId(), title, text,
            )
            else -> StreakReminder.post(
                applicationContext, StreakReminder.CHANNEL_DUELS,
                when (data["kind"]) {
                    KIND_CHALLENGE -> ID_CHALLENGE
                    KIND_SEARCH -> ID_SEARCH
                    else -> ID_DUEL
                },
                title, text,
            )
        }
    }

    private companion object {
        const val KIND_CHALLENGE = "challenge"
        const val KIND_STREAK = "streak"
        const val KIND_SEARCH = "search"
        const val ID_CHALLENGE = 2009
        const val ID_DUEL = 2010
        const val ID_SEARCH = 2011
    }
}
