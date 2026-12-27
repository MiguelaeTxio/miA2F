package com.miguelaetxio.mia2f.data.ranking

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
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
        scope.launch { rankingRepository.sendPushToken(token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val title = data["title"] ?: return
        val text = data["text"].orEmpty()
        val id = if (data["kind"] == KIND_CHALLENGE) ID_CHALLENGE else ID_DUEL
        StreakReminder.post(
            applicationContext, StreakReminder.CHANNEL_DUELS, id, title, text,
        )
    }

    private companion object {
        const val KIND_CHALLENGE = "challenge"
        const val ID_CHALLENGE = 2009
        const val ID_DUEL = 2010
    }
}
