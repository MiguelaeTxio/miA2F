package com.miguelaetxio.mia2f.data.streak

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.miguelaetxio.mia2f.MainActivity
import com.miguelaetxio.mia2f.R
import com.miguelaetxio.mia2f.data.log.AppLog
import com.miguelaetxio.mia2f.data.log.LogArea
import com.miguelaetxio.mia2f.data.study.StudySessionDao
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * The three moments of the day for the streak (S8, H16), each one job
 * always set for its next time:
 * - EVENING (8 pm): today has no activity yet and there is a streak.
 * - LAST_CALL (10:30 pm): the same, last chance.
 * - MORNING (9 am): what happened last night: a shield spent or the
 *   streak lost.
 * ---
 * Los tres momentos del día de la racha (S8, H16), cada uno un trabajo
 * siempre puesto para su próxima hora:
 * - EVENING (20 h): hoy aún no hay actividad y hay racha.
 * - LAST_CALL (22:30): lo mismo, última oportunidad.
 * - MORNING (9 h): lo que pasó anoche: un comodín gastado o la racha
 *   perdida.
 */
object StreakReminder {

    enum class Moment(val time: LocalTime) {
        EVENING(LocalTime.of(20, 0)),
        LAST_CALL(LocalTime.of(22, 30)),
        MORNING(LocalTime.of(9, 0)),
    }

    internal const val KEY_MOMENT = "moment"
    private const val OLD_WORK_NAME = "streak_reminder"
    const val CHANNEL_STREAK = "streak"
    const val CHANNEL_DUELS = "duels"

    // Extra del aviso, el mismo nombre que el dato «kind» de los push:
    // al tocar un push de Firebase llega igual a MainActivity.
    // ---
    // Notice extra, same name as the «kind» data of the pushes: tapping
    // a Firebase push brings it to MainActivity the same way.
    const val EXTRA_KIND = "kind"
    private const val NOTIFICATION_STREAK = 2008

    /**
     * Sets the three jobs (app start); each sets itself again after
     * running.
     * ---
     * Pone los tres trabajos (al arrancar la app); cada uno se vuelve a
     * poner tras ejecutarse.
     */
    fun schedule(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(OLD_WORK_NAME)
        Moment.entries.forEach { schedule(context, it) }
    }

    internal fun schedule(context: Context, moment: Moment) {
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(moment.time)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val request = OneTimeWorkRequestBuilder<StreakReminderWorker>()
            .setInitialDelay(
                Duration.between(now, next).toMillis(),
                TimeUnit.MILLISECONDS,
            )
            .setInputData(workDataOf(KEY_MOMENT to moment.name))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "streak_${moment.name.lowercase()}",
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

    /**
     * Creates the «Racha» and «Duelos» channels; at app start too, so
     * push notices shown by the system already find «Duelos».
     * ---
     * Crea los canales «Racha» y «Duelos»; también al arrancar la app,
     * para que los avisos push que muestra el sistema ya encuentren
     * «Duelos».
     */
    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_STREAK,
                "Racha",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Recordatorios de la tarde, comodines " +
                    "gastados y racha perdida"
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_DUELS,
                "Duelos",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Rival encontrado, tu turno y resultado"
            }
        )
    }

    /**
     * Posts a notification that opens the app.
     * ---
     * Publica una notificación que abre la app.
     */
    fun post(
        context: Context,
        channel: String,
        id: Int,
        title: String,
        text: String,
    ) {
        if (!canNotify(context)) return
        ensureChannels(context)
        val open = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
                // Un aviso de duelo abre Duelos (S8).
                // ---
                // A duel notice opens Duels (S8).
                .putExtra(
                    EXTRA_KIND,
                    if (channel == CHANNEL_DUELS) "duel" else "streak",
                ),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_streak)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
        }
    }

    private fun days(count: Int) = if (count == 1) "1 día" else "$count días"

    /**
     * What a moment says, or null if it has nothing to say.
     * ---
     * Lo que dice un momento, o null si no tiene nada que decir.
     */
    internal fun message(
        moment: Moment,
        status: StreakStatus,
        lastStreak: Int,
    ): Pair<String, String>? {
        val yesterday = LocalDate.now().minusDays(1)
        return when (moment) {
            // Recordatorio diario (S8): sin racha también avisa, para
            // empezar una.
            // ---
            // Daily reminder (S8): without a streak it also notifies,
            // to start one.
            Moment.EVENING -> when {
                status.activeToday -> null
                status.current == 0 ->
                    "🔥 Empieza una racha" to
                        "Hoy aún no has practicado. Una partida basta " +
                        "para empezar una racha."
                else -> "🔥 Racha de ${days(status.current)}" to
                    if (status.shields > 0) {
                        "Hoy aún no has practicado. Si no lo haces, se " +
                            "gastará un comodín 🛡️."
                    } else {
                        "Hoy aún no has practicado: tu racha se pierde a " +
                            "medianoche."
                    }
            }
            Moment.LAST_CALL ->
                if (!status.activeToday && status.current > 0) {
                    "⏰ Última oportunidad" to
                        "Quedan menos de dos horas para salvar tu racha " +
                        "de ${days(status.current)}. Una partida basta."
                } else {
                    null
                }
            Moment.MORNING -> when {
                yesterday in status.shieldDays ->
                    "🛡️ Comodín gastado" to
                        "Ayer no practicaste y un comodín salvó tu racha " +
                        "de ${days(status.current)}. Te quedan " +
                        "${status.shields}."
                lastStreak > 0 && status.current == 0 ->
                    "💔 Racha perdida" to
                        "Ayer no practicaste y se perdió tu racha de " +
                        "${days(lastStreak)}. Hoy puedes empezar otra."
                else -> null
            }
        }
    }

    internal fun streakId() = NOTIFICATION_STREAK
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface StreakReminderEntryPoint {
    fun studySessionDao(): StudySessionDao
    fun streakRepository(): StreakRepository
    fun streakStore(): StreakStore
}

/**
 * One moment of the day: checks the streak, notifies if needed and
 * sets the next one.
 * ---
 * Un momento del día: mira la racha, avisa si hace falta y pone el
 * siguiente.
 */
class StreakReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val moment = runCatching {
            StreakReminder.Moment.valueOf(
                inputData.getString(StreakReminder.KEY_MOMENT).orEmpty()
            )
        }.getOrDefault(StreakReminder.Moment.EVENING)
        val entry = EntryPointAccessors.fromApplication(
            applicationContext,
            StreakReminderEntryPoint::class.java,
        )
        runCatching {
            val store = entry.streakStore()
            val status = entry.streakRepository()
                .currentStatus(entry.studySessionDao().endTimes())
            val message = StreakReminder.message(
                moment, status, store.lastStreak,
            )
            val send = store.reminderOn.value && message != null &&
                !store.serverReminders
            AppLog.log(
                LogArea.APP,
                "Aviso de racha ($moment): racha ${status.current}, " +
                    when {
                        send -> "se avisa"
                        store.serverReminders -> "lo avisa el servidor"
                        else -> "no se avisa"
                    },
            )
            if (send && message != null) {
                StreakReminder.post(
                    applicationContext,
                    StreakReminder.CHANNEL_STREAK,
                    StreakReminder.streakId(),
                    message.first,
                    message.second,
                )
            }
            // Lo que había de racha anoche, para saber mañana si se
            // perdió.
            // ---
            // The streak there was tonight, to know tomorrow if it was
            // lost.
            if (moment != StreakReminder.Moment.MORNING) {
                store.lastStreak = status.current
            } else if (status.current == 0) {
                store.lastStreak = 0
            }
        }
        StreakReminder.schedule(applicationContext, moment)
        return Result.success()
    }
}
