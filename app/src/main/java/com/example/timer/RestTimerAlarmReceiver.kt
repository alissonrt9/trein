package com.example.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class RestTimerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val expectedEndTimeMs = intent.getLongExtra(RestTimerAlarmHelper.EXTRA_END_TIME_MS, 0L)
        val shouldRing = RestTimerController.triggerAlarmIfDue(
            context = context,
            expectedEndTimeMs = expectedEndTimeMs,
            notifyService = false,
        )
        if (!shouldRing) return

        val startedService = RestTimerService.sendAction(context, RestTimerService.ACTION_RING_ALARM)
        if (!startedService) {
            RestTimerAlarmHelper.postRingingNotificationFallback(context)
        }
    }
}
