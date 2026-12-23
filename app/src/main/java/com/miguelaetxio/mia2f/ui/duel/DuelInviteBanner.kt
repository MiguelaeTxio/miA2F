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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.miguelaetxio.mia2f.ui.theme.GlassPanel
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
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                viewModel.checkIncoming()
                delay(CHECK_MILLIS)
            }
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
            GlassPanel(
                modifier = Modifier.fillMaxWidth(),
                accent = Mia2fColors.Amber,
            ) {
                Text(
                    "⚔️ ${challenge?.from.orEmpty()} te reta a un duelo",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = viewModel::decline) {
                        Text("Ahora no")
                    }
                    TextButton(onClick = {
                        challenge?.let { viewModel.accept(it.duel_id) }
                    }) {
                        Text("¡Acepto!", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private const val CHECK_MILLIS = 10_000L
