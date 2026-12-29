@file:OptIn(ExperimentalFoundationApi::class)

package dev.nythe.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nythe.app.ui.components.NytheAliasText
import dev.nythe.app.ui.components.NytheConnectedActionButton
import dev.nythe.app.ui.components.NytheConnectedActionRow
import dev.nythe.app.ui.components.NytheMotion
import dev.nythe.app.ui.components.NytheRecessedCopyBar
import dev.nythe.app.ui.components.NytheTelemetryAndHealthBar
import dev.nythe.app.ui.components.nytheAtelierSurface
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheReducedMotion
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.ffi.FfiAliasCardStyle
import dev.nythe.ffi.FfiAliasRow
import kotlinx.coroutines.delay

/**
 * Renders an alias item in any of the 6 approved Nythe Atelier card shapes (Section 6):
 * 1. AirlockKeycard (DEFAULT)
 * 2. SideRailPro
 * 3. SplitCapsule
 * 4. ActionDock
 * 5. Terminal
 * 6. CompactRibbon
 *
 * Enforces mandatory visual rules across all 6 shapes:
 * - Always-colored `@domain`
 * - Zero monogram avatar boxes
 * - Monochrome vector `NytheIcons` only
 * - Flat single-layer pure-AMOLED Atelier surfaces (zero bevels)
 */
@Composable
fun NytheAliasCard(
    alias: FfiAliasRow,
    style: FfiAliasCardStyle,
    showRecessedCopyBar: Boolean,
    showTelemetryBar: Boolean,
    privacyMasked: Boolean,
    isSelectedBulk: Boolean,
    bulkModeActive: Boolean,
    isFullWebSession: Boolean,
    onOpenDetail: () -> Unit,
    onToggleBulk: () -> Unit,
    onCopy: () -> Unit,
    onPauseOrResume: () -> Unit,
    onSendFromAlias: () -> Unit,
    onTogglePin: () -> Unit,
    onRestore: () -> Unit,
    onForget: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayLocal = remember(alias.localPart, alias.maskedEmail, privacyMasked) {
        if (privacyMasked && alias.maskedEmail.contains('@')) {
            alias.maskedEmail.substringBefore('@')
        } else {
            alias.localPart
        }
    }
    val displayNote: String? = remember(alias.note, privacyMasked) {
        when {
            alias.note.isNotBlank() && privacyMasked -> "Hidden note"
            alias.note.isNotBlank() -> alias.note.trim()
            else -> null
        }
    }

    when (style) {
        FfiAliasCardStyle.AIRLOCK_KEYCARD -> AirlockKeycardItem(
            alias = alias,
            displayNote = displayNote,
            displayLocal = displayLocal,
            showRecessedCopyBar = showRecessedCopyBar,
            showTelemetryBar = showTelemetryBar,
            isSelectedBulk = isSelectedBulk,
            bulkModeActive = bulkModeActive,
            isFullWebSession = isFullWebSession,
            onOpenDetail = onOpenDetail,
            onToggleBulk = onToggleBulk,
            onCopy = onCopy,
            onPauseOrResume = onPauseOrResume,
            onSendFromAlias = onSendFromAlias,
            onTogglePin = onTogglePin,
            onRestore = onRestore,
            onForget = onForget,
            modifier = modifier,
        )

        FfiAliasCardStyle.SIDE_RAIL_PRO -> SideRailProItem(
            alias = alias,
            displayNote = displayNote,
            displayLocal = displayLocal,
            showTelemetryBar = showTelemetryBar,
            isSelectedBulk = isSelectedBulk,
            bulkModeActive = bulkModeActive,
            isFullWebSession = isFullWebSession,
            onOpenDetail = onOpenDetail,
            onToggleBulk = onToggleBulk,
            onCopy = onCopy,
            onPauseOrResume = onPauseOrResume,
            onSendFromAlias = onSendFromAlias,
            onRestore = onRestore,
            onForget = onForget,
            modifier = modifier,
        )

        FfiAliasCardStyle.SPLIT_CAPSULE -> SplitCapsuleItem(
            alias = alias,
            displayNote = displayNote,
            displayLocal = displayLocal,
            showTelemetryBar = showTelemetryBar,
            isSelectedBulk = isSelectedBulk,
            bulkModeActive = bulkModeActive,
            isFullWebSession = isFullWebSession,
            onOpenDetail = onOpenDetail,
            onToggleBulk = onToggleBulk,
            onCopy = onCopy,
            onPauseOrResume = onPauseOrResume,
            onSendFromAlias = onSendFromAlias,
            onRestore = onRestore,
            onForget = onForget,
            modifier = modifier,
        )

        FfiAliasCardStyle.ACTION_DOCK -> ActionDockItem(
            alias = alias,
            displayNote = displayNote,
            displayLocal = displayLocal,
            showRecessedCopyBar = showRecessedCopyBar,
            showTelemetryBar = showTelemetryBar,
            isSelectedBulk = isSelectedBulk,
            bulkModeActive = bulkModeActive,
            isFullWebSession = isFullWebSession,
            onOpenDetail = onOpenDetail,
            onToggleBulk = onToggleBulk,
            onCopy = onCopy,
            onPauseOrResume = onPauseOrResume,
            onSendFromAlias = onSendFromAlias,
            onRestore = onRestore,
            onForget = onForget,
            modifier = modifier,
        )

        FfiAliasCardStyle.TERMINAL -> TerminalLedgerItem(
            alias = alias,
            displayNote = displayNote,
            displayLocal = displayLocal,
            showTelemetryBar = showTelemetryBar,
            isSelectedBulk = isSelectedBulk,
            bulkModeActive = bulkModeActive,
            isFullWebSession = isFullWebSession,
            onOpenDetail = onOpenDetail,
            onToggleBulk = onToggleBulk,
            onCopy = onCopy,
            onPauseOrResume = onPauseOrResume,
            onSendFromAlias = onSendFromAlias,
            onRestore = onRestore,
            onForget = onForget,
            modifier = modifier,
        )

        FfiAliasCardStyle.COMPACT_RIBBON -> CompactRibbonItem(
            alias = alias,
            displayNote = displayNote,
            displayLocal = displayLocal,
            showTelemetryBar = showTelemetryBar,
            isSelectedBulk = isSelectedBulk,
            bulkModeActive = bulkModeActive,
            isFullWebSession = isFullWebSession,
            onOpenDetail = onOpenDetail,
            onToggleBulk = onToggleBulk,
            onCopy = onCopy,
            onPauseOrResume = onPauseOrResume,
            onRestore = onRestore,
            onForget = onForget,
            modifier = modifier,
        )
    }
}

@Composable
internal fun aliasStatusSpineColor(alias: FfiAliasRow): Color {
    val semanticColors = LocalNytheSemanticColors.current
    return when {
        alias.deleted || alias.domainIssue -> MaterialTheme.colorScheme.error
        alias.paused -> semanticColors.shieldBlocked
        !alias.enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
        else -> NytheTokens.localLabelColor(alias.labelColor.toInt(), semanticColors.isDark)
            ?: semanticColors.success
    }
}

private fun hasStatusPillsOrTags(alias: FfiAliasRow): Boolean =
    alias.wildcard || alias.paused || alias.deleted || !alias.enabled || alias.domainIssue || alias.labelTags.isNotEmpty()

@Composable
private fun AliasPinIconButton(
    pinned: Boolean,
    onTogglePin: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Surface(
        onClick = onTogglePin,
        shape = CircleShape,
        color = if (pinned) {
            semanticColors.warning.copy(alpha = 0.14f)
        } else {
            Color.Transparent
        },
        modifier = Modifier.size(30.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (pinned) NytheIcons.Star else NytheIcons.StarBorder,
                contentDescription = if (pinned) "Unpin alias" else "Pin alias",
                tint = if (pinned) {
                    semanticColors.warning
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                },
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AliasBadgesAndTagsRow(
    alias: FfiAliasRow,
) {
    val semanticColors = LocalNytheSemanticColors.current
    if (!hasStatusPillsOrTags(alias)) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (alias.wildcard) {
            StatusMiniPill(
                label = "Wildcard",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        if (alias.paused) {
            StatusMiniPill(
                label = "Paused",
                tint = semanticColors.shieldBlocked,
            )
        } else if (alias.deleted) {
            StatusMiniPill(
                label = "Trash",
                tint = MaterialTheme.colorScheme.error,
            )
        } else if (!alias.enabled) {
            StatusMiniPill(
                label = "Off",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (alias.domainIssue) {
            StatusMiniPill(
                label = "DNS",
                tint = MaterialTheme.colorScheme.error,
            )
        }
        if (alias.labelTags.isNotEmpty()) {
            val labelTint = NytheTokens.localLabelColor(alias.labelColor.toInt(), semanticColors.isDark)
                ?: MaterialTheme.colorScheme.primary
            alias.labelTags.take(3).forEach { tag ->
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = labelTint.copy(alpha = 0.13f),
                ) {
                    Text(
                        text = "#$tag",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = labelTint,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AliasIdentityHeaderRow(
    alias: FfiAliasRow,
    displayNote: String,
    isSelectedBulk: Boolean,
    bulkModeActive: Boolean,
    showPinAction: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (bulkModeActive) {
            BulkSelectBadge(selected = isSelectedBulk)
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.weight(1f),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = displayNote,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (alias.enabled && !alias.deleted) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (alias.pinned && !showPinAction) {
                    Icon(
                        imageVector = NytheIcons.Star,
                        contentDescription = "Pinned",
                        tint = semanticColors.warning,
                        modifier = Modifier.size(14.dp),
                    )
                }
                if (alias.wildcard) {
                    StatusMiniPill(
                        label = "Wildcard",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                if (alias.paused) {
                    StatusMiniPill(
                        label = "Paused",
                        tint = semanticColors.shieldBlocked,
                    )
                } else if (alias.deleted) {
                    StatusMiniPill(
                        label = "Trash",
                        tint = MaterialTheme.colorScheme.error,
                    )
                } else if (!alias.enabled) {
                    StatusMiniPill(
                        label = "Off",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (alias.domainIssue) {
                    StatusMiniPill(
                        label = "DNS",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
            if (alias.labelTags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val labelTint = NytheTokens.localLabelColor(alias.labelColor.toInt(), semanticColors.isDark)
                        ?: MaterialTheme.colorScheme.primary
                    alias.labelTags.take(3).forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = labelTint.copy(alpha = 0.13f),
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = labelTint,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
        }
        if (showPinAction && onTogglePin != null && !alias.deleted && !bulkModeActive) {
            AliasPinIconButton(
                pinned = alias.pinned,
                onTogglePin = onTogglePin,
            )
        }
    }
}

@Composable
private fun StatusMiniPill(
    label: String,
    tint: Color,
) {
    Surface(
        shape = CircleShape,
        color = tint.copy(alpha = 0.14f),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = tint,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.5.dp),
        )
    }
}

@Composable
private fun BulkSelectBadge(selected: Boolean) {
    val semanticColors = LocalNytheSemanticColors.current
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        border = BorderStroke(
            width = 1.5.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else semanticColors.atelier.dockBorder,
        ),
        modifier = Modifier.size(22.dp),
    ) {
        if (selected) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = NytheIcons.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun TrashActionStrip(
    alias: FfiAliasRow,
    isFullWebSession: Boolean,
    onRestore: () -> Unit,
    onForget: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val actions = buildList {
        add(
            NytheConnectedActionButton(
                label = "Restore",
                icon = NytheIcons.RestoreFromTrash,
                containerColor = semanticColors.successContainer,
                contentColor = semanticColors.success,
                enabled = isFullWebSession,
                onClick = onRestore,
            ),
        )
        if (alias.canForgetPermanently) {
            add(
                NytheConnectedActionButton(
                    label = "Forget",
                    icon = NytheIcons.DeleteForever,
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.error,
                    enabled = isFullWebSession,
                    onClick = onForget,
                ),
            )
        }
    }
    NytheConnectedActionRow(actions = actions, height = 38.dp)
}

/**
 * Shape 1 (DEFAULT): Airlock Keycard
 * Left vertical status spine + optional note header (omitted cleanly when no note is set)
 * + recessed copy bar + optional color telemetry & health ratio bar + Pause/Send action pills.
 */
@Composable
private fun AirlockKeycardItem(
    alias: FfiAliasRow,
    displayNote: String?,
    displayLocal: String,
    showRecessedCopyBar: Boolean,
    showTelemetryBar: Boolean,
    isSelectedBulk: Boolean,
    bulkModeActive: Boolean,
    isFullWebSession: Boolean,
    onOpenDetail: () -> Unit,
    onToggleBulk: () -> Unit,
    onCopy: () -> Unit,
    onPauseOrResume: () -> Unit,
    onSendFromAlias: () -> Unit,
    onTogglePin: () -> Unit,
    onRestore: () -> Unit,
    onForget: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val haptics = LocalHapticFeedback.current
    val spineColor by animateColorAsState(
        targetValue = aliasStatusSpineColor(alias),
        animationSpec = tween(220),
        label = "airlockSpine",
    )
    val borderColor = if (isSelectedBulk) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    } else {
        Color.Unspecified
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(NytheTokens.CardRadius))
            .nytheAtelierSurface(
                tokens = semanticColors.atelier,
                topRadius = NytheTokens.CardRadius,
                borderColor = borderColor,
                tintOverlay = if (isSelectedBulk) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                } else {
                    Color.Transparent
                },
            )
            .combinedClickable(
                onClick = { if (bulkModeActive) onToggleBulk() else onOpenDetail() },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleBulk()
                },
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .padding(start = 8.dp, top = 12.dp, bottom = 12.dp)
                    .width(3.5.dp)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(spineColor),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 11.dp, end = 13.dp, top = 12.dp, bottom = 12.dp),
            ) {
                if (displayNote != null) {
                    AliasIdentityHeaderRow(
                        alias = alias,
                        displayNote = displayNote,
                        isSelectedBulk = isSelectedBulk,
                        bulkModeActive = bulkModeActive,
                        showPinAction = true,
                        onTogglePin = onTogglePin,
                    )
                    if (showRecessedCopyBar) {
                        NytheRecessedCopyBar(
                            localPart = displayLocal,
                            domain = alias.domain,
                            enabled = alias.enabled && !alias.deleted,
                            isWildcard = alias.wildcard,
                            onCopy = onCopy,
                        )
                    } else {
                        NytheAliasText(
                            localPart = displayLocal,
                            domain = alias.domain,
                            enabled = alias.enabled && !alias.deleted,
                            isWildcard = alias.wildcard,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (bulkModeActive) {
                            BulkSelectBadge(selected = isSelectedBulk)
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            if (showRecessedCopyBar) {
                                NytheRecessedCopyBar(
                                    localPart = displayLocal,
                                    domain = alias.domain,
                                    enabled = alias.enabled && !alias.deleted,
                                    isWildcard = alias.wildcard,
                                    onCopy = onCopy,
                                )
                            } else {
                                NytheAliasText(
                                    localPart = displayLocal,
                                    domain = alias.domain,
                                    enabled = alias.enabled && !alias.deleted,
                                    isWildcard = alias.wildcard,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                        }
                        if (!alias.deleted && !bulkModeActive) {
                            AliasPinIconButton(
                                pinned = alias.pinned,
                                onTogglePin = onTogglePin,
                            )
                        }
                    }
                    AliasBadgesAndTagsRow(alias = alias)
                }

                if (showTelemetryBar) {
                    NytheTelemetryAndHealthBar(
                        forwards = alias.forwards,
                        blocks = alias.blocks,
                        sentAndReplies = alias.sends + alias.replies,
                    )
                }

                if (!bulkModeActive) {
                    if (alias.deleted) {
                        TrashActionStrip(
                            alias = alias,
                            isFullWebSession = isFullWebSession,
                            onRestore = onRestore,
                            onForget = onForget,
                        )
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            MiniAtelierPill(
                                label = if (alias.paused) "Resume" else "Pause",
                                icon = if (alias.paused) NytheIcons.PlayCircle else NytheIcons.PauseCircle,
                                tint = if (alias.paused) semanticColors.success else semanticColors.shieldBlocked,
                                containerColor = if (alias.paused) {
                                    semanticColors.successContainer.copy(alpha = 0.65f)
                                } else {
                                    semanticColors.segBg
                                },
                                onClick = onPauseOrResume,
                                modifier = Modifier.weight(1f),
                            )
                            MiniAtelierPill(
                                label = "Send",
                                icon = NytheIcons.Send,
                                tint = semanticColors.segFg,
                                containerColor = semanticColors.segBg,
                                onClick = onSendFromAlias,
                                modifier = Modifier.weight(1f),
                            )
                            if (!showRecessedCopyBar) {
                                MiniAtelierPill(
                                    label = "Copy",
                                    icon = NytheIcons.ContentCopy,
                                    tint = MaterialTheme.colorScheme.primary,
                                    containerColor = semanticColors.segBg,
                                    onClick = onCopy,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Shape 2: Side Rail Pro
 * Full-height dedicated copy rail on the right + telemetry & quick actions on the left.
 */
@Composable
private fun SideRailProItem(
    alias: FfiAliasRow,
    displayNote: String?,
    displayLocal: String,
    showTelemetryBar: Boolean,
    isSelectedBulk: Boolean,
    bulkModeActive: Boolean,
    isFullWebSession: Boolean,
    onOpenDetail: () -> Unit,
    onToggleBulk: () -> Unit,
    onCopy: () -> Unit,
    onPauseOrResume: () -> Unit,
    onSendFromAlias: () -> Unit,
    onRestore: () -> Unit,
    onForget: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val haptics = LocalHapticFeedback.current
    var copied by remember(alias.id) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1200)
            copied = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(NytheTokens.CardRadius))
            .nytheAtelierSurface(
                tokens = semanticColors.atelier,
                topRadius = NytheTokens.CardRadius,
                borderColor = if (isSelectedBulk) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else Color.Unspecified,
                tintOverlay = if (isSelectedBulk) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else Color.Transparent,
            )
            .combinedClickable(
                onClick = { if (bulkModeActive) onToggleBulk() else onOpenDetail() },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleBulk()
                },
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 13.dp, vertical = 12.dp),
            ) {
                if (displayNote != null) {
                    AliasIdentityHeaderRow(
                        alias = alias,
                        displayNote = displayNote,
                        isSelectedBulk = isSelectedBulk,
                        bulkModeActive = bulkModeActive,
                    )
                    NytheAliasText(
                        localPart = displayLocal,
                        domain = alias.domain,
                        enabled = alias.enabled && !alias.deleted,
                        isWildcard = alias.wildcard,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (bulkModeActive) {
                            BulkSelectBadge(selected = isSelectedBulk)
                        }
                        NytheAliasText(
                            localPart = displayLocal,
                            domain = alias.domain,
                            enabled = alias.enabled && !alias.deleted,
                            isWildcard = alias.wildcard,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                        if (alias.pinned) {
                            Icon(
                                imageVector = NytheIcons.Star,
                                contentDescription = "Pinned",
                                tint = semanticColors.warning,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    AliasBadgesAndTagsRow(alias = alias)
                }
                if (showTelemetryBar) {
                    NytheTelemetryAndHealthBar(
                        forwards = alias.forwards,
                        blocks = alias.blocks,
                        sentAndReplies = alias.sends + alias.replies,
                    )
                }
                if (!bulkModeActive) {
                    if (alias.deleted) {
                        TrashActionStrip(alias, isFullWebSession, onRestore, onForget)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MiniAtelierPill(
                                label = if (alias.paused) "Resume" else "Pause",
                                icon = if (alias.paused) NytheIcons.PlayCircle else NytheIcons.PauseCircle,
                                tint = if (alias.paused) semanticColors.success else semanticColors.shieldBlocked,
                                containerColor = semanticColors.segBg,
                                onClick = onPauseOrResume,
                            )
                            MiniAtelierPill(
                                label = "Send",
                                icon = NytheIcons.Send,
                                tint = semanticColors.segFg,
                                containerColor = semanticColors.segBg,
                                onClick = onSendFromAlias,
                            )
                        }
                    }
                }
            }

            // Full-height right copy rail
            if (!bulkModeActive && !alias.deleted) {
                val railBg by animateColorAsState(
                    targetValue = if (copied) semanticColors.successContainer else semanticColors.atelier.cardWell,
                    animationSpec = tween(160),
                    label = "sideRailBg",
                )
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        copied = true
                        onCopy()
                    },
                    color = railBg,
                    modifier = Modifier
                        .width(48.dp)
                        .fillMaxHeight(),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (copied) NytheIcons.Check else NytheIcons.ContentCopy,
                            contentDescription = "Copy alias",
                            tint = if (copied) semanticColors.success else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Shape 3: Split Capsule
 * Dual interlocking plates: upper identity/stats deck + 3.dp micro-seam + lower copy pill & pause orb.
 */
@Composable
private fun SplitCapsuleItem(
    alias: FfiAliasRow,
    displayNote: String?,
    displayLocal: String,
    showTelemetryBar: Boolean,
    isSelectedBulk: Boolean,
    bulkModeActive: Boolean,
    isFullWebSession: Boolean,
    onOpenDetail: () -> Unit,
    onToggleBulk: () -> Unit,
    onCopy: () -> Unit,
    onPauseOrResume: () -> Unit,
    onSendFromAlias: () -> Unit,
    onRestore: () -> Unit,
    onForget: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val haptics = LocalHapticFeedback.current
    val border = if (isSelectedBulk) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else Color.Unspecified

    Column(
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        // Upper identity + stats deck
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 10.dp, bottomEnd = 10.dp))
                .nytheAtelierSurface(
                    tokens = semanticColors.atelier,
                    topRadius = 22.dp,
                    bottomRadius = 10.dp,
                    borderColor = border,
                    tintOverlay = if (isSelectedBulk) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else Color.Transparent,
                )
                .combinedClickable(
                    onClick = { if (bulkModeActive) onToggleBulk() else onOpenDetail() },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleBulk()
                    },
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                if (displayNote != null) {
                    AliasIdentityHeaderRow(
                        alias = alias,
                        displayNote = displayNote,
                        isSelectedBulk = isSelectedBulk,
                        bulkModeActive = bulkModeActive,
                    )
                    NytheAliasText(
                        localPart = displayLocal,
                        domain = alias.domain,
                        enabled = alias.enabled && !alias.deleted,
                        isWildcard = alias.wildcard,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (bulkModeActive) {
                            BulkSelectBadge(selected = isSelectedBulk)
                        }
                        NytheAliasText(
                            localPart = displayLocal,
                            domain = alias.domain,
                            enabled = alias.enabled && !alias.deleted,
                            isWildcard = alias.wildcard,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                        if (alias.pinned) {
                            Icon(
                                imageVector = NytheIcons.Star,
                                contentDescription = "Pinned",
                                tint = semanticColors.warning,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    AliasBadgesAndTagsRow(alias = alias)
                }
                if (showTelemetryBar) {
                    NytheTelemetryAndHealthBar(
                        forwards = alias.forwards,
                        blocks = alias.blocks,
                        sentAndReplies = alias.sends + alias.replies,
                    )
                }
            }
        }

        // Lower interlocking capsule deck
        if (!bulkModeActive) {
            if (alias.deleted) {
                TrashActionStrip(alias, isFullWebSession, onRestore, onForget)
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                ) {
                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCopy()
                        },
                        shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 20.dp, bottomEnd = 10.dp),
                        color = semanticColors.atelier.cardWell,
                        border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        ) {
                            Icon(
                                imageVector = NytheIcons.ContentCopy,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Copy Address",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Surface(
                        onClick = onSendFromAlias,
                        shape = RoundedCornerShape(10.dp),
                        color = semanticColors.segBg,
                        modifier = Modifier
                            .width(46.dp)
                            .fillMaxHeight(),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = NytheIcons.Send,
                                contentDescription = "Send from alias",
                                tint = semanticColors.segFg,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Surface(
                        onClick = onPauseOrResume,
                        shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 10.dp, bottomEnd = 20.dp),
                        color = if (alias.paused) semanticColors.successContainer else semanticColors.segBg,
                        modifier = Modifier
                            .width(46.dp)
                            .fillMaxHeight(),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (alias.paused) NytheIcons.PlayCircle else NytheIcons.PauseCircle,
                                contentDescription = if (alias.paused) "Resume" else "Pause",
                                tint = if (alias.paused) semanticColors.success else semanticColors.shieldBlocked,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Shape 4: Action Dock
 * Identity + optional recessed copy bar & telemetry above a Boxvi connected 3-action bottom bar.
 */
@Composable
private fun ActionDockItem(
    alias: FfiAliasRow,
    displayNote: String?,
    displayLocal: String,
    showRecessedCopyBar: Boolean,
    showTelemetryBar: Boolean,
    isSelectedBulk: Boolean,
    bulkModeActive: Boolean,
    isFullWebSession: Boolean,
    onOpenDetail: () -> Unit,
    onToggleBulk: () -> Unit,
    onCopy: () -> Unit,
    onPauseOrResume: () -> Unit,
    onSendFromAlias: () -> Unit,
    onRestore: () -> Unit,
    onForget: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val haptics = LocalHapticFeedback.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(NytheTokens.CardRadius))
            .nytheAtelierSurface(
                tokens = semanticColors.atelier,
                topRadius = NytheTokens.CardRadius,
                borderColor = if (isSelectedBulk) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else Color.Unspecified,
                tintOverlay = if (isSelectedBulk) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else Color.Transparent,
            )
            .combinedClickable(
                onClick = { if (bulkModeActive) onToggleBulk() else onOpenDetail() },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleBulk()
                },
            )
            .padding(13.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            if (displayNote != null) {
                AliasIdentityHeaderRow(
                    alias = alias,
                    displayNote = displayNote,
                    isSelectedBulk = isSelectedBulk,
                    bulkModeActive = bulkModeActive,
                )
                if (showRecessedCopyBar) {
                    NytheRecessedCopyBar(
                        localPart = displayLocal,
                        domain = alias.domain,
                        enabled = alias.enabled && !alias.deleted,
                        isWildcard = alias.wildcard,
                        onCopy = onCopy,
                        compact = true,
                    )
                } else {
                    NytheAliasText(
                        localPart = displayLocal,
                        domain = alias.domain,
                        enabled = alias.enabled && !alias.deleted,
                        isWildcard = alias.wildcard,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (bulkModeActive) {
                        BulkSelectBadge(selected = isSelectedBulk)
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        if (showRecessedCopyBar) {
                            NytheRecessedCopyBar(
                                localPart = displayLocal,
                                domain = alias.domain,
                                enabled = alias.enabled && !alias.deleted,
                                isWildcard = alias.wildcard,
                                onCopy = onCopy,
                                compact = true,
                            )
                        } else {
                            NytheAliasText(
                                localPart = displayLocal,
                                domain = alias.domain,
                                enabled = alias.enabled && !alias.deleted,
                                isWildcard = alias.wildcard,
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }
                    if (alias.pinned) {
                        Icon(
                            imageVector = NytheIcons.Star,
                            contentDescription = "Pinned",
                            tint = semanticColors.warning,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                AliasBadgesAndTagsRow(alias = alias)
            }
            if (showTelemetryBar) {
                NytheTelemetryAndHealthBar(
                    forwards = alias.forwards,
                    blocks = alias.blocks,
                    sentAndReplies = alias.sends + alias.replies,
                )
            }
            if (!bulkModeActive) {
                if (alias.deleted) {
                    TrashActionStrip(alias, isFullWebSession, onRestore, onForget)
                } else {
                    NytheConnectedActionRow(
                        height = 38.dp,
                        actions = listOf(
                            NytheConnectedActionButton(
                                label = if (alias.paused) "Resume" else "Pause",
                                icon = if (alias.paused) NytheIcons.PlayCircle else NytheIcons.PauseCircle,
                                containerColor = if (alias.paused) semanticColors.successContainer else semanticColors.segBg,
                                contentColor = if (alias.paused) semanticColors.success else semanticColors.shieldBlocked,
                                onClick = onPauseOrResume,
                            ),
                            NytheConnectedActionButton(
                                label = "Send",
                                icon = NytheIcons.Send,
                                onClick = onSendFromAlias,
                            ),
                            NytheConnectedActionButton(
                                label = "Copy",
                                icon = NytheIcons.ContentCopy,
                                containerColor = semanticColors.segActiveBg,
                                contentColor = semanticColors.segActiveFg,
                                onClick = onCopy,
                            ),
                        ),
                    )
                }
            }
        }
    }
}

/**
 * Shape 5: Terminal
 * Clean monospace key/value ledger with always-colored `@domain`.
 */
@Composable
private fun TerminalLedgerItem(
    alias: FfiAliasRow,
    displayNote: String?,
    displayLocal: String,
    showTelemetryBar: Boolean,
    isSelectedBulk: Boolean,
    bulkModeActive: Boolean,
    isFullWebSession: Boolean,
    onOpenDetail: () -> Unit,
    onToggleBulk: () -> Unit,
    onCopy: () -> Unit,
    onPauseOrResume: () -> Unit,
    onSendFromAlias: () -> Unit,
    onRestore: () -> Unit,
    onForget: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val haptics = LocalHapticFeedback.current
    val statusText = when {
        alias.deleted -> "TRASH"
        alias.paused -> "PAUSED"
        !alias.enabled -> "DISABLED"
        else -> "ACTIVE"
    }
    val statusColor = aliasStatusSpineColor(alias)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .nytheAtelierSurface(
                tokens = semanticColors.atelier,
                topRadius = 16.dp,
                borderColor = if (isSelectedBulk) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else Color.Unspecified,
                fillOverride = semanticColors.atelier.cardWell,
            )
            .combinedClickable(
                onClick = { if (bulkModeActive) onToggleBulk() else onOpenDetail() },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleBulk()
                },
            )
            .padding(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (displayNote != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        if (bulkModeActive) BulkSelectBadge(isSelectedBulk)
                        Text(
                            text = "> $displayNote",
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "[$statusText]",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "ADDR",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    NytheAliasText(
                        localPart = displayLocal,
                        domain = alias.domain,
                        enabled = alias.enabled && !alias.deleted,
                        isWildcard = alias.wildcard,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (bulkModeActive) BulkSelectBadge(isSelectedBulk)
                    Text(
                        text = ">",
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    NytheAliasText(
                        localPart = displayLocal,
                        domain = alias.domain,
                        enabled = alias.enabled && !alias.deleted,
                        isWildcard = alias.wildcard,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "[$statusText]",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                    )
                }
            }
            if (showTelemetryBar) {
                NytheTelemetryAndHealthBar(
                    forwards = alias.forwards,
                    blocks = alias.blocks,
                    sentAndReplies = alias.sends + alias.replies,
                )
            }
            if (!bulkModeActive) {
                if (alias.deleted) {
                    TrashActionStrip(alias, isFullWebSession, onRestore, onForget)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MiniAtelierPill("Copy", NytheIcons.ContentCopy, MaterialTheme.colorScheme.primary, semanticColors.segBg, onCopy)
                        MiniAtelierPill(
                            if (alias.paused) "Resume" else "Pause",
                            if (alias.paused) NytheIcons.PlayCircle else NytheIcons.PauseCircle,
                            if (alias.paused) semanticColors.success else semanticColors.shieldBlocked,
                            semanticColors.segBg,
                            onPauseOrResume,
                        )
                        MiniAtelierPill("Send", NytheIcons.Send, semanticColors.segFg, semanticColors.segBg, onSendFromAlias)
                    }
                }
            }
        }
    }
}

/**
 * Shape 6: Compact Ribbon
 * High-density layout for large alias vaults (omits duplicate note row when no note is set).
 */
@Composable
private fun CompactRibbonItem(
    alias: FfiAliasRow,
    displayNote: String?,
    displayLocal: String,
    showTelemetryBar: Boolean,
    isSelectedBulk: Boolean,
    bulkModeActive: Boolean,
    isFullWebSession: Boolean,
    onOpenDetail: () -> Unit,
    onToggleBulk: () -> Unit,
    onCopy: () -> Unit,
    onPauseOrResume: () -> Unit,
    onRestore: () -> Unit,
    onForget: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val haptics = LocalHapticFeedback.current
    val dotColor = aliasStatusSpineColor(alias)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(NytheTokens.CompactCardRadius))
            .nytheAtelierSurface(
                tokens = semanticColors.atelier,
                topRadius = NytheTokens.CompactCardRadius,
                borderColor = if (isSelectedBulk) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else Color.Unspecified,
                tintOverlay = if (isSelectedBulk) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else Color.Transparent,
            )
            .combinedClickable(
                onClick = { if (bulkModeActive) onToggleBulk() else onOpenDetail() },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleBulk()
                },
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (bulkModeActive) {
                BulkSelectBadge(isSelectedBulk)
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (displayNote != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = displayNote,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (alias.pinned) {
                            Icon(
                                imageVector = NytheIcons.Star,
                                contentDescription = "Pinned",
                                tint = semanticColors.warning,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                        if (showTelemetryBar && (alias.forwards > 0L || alias.blocks > 0L)) {
                            Text(
                                text = "${alias.forwards}/${alias.blocks}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    NytheAliasText(
                        localPart = displayLocal,
                        domain = alias.domain,
                        enabled = alias.enabled && !alias.deleted,
                        isWildcard = alias.wildcard,
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        NytheAliasText(
                            localPart = displayLocal,
                            domain = alias.domain,
                            enabled = alias.enabled && !alias.deleted,
                            isWildcard = alias.wildcard,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (alias.pinned) {
                            Icon(
                                imageVector = NytheIcons.Star,
                                contentDescription = "Pinned",
                                tint = semanticColors.warning,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                        if (showTelemetryBar && (alias.forwards > 0L || alias.blocks > 0L)) {
                            Text(
                                text = "${alias.forwards}/${alias.blocks}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (!bulkModeActive) {
                if (alias.deleted) {
                    Surface(
                        onClick = onRestore,
                        enabled = isFullWebSession,
                        shape = CircleShape,
                        color = semanticColors.successContainer,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = NytheIcons.RestoreFromTrash,
                                contentDescription = "Restore",
                                tint = semanticColors.success,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    if (alias.canForgetPermanently) {
                        Surface(
                            onClick = onForget,
                            enabled = isFullWebSession,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = NytheIcons.DeleteForever,
                                    contentDescription = "Forget",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        onClick = onPauseOrResume,
                        shape = CircleShape,
                        color = semanticColors.segBg,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (alias.paused) NytheIcons.PlayCircle else NytheIcons.PauseCircle,
                                contentDescription = if (alias.paused) "Resume" else "Pause",
                                tint = if (alias.paused) semanticColors.success else semanticColors.shieldBlocked,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCopy()
                        },
                        shape = CircleShape,
                        color = semanticColors.atelier.cardWell,
                        border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = NytheIcons.ContentCopy,
                                contentDescription = "Copy alias",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniAtelierPill(
    label: String,
    icon: ImageVector,
    tint: Color,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalNytheReducedMotion.current
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.95f else 1f,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "miniPillScale",
    )
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        modifier = modifier
            .height(34.dp)
            .scale(scale),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
