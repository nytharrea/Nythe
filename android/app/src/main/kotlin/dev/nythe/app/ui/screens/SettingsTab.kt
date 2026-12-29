package dev.nythe.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nythe.app.BuildConfig
import dev.nythe.app.ui.components.NytheConnectedDialogFooter
import dev.nythe.app.ui.components.NytheMotion
import dev.nythe.app.ui.components.NytheSectionHeader
import dev.nythe.app.ui.components.NytheSegmentedProgressBar
import dev.nythe.app.ui.components.nytheAtelierSurface
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheReducedMotion
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.app.ui.theme.buildColoredEmailString
import dev.nythe.ffi.FfiAliasCardStyle
import dev.nythe.ffi.FfiAppSnapshot
import dev.nythe.ffi.FfiSessionKind
import dev.nythe.ffi.FfiSubscription
import dev.nythe.ffi.FfiSubscriptionUrgency
import dev.nythe.ffi.FfiThemeMode
import dev.nythe.ffi.FfiThemePalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Approved 4-Category, 10-Row Atelier Dossier Settings Screen (Sections 9, 19, 20, 27):
 * - Clean Settings header (no stray top-right app icon).
 * - Hero: `1C` Compact Split Telemetry Account Card (zero monogram, powered by Rust FfiSubscription).
 * - Group 1 (`PERSONALIZATION`): Appearance · Quick Tile & Widgets
 * - Group 2 (`MAILX & ALERTS`): Mailx Defaults & Shield · Notifications
 * - Group 3 (`SECURITY & DATA`): Security & Privacy · Delivery Logs & Trackers · Import & Export (CSV)
 * - Group 4 (`APP & UPDATES`): Mailx Service Notices · Check for Updates (github flavor) · About Nythe
 * - Bottom: Concept A `Sign Out` Atelier row (NO `SESSION` heading, NO duplicate version footer,
 *   tight dynamic `navigationBars + 86.dp` bottom clearance).
 */
@Composable
internal fun SettingsTab(
    state: FfiAppSnapshot,
    onOpenSubscription: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenQuickTileAndWidgets: () -> Unit,
    onOpenMailxSettings: () -> Unit,
    onOpenAliasAlerts: () -> Unit,
    onOpenSecurityAndKeys: () -> Unit,
    onOpenDeliveryLogs: () -> Unit,
    onOpenCsvTransfer: () -> Unit,
    onOpenNotices: () -> Unit,
    onOpenCheckUpdates: () -> Unit,
    onOpenAbout: () -> Unit,
    onRequestSignOut: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val isFullWeb = state.sessionKind == FfiSessionKind.FULL_WEB
    val privacyMasked = state.uiPrefs.privacyMaskEnabled
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val modeLabel = when (state.uiPrefs.themeMode) {
        FfiThemeMode.AMOLED -> "AMOLED"
        FfiThemeMode.DARK -> "Dark"
        FfiThemeMode.LIGHT -> "Light"
        FfiThemeMode.SYSTEM -> "System"
    }
    val paletteLabel = when (state.uiPrefs.themePalette) {
        FfiThemePalette.OBSIDIAN -> "Obsidian"
        FfiThemePalette.SAPPHIRE -> "Sapphire"
        FfiThemePalette.IZNIK_TILE -> "Iznik Tile"
        FfiThemePalette.PURE_MONO -> "Pure Mono"
        FfiThemePalette.BOTANICAL -> "Botanical"
        FfiThemePalette.MATERIAL_YOU -> "Material You"
    }
    val cardStyleLabel = when (state.uiPrefs.aliasCardStyle) {
        FfiAliasCardStyle.AIRLOCK_KEYCARD -> "Airlock"
        FfiAliasCardStyle.SIDE_RAIL_PRO -> "Side Rail"
        FfiAliasCardStyle.SPLIT_CAPSULE -> "Split"
        FfiAliasCardStyle.ACTION_DOCK -> "Action Dock"
        FfiAliasCardStyle.TERMINAL -> "Terminal"
        FfiAliasCardStyle.COMPACT_RIBBON -> "Compact"
    }

    val mailxSummary = if (state.accountSettings.hasLoaded) {
        val domainText = state.accountSettings.domain.ifBlank { "Default domain" }
        val trackerText = if (state.accountSettings.blockTrackers) "Shield on" else "Shield off"
        "@$domainText · $trackerText"
    } else {
        "Defaults, tracker shield & unsubscribe"
    }
    val securitySummary = formatSecuritySummary(
        isFullWeb = isFullWeb,
        totpEnabled = state.totpEnabled,
        keyCount = state.accessKeys.size,
        uiPrefs = state.uiPrefs,
    )
    val diagnosticsSummary = when {
        !isFullWeb -> "On-device Trackers Report inspector"
        state.deliveryLogs.isNotEmpty() -> {
            val n = state.deliveryLogs.size
            "$n ${if (n == 1) "log event" else "log events"} · Trackers Report"
        }
        else -> "Bounces, SMTP logs & Trackers Report"
    }

    val unreadNotices = state.unreadNoticesCount.toInt()
    val noticesSummary = when {
        state.announcements.isEmpty() -> "No active notices"
        unreadNotices > 0 -> "$unreadNotices unread · ${state.announcements.size} total"
        else -> "${state.announcements.size} notice${if (state.announcements.size == 1) "" else "s"} · All read"
    }

    val displayEmail = if (privacyMasked && state.userEmail.isNotBlank()) {
        maskEmailForPrivacy(state.userEmail)
    } else {
        state.userEmail
    }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 10.dp,
            bottom = navBottom + 86.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        // Single clean Settings Header (no stray top-right icon)
        item(key = "settings_header", contentType = "settings_header") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp),
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.6).sp,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = if (isFullWeb) "Account, shield & device preferences" else "Access Key session · Alias mode",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Hero: `1C` Compact Split Telemetry Account Card (Zero monogram, powered by Rust FfiSubscription)
        item(key = "settings_account_hero", contentType = "settings_hero") {
            val sub = state.subscription
            val urgencyAccent = subscriptionUrgencyColor(sub?.urgency, isFullWeb, semanticColors)
            val statusLabel = when {
                !isFullWeb -> "Access Key"
                sub != null -> sub.statusLabel.ifBlank { "Active" }
                else -> "Connected"
            }
            val planTitle = when {
                !isFullWeb -> "Access Key Mode"
                sub != null -> sub.planLabel.ifBlank { sub.tier.ifBlank { "Mailx Account" } }
                else -> "Mailx Account"
            }
            val daysText = when {
                !isFullWeb -> "Alias scope"
                sub == null -> ""
                sub.terminated -> "Terminated"
                sub.daysRemaining > 0L -> "${sub.daysRemaining}d left"
                sub.formattedExpiry.isNotBlank() -> "Expired"
                else -> ""
            }
            val daysColor = when {
                !isFullWeb -> semanticColors.warning
                sub == null -> MaterialTheme.colorScheme.primary
                sub.urgency == FfiSubscriptionUrgency.CRITICAL7D ||
                    sub.urgency == FfiSubscriptionUrgency.EXPIRED ||
                    sub.urgency == FfiSubscriptionUrgency.TERMINATED -> MaterialTheme.colorScheme.error
                sub.urgency == FfiSubscriptionUrgency.WARNING30D ||
                    sub.urgency == FfiSubscriptionUrgency.OUTAGE -> semanticColors.warning
                else -> semanticColors.success
            }
            val canOpenSheet = isFullWeb && sub != null

            Surface(
                onClick = onOpenSubscription,
                enabled = canOpenSheet,
                shape = RoundedCornerShape(NytheTokens.HeroCardRadius),
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .nytheAtelierSurface(
                            tokens = semanticColors.atelier,
                            topRadius = NytheTokens.HeroCardRadius,
                            borderColor = if (sub != null && sub.urgency != FfiSubscriptionUrgency.NORMAL) {
                                urgencyAccent.copy(alpha = 0.36f)
                            } else {
                                Color.Unspecified
                            },
                            tintOverlay = if (sub != null && sub.urgency != FfiSubscriptionUrgency.NORMAL) {
                                urgencyAccent.copy(alpha = 0.05f)
                            } else {
                                Color.Transparent
                            },
                        ),
                ) {
                    // Upper Identity Deck
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(urgencyAccent),
                                )
                                Text(
                                    text = planTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (statusLabel != "Active") {
                                    SubscriptionStatusBadge(label = statusLabel, accent = urgencyAccent)
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (daysText.isNotBlank()) {
                                    Text(
                                        text = daysText,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = daysColor,
                                    )
                                }
                                if (canOpenSheet) {
                                    Icon(
                                        imageVector = NytheIcons.KeyboardArrowRight,
                                        contentDescription = "Subscription & Account details",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (displayEmail.isNotBlank()) {
                                Text(
                                    text = buildColoredEmailString(
                                        email = displayEmail,
                                        darkTheme = semanticColors.isDark,
                                        localColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Text(
                                    text = state.serverUrl.removePrefix("https://"),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (sub != null && sub.formattedExpiry.isNotBlank()) {
                                Text(
                                    text = sub.formattedExpiry,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f),
                                )
                            }
                        }
                    }

                    // Lower 3-Column Telemetry Strip (`Aliases | Rules /50 | Security`)
                    HorizontalDivider(color = semanticColors.hairlineBorder)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        HeroTelemetryCell(
                            label = "Aliases",
                            value = state.totalAliases.toString(),
                            valueColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(24.dp)
                                .background(semanticColors.hairlineBorder),
                        )
                        HeroTelemetryCell(
                            label = "Rules",
                            value = if (isFullWeb) "${state.rules.size}/50" else "—",
                            valueColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(24.dp)
                                .background(semanticColors.hairlineBorder),
                        )
                        HeroTelemetryCell(
                            label = "Security",
                            value = when {
                                !isFullWeb -> if (state.uiPrefs.appLockEnabled) "Locked" else "API"
                                state.totpEnabled -> "2FA On"
                                else -> "2FA Off"
                            },
                            valueColor = when {
                                !isFullWeb -> if (state.uiPrefs.appLockEnabled) semanticColors.success else semanticColors.warning
                                state.totpEnabled -> semanticColors.success
                                else -> semanticColors.warning
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Group 1 — PERSONALIZATION (2 rows, unified hairline Atelier card)
        item(key = "settings_personalization", contentType = "settings_group") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NytheSectionHeader(title = "Personalization")
                SettingsDossierCard {
                    SettingsDossierRow(
                        icon = NytheIcons.Palette,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = "Appearance",
                        subtitle = "$paletteLabel · $modeLabel · $cardStyleLabel",
                        trailingBadge = {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.onSurface.copy(
                                    alpha = if (semanticColors.isDark) 0.08f else 0.06f,
                                ),
                                border = BorderStroke(1.dp, semanticColors.hairlineBorder),
                                modifier = Modifier.size(20.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                    )
                                }
                            }
                        },
                        onClick = onOpenAppearance,
                    )
                    HorizontalDivider(color = semanticColors.hairlineBorder)
                    SettingsDossierRow(
                        icon = NytheIcons.Bolt,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = "Quick Tile & Widgets",
                        subtitle = "Tile, widgets, shortcuts & share",
                        onClick = onOpenQuickTileAndWidgets,
                    )
                }
            }
        }

        // Group 2 — MAILX & ALERTS (2 rows, unified hairline Atelier card)
        item(key = "settings_mailx_alerts", contentType = "settings_group") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NytheSectionHeader(title = "Mailx & Alerts")
                SettingsDossierCard {
                    if (isFullWeb) {
                        SettingsDossierRow(
                            icon = NytheIcons.Tune,
                            iconTint = MaterialTheme.colorScheme.primary,
                            title = "Mailx Defaults & Shield",
                            subtitle = mailxSummary,
                            onClick = onOpenMailxSettings,
                        )
                        HorizontalDivider(color = semanticColors.hairlineBorder)
                    }
                    SettingsDossierRow(
                        icon = NytheIcons.NotificationsActive,
                        iconTint = if (state.alertPrefs.enabled) semanticColors.success else MaterialTheme.colorScheme.primary,
                        title = "Notifications",
                        subtitle = formatAlertPrefsSummary(state.alertPrefs),
                        onClick = onOpenAliasAlerts,
                    )
                }
            }
        }

        // Group 3 — SECURITY & DATA (3 rows, unified hairline Atelier card)
        item(key = "settings_security_data", contentType = "settings_group") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NytheSectionHeader(title = "Security & Data")
                SettingsDossierCard {
                    SettingsDossierRow(
                        icon = NytheIcons.Security,
                        iconTint = if (state.totpEnabled || state.uiPrefs.appLockEnabled) {
                            semanticColors.success
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        title = "Security & Privacy",
                        subtitle = securitySummary,
                        onClick = onOpenSecurityAndKeys,
                    )
                    HorizontalDivider(color = semanticColors.hairlineBorder)
                    SettingsDossierRow(
                        icon = NytheIcons.History,
                        iconTint = semanticColors.sent,
                        title = "Delivery Logs & Trackers",
                        subtitle = diagnosticsSummary,
                        onClick = onOpenDeliveryLogs,
                    )
                    if (isFullWeb) {
                        HorizontalDivider(color = semanticColors.hairlineBorder)
                        SettingsDossierRow(
                            icon = NytheIcons.ImportExport,
                            iconTint = MaterialTheme.colorScheme.primary,
                            title = "Import & Export (CSV)",
                            subtitle = "Export or import custom-domain aliases",
                            onClick = onOpenCsvTransfer,
                        )
                    }
                }
            }
        }

        // Group 4 — APP & UPDATES (3 rows, unified hairline Atelier card)
        item(key = "settings_app_updates", contentType = "settings_group") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NytheSectionHeader(title = "App & Updates")
                SettingsDossierCard {
                    SettingsDossierRow(
                        icon = NytheIcons.Campaign,
                        iconTint = semanticColors.warning,
                        title = "Mailx Service Notices",
                        subtitle = noticesSummary,
                        trailingBadge = if (unreadNotices > 0) {
                            {
                                Surface(
                                    shape = CircleShape,
                                    color = semanticColors.warning.copy(alpha = 0.15f),
                                    border = BorderStroke(1.dp, semanticColors.warning.copy(alpha = 0.30f)),
                                ) {
                                    Text(
                                        text = unreadNotices.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = semanticColors.warning,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        onClick = onOpenNotices,
                    )
                    if (BuildConfig.SELF_UPDATER_ENABLED) {
                        HorizontalDivider(color = semanticColors.hairlineBorder)
                        SettingsDossierRow(
                            icon = NytheIcons.SystemUpdate,
                            iconTint = MaterialTheme.colorScheme.primary,
                            title = "Check for Updates",
                            subtitle = "Installed v${BuildConfig.VERSION_NAME}",
                            onClick = onOpenCheckUpdates,
                        )
                    }
                    HorizontalDivider(color = semanticColors.hairlineBorder)
                    SettingsDossierRow(
                        icon = NytheIcons.Info,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = "About Nythe",
                        subtitle = "v${BuildConfig.VERSION_NAME} · Open Source (GPLv3)",
                        onClick = onOpenAbout,
                    )
                }
            }
        }

        // Bottom Action — Concept A Clean Atelier Sign Out Row (NO SESSION heading, NO duplicate footer)
        item(key = "settings_sign_out", contentType = "settings_sign_out") {
            Surface(
                onClick = onRequestSignOut,
                shape = RoundedCornerShape(22.dp),
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .nytheAtelierSurface(
                            tokens = semanticColors.atelier,
                            topRadius = 22.dp,
                            borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.34f),
                            tintOverlay = MaterialTheme.colorScheme.error.copy(alpha = 0.05f),
                        )
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                ) {
                    SettingsBadgeIcon(
                        icon = NytheIcons.Logout,
                        accent = MaterialTheme.colorScheme.error,
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "Sign Out",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error,
                        )
                        if (isFullWeb && displayEmail.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = buildColoredEmailString(
                                        email = displayEmail,
                                        darkTheme = semanticColors.isDark,
                                        localColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Text(
                                    text = "· This device",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        } else {
                            Text(
                                text = "Access Key session · This device",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Icon(
                        imageVector = NytheIcons.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/**
 * Approved Concept A (`Atelier Vault Dossier` — Section 9.2):
 * Pure AMOLED bottom sheet displaying plan runway, Live Account Capacity grid,
 * Live Security Posture (tap jumps straight to Security & Privacy), tap-to-copy Account ID
 * & colored Mailx ID (Privacy Mask aware), and Boxvi `[ Close | Manage on mailx.net ↗ ]`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SubscriptionDetailSheet(
    subscription: FfiSubscription,
    state: FfiAppSnapshot,
    onCopyValue: (label: String, value: String, toast: String) -> Unit,
    onJumpToSecurity: () -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val semanticColors = LocalNytheSemanticColors.current
    val sheetState = rememberNytheModalSheetState()
    val privacyMasked = state.uiPrefs.privacyMaskEnabled
    var copiedAccountId by remember { mutableStateOf(false) }
    var copiedEmail by remember { mutableStateOf(false) }

    val urgencyAccent = subscriptionUrgencyColor(subscription.urgency, isFullWeb = true, semanticColors = semanticColors)
    val runwayProgress = (subscription.daysRemaining.coerceAtLeast(0L).toFloat() / 365f).coerceIn(0.04f, 1f)
    val manageWebUrl = remember(state.serverUrl) {
        state.serverUrl
            .replace("https://api.mailx.net", "https://mailx.net", ignoreCase = true)
            .trimEnd('/')
            .ifBlank { "https://mailx.net" }
    }
    val verifiedRecipientsCount = remember(state.recipients) {
        state.recipients.count { it.isActive }
    }
    val wildcardCount = remember(state.visibleAliases) {
        state.visibleAliases.count { it.wildcard && !it.deleted }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = semanticColors.atelier.sheetBg,
        shape = RoundedCornerShape(topStart = NytheTokens.SheetRadius, topEnd = NytheTokens.SheetRadius),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = subscription.planLabel.ifBlank { subscription.tier.ifBlank { "Mailx Plan" } },
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.3).sp,
                    )
                    Text(
                        text = "Subscription & Account Dossier",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SubscriptionStatusBadge(
                    label = subscription.statusLabel.ifBlank { "Active" },
                    accent = urgencyAccent,
                )
            }

            // Plan Runway Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .nytheAtelierSurface(
                        tokens = semanticColors.atelier,
                        topRadius = 20.dp,
                        borderColor = if (subscription.urgency != FfiSubscriptionUrgency.NORMAL) {
                            urgencyAccent.copy(alpha = 0.36f)
                        } else {
                            Color.Unspecified
                        },
                    )
                    .padding(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Active Until",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = subscription.formattedExpiry.ifBlank { "Managed externally" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (subscription.daysRemaining > 0L) {
                            Text(
                                text = "${subscription.daysRemaining} ${if (subscription.daysRemaining == 1L) "day" else "days"} left",
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = urgencyAccent,
                            )
                        }
                    }
                    if (!subscription.terminated && subscription.daysRemaining > 0L) {
                        NytheSegmentedProgressBar(
                            progress = runwayProgress,
                            fillColor = urgencyAccent,
                            height = 4.5.dp,
                        )
                    }
                    if (subscription.outage) {
                        Text(
                            text = "Temporary subscription sync outage detected. Existing aliases continue forwarding normally.",
                            style = MaterialTheme.typography.bodySmall,
                            color = semanticColors.warning,
                        )
                    } else if (subscription.terminated) {
                        Text(
                            text = "This subscription was terminated. Manage or renew your account on mailx.net.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            // Live Account Capacity Grid (Group A API Enrichment)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NytheSectionHeader(title = "Account Capacity")
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    CapacityMetricTile(
                        label = "Aliases",
                        value = state.totalAliases.toString(),
                        sub = "${state.activeCount} active",
                        modifier = Modifier.weight(1f),
                    )
                    CapacityMetricTile(
                        label = "Rules",
                        value = "${state.rules.size}/50",
                        sub = "${state.rules.count { it.active }} active",
                        modifier = Modifier.weight(1f),
                    )
                    CapacityMetricTile(
                        label = "Blocklist",
                        value = "${state.blocklist.size}",
                        sub = "of 1,000",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    CapacityMetricTile(
                        label = "Recipients",
                        value = "$verifiedRecipientsCount/${state.recipients.size}",
                        sub = "verified",
                        modifier = Modifier.weight(1f),
                    )
                    CapacityMetricTile(
                        label = "Domains",
                        value = state.domains.size.toString(),
                        sub = "custom",
                        modifier = Modifier.weight(1f),
                    )
                    CapacityMetricTile(
                        label = "Wildcards",
                        value = wildcardCount.toString(),
                        sub = "2 / domain",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Live Security Posture Card (Group A API Enrichment — tap jumps straight to Security & Privacy)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NytheSectionHeader(title = "Security Posture")
                Surface(
                    onClick = onJumpToSecurity,
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .nytheAtelierSurface(
                                tokens = semanticColors.atelier,
                                topRadius = 20.dp,
                            )
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                    ) {
                        SettingsBadgeIcon(
                            icon = if (state.totpEnabled) NytheIcons.VerifiedUser else NytheIcons.Security,
                            accent = if (state.totpEnabled) semanticColors.success else semanticColors.warning,
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "2FA ${if (state.totpEnabled) "On" else "Off"} · ${state.credentials.size} passkey${if (state.credentials.size == 1) "" else "s"} · ${state.accessKeys.size} API key${if (state.accessKeys.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Full Web session · Tap to open Security & Privacy",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = NytheIcons.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Tap-to-copy Account ID & always-colored Mailx ID
            if (subscription.accountId.isNotBlank() || state.userEmail.isNotBlank()) {
                SettingsDossierCard {
                    if (subscription.accountId.isNotBlank()) {
                        val shownAccountId = if (privacyMasked) {
                            maskAccountIdForPrivacy(subscription.accountId)
                        } else {
                            subscription.accountId
                        }
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onCopyValue("Mailx Account ID", subscription.accountId, "Account ID copied")
                                copiedAccountId = true
                                scope.launch {
                                    delay(1200)
                                    copiedAccountId = false
                                }
                            },
                            color = Color.Transparent,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        text = "Account ID",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = shownAccountId,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                SubtleCopyIconButton(
                                    copied = copiedAccountId,
                                    contentDescription = "Copy Account ID",
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onCopyValue("Mailx Account ID", subscription.accountId, "Account ID copied")
                                        copiedAccountId = true
                                        scope.launch {
                                            delay(1200)
                                            copiedAccountId = false
                                        }
                                    },
                                )
                            }
                        }
                    }

                    if (subscription.accountId.isNotBlank() && state.userEmail.isNotBlank()) {
                        HorizontalDivider(color = semanticColors.hairlineBorder)
                    }

                    if (state.userEmail.isNotBlank()) {
                        val shownEmail = if (privacyMasked) {
                            maskEmailForPrivacy(state.userEmail)
                        } else {
                            state.userEmail
                        }
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onCopyValue("Mailx ID", state.userEmail, "Mailx ID copied")
                                copiedEmail = true
                                scope.launch {
                                    delay(1200)
                                    copiedEmail = false
                                }
                            },
                            color = Color.Transparent,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        text = "Mailx ID",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = buildColoredEmailString(
                                            email = shownEmail,
                                            darkTheme = semanticColors.isDark,
                                            localColor = MaterialTheme.colorScheme.onSurface,
                                            localWeight = FontWeight.SemiBold,
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                SubtleCopyIconButton(
                                    copied = copiedEmail,
                                    contentDescription = "Copy Mailx ID",
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onCopyValue("Mailx ID", state.userEmail, "Mailx ID copied")
                                        copiedEmail = true
                                        scope.launch {
                                            delay(1200)
                                            copiedEmail = false
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            NytheConnectedDialogFooter(
                cancelLabel = "Close",
                confirmLabel = "Manage on mailx.net ↗",
                onCancel = onDismiss,
                onConfirm = {
                    try {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(manageWebUrl)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            },
                        )
                    } catch (_: Throwable) {
                        onShowMessage("No browser found")
                    }
                },
            )
        }
    }
}

@Composable
private fun HeroTelemetryCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
        modifier = modifier,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun CapacityMetricTile(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Box(
        modifier = modifier
            .nytheAtelierSurface(
                tokens = semanticColors.atelier,
                topRadius = 16.dp,
            )
            .padding(horizontal = 10.dp, vertical = 11.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SettingsDossierCard(
    content: @Composable () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .nytheAtelierSurface(
                tokens = semanticColors.atelier,
                topRadius = 22.dp,
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun SettingsDossierRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    trailingBadge: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
        ) {
            SettingsBadgeIcon(icon = icon, accent = iconTint)
            Column(
                verticalArrangement = Arrangement.spacedBy(1.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (trailingBadge != null) {
                trailingBadge()
            }
            Icon(
                imageVector = NytheIcons.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun subscriptionUrgencyColor(
    urgency: FfiSubscriptionUrgency?,
    isFullWeb: Boolean,
    semanticColors: NytheSemanticColors,
): Color = when {
    !isFullWeb -> semanticColors.warning
    urgency == null || urgency == FfiSubscriptionUrgency.NORMAL -> semanticColors.success
    urgency == FfiSubscriptionUrgency.WARNING30D || urgency == FfiSubscriptionUrgency.OUTAGE -> semanticColors.warning
    else -> MaterialTheme.colorScheme.error
}

@Composable
private fun SubscriptionStatusBadge(
    label: String,
    accent: Color,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (semanticColors.isDark) 0.14f else 0.11f),
        border = BorderStroke(
            1.dp,
            accent.copy(alpha = if (semanticColors.isDark) 0.30f else 0.24f),
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                fontWeight = FontWeight.Bold,
                color = accent,
            )
        }
    }
}

@Composable
private fun SubtleCopyIconButton(
    copied: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    size: Dp = 34.dp,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val reducedMotion = LocalNytheReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.90f else 1f,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "subtleCopyScale",
    )
    val bg by animateColorAsState(
        targetValue = if (copied) {
            semanticColors.success
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = if (semanticColors.isDark) 0.08f else 0.06f)
        },
        animationSpec = tween(180),
        label = "subtleCopyBg",
    )
    val fg by animateColorAsState(
        targetValue = if (copied) {
            Color.Black
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)
        },
        animationSpec = tween(180),
        label = "subtleCopyFg",
    )
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = bg,
        border = if (copied) null else BorderStroke(1.dp, semanticColors.hairlineBorder),
        modifier = Modifier
            .size(size)
            .scale(scale),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (copied) NytheIcons.Check else NytheIcons.ContentCopy,
                contentDescription = contentDescription,
                tint = fg,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
private fun SettingsBadgeIcon(
    icon: ImageVector,
    accent: Color,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = accent.copy(alpha = if (semanticColors.isDark) 0.13f else 0.11f),
        border = BorderStroke(
            1.dp,
            accent.copy(alpha = if (semanticColors.isDark) 0.24f else 0.18f),
        ),
        modifier = Modifier.size(36.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}
