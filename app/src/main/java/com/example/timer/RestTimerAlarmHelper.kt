package com.example.timer

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

object RestTimerAlarmHelper {
    const val CHANNEL_TIMER_ONGOING = "meu_treino_timer_ongoing_v2"
    // Canal novo, estritamente SEM SOM, alta prioridade na tela bloqueada
    const val CHANNEL_TIMER_ALARM_SILENT = "meu_treino_timer_alarm_silent_v2"
    const val NOTIFICATION_ID_ONGOING = 4101
    const val NOTIFICATION_ID_RINGING = 4103
    const val EXTRA_END_TIME_MS = "extra_end_time_ms"

    private const val REQUEST_ALARM = 5100
    private const val REQUEST_OPEN_APP = 5101
    private const val REQUEST_ACTION_SKIP = 5102
    private const val REQUEST_ACTION_RESTART = 5103
    private const val REQUEST_ACTION_STOP_ALARM = 5104

    // Padrão ligação recebida: 1 s vibrando, 1 s parado, em repetição
    private val CALL_VIBRATION_PATTERN = longArrayOf(0L, 1000L, 1000L)
    private val CALL_VIBRATION_AMPLITUDES = intArrayOf(0, 255, 0)

    @Volatile
    private var activeWakeLock: PowerManager.WakeLock? = null

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val ongoingChannel = NotificationChannel(
            CHANNEL_TIMER_ONGOING,
            context.getString(R.string.notification_channel_timer_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_channel_timer_desc)
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }

        val silentAlarmChannel = NotificationChannel(
            CHANNEL_TIMER_ALARM_SILENT,
            context.getString(R.string.notification_channel_alarm_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_alarm_desc)
            setSound(null, null) // Nenhum som!
            enableVibration(true)
            vibrationPattern = CALL_VIBRATION_PATTERN
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }

        manager.createNotificationChannel(ongoingChannel)
        manager.createNotificationChannel(silentAlarmChannel)
    }

    fun buildOngoingNotification(context: Context, endTimeMs: Long): Notification {
        ensureChannels(context)
        val openIntent = openAppPendingIntent(context)

        val skipIntent = PendingIntent.getService(
            context,
            REQUEST_ACTION_SKIP,
            Intent(context, RestTimerService::class.java).apply {
                action = RestTimerService.ACTION_SKIP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val restartIntent = PendingIntent.getService(
            context,
            REQUEST_ACTION_RESTART,
            Intent(context, RestTimerService::class.java).apply {
                action = RestTimerService.ACTION_RESTART
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(context, CHANNEL_TIMER_ONGOING)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(context.getString(R.string.rest_timer_title) + " • 2:30")
            .setContentText("Descanso em andamento")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSound(null)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openIntent)
            .setWhen(endTimeMs)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .addAction(0, context.getString(R.string.timer_skip), skipIntent)
            .addAction(0, context.getString(R.string.timer_restart), restartIntent)
            .build()
    }

    fun buildRingingNotification(context: Context): Notification {
        ensureChannels(context)
        val openIntent = openAppPendingIntent(context)
        val stopIntent = PendingIntent.getService(
            context,
            REQUEST_ACTION_STOP_ALARM,
            Intent(context, RestTimerService::class.java).apply {
                action = RestTimerService.ACTION_STOP_ALARM
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(context, CHANNEL_TIMER_ALARM_SILENT)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Pausa encerrada!")
            .setContentText("Toque em Parar para encerrar a vibração")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setSound(null)
            .setContentIntent(openIntent)
            .addAction(0, context.getString(R.string.timer_stop), stopIntent)
            .build()
    }

    fun cancelOngoingNotification(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.cancel(NOTIFICATION_ID_ONGOING)
    }

    fun cancelFinishedNotification(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.cancel(NOTIFICATION_ID_RINGING)
        manager.cancel(NOTIFICATION_ID_ONGOING)
    }

    fun postRingingNotificationFallback(context: Context) {
        runCatching {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            manager.cancel(NOTIFICATION_ID_ONGOING)
            manager.notify(NOTIFICATION_ID_RINGING, buildRingingNotification(context))
        }
    }

    fun scheduleExactAlarm(context: Context, endTimeMs: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = alarmPendingIntent(context, endTimeMs)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        endTimeMs,
                        pendingIntent,
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        endTimeMs,
                        pendingIntent,
                    )
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    endTimeMs,
                    pendingIntent,
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                endTimeMs,
                pendingIntent,
            )
        }
    }

    fun cancelExactAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, RestTimerAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_ALARM,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    /**
     * Inicia vibração repetida estilo ligação (1 s vibrando, 1 s parado) com USAGE_ALARM.
     * Mantém wake lock parcial por até 62 s (liberado ao parar).
     */
    fun startRepeatingAlarmVibration(context: Context) {
        val appContext = context.applicationContext
        acquireWakeLock(appContext)

        val vibrator = resolveVibrator(appContext) ?: return
        if (!vibrator.hasVibrator()) return

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val effect = VibrationEffect.createWaveform(CALL_VIBRATION_PATTERN, CALL_VIBRATION_AMPLITUDES, 0)
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_ALARM)
                    .build()
                vibrator.vibrate(effect, attrs)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = VibrationEffect.createWaveform(CALL_VIBRATION_PATTERN, CALL_VIBRATION_AMPLITUDES, 0)
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, attrs)
            } else {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                @Suppress("DEPRECATION")
                vibrator.vibrate(CALL_VIBRATION_PATTERN, 0, attrs)
            }
        }
    }

    fun stopVibration(context: Context) {
        runCatching {
            resolveVibrator(context)?.cancel()
        }
        releaseWakeLock()
    }

    private fun acquireWakeLock(context: Context) {
        runCatching {
            releaseWakeLock()
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val wl = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "MeuTreino:RestTimerRingingWakeLock",
            )
            wl.setReferenceCounted(false)
            wl.acquire(RestTimerState.MAX_RING_DURATION_MS + 2_000L)
            activeWakeLock = wl
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            activeWakeLock?.let { wl ->
                if (wl.isHeld) wl.release()
            }
            activeWakeLock = null
        }
    }

    private fun resolveVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun openAppPendingIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            REQUEST_OPEN_APP,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun alarmPendingIntent(context: Context, endTimeMs: Long): PendingIntent {
        val intent = Intent(context, RestTimerAlarmReceiver::class.java).apply {
            putExtra(EXTRA_END_TIME_MS, endTimeMs)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
