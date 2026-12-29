@file:OptIn(ExperimentalLayoutApi::class)

package dev.nythe.app.ui.screens

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nythe.app.ui.components.NytheAliasText
import dev.nythe.app.ui.components.NytheButtonGroupOption
import dev.nythe.app.ui.components.NytheConnectedActionButton
import dev.nythe.app.ui.components.NytheConnectedActionRow
import dev.nythe.app.ui.components.NytheConnectedButtonGroup
import dev.nythe.app.ui.components.NytheHealthRatioBar
import dev.nythe.app.ui.components.NythePullToRefreshBox
import dev.nythe.app.ui.components.NytheSectionHeader
import dev.nythe.app.ui.components.NytheSplitButton
import dev.nythe.app.ui.components.NytheSwitch
import dev.nythe.app.ui.components.SplitMenuEntry
import dev.nythe.app.ui.components.nytheAtelierSurface
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.app.ui.theme.buildColoredEmailString
import dev.nythe.ffi.FfiAliasContact
import dev.nythe.ffi.FfiAliasRow
import dev.nythe.ffi.FfiAppSnapshot
import dev.nythe.ffi.FfiCommand
import dev.nythe.ffi.FfiDeliveryLog
import dev.nythe.ffi.FfiPauseUnit
import dev.nythe.ffi.FfiSessionKind
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private enum class AliasDetailTab { ROUTING, CONTACTS, ACTIVITY }

/**
 * Redesigned Alias Detail Screen (Section 4, 22, 30.6):
 * - Native PredictiveBackHandler with gentle depth scale feedback.
 * - Top bar: Back · Interactive Status Pill (monochrome icons) · Pin (NO QR, NO top Delete).
 * - Address Identity Hero + Boxvi connected `Send · Copy · Pause ▾` bar.
 * - Compact 4-metric Activity Strip (`Forwarded · Blocked · Sent · Replied`) + Health Ratio Bar.
 * - Boxvi 3-tab sub-view (`Routing | Contacts | Activity`):
 *   - Routing: auto-saving forwarding & recipients, ONE unified `Details & Labels` card
 *     (Note + Sender Name + single-row 8-dot color picker + full-width Add Tag row),
 *     single Save bar only when text changes, and bottom Move to Trash -> SmartDeleteAliasSheet.
 */
@Composable
fun AliasDetailScreen(
    alias: FfiAliasRow,
    state: FfiAppSnapshot,
    onCommand: (FfiCommand) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val semanticColors = LocalNytheSemanticColors.current
    val haptics = LocalHapticFeedback.current
    val isFullWeb = state.sessionKind == FfiSessionKind.FULL_WEB
    val privacyMasked = state.uiPrefs.privacyMaskEnabled

    var backProgress by remember { mutableFloatStateOf(0f) }
    PredictiveBackHandler { progressFlow ->
        try {
            progressFlow.collect { event ->
                backProgress = event.progress
            }
            backProgress = 0f
            onCommand(FfiCommand.CloseAliasDetail)
        } catch (_: CancellationException) {
            backProgress = 0f
        }
    }

    var activeTab by remember(alias.id) { mutableStateOf(AliasDetailTab.ROUTING) }
    var showSendSheet by remember { mutableStateOf(false) }
    var sendInitialTarget by remember { mutableStateOf("") }
    var sendInitialName by remember { mutableStateOf("") }
    var showPauseSheet by remember { mutableStateOf(false) }
    var showDeleteSheet by remember { mutableStateOf(false) }
    var justCopied by remember(alias.id) { mutableStateOf(false) }

    LaunchedEffect(justCopied) {
        if (justCopied) {
            delay(1300)
            justCopied = false
        }
    }

    // Editable text fields (single Save bar appears only when modified)
    var noteDraft by remember(alias.id, alias.note) { mutableStateOf(alias.note) }
    var fromNameDraft by remember(alias.id, alias.fromName) { mutableStateOf(alias.fromName) }
    val textFieldsDirty = noteDraft.trim() != alias.note.trim() || fromNameDraft.trim() != alias.fromName.trim()

    // Local label state (auto-saved immediately on tap)
    var selectedColorIdx by remember(alias.id, alias.labelColor) { mutableIntStateOf(alias.labelColor.toInt()) }
    var tags by remember(alias.id, alias.labelTags) { mutableStateOf(alias.labelTags) }
    var tagDraft by remember(alias.id) { mutableStateOf("") }

    val availableRecipients = remember(state.defaults.verifiedRecipients, state.defaults.defaultRecipient, alias.recipients) {
        buildSet {
            state.defaults.verifiedRecipients.forEach { if (it.isNotBlank()) add(it.trim()) }
            if (state.defaults.defaultRecipient.isNotBlank()) add(state.defaults.defaultRecipient.trim())
            alias.recipients.split(',').forEach { if (it.isNotBlank()) add(it.trim()) }
        }.toList()
    }
    val currentRecipientsSet = remember(alias.recipients) {
        alias.recipients.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }
    val pgpEmails = remember(state.recipients) {
        state.recipients.filter { it.hasPgpKey && it.pgpEnabled }.map { it.email.lowercase() }.toSet()
    }

    val aliasContacts = remember(state.aliasContacts, alias.id) {
        state.aliasContacts.filter { it.aliasId == alias.id }
    }
    val aliasLogs = remember(state.deliveryLogs, alias.email) {
        state.deliveryLogs.filter {
            it.from.contains(alias.email, ignoreCase = true) ||
                it.destination.contains(alias.email, ignoreCase = true) ||
                it.message.contains(alias.email, ignoreCase = true)
        }
    }

    fun copyText(text: String, toast: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText("Nythe alias", text).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                description.extras = PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
        }
        cm.setPrimaryClip(clip)
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        justCopied = true
        onShowMessage(toast)
    }

    fun persistRecipients(nextSet: Set<String>) {
        if (nextSet.isEmpty()) return
        onCommand(
            FfiCommand.EditAlias(
                aliasId = alias.id,
                description = noteDraft.trim(),
                enabled = alias.enabled,
                recipients = nextSet.joinToString(","),
                fromName = fromNameDraft.trim(),
            ),
        )
    }

    fun persistLabel(colorIdx: Int = selectedColorIdx, nextTags: List<String> = tags) {
        selectedColorIdx = colorIdx
        tags = nextTags
        onCommand(
            FfiCommand.SetAliasLabel(
                aliasId = alias.id,
                colorIndex = colorIdx.coerceIn(0, 8).toUByte(),
                tags = nextTags,
            ),
        )
    }

    val displayLocal = if (privacyMasked && alias.maskedEmail.contains('@')) {
        alias.maskedEmail.substringBefore('@')
    } else {
        alias.localPart
    }

    val statusColor = aliasStatusSpineColor(alias)
    val statusText = when {
        alias.deleted -> "In Trash"
        alias.paused -> "Paused"
        !alias.enabled -> "Disabled"
        else -> "Active"
    }
    val statusIcon = when {
        alias.deleted -> NytheIcons.Delete
        alias.paused -> NytheIcons.PauseCircle
        !alias.enabled -> NytheIcons.Block
        else -> NytheIcons.CheckCircle
    }

    val totalFwdBlk = alias.forwards + alias.blocks
    val cleanPct = if (totalFwdBlk > 0L) ((alias.forwards.toDouble() / totalFwdBlk.toDouble()) * 100.0).roundToInt() else 100

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = semanticColors.atelier.cardWell,
        unfocusedContainerColor = semanticColors.atelier.cardWell,
        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
        unfocusedBorderColor = semanticColors.atelier.cardBorder,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .graphicsLayer {
                val s = 1f - (backProgress * 0.05f)
                scaleX = s
                scaleY = s
                translationX = backProgress * 28f
            },
    ) {
        // Top Bar: Back · Interactive Status Pill · Pin (NO QR, NO top Delete)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Surface(
                onClick = { onCommand(FfiCommand.CloseAliasDetail) },
                shape = CircleShape,
                color = semanticColors.segBg,
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = NytheIcons.ArrowBack,
                        contentDescription = "Back",
                        tint = semanticColors.segFg,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            // Interactive Status Pill
            Surface(
                onClick = {
                    if (!alias.deleted) {
                        if (alias.paused) {
                            onCommand(FfiCommand.UnpauseAlias(alias.id))
                        } else {
                            onCommand(FfiCommand.ToggleAliasEnabled(alias.id))
                        }
                    }
                },
                shape = CircleShape,
                color = statusColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.34f)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            if (!alias.deleted) {
                Surface(
                    onClick = { onCommand(FfiCommand.ToggleAliasPinned(alias.id)) },
                    shape = CircleShape,
                    color = if (alias.pinned) semanticColors.warningContainer else semanticColors.segBg,
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (alias.pinned) NytheIcons.Star else NytheIcons.StarBorder,
                            contentDescription = if (alias.pinned) "Unpin" else "Pin",
                            tint = if (alias.pinned) semanticColors.warning else semanticColors.segFg,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            } else {
                Spacer(Modifier.size(38.dp))
            }
        }

        NythePullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { onCommand(FfiCommand.RefreshAlias(alias.id)) },
            modifier = Modifier.weight(1f),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
            ) {
                // 1. Address Identity Hero + Boxvi 3-Action Bar
                item(key = "detail_hero", contentType = "detail_hero") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(NytheTokens.HeroCardRadius))
                            .nytheAtelierSurface(
                                tokens = semanticColors.atelier,
                                topRadius = NytheTokens.HeroCardRadius,
                            )
                            .padding(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (alias.note.isNotBlank() && !privacyMasked) {
                                Text(
                                    text = alias.note.trim(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            NytheAliasText(
                                localPart = displayLocal,
                                domain = alias.domain,
                                enabled = alias.enabled && !alias.deleted,
                                isWildcard = alias.wildcard,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 2,
                            )
                            if (alias.paused && alias.pausedUntilIso.isNotBlank()) {
                                Text(
                                    text = "Paused until ${alias.pausedUntilIso.take(16).replace('T', ' ')} UTC",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = semanticColors.shieldBlocked,
                                )
                            }

                            if (alias.deleted) {
                                NytheConnectedActionRow(
                                    height = 44.dp,
                                    actions = buildList {
                                        add(
                                            NytheConnectedActionButton(
                                                label = "Restore Alias",
                                                icon = NytheIcons.RestoreFromTrash,
                                                containerColor = semanticColors.successContainer,
                                                contentColor = semanticColors.success,
                                                enabled = isFullWeb,
                                                onClick = { onCommand(FfiCommand.RestoreAlias(alias.id)) },
                                            ),
                                        )
                                        if (alias.canForgetPermanently) {
                                            add(
                                                NytheConnectedActionButton(
                                                    label = "Forget",
                                                    icon = NytheIcons.DeleteForever,
                                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                                    contentColor = MaterialTheme.colorScheme.error,
                                                    enabled = isFullWeb,
                                                    onClick = { onCommand(FfiCommand.ForgetAliasPermanently(alias.id)) },
                                                ),
                                            )
                                        }
                                    },
                                )
                            } else {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    NytheConnectedActionRow(
                                        height = 44.dp,
                                        modifier = Modifier.weight(1.35f),
                                        actions = listOf(
                                            NytheConnectedActionButton(
                                                label = "Send",
                                                icon = NytheIcons.Send,
                                                onClick = {
                                                    sendInitialTarget = ""
                                                    sendInitialName = ""
                                                    showSendSheet = true
                                                },
                                            ),
                                            NytheConnectedActionButton(
                                                label = if (justCopied) "Copied" else "Copy",
                                                icon = if (justCopied) NytheIcons.Check else NytheIcons.ContentCopy,
                                                containerColor = if (justCopied) semanticColors.successContainer else semanticColors.segActiveBg,
                                                contentColor = if (justCopied) semanticColors.success else semanticColors.segActiveFg,
                                                onClick = { copyText(alias.email, "Copied ${alias.email}") },
                                            ),
                                        ),
                                    )
                                    NytheSplitButton(
                                        label = if (alias.paused) "Resume" else "Pause",
                                        icon = if (alias.paused) NytheIcons.PlayCircle else NytheIcons.PauseCircle,
                                        containerColor = if (alias.paused) semanticColors.successContainer else semanticColors.segBg,
                                        contentColor = if (alias.paused) semanticColors.success else semanticColors.shieldBlocked,
                                        onPrimaryClick = {
                                            if (alias.paused) {
                                                onCommand(FfiCommand.UnpauseAlias(alias.id))
                                            } else {
                                                showPauseSheet = true
                                            }
                                        },
                                        menuEntries = listOf(
                                            SplitMenuEntry("Pause 1 hour") {
                                                onCommand(FfiCommand.PauseAlias(alias.id, 1u, FfiPauseUnit.HOURS))
                                            },
                                            SplitMenuEntry("Pause 24 hours") {
                                                onCommand(FfiCommand.PauseAlias(alias.id, 1u, FfiPauseUnit.DAYS))
                                            },
                                            SplitMenuEntry("Pause 3 days") {
                                                onCommand(FfiCommand.PauseAlias(alias.id, 3u, FfiPauseUnit.DAYS))
                                            },
                                            SplitMenuEntry("Custom duration…") {
                                                showPauseSheet = true
                                            },
                                        ),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Compact 4-Metric Activity Strip + Delivery Health Bar
                item(key = "detail_metrics", contentType = "detail_metrics") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .nytheAtelierSurface(tokens = semanticColors.atelier, topRadius = 20.dp)
                            .padding(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                DetailMetricCell("Forwarded", alias.forwards, semanticColors.success, Modifier.weight(1f))
                                DetailMetricCell("Blocked", alias.blocks, semanticColors.shieldBlocked, Modifier.weight(1f))
                                DetailMetricCell("Sent", alias.sends, semanticColors.sent, Modifier.weight(1f))
                                DetailMetricCell("Replied", alias.replies, semanticColors.replied, Modifier.weight(1f))
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = if (totalFwdBlk > 0L) "$cleanPct% clean delivery" else "No traffic recorded yet",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (alias.blocks > 0L) {
                                    Text(
                                        text = "${alias.blocks} blocked",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = semanticColors.shieldBlocked,
                                    )
                                }
                            }
                            if (totalFwdBlk > 0L) {
                                NytheHealthRatioBar(
                                    cleanRatio = (alias.forwards.toFloat() / totalFwdBlk.toFloat()).coerceIn(0f, 1f),
                                    hasBlocks = alias.blocks > 0L,
                                    height = 4.dp,
                                )
                            }
                        }
                    }
                }

                // 3. Boxvi Connected 3-Tab Sub-View (Routing | Contacts | Activity)
                item(key = "detail_tabs", contentType = "detail_tabs") {
                    NytheConnectedButtonGroup(
                        options = listOf(
                            NytheButtonGroupOption(AliasDetailTab.ROUTING, "Routing"),
                            NytheButtonGroupOption(
                                AliasDetailTab.CONTACTS,
                                "Contacts",
                                badge = aliasContacts.size.takeIf { it > 0 }?.toString(),
                            ),
                            NytheButtonGroupOption(
                                AliasDetailTab.ACTIVITY,
                                "Activity",
                                badge = aliasLogs.size.takeIf { it > 0 }?.toString(),
                            ),
                        ),
                        selected = activeTab,
                        onSelect = { activeTab = it },
                        height = 40.dp,
                    )
                }

                // 4. Tab Content
                when (activeTab) {
                    AliasDetailTab.ROUTING -> {
                        item(key = "routing_forwarding", contentType = "routing_forwarding") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .nytheAtelierSurface(tokens = semanticColors.atelier, topRadius = 20.dp)
                                    .padding(14.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Forward incoming mail",
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = if (alias.enabled) "Delivering to selected recipients" else "Incoming emails are currently stopped",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        NytheSwitch(
                                            checked = alias.enabled,
                                            enabled = !alias.deleted,
                                            onCheckedChange = { onCommand(FfiCommand.ToggleAliasEnabled(alias.id)) },
                                        )
                                    }

                                    HorizontalDivider(color = semanticColors.atelier.cardBorder)

                                    NytheSectionHeader(title = "Recipients", meta = "${currentRecipientsSet.size} active")
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        availableRecipients.forEach { email ->
                                            val isSelected = currentRecipientsSet.contains(email)
                                            val hasPgp = pgpEmails.contains(email.lowercase())
                                            Surface(
                                                onClick = {
                                                    if (!alias.deleted) {
                                                        val next = if (isSelected && currentRecipientsSet.size > 1) {
                                                            currentRecipientsSet - email
                                                        } else {
                                                            currentRecipientsSet + email
                                                        }
                                                        if (next != currentRecipientsSet) {
                                                            persistRecipients(next)
                                                        }
                                                    }
                                                },
                                                shape = RoundedCornerShape(14.dp),
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                                } else {
                                                    semanticColors.atelier.cardWell
                                                },
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else semanticColors.atelier.cardBorder,
                                                ),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = if (isSelected) NytheIcons.CheckCircle else NytheIcons.MailOutline,
                                                        contentDescription = null,
                                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(17.dp),
                                                    )
                                                    Text(
                                                        text = buildColoredEmailString(
                                                            email = email,
                                                            darkTheme = semanticColors.isDark,
                                                            localColor = MaterialTheme.colorScheme.onSurface,
                                                        ),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontFamily = FontFamily.Monospace,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    if (hasPgp) {
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = semanticColors.successContainer,
                                                        ) {
                                                            Text(
                                                                text = "PGP",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                color = semanticColors.success,
                                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Unified Details & Labels card (Note + Sender Name + single-row 8-dot Color Picker + Tags)
                        item(key = "routing_details_labels", contentType = "routing_details_labels") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .nytheAtelierSurface(tokens = semanticColors.atelier, topRadius = 20.dp)
                                    .padding(14.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    NytheSectionHeader(title = "Details & Labels")

                                    OutlinedTextField(
                                        value = noteDraft,
                                        onValueChange = { noteDraft = it.take(120) },
                                        label = { Text("Note") },
                                        placeholder = { Text("Where you use this alias") },
                                        singleLine = true,
                                        enabled = !alias.deleted,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    OutlinedTextField(
                                        value = fromNameDraft,
                                        onValueChange = { fromNameDraft = it.take(64) },
                                        label = { Text("Sender display name") },
                                        placeholder = { Text("Optional name when sending") },
                                        singleLine = true,
                                        enabled = !alias.deleted,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    AnimatedVisibility(visible = textFieldsDirty && !alias.deleted) {
                                        Surface(
                                            onClick = {
                                                onCommand(
                                                    FfiCommand.EditAlias(
                                                        aliasId = alias.id,
                                                        description = noteDraft.trim(),
                                                        enabled = alias.enabled,
                                                        recipients = alias.recipients,
                                                        fromName = fromNameDraft.trim(),
                                                    ),
                                                )
                                            },
                                            shape = CircleShape,
                                            color = semanticColors.segActiveBg,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(44.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                            ) {
                                                Icon(
                                                    imageVector = NytheIcons.Save,
                                                    contentDescription = null,
                                                    tint = semanticColors.segActiveFg,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(Modifier.width(7.dp))
                                                Text(
                                                    text = "Save Details",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = semanticColors.segActiveFg,
                                                )
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = semanticColors.atelier.cardBorder)

                                    // Single-row 8-dot Color Picker (tap active dot again to clear to 0)
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = "Color tag",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = NytheTokens.LocalLabelNames.getOrElse(selectedColorIdx) { "None" },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NytheTokens.localLabelColor(selectedColorIdx, semanticColors.isDark)
                                                    ?: MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            for (idx in 1..8) {
                                                val dotColor = NytheTokens.localLabelColor(idx, semanticColors.isDark)
                                                    ?: MaterialTheme.colorScheme.primary
                                                val isPicked = selectedColorIdx == idx
                                                Surface(
                                                    onClick = {
                                                        val next = if (isPicked) 0 else idx
                                                        persistLabel(colorIdx = next)
                                                    },
                                                    shape = CircleShape,
                                                    color = dotColor,
                                                    border = if (isPicked) {
                                                        BorderStroke(2.5.dp, MaterialTheme.colorScheme.onBackground)
                                                    } else {
                                                        null
                                                    },
                                                    modifier = Modifier.size(30.dp),
                                                ) {
                                                    if (isPicked) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = NytheIcons.Check,
                                                                contentDescription = "Selected",
                                                                tint = Color.Black,
                                                                modifier = Modifier.size(15.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Tags + Full-width Add Tag row
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (tags.isNotEmpty()) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                val tagTint = NytheTokens.localLabelColor(selectedColorIdx, semanticColors.isDark)
                                                    ?: MaterialTheme.colorScheme.primary
                                                tags.forEach { tag ->
                                                    Surface(
                                                        onClick = { persistLabel(nextTags = tags - tag) },
                                                        shape = CircleShape,
                                                        color = tagTint.copy(alpha = 0.14f),
                                                        border = BorderStroke(1.dp, tagTint.copy(alpha = 0.30f)),
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                        ) {
                                                            Text(
                                                                text = "#$tag",
                                                                style = MaterialTheme.typography.labelMedium,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = tagTint,
                                                            )
                                                            Icon(
                                                                imageVector = NytheIcons.Close,
                                                                contentDescription = "Remove tag",
                                                                tint = tagTint,
                                                                modifier = Modifier.size(13.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            OutlinedTextField(
                                                value = tagDraft,
                                                onValueChange = { tagDraft = it.take(24) },
                                                placeholder = { Text("Add tag (e.g. banking)") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                colors = fieldColors,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Surface(
                                                onClick = {
                                                    val clean = tagDraft.trim().removePrefix("#").lowercase()
                                                    if (clean.isNotEmpty() && clean !in tags) {
                                                        persistLabel(nextTags = tags + clean)
                                                        tagDraft = ""
                                                    }
                                                },
                                                enabled = tagDraft.trim().removePrefix("#").isNotEmpty(),
                                                shape = RoundedCornerShape(14.dp),
                                                color = semanticColors.segActiveBg,
                                                modifier = Modifier.height(52.dp),
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(horizontal = 14.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = NytheIcons.Add,
                                                        contentDescription = "Add tag",
                                                        tint = semanticColors.segActiveFg,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = "Add",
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
                        }

                        // Bottom Move to Trash Row (safely separated from primary actions)
                        if (!alias.deleted) {
                            item(key = "routing_trash_row", contentType = "routing_trash_row") {
                                Surface(
                                    onClick = { showDeleteSheet = true },
                                    shape = RoundedCornerShape(18.dp),
                                    color = semanticColors.atelier.cardBg,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.30f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            modifier = Modifier.size(34.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = NytheIcons.Delete,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(17.dp),
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Move to Trash",
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.error,
                                            )
                                            Text(
                                                text = "Stop incoming mail · Restorable for 90 days",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Icon(
                                            imageVector = NytheIcons.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AliasDetailTab.CONTACTS -> {
                        item(key = "contacts_new_cta", contentType = "contacts_new_cta") {
                            Surface(
                                onClick = {
                                    sendInitialTarget = ""
                                    sendInitialName = ""
                                    showSendSheet = true
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = semanticColors.atelier.cardBg,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.34f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(vertical = 13.dp),
                                ) {
                                    Icon(
                                        imageVector = NytheIcons.PersonAdd,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "New Reverse-Alias Contact",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                        if (aliasContacts.isEmpty()) {
                            item(key = "contacts_empty", contentType = "contacts_empty") {
                                DetailEmptyCard(
                                    title = "No saved contacts yet",
                                    subtitle = "Tap Send above to create a reverse-alias address for any recipient.",
                                )
                            }
                        } else {
                            items(aliasContacts, key = { it.id }, contentType = { "alias_contact" }) { contact ->
                                AliasContactCard(
                                    contact = contact,
                                    onCopy = { copyText(contact.reverseAddress, "Copied ${contact.reverseAddress}") },
                                    onCompose = {
                                        sendInitialTarget = contact.targetEmail
                                        sendInitialName = contact.displayName
                                        showSendSheet = true
                                    },
                                    onDelete = { onCommand(FfiCommand.DeleteAliasContact(contact.id)) },
                                )
                            }
                        }
                    }

                    AliasDetailTab.ACTIVITY -> {
                        if (aliasLogs.isEmpty()) {
                            item(key = "activity_empty", contentType = "activity_empty") {
                                DetailEmptyCard(
                                    title = "No recent delivery issues",
                                    subtitle = "Bounce and delivery events for this alias appear here when logging is enabled.",
                                )
                            }
                        } else {
                            items(aliasLogs, key = { it.id }, contentType = { "alias_log" }) { log ->
                                AliasActivityLogCard(log = log)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSendSheet) {
        SendFromAliasSheet(
            alias = alias,
            savedContacts = aliasContacts,
            initialTargetEmail = sendInitialTarget,
            initialDisplayName = sendInitialName,
            onRecordContact = { target, display ->
                onCommand(
                    FfiCommand.SaveAliasContact(
                        aliasId = alias.id,
                        targetEmail = target,
                        displayName = display,
                    ),
                )
            },
            onDismiss = { showSendSheet = false },
            onMessage = onShowMessage,
        )
    }

    if (showPauseSheet) {
        PauseDurationSheet(
            title = "Pause Alias",
            subtitle = alias.email,
            onConfirm = { value, unit ->
                onCommand(FfiCommand.PauseAlias(alias.id, value, unit))
            },
            onDismiss = { showPauseSheet = false },
        )
    }

    if (showDeleteSheet) {
        SmartDeleteAliasSheet(
            alias = alias,
            isFullWebSession = isFullWeb,
            onPauseInstead = if (alias.enabled && !alias.paused) {
                { showPauseSheet = true }
            } else {
                null
            },
            onConfirmTrash = {
                onCommand(FfiCommand.DeleteAlias(alias.id))
                onCommand(FfiCommand.CloseAliasDetail)
            },
            onDismiss = { showDeleteSheet = false },
        )
    }
}

@Composable
private fun DetailMetricCell(
    label: String,
    value: Long,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier,
    ) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            color = if (value > 0L) tint else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun AliasContactCard(
    contact: FfiAliasContact,
    onCopy: () -> Unit,
    onCompose: () -> Unit,
    onDelete: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .nytheAtelierSurface(tokens = semanticColors.atelier, topRadius = 18.dp)
            .clickable(onClick = onCompose)
            .padding(13.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (contact.displayName.isNotBlank()) {
                        Text(
                            text = contact.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = buildColoredEmailString(
                            email = contact.targetEmail,
                            darkTheme = semanticColors.isDark,
                            localColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    onClick = onDelete,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                    modifier = Modifier.size(30.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = NytheIcons.Delete,
                            contentDescription = "Delete contact",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
            NytheConnectedActionRow(
                height = 36.dp,
                actions = listOf(
                    NytheConnectedActionButton(
                        label = "Copy Reverse",
                        icon = NytheIcons.ContentCopy,
                        onClick = onCopy,
                    ),
                    NytheConnectedActionButton(
                        label = "Compose",
                        icon = NytheIcons.Send,
                        containerColor = semanticColors.segActiveBg,
                        contentColor = semanticColors.segActiveFg,
                        onClick = onCompose,
                    ),
                ),
            )
        }
    }
}

@Composable
private fun AliasActivityLogCard(log: FfiDeliveryLog) {
    val semanticColors = LocalNytheSemanticColors.current
    val isBounce = log.logType.contains("bounce", ignoreCase = true) ||
        log.status.startsWith("5") ||
        log.status.startsWith("4")
    val accent = if (isBounce) MaterialTheme.colorScheme.error else semanticColors.shieldBlocked
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .nytheAtelierSurface(tokens = semanticColors.atelier, topRadius = 18.dp)
            .padding(13.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = log.diagnosisTitle.ifBlank { log.logType.ifBlank { "Delivery Event" } },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = log.createdAtIso.take(10),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (log.diagnosisSummary.isNotBlank()) {
                Text(
                    text = log.diagnosisSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            } else if (log.message.isNotBlank()) {
                Text(
                    text = log.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (log.diagnosisAction.isNotBlank()) {
                Text(
                    text = log.diagnosisAction,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun DetailEmptyCard(
    title: String,
    subtitle: String,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .nytheAtelierSurface(tokens = semanticColors.atelier, topRadius = 20.dp)
            .padding(20.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
