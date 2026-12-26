package com.example.timer

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class RestTimerState(
    val isRunning: Boolean = false,
    val isRinging: Boolean = false,
    val endTimeEpochMs: Long = 0L,
    val remainingMs: Long = REST_DURATION_MS,
    val finishedTimestampMs: Long = 0L,
) {
    val totalMs: Long get() = REST_DURATION_MS

    val progressFraction: Float
        get() = when {
            isRinging -> 0f
            !isRunning -> 0f
            else -> (remainingMs.toFloat() / REST_DURATION_MS.toFloat()).coerceIn(0f, 1f)
        }

    fun formattedTime(): String {
        val displayMs = if (isRunning) remainingMs else if (isRinging) 0L else REST_DURATION_MS
        val totalSeconds = ((displayMs + 999L) / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
    }

    companion object {
        const val REST_DURATION_MS = 150_000L // 2:30
        const val MAX_RING_DURATION_MS = 60_000L // Máximo 60 s vibrando
    }
}

object RestTimerController {
    private const val PREFS_NAME = "meu_treino_timer_prefs"
    private const val KEY_END_TIME_MS = "end_time_epoch_ms"
    private const val KEY_IS_RUNNING = "is_running"
    private const val KEY_IS_RINGING = "is_ringing"
    private const val KEY_RING_STARTED_MS = "ring_started_ms"
    private const val KEY_LAST_FIRED_END_TIME = "last_fired_end_time"

    private val _state = MutableStateFlow(RestTimerState())
    val state: StateFlow<RestTimerState> = _state.asStateFlow()

    @Volatile
    private var lastFiredEndTimeMs: Long = 0L

    fun restoreFromPrefs(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedRunning = prefs.getBoolean(KEY_IS_RUNNING, false)
        val savedRinging = prefs.getBoolean(KEY_IS_RINGING, false)
        val ringStarted = prefs.getLong(KEY_RING_STARTED_MS, 0L)
        val savedEndTime = prefs.getLong(KEY_END_TIME_MS, 0L)
        lastFiredEndTimeMs = prefs.getLong(KEY_LAST_FIRED_END_TIME, 0L)

        if (savedRinging && ringStarted > 0L && (nowMs - ringStarted) < RestTimerState.MAX_RING_DURATION_MS) {
            _state.value = RestTimerState(
                isRunning = false,
                isRinging = true,
                endTimeEpochMs = 0L,
                remainingMs = 0L,
                finishedTimestampMs = ringStarted,
            )
            return
        } else if (savedRinging) {
            clearPersisted(context)
        }

        if (savedRunning && savedEndTime > nowMs) {
            _state.value = RestTimerState(
                isRunning = true,
                isRinging = false,
                endTimeEpochMs = savedEndTime,
                remainingMs = savedEndTime - nowMs,
            )
        } else if (savedRunning && savedEndTime > 0L) {
            val overdueMs = nowMs - savedEndTime
            if (overdueMs in 0L until RestTimerState.MAX_RING_DURATION_MS) {
                triggerAlarmIfDue(
                    context = context,
                    expectedEndTimeMs = savedEndTime,
                    nowMs = nowMs,
                    notifyService = true,
                )
            } else {
                clearPersisted(context)
                _state.value = RestTimerState()
            }
        } else {
            _state.value = RestTimerState()
        }
    }

    fun start(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
        notifyService: Boolean = true,
    ) {
        val appContext = context.applicationContext
        val endTimeMs = nowMs + RestTimerState.REST_DURATION_MS
        RestTimerAlarmHelper.stopVibration(appContext)
        RestTimerAlarmHelper.cancelFinishedNotification(appContext)
        persistRunning(appContext, endTimeMs)
        _state.value = RestTimerState(
            isRunning = true,
            isRinging = false,
            endTimeEpochMs = endTimeMs,
            remainingMs = RestTimerState.REST_DURATION_MS,
        )
        RestTimerAlarmHelper.scheduleExactAlarm(appContext, endTimeMs)
        if (notifyService) {
            RestTimerService.sendAction(appContext, RestTimerService.ACTION_START, endTimeMs)
        }
    }

    fun restart(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
        notifyService: Boolean = true,
    ) {
        val appContext = context.applicationContext
        RestTimerAlarmHelper.cancelExactAlarm(appContext)
        RestTimerAlarmHelper.stopVibration(appContext)
        start(appContext, nowMs, notifyService = notifyService)
    }

    fun skip(context: Context, notifyService: Boolean = true) {
        val appContext = context.applicationContext
        clearPersisted(appContext)
        RestTimerAlarmHelper.cancelExactAlarm(appContext)
        RestTimerAlarmHelper.cancelFinishedNotification(appContext)
        RestTimerAlarmHelper.stopVibration(appContext)
        _state.value = RestTimerState()
        if (notifyService) {
            RestTimerService.sendAction(appContext, RestTimerService.ACTION_SKIP)
        }
    }

    fun stopAlarm(context: Context, notifyService: Boolean = true) {
        val appContext = context.applicationContext
        clearPersisted(appContext)
        RestTimerAlarmHelper.cancelExactAlarm(appContext)
        RestTimerAlarmHelper.cancelFinishedNotification(appContext)
        RestTimerAlarmHelper.stopVibration(appContext)
        _state.value = RestTimerState()
        if (notifyService) {
            RestTimerService.sendAction(appContext, RestTimerService.ACTION_STOP_ALARM)
        }
    }

    fun syncRemaining(nowMs: Long = System.currentTimeMillis()) {
        val current = _state.value
        if (!current.isRunning || current.endTimeEpochMs <= 0L) return
        val remaining = (current.endTimeEpochMs - nowMs).coerceAtLeast(0L)
        if (remaining != current.remainingMs) {
            _state.value = current.copy(remainingMs = remaining)
        }
    }

    /**
     * Marca o alarme como disparando (evita disparo duplo) e inicia a vibração repetida 1s/1s
     * por até 60 s via RestTimerService / Vibrator com atributo de alarme.
     * Retorna true se este disparo foi aceito (não duplicado).
     */
    fun triggerAlarmIfDue(
        context: Context,
        expectedEndTimeMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        notifyService: Boolean = true,
    ): Boolean {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val persistedFired = prefs.getLong(KEY_LAST_FIRED_END_TIME, 0L)
        if (expectedEndTimeMs > 0L && (expectedEndTimeMs == lastFiredEndTimeMs || expectedEndTimeMs == persistedFired)) {
            return false
        }
        val activeEnd = prefs.getLong(KEY_END_TIME_MS, 0L)
        val activeRunning = prefs.getBoolean(KEY_IS_RUNNING, false)
        if (expectedEndTimeMs > 0L && activeRunning && activeEnd != expectedEndTimeMs) {
            return false
        }

        lastFiredEndTimeMs = if (expectedEndTimeMs > 0L) expectedEndTimeMs else nowMs
        prefs.edit()
            .putBoolean(KEY_IS_RUNNING, false)
            .putLong(KEY_END_TIME_MS, 0L)
            .putBoolean(KEY_IS_RINGING, true)
            .putLong(KEY_RING_STARTED_MS, nowMs)
            .putLong(KEY_LAST_FIRED_END_TIME, lastFiredEndTimeMs)
            .apply()

        RestTimerAlarmHelper.cancelExactAlarm(appContext)
        _state.value = RestTimerState(
            isRunning = false,
            isRinging = true,
            endTimeEpochMs = 0L,
            remainingMs = 0L,
            finishedTimestampMs = nowMs,
        )

        if (notifyService) {
            RestTimerService.sendAction(appContext, RestTimerService.ACTION_RING_ALARM)
        } else {
            RestTimerAlarmHelper.startRepeatingAlarmVibration(appContext)
        }
        return true
    }

    fun getPersistedEndTime(context: Context): Long {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return if (prefs.getBoolean(KEY_IS_RUNNING, false)) prefs.getLong(KEY_END_TIME_MS, 0L) else 0L
    }

    private fun persistRunning(context: Context, endTimeMs: Long) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_IS_RUNNING, true)
            .putLong(KEY_END_TIME_MS, endTimeMs)
            .putBoolean(KEY_IS_RINGING, false)
            .putLong(KEY_RING_STARTED_MS, 0L)
            .apply()
    }

    private fun clearPersisted(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_IS_RUNNING, false)
            .putLong(KEY_END_TIME_MS, 0L)
            .putBoolean(KEY_IS_RINGING, false)
            .putLong(KEY_RING_STARTED_MS, 0L)
            .apply()
    }
}
