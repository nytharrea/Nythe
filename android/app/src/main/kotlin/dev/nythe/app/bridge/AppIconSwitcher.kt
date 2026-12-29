package dev.nythe.app.bridge

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import dev.nythe.ffi.FfiAppIconChoice

/**
 * Thin Android PackageManager adapter that toggles the enabled launcher `<activity-alias>`
 * when the user selects a home-screen icon in Settings.
 */
object AppIconSwitcher {

    private fun aliasClassName(choice: FfiAppIconChoice): String = when (choice) {
        FfiAppIconChoice.CLASSIC_BLUE_RED -> "dev.nythe.app.LauncherClassicBlueRed"
        FfiAppIconChoice.TURQUOISE -> "dev.nythe.app.LauncherTurquoise"
        FfiAppIconChoice.MONOCHROME -> "dev.nythe.app.LauncherMonochrome"
        FfiAppIconChoice.LIGHT_MINIMAL -> "dev.nythe.app.LauncherLightMinimal"
    }

    fun apply(context: Context, selected: FfiAppIconChoice) {
        val pm = context.packageManager
        val pkg = context.packageName
        var changed = false
        for (choice in FfiAppIconChoice.entries) {
            val component = ComponentName(pkg, aliasClassName(choice))
            val desired = if (choice == selected) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            if (pm.getComponentEnabledSetting(component) != desired) {
                pm.setComponentEnabledSetting(
                    component,
                    desired,
                    PackageManager.DONT_KILL_APP,
                )
                changed = true
            }
        }
        if (changed) {
            NytheShortcuts.register(context, ComponentName(pkg, aliasClassName(selected)))
        }
    }
}
