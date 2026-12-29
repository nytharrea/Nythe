package dev.nythe.app.bridge

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import dev.nythe.app.MainActivity
import dev.nythe.app.R

/**
 * Registers 4 dynamic launcher long-press shortcuts ("New Random Alias", "Custom Alias",
 * "Search Aliases", and "Mail Stats") using Android's framework ShortcutManager
 * (API 25+, zero extra dependencies or permissions).
 */
object NytheShortcuts {

    private const val ID_NEW_ALIAS = "nythe_new_alias"
    private const val ID_CUSTOM_ALIAS = "nythe_custom_alias"
    private const val ID_SEARCH_ALIASES = "nythe_search_aliases"
    private const val ID_MAIL_STATS = "nythe_mail_stats"

    fun register(context: Context, activityComponent: ComponentName? = null) {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return

        fun buildShortcut(
            id: String,
            shortLabel: String,
            longLabel: String,
            iconRes: Int,
            actionName: String,
        ): ShortcutInfo {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = actionName
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            val builder = ShortcutInfo.Builder(context, id)
                .setShortLabel(shortLabel)
                .setLongLabel(longLabel)
                .setIcon(Icon.createWithResource(context, iconRes))
                .setIntent(intent)
            if (activityComponent != null) {
                builder.setActivity(activityComponent)
            }
            return builder.build()
        }

        val shortcuts = listOf(
            buildShortcut(
                id = ID_NEW_ALIAS,
                shortLabel = "New Alias",
                longLabel = "Create a new Mailx alias",
                iconRes = R.drawable.ic_qs_new_alias,
                actionName = MainActivity.ACTION_QUICK_NEW_ALIAS,
            ),
            buildShortcut(
                id = ID_CUSTOM_ALIAS,
                shortLabel = "Custom Alias",
                longLabel = "Create a custom-domain alias",
                iconRes = R.drawable.ic_qs_new_alias,
                actionName = MainActivity.ACTION_QUICK_CUSTOM_ALIAS,
            ),
            buildShortcut(
                id = ID_SEARCH_ALIASES,
                shortLabel = "Search Aliases",
                longLabel = "Search cached Mailx aliases",
                iconRes = R.drawable.ic_nythe_brand,
                actionName = MainActivity.ACTION_QUICK_SEARCH,
            ),
            buildShortcut(
                id = ID_MAIL_STATS,
                shortLabel = "Mail Stats",
                longLabel = "Inspect 7-day & 90-day traffic",
                iconRes = R.drawable.ic_nythe_brand,
                actionName = MainActivity.ACTION_QUICK_STATS,
            ),
        )

        try {
            manager.dynamicShortcuts = shortcuts
        } catch (_: Exception) {
            // Ignore on restricted managed profiles where dynamic shortcuts are unavailable
        }
    }
}
