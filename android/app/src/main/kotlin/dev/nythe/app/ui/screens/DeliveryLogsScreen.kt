package dev.nythe.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nythe.app.ui.components.NytheAtelierDialog
import dev.nythe.app.ui.components.NytheButtonGroupOption
import dev.nythe.app.ui.components.NytheConnectedButtonGroup
import dev.nythe.app.ui.components.NytheConnectedDialogFooter
import dev.nythe.app.ui.components.NythePullToRefreshBox
import dev.nythe.app.ui.components.NytheSubScreenTopBar
import dev.nythe.app.ui.components.NytheSwitch
import dev.nythe.app.ui.components.nytheAtelierSurface
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheReducedMotion
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.app.ui.theme.buildColoredEmailString
import dev.nythe.ffi.FfiAppSnapshot
import dev.nythe.ffi.FfiBlocklistType
import dev.nythe.ffi.FfiCommand
import dev.nythe.ffi.FfiDeliveryLog
import dev.nythe.ffi.FfiLogFile
import dev.nythe.ffi.FfiSessionKind
import kotlinx.coroutines.CancellationException

enum class DiagnosticsHubTab {
    DELIVERY_LOGS,
    TRACKERS_REPORT,
}

private enum class DeliveryLogBucket(val label: String) {
    ALL("All"),
    BOUNCES("Bounces"),
    BLOCKED("Blocked"),
    ISSUES("Issues"),
}

private fun classifyLogBucket(logType: String): DeliveryLogBucket = when (logType) {
    "bounce", "failed_delivery", "deferred_delivery" -> DeliveryLogBucket.BOUNCES
    "blocked_sender", "blocked_by_rule" -> DeliveryLogBucket.BLOCKED
    else -> DeliveryLogBucket.ISSUES
}

/**
 * Approved Concept A (`Unified 2-Tab Hub` — Section 15):
 * - Combines `Delivery Logs` and `Trackers Report` into one clean Boxvi 2-tab screen.
 * - Inline `Log Delivery Issues (7d)` switch relocated cleanly from Mailx Defaults.
 * - Human-friendly Boxvi filters (`All | Bounces | Blocked | Issues`) replacing 11 raw enum chips.
 * - Atelier left-spine log cards with colored `@domain`, plain-English Rust SMTP diagnosis,
 *   and 1-tap contextual fixes (`Resume Alias`, `Block Domain`, `Raw Log`).
 * - Native `PredictiveBackHandler` with subtle depth scale feedback.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeliveryLogsScreen(
    state: FfiAppSnapshot,
    onCommand: (FfiCommand) -> Unit,
    onShowMessage: (String) -> Unit,
    onClose: () -> Unit,
    shouldAutoRefresh: Boolean = true,
    onAutoRefreshed: () -> Unit = {},
    initialTab: DiagnosticsHubTab = DiagnosticsHubTab.DELIVERY_LOGS,
    initialTrackersInput: String = "",
) {
    val semanticColors = LocalNytheSemanticColors.current
    val reducedMotion = LocalNytheReducedMotion.current
    val isFullWeb = state.sessionKind == FfiSessionKind.FULL_WEB

    var activeTab by remember(initialTab, isFullWeb) {
        mutableStateOf(
            if (!isFullWeb) DiagnosticsHubTab.TRACKERS_REPORT else initialTab,
        )
    }
    var showClearDialog by remember { mutableStateOf(false) }
    var selectedBucket by remember { mutableStateOf(DeliveryLogBucket.ALL) }

    var backProgress by remember { mutableFloatStateOf(0f) }
    PredictiveBackHandler { progressFlow ->
        try {
            progressFlow.collect { event ->
                backProgress = event.progress
            }
            backProgress = 0f
            if (state.activeLogFile != null) {
                onCommand(FfiCommand.ClearLogFile)
            } else {
                onClose()
            }
        } catch (_: CancellationException) {
            backProgress = 0f
        }
    }

    val filteredLogs = remember(state.deliveryLogs, selectedBucket) {
        if (selectedBucket == DeliveryLogBucket.ALL) {
            state.deliveryLogs
        } else {
            state.deliveryLogs.filter { classifyLogBucket(it.logType) == selectedBucket }
        }
    }

    val aliasByEmail = remember(state.visibleAliases) {
        state.visibleAliases.associateBy { it.email.lowercase() }
    }

    LaunchedEffect(shouldAutoRefresh, isFullWeb) {
        if (shouldAutoRefresh && isFullWeb) {
            onAutoRefreshed()
            onCommand(FfiCommand.RefreshDeliveryLogs)
            if (!state.accountSettings.hasLoaded) {
                onCommand(FfiCommand.RefreshAccountSettings)
            }
        }
    }

    val backScale = if (reducedMotion) 1f else (1f - (backProgress * 0.045f)).coerceIn(0.95f, 1f)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            NytheSubScreenTopBar(
                title = "Delivery Logs & Trackers",
                subtitle = if (activeTab == DiagnosticsHubTab.DELIVERY_LOGS) {
                    "7-day SMTP diagnostics & bounces"
                } else {
                    "On-device Mailx tracker link inspector"
                },
                onBack = onClose,
                trailing = {
                    if (isFullWeb && activeTab == DiagnosticsHubTab.DELIVERY_LOGS && state.deliveryLogs.isNotEmpty()) {
                        Surface(
                            onClick = { showClearDialog = true },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.28f)),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = NytheIcons.DeleteSweep,
                                    contentDescription = "Clear all logs",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                },
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .scale(backScale),
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // Boxvi 2-Tab Switcher
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                NytheConnectedButtonGroup(
                    options = listOf(
                        NytheButtonGroupOption(
                            value = DiagnosticsHubTab.DELIVERY_LOGS,
                            label = if (state.deliveryLogs.isNotEmpty()) {
                                "Delivery Logs (${state.deliveryLogs.size})"
                            } else {
                                "Delivery Logs"
                            },
                        ),
                        NytheButtonGroupOption(
                            value = DiagnosticsHubTab.TRACKERS_REPORT,
                            label = "Trackers Report",
                        ),
                    ),
                    selected = activeTab,
                    onSelect = { activeTab = it },
                    height = 40.dp,
                )
            }

            if (activeTab == DiagnosticsHubTab.TRACKERS_REPORT) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    TrackersReportContent(
                        initialInput = initialTrackersInput,
                        onShowMessage = onShowMessage,
                    )
                }
            } else {
                NythePullToRefreshBox(
                    isRefreshing = state.isRefreshing,
                    onRefresh = {
                        if (isFullWeb) onCommand(FfiCommand.RefreshDeliveryLogs)
                    },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                    ) {
                        if (!isFullWeb) {
                            item(key = "logs_access_key_notice", contentType = "info_card") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .nytheAtelierSurface(
                                            tokens = semanticColors.atelier,
                                            topRadius = 20.dp,
                                        )
                                        .padding(16.dp),
                                ) {
                                    Text(
                                        text = "Delivery Logs require an Email sign-in session. You can still inspect any Mailx Trackers Report link offline in the Trackers Report tab.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else {
                            // Inline `Log Delivery Issues (7d)` Master Switch Card
                            item(key = "logs_master_switch", contentType = "switch_card") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .nytheAtelierSurface(
                                            tokens = semanticColors.atelier,
                                            topRadius = 20.dp,
                                            borderColor = if (state.accountSettings.logIssues) {
                                                semanticColors.success.copy(alpha = 0.28f)
                                            } else {
                                                semanticColors.warning.copy(alpha = 0.30f)
                                            },
                                        )
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Log Delivery Issues (7d)",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = if (state.accountSettings.logIssues) {
                                                    "Recording bounces & failed deliveries for 7 days"
                                                } else {
                                                    "Paused · Turn on to record bounces & delivery errors"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        NytheSwitch(
                                            checked = state.accountSettings.logIssues,
                                            onCheckedChange = { onCommand(FfiCommand.UpdateLogIssues(it)) },
                                        )
                                    }
                                }
                            }

                            // Human-friendly 4-way Boxvi filter bar (`All | Bounces | Blocked | Issues`)
                            if (state.deliveryLogs.isNotEmpty()) {
                                item(key = "logs_bucket_filter", contentType = "filter_bar") {
                                    NytheConnectedButtonGroup(
                                        options = listOf(
                                            NytheButtonGroupOption(DeliveryLogBucket.ALL, "All (${state.deliveryLogs.size})"),
                                            NytheButtonGroupOption(DeliveryLogBucket.BOUNCES, "Bounces"),
                                            NytheButtonGroupOption(DeliveryLogBucket.BLOCKED, "Blocked"),
                                            NytheButtonGroupOption(DeliveryLogBucket.ISSUES, "Issues"),
                                        ),
                                        selected = selectedBucket,
                                        onSelect = { selectedBucket = it },
                                        compact = true,
                                        height = 36.dp,
                                    )
                                }
                            }

                            if (filteredLogs.isEmpty()) {
                                item(key = "logs_empty", contentType = "empty_card") {
                                    val loggingOn = state.accountSettings.logIssues
                                    val iconTint = if (loggingOn) semanticColors.success else semanticColors.warning
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .nytheAtelierSurface(
                                                tokens = semanticColors.atelier,
                                                topRadius = 22.dp,
                                            )
                                            .padding(20.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = iconTint.copy(alpha = 0.14f),
                                                modifier = Modifier.size(40.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = if (loggingOn) NytheIcons.CheckCircle else NytheIcons.PauseCircle,
                                                        contentDescription = null,
                                                        tint = iconTint,
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                }
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text(
                                                    text = when {
                                                        selectedBucket != DeliveryLogBucket.ALL -> "No ${selectedBucket.label.lowercase()} logged"
                                                        loggingOn -> "All deliveries healthy"
                                                        else -> "Delivery logging is paused"
                                                    },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = when {
                                                        selectedBucket != DeliveryLogBucket.ALL -> "Tap All above to inspect every recorded delivery event."
                                                        loggingOn -> "No bounces or blocked delivery errors in the last 7 days."
                                                        else -> "Enable Log Delivery Issues above to diagnose bounces and forwarding failures."
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                items(
                                    items = filteredLogs,
                                    key = { it.id },
                                    contentType = { "delivery_log_card" },
                                ) { log ->
                                    val matchedAlias = aliasByEmail[log.destination.lowercase()]
                                        ?: aliasByEmail[log.from.lowercase()]
                                    val senderDomain = extractDomainFromEmail(log.from)
                                    DeliveryLogAtelierCard(
                                        log = log,
                                        canResumeAlias = matchedAlias != null && (matchedAlias.paused || !matchedAlias.enabled),
                                        senderDomain = senderDomain,
                                        onResumeAlias = {
                                            if (matchedAlias != null) {
                                                if (matchedAlias.paused) {
                                                    onCommand(FfiCommand.UnpauseAlias(matchedAlias.id))
                                                } else if (!matchedAlias.enabled) {
                                                    onCommand(FfiCommand.ToggleAliasEnabled(matchedAlias.id))
                                                }
                                                onShowMessage("Resumed ${matchedAlias.email}")
                                            }
                                        },
                                        onBlockSenderDomain = { dom ->
                                            onCommand(FfiCommand.AddBlocklistItem(FfiBlocklistType.DOMAIN, dom))
                                            onShowMessage("Blocked *.$dom")
                                        },
                                        onInspectRaw = { onCommand(FfiCommand.FetchLogFile(log.id)) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    state.activeLogFile?.let { logFile ->
        RawLogFileSheet(
            logFile = logFile,
            onShowMessage = onShowMessage,
            onDismiss = { onCommand(FfiCommand.ClearLogFile) },
        )
    }

    if (showClearDialog) {
        NytheAtelierDialog(
            onDismissRequest = { showClearDialog = false },
            icon = NytheIcons.DeleteSweep,
            iconTint = MaterialTheme.colorScheme.error,
            title = "Clear All Delivery Logs?",
            subtitle = "${state.deliveryLogs.size} recorded events",
            confirmLabel = "Clear Logs",
            confirmDestructive = true,
            onConfirm = {
                showClearDialog = false
                onCommand(FfiCommand.ClearDeliveryLogs)
            },
        ) {
            Text(
                text = "This deletes all stored diagnostic delivery logs from your Mailx account. Your aliases and rules are unaffected.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DeliveryLogAtelierCard(
    log: FfiDeliveryLog,
    canResumeAlias: Boolean,
    senderDomain: String?,
    onResumeAlias: () -> Unit,
    onBlockSenderDomain: (String) -> Unit,
    onInspectRaw: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val bucket = classifyLogBucket(log.logType)
    val spineColor = when (bucket) {
        DeliveryLogBucket.BOUNCES -> MaterialTheme.colorScheme.error
        DeliveryLogBucket.BLOCKED -> semanticColors.shieldBlocked
        else -> semanticColors.warning
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .nytheAtelierSurface(
                tokens = semanticColors.atelier,
                topRadius = 20.dp,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .padding(vertical = 14.dp, horizontal = 0.dp)
                    .padding(start = 10.dp)
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(spineColor),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 14.dp, top = 13.dp, bottom = 13.dp),
            ) {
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
                            color = spineColor.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = formatLogTypeLabel(log.logType),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                fontWeight = FontWeight.Bold,
                                color = spineColor,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            )
                        }
                        if (log.diagnosisCode.isNotBlank()) {
                            Surface(
                                shape = CircleShape,
                                color = semanticColors.segBg,
                            ) {
                                Text(
                                    text = log.diagnosisCode,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    color = semanticColors.segFg,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    if (log.createdAtIso.isNotBlank()) {
                        Text(
                            text = log.createdAtIso.take(16).replace("T", " "),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Always-colored @domain From -> To
                if (log.from.isNotBlank() || log.destination.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (log.from.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "From",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                )
                                Text(
                                    text = buildColoredEmailString(
                                        email = log.from,
                                        darkTheme = semanticColors.isDark,
                                        localColor = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (log.destination.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "To",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                )
                                Text(
                                    text = buildColoredEmailString(
                                        email = log.destination,
                                        darkTheme = semanticColors.isDark,
                                        localColor = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Plain-English Rust SMTP Diagnosis block
                if (log.diagnosisTitle.isNotBlank() || log.diagnosisSummary.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semanticColors.atelier.cardWell,
                        border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            if (log.diagnosisTitle.isNotBlank()) {
                                Text(
                                    text = log.diagnosisTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            if (log.diagnosisSummary.isNotBlank()) {
                                Text(
                                    text = log.diagnosisSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else if (log.message.isNotBlank()) {
                    Text(
                        text = log.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Contextual 1-tap action strip
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    if (canResumeAlias) {
                        LogActionPill(
                            label = "Resume Alias",
                            tint = semanticColors.success,
                            onClick = onResumeAlias,
                        )
                    }
                    if (!senderDomain.isNullOrBlank()) {
                        LogActionPill(
                            label = "Block *.$senderDomain",
                            tint = semanticColors.shieldBlocked,
                            onClick = { onBlockSenderDomain(senderDomain) },
                        )
                    }
                    LogActionPill(
                        label = "Raw SMTP Log",
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onInspectRaw,
                    )
                }
            }
        }
    }
}

@Composable
private fun LogActionPill(
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = tint.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.28f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = tint,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RawLogFileSheet(
    logFile: FfiLogFile,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberNytheModalSheetState()
    val context = LocalContext.current
    val semanticColors = LocalNytheSemanticColors.current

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
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Raw SMTP Log",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Surface(
                    shape = CircleShape,
                    color = semanticColors.segBg,
                ) {
                    Text(
                        text = logFile.logId.take(10),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = semanticColors.segFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = NytheIcons.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "Displayed locally · May contain sender metadata",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = semanticColors.atelier.cardWell,
                border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 360.dp),
            ) {
                Text(
                    text = logFile.content.ifBlank { "(Empty diagnostic file)" },
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(14.dp),
                )
            }

            NytheConnectedDialogFooter(
                cancelLabel = "Close",
                confirmLabel = "Copy Raw Log",
                onCancel = onDismiss,
                onConfirm = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("Nythe Raw SMTP Log", logFile.content))
                    onShowMessage("Raw SMTP log copied")
                },
            )
        }
    }
}

private fun extractDomainFromEmail(email: String): String? {
    val at = email.indexOf('@')
    if (at <= 0 || at >= email.lastIndex) return null
    val domain = email.substring(at + 1).trim().lowercase()
    return domain.takeIf { it.contains('.') && !it.contains(' ') }
}

private fun formatLogTypeLabel(raw: String): String = when (raw) {
    "bounce" -> "Bounce"
    "deferred_delivery" -> "Deferred"
    "failed_delivery" -> "Delivery Failed"
    "blocked_sender" -> "Blocked Sender"
    "blocked_by_rule" -> "Blocked by Rule"
    "inactive_subscription" -> "Inactive Plan"
    "disabled_alias" -> "Disabled Alias"
    "disabled_domain" -> "Disabled Domain"
    "paused_alias" -> "Paused Alias"
    "no_recipients" -> "No Recipients"
    "unauthorised_send" -> "Unauthorized Send"
    else -> raw.replace("_", " ").replaceFirstChar { it.uppercase() }
}
