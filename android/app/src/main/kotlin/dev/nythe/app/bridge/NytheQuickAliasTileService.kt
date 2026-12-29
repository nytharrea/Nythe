package dev.nythe.app.bridge

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import dev.nythe.app.os.QuickAliasActionActivity

/**
 * Android Quick Settings Tile ("New Alias") allowing one-tap instant alias generation & copy
 * from any app. Uses `unlockAndRun` so locked devices require authentication first, and routes
 * through `QuickAliasActionActivity` so Nythe App Lock and vault security remain enforced.
 */
class NytheQuickAliasTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.let { tile ->
            tile.state = Tile.STATE_INACTIVE
            tile.label = "New Alias"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = "Nythe"
            }
            tile.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        unlockAndRun {
            val intent = Intent(this, QuickAliasActionActivity::class.java).apply {
                action = QuickAliasActionActivity.ACTION_INSTANT_GENERATE_COPY
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pending = PendingIntent.getActivity(
                    this,
                    REQUEST_CODE_QS_NEW_ALIAS,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                startActivityAndCollapse(pending)
            } else {
                launchLegacyActivityAndCollapse(intent)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun launchLegacyActivityAndCollapse(intent: Intent) {
        startActivityAndCollapse(intent)
    }

    companion object {
        private const val REQUEST_CODE_QS_NEW_ALIAS = 4001
    }
}
