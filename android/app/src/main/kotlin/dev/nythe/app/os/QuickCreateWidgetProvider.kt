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
 * Pure-AMOLED Atelier "Airlock Quick Forge" Home Screen Widget (retains component class name
 * `QuickCreateWidgetProvider` for seamless in-place upgrades of already placed widgets):
 * - 2x1 / 3x1: Connected Boxvi `[ ⚡ Quick | Copy ]` pill bar
 * - 4x1: Compact Forge Bar showing `Nythe Forge · N active` + `[ ⚡ Quick | Custom | 🔍 ]`
 * - 4x2 / 2x2+: Forged Alias Readout with recessed colored `@domain` 1-tap Copy bar, Privacy Mask
 *   eye toggle, and connected `[ ⚡ New + Copy | Custom | Wildcard ]` strip.
 */
class QuickCreateWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val state = NytheWidgetStore.readState(context)
        for (appWidgetId in appWidgetIds) {
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val views = buildRemoteViews(context, appWidgetId, state, options)
            appWidgetManager.updateAppWidget(appWidgetId, views)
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
        val views = buildRemoteViews(context, appWidgetId, state, newOptions)
        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        for (id in appWidgetIds) {
            NytheWidgetStore.deleteConfig(context, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_COPY_LATEST -> {
                val appWidgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID,
                )
                val state = NytheWidgetStore.readState(context)
                if (state.appLockEnabled || !state.isSignedIn) {
                    openMainApp(context)
                    return
                }
                val latest = state.latestAlias
                if (latest != null) {
                    val config = NytheWidgetStore.readConfig(context, appWidgetId)
                    NytheWidgetStore.copyAliasToClipboard(
                        context = context,
                        email = latest.email,
                        sensitive = config.sensitiveClipboard,
                    )
                } else {
                    launchInstantGenerate(context, appWidgetId)
                }
            }
            ACTION_TOGGLE_PRIVACY -> {
                val appWidgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID,
                )
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    NytheWidgetStore.togglePrivacyMask(context, appWidgetId)
                    val manager = AppWidgetManager.getInstance(context)
                    val state = NytheWidgetStore.readState(context)
                    val options = manager.getAppWidgetOptions(appWidgetId)
                    manager.updateAppWidget(appWidgetId, buildRemoteViews(context, appWidgetId, state, options))
                }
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
        val views = RemoteViews(context.packageName, R.layout.widget_quick_create)

        val minWidthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250) ?: 250
        val minHeightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 56) ?: 56

        val mode = when {
            minHeightDp >= 105 && minWidthDp >= 160 -> ForgeMode.EXPANDED_4X2
            minWidthDp >= 210 -> ForgeMode.BAR_4X1
            else -> ForgeMode.COMPACT_2X1
        }

        views.setViewVisibility(R.id.widget_forge_mode_compact, if (mode == ForgeMode.COMPACT_2X1) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.widget_forge_mode_4x1, if (mode == ForgeMode.BAR_4X1) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.widget_forge_mode_4x2, if (mode == ForgeMode.EXPANDED_4X2) View.VISIBLE else View.GONE)

        val instantPending = buildInstantGeneratePending(context, appWidgetId, config.sensitiveClipboard)
        val copyLatestPending = buildCopyLatestPending(context, appWidgetId)
        val customPending = buildMainActionPending(context, appWidgetId, MainActivity.ACTION_QUICK_CUSTOM_ALIAS, REQUEST_CODE_CUSTOM_BASE)
        val wildcardPending = buildMainActionPending(context, appWidgetId, MainActivity.ACTION_QUICK_WILDCARD_ALIAS, REQUEST_CODE_WILDCARD_BASE)
        val searchPending = buildMainActionPending(context, appWidgetId, MainActivity.ACTION_QUICK_SEARCH, REQUEST_CODE_SEARCH_BASE)
        val openAppPending = buildMainActionPending(context, appWidgetId, null, REQUEST_CODE_OPEN_BASE)

        val latest = if (state.isSignedIn && !state.appLockEnabled) state.latestAlias else null

        when (mode) {
            ForgeMode.COMPACT_2X1 -> {
                views.setOnClickPendingIntent(R.id.widget_forge_compact_new, instantPending)
                views.setOnClickPendingIntent(R.id.widget_forge_compact_copy, copyLatestPending)
            }
            ForgeMode.BAR_4X1 -> {
                val (dotColor, subText) = when {
                    state.appLockEnabled -> AmoledWidgetPalette.AMBER to "Locked"
                    !state.isSignedIn -> AmoledWidgetPalette.MUTED to "Sign in"
                    else -> AmoledWidgetPalette.EMERALD to "${state.telemetry.activeCount} active"
                }
                views.setInt(R.id.widget_forge_4x1_dot, "setColorFilter", dotColor)
                views.setTextViewText(R.id.widget_forge_4x1_sub, subText)

                views.setOnClickPendingIntent(R.id.widget_forge_4x1_brand, openAppPending)
                views.setOnClickPendingIntent(R.id.widget_forge_4x1_quick, instantPending)
                views.setOnClickPendingIntent(R.id.widget_forge_4x1_custom, customPending)
                views.setOnClickPendingIntent(R.id.widget_forge_4x1_search, searchPending)
            }
            ForgeMode.EXPANDED_4X2 -> {
                val eyeRes = if (config.privacyMasked) R.drawable.ic_widget_eye_off else R.drawable.ic_widget_eye
                views.setImageViewResource(R.id.widget_forge_4x2_privacy, eyeRes)
                views.setInt(
                    R.id.widget_forge_4x2_privacy,
                    "setColorFilter",
                    if (config.privacyMasked) AmoledWidgetPalette.AMBER else AmoledWidgetPalette.TEXT_SECONDARY,
                )

                val shortFormat = state.telemetry.defaultFormatLabel
                views.setTextViewText(R.id.widget_forge_4x2_format, shortFormat)

                when {
                    state.appLockEnabled -> {
                        views.setInt(R.id.widget_forge_4x2_dot, "setColorFilter", AmoledWidgetPalette.AMBER)
                        views.setTextViewText(R.id.widget_forge_4x2_kicker, "VAULT LOCKED")
                        views.setTextViewText(R.id.widget_forge_4x2_email, "Tap to unlock Nythe")
                        views.setViewVisibility(R.id.widget_forge_4x2_copy_badge, View.GONE)
                        views.setOnClickPendingIntent(R.id.widget_forge_4x2_copy_bar, openAppPending)
                    }
                    !state.isSignedIn -> {
                        views.setInt(R.id.widget_forge_4x2_dot, "setColorFilter", AmoledWidgetPalette.MUTED)
                        views.setTextViewText(R.id.widget_forge_4x2_kicker, "NOT SIGNED IN")
                        views.setTextViewText(R.id.widget_forge_4x2_email, "Tap to sign in to Mailx")
                        views.setViewVisibility(R.id.widget_forge_4x2_copy_badge, View.GONE)
                        views.setOnClickPendingIntent(R.id.widget_forge_4x2_copy_bar, openAppPending)
                    }
                    latest == null -> {
                        views.setInt(R.id.widget_forge_4x2_dot, "setColorFilter", AmoledWidgetPalette.SKY)
                        views.setTextViewText(R.id.widget_forge_4x2_kicker, "READY TO FORGE")
                        views.setTextViewText(R.id.widget_forge_4x2_email, "Tap New + Copy below")
                        views.setViewVisibility(R.id.widget_forge_4x2_copy_badge, View.GONE)
                        views.setOnClickPendingIntent(R.id.widget_forge_4x2_copy_bar, instantPending)
                    }
                    else -> {
                        views.setInt(R.id.widget_forge_4x2_dot, "setColorFilter", NytheWidgetStore.statusDotColor(latest))
                        views.setTextViewText(R.id.widget_forge_4x2_kicker, "LAST FORGED ALIAS")
                        views.setTextViewText(
                            R.id.widget_forge_4x2_email,
                            NytheWidgetStore.coloredEmailSpannable(
                                email = latest.email,
                                maskedEmail = latest.maskedEmail,
                                domain = latest.domain,
                                masked = config.privacyMasked,
                            ),
                        )
                        views.setViewVisibility(R.id.widget_forge_4x2_copy_badge, View.VISIBLE)
                        views.setOnClickPendingIntent(R.id.widget_forge_4x2_copy_bar, copyLatestPending)
                    }
                }

                views.setOnClickPendingIntent(R.id.widget_forge_4x2_header, openAppPending)
                views.setOnClickPendingIntent(
                    R.id.widget_forge_4x2_privacy,
                    buildPrivacyTogglePending(context, appWidgetId),
                )
                views.setOnClickPendingIntent(
                    R.id.widget_forge_4x2_config,
                    buildConfigPending(context, appWidgetId),
                )
                views.setOnClickPendingIntent(R.id.widget_forge_4x2_new, instantPending)
                views.setOnClickPendingIntent(R.id.widget_forge_4x2_custom, customPending)
                views.setOnClickPendingIntent(R.id.widget_forge_4x2_wildcard, wildcardPending)
            }
        }

        return views
    }

    private fun buildInstantGeneratePending(
        context: Context,
        appWidgetId: Int,
        sensitiveClipboard: Boolean,
    ): PendingIntent {
        val intent = Intent(context, QuickAliasActionActivity::class.java).apply {
            action = QuickAliasActionActivity.ACTION_INSTANT_GENERATE_COPY
            putExtra(QuickAliasActionActivity.EXTRA_SENSITIVE_CLIPBOARD, sensitiveClipboard)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_CODE_NEW_BASE + (appWidgetId and 0x00FF),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildCopyLatestPending(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, QuickCreateWidgetProvider::class.java).apply {
            action = ACTION_COPY_LATEST
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_COPY_BASE + (appWidgetId and 0x00FF),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildPrivacyTogglePending(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, QuickCreateWidgetProvider::class.java).apply {
            action = ACTION_TOGGLE_PRIVACY
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_PRIVACY_BASE + (appWidgetId and 0x00FF),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildConfigPending(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, WidgetConfigActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_CODE_CONFIG_BASE + (appWidgetId and 0x00FF),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildMainActionPending(
        context: Context,
        appWidgetId: Int,
        actionName: String?,
        requestCodeBase: Int,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            if (actionName != null) {
                action = actionName
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        return PendingIntent.getActivity(
            context,
            requestCodeBase + (appWidgetId and 0x00FF),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openMainApp(context: Context) {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        context.startActivity(intent)
    }

    private fun launchInstantGenerate(context: Context, appWidgetId: Int) {
        val config = NytheWidgetStore.readConfig(context, appWidgetId)
        val intent = Intent(context, QuickAliasActionActivity::class.java).apply {
            action = QuickAliasActionActivity.ACTION_INSTANT_GENERATE_COPY
            putExtra(QuickAliasActionActivity.EXTRA_SENSITIVE_CLIPBOARD, config.sensitiveClipboard)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        context.startActivity(intent)
    }

    private enum class ForgeMode {
        COMPACT_2X1,
        BAR_4X1,
        EXPANDED_4X2,
    }

    companion object {
        internal const val ACTION_COPY_LATEST = "dev.nythe.app.action.QUICK_WIDGET_COPY_LATEST"
        internal const val ACTION_TOGGLE_PRIVACY = "dev.nythe.app.action.QUICK_WIDGET_TOGGLE_PRIVACY"
        private const val REQUEST_CODE_NEW_BASE = 5100
        private const val REQUEST_CODE_COPY_BASE = 5200
        private const val REQUEST_CODE_PRIVACY_BASE = 5300
        private const val REQUEST_CODE_CONFIG_BASE = 5400
        private const val REQUEST_CODE_OPEN_BASE = 5500
        private const val REQUEST_CODE_CUSTOM_BASE = 5600
        private const val REQUEST_CODE_WILDCARD_BASE = 5700
        private const val REQUEST_CODE_SEARCH_BASE = 5800
    }
}
