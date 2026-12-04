package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.DeviceSecurityInspector

class ShieldPulseWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidgetView(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        when (intent.action) {
            ACTION_RUN_SCAN -> {
                val posture = DeviceSecurityInspector.inspect(context)
                prefs.edit()
                    .putInt(KEY_LAST_SCORE, posture.scanScore)
                    .putInt(KEY_LAST_MAX, posture.maxScore)
                    .putString(
                        KEY_STATUS_LINE,
                        "Scanned ${posture.scannedAtLabel} • Cache ${DeviceSecurityInspector.formatByteSize(posture.appCacheBytes)}"
                    )
                    .apply()
                refreshAllWidgets(context)
            }

            ACTION_CLEAR_CACHE -> {
                val freed = DeviceSecurityInspector.clearAppCache(context)
                val posture = DeviceSecurityInspector.inspect(context)
                prefs.edit()
                    .putInt(KEY_LAST_SCORE, posture.scanScore)
                    .putInt(KEY_LAST_MAX, posture.maxScore)
                    .putString(
                        KEY_STATUS_LINE,
                        "Cleared ${DeviceSecurityInspector.formatByteSize(freed)} app cache • Tap Storage for OS"
                    )
                    .apply()
                refreshAllWidgets(context)
            }
        }
    }

    companion object {
        const val ACTION_RUN_SCAN = "com.example.widget.ACTION_RUN_SCAN"
        const val ACTION_CLEAR_CACHE = "com.example.widget.ACTION_CLEAR_CACHE"
        private const val PREFS_NAME = "shieldpulse_widget_prefs"
        private const val KEY_LAST_SCORE = "last_scan_score"
        private const val KEY_LAST_MAX = "last_scan_max"
        private const val KEY_STATUS_LINE = "last_status_line"

        fun refreshAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, ShieldPulseWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            for (id in ids) {
                updateWidgetView(context, manager, id)
            }
        }

        private fun updateWidgetView(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val posture = DeviceSecurityInspector.inspect(context)
            val score = prefs.getInt(KEY_LAST_SCORE, posture.scanScore)
            val max = prefs.getInt(KEY_LAST_MAX, posture.maxScore)
            val subtext = prefs.getString(
                KEY_STATUS_LINE,
                "App cache: ${DeviceSecurityInspector.formatByteSize(posture.appCacheBytes)} • Ready"
            ) ?: "Ready"

            val views = RemoteViews(context.packageName, R.layout.widget_shield_pulse)
            views.setTextViewText(R.id.widget_score_text, "Posture: $score/$max Checks Safe")
            views.setTextViewText(R.id.widget_status_subtext, subtext)

            val scanIntent = Intent(context, ShieldPulseWidgetProvider::class.java).apply {
                action = ACTION_RUN_SCAN
            }
            val scanPending = PendingIntent.getBroadcast(
                context,
                101,
                scanIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_scan, scanPending)

            val cacheIntent = Intent(context, ShieldPulseWidgetProvider::class.java).apply {
                action = ACTION_CLEAR_CACHE
            }
            val cachePending = PendingIntent.getBroadcast(
                context,
                102,
                cacheIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_cache, cachePending)

            val storageIntent = DeviceSecurityInspector.buildStorageIntent(context)
            val storagePending = PendingIntent.getActivity(
                context,
                103,
                storageIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_open_storage, storagePending)

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPending = PendingIntent.getActivity(
                context,
                104,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppPending)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
