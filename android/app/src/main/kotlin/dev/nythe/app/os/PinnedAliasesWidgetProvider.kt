package dev.nythe.app.os

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import dev.nythe.app.MainActivity
import dev.nythe.app.R

/**
 * Pure-AMOLED Atelier "Airlock Alias Deck" Home Screen Widget (retains component class name
 * `PinnedAliasesWidgetProvider` for seamless in-place upgrades of already placed widgets):
 * - Header with list title (`Pinned / Recent / All`), pill count badge, 1-tap Privacy Mask eye,
 *   Tune config button, and `+ New` active ink pill.
 * - Scrollable Airlock Keycard mini-rows featuring vertical emerald/amber/muted status spines,
 *   always-colored `@domain`, live `↗ Fwd ⊘ Blk` counts, and 1-tap `Copy` pill button.
 * - Uses Android 12+ inline RemoteCollectionItems with API 26–30 RemoteViewsService fallback.
 */
class PinnedAliasesWidgetProvider : AppWidgetProvider() {

    @Suppress("DEPRECATION")
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val widgetState = NytheWidgetStore.readState(context)
        for (appWidgetId in appWidgetIds) {
            val views = buildRemoteViews(context, appWidgetId, widgetState)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetIds, R.id.widget_alias_list)
        }
    }

    @Suppress("DEPRECATION")
    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val widgetState = NytheWidgetStore.readState(context)
        val views = buildRemoteViews(context, appWidgetId, widgetState)
        appWidgetManager.updateAppWidget(appWidgetId, views)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            appWidgetManager.notifyAppWidgetViewDataChanged(intArrayOf(appWidgetId), R.id.widget_alias_list)
        }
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
            ACTION_COPY_WIDGET_ALIAS -> {
                val appWidgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID,
                )
                handleCopyAlias(context, appWidgetId, intent.getStringExtra(EXTRA_ALIAS_EMAIL))
            }
            ACTION_TOGGLE_PRIVACY -> {
                val appWidgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID,
                )
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    NytheWidgetStore.togglePrivacyMask(context, appWidgetId)
                    refreshSingleWidget(context, appWidgetId)
                }
            }
            ACTION_WIDGET_ROW_ACTION -> {
                val appWidgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID,
                )
                val op = intent.getStringExtra(EXTRA_WIDGET_OP)
                if (op == OP_OPEN_DETAIL) {
                    val aliasId = intent.getStringExtra(EXTRA_ALIAS_ID)?.trim().orEmpty()
                    val openIntent = Intent(context, MainActivity::class.java).apply {
                        if (aliasId.isNotEmpty()) {
                            action = MainActivity.ACTION_OPEN_ALIAS_DETAIL
                            putExtra(MainActivity.EXTRA_ALIAS_ID, aliasId)
                        }
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                    context.startActivity(openIntent)
                } else {
                    handleCopyAlias(context, appWidgetId, intent.getStringExtra(EXTRA_ALIAS_EMAIL))
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun refreshSingleWidget(context: Context, appWidgetId: Int) {
        val manager = AppWidgetManager.getInstance(context)
        val state = NytheWidgetStore.readState(context)
        manager.updateAppWidget(appWidgetId, buildRemoteViews(context, appWidgetId, state))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            manager.notifyAppWidgetViewDataChanged(intArrayOf(appWidgetId), R.id.widget_alias_list)
        }
    }

    private fun handleCopyAlias(context: Context, appWidgetId: Int, rawEmail: String?) {
        val widgetState = NytheWidgetStore.readState(context)
        if (widgetState.appLockEnabled || !widgetState.isSignedIn) {
            return
        }
        val email = rawEmail?.trim().orEmpty()
        if (email.isNotEmpty() && widgetState.rows.any { it.email == email }) {
            val config = NytheWidgetStore.readConfig(context, appWidgetId)
            NytheWidgetStore.copyAliasToClipboard(
                context = context,
                email = email,
                sensitive = config.sensitiveClipboard,
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun buildRemoteViews(
        context: Context,
        appWidgetId: Int,
        state: WidgetSurfaceState,
    ): RemoteViews {
        val config = NytheWidgetStore.readConfig(context, appWidgetId)
        val views = RemoteViews(context.packageName, R.layout.widget_pinned_aliases)
        val filteredRows = state.rowsForMode(config.listMode)

        views.setTextViewText(R.id.widget_header_title, config.listMode.title)
        if (state.appLockEnabled || !state.isSignedIn) {
            views.setViewVisibility(R.id.widget_header_count, View.GONE)
        } else {
            views.setViewVisibility(R.id.widget_header_count, View.VISIBLE)
            views.setTextViewText(R.id.widget_header_count, filteredRows.size.toString())
        }

        val eyeRes = if (config.privacyMasked) R.drawable.ic_widget_eye_off else R.drawable.ic_widget_eye
        views.setImageViewResource(R.id.widget_btn_privacy, eyeRes)
        views.setInt(
            R.id.widget_btn_privacy,
            "setColorFilter",
            if (config.privacyMasked) AmoledWidgetPalette.AMBER else AmoledWidgetPalette.TEXT_SECONDARY,
        )

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val openAppPending = PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_APP + (appWidgetId and 0x00FF),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_header_brand, openAppPending)
        views.setOnClickPendingIntent(R.id.widget_state_box, openAppPending)

        val privacyIntent = Intent(context, PinnedAliasesWidgetProvider::class.java).apply {
            action = ACTION_TOGGLE_PRIVACY
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        val privacyPending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_PRIVACY_BASE + (appWidgetId and 0x00FF),
            privacyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_btn_privacy, privacyPending)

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
        views.setOnClickPendingIntent(R.id.widget_btn_config, configPending)

        val quickAddIntent = Intent(context, QuickAliasActionActivity::class.java).apply {
            action = QuickAliasActionActivity.ACTION_INSTANT_GENERATE_COPY
            putExtra(QuickAliasActionActivity.EXTRA_SENSITIVE_CLIPBOARD, config.sensitiveClipboard)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val quickAddPending = PendingIntent.getActivity(
            context,
            REQUEST_CODE_QUICK_ADD + (appWidgetId and 0x00FF),
            quickAddIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_btn_add, quickAddPending)

        when {
            state.appLockEnabled -> {
                views.setViewVisibility(R.id.widget_state_box, View.VISIBLE)
                views.setViewVisibility(R.id.widget_alias_list, View.GONE)
                views.setImageViewResource(R.id.widget_state_icon, R.drawable.ic_widget_lock)
                views.setInt(R.id.widget_state_icon, "setColorFilter", AmoledWidgetPalette.AMBER)
                views.setTextViewText(R.id.widget_state_title, "Locked · Unlock Nythe")
                views.setTextViewText(R.id.widget_state_subtitle, "App Lock hides aliases on the home screen")
            }
            !state.isSignedIn || filteredRows.isEmpty() -> {
                views.setViewVisibility(R.id.widget_state_box, View.VISIBLE)
                views.setViewVisibility(R.id.widget_alias_list, View.GONE)
                views.setImageViewResource(R.id.widget_state_icon, R.drawable.ic_widget_at)
                views.setInt(R.id.widget_state_icon, "setColorFilter", AmoledWidgetPalette.SKY)
                views.setTextViewText(
                    R.id.widget_state_title,
                    if (state.isSignedIn) "No ${config.listMode.title}" else "Sign In to Nythe",
                )
                views.setTextViewText(
                    R.id.widget_state_subtitle,
                    if (state.isSignedIn) config.listMode.emptyHint else "Tap to open Nythe and sync your aliases",
                )
            }
            else -> {
                views.setViewVisibility(R.id.widget_state_box, View.GONE)
                views.setViewVisibility(R.id.widget_alias_list, View.VISIBLE)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val builder = RemoteViews.RemoteCollectionItems.Builder()
                        .setHasStableIds(true)
                        .setViewTypeCount(1)
                    filteredRows.forEachIndexed { idx, entry ->
                        val itemView = buildAirlockRowItemView(
                            context = context,
                            appWidgetId = appWidgetId,
                            entry = entry,
                            config = config,
                        )
                        val stableId = entry.id.hashCode().toLong().takeIf { it != 0L } ?: (idx + 1L)
                        builder.addItem(stableId, itemView)
                    }
                    views.setRemoteAdapter(R.id.widget_alias_list, builder.build())
                } else {
                    val serviceIntent = Intent(context, PinnedAliasesWidgetService::class.java).apply {
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
                    }
                    views.setRemoteAdapter(R.id.widget_alias_list, serviceIntent)
                }

                val rowTemplateIntent = Intent(context, PinnedAliasesWidgetProvider::class.java).apply {
                    action = ACTION_WIDGET_ROW_ACTION
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                }
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val rowTemplatePending = PendingIntent.getBroadcast(
                    context,
                    REQUEST_CODE_ROW_TEMPLATE + (appWidgetId and 0x00FF),
                    rowTemplateIntent,
                    flags,
                )
                views.setPendingIntentTemplate(R.id.widget_alias_list, rowTemplatePending)
            }
        }

        return views
    }

    companion object {
        internal const val ACTION_COPY_WIDGET_ALIAS = "dev.nythe.app.action.COPY_WIDGET_ALIAS"
        internal const val ACTION_TOGGLE_PRIVACY = "dev.nythe.app.action.LIST_WIDGET_TOGGLE_PRIVACY"
        internal const val ACTION_WIDGET_ROW_ACTION = "dev.nythe.app.action.WIDGET_ROW_ACTION"
        internal const val EXTRA_WIDGET_OP = "dev.nythe.app.extra.WIDGET_OP"
        internal const val EXTRA_ALIAS_EMAIL = "dev.nythe.app.extra.ALIAS_EMAIL"
        internal const val EXTRA_ALIAS_ID = "dev.nythe.app.extra.ALIAS_ID"
        internal const val OP_COPY = "copy"
        internal const val OP_OPEN_DETAIL = "open_detail"
        private const val REQUEST_CODE_OPEN_APP = 6000
        private const val REQUEST_CODE_QUICK_ADD = 6300
        private const val REQUEST_CODE_PRIVACY_BASE = 6600
        private const val REQUEST_CODE_CONFIG_BASE = 6900
        private const val REQUEST_CODE_ROW_TEMPLATE = 7200

        internal fun buildAirlockRowItemView(
            context: Context,
            appWidgetId: Int,
            entry: WidgetAliasEntry,
            config: WidgetInstanceConfig,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_pinned_alias_item)
            views.setInt(R.id.widget_item_spine, "setBackgroundResource", NytheWidgetStore.spineDrawableFor(entry))
            val coloredEmail = NytheWidgetStore.coloredEmailSpannable(
                email = entry.email,
                maskedEmail = entry.maskedEmail,
                domain = entry.domain,
                masked = config.privacyMasked,
            )
            val noteText = entry.noteLine(config.privacyMasked)
            if (noteText != null) {
                views.setTextViewText(R.id.widget_item_primary, noteText)
                views.setViewVisibility(R.id.widget_item_secondary, View.VISIBLE)
                views.setTextViewText(R.id.widget_item_secondary, coloredEmail)
            } else {
                views.setTextViewText(R.id.widget_item_primary, coloredEmail)
                views.setViewVisibility(R.id.widget_item_secondary, View.GONE)
            }
            views.setTextViewText(
                R.id.widget_item_traffic,
                NytheWidgetStore.trafficSpannable(entry.forwards, entry.blocks),
            )

            val copyFillIn = Intent().apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                putExtra(EXTRA_WIDGET_OP, OP_COPY)
                putExtra(EXTRA_ALIAS_EMAIL, entry.email)
            }

            if (config.tapMode == WidgetTapMode.DETAIL_AND_COPY) {
                views.setViewVisibility(R.id.widget_item_copy, View.VISIBLE)
                val openDetailFillIn = Intent().apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    putExtra(EXTRA_WIDGET_OP, OP_OPEN_DETAIL)
                    putExtra(EXTRA_ALIAS_ID, entry.id)
                }
                views.setOnClickFillInIntent(R.id.widget_item_root, openDetailFillIn)
                views.setOnClickFillInIntent(R.id.widget_item_copy, copyFillIn)
            } else {
                views.setViewVisibility(R.id.widget_item_copy, View.GONE)
                views.setOnClickFillInIntent(R.id.widget_item_root, copyFillIn)
            }
            return views
        }
    }
}
