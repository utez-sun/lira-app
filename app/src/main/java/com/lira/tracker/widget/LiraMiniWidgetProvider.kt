package com.lira.tracker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.lira.tracker.R
import com.lira.tracker.data.db.AppDatabase
import com.lira.tracker.data.preferences.AppPreferences
import com.lira.tracker.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

class LiraMiniWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateWidgetsAsync(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateAll1x1Widgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, LiraMiniWidgetProvider::class.java)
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
                val latestRecord = db.listenerDao().getLatestForArtist(activeId)

                val listenersStr = if (latestRecord != null) {
                    val v = latestRecord.listeners
                    when {
                        v >= 1_000_000 -> String.format(Locale.US, "%.1fM", v / 1_000_000.0).replace(".0M", "M")
                        v >= 10_000 -> String.format(Locale.US, "%.1fk", v / 1_000.0).replace(".0k", "k")
                        else -> NumberFormat.getNumberInstance(Locale.FRANCE).format(v)
                    }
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

                val openAppIntent = Intent(context, MainActivity::class.java)
                val openAppPending = PendingIntent.getActivity(
                    context,
                    0,
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                for (widgetId in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.widget_lira_1x1).apply {
                        setTextViewText(R.id.widget11_listeners, listenersStr)
                        setTextViewText(R.id.widget11_delta, deltaStr)
                        setTextColor(R.id.widget11_delta, deltaColor)

                        setOnClickPendingIntent(R.id.widget11_root, openAppPending)
                    }
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            }
        }
    }
}
