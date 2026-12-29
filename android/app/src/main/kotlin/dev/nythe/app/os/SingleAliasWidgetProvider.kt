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
 * Pure-AMOLED Atelier "Single Alias Focus Tile" Home Screen Widget:
 * Pins one specific Mailx alias (chosen in WidgetConfigActivity, or first pinned/active fallback)
 * as a tactile Airlock Keycard with vertical status spine, always-colored `@domain`, live
 * `↗ Fwd · ⊘ Blk` counts + ratio bar, 1-tap `Copy Address`, and safe confirmed `Pause 24h / Resume`.
 */
class SingleAliasWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val state = NytheWidgetStore.readState(context)
        for (appWidgetId in appWidgetIds) {
            appWidgetManager.updateAppWidget(
                appWidgetId,
                buildRemoteViews(context, appWidgetId, state),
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
            buildRemoteViews(context, appWidgetId, state),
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
        if (intent.action == ACTION_COPY_FOCUSED_ALIAS) {
            val appWidgetId = intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID,
            )
            val state = NytheWidgetStore.readState(context)
            if (state.appLockEnabled || !state.isSignedIn) {
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                context.startActivity(openIntent)
                return
            }
            val config = NytheWidgetStore.readConfig(context, appWidgetId)
            val entry = state.resolveFocusAlias(config.focusedAliasId) ?: return
            NytheWidgetStore.copyAliasToClipboard(
                context = context,
                email = entry.email,
                sensitive = config.sensitiveClipboard,
            )
        }
    }

    private fun buildRemoteViews(
        context: Context,
        appWidgetId: Int,
        state: WidgetSurfaceState,
    ): RemoteViews {
        val config = NytheWidgetStore.readConfig(context, appWidgetId)
        val views = RemoteViews(context.packageName, R.layout.widget_single_alias)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val openAppPending = PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_BASE + (appWidgetId and 0x00FF),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val entry = if (state.isSignedIn && !state.appLockEnabled) {
            state.resolveFocusAlias(config.focusedAliasId)
        } else {
            null
        }

        if (state.appLockEnabled || !state.isSignedIn || entry == null) {
            views.setViewVisibility(R.id.widget_focus_state_box, View.VISIBLE)
            views.setViewVisibility(R.id.widget_focus_content, View.GONE)
            when {
                state.appLockEnabled -> {
                    views.setImageViewResource(R.id.widget_focus_state_icon, R.drawable.ic_widget_lock)
                    views.setInt(R.id.widget_focus_state_icon, "setColorFilter", AmoledWidgetPalette.AMBER)
                    views.setTextViewText(R.id.widget_focus_state_title, "Focus Alias Locked")
                    views.setTextViewText(R.id.widget_focus_state_sub, "Tap to unlock Nythe")
                }
                !state.isSignedIn -> {
                    views.setImageViewResource(R.id.widget_focus_state_icon, R.drawable.ic_widget_at)
                    views.setInt(R.id.widget_focus_state_icon, "setColorFilter", AmoledWidgetPalette.SKY)
                    views.setTextViewText(R.id.widget_focus_state_title, "Sign In to Nythe")
                    views.setTextViewText(R.id.widget_focus_state_sub, "Tap to sync your aliases")
                }
                else -> {
                    views.setImageViewResource(R.id.widget_focus_state_icon, R.drawable.ic_widget_at)
                    views.setInt(R.id.widget_focus_state_icon, "setColorFilter", AmoledWidgetPalette.SKY)
                    views.setTextViewText(R.id.widget_focus_state_title, "No Alias Selected")
                    views.setTextViewText(R.id.widget_focus_state_sub, "Create an alias in Nythe to pin it here")
                }
            }
            views.setOnClickPendingIntent(R.id.widget_focus_state_box, openAppPending)
            return views
        }

        views.setViewVisibility(R.id.widget_focus_state_box, View.GONE)
        views.setViewVisibility(R.id.widget_focus_content, View.VISIBLE)

        views.setInt(R.id.widget_focus_spine, "setBackgroundResource", NytheWidgetStore.spineDrawableFor(entry))
        val noteText = entry.noteLine(config.privacyMasked)
        if (noteText != null) {
            views.setViewVisibility(R.id.widget_focus_title, View.VISIBLE)
            views.setTextViewText(R.id.widget_focus_title, noteText)
            views.setTextViewTextSize(R.id.widget_focus_email, android.util.TypedValue.COMPLEX_UNIT_SP, 11.5f)
        } else {
            views.setViewVisibility(R.id.widget_focus_title, View.GONE)
            views.setTextViewTextSize(R.id.widget_focus_email, android.util.TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        views.setTextViewText(
            R.id.widget_focus_email,
            NytheWidgetStore.coloredEmailSpannable(
                email = entry.email,
                maskedEmail = entry.maskedEmail,
                domain = entry.domain,
                masked = config.privacyMasked,
            ),
        )

        when {
            entry.paused -> {
                views.setInt(R.id.widget_focus_status, "setBackgroundResource", R.drawable.bg_widget_badge_amber)
                views.setTextColor(R.id.widget_focus_status, AmoledWidgetPalette.AMBER)
                views.setTextViewText(R.id.widget_focus_status, "Paused")
                views.setTextViewText(R.id.widget_focus_pause, "Resume")
            }
            !entry.enabled -> {
                views.setInt(R.id.widget_focus_status, "setBackgroundResource", R.drawable.bg_widget_badge_muted)
                views.setTextColor(R.id.widget_focus_status, AmoledWidgetPalette.MUTED)
                views.setTextViewText(R.id.widget_focus_status, "Off")
                views.setTextViewText(R.id.widget_focus_pause, "Pause 24h")
            }
            else -> {
                views.setInt(R.id.widget_focus_status, "setBackgroundResource", R.drawable.bg_widget_badge_emerald)
                views.setTextColor(R.id.widget_focus_status, AmoledWidgetPalette.EMERALD)
                views.setTextViewText(R.id.widget_focus_status, "Active")
                views.setTextViewText(R.id.widget_focus_pause, "Pause 24h")
            }
        }

        views.setTextViewText(R.id.widget_focus_fwd, "↗ ${NytheWidgetStore.formatCompactCount(entry.forwards)}")
        views.setTextViewText(R.id.widget_focus_blk, "⊘ ${NytheWidgetStore.formatCompactCount(entry.blocks)}")
        val ratioBmp = NytheWidgetStore.renderRatioBarBitmap(
            context = context,
            forwards = entry.forwards,
            blocks = entry.blocks,
            widthDp = 86,
            heightDp = 6,
        )
        views.setImageViewBitmap(R.id.widget_focus_ratio, ratioBmp)

        val openDetailIntent = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_ALIAS_DETAIL
            putExtra(MainActivity.EXTRA_ALIAS_ID, entry.id)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val openDetailPending = PendingIntent.getActivity(
            context,
            REQUEST_CODE_DETAIL_BASE + (appWidgetId and 0x00FF),
            openDetailIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_focus_identity, openDetailPending)
        views.setOnClickPendingIntent(R.id.widget_focus_telemetry, openDetailPending)

        val configIntent = Intent(context, WidgetConfigActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val configPending = PendingIntent.getActivity(
            context,
            REQUEST_CODE_CONFIG_BASE + (appWidgetId and 0x00FF),
            configIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_focus_config, configPending)

        val copyIntent = Intent(context, SingleAliasWidgetProvider::class.java).apply {
            action = ACTION_COPY_FOCUSED_ALIAS
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        val copyPending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_COPY_BASE + (appWidgetId and 0x00FF),
            copyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_focus_copy, copyPending)

        val pauseIntent = Intent(context, QuickAliasActionActivity::class.java).apply {
            action = QuickAliasActionActivity.ACTION_TOGGLE_PAUSE_ALIAS
            putExtra(QuickAliasActionActivity.EXTRA_ALIAS_ID, entry.id)
            putExtra(QuickAliasActionActivity.EXTRA_ALIAS_EMAIL, entry.email)
            putExtra(QuickAliasActionActivity.EXTRA_ALIAS_MASKED, entry.maskedEmail)
            putExtra(QuickAliasActionActivity.EXTRA_CURRENTLY_PAUSED, entry.paused)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pausePending = PendingIntent.getActivity(
            context,
            REQUEST_CODE_PAUSE_BASE + (appWidgetId and 0x00FF),
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_focus_pause, pausePending)

        return views
    }

    companion object {
        internal const val ACTION_COPY_FOCUSED_ALIAS = "dev.nythe.app.action.FOCUS_WIDGET_COPY"
        private const val REQUEST_CODE_OPEN_BASE = 10000
        private const val REQUEST_CODE_DETAIL_BASE = 10200
        private const val REQUEST_CODE_CONFIG_BASE = 10400
        private const val REQUEST_CODE_COPY_BASE = 10600
        private const val REQUEST_CODE_PAUSE_BASE = 10800
    }
}
