package dev.nythe.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nythe.app.ui.components.NytheButtonGroupOption
import dev.nythe.app.ui.components.NytheConnectedButtonGroup
import dev.nythe.app.ui.components.NytheMotion
import dev.nythe.app.ui.components.NytheSectionHeader
import dev.nythe.app.ui.components.NytheSheetHeader
import dev.nythe.app.ui.components.nytheAtelierSurface
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheReducedMotion
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.app.ui.theme.buildColoredEmailString
import dev.nythe.ffi.FfiAliasFormat
import dev.nythe.ffi.FfiAppSnapshot
import dev.nythe.ffi.FfiCommand

private data class UnsubOption(
    val code: Int,
    val shortLabel: String,
    val title: String,
    val description: String,
    val badgeLabel: String,
)

private val UNSUB_OPTIONS = listOf(
    UnsubOption(
        code = 0,
        shortLabel = "Fallback",
        title = "Original with Fallback",
        description = "Keeps the sender's unsubscribe link and falls back to pausing the alias if unavailable.",
        badgeLabel = "Fallback",
    ),
    UnsubOption(
        code = 1,
        shortLabel = "Pause",
        title = "Deactivate Alias",
        description = "Turns off forwarding for the alias immediately when you click Unsubscribe.",
        badgeLabel = "Pause alias",
    ),
    UnsubOption(
        code = 2,
        shortLabel = "Delete",
        title = "Move Alias to Trash",
        description = "Moves the alias to Trash immediately when you click Unsubscribe.",
        badgeLabel = "Trash alias",
    ),
    UnsubOption(
        code = 3,
        shortLabel = "Block Email",
        title = "Block Sender Email",
        description = "Adds the sender's exact email address to your Mailx Blocklist.",
        badgeLabel = "Block sender",
    ),
    UnsubOption(
        code = 4,
        shortLabel = "Block Dom",
        title = "Block Sender Domain",
        description = "Blocks all future emails from the sender's entire domain.",
        badgeLabel = "Block domain",
    ),
)

/**
 * Approved Concept D (`Live Email Pipeline` — Section 12):
 * - Live Inbox Preview Card at top reflecting Format, Domain, Recipient, Sender Name,
 *   Tracker Shield, Mailx Header (`!removeHeader`), and One-Click Unsubscribe in real time.
 * - New Alias Defaults: Boxvi `[ Words | Random | UUID ]`, horizontal colored `@domain` pills,
 *   colored `@recipient` cards with PGP badge, single-row inline `Default sender name` + `Save`.
 * - Forwarding Shield: 2-column tactile tiles (`Tracker Shield` + positive `Mailx Header`),
 *   smart amber hint when Shield ON & Header HIDDEN, compact 1-tap One-Click Unsubscribe deck.
 * - `Log Delivery Issues` relocated cleanly to `DeliveryLogsScreen`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MailxSettingsSheet(
    state: FfiAppSnapshot,
    onCommand: (FfiCommand) -> Unit,
    onDismiss: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val haptics = LocalHapticFeedback.current
    val sheetState = rememberNytheModalSheetState()
    val settings = state.accountSettings
    val defaults = state.defaults

    LaunchedEffect(Unit) {
        if (!settings.hasLoaded) {
            onCommand(FfiCommand.RefreshAccountSettings)
        }
    }

    val fromNameState = rememberTextFieldState(initialText = settings.fromName)
    LaunchedEffect(settings.fromName) {
        if (fromNameState.text.toString() != settings.fromName) {
            fromNameState.setTextAndPlaceCursorAtEnd(settings.fromName)
        }
    }
    val fromNameDraft = fromNameState.text.toString()
    val fromNameDirty = fromNameDraft.trim() != settings.fromName.trim()

    val availableDomains = remember(defaults) {
        buildList {
            addAll(defaults.builtInDomains)
            for (cd in defaults.customDomains) {
                if (cd.enabled) add(cd.name)
            }
        }.distinct()
    }
    val recipientMap = remember(state.recipients) {
        state.recipients.associateBy { it.email.lowercase() }
    }

    val previewDomain = settings.domain.ifBlank { availableDomains.firstOrNull() ?: "mailx.net" }
    val previewLocal = when (settings.aliasFormat) {
        FfiAliasFormat.WORDS -> "velvet.cedar42"
        FfiAliasFormat.RANDOM -> "k8x9m2q4p7"
        FfiAliasFormat.UUID -> "7f2e91b4-a3c1"
        else -> "velvet.cedar42"
    }
    val previewRecipient = settings.recipient.ifBlank {
        defaults.verifiedRecipients.firstOrNull() ?: state.userEmail.ifBlank { "you@inbox.com" }
    }
    val selectedUnsub = UNSUB_OPTIONS.firstOrNull { it.code == settings.listUnsubscribeBehaviour }
        ?: UNSUB_OPTIONS.first()
    val showMailxHeader = !settings.removeHeader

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
                icon = NytheIcons.Tune,
                title = "Mailx Defaults & Shield",
                subtitle = "Live forwarding pipeline, tracker protection & alias defaults",
            )

            // Live Inbox Preview Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .nytheAtelierSurface(
                        tokens = semanticColors.atelier,
                        topRadius = 22.dp,
                        borderColor = if (settings.blockTrackers) {
                            semanticColors.success.copy(alpha = 0.28f)
                        } else {
                            semanticColors.atelier.cardBorder
                        },
                    )
                    .padding(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (settings.blockTrackers) {
                                semanticColors.success.copy(alpha = 0.14f)
                            } else {
                                semanticColors.warning.copy(alpha = 0.14f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (settings.blockTrackers) {
                                    semanticColors.success.copy(alpha = 0.30f)
                                } else {
                                    semanticColors.warning.copy(alpha = 0.30f)
                                },
                            ),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            ) {
                                Icon(
                                    imageVector = NytheIcons.Shield,
                                    contentDescription = null,
                                    tint = if (settings.blockTrackers) semanticColors.success else semanticColors.warning,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = if (settings.blockTrackers) "3 trackers stripped" else "Trackers untouched",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = if (settings.blockTrackers) semanticColors.success else semanticColors.warning,
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = semanticColors.segBg,
                        ) {
                            Text(
                                text = "Unsub → ${selectedUnsub.badgeLabel}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = semanticColors.segFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }

                    // Simulated Mailx forwarding header strip
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = semanticColors.atelier.cardWell,
                        border = BorderStroke(
                            1.dp,
                            if (showMailxHeader) {
                                semanticColors.atelier.cardBorder
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.20f)
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (showMailxHeader) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = buildColoredEmailString(
                                            email = "$previewLocal@$previewDomain",
                                            darkTheme = semanticColors.isDark,
                                            localColor = MaterialTheme.colorScheme.onSurface,
                                            localWeight = FontWeight.Bold,
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (settings.blockTrackers) {
                                        Text(
                                            text = "Report ›",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                Text(
                                    text = buildColoredEmailString(
                                        email = previewRecipient,
                                        darkTheme = semanticColors.isDark,
                                        localColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        localWeight = FontWeight.Medium,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = "Mailx header hidden · Direct body",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "@$previewDomain",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NytheTokens.domainTint(previewDomain, semanticColors.isDark),
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Sender: ${fromNameDraft.trim().ifBlank { "Uses alias name" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "Live preview",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                        )
                    }
                }
            }

            // New Alias Defaults Section
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NytheSectionHeader(title = "New Alias Defaults")

                // Alias Format Boxvi
                NytheConnectedButtonGroup(
                    options = listOf(
                        NytheButtonGroupOption(FfiAliasFormat.WORDS, "Words"),
                        NytheButtonGroupOption(FfiAliasFormat.RANDOM, "Random"),
                        NytheButtonGroupOption(FfiAliasFormat.UUID, "UUID"),
                    ),
                    selected = settings.aliasFormat,
                    onSelect = { onCommand(FfiCommand.UpdateDefaultAliasFormat(it)) },
                    height = 40.dp,
                )

                // Horizontal colored @domain pills
                if (availableDomains.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Default Domain",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            for (dom in availableDomains) {
                                val selected = settings.domain.equals(dom, ignoreCase = true)
                                val domTint = NytheTokens.domainTint(dom, semanticColors.isDark)
                                Surface(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onCommand(FfiCommand.UpdateDefaultDomain(dom))
                                    },
                                    shape = CircleShape,
                                    color = if (selected) domTint.copy(alpha = 0.18f) else semanticColors.atelier.cardBg,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) domTint.copy(alpha = 0.56f) else semanticColors.atelier.cardBorder,
                                    ),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = "@$dom",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                            color = domTint,
                                        )
                                        if (selected) {
                                            Icon(
                                                imageVector = NytheIcons.Check,
                                                contentDescription = "Selected",
                                                tint = domTint,
                                                modifier = Modifier.size(13.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Default Recipient cards with PGP status badge
                if (defaults.verifiedRecipients.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Default Recipient",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .nytheAtelierSurface(
                                    tokens = semanticColors.atelier,
                                    topRadius = 18.dp,
                                ),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                defaults.verifiedRecipients.forEachIndexed { idx, rcp ->
                                    val selected = settings.recipient.equals(rcp, ignoreCase = true)
                                    val recObj = recipientMap[rcp.lowercase()]
                                    val hasPgp = recObj?.hasPgpKey == true && recObj.pgpEnabled
                                    Surface(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onCommand(FfiCommand.UpdateDefaultRecipient(rcp))
                                        },
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                        } else {
                                            Color.Transparent
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                        ) {
                                            Text(
                                                text = buildColoredEmailString(
                                                    email = rcp,
                                                    darkTheme = semanticColors.isDark,
                                                    localColor = MaterialTheme.colorScheme.onSurface,
                                                    localWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontFamily = FontFamily.Monospace,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (hasPgp) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = semanticColors.success.copy(alpha = 0.14f),
                                                ) {
                                                    Text(
                                                        text = "PGP",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                        fontWeight = FontWeight.Bold,
                                                        color = semanticColors.success,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                            if (selected) {
                                                Icon(
                                                    imageVector = NytheIcons.Check,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }
                                    if (idx < defaults.verifiedRecipients.lastIndex) {
                                        HorizontalDivider(color = semanticColors.hairlineBorder)
                                    }
                                }
                            }
                        }
                    }
                }

                // Single-row Default Sender Name with embedded Save pill
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Default Sender Name",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = semanticColors.atelier.cardWell,
                        border = BorderStroke(
                            1.dp,
                            if (fromNameDirty) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            } else {
                                semanticColors.atelier.cardBorder
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.weight(1f),
                            ) {
                                if (fromNameState.text.isEmpty()) {
                                    Text(
                                        text = "Leave blank to use alias name",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    state = fromNameState,
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            Surface(
                                onClick = {
                                    onCommand(FfiCommand.UpdateDefaultFromName(fromNameDraft.trim()))
                                },
                                enabled = fromNameDirty && !state.isBusy,
                                shape = CircleShape,
                                color = if (fromNameDirty) semanticColors.segActiveBg else semanticColors.segBg,
                            ) {
                                Text(
                                    text = "Save",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (fromNameDirty) {
                                        semanticColors.segActiveFg
                                    } else {
                                        semanticColors.segFg.copy(alpha = 0.55f)
                                    },
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Forwarding Shield Section (2-col tactile tiles + smart hint + compact Unsubscribe deck)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NytheSectionHeader(title = "Forwarding Shield")

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ShieldToggleTile(
                        title = "Tracker Shield",
                        stateLabel = if (settings.blockTrackers) "ON" else "OFF",
                        subtitle = if (settings.blockTrackers) "Pixels stripped" else "Disabled",
                        icon = NytheIcons.Shield,
                        active = settings.blockTrackers,
                        activeColor = semanticColors.success,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCommand(FfiCommand.UpdateBlockTrackers(!settings.blockTrackers))
                        },
                        modifier = Modifier.weight(1f),
                    )
                    ShieldToggleTile(
                        title = "Mailx Header",
                        stateLabel = if (showMailxHeader) "SHOWN" else "HIDDEN",
                        subtitle = if (showMailxHeader) "Banner & report" else "Direct body",
                        icon = NytheIcons.MailOutline,
                        active = showMailxHeader,
                        activeColor = MaterialTheme.colorScheme.primary,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCommand(FfiCommand.UpdateRemoveHeader(showMailxHeader))
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                AnimatedVisibility(visible = settings.blockTrackers && settings.removeHeader) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = semanticColors.warningContainer.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, semanticColors.warning.copy(alpha = 0.30f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            Icon(
                                imageVector = NytheIcons.Info,
                                contentDescription = null,
                                tint = semanticColors.warning,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Trackers are still stripped, but the in-email report link is hidden while Mailx Header is off.",
                                style = MaterialTheme.typography.labelSmall,
                                color = semanticColors.warning,
                            )
                        }
                    }
                }

                // Compact 1-tap One-Click Unsubscribe Deck (`0..=4` Mailx API ordinals preserved 100%)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "One-Click Unsubscribe",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        for (opt in UNSUB_OPTIONS) {
                            val selected = settings.listUnsubscribeBehaviour == opt.code
                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onCommand(FfiCommand.UpdateListUnsubscribeBehaviour(opt.code))
                                },
                                shape = CircleShape,
                                color = if (selected) semanticColors.segActiveBg else semanticColors.segBg,
                                border = if (selected) null else BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                            ) {
                                Text(
                                    text = opt.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) semanticColors.segActiveFg else semanticColors.segFg,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }

                    val readoutAccent = when (selectedUnsub.code) {
                        2 -> MaterialTheme.colorScheme.error
                        3, 4 -> semanticColors.shieldBlocked
                        1 -> semanticColors.warning
                        else -> MaterialTheme.colorScheme.primary
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nytheAtelierSurface(
                                tokens = semanticColors.atelier,
                                topRadius = 16.dp,
                                borderColor = readoutAccent.copy(alpha = 0.28f),
                                tintOverlay = readoutAccent.copy(alpha = 0.05f),
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = selectedUnsub.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = readoutAccent,
                            )
                            Text(
                                text = selectedUnsub.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShieldToggleTile(
    title: String,
    stateLabel: String,
    subtitle: String,
    icon: ImageVector,
    active: Boolean,
    activeColor: Color,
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
        label = "shieldTileScale",
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) activeColor.copy(alpha = 0.44f) else semanticColors.atelier.cardBorder,
        animationSpec = tween(160),
        label = "shieldTileBorder",
    )
    val tintOverlay by animateColorAsState(
        targetValue = if (active) activeColor.copy(alpha = if (semanticColors.isDark) 0.11f else 0.08f) else Color.Transparent,
        animationSpec = tween(160),
        label = "shieldTileTint",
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
                .padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) activeColor.copy(alpha = 0.18f) else semanticColors.segBg,
                    modifier = Modifier.size(32.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                Text(
                    text = stateLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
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
