package com.lira.tracker.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object SyncScheduler {

    private const val LEGACY_ONE_TIME_WORK = "lira_daily_sync_work"
    private const val PERIODIC_WORK_NAME = "lira_periodic_sync_work"

    fun schedulePeriodicSync(context: Context) {
        val workManager = WorkManager.getInstance(context)

        // Отменяем старую разовую задачу из версии 1.0, если она была запланирована
        workManager.cancelUniqueWork(LEGACY_ONE_TIME_WORK)

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        // Периодическая проверка каждые 3 часа (не сбрасывается при каждом открытии приложения)
        val periodicRequest = PeriodicWorkRequestBuilder<DailySyncWorker>(3, TimeUnit.HOURS)
            .setConstraints(constraints)
            .addTag("lira_sync")
            .build()

        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            periodicRequest
        )
    }
}
