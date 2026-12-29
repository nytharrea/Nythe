package dev.nythe.app.os

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import dev.nythe.app.MainActivity
import dev.nythe.app.R

/**
 * Pure-AMOLED Atelier "Shield Pulse Telemetry" Home Screen Widget:
 * - 2x2: Compact Shield tile with emerald `Fwd` & amber `Blocked` recessed wells, live Canvas
 *   ratio bar, tappable `7D` / `90D` window pill, alias count / plan expiry, and `+ New`.
 * - 4x2: Full Shield Pulse dashboard with `↗ Fwd · ⊘ Blk · ↩ Sent/Rep`, clean delivery ratio bar,
 *   and a crisp Canvas-rendered 7-day stacked pill sparkline.
 */
class ShieldPulseWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val state = NytheWidgetStore.readState(context)
        for (appWidgetId in appWidgetIds) {
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            appWidgetManager.updateAppWidget(
                appWidgetId,
                buildRemoteViews(context, appWidgetId, state, options),
            )
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val state = NytheWidgetStore.readState(context)
        appWidgetManager.updateAppWidget(
            appWidgetId,
            buildRemoteViews(context, appWidgetId, state, newOptions),
        )
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        for (id in appWidgetIds) {
            NytheWidgetStore.deleteConfig(context, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE_PERIOD) {
            val appWidgetId = intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID,
            )
            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                NytheWidgetStore.toggleStatsPeriod(context, appWidgetId)
                val manager = AppWidgetManager.getInstance(context)
                val state = NytheWidgetStore.readState(context)
                val options = manager.getAppWidgetOptions(appWidgetId)
                manager.updateAppWidget(appWidgetId, buildRemoteViews(context, appWidgetId, state, options))
            }
        }
    }

    private fun buildRemoteViews(
        context: Context,
        appWidgetId: Int,
        state: WidgetSurfaceState,
        options: Bundle?,
    ): RemoteViews {
        val config = NytheWidgetStore.readConfig(context, appWidgetId)
        val views = RemoteViews(context.packageName, R.layout.widget_shield_pulse)

        val openStatsIntent = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_QUICK_STATS
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val openStatsPending = PendingIntent.getActivity(
            context,
            REQUEST_CODE_STATS_BASE + (appWidgetId and 0x00FF),
            openStatsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        if (state.appLockEnabled || !state.isSignedIn) {
            views.setViewVisibility(R.id.widget_shield_state_box, View.VISIBLE)
            views.setViewVisibility(R.id.widget_shield_mode_2x2, View.GONE)
            views.setViewVisibility(R.id.widget_shield_mode_4x2, View.GONE)
            if (state.appLockEnabled) {
                views.setImageViewResource(R.id.widget_shield_state_icon, R.drawable.ic_widget_lock)
                views.setInt(R.id.widget_shield_state_icon, "setColorFilter", AmoledWidgetPalette.AMBER)
                views.setTextViewText(R.id.widget_shield_state_title, "Shield Locked")
                views.setTextViewText(R.id.widget_shield_state_sub, "Unlock Nythe to view telemetry")
            } else {
                views.setImageViewResource(R.id.widget_shield_state_icon, R.drawable.ic_widget_at)
                views.setInt(R.id.widget_shield_state_icon, "setColorFilter", AmoledWidgetPalette.SKY)
                views.setTextViewText(R.id.widget_shield_state_title, "Sign In to Nythe")
                views.setTextViewText(R.id.widget_shield_state_sub, "Tap to sync Mailx Shield stats")
            }
            views.setOnClickPendingIntent(R.id.widget_shield_state_box, openStatsPending)
            return views
        }

        views.setViewVisibility(R.id.widget_shield_state_box, View.GONE)

        val minWidthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250) ?: 250
        val isWide = minWidthDp >= 225

        val tel = state.telemetry
        val fwd = if (config.statsPeriod90d) tel.total90dForwards else tel.total7dForwards
        val blk = if (config.statsPeriod90d) tel.total90dBlocks else tel.total7dBlocks
        val sent = if (config.statsPeriod90d) tel.total90dSentReplied else tel.total7dSentReplied
        val periodLabel = if (config.statsPeriod90d) "90D" else "7D"

        val togglePeriodIntent = Intent(context, ShieldPulseWidgetProvider::class.java).apply {
            action = ACTION_TOGGLE_PERIOD
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        val togglePeriodPending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_PERIOD_BASE + (appWidgetId and 0x00FF),
            togglePeriodIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val instantNewIntent = Intent(context, QuickAliasActionActivity::class.java).apply {
            action = QuickAliasActionActivity.ACTION_INSTANT_GENERATE_COPY
            putExtra(QuickAliasActionActivity.EXTRA_SENSITIVE_CLIPBOARD, config.sensitiveClipboard)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val instantNewPending = PendingIntent.getActivity(
            context,
            REQUEST_CODE_NEW_BASE + (appWidgetId and 0x00FF),
            instantNewIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        if (isWide) {
            views.setViewVisibility(R.id.widget_shield_mode_2x2, View.GONE)
            views.setViewVisibility(R.id.widget_shield_mode_4x2, View.VISIBLE)

            views.setTextViewText(R.id.widget_shield_4x2_meta, "· ${tel.activeCount} active")
            views.setTextViewText(R.id.widget_shield_4x2_period, periodLabel)
            views.setTextViewText(R.id.widget_shield_4x2_fwd, "↗ ${NytheWidgetStore.formatCompactCount(fwd)}")
            views.setTextViewText(R.id.widget_shield_4x2_blk, "⊘ ${NytheWidgetStore.formatCompactCount(blk)}")
            views.setTextViewText(R.id.widget_shield_4x2_sent, "↩ ${NytheWidgetStore.formatCompactCount(sent)}")

            val ratioBmp = NytheWidgetStore.renderRatioBarBitmap(
                context = context,
                forwards = fwd,
                blocks = blk,
                widthDp = 170,
                heightDp = 6,
            )
            views.setImageViewBitmap(R.id.widget_shield_4x2_ratio, ratioBmp)

            val sparkBmp = NytheWidgetStore.renderSparkline7dBitmap(
                context = context,
                buckets = tel.daily7d,
                widthDp = 114,
                heightDp = 64,
            )
            views.setImageViewBitmap(R.id.widget_shield_4x2_sparkline, sparkBmp)

            val footer = buildString {
                if (tel.planLabel.isNotBlank()) {
                    append(tel.planLabel)
                    if (tel.daysRemaining >= 0L) {
                        append(" · ${tel.daysRemaining}d left")
                    }
                } else {
                    append("${tel.totalAliases} aliases · ${tel.rulesCount} rules")
                }
            }
            views.setTextViewText(R.id.widget_shield_4x2_sub, footer)

            views.setOnClickPendingIntent(R.id.widget_shield_4x2_period, togglePeriodPending)
            views.setOnClickPendingIntent(R.id.widget_shield_4x2_left, openStatsPending)
            views.setOnClickPendingIntent(R.id.widget_shield_4x2_chart_well, openStatsPending)
        } else {
            views.setViewVisibility(R.id.widget_shield_mode_2x2, View.VISIBLE)
            views.setViewVisibility(R.id.widget_shield_mode_4x2, View.GONE)

            views.setTextViewText(R.id.widget_shield_2x2_period, periodLabel)
            views.setTextViewText(R.id.widget_shield_2x2_fwd, NytheWidgetStore.formatCompactCount(fwd))
            views.setTextViewText(R.id.widget_shield_2x2_blk, NytheWidgetStore.formatCompactCount(blk))

            val ratioBmp = NytheWidgetStore.renderRatioBarBitmap(
                context = context,
                forwards = fwd,
                blocks = blk,
                widthDp = 150,
                heightDp = 6,
            )
            views.setImageViewBitmap(R.id.widget_shield_2x2_ratio, ratioBmp)

            val footerText = if (tel.daysRemaining in 0L..30L) {
                "${tel.daysRemaining}d left"
            } else {
                "${tel.totalAliases} aliases"
            }
            views.setTextViewText(R.id.widget_shield_2x2_footer, footerText)

            views.setOnClickPendingIntent(R.id.widget_shield_2x2_period, togglePeriodPending)
            views.setOnClickPendingIntent(R.id.widget_shield_2x2_header, openStatsPending)
            views.setOnClickPendingIntent(R.id.widget_shield_2x2_metrics, openStatsPending)
            views.setOnClickPendingIntent(R.id.widget_shield_2x2_new, instantNewPending)
        }

        return views
    }

    companion object {
        internal const val ACTION_TOGGLE_PERIOD = "dev.nythe.app.action.SHIELD_WIDGET_TOGGLE_PERIOD"
        private const val REQUEST_CODE_STATS_BASE = 9000
        private const val REQUEST_CODE_PERIOD_BASE = 9300
        private const val REQUEST_CODE_NEW_BASE = 9600
    }
}
