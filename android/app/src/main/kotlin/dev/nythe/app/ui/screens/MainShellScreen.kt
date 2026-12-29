package dev.nythe.app.ui.screens

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import dev.nythe.app.MainActivity
import dev.nythe.app.ui.components.NytheAtelierDialog
import dev.nythe.app.ui.components.NytheConnectedDialogFooter
import dev.nythe.app.ui.components.NytheConnectedIconAction
import dev.nythe.app.ui.components.NytheConnectedIconGroup
import dev.nythe.app.ui.components.NytheFabMenuOverlay
import dev.nythe.app.ui.components.NytheMorphChip
import dev.nythe.app.ui.components.NytheMotion
import dev.nythe.app.ui.components.NythePullToRefreshBox
import dev.nythe.app.ui.components.NytheSectionHeader
import dev.nythe.app.ui.components.NytheSegmentedItem
import dev.nythe.app.ui.components.NytheSegmentedProgressBar
import dev.nythe.app.ui.components.NytheSlidingFilterTrack
import dev.nythe.app.ui.components.NytheSnackbarOverlay
import dev.nythe.app.ui.components.SegmentedPosition
import dev.nythe.app.ui.components.SlidingFilterItem
import dev.nythe.app.ui.components.nytheAtelierSurface
import dev.nythe.app.ui.components.segmentedPositionFor
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheReducedMotion
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.app.ui.theme.buildColoredEmailString
import dev.nythe.ffi.FfiAliasCardStyle
import dev.nythe.ffi.FfiAliasFilter
import dev.nythe.ffi.FfiAliasFormat
import dev.nythe.ffi.FfiAliasRow
import dev.nythe.ffi.FfiAliasSort
import dev.nythe.ffi.FfiAnnouncement
import dev.nythe.ffi.FfiAppIconChoice
import dev.nythe.ffi.FfiAppSnapshot
import dev.nythe.ffi.FfiAppTab
import dev.nythe.ffi.FfiCommand
import dev.nythe.ffi.FfiMailSection
import dev.nythe.ffi.FfiSessionKind
import dev.nythe.ffi.FfiSnackbarStyle
import dev.nythe.ffi.FfiSubscription
import dev.nythe.ffi.FfiSubscriptionUrgency
import dev.nythe.ffi.FfiThemeMode
import dev.nythe.ffi.FfiThemePalette
import dev.nythe.ffi.FfiUiPrefs
import dev.nythe.ffi.FfiUpdateCheck
import dev.nythe.ffi.FfiWildcardDelimiter
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val DOCK_TAB_ORDER = listOf(
    FfiAppTab.ALIASES,
    FfiAppTab.MAIL,
    FfiAppTab.RULES,
    FfiAppTab.SETTINGS,
)

private data class NytheToastState(
    val id: Long,
    val message: String,
    val isError: Boolean = false,
    val email: String? = null,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

private fun buildSetUiPrefsCommand(
    base: FfiUiPrefs,
    appLockEnabled: Boolean = base.appLockEnabled,
    screenshotProtection: Boolean = base.screenshotProtection,
    privacyMaskEnabled: Boolean = base.privacyMaskEnabled,
): FfiCommand.SetUiPreferences = FfiCommand.SetUiPreferences(
    themeMode = base.themeMode,
    themePalette = base.themePalette,
    appIcon = base.appIcon,
    appLockEnabled = appLockEnabled,
    screenshotProtection = screenshotProtection,
    reducedMotion = base.reducedMotion,
    aliasCardStyle = base.aliasCardStyle,
    showRecessedCopyBar = base.showRecessedCopyBar,
    showCardTelemetryBar = base.showCardTelemetryBar,
    snackbarStyle = base.snackbarStyle,
    createAliasStyle = base.createAliasStyle,
    privacyMaskEnabled = privacyMaskEnabled,
    autoClearClipboardEnabled = base.autoClearClipboardEnabled,
    autoClearClipboardSeconds = base.autoClearClipboardSeconds,
)

@Composable
fun MainShellScreen(
    state: FfiAppSnapshot,
    onCommand: (FfiCommand) -> Unit,
    onAppLockToggledOn: () -> Unit = {},
    onCheckAliasActivityNow: ((String) -> Unit) -> Unit = { cb -> cb("Unavailable") },
    pendingQuickAction: String? = null,
    onConsumeQuickAction: () -> Unit = {},
    pendingSharedEmail: String? = null,
    onConsumeSharedEmail: () -> Unit = {},
    pendingTrackersReport: String? = null,
    onConsumeTrackersReport: () -> Unit = {},
    pendingOpenAliasId: String? = null,
    onConsumeOpenAliasId: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reducedMotion = LocalNytheReducedMotion.current
    val searchFocusRequester = remember { FocusRequester() }
    var requestSearchFocus by remember { mutableStateOf(false) }

    var activeToast by remember { mutableStateOf<NytheToastState?>(null) }
    var toastSeq by remember { mutableLongStateOf(1L) }
    var clipboardClearJob by remember { mutableStateOf<Job?>(null) }

    fun showToast(
        message: String,
        isError: Boolean = false,
        email: String? = null,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
    ) {
        val nextId = toastSeq + 1L
        toastSeq = nextId
        activeToast = NytheToastState(
            id = nextId,
            message = message,
            isError = isError,
            email = email,
            actionLabel = actionLabel,
            onAction = onAction,
        )
    }

    fun copySensitiveValue(label: String, value: String, toastMessage: String? = null) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText(label, value).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                description.extras = PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
        }
        cm.setPrimaryClip(clip)
        if (state.uiPrefs.autoClearClipboardEnabled) {
            val clearSec = state.uiPrefs.autoClearClipboardSeconds.toLong().coerceIn(10L, 300L)
            clipboardClearJob?.cancel()
            clipboardClearJob = scope.launch {
                delay(clearSec * 1000L)
                try {
                    val currentText = cm.primaryClip?.getItemAt(0)?.text?.toString()
                    if (currentText == value) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            cm.clearPrimaryClip()
                        } else {
                            cm.setPrimaryClip(ClipData.newPlainText("", ""))
                        }
                    }
                } catch (_: Throwable) {
                }
            }
        }
        if (toastMessage != null) {
            showToast(message = toastMessage, email = value.takeIf { it.contains('@') })
        } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            showToast(message = "Copied", email = value.takeIf { it.contains('@') })
        }
    }

    var showCreateAliasSheet by remember { mutableStateOf(false) }
    var createAliasPreset by remember { mutableStateOf<FfiAliasFormat?>(null) }
    var fabMenuExpanded by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showQuickTileSheet by remember { mutableStateOf(false) }
    var showMailxSettingsSheet by remember { mutableStateOf(false) }
    var showAliasAlertsSheet by remember { mutableStateOf(false) }
    var showCsvTransferSheet by remember { mutableStateOf(false) }
    var showTrackersReportSheet by remember { mutableStateOf(false) }
    var trackersReportInitialInput by remember { mutableStateOf("") }
    var showDeliveryLogs by remember { mutableStateOf(false) }
    var showSecurityAndKeys by remember { mutableStateOf(false) }
    var hasLoadedSecurityOnce by remember(state.userEmail, state.sessionKind) { mutableStateOf(false) }
    var hasLoadedLogsOnce by remember(state.userEmail, state.sessionKind) { mutableStateOf(false) }
    var showBulkPauseSheet by remember { mutableStateOf(false) }
    var showBulkDeleteSheet by remember { mutableStateOf(false) }
    var showBulkForgetDialog by remember { mutableStateOf(false) }
    var singleForgetAlias by remember { mutableStateOf<FfiAliasRow?>(null) }
    var showAboutSheet by remember { mutableStateOf(false) }
    var showUpdateSheet by remember { mutableStateOf(false) }
    var showSubscriptionSheet by remember { mutableStateOf(false) }
    var showNoticesSheet by remember { mutableStateOf(false) }
    var readingNoticeId by remember { mutableStateOf<String?>(null) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var sendSheetAlias by remember { mutableStateOf<FfiAliasRow?>(null) }
    var sendSheetInitialTarget by remember { mutableStateOf("") }
    var pauseSheetAlias by remember { mutableStateOf<FfiAliasRow?>(null) }

    val bulkCount = state.selectedBulkIds.size
    val inBulkMode = bulkCount > 0 && state.activeTab == FfiAppTab.ALIASES
    val isFullWeb = state.sessionKind == FfiSessionKind.FULL_WEB

    val anyModalSheetOpen = showCreateAliasSheet ||
        sendSheetAlias != null ||
        pauseSheetAlias != null ||
        showBulkPauseSheet ||
        showBulkDeleteSheet ||
        showThemeSheet ||
        showQuickTileSheet ||
        showMailxSettingsSheet ||
        showAliasAlertsSheet ||
        showCsvTransferSheet ||
        showTrackersReportSheet ||
        showAboutSheet ||
        (BuildConfig.SELF_UPDATER_ENABLED && (showUpdateSheet || state.updateCheck != null)) ||
        showSubscriptionSheet ||
        showNoticesSheet ||
        readingNoticeId != null ||
        showSignOutConfirm

    val canvasDepthScale by animateFloatAsState(
        targetValue = if (anyModalSheetOpen && !reducedMotion) 0.962f else 1f,
        animationSpec = NytheMotion.spatialSpring(reducedMotion),
        label = "modalDepthScale",
    )
    val canvasDepthRadius by animateDpAsState(
        targetValue = if (anyModalSheetOpen && !reducedMotion) 26.dp else 0.dp,
        animationSpec = tween(durationMillis = if (reducedMotion) 110 else 240),
        label = "modalDepthRadius",
    )
    val safeDepthRadius = canvasDepthRadius.coerceAtLeast(0.dp)

    LaunchedEffect(pendingTrackersReport) {
        val reportLink = pendingTrackersReport?.trim().orEmpty()
        if (reportLink.isNotEmpty()) {
            trackersReportInitialInput = reportLink
            showTrackersReportSheet = true
            onConsumeTrackersReport()
        }
    }

    LaunchedEffect(state.activeTab, inBulkMode) {
        if (state.activeTab != FfiAppTab.ALIASES || inBulkMode) {
            fabMenuExpanded = false
        }
    }

    LaunchedEffect(pendingQuickAction) {
        when (pendingQuickAction) {
            MainActivity.ACTION_QUICK_NEW_ALIAS -> {
                showSecurityAndKeys = false
                showDeliveryLogs = false
                fabMenuExpanded = false
                if (state.selectedAlias != null) {
                    onCommand(FfiCommand.CloseAliasDetail)
                }
                if (state.activeTab != FfiAppTab.ALIASES) {
                    onCommand(FfiCommand.SwitchTab(FfiAppTab.ALIASES))
                }
                createAliasPreset = null
                showCreateAliasSheet = true
                onConsumeQuickAction()
            }
            MainActivity.ACTION_QUICK_CUSTOM_ALIAS -> {
                showSecurityAndKeys = false
                showDeliveryLogs = false
                fabMenuExpanded = false
                if (state.selectedAlias != null) {
                    onCommand(FfiCommand.CloseAliasDetail)
                }
                if (state.activeTab != FfiAppTab.ALIASES) {
                    onCommand(FfiCommand.SwitchTab(FfiAppTab.ALIASES))
                }
                createAliasPreset = FfiAliasFormat.CUSTOM
                showCreateAliasSheet = true
                onConsumeQuickAction()
            }
            MainActivity.ACTION_QUICK_WILDCARD_ALIAS -> {
                showSecurityAndKeys = false
                showDeliveryLogs = false
                fabMenuExpanded = false
                if (state.selectedAlias != null) {
                    onCommand(FfiCommand.CloseAliasDetail)
                }
                if (state.activeTab != FfiAppTab.ALIASES) {
                    onCommand(FfiCommand.SwitchTab(FfiAppTab.ALIASES))
                }
                createAliasPreset = FfiAliasFormat.WILDCARD
                showCreateAliasSheet = true
                onConsumeQuickAction()
            }
            MainActivity.ACTION_QUICK_SEARCH -> {
                showSecurityAndKeys = false
                showDeliveryLogs = false
                fabMenuExpanded = false
                if (state.selectedAlias != null) {
                    onCommand(FfiCommand.CloseAliasDetail)
                }
                if (state.activeTab != FfiAppTab.ALIASES) {
                    onCommand(FfiCommand.SwitchTab(FfiAppTab.ALIASES))
                }
                requestSearchFocus = true
                onConsumeQuickAction()
            }
            MainActivity.ACTION_QUICK_STATS -> {
                showSecurityAndKeys = false
                showDeliveryLogs = false
                fabMenuExpanded = false
                if (state.selectedAlias != null) {
                    onCommand(FfiCommand.CloseAliasDetail)
                }
                onCommand(FfiCommand.SwitchTab(FfiAppTab.STATS))
                onConsumeQuickAction()
            }
        }
    }

    LaunchedEffect(pendingSharedEmail, state.visibleAliases) {
        val shared = pendingSharedEmail?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val targetAlias = state.visibleAliases.firstOrNull { !it.deleted && !it.wildcard && it.pinned }
            ?: state.visibleAliases.firstOrNull { !it.deleted && !it.wildcard && it.enabled }
            ?: state.visibleAliases.firstOrNull { !it.deleted && !it.wildcard }
        if (targetAlias != null) {
            showSecurityAndKeys = false
            showDeliveryLogs = false
            sendSheetInitialTarget = shared
            sendSheetAlias = targetAlias
            onConsumeSharedEmail()
        } else if (!state.isRefreshing) {
            showToast("Create an alias first to send to $shared")
            onConsumeSharedEmail()
        }
    }

    LaunchedEffect(pendingOpenAliasId, state.visibleAliases) {
        val aliasId = pendingOpenAliasId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val exists = state.visibleAliases.any { it.id == aliasId }
        if (exists) {
            showSecurityAndKeys = false
            showDeliveryLogs = false
            fabMenuExpanded = false
            if (state.activeTab != FfiAppTab.ALIASES) {
                onCommand(FfiCommand.SwitchTab(FfiAppTab.ALIASES))
            }
            onCommand(FfiCommand.OpenAliasDetail(aliasId))
            onConsumeOpenAliasId()
        } else if (!state.isRefreshing && state.visibleAliases.isNotEmpty()) {
            onConsumeOpenAliasId()
        }
    }

    LaunchedEffect(state.snackbar?.id) {
        state.snackbar?.let { snack ->
            val createdEmail = state.lastCreatedAliasEmail?.takeIf {
                it.isNotBlank() && (snack.message.contains("created", ignoreCase = true) || snack.message.contains(it, ignoreCase = true))
            }
            showToast(
                message = snack.message,
                isError = snack.isError,
                email = createdEmail,
                actionLabel = if (createdEmail != null) "Copy" else null,
                onAction = createdEmail?.let { em ->
                    { copySensitiveValue("Mailx alias", em, "Copied alias") }
                },
            )
            onCommand(FfiCommand.DismissSnackbar)
        }
    }

    LaunchedEffect(state.errorBanner) {
        val banner = state.errorBanner?.takeIf { it.isNotBlank() }
        if (banner != null) {
            showToast(message = banner, isError = true)
            onCommand(FfiCommand.DismissBanner)
        }
    }

    fun triggerQuickRandomAlias() {
        val defaults = state.defaults
        val domain = defaults.defaultDomain.ifBlank { defaults.builtInDomains.firstOrNull().orEmpty() }
        val recipient = defaults.defaultRecipient.ifBlank { defaults.verifiedRecipients.firstOrNull().orEmpty() }
        if (domain.isBlank() || recipient.isBlank()) {
            createAliasPreset = FfiAliasFormat.WORDS
            showCreateAliasSheet = true
            return
        }
        val customMatch = defaults.customDomains.firstOrNull {
            it.id == domain || it.name.equals(domain, ignoreCase = true)
        }
        val safeFormat = when (defaults.defaultAliasFormat) {
            FfiAliasFormat.CUSTOM, FfiAliasFormat.WILDCARD -> FfiAliasFormat.WORDS
            else -> defaults.defaultAliasFormat
        }
        onCommand(
            FfiCommand.CreateAlias(
                domain = customMatch?.id ?: domain,
                isCustomDomain = customMatch != null,
                format = safeFormat,
                enabled = true,
                description = "",
                recipients = recipient,
                fromName = defaults.defaultFromName,
                localPart = "",
                wildcardLocalPart = "",
                wildcardDelimiter = FfiWildcardDelimiter.PLUS,
            ),
        )
    }

    var lastSelectedAlias by remember { mutableStateOf<FfiAliasRow?>(null) }
    if (state.selectedAlias != null) {
        lastSelectedAlias = state.selectedAlias
    }

    val subScreenEnter = if (reducedMotion) {
        fadeIn(tween(140))
    } else {
        slideInHorizontally(NytheMotion.spatialSpring(false)) { it / 4 } +
            fadeIn(tween(220)) +
            scaleIn(NytheMotion.spatialSpring(false), initialScale = 0.96f)
    }
    val subScreenExit = if (reducedMotion) {
        fadeOut(tween(120))
    } else {
        slideOutHorizontally(tween(190)) { it / 5 } +
            fadeOut(tween(160)) +
            scaleOut(tween(180), targetScale = 0.97f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .scale(canvasDepthScale)
                .then(
                    if (safeDepthRadius > 0.dp) {
                        Modifier.clip(RoundedCornerShape(safeDepthRadius))
                    } else {
                        Modifier
                    },
                ),
        ) {
            val isWideScreen = maxWidth >= 600.dp
            val dockHighlightTab = if (state.activeTab == FfiAppTab.STATS) FfiAppTab.ALIASES else state.activeTab

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                if (isWideScreen && !inBulkMode) {
                    NytheNavigationRail(
                        activeTab = dockHighlightTab,
                        iconChoice = state.uiPrefs.appIcon,
                        onSelectTab = { onCommand(FfiCommand.SwitchTab(it)) },
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                    ) { _ ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding(),
                        ) {
                            AnimatedContent(
                                targetState = state.activeTab,
                                transitionSpec = {
                                    if (reducedMotion) {
                                        fadeIn(tween(130)) togetherWith fadeOut(tween(110))
                                    } else {
                                        val fromIdx = DOCK_TAB_ORDER.indexOf(
                                            if (initialState == FfiAppTab.STATS) FfiAppTab.ALIASES else initialState,
                                        )
                                        val toIdx = DOCK_TAB_ORDER.indexOf(
                                            if (targetState == FfiAppTab.STATS) FfiAppTab.ALIASES else targetState,
                                        )
                                        when {
                                            targetState == FfiAppTab.STATS ->
                                                (scaleIn(NytheMotion.spatialSpring(false), initialScale = 0.95f) + fadeIn(tween(220))) togetherWith
                                                    fadeOut(tween(150))
                                            initialState == FfiAppTab.STATS ->
                                                fadeIn(tween(200)) togetherWith
                                                    (scaleOut(tween(160), targetScale = 0.96f) + fadeOut(tween(150)))
                                            toIdx > fromIdx ->
                                                (slideInHorizontally(NytheMotion.spatialSpring(false)) { it / 6 } + fadeIn(tween(210))) togetherWith
                                                    (slideOutHorizontally(tween(160)) { -it / 10 } + fadeOut(tween(140)))
                                            else ->
                                                (slideInHorizontally(NytheMotion.spatialSpring(false)) { -it / 6 } + fadeIn(tween(210))) togetherWith
                                                    (slideOutHorizontally(tween(160)) { it / 10 } + fadeOut(tween(140)))
                                        }
                                    }
                                },
                                label = "mainTabTransition",
                            ) { tab ->
                                when (tab) {
                                    FfiAppTab.STATS -> StatsScreen(
                                        state = state,
                                        onCommand = onCommand,
                                        onBack = { onCommand(FfiCommand.SwitchTab(FfiAppTab.ALIASES)) },
                                    )
                                    FfiAppTab.MAIL -> MailHubScreen(
                                        state = state,
                                        onCommand = onCommand,
                                        onShowMessage = { msg -> showToast(msg) },
                                    )
                                    FfiAppTab.ALIASES -> AliasesTab(
                                        state = state,
                                        inBulkMode = inBulkMode,
                                        isOverlayOpen = state.selectedAlias != null ||
                                            showSecurityAndKeys ||
                                            showDeliveryLogs ||
                                            pauseSheetAlias != null,
                                        searchFocusRequester = searchFocusRequester,
                                        requestSearchFocus = requestSearchFocus,
                                        onSearchFocused = { requestSearchFocus = false },
                                        onOpenStats = { onCommand(FfiCommand.SwitchTab(FfiAppTab.STATS)) },
                                        onCommand = onCommand,
                                        onCopyAlias = { alias ->
                                            copySensitiveValue("Mailx alias", alias.email, "Copied alias")
                                        },
                                        onOpenSendSheet = { sendSheetAlias = it },
                                        onOpenPauseSheet = { pauseSheetAlias = it },
                                        onRequestForgetAlias = { singleForgetAlias = it },
                                        onShowMessage = { msg -> showToast(msg) },
                                    )
                                    FfiAppTab.RULES -> RulesScreen(
                                        state = state,
                                        onCommand = onCommand,
                                    )
                                    FfiAppTab.SETTINGS -> SettingsTab(
                                        state = state,
                                        onOpenSubscription = { showSubscriptionSheet = true },
                                        onOpenAppearance = { showThemeSheet = true },
                                        onOpenQuickTileAndWidgets = { showQuickTileSheet = true },
                                        onOpenMailxSettings = { showMailxSettingsSheet = true },
                                        onOpenAliasAlerts = { showAliasAlertsSheet = true },
                                        onOpenSecurityAndKeys = { showSecurityAndKeys = true },
                                        onOpenDeliveryLogs = { showDeliveryLogs = true },
                                        onOpenCsvTransfer = { showCsvTransferSheet = true },
                                        onOpenNotices = { showNoticesSheet = true },
                                        onOpenCheckUpdates = {
                                            showUpdateSheet = true
                                            onCommand(
                                                FfiCommand.CheckAppUpdate(
                                                    manifestUrl = BuildConfig.UPDATE_MANIFEST_URL,
                                                    currentVersion = BuildConfig.VERSION_NAME,
                                                ),
                                            )
                                        },
                                        onOpenAbout = { showAboutSheet = true },
                                        onRequestSignOut = { showSignOutConfirm = true },
                                    )
                                }
                            }
                        }
                    }

                    // Subtle bottom fade scrim so scrolling cards glide smoothly under the floating dock
                    if (inBulkMode || !isWideScreen) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(106.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                                            MaterialTheme.colorScheme.background,
                                        ),
                                    ),
                                ),
                        )
                    }

                    if (inBulkMode) {
                        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                            HorizontalFloatingBulkToolbar(
                                selectedCount = bulkCount,
                                isTrashView = state.activeFilter == FfiAliasFilter.TRASH,
                                isFullWeb = isFullWeb,
                                onEnable = { onCommand(FfiCommand.BulkEnable(true)) },
                                onDisable = { onCommand(FfiCommand.BulkEnable(false)) },
                                onPin = { onCommand(FfiCommand.BulkPin(true)) },
                                onPause = { showBulkPauseSheet = true },
                                onDelete = { showBulkDeleteSheet = true },
                                onRestore = { onCommand(FfiCommand.BulkRestore) },
                                onForget = { showBulkForgetDialog = true },
                                onExit = { onCommand(FfiCommand.ClearBulkSelection) },
                            )
                        }
                    } else if (!isWideScreen) {
                        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                            FloatingPillNavDock(
                                activeTab = dockHighlightTab,
                                onSelectTab = { onCommand(FfiCommand.SwitchTab(it)) },
                            )
                        }
                    }

                    if (state.activeTab == FfiAppTab.ALIASES && !inBulkMode) {
                        NytheFabMenuOverlay(
                            expanded = fabMenuExpanded,
                            onToggle = { fabMenuExpanded = it },
                            onQuickRandom = ::triggerQuickRandomAlias,
                            onCustomAlias = {
                                createAliasPreset = FfiAliasFormat.CUSTOM
                                showCreateAliasSheet = true
                            },
                            onWildcardAlias = {
                                createAliasPreset = FfiAliasFormat.WILDCARD
                                showCreateAliasSheet = true
                            },
                            modifier = Modifier.navigationBarsPadding(),
                        )
                    }
                }
            }
        }

        // Animated full-screen sub-screen overlays (preserve scroll position beneath)
        AnimatedVisibility(
            visible = state.selectedAlias != null && !showSecurityAndKeys && !showDeliveryLogs,
            enter = subScreenEnter,
            exit = subScreenExit,
            modifier = Modifier.fillMaxSize(),
        ) {
            val activeAlias = state.selectedAlias ?: lastSelectedAlias
            if (activeAlias != null) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    AliasDetailScreen(
                        alias = activeAlias,
                        state = state,
                        onCommand = onCommand,
                        onShowMessage = { msg -> showToast(msg) },
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showSecurityAndKeys,
            enter = subScreenEnter,
            exit = subScreenExit,
            modifier = Modifier.fillMaxSize(),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxSize(),
            ) {
                SecurityAndKeysScreen(
                    state = state,
                    onCommand = onCommand,
                    onAppLockToggledOn = onAppLockToggledOn,
                    onShowMessage = { msg -> showToast(msg) },
                    onClose = { showSecurityAndKeys = false },
                    shouldAutoRefresh = !hasLoadedSecurityOnce,
                    onAutoRefreshed = { hasLoadedSecurityOnce = true },
                )
            }
        }

        AnimatedVisibility(
            visible = showDeliveryLogs && !showSecurityAndKeys,
            enter = subScreenEnter,
            exit = subScreenExit,
            modifier = Modifier.fillMaxSize(),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxSize(),
            ) {
                DeliveryLogsScreen(
                    state = state,
                    onCommand = onCommand,
                    onShowMessage = { msg -> showToast(msg) },
                    onClose = { showDeliveryLogs = false },
                    shouldAutoRefresh = !hasLoadedLogsOnce,
                    onAutoRefreshed = { hasLoadedLogsOnce = true },
                )
            }
        }

        // Selectable Snackbar Overlay (1A Floating Pill / 1B Top Banner / 1C Split Card)
        val hasOverlayOpen = state.selectedAlias != null || showSecurityAndKeys || showDeliveryLogs
        val isTopBanner = state.uiPrefs.snackbarStyle == FfiSnackbarStyle.TOP_BANNER
        AnimatedVisibility(
            visible = activeToast != null,
            enter = if (isTopBanner) {
                slideInVertically(NytheMotion.spatialSpring(reducedMotion)) { -it } + fadeIn(tween(180))
            } else {
                slideInVertically(NytheMotion.spatialSpring(reducedMotion)) { it / 2 } + fadeIn(tween(180))
            },
            exit = if (isTopBanner) {
                slideOutVertically(tween(160)) { -it } + fadeOut(tween(140))
            } else {
                slideOutVertically(tween(160)) { it / 2 } + fadeOut(tween(140))
            },
            modifier = Modifier
                .align(if (isTopBanner) Alignment.TopCenter else Alignment.BottomCenter)
                .then(
                    if (isTopBanner) {
                        Modifier
                            .statusBarsPadding()
                            .padding(top = 8.dp)
                    } else {
                        Modifier
                            .navigationBarsPadding()
                            .padding(
                                bottom = when {
                                    hasOverlayOpen -> 16.dp
                                    state.activeTab == FfiAppTab.ALIASES && !inBulkMode -> 146.dp
                                    else -> 82.dp
                                },
                            )
                    },
                ),
        ) {
            activeToast?.let { toast ->
                NytheSnackbarOverlay(
                    style = state.uiPrefs.snackbarStyle,
                    message = toast.message,
                    isError = toast.isError,
                    email = toast.email,
                    actionLabel = toast.actionLabel,
                    onAction = toast.onAction,
                    onDismiss = {
                        if (activeToast?.id == toast.id) {
                            activeToast = null
                        }
                    },
                )
            }
        }
    }

    if (showAboutSheet) {
        AboutNytheSheet(
            iconChoice = state.uiPrefs.appIcon,
            onShowMessage = { msg -> showToast(msg) },
            onDismiss = { showAboutSheet = false },
        )
    }

    if (showSignOutConfirm) {
        SignOutConfirmSheet(
            userEmail = state.userEmail,
            isFullWeb = isFullWeb,
            privacyMasked = state.uiPrefs.privacyMaskEnabled,
            onConfirmSignOut = {
                showSignOutConfirm = false
                onCommand(FfiCommand.SignOut)
            },
            onDismiss = { showSignOutConfirm = false },
        )
    }

    if (showSubscriptionSheet) {
        state.subscription?.let { sub ->
            SubscriptionDetailSheet(
                subscription = sub,
                state = state,
                onCopyValue = { label, value, msg -> copySensitiveValue(label, value, msg) },
                onJumpToSecurity = {
                    showSubscriptionSheet = false
                    showSecurityAndKeys = true
                },
                onShowMessage = { msg -> showToast(msg) },
                onDismiss = { showSubscriptionSheet = false },
            )
        }
    }

    if (showNoticesSheet) {
        ServiceNoticesSheet(
            announcements = state.announcements,
            onRefresh = { onCommand(FfiCommand.RefreshAnnouncements) },
            onMarkAllRead = { onCommand(FfiCommand.MarkAllNoticesRead) },
            onSelectNotice = { readingNoticeId = it.id },
            onDismiss = { showNoticesSheet = false },
        )
    }

    readingNoticeId?.let { activeNoticeId ->
        val idx = state.announcements.indexOfFirst { it.id == activeNoticeId }
        val activeNotice = state.announcements.getOrNull(idx)
        if (activeNotice != null) {
            AnnouncementDetailDialog(
                announcement = activeNotice,
                onDismissForever = null,
                onMarkRead = { id -> onCommand(FfiCommand.MarkNoticeRead(id)) },
                onPrevNotice = if (idx > 0) {
                    { readingNoticeId = state.announcements[idx - 1].id }
                } else {
                    null
                },
                onNextNotice = if (idx in 0 until state.announcements.lastIndex) {
                    { readingNoticeId = state.announcements[idx + 1].id }
                } else {
                    null
                },
                onShowMessage = { msg -> showToast(msg) },
                onClose = { readingNoticeId = null },
            )
        }
    }

    if (showCreateAliasSheet) {
        CreateAliasSheet(
            state = state,
            onCommand = onCommand,
            onDismiss = {
                showCreateAliasSheet = false
                createAliasPreset = null
            },
            initialFormat = createAliasPreset,
        )
    }

    sendSheetAlias?.let { alias ->
        val contactsForAlias = remember(state.aliasContacts, alias.id) {
            state.aliasContacts.filter { it.aliasId == alias.id }
        }
        SendFromAliasSheet(
            alias = alias,
            savedContacts = contactsForAlias,
            initialTargetEmail = sendSheetInitialTarget,
            onRecordContact = { targetEmail, displayName ->
                onCommand(
                    FfiCommand.SaveAliasContact(
                        aliasId = alias.id,
                        targetEmail = targetEmail,
                        displayName = displayName,
                    ),
                )
            },
            onDismiss = {
                sendSheetAlias = null
                sendSheetInitialTarget = ""
            },
            onMessage = { msg -> showToast(msg) },
        )
    }

    if (showBulkPauseSheet) {
        PauseDurationSheet(
            title = "Pause $bulkCount Aliases",
            subtitle = "Choose how long to pause the selected aliases.",
            onConfirm = { value, unit ->
                onCommand(FfiCommand.BulkPause(value = value, unit = unit))
            },
            onDismiss = { showBulkPauseSheet = false },
        )
    }

    pauseSheetAlias?.let { aliasToPause ->
        PauseDurationSheet(
            title = "Pause Alias",
            subtitle = aliasToPause.note.ifBlank { aliasToPause.email },
            onConfirm = { value, unit ->
                onCommand(FfiCommand.PauseAlias(aliasId = aliasToPause.id, value = value, unit = unit))
            },
            onDismiss = { pauseSheetAlias = null },
        )
    }

    if (showBulkDeleteSheet) {
        SmartDeleteAliasSheet(
            alias = null,
            bulkCount = bulkCount,
            isFullWebSession = isFullWeb,
            onPauseInstead = {
                showBulkDeleteSheet = false
                showBulkPauseSheet = true
            },
            onConfirmTrash = {
                showBulkDeleteSheet = false
                onCommand(FfiCommand.BulkDelete)
            },
            onDismiss = { showBulkDeleteSheet = false },
        )
    }

    if (showBulkForgetDialog) {
        NytheAtelierDialog(
            onDismissRequest = { showBulkForgetDialog = false },
            icon = NytheIcons.DeleteForever,
            iconTint = MaterialTheme.colorScheme.error,
            title = "Forget Selected Custom Aliases?",
            subtitle = "Permanent erasure",
            confirmLabel = "Forget Forever",
            confirmDestructive = true,
            onConfirm = {
                showBulkForgetDialog = false
                onCommand(FfiCommand.BulkForget)
            },
        ) {
            Text(
                text = "Only deleted aliases belonging to custom domains will be permanently erased. Built-in domain aliases stay reserved.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    singleForgetAlias?.let { target ->
        NytheAtelierDialog(
            onDismissRequest = { singleForgetAlias = null },
            icon = NytheIcons.DeleteForever,
            iconTint = MaterialTheme.colorScheme.error,
            title = "Forget Custom Alias?",
            subtitle = "Permanent erasure",
            confirmLabel = "Forget Forever",
            confirmDestructive = true,
            onConfirm = {
                singleForgetAlias = null
                onCommand(FfiCommand.ForgetAliasPermanently(target.id))
            },
        ) {
            Text(
                text = "Permanently erase ${target.email}? This action cannot be undone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showThemeSheet) {
        ThemeAndIconSheet(
            prefs = state.uiPrefs,
            onCommand = onCommand,
            onDismiss = { showThemeSheet = false },
        )
    }

    if (showQuickTileSheet) {
        QuickTileAndWidgetsSheet(
            state = state,
            onShowMessage = { msg -> showToast(msg) },
            onDismiss = { showQuickTileSheet = false },
        )
    }

    if (showMailxSettingsSheet) {
        MailxSettingsSheet(
            state = state,
            onCommand = onCommand,
            onDismiss = { showMailxSettingsSheet = false },
        )
    }

    if (showAliasAlertsSheet) {
        AliasAlertsSheet(
            state = state,
            onCommand = onCommand,
            onCheckNow = onCheckAliasActivityNow,
            onShowMessage = { msg -> showToast(msg) },
            onDismiss = { showAliasAlertsSheet = false },
        )
    }

    if (showCsvTransferSheet) {
        CsvTransferSheet(
            state = state,
            onCommand = onCommand,
            onShowMessage = { msg -> showToast(msg) },
            onJumpToDomains = {
                onCommand(FfiCommand.SetMailSection(FfiMailSection.DOMAINS))
                onCommand(FfiCommand.SwitchTab(FfiAppTab.MAIL))
            },
            onDismiss = { showCsvTransferSheet = false },
        )
    }

    if (showTrackersReportSheet) {
        TrackersReportSheet(
            initialInput = trackersReportInitialInput,
            onShowMessage = { msg -> showToast(msg) },
            onDismiss = {
                showTrackersReportSheet = false
                trackersReportInitialInput = ""
            },
        )
    }

    if (BuildConfig.SELF_UPDATER_ENABLED && (showUpdateSheet || state.updateCheck != null)) {
        val activeUpdate = state.updateCheck ?: FfiUpdateCheck(
            isChecking = true,
            isUpdateAvailable = false,
            currentVersion = BuildConfig.VERSION_NAME,
            latestVersion = "",
            tag = "",
            releaseUrl = "",
            publishedAt = "",
            changelog = "",
            errorMessage = "",
        )
        UpdateCheckSheet(
            update = activeUpdate,
            onShowMessage = { msg -> showToast(msg) },
            onRetry = {
                onCommand(
                    FfiCommand.CheckAppUpdate(
                        manifestUrl = BuildConfig.UPDATE_MANIFEST_URL,
                        currentVersion = BuildConfig.VERSION_NAME,
                    ),
                )
            },
            onDismiss = {
                showUpdateSheet = false
                onCommand(FfiCommand.ClearUpdateCheck)
            },
        )
    }
}

@Composable
private fun HorizontalFloatingBulkToolbar(
    selectedCount: Int,
    isTrashView: Boolean,
    isFullWeb: Boolean,
    onEnable: () -> Unit,
    onDisable: () -> Unit,
    onPin: () -> Unit,
    onPause: () -> Unit,
    onDelete: () -> Unit,
    onRestore: () -> Unit,
    onForget: () -> Unit,
    onExit: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = semanticColors.atelier.dockBg,
            border = BorderStroke(1.dp, semanticColors.atelier.dockBorder),
            shadowElevation = if (semanticColors.isDark) 0.dp else 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
        ) {
            if (!isFullWeb) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = NytheIcons.Lock,
                            contentDescription = null,
                            tint = semanticColors.warning,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Bulk actions require Email sign-in",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = onExit) {
                        Text("Exit", fontWeight = FontWeight.Bold)
                    }
                }
            } else if (isTrashView) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(5.dp),
                ) {
                    BulkCapsuleButton(
                        label = "Restore ($selectedCount)",
                        icon = NytheIcons.RestoreFromTrash,
                        containerColor = semanticColors.segActiveBg,
                        contentColor = semanticColors.segActiveFg,
                        startRadius = 25.dp,
                        endRadius = 10.dp,
                        onClick = onRestore,
                        modifier = Modifier.weight(1.15f),
                    )
                    BulkCapsuleButton(
                        label = "Forget",
                        icon = NytheIcons.DeleteForever,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.error,
                        startRadius = 10.dp,
                        endRadius = 25.dp,
                        onClick = onForget,
                        modifier = Modifier.weight(0.85f),
                    )
                }
            } else {
                // Approved Bulk 3A: Zero-Scroll 5 Equal-Width Slots (On | Off | Pin | Pause | Trash)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(5.dp),
                ) {
                    BulkSlotButton(
                        label = "On",
                        icon = NytheIcons.ToggleOn,
                        containerColor = semanticColors.segActiveBg,
                        contentColor = semanticColors.segActiveFg,
                        startRadius = 25.dp,
                        endRadius = 10.dp,
                        onClick = onEnable,
                        modifier = Modifier.weight(1f),
                    )
                    BulkSlotButton(
                        label = "Off",
                        icon = NytheIcons.ToggleOff,
                        containerColor = semanticColors.segBg,
                        contentColor = semanticColors.segFg,
                        startRadius = 10.dp,
                        endRadius = 10.dp,
                        onClick = onDisable,
                        modifier = Modifier.weight(1f),
                    )
                    BulkSlotButton(
                        label = "Pin",
                        icon = NytheIcons.PushPin,
                        containerColor = semanticColors.segBg,
                        contentColor = semanticColors.segFg,
                        startRadius = 10.dp,
                        endRadius = 10.dp,
                        onClick = onPin,
                        modifier = Modifier.weight(1f),
                    )
                    BulkSlotButton(
                        label = "Pause",
                        icon = NytheIcons.PauseCircle,
                        containerColor = semanticColors.segBg,
                        contentColor = semanticColors.segFg,
                        startRadius = 10.dp,
                        endRadius = 10.dp,
                        onClick = onPause,
                        modifier = Modifier.weight(1f),
                    )
                    BulkSlotButton(
                        label = "Trash",
                        icon = NytheIcons.Delete,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.error,
                        startRadius = 10.dp,
                        endRadius = 25.dp,
                        onClick = onDelete,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun BulkSlotButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    startRadius: Dp,
    endRadius: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalNytheReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.94f else 1f,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "bulkSlotScale",
    )
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(
            topStart = startRadius,
            bottomStart = startRadius,
            topEnd = endRadius,
            bottomEnd = endRadius,
        ),
        color = containerColor,
        modifier = modifier
            .fillMaxHeight()
            .scale(scale),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 2.dp),
        ) {
            Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(16.dp))
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

@Composable
private fun BulkCapsuleButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    startRadius: Dp,
    endRadius: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalNytheReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.94f else 1f,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "bulkBtnScale",
    )
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(
            topStart = startRadius,
            bottomStart = startRadius,
            topEnd = endRadius,
            bottomEnd = endRadius,
        ),
        color = containerColor,
        modifier = modifier
            .fillMaxHeight()
            .scale(scale),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        ) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun toggleSearchOperator(currentQuery: String, token: String): String {
    val trimmed = currentQuery.trim()
    val parts = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }.toMutableList()
    val existingIdx = parts.indexOfFirst { it.equals(token, ignoreCase = true) }
    if (existingIdx >= 0) {
        parts.removeAt(existingIdx)
        return parts.joinToString(" ")
    }
    if (token.endsWith(":")) {
        return if (trimmed.isEmpty()) token else "$trimmed $token"
    }
    parts.add(token)
    return parts.joinToString(" ")
}

@Composable
private fun AliasesTab(
    state: FfiAppSnapshot,
    inBulkMode: Boolean,
    isOverlayOpen: Boolean,
    searchFocusRequester: FocusRequester,
    requestSearchFocus: Boolean,
    onSearchFocused: () -> Unit,
    onOpenStats: () -> Unit,
    onCommand: (FfiCommand) -> Unit,
    onCopyAlias: (FfiAliasRow) -> Unit,
    onOpenSendSheet: (FfiAliasRow) -> Unit,
    onOpenPauseSheet: (FfiAliasRow) -> Unit,
    onRequestForgetAlias: (FfiAliasRow) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val reducedMotion = LocalNytheReducedMotion.current
    val context = LocalContext.current
    val selectedBulkSet = remember(state.selectedBulkIds) { state.selectedBulkIds.toSet() }
    val isFullWeb = state.sessionKind == FfiSessionKind.FULL_WEB
    var dismissedAnnouncementKey by remember(context) {
        mutableStateOf(loadDismissedAnnouncementKey(context))
    }
    var readingAnnouncement by remember { mutableStateOf<FfiAnnouncement?>(null) }
    var searchOpen by remember { mutableStateOf(state.searchQuery.isNotEmpty()) }
    var searchFocused by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showPrivacyMaskWarning by remember { mutableStateOf(false) }

    val topAnnouncement = state.announcements.firstOrNull()
    val announcementKey = topAnnouncement?.let { announcementFingerprint(it.title, it.body) }

    fun dismissAnnouncement(key: String) {
        dismissedAnnouncementKey = key
        saveDismissedAnnouncementKey(context, key)
    }

    val searchFieldState = rememberTextFieldState(initialText = state.searchQuery)

    LaunchedEffect(searchFieldState) {
        snapshotFlow { searchFieldState.text.toString() }.collect { typed ->
            if (typed != state.searchQuery) {
                onCommand(FfiCommand.SetSearchQuery(typed))
            }
        }
    }

    LaunchedEffect(state.searchQuery) {
        if (state.searchQuery != searchFieldState.text.toString()) {
            searchFieldState.setTextAndPlaceCursorAtEnd(state.searchQuery)
        }
        if (state.searchQuery.isNotEmpty()) {
            searchOpen = true
        }
    }

    LaunchedEffect(requestSearchFocus) {
        if (requestSearchFocus) {
            searchOpen = true
            delay(80)
            try {
                searchFocusRequester.requestFocus()
            } catch (_: Exception) {
                // Focus target not attached yet
            }
            onSearchFocused()
        }
    }

    val displayedAliases = state.visibleAliases
    val isTrash = state.activeFilter == FfiAliasFilter.TRASH
    val showSections = !isTrash &&
        state.activeFilter == FfiAliasFilter.ALL &&
        state.searchQuery.isBlank()
    val pinnedAliases = remember(displayedAliases, showSections) {
        if (showSections) displayedAliases.filter { it.pinned } else emptyList()
    }
    val regularAliases = remember(displayedAliases, showSections) {
        if (showSections) displayedAliases.filter { !it.pinned } else displayedAliases
    }

    val searchBorderColor by animateColorAsState(
        targetValue = if (searchFocused || state.searchQuery.isNotEmpty()) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.62f)
        } else {
            semanticColors.atelier.cardBorder
        },
        animationSpec = tween(180),
        label = "searchBorder",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = NytheTokens.ScreenHorizontalPadding),
    ) {
        // 1. Top Header or Approved Bulk 3A Selection Bar
        if (inBulkMode) {
            Surface(
                shape = CircleShape,
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 10.dp)
                    .height(50.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxSize()
                        .nytheAtelierSurface(
                            tokens = semanticColors.atelier,
                            topRadius = 25.dp,
                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.40f),
                        )
                        .padding(horizontal = 8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            onClick = { onCommand(FfiCommand.ClearBulkSelection) },
                            shape = CircleShape,
                            color = semanticColors.segBg,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    NytheIcons.Close,
                                    contentDescription = "Clear selection",
                                    tint = semanticColors.segFg,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Text(
                            text = "${state.selectedBulkIds.size} selected",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            onClick = { onCommand(FfiCommand.SelectAllVisibleBulk) },
                            shape = CircleShape,
                            color = semanticColors.segActiveBg,
                        ) {
                            Text(
                                text = "Select all",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.segActiveFg,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                        Surface(
                            onClick = { onCommand(FfiCommand.ClearBulkSelection) },
                            shape = CircleShape,
                            color = semanticColors.segBg,
                        ) {
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = semanticColors.segFg,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
        } else {
            val sFwd = remember(state.visibleAliases, state.stats) {
                if (state.stats.total90dForwards > 0L) {
                    state.stats.total90dForwards
                } else {
                    state.visibleAliases.sumOf { it.forwards }
                }
            }
            val sBlk = remember(state.visibleAliases, state.stats) {
                if (state.stats.total90dBlocks > 0L) {
                    state.stats.total90dBlocks
                } else {
                    state.visibleAliases.sumOf { it.blocks }
                }
            }
            val activeTotal = remember(state.totalAliases, state.trashCount, displayedAliases.size) {
                val nonTrash = state.totalAliases.toInt() - state.trashCount.toInt()
                if (nonTrash > 0) nonTrash else displayedAliases.size
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        dev.nythe.app.ui.components.NytheBrandIcon(
                            choice = state.uiPrefs.appIcon,
                            cornerRadius = 10.dp,
                            modifier = Modifier.size(30.dp),
                        )
                        Text(
                            text = "Nythe",
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 23.sp),
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.6).sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (state.uiPrefs.privacyMaskEnabled) {
                            Surface(
                                onClick = {
                                    onCommand(buildSetUiPrefsCommand(state.uiPrefs, privacyMaskEnabled = false))
                                    onShowMessage("Privacy Mask disabled")
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    Icon(
                                        imageVector = NytheIcons.VisibilityOff,
                                        contentDescription = "Disable Privacy Mask",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = "Masked",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }

                    Box {
                        val searchActive = searchOpen || state.searchQuery.isNotEmpty()
                        val sortActive = state.activeSort != FfiAliasSort.NEWEST || state.uiPrefs.privacyMaskEnabled
                        NytheConnectedIconGroup(
                            actions = listOf(
                                NytheConnectedIconAction(
                                    icon = NytheIcons.Search,
                                    contentDescription = if (searchActive) "Close search" else "Search aliases",
                                    active = searchActive,
                                    onClick = {
                                        if (searchOpen && state.searchQuery.isEmpty()) {
                                            searchOpen = false
                                        } else if (searchOpen) {
                                            searchFieldState.setTextAndPlaceCursorAtEnd("")
                                            onCommand(FfiCommand.SetSearchQuery(""))
                                            searchOpen = false
                                        } else {
                                            searchOpen = true
                                        }
                                    },
                                ),
                                NytheConnectedIconAction(
                                    icon = NytheIcons.Sort,
                                    contentDescription = "Sort and privacy options",
                                    active = sortActive,
                                    onClick = { showSortMenu = true },
                                ),
                            ),
                        )
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                            shape = RoundedCornerShape(22.dp),
                            containerColor = semanticColors.atelier.cardBgPressed,
                        ) {
                            val sorts = listOf(
                                FfiAliasSort.NEWEST to "Newest first",
                                FfiAliasSort.OLDEST to "Oldest first",
                                FfiAliasSort.NAME_ASC to "Name (A → Z)",
                                FfiAliasSort.NAME_DESC to "Name (Z → A)",
                                FfiAliasSort.MOST_ACTIVE to "Most active",
                            )
                            for ((sort, label) in sorts) {
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    trailingIcon = if (state.activeSort == sort) {
                                        { Icon(NytheIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        showSortMenu = false
                                        onCommand(FfiCommand.SetAliasSort(sort))
                                    },
                                )
                            }
                            HorizontalDivider(color = semanticColors.hairlineBorder)
                            DropdownMenuItem(
                                text = { Text("Privacy Mask") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (state.uiPrefs.privacyMaskEnabled) NytheIcons.VisibilityOff else NytheIcons.Visibility,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                trailingIcon = if (state.uiPrefs.privacyMaskEnabled) {
                                    { Icon(NytheIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                } else {
                                    null
                                },
                                onClick = {
                                    showSortMenu = false
                                    if (state.uiPrefs.privacyMaskEnabled) {
                                        onCommand(buildSetUiPrefsCommand(state.uiPrefs, privacyMaskEnabled = false))
                                        onShowMessage("Privacy Mask disabled")
                                    } else {
                                        showPrivacyMaskWarning = true
                                    }
                                },
                            )
                        }
                    }
                }

                // Approved Shield Active Capsule (Section 1 & 2) -> Tap opens StatsScreen
                if (!isTrash) {
                    val statsInteraction = remember { MutableInteractionSource() }
                    val statsPressed by statsInteraction.collectIsPressedAsState()
                    val statsScale by animateFloatAsState(
                        targetValue = if (statsPressed && !reducedMotion) 0.985f else 1f,
                        animationSpec = NytheMotion.reflexSpring(reducedMotion),
                        label = "shieldCapsuleScale",
                    )
                    val sparkBuckets = state.stats.daily7d
                    val maxSpark = remember(sparkBuckets) {
                        sparkBuckets.maxOfOrNull { (it.forwards + it.blocks).coerceAtLeast(0L) }?.coerceAtLeast(1L) ?: 1L
                    }

                    Surface(
                        onClick = onOpenStats,
                        interactionSource = statsInteraction,
                        shape = RoundedCornerShape(20.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .scale(statsScale),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .nytheAtelierSurface(
                                    tokens = semanticColors.atelier,
                                    topRadius = 20.dp,
                                    pressed = statsPressed,
                                )
                                .padding(horizontal = 13.dp, vertical = 10.dp),
                        ) {
                            // Glowing green shield beacon dot
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(semanticColors.success.copy(alpha = 0.18f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(semanticColors.success),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Shield Active · $activeTotal ${if (activeTotal == 1) "alias" else "aliases"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Icon(
                                            imageVector = NytheIcons.NorthEast,
                                            contentDescription = "Forwarded",
                                            tint = semanticColors.success,
                                            modifier = Modifier.size(11.dp),
                                        )
                                        Text(
                                            text = sFwd.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = semanticColors.success,
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Icon(
                                            imageVector = NytheIcons.Shield,
                                            contentDescription = "Blocked",
                                            tint = semanticColors.shieldBlocked,
                                            modifier = Modifier.size(11.dp),
                                        )
                                        Text(
                                            text = sBlk.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = semanticColors.shieldBlocked,
                                        )
                                    }
                                }
                            }

                            // Mini 7-day activity sparkline
                            if (sparkBuckets.isNotEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                                    modifier = Modifier.height(18.dp),
                                ) {
                                    for (bucket in sparkBuckets.takeLast(7)) {
                                        val total = (bucket.forwards + bucket.blocks).coerceAtLeast(0L)
                                        val barFrac = if (total == 0L) 0.18f else (total.toFloat() / maxSpark.toFloat()).coerceIn(0.24f, 1f)
                                        val barColor = when {
                                            total == 0L -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
                                            bucket.blocks > bucket.forwards -> semanticColors.shieldBlocked
                                            else -> semanticColors.success
                                        }
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .height((18f * barFrac).dp)
                                                .clip(CircleShape)
                                                .background(barColor),
                                        )
                                    }
                                }
                            }

                            Icon(
                                imageVector = NytheIcons.KeyboardArrowRight,
                                contentDescription = "Open stats",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Smooth Expandable Smart Search Drawer + Real Rust Operator Chips (Section 9B)
            AnimatedVisibility(
                visible = searchOpen || state.searchQuery.isNotEmpty(),
                enter = expandVertically(NytheMotion.spatialSpring(reducedMotion)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(170)) + fadeOut(tween(130)),
            ) {
                val searchRadius = 22.dp
                Surface(
                    shape = RoundedCornerShape(searchRadius),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .nytheAtelierSurface(
                                tokens = semanticColors.atelier,
                                topRadius = searchRadius,
                                borderColor = searchBorderColor,
                            )
                            .padding(horizontal = 13.dp, vertical = 11.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = NytheIcons.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.weight(1f),
                            ) {
                                if (searchFieldState.text.isEmpty()) {
                                    Text(
                                        text = if (isTrash) {
                                            "Search deleted aliases…"
                                        } else {
                                            "Search aliases, notes, or tag: / domain:…"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    state = searchFieldState,
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(searchFocusRequester)
                                        .onFocusChanged { searchFocused = it.isFocused },
                                )
                            }
                            Surface(
                                onClick = {
                                    if (searchFieldState.text.isNotEmpty()) {
                                        searchFieldState.setTextAndPlaceCursorAtEnd("")
                                        onCommand(FfiCommand.SetSearchQuery(""))
                                    } else {
                                        searchOpen = false
                                    }
                                },
                                shape = CircleShape,
                                color = semanticColors.segBg,
                                modifier = Modifier.size(26.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        NytheIcons.Clear,
                                        contentDescription = "Clear or close search",
                                        tint = semanticColors.segFg,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                        }

                        if (!isTrash) {
                            val currentTokens = remember(state.searchQuery) {
                                state.searchQuery
                                    .trim()
                                    .split(Regex("\\s+"))
                                    .map { it.lowercase(Locale.US) }
                                    .toSet()
                            }
                            val quickDomains = remember(state.defaults.builtInDomains) {
                                state.defaults.builtInDomains.take(2)
                            }
                            val operators = remember(quickDomains) {
                                buildList {
                                    add("has:blocks" to "has:blocks")
                                    add("is:paused" to "is:paused")
                                    add("is:pinned" to "is:pinned")
                                    add("is:wildcard" to "is:wildcard")
                                    add("is:custom" to "is:custom")
                                    add("tag:" to "tag:")
                                    for (d in quickDomains) add("domain:$d" to "@$d")
                                }
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                items(operators, key = { it.first }) { (opToken, opLabel) ->
                                    val isSelected = if (opToken.endsWith(":")) {
                                        currentTokens.any { it.startsWith(opToken) }
                                    } else {
                                        opToken in currentTokens
                                    }
                                    NytheMorphChip(
                                        label = opLabel,
                                        selected = isSelected,
                                        onClick = {
                                            val updated = toggleSearchOperator(
                                                searchFieldState.text.toString(),
                                                opToken,
                                            )
                                            searchFieldState.setTextAndPlaceCursorAtEnd(updated)
                                            onCommand(FfiCommand.SetSearchQuery(updated))
                                        },
                                        surfaceColor = semanticColors.segBg,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Dismissible Mailx Service Notice Strip
        if (topAnnouncement != null && dismissedAnnouncementKey != announcementKey) {
            CompactAnnouncementStrip(
                announcement = topAnnouncement,
                onRead = { readingAnnouncement = topAnnouncement },
                onDismiss = { announcementKey?.let(::dismissAnnouncement) },
            )
        }

        readingAnnouncement?.let { notice ->
            AnnouncementDetailDialog(
                announcement = notice,
                onDismissForever = {
                    dismissAnnouncement(announcementFingerprint(notice.title, notice.body))
                    readingAnnouncement = null
                },
                onClose = { readingAnnouncement = null },
                onShowMessage = onShowMessage,
            )
        }

        if (state.sessionKind == FfiSessionKind.ACCESS_KEY_API) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = semanticColors.warningContainer,
                border = BorderStroke(1.dp, semanticColors.warning.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
            ) {
                Text(
                    text = "Access Key · Alias management only",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = semanticColors.warning,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }

        // 3. Connected Filter Bar (`All · Active · Paused · Pinned · Trash`)
        if (!inBulkMode) {
            NytheSlidingFilterTrack(
                items = listOf(
                    SlidingFilterItem(FfiAliasFilter.ALL, "All"),
                    SlidingFilterItem(FfiAliasFilter.ACTIVE, "Active"),
                    SlidingFilterItem(FfiAliasFilter.PAUSED, "Paused"),
                    SlidingFilterItem(FfiAliasFilter.PINNED, "Pinned"),
                    SlidingFilterItem(
                        value = FfiAliasFilter.TRASH,
                        label = "Trash",
                        badge = state.trashCount.takeIf { it > 0u }?.toString(),
                        isDestructive = true,
                    ),
                ),
                selected = state.activeFilter,
                onSelect = { onCommand(FfiCommand.SetAliasFilter(it)) },
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }

        // 4. Alias List with Smooth Pull-to-Refresh, 6 Selectable Shapes & contentType Optimization
        val cardGap = if (state.uiPrefs.aliasCardStyle == FfiAliasCardStyle.COMPACT_RIBBON) {
            NytheTokens.CardGapCompact
        } else {
            NytheTokens.CardGapSpacious
        }

        NythePullToRefreshBox(
            isRefreshing = state.isRefreshing && !isOverlayOpen,
            onRefresh = { onCommand(FfiCommand.RefreshAliases) },
            modifier = Modifier.fillMaxSize(),
        ) {
            if (displayedAliases.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (state.searchQuery.isNotEmpty()) {
                            "No matching aliases"
                        } else if (isTrash) {
                            "Trash is empty"
                        } else {
                            "No aliases yet. Tap + or pull down to refresh."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(cardGap),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 196.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (showSections && pinnedAliases.isNotEmpty()) {
                        item(key = "hdr_pinned", contentType = "section_header") {
                            NytheSectionHeader(
                                title = "Pinned",
                                meta = pinnedAliases.size.toString(),
                                leadingIcon = NytheIcons.Star,
                                modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
                            )
                        }
                        itemsIndexed(
                            items = pinnedAliases,
                            key = { _, a -> "pin_${a.id}" },
                            contentType = { _, a -> if (a.deleted) "alias_trash" else state.uiPrefs.aliasCardStyle.name },
                        ) { _, alias ->
                            val isSelected = alias.id in selectedBulkSet
                            val itemMod = if (reducedMotion) Modifier else Modifier.animateItem()
                            NytheAliasCard(
                                alias = alias,
                                style = state.uiPrefs.aliasCardStyle,
                                showRecessedCopyBar = state.uiPrefs.showRecessedCopyBar,
                                showTelemetryBar = state.uiPrefs.showCardTelemetryBar,
                                privacyMasked = state.uiPrefs.privacyMaskEnabled,
                                isSelectedBulk = isSelected,
                                bulkModeActive = inBulkMode,
                                isFullWebSession = isFullWeb,
                                onOpenDetail = { onCommand(FfiCommand.OpenAliasDetail(alias.id)) },
                                onToggleBulk = { onCommand(FfiCommand.ToggleBulkSelect(alias.id)) },
                                onCopy = { onCopyAlias(alias) },
                                onPauseOrResume = {
                                    if (alias.paused || !alias.enabled) {
                                        onCommand(FfiCommand.ToggleAliasEnabled(alias.id))
                                    } else {
                                        onOpenPauseSheet(alias)
                                    }
                                },
                                onSendFromAlias = { onOpenSendSheet(alias) },
                                onTogglePin = { onCommand(FfiCommand.ToggleAliasPinned(alias.id)) },
                                onRestore = { onCommand(FfiCommand.RestoreAlias(alias.id)) },
                                onForget = { onRequestForgetAlias(alias) },
                                modifier = itemMod,
                            )
                        }
                        if (regularAliases.isNotEmpty()) {
                            item(key = "hdr_all", contentType = "section_header") {
                                NytheSectionHeader(
                                    title = "All Aliases",
                                    meta = regularAliases.size.toString(),
                                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                                )
                            }
                        }
                    }

                    itemsIndexed(
                        items = regularAliases,
                        key = { _, a -> a.id },
                        contentType = { _, a -> if (a.deleted) "alias_trash" else state.uiPrefs.aliasCardStyle.name },
                    ) { _, alias ->
                        val isSelected = alias.id in selectedBulkSet
                        val itemMod = if (reducedMotion) Modifier else Modifier.animateItem()
                        NytheAliasCard(
                            alias = alias,
                            style = state.uiPrefs.aliasCardStyle,
                            showRecessedCopyBar = state.uiPrefs.showRecessedCopyBar,
                            showTelemetryBar = state.uiPrefs.showCardTelemetryBar,
                            privacyMasked = state.uiPrefs.privacyMaskEnabled,
                            isSelectedBulk = isSelected,
                            bulkModeActive = inBulkMode,
                            isFullWebSession = isFullWeb,
                            onOpenDetail = { onCommand(FfiCommand.OpenAliasDetail(alias.id)) },
                            onToggleBulk = { onCommand(FfiCommand.ToggleBulkSelect(alias.id)) },
                            onCopy = { onCopyAlias(alias) },
                            onPauseOrResume = {
                                if (alias.paused || !alias.enabled) {
                                    onCommand(FfiCommand.ToggleAliasEnabled(alias.id))
                                } else {
                                    onOpenPauseSheet(alias)
                                }
                            },
                            onSendFromAlias = { onOpenSendSheet(alias) },
                            onTogglePin = { onCommand(FfiCommand.ToggleAliasPinned(alias.id)) },
                            onRestore = { onCommand(FfiCommand.RestoreAlias(alias.id)) },
                            onForget = { onRequestForgetAlias(alias) },
                            modifier = itemMod,
                        )
                    }
                }
            }
        }
    }

    if (showPrivacyMaskWarning) {
        val semanticColors = LocalNytheSemanticColors.current
        NytheAtelierDialog(
            onDismissRequest = { showPrivacyMaskWarning = false },
            icon = NytheIcons.VisibilityOff,
            iconTint = semanticColors.warning,
            title = "Enable Privacy Mask?",
            subtitle = "On-screen stealth protection",
            confirmLabel = "Enable Mask",
            onConfirm = {
                showPrivacyMaskWarning = false
                onCommand(buildSetUiPrefsCommand(state.uiPrefs, privacyMaskEnabled = true))
                onShowMessage("Privacy Mask enabled")
            },
        ) {
            Text(
                text = "Privacy Mask visually conceals alias local-parts, notes, and your Account ID on screen against shoulder-surfing.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Copying still copies the real alias address to your clipboard, and you can disable it anytime from the top badge or Security & Privacy.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 4-Tab Material 3 Expressive Floating Connected Pill Dock (exact Boxvi `.m3-btn-group` dock):
 * Aliases · Mail · Rules · Settings — dark/tonal rounded inner segments with 3.dp seams that
 * spring-morph into a bright full pill on selection with tactile press squish.
 */
@Composable
private fun FloatingPillNavDock(
    activeTab: FfiAppTab,
    onSelectTab: (FfiAppTab) -> Unit,
) {
    val reducedMotion = LocalNytheReducedMotion.current
    val semanticColors = LocalNytheSemanticColors.current
    val navItems = listOf(
        Triple(FfiAppTab.ALIASES, "Aliases", NytheIcons.AlternateEmail),
        Triple(FfiAppTab.MAIL, "Mail", NytheIcons.Inbox),
        Triple(FfiAppTab.RULES, "Rules", NytheIcons.Rule),
        Triple(FfiAppTab.SETTINGS, "Settings", NytheIcons.Settings),
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = semanticColors.atelier.dockBg,
            border = BorderStroke(1.dp, semanticColors.atelier.dockBorder),
            shadowElevation = if (semanticColors.isDark) 0.dp else 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp),
            ) {
                navItems.forEachIndexed { index, (tab, label, icon) ->
                    val selected = activeTab == tab
                    val baseWeight = when (tab) {
                        FfiAppTab.ALIASES -> 1.04f
                        FfiAppTab.MAIL -> 0.84f
                        FfiAppTab.RULES -> 0.90f
                        FfiAppTab.SETTINGS -> 1.14f
                        else -> 1f
                    }
                    val slotWeight by animateFloatAsState(
                        targetValue = if (selected && !reducedMotion) baseWeight + 0.15f else baseWeight,
                        animationSpec = NytheMotion.reflexSpring(reducedMotion),
                        label = "dockSlotWeight",
                    )
                    FloatingDockItem(
                        label = label,
                        icon = icon,
                        selected = selected,
                        isFirst = index == 0,
                        isLast = index == navItems.lastIndex,
                        onClick = { onSelectTab(tab) },
                        modifier = Modifier
                            .weight(slotWeight)
                            .fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingDockItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalNytheReducedMotion.current
    val semanticColors = LocalNytheSemanticColors.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val startRadius by animateDpAsState(
        targetValue = when {
            pressed && !reducedMotion -> 11.dp
            selected || isFirst -> 28.dp
            else -> 10.dp
        },
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "dockStartRadius",
    )
    val endRadius by animateDpAsState(
        targetValue = when {
            pressed && !reducedMotion -> 11.dp
            selected || isLast -> 28.dp
            else -> 10.dp
        },
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "dockEndRadius",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.94f else 1f,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "dockPressScale",
    )
    val pillBg by animateColorAsState(
        targetValue = if (selected) semanticColors.segActiveBg else semanticColors.segBg,
        animationSpec = tween(180),
        label = "dockPillBg",
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) semanticColors.segActiveFg else semanticColors.segFg,
        animationSpec = tween(180),
        label = "dockFg",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected && !reducedMotion) 1.06f else 1f,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "dockIconScale",
    )

    Surface(
        onClick = {
            if (!selected) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onClick()
        },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(
            topStart = startRadius,
            bottomStart = startRadius,
            topEnd = endRadius,
            bottomEnd = endRadius,
        ),
        color = pillBg,
        shadowElevation = if (selected) 3.dp else 0.dp,
        modifier = modifier.scale(pressScale),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fgColor,
                modifier = Modifier
                    .size(16.dp)
                    .scale(iconScale),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                fontWeight = FontWeight.Bold,
                color = fgColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NytheNavigationRail(
    activeTab: FfiAppTab,
    iconChoice: dev.nythe.ffi.FfiAppIconChoice,
    onSelectTab: (FfiAppTab) -> Unit,
) {
    val reducedMotion = LocalNytheReducedMotion.current
    val semanticColors = LocalNytheSemanticColors.current
    val haptics = LocalHapticFeedback.current
    val navItems = listOf(
        Triple(FfiAppTab.ALIASES, "Aliases", NytheIcons.AlternateEmail),
        Triple(FfiAppTab.MAIL, "Mail", NytheIcons.Inbox),
        Triple(FfiAppTab.RULES, "Rules", NytheIcons.Rule),
        Triple(FfiAppTab.SETTINGS, "Settings", NytheIcons.Settings),
    )
    NavigationRail(
        containerColor = semanticColors.toolbarBg,
        header = {
            dev.nythe.app.ui.components.NytheBrandIcon(
                choice = iconChoice,
                cornerRadius = 10.dp,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(top = 12.dp, bottom = 12.dp)
                    .size(36.dp),
            )
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            for ((tab, label, icon) in navItems) {
                val selected = activeTab == tab
                val cornerRadius by animateDpAsState(
                    targetValue = if (selected) 28.dp else 14.dp,
                    animationSpec = NytheMotion.reflexSpring(reducedMotion),
                    label = "railCorner",
                )
                val bg by animateColorAsState(
                    targetValue = if (selected) semanticColors.segActiveBg else semanticColors.segBg,
                    animationSpec = tween(180),
                    label = "railBg",
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) semanticColors.segActiveFg else semanticColors.segFg,
                    animationSpec = tween(180),
                    label = "railFg",
                )
                Surface(
                    onClick = {
                        if (!selected) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSelectTab(tab)
                    },
                    shape = RoundedCornerShape(cornerRadius),
                    color = bg,
                    shadowElevation = if (selected) 3.dp else 0.dp,
                    modifier = Modifier.width(68.dp),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = fg,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = fg,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

