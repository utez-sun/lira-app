package com.lira.tracker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.lira.tracker.R
import com.lira.tracker.data.db.AppDatabase
import com.lira.tracker.data.preferences.AppPreferences
import com.lira.tracker.ui.MainActivity
import com.lira.tracker.worker.DailySyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

class LiraSquareWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateWidgetsAsync(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == LiraWidgetProvider.ACTION_REFRESH_WIDGET) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val immediateWork = OneTimeWorkRequestBuilder<DailySyncWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueue(immediateWork)
        }
    }

    companion object {
        fun updateAllSquareWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, LiraSquareWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                updateWidgetsAsync(context, manager, ids)
            }
        }

        private fun updateWidgetsAsync(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            CoroutineScope(Dispatchers.IO).launch {
                val db = AppDatabase.getInstance(context)
                val prefs = AppPreferences(context)
                val activeId = prefs.artistId
                val artist = db.artistDao().getById(activeId)
                val latestRecord = db.listenerDao().getLatestForArtist(activeId)

                val artistName = artist?.name ?: "Артист $activeId"
                val listenersStr = if (latestRecord != null) {
                    NumberFormat.getNumberInstance(Locale.FRANCE).format(latestRecord.listeners)
                } else {
                    "—"
                }

                val delta = latestRecord?.delta ?: 0L
                val deltaStr = when {
                    delta > 0 -> "+${NumberFormat.getNumberInstance(Locale.FRANCE).format(delta)}"
                    delta < 0 -> "-${NumberFormat.getNumberInstance(Locale.FRANCE).format(kotlin.math.abs(delta))}"
                    else -> "0"
                }
                val deltaColor = when {
                    delta > 0 -> Color.parseColor("#4EBA6F")
                    delta < 0 -> Color.parseColor("#FF5252")
                    else -> Color.parseColor("#A8A8B6")
                }

                val bottomText = if ((artist?.likes ?: 0L) > 0L) {
                    "♥ ${NumberFormat.getNumberInstance(Locale.FRANCE).format(artist!!.likes)}"
                } else {
                    "в месяц"
                }

                val openAppIntent = Intent(context, MainActivity::class.java)
                val openAppPending = PendingIntent.getActivity(
                    context,
                    0,
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val refreshIntent = Intent(context, LiraSquareWidgetProvider::class.java).apply {
                    action = LiraWidgetProvider.ACTION_REFRESH_WIDGET
                }
                val refreshPending = PendingIntent.getBroadcast(
                    context,
                    2,
                    refreshIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                for (widgetId in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.widget_lira_2x2).apply {
                        setTextViewText(R.id.widget2_artist_name, artistName)
                        setTextViewText(R.id.widget2_listeners, listenersStr)
                        setTextViewText(R.id.widget2_delta, deltaStr)
                        setTextColor(R.id.widget2_delta, deltaColor)
                        setTextViewText(R.id.widget2_likes, bottomText)

                        setOnClickPendingIntent(R.id.widget2_root, openAppPending)
                        setOnClickPendingIntent(R.id.widget2_refresh_btn, refreshPending)
                    }
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            }
        }
    }
}
