package com.lira.tracker

import android.app.Application
import com.lira.tracker.data.db.AppDatabase
import com.lira.tracker.data.preferences.AppPreferences
import com.lira.tracker.data.repository.ArtistRepository
import com.lira.tracker.worker.SyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LiraApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: AppDatabase
        private set

    lateinit var preferences: AppPreferences
        private set

    lateinit var repository: ArtistRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        database = AppDatabase.getInstance(this)
        preferences = AppPreferences(this)
        repository = ArtistRepository(database.listenerDao(), database.artistDao(), preferences)

        appScope.launch {
            repository.ensureDefaultArtistExists()
        }

        // Планируем периодическую проверку каждые 3 часа
        SyncScheduler.schedulePeriodicSync(this)
    }

    companion object {
        lateinit var instance: LiraApplication
            private set
    }
}
