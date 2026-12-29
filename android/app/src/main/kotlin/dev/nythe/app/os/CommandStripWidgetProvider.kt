package dev.nythe.app.os

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import dev.nythe.app.MainActivity
import dev.nythe.app.R

/**
 * Pure-AMOLED Atelier "Minimal Command Strip" Home Screen Widget (4x1):
 * Razor-thin connected Boxvi pill dock placing Nythe's 4 core actions above the launcher dock:
 * `[ ⚡ Instant | ✎ Custom | ∗ Wildcard | 🔍 Search ]`.
 * Exposes zero alias data on the home screen and works cleanly with App Lock.
 */
class CommandStripWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (appWidgetId in appWidgetIds) {
            appWidgetManager.updateAppWidget(appWidgetId, buildRemoteViews(context, appWidgetId))
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        appWidgetManager.updateAppWidget(appWidgetId, buildRemoteViews(context, appWidgetId))
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        for (id in appWidgetIds) {
            NytheWidgetStore.deleteConfig(context, id)
        }
    }

    private fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_command_strip)

        val instantIntent = Intent(context, QuickAliasActionActivity::class.java).apply {
            action = QuickAliasActionActivity.ACTION_INSTANT_GENERATE_COPY
            putExtra(QuickAliasActionActivity.EXTRA_SENSITIVE_CLIPBOARD, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val instantPending = PendingIntent.getActivity(
            context,
            REQUEST_CODE_INSTANT_BASE + (appWidgetId and 0x00FF),
            instantIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        fun mainActionPending(actionName: String, codeBase: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = actionName
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            return PendingIntent.getActivity(
                context,
                codeBase + (appWidgetId and 0x00FF),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        views.setOnClickPendingIntent(R.id.widget_strip_instant, instantPending)
        views.setOnClickPendingIntent(
            R.id.widget_strip_custom,
            mainActionPending(MainActivity.ACTION_QUICK_CUSTOM_ALIAS, REQUEST_CODE_CUSTOM_BASE),
        )
        views.setOnClickPendingIntent(
            R.id.widget_strip_wildcard,
            mainActionPending(MainActivity.ACTION_QUICK_WILDCARD_ALIAS, REQUEST_CODE_WILDCARD_BASE),
        )
        views.setOnClickPendingIntent(
            R.id.widget_strip_search,
            mainActionPending(MainActivity.ACTION_QUICK_SEARCH, REQUEST_CODE_SEARCH_BASE),
        )

        return views
    }

    companion object {
        private const val REQUEST_CODE_INSTANT_BASE = 11000
        private const val REQUEST_CODE_CUSTOM_BASE = 11200
        private const val REQUEST_CODE_WILDCARD_BASE = 11400
        private const val REQUEST_CODE_SEARCH_BASE = 11600
    }
}
