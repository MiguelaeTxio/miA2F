package com.miguelaetxio.mia2f.ui.streak

import android.Manifest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.miguelaetxio.mia2f.data.streak.StreakCalculator
import com.miguelaetxio.mia2f.data.streak.StreakEvent
import com.miguelaetxio.mia2f.data.streak.StreakReminder
import com.miguelaetxio.mia2f.data.streak.StreakRepository
import com.miguelaetxio.mia2f.data.streak.StreakStatus
import com.miguelaetxio.mia2f.data.streak.StreakStore
import com.miguelaetxio.mia2f.ui.music.LocalSoundEffects
import com.miguelaetxio.mia2f.ui.theme.FitText
import com.miguelaetxio.mia2f.ui.theme.GlassButtonBox
import com.miguelaetxio.mia2f.ui.theme.GlassPanel
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject

/**
 * Streak for the screens (S8, H16).
 * ---
 * La racha para las pantallas (S8, H16).
 */
@HiltViewModel
class StreakViewModel @Inject constructor(
    repository: StreakRepository,
    private val store: StreakStore,
) : ViewModel() {
    val status: StateFlow<StreakStatus> = repository.status
    val events: SharedFlow<StreakEvent> = repository.events

    /**
     * Asks once for notifications, the first time Home shows up with
     * the reminder on.
     * ---
     * Pide una vez las notificaciones, la primera vez que sale el Inicio
     * con el aviso activado.
     */
    fun shouldAskNotifications(): Boolean =
        store.reminderOn.value && !store.notificationAsked

    fun markNotificationsAsked() {
        store.notificationAsked = true
    }
}

/**
 * Returns a function that asks for the notification permission when
 * it is missing (Android 13+); elsewhere it does nothing.
 * ---
 * Devuelve una función que pide el permiso de notificaciones si falta
 * (Android 13+); en el resto no hace nada.
 */
@Composable
fun rememberNotificationRequest(): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !StreakReminder.canNotify(context)
        ) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/**
 * Flame and shields at the top of Home: lit when today is done, grey
 * with «Hoy aún no» otherwise.
 * ---
 * Llama y comodines arriba en el Inicio: encendida si hoy está hecho,
 * en gris con «Hoy aún no» si no.
 */
@Composable
fun StreakChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StreakViewModel = hiltViewModel(),
) {
    val status by viewModel.status.collectAsState()
    val askNotifications = rememberNotificationRequest()
    LaunchedEffect(Unit) {
        if (viewModel.shouldAskNotifications()) {
            viewModel.markNotificationsAsked()
            askNotifications()
        }
    }
    GlassButtonBox(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        accent = if (status.activeToday) Mia2fColors.Amber else Color.White,
        corner = 26.dp,
        strength = if (status.activeToday) 1f else 0.6f,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "🔥 ${status.current}  🛡️ ${status.shields}",
                fontSize = 16.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
                color = if (status.activeToday) Mia2fColors.Text else
                    Mia2fColors.TextSoft,
            )
            if (!status.activeToday) {
                Text(
                    "Hoy aún no",
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    color = Mia2fColors.TextSoft,
                )
            }
        }
    }
}

/**
 * Banner over every screen when the day's flame lights or a shield is
 * earned, with a gold flash like the level up of the games.
 * ---
 * Aviso sobre todas las pantallas cuando se enciende la llama del día
 * o se gana un comodín, con un destello dorado como la subida de nivel
 * de los juegos.
 */
@Composable
fun StreakBanner(viewModel: StreakViewModel = hiltViewModel()) {
    var shown by remember { mutableStateOf<StreakEvent?>(null) }
    val effectsOn = LocalSoundEffects.current
    LaunchedEffect(effectsOn) {
        viewModel.events.collect { event ->
            shown = event
            if (effectsOn) chime()
            delay(BANNER_MILLIS)
            shown = null
            delay(BANNER_GAP_MILLIS)
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedVisibility(
            visible = shown != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
        ) {
            val event = shown
            // Placa opaca (S8): el cristal ámbar transparente se mezclaba
            // con el título de la pantalla y no se leía.
            // ---
            // Opaque plaque (S8): the transparent amber glass mixed with
            // the screen title and could not be read.
            val shape = RoundedCornerShape(22.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(16.dp, shape)
                    .background(Mia2fColors.Night, shape)
                    .border(2.dp, Mia2fColors.Amber, shape)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                FitText(
                    "${event?.icon.orEmpty()} ${event?.text.orEmpty()}",
                    maxFontSize = 20.sp,
                    minFontSize = 13.sp,
                    maxLines = 2,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        }
    }
}

/**
 * Month calendar of «Mi progreso»: 🔥 days with activity, 🛡️ days
 * saved by a shield.
 * ---
 * Calendario del mes de «Mi progreso»: 🔥 días con actividad, 🛡️ días
 * salvados por un comodín.
 */
@Composable
fun StreakCalendar(
    modifier: Modifier = Modifier,
    viewModel: StreakViewModel = hiltViewModel(),
) {
    val status by viewModel.status.collectAsState()
    val today = LocalDate.now()
    val month = YearMonth.from(today)
    val locale = Locale.forLanguageTag("es-ES")
    GlassPanel(modifier = modifier.fillMaxWidth(), accent = Mia2fColors.Amber) {
        Text(
            "🔥 Racha: ${status.current} " +
                (if (status.current == 1) "día" else "días") +
                " · mejor: ${status.best} · 🛡️ ${status.shields}/" +
                "${StreakCalculator.MAX_SHIELDS}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
                .replaceFirstChar { it.uppercase() } + " ${month.year}",
            style = MaterialTheme.typography.bodySmall,
            color = Mia2fColors.TextSoft,
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            DayOfWeek.entries.forEach { dow ->
                Text(
                    dow.getDisplayName(TextStyle.NARROW, locale).uppercase(),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 11.sp,
                    color = Mia2fColors.TextSoft,
                )
            }
        }
        val offset = month.atDay(1).dayOfWeek.value - 1
        val cells = List(offset) { null } +
            (1..month.lengthOfMonth()).map { month.atDay(it) }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            cells.chunked(7).forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    (week + List(7 - week.size) { null }).forEach { day ->
                        DayCell(day, status, today, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: LocalDate?,
    status: StreakStatus,
    today: LocalDate,
    modifier: Modifier,
) {
    val active = day != null && day in status.activeDays
    val shielded = day != null && day in status.shieldDays
    val color = when {
        active -> Mia2fColors.Amber.copy(alpha = 0.45f)
        shielded -> Mia2fColors.Cyan.copy(alpha = 0.35f)
        else -> Color.Transparent
    }
    Box(
        modifier = modifier
            .aspectRatio(1.8f)
            .clip(RoundedCornerShape(6.dp))
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        if (day != null) {
            Text(
                when {
                    active -> "🔥"
                    shielded -> "🛡️"
                    else -> day.dayOfMonth.toString()
                },
                fontSize = if (active || shielded) 12.sp else 11.sp,
                fontWeight = if (day == today) FontWeight.Bold else
                    FontWeight.Normal,
                color = if (day.isAfter(today)) Mia2fColors.TextSoft
                    .copy(alpha = 0.5f) else Mia2fColors.Text,
            )
        }
    }
}

/**
 * Short chime of the banner (only with sounds on, Settings → Sound).
 * ---
 * Campanilla corta del aviso (solo con sonidos, Ajustes → Sonido).
 */
private suspend fun chime() {
    val tones = runCatching {
        ToneGenerator(AudioManager.STREAM_MUSIC, CHIME_VOLUME)
    }.getOrNull() ?: return
    tones.startTone(ToneGenerator.TONE_PROP_ACK, CHIME_MILLIS)
    delay(CHIME_MILLIS + 100L)
    tones.release()
}

private const val CHIME_VOLUME = 80
private const val CHIME_MILLIS = 400
private const val BANNER_MILLIS = 3_000L
private const val BANNER_GAP_MILLIS = 300L
