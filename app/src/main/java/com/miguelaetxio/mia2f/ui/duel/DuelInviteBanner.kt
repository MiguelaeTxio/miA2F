package com.miguelaetxio.mia2f.ui.duel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import com.miguelaetxio.mia2f.data.streak.StreakReminder
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors
import kotlinx.coroutines.delay

/**
 * «⚔️ Silvia te reta» over every screen (S8, H16): challenges are
 * checked every 10 s while the app is in front.
 * ---
 * «⚔️ Silvia te reta» sobre cualquier pantalla (S8, H16): los retos se
 * miran cada 10 s mientras la app está delante.
 */
@Composable
fun DuelInviteBanner(viewModel: DuelViewModel = hiltViewModel()) {
    val incoming by viewModel.incoming.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current
    // Cada 10 s con la app delante y cada 30 s detrás, mientras Android
    // la mantenga viva; detrás, el reto llega como notificación (S8).
    // ---
    // Every 10 s with the app in front and every 30 s behind, while
    // Android keeps it alive; behind, the challenge comes as a
    // notification (S8).
    LaunchedEffect(lifecycle) {
        var notified: String? = null
        while (true) {
            viewModel.checkIncoming()
            val front = lifecycle.currentState
                .isAtLeast(Lifecycle.State.RESUMED)
            val challenge = viewModel.incoming.value
            if (!front && challenge != null &&
                challenge.duel_id != notified
            ) {
                notified = challenge.duel_id
                StreakReminder.post(
                    context, StreakReminder.CHANNEL_DUELS,
                    INVITE_NOTIFICATION,
                    "⚔️ ${challenge.from} te reta",
                    "Tienes ${challenge.seconds_left} s para aceptar. " +
                        "Abre miA2F.",
                )
            }
            delay(if (front) CHECK_MILLIS else BACKGROUND_CHECK_MILLIS)
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = incoming != null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            val challenge = incoming
            // Placa opaca (S8): el cristal transparente no se leía sobre
            // el resto de la pantalla.
            // ---
            // Opaque plaque (S8): the transparent glass could not be
            // read over the rest of the screen.
            val shape = RoundedCornerShape(20.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(16.dp, shape)
                    .background(Mia2fColors.Night, shape)
                    .border(2.dp, Mia2fColors.Amber, shape)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "⚔️ ${challenge?.from.orEmpty()} te reta a un duelo",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = viewModel::decline) {
                        Text("Ahora no", color = Color.White)
                    }
                    TextButton(onClick = {
                        challenge?.let { viewModel.accept(it.duel_id) }
                    }) {
                        Text(
                            "¡Acepto!",
                            fontWeight = FontWeight.Bold,
                            color = Mia2fColors.Amber,
                        )
                    }
                }
            }
        }
    }
}

private const val CHECK_MILLIS = 10_000L
private const val BACKGROUND_CHECK_MILLIS = 30_000L
private const val INVITE_NOTIFICATION = 2009
