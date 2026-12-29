package dev.nythe.app.os

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import dev.nythe.app.R

/**
 * API 26–30 RemoteViewsService fallback backing the scrollable Airlock Alias Deck ListView.
 * On Android 12+ (API 31+), PinnedAliasesWidgetProvider uses inline RemoteCollectionItems directly.
 */
class PinnedAliasesWidgetService : RemoteViewsService() {

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        return PinnedAliasRemoteViewsFactory(applicationContext, appWidgetId)
    }
}

private class PinnedAliasRemoteViewsFactory(
    private val context: Context,
    private val appWidgetId: Int,
) : RemoteViewsService.RemoteViewsFactory {

    private var entries: List<WidgetAliasEntry> = emptyList()
    private var config: WidgetInstanceConfig = WidgetInstanceConfig()

    override fun onCreate() {
        reload()
    }

    override fun onDataSetChanged() {
        reload()
    }

    private fun reload() {
        val state = NytheWidgetStore.readState(context)
        config = NytheWidgetStore.readConfig(context, appWidgetId)
        entries = state.rowsForMode(config.listMode)
    }

    override fun onDestroy() {
        entries = emptyList()
    }

    override fun getCount(): Int = entries.size

    override fun getViewAt(position: Int): RemoteViews {
        val entry = entries.getOrNull(position)
            ?: return RemoteViews(context.packageName, R.layout.widget_pinned_alias_item)
        return PinnedAliasesWidgetProvider.buildAirlockRowItemView(
            context = context,
            appWidgetId = appWidgetId,
            entry = entry,
            config = config,
        )
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long {
        return entries.getOrNull(position)?.id?.hashCode()?.toLong() ?: position.toLong()
    }

    override fun hasStableIds(): Boolean = true
}
