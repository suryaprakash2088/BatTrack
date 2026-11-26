package com.example

import android.app.Application
import android.util.Log
import androidx.work.Configuration
import com.example.data.local.BatTrackDatabase
import com.example.data.preferences.AppPreferences
import com.example.data.repository.BatTrackRepository
import com.example.data.sync.SyncScheduler
import com.example.engine.ScoringEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BatTrackApplication : Application(), Configuration.Provider {

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(Log.INFO)
            .build()

    val database: BatTrackDatabase by lazy { BatTrackDatabase.getInstance(this) }
    val preferences: AppPreferences by lazy { AppPreferences(this) }
    val scoringEngine: ScoringEngine by lazy { ScoringEngine() }
    val syncScheduler: SyncScheduler by lazy { SyncScheduler(this) }
    val repository: BatTrackRepository by lazy {
        BatTrackRepository(database, scoringEngine) {
            syncScheduler.enqueueImmediateSync()
        }
    }
    val eventSourcedRepository: com.example.data.repository.EventSourcedMatchRepository by lazy {
        repository.eventSourced
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        syncScheduler.schedulePeriodicSync()
        appScope.launch {
            repository.ensureSeeded()
        }
    }
}
