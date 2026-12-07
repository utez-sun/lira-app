package com.lira.tracker.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.lira.tracker.R
import com.lira.tracker.data.db.AppDatabase
import com.lira.tracker.data.preferences.AppPreferences
import com.lira.tracker.data.repository.ArtistRepository
import com.lira.tracker.data.repository.SyncResult
import com.lira.tracker.widget.LiraWidgetProvider
import java.text.NumberFormat
import java.util.Locale

class DailySyncWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val database = AppDatabase.getInstance(context)
        val preferences = AppPreferences(context)
        val repository = ArtistRepository(
            database.listenerDao(),
            database.artistDao(),
            preferences
        )

        val results = repository.syncAllArtists()
        val anySucceeded = results.any { it.isSuccess }

        if (!anySucceeded) {
            return if (runAttemptCount < 3) Result.retry() else Result.failure()
        }

        LiraWidgetProvider.updateAllWidgets(context)

        val updatedItems = results.mapNotNull { it.getOrNull() }
            .filter { it.isAddedOrUpdated || it.hasNewRelease || it.enteredChart || it.hasNewFeat }

        if (updatedItems.isNotEmpty()) {
            showUpdatedNotification(updatedItems)
        }

        return Result.success()
    }

    private fun showUpdatedNotification(updatedItems: List<SyncResult>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channelId = "lira_daily_sync_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Обновления LIRA",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Уведомления об изменении слушателей, новых релизах и чартах"
            }
            notificationManager.createNotificationChannel(channel)
        }

        updatedItems.forEachIndexed { index, item ->
            if (item.hasNewRelease) {
                val releaseNotif = NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle("🎵 Новый релиз • ${item.artistName}")
                    .setContentText("Вышел релиз «${item.newReleaseTitle}»")
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .build()
                notificationManager.notify(2001 + index, releaseNotif)
            }

            if (item.enteredChart && item.chartPosition > 0) {
                val chartNotif = NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle("🏆 Чарт Яндекс Музыки • ${item.artistName}")
                    .setContentText("Трек вошёл в Топ-100 на #${item.chartPosition} место!")
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .build()
                notificationManager.notify(3001 + index, chartNotif)
            }

            if (item.hasNewFeat) {
                val featNotif = NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle("🤝 Новый фит • ${item.artistName}")
                    .setContentText("Артист появился в новом совместном релизе или сборнике")
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .build()
                notificationManager.notify(4001 + index, featNotif)
            }

            if (item.isAddedOrUpdated) {
                val formattedListeners = NumberFormat.getNumberInstance(Locale.FRANCE).format(item.record.listeners)
                val delta = item.record.delta
                val deltaText = when {
                    delta > 0 -> "+${NumberFormat.getNumberInstance(Locale.FRANCE).format(delta)}"
                    delta < 0 -> "-${NumberFormat.getNumberInstance(Locale.FRANCE).format(kotlin.math.abs(delta))}"
                    else -> "0"
                }

                val notification = NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle("LIRA • ${item.artistName}")
                    .setContentText("Слушателей: $formattedListeners ($deltaText)")
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .build()

                notificationManager.notify(1001 + index, notification)
            }
        }
    }
}
