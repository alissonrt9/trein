package com.example

import android.app.Application
import com.example.data.AppDatabase
import com.example.data.WorkoutRepository
import com.example.timer.RestTimerAlarmHelper
import com.example.timer.RestTimerController

class MeuTreinoApp : Application() {
    lateinit var repository: WorkoutRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = AppDatabase.getInstance(this)
        repository = WorkoutRepository(database.exerciseDao())
        RestTimerAlarmHelper.ensureChannels(this)
        RestTimerController.restoreFromPrefs(this)
    }
}
