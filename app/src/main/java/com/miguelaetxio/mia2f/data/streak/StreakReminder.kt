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
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Evening reminder of the streak (S8, H16): at 8 pm, if today has no
 * activity yet and there is a streak to keep, a notification says so.
 * One single job, always set for the next 8 pm.
 * ---
 * Aviso de la racha por la tarde (S8, H16): a las 20 h, si hoy aún no
 * hay actividad y hay una racha que mantener, una notificación lo
 * dice. Un único trabajo, siempre puesto para las próximas 20 h.
 */
object StreakReminder {

    private const val WORK_NAME = "streak_reminder"
    private const val CHANNEL_ID = "streak"
    private const val NOTIFICATION_ID = 2008
    private val REMINDER_TIME: LocalTime = LocalTime.of(20, 0)

    /**
     * Sets the job for the next 8 pm (app start and after each run).
     * ---
     * Pone el trabajo para las próximas 20 h (al arrancar la app y tras
     * cada aviso).
     */
    fun schedule(context: Context) {
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(REMINDER_TIME)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delay = Duration.between(now, next).toMillis()
        val request = OneTimeWorkRequestBuilder<StreakReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_NAME,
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

    internal fun notify(context: Context, status: StreakStatus) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Racha",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = "Aviso de las 20 h si no has practicado" }
        )
        val days = if (status.current == 1) "1 día" else
            "${status.current} días"
        val text = if (status.shields > 0) {
            "Hoy aún no has practicado. Si no lo haces, se gastará un " +
                "comodín 🛡️."
        } else {
            "Hoy aún no has practicado: tu racha de $days se pierde a " +
                "medianoche."
        }
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_streak)
            .setContentTitle("🔥 Racha de $days")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(NOTIFICATION_ID, notification)
        }
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface StreakReminderEntryPoint {
    fun studySessionDao(): StudySessionDao
    fun streakRepository(): StreakRepository
    fun streakStore(): StreakStore
}

/**
 * The 8 pm run: checks the streak, notifies if needed and sets the
 * next one.
 * ---
 * La ejecución de las 20 h: mira la racha, avisa si hace falta y pone
 * la siguiente.
 */
class StreakReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val entry = EntryPointAccessors.fromApplication(
            applicationContext,
            StreakReminderEntryPoint::class.java,
        )
        runCatching {
            val status = entry.streakRepository()
                .currentStatus(entry.studySessionDao().endTimes())
            val send = entry.streakStore().reminderOn.value &&
                StreakReminder.canNotify(applicationContext) &&
                !status.activeToday && status.current > 0
            AppLog.log(
                LogArea.APP,
                "Aviso de racha: racha ${status.current}, hoy " +
                    "${if (status.activeToday) "hecho" else "sin hacer"}, " +
                    if (send) "se avisa" else "no se avisa",
            )
            if (send) StreakReminder.notify(applicationContext, status)
        }
        StreakReminder.schedule(applicationContext)
        return Result.success()
    }
}
