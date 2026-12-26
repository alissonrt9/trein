package com.example.timer

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class RestTimerService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickJob: Job? = null
    private var ringTimeoutJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                ringTimeoutJob?.cancel()
                val endTimeMs = intent.getLongExtra(
                    RestTimerAlarmHelper.EXTRA_END_TIME_MS,
                    RestTimerController.getPersistedEndTime(this),
                )
                if (endTimeMs > System.currentTimeMillis()) {
                    promoteOngoing(endTimeMs)
                    startTicker(endTimeMs)
                } else {
                    stopForegroundAndSelf()
                }
            }

            ACTION_RESTART -> {
                ringTimeoutJob?.cancel()
                RestTimerController.restart(this, notifyService = false)
                val endTimeMs = RestTimerController.getPersistedEndTime(this)
                if (endTimeMs > System.currentTimeMillis()) {
                    promoteOngoing(endTimeMs)
                    startTicker(endTimeMs)
                }
            }

            ACTION_RING_ALARM -> {
                tickJob?.cancel()
                promoteRinging()
                RestTimerAlarmHelper.startRepeatingAlarmVibration(this)
                startRingTimeout()
            }

            ACTION_SKIP -> {
                tickJob?.cancel()
                ringTimeoutJob?.cancel()
                RestTimerController.skip(this, notifyService = false)
                stopForegroundAndSelf()
            }

            ACTION_STOP_ALARM -> {
                tickJob?.cancel()
                ringTimeoutJob?.cancel()
                RestTimerController.stopAlarm(this, notifyService = false)
                stopForegroundAndSelf()
            }

            else -> {
                val persistedEnd = RestTimerController.getPersistedEndTime(this)
                if (persistedEnd > System.currentTimeMillis()) {
                    promoteOngoing(persistedEnd)
                    startTicker(persistedEnd)
                } else {
                    stopForegroundAndSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun promoteOngoing(endTimeMs: Long) {
        val notification = RestTimerAlarmHelper.buildOngoingNotification(this, endTimeMs)
        startCompatForeground(RestTimerAlarmHelper.NOTIFICATION_ID_ONGOING, notification)
    }

    private fun promoteRinging() {
        RestTimerAlarmHelper.cancelOngoingNotification(this)
        val notification = RestTimerAlarmHelper.buildRingingNotification(this)
        startCompatForeground(RestTimerAlarmHelper.NOTIFICATION_ID_RINGING, notification)
    }

    private fun startCompatForeground(notificationId: Int, notification: android.app.Notification) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    notificationId,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(notificationId, notification)
            }
        }
    }

    private fun startTicker(endTimeMs: Long) {
        tickJob?.cancel()
        tickJob = serviceScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                RestTimerController.syncRemaining(now)
                if (now >= endTimeMs) {
                    val triggered = RestTimerController.triggerAlarmIfDue(
                        context = this@RestTimerService,
                        expectedEndTimeMs = endTimeMs,
                        nowMs = now,
                        notifyService = false,
                    )
                    if (triggered) {
                        promoteRinging()
                        startRingTimeout()
                    }
                    break
                }
                delay(250L)
            }
        }
    }

    private fun startRingTimeout() {
        ringTimeoutJob?.cancel()
        ringTimeoutJob = serviceScope.launch {
            delay(RestTimerState.MAX_RING_DURATION_MS)
            RestTimerController.stopAlarm(this@RestTimerService, notifyService = false)
            stopForegroundAndSelf()
        }
    }

    private fun stopForegroundAndSelf() {
        runCatching {
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
        stopSelf()
    }

    override fun onDestroy() {
        tickJob?.cancel()
        ringTimeoutJob?.cancel()
        RestTimerAlarmHelper.stopVibration(this)
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.timer.ACTION_START"
        const val ACTION_RESTART = "com.example.timer.ACTION_RESTART"
        const val ACTION_RING_ALARM = "com.example.timer.ACTION_RING_ALARM"
        const val ACTION_SKIP = "com.example.timer.ACTION_SKIP"
        const val ACTION_STOP_ALARM = "com.example.timer.ACTION_STOP_ALARM"

        fun sendAction(context: Context, action: String, endTimeMs: Long = 0L): Boolean {
            val intent = Intent(context, RestTimerService::class.java).apply {
                this.action = action
                if (endTimeMs > 0L) {
                    putExtra(RestTimerAlarmHelper.EXTRA_END_TIME_MS, endTimeMs)
                }
            }
            return runCatching {
                if (action == ACTION_START || action == ACTION_RESTART || action == ACTION_RING_ALARM) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startService(intent)
                }
                true
            }.getOrDefault(false)
        }
    }
}
