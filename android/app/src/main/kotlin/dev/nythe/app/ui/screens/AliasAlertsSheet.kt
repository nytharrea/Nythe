package dev.nythe.app.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nythe.app.os.AliasActivityScheduler
import dev.nythe.app.ui.components.NytheButtonGroupOption
import dev.nythe.app.ui.components.NytheConnectedButtonGroup
import dev.nythe.app.ui.components.NytheMotion
import dev.nythe.app.ui.components.NytheSectionHeader
import dev.nythe.app.ui.components.NytheSheetHeader
import dev.nythe.app.ui.components.NytheSwitch
import dev.nythe.app.ui.components.nytheAtelierSurface
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheReducedMotion
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.app.ui.theme.buildColoredEmailString
import dev.nythe.ffi.FfiAlertPrefs
import dev.nythe.ffi.FfiAppSnapshot
import dev.nythe.ffi.FfiCommand

private enum class AlertPreviewStage {
    ACTIVITY,
    BOUNCE,
    EXPIRY,
}

/**
 * Approved Concept A (`Live Notification Stage` — Section 13):
 * - Live Lock-Screen Notification Preview Card (`Activity | Bounce | Expiry`) morphing with Hide Address & triggers.
 * - Master Background Alerts card with progressive disclosure of Interval (`15m|30m|1h|3h`) & Scope (`All|Pinned`).
 * - 2x2 Tactile Alert Trigger Tiles (`Forwarded`, `Blocked`, `Bounces`, `Service Notices`).
 * - Optional Spam Burst Mode (`5+ blocks`).
 * - Privacy & Plan Card (`Hide Alias Address` + Local `14d & 3d` Subscription Expiry Reminder).
 * - Boxvi Connected Footer `[ Check Now | Done ]`.
 * - Strictly NO `Wi-Fi only` and NO `Quiet Hours`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AliasAlertsSheet(
    state: FfiAppSnapshot,
    onCommand: (FfiCommand) -> Unit,
    onCheckNow: ((String) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val semanticColors = LocalNytheSemanticColors.current
    val haptics = LocalHapticFeedback.current
    val sheetState = rememberNytheModalSheetState()
    val prefs = state.alertPrefs
    val appLockActive = state.uiPrefs.appLockEnabled
    val effectiveHidden = appLockActive || prefs.hideAliasInNotification

    var checkingNow by remember { mutableStateOf(false) }
    var previewStage by remember { mutableStateOf(AlertPreviewStage.ACTIVITY) }
    var permissionDenied by remember {
        mutableStateOf(
            (prefs.enabled || prefs.subscriptionExpiryReminder) &&
                !AliasActivityScheduler.hasNotificationPermission(context),
        )
    }

    val sampleAliasEmail = remember(state.visibleAliases, state.defaults.defaultDomain) {
        state.visibleAliases.firstOrNull { !it.deleted }?.email
            ?: "shopping@${state.defaults.defaultDomain.ifBlank { "mailx.net" }}"
    }

    fun emitPrefs(
        enabled: Boolean = prefs.enabled,
        intervalMinutes: UInt = prefs.intervalMinutes,
        pinnedOnly: Boolean = prefs.pinnedOnly,
        notifyForwards: Boolean = prefs.notifyForwards,
        notifyBlocks: Boolean = prefs.notifyBlocks,
        notifyBounces: Boolean = prefs.notifyBounces,
        notifyServiceNotices: Boolean = prefs.notifyServiceNotices,
        spamBurstOnly: Boolean = prefs.spamBurstOnly,
        hideAliasInNotification: Boolean = prefs.hideAliasInNotification,
        subscriptionExpiryReminder: Boolean = prefs.subscriptionExpiryReminder,
    ) {
        onCommand(
            FfiCommand.SetAlertPreferences(
                enabled = enabled,
                intervalMinutes = intervalMinutes,
                pinnedOnly = pinnedOnly,
                notifyForwards = notifyForwards,
                notifyBlocks = notifyBlocks,
                notifyBounces = notifyBounces,
                notifyServiceNotices = notifyServiceNotices,
                spamBurstOnly = spamBurstOnly,
                hideAliasInNotification = hideAliasInNotification,
                subscriptionExpiryReminder = subscriptionExpiryReminder,
            ),
        )
    }

    var pendingPermissionTarget by remember { mutableStateOf("alerts") }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionDenied = !granted
        if (granted) {
            if (pendingPermissionTarget == "expiry") {
                emitPrefs(subscriptionExpiryReminder = true)
                onShowMessage("Subscription expiry reminder enabled")
            } else {
                emitPrefs(enabled = true)
                onShowMessage("Background alerts enabled")
            }
        } else {
            if (pendingPermissionTarget == "expiry") {
                emitPrefs(subscriptionExpiryReminder = false)
            } else {
                emitPrefs(enabled = false)
            }
            onShowMessage("Notification permission denied")
        }
    }

    fun toggleMasterAlerts(desired: Boolean) {
        if (!desired) {
            permissionDenied = false
            emitPrefs(enabled = false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !AliasActivityScheduler.hasNotificationPermission(context)
        ) {
            pendingPermissionTarget = "alerts"
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            permissionDenied = false
            emitPrefs(enabled = true)
        }
    }

    fun toggleExpiryReminder(desired: Boolean) {
        if (!desired) {
            emitPrefs(subscriptionExpiryReminder = false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !AliasActivityScheduler.hasNotificationPermission(context)
        ) {
            pendingPermissionTarget = "expiry"
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            permissionDenied = false
            emitPrefs(subscriptionExpiryReminder = true)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = NytheTokens.SheetRadius, topEnd = NytheTokens.SheetRadius),
        containerColor = semanticColors.atelier.sheetBg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            NytheSheetHeader(
                icon = NytheIcons.NotificationsActive,
                title = "Notifications",
                subtitle = "Background activity alerts & local plan reminders",
                iconTint = if (prefs.enabled) semanticColors.success else MaterialTheme.colorScheme.primary,
            )

            // Live Lock-Screen Notification Stage Preview
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NytheConnectedButtonGroup(
                    options = listOf(
                        NytheButtonGroupOption(AlertPreviewStage.ACTIVITY, "Activity"),
                        NytheButtonGroupOption(AlertPreviewStage.BOUNCE, "Bounce"),
                        NytheButtonGroupOption(AlertPreviewStage.EXPIRY, "Expiry"),
                    ),
                    selected = previewStage,
                    onSelect = { previewStage = it },
                    compact = true,
                    height = 34.dp,
                )

                val previewAccent = when (previewStage) {
                    AlertPreviewStage.ACTIVITY -> if (prefs.notifyBlocks && !prefs.notifyForwards) {
                        semanticColors.shieldBlocked
                    } else {
                        semanticColors.success
                    }
                    AlertPreviewStage.BOUNCE -> MaterialTheme.colorScheme.error
                    AlertPreviewStage.EXPIRY -> semanticColors.warning
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .nytheAtelierSurface(
                            tokens = semanticColors.atelier,
                            topRadius = 20.dp,
                            borderColor = previewAccent.copy(alpha = 0.28f),
                            tintOverlay = previewAccent.copy(alpha = 0.04f),
                        )
                        .padding(14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = previewAccent.copy(alpha = 0.16f),
                                    modifier = Modifier.size(20.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = when (previewStage) {
                                                AlertPreviewStage.ACTIVITY -> NytheIcons.NotificationsActive
                                                AlertPreviewStage.BOUNCE -> NytheIcons.WarningAmber
                                                AlertPreviewStage.EXPIRY -> NytheIcons.Schedule
                                            },
                                            contentDescription = null,
                                            tint = previewAccent,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "Nythe · now",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (effectiveHidden) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                } else {
                                    semanticColors.segBg
                                },
                            ) {
                                Text(
                                    text = if (effectiveHidden) "Private Preview" else "Live Preview",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (effectiveHidden) MaterialTheme.colorScheme.primary else semanticColors.segFg,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }

                        when (previewStage) {
                            AlertPreviewStage.ACTIVITY -> {
                                if (effectiveHidden) {
                                    Text(
                                        text = "New Mailx alias activity",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                } else {
                                    Text(
                                        text = buildColoredEmailString(
                                            email = sampleAliasEmail,
                                            darkTheme = semanticColors.isDark,
                                            localColor = MaterialTheme.colorScheme.onSurface,
                                            localWeight = FontWeight.Bold,
                                        ),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                val bodyText = when {
                                    prefs.spamBurstOnly && prefs.notifyBlocks -> "6 blocked emails (spam burst)"
                                    prefs.notifyForwards && prefs.notifyBlocks -> "2 new forwarded · 1 blocked"
                                    prefs.notifyBlocks -> "3 blocked emails"
                                    else -> "1 new forwarded email"
                                }
                                Text(
                                    text = bodyText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (!effectiveHidden) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(
                                            shape = CircleShape,
                                            color = semanticColors.warning.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, semanticColors.warning.copy(alpha = 0.28f)),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            ) {
                                                Icon(
                                                    imageVector = NytheIcons.PauseCircle,
                                                    contentDescription = null,
                                                    tint = semanticColors.warning,
                                                    modifier = Modifier.size(12.dp),
                                                )
                                                Text(
                                                    text = "Pause Alias",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = semanticColors.warning,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            AlertPreviewStage.BOUNCE -> {
                                Text(
                                    text = if (effectiveHidden) {
                                        "Mailx delivery bounce detected"
                                    } else {
                                        "Recipient mailbox full (452 4.2.2)"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (effectiveHidden) {
                                        "Open Nythe Delivery Logs to inspect details"
                                    } else {
                                        "Mailx could not deliver to your destination inbox."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            AlertPreviewStage.EXPIRY -> {
                                val days = state.subscription?.daysRemaining?.coerceAtLeast(1L) ?: 14L
                                Text(
                                    text = "Mailx plan renews soon ($days days left)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${state.subscription?.planLabel?.ifBlank { "Mailx Plan" } ?: "Mailx Plan"} · Checked locally on device",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            if (permissionDenied) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = semanticColors.warningContainer,
                    border = BorderStroke(1.dp, semanticColors.warning.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = "Notifications are blocked in Android Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = semanticColors.warning,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                try {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        },
                                    )
                                } catch (_: Exception) {
                                    onShowMessage("Open Android Settings to enable notifications")
                                }
                            },
                        ) {
                            Text("Settings", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Background Alerts Master Card + Progressive Disclosure
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NytheSectionHeader(title = "Background Alerts")
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .nytheAtelierSurface(
                            tokens = semanticColors.atelier,
                            topRadius = 22.dp,
                            borderColor = if (prefs.enabled) {
                                semanticColors.success.copy(alpha = 0.32f)
                            } else {
                                Color.Unspecified
                            },
                        )
                        .padding(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Periodic Background Checks",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (prefs.enabled) {
                                        "Checks every ${formatIntervalLabel(prefs.intervalMinutes)} · Zero push servers"
                                    } else {
                                        "Off by default · Zero background traffic"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            NytheSwitch(
                                checked = prefs.enabled,
                                onCheckedChange = ::toggleMasterAlerts,
                            )
                        }

                        AnimatedVisibility(visible = prefs.enabled) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                HorizontalDivider(color = semanticColors.hairlineBorder)
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = "Check Interval",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = "Android min 15m",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                        )
                                    }
                                    NytheConnectedButtonGroup(
                                        options = listOf(
                                            NytheButtonGroupOption(15u, "15m"),
                                            NytheButtonGroupOption(30u, "30m"),
                                            NytheButtonGroupOption(60u, "1h"),
                                            NytheButtonGroupOption(180u, "3h"),
                                        ),
                                        selected = prefs.intervalMinutes,
                                        onSelect = { emitPrefs(intervalMinutes = it) },
                                        height = 38.dp,
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Monitored Aliases",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    NytheConnectedButtonGroup(
                                        options = listOf(
                                            NytheButtonGroupOption(false, "All Aliases"),
                                            NytheButtonGroupOption(true, "Pinned Only"),
                                        ),
                                        selected = prefs.pinnedOnly,
                                        onSelect = { emitPrefs(pinnedOnly = it) },
                                        height = 38.dp,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2x2 Tactile Alert Trigger Tiles
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NytheSectionHeader(title = "Alert Triggers")
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AlertTriggerTile(
                        tag = "FWD",
                        title = "Forwarded",
                        subtitle = "Delivered mail",
                        icon = NytheIcons.NorthEast,
                        accent = semanticColors.success,
                        active = prefs.notifyForwards,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val want = !prefs.notifyForwards
                            if (!want && !prefs.notifyBlocks && !prefs.notifyBounces && !prefs.notifyServiceNotices) {
                                onShowMessage("Keep at least one alert trigger enabled")
                            } else {
                                previewStage = AlertPreviewStage.ACTIVITY
                                emitPrefs(notifyForwards = want)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    AlertTriggerTile(
                        tag = "BLK",
                        title = "Blocked",
                        subtitle = "Spam & rules",
                        icon = NytheIcons.Block,
                        accent = semanticColors.shieldBlocked,
                        active = prefs.notifyBlocks,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val want = !prefs.notifyBlocks
                            if (!want && !prefs.notifyForwards && !prefs.notifyBounces && !prefs.notifyServiceNotices) {
                                onShowMessage("Keep at least one alert trigger enabled")
                            } else {
                                previewStage = AlertPreviewStage.ACTIVITY
                                emitPrefs(notifyBlocks = want)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AlertTriggerTile(
                        tag = "ERR",
                        title = "Bounces",
                        subtitle = "SMTP & PGP errors",
                        icon = NytheIcons.WarningAmber,
                        accent = MaterialTheme.colorScheme.error,
                        active = prefs.notifyBounces,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            previewStage = AlertPreviewStage.BOUNCE
                            emitPrefs(notifyBounces = !prefs.notifyBounces)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    AlertTriggerTile(
                        tag = "SVC",
                        title = "Service Notices",
                        subtitle = "Mailx updates",
                        icon = NytheIcons.Campaign,
                        accent = MaterialTheme.colorScheme.primary,
                        active = prefs.notifyServiceNotices,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            emitPrefs(notifyServiceNotices = !prefs.notifyServiceNotices)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                // Optional Spam Burst Mode
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .nytheAtelierSurface(
                            tokens = semanticColors.atelier,
                            topRadius = 18.dp,
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    AlertToggleRow(
                        title = "Spam Burst Mode (5+ blocks)",
                        subtitle = "Only alert on blocked spikes of 5 or more emails per cycle",
                        checked = prefs.spamBurstOnly,
                        enabled = prefs.notifyBlocks,
                        onCheckedChange = { emitPrefs(spamBurstOnly = it) },
                    )
                }
            }

            // Privacy & Local Plan Card
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NytheSectionHeader(title = "Privacy & Plan")
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .nytheAtelierSurface(
                            tokens = semanticColors.atelier,
                            topRadius = 22.dp,
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AlertToggleRow(
                            title = "Hide Alias Address",
                            subtitle = if (appLockActive) {
                                "Automatically locked on while App Lock is active"
                            } else {
                                "Hide alias names on lock screen notifications"
                            },
                            checked = effectiveHidden,
                            enabled = !appLockActive,
                            onCheckedChange = { emitPrefs(hideAliasInNotification = it) },
                        )
                        HorizontalDivider(color = semanticColors.hairlineBorder)
                        AlertToggleRow(
                            title = "Local Subscription Expiry Reminder",
                            subtitle = "On-device alert 14 days and 3 days before renewal (zero telemetry)",
                            checked = prefs.subscriptionExpiryReminder,
                            enabled = true,
                            onCheckedChange = { want ->
                                previewStage = AlertPreviewStage.EXPIRY
                                toggleExpiryReminder(want)
                            },
                        )
                    }
                }
            }

            // Boxvi Connected Footer `[ Check Now | Done ]`
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Surface(
                    onClick = {
                        if (!checkingNow && !state.isBusy) {
                            checkingNow = true
                            onCheckNow { resultMessage ->
                                checkingNow = false
                                onShowMessage(resultMessage)
                            }
                        }
                    },
                    enabled = !checkingNow && !state.isBusy,
                    shape = RoundedCornerShape(
                        topStart = 24.dp,
                        bottomStart = 24.dp,
                        topEnd = 10.dp,
                        bottomEnd = 10.dp,
                    ),
                    color = semanticColors.segBg,
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxHeight(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        if (checkingNow) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = semanticColors.segFg,
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = "Checking…",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = semanticColors.segFg,
                            )
                        } else {
                            Icon(
                                imageVector = NytheIcons.Refresh,
                                contentDescription = null,
                                tint = semanticColors.segFg,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Check Now",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = semanticColors.segFg,
                            )
                        }
                    }
                }
                Surface(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(
                        topStart = 10.dp,
                        bottomStart = 10.dp,
                        topEnd = 24.dp,
                        bottomEnd = 24.dp,
                    ),
                    color = semanticColors.segActiveBg,
                    modifier = Modifier
                        .weight(0.85f)
                        .fillMaxHeight(),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = semanticColors.segActiveFg,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertTriggerTile(
    tag: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val reducedMotion = LocalNytheReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.96f else 1f,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "alertTileScale",
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) accent.copy(alpha = 0.44f) else semanticColors.atelier.cardBorder,
        animationSpec = tween(160),
        label = "alertTileBorder",
    )
    val tintOverlay by animateColorAsState(
        targetValue = if (active) accent.copy(alpha = if (semanticColors.isDark) 0.11f else 0.08f) else Color.Transparent,
        animationSpec = tween(160),
        label = "alertTileTint",
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        modifier = modifier.scale(scale),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .nytheAtelierSurface(
                    tokens = semanticColors.atelier,
                    topRadius = 18.dp,
                    pressed = pressed,
                    borderColor = borderColor,
                    tintOverlay = tintOverlay,
                )
                .padding(13.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) accent.copy(alpha = 0.18f) else semanticColors.segBg,
                    modifier = Modifier.size(30.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Text(
                    text = if (active) "ON · $tag" else "OFF",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun AlertToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        NytheSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

fun formatAlertPrefsSummary(prefs: FfiAlertPrefs): String {
    if (!prefs.enabled) {
        return if (prefs.subscriptionExpiryReminder) {
            "Plan expiry reminder · Background off"
        } else {
            "Off · Zero background traffic"
        }
    }
    val scope = if (prefs.pinnedOnly) "Pinned" else "All aliases"
    val extra = buildList {
        if (prefs.notifyBounces) add("bounces")
        if (prefs.notifyServiceNotices) add("notices")
    }
    val suffix = if (extra.isNotEmpty()) " · ${extra.joinToString(", ")}" else ""
    return "Every ${formatIntervalLabel(prefs.intervalMinutes)} · $scope$suffix"
}

private fun formatIntervalLabel(minutes: UInt): String = when (minutes) {
    15u -> "15m"
    30u -> "30m"
    60u -> "1h"
    180u -> "3h"
    else -> "${minutes}m"
}
