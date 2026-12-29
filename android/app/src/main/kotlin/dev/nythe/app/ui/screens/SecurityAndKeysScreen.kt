package dev.nythe.app.ui.screens

import android.app.Activity
import android.app.KeyguardManager
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nythe.app.createDeviceCredentialIntent
import dev.nythe.app.promptBiometricOrCredential
import dev.nythe.app.ui.components.NytheAtelierDialog
import dev.nythe.app.ui.components.NytheAtelierInputField
import dev.nythe.app.ui.components.NytheButtonGroupOption
import dev.nythe.app.ui.components.NytheConnectedButtonGroup
import dev.nythe.app.ui.components.NytheConnectedDialogFooter
import dev.nythe.app.ui.components.NythePullToRefreshBox
import dev.nythe.app.ui.components.NytheSectionHeader
import dev.nythe.app.ui.components.NytheSubScreenTopBar
import dev.nythe.app.ui.components.NytheSwitch
import dev.nythe.app.ui.components.nytheAtelierSurface
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheReducedMotion
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.buildColoredEmailString
import dev.nythe.ffi.FfiAccessKey
import dev.nythe.ffi.FfiAppSnapshot
import dev.nythe.ffi.FfiCommand
import dev.nythe.ffi.FfiPasskeyCredential
import dev.nythe.ffi.FfiSessionKind
import dev.nythe.ffi.FfiUiPrefs
import dev.nythe.ffi.FfiValidationException
import dev.nythe.ffi.validateNewPassword
import java.time.Instant
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CancellationException

/**
 * Approved Concept C Refined (`Layered Shield Dossier` — Section 14):
 * - Single unified Security & Privacy hub for both Full Web & Access Key sessions.
 * - Clean header with compact top-right `mailx.net ↗` pill (zero giant banner, zero Vault Hardened score).
 * - Account Authentication card with FULL-ROW clickable Two-Factor Auth, Password, and Login Email.
 * - API Access Keys dossier with semantic left expiry bar (`>14d` emerald, `<=14d` amber, expired rose)
 *   and `7d | 30d | 90d | 1 yr` presets + EXTRA_IS_SENSITIVE one-time reveal.
 * - Passkeys dossier with `Add on web ↗` & sculpted 4B revoke modal.
 * - Device Protection card consolidating App Lock, Privacy Screen, opt-in Privacy Mask Mode (with warning),
 *   and opt-in Auto-Clear Clipboard (with warning + `30s | 60s` timeout selector).
 * - Compact 1-row `Delete Mailx Account ›` danger trigger opening 2-step Step-Up Password -> OTP 4B modal.
 * - Native `PredictiveBackHandler` with subtle depth scale feedback.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityAndKeysScreen(
    state: FfiAppSnapshot,
    onCommand: (FfiCommand) -> Unit,
    onAppLockToggledOn: () -> Unit = {},
    onShowMessage: (String) -> Unit,
    onClose: () -> Unit,
    shouldAutoRefresh: Boolean = true,
    onAutoRefreshed: () -> Unit = {},
) {
    val context = LocalContext.current
    val semanticColors = LocalNytheSemanticColors.current
    val reducedMotion = LocalNytheReducedMotion.current
    val isFullWeb = state.sessionKind == FfiSessionKind.FULL_WEB
    val prefs = state.uiPrefs

    val keyguardManager = remember {
        context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    }

    var backProgress by remember { mutableFloatStateOf(0f) }
    PredictiveBackHandler { progressFlow ->
        try {
            progressFlow.collect { event ->
                backProgress = event.progress
            }
            backProgress = 0f
            onClose()
        } catch (_: CancellationException) {
            backProgress = 0f
        }
    }

    var pendingAppLockTarget by remember { mutableStateOf<Boolean?>(null) }
    var showPrivacyMaskWarning by remember { mutableStateOf(false) }
    var showAutoClearWarning by remember { mutableStateOf(false) }

    var showCreateKeyDialog by remember { mutableStateOf(false) }
    var revokeKeyTarget by remember { mutableStateOf<FfiAccessKey?>(null) }
    var revokeCredentialTarget by remember { mutableStateOf<FfiPasskeyCredential?>(null) }
    var showDisableTotpDialog by remember { mutableStateOf(false) }
    var totpConfirmCode by remember { mutableStateOf("") }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showEmailDialog by remember { mutableStateOf(false) }
    var emailVerifyOtp by remember { mutableStateOf("") }
    var showDeleteAccountModal by remember { mutableStateOf(false) }

    val officialWebUrl = remember(state.serverUrl) {
        state.serverUrl
            .replace("https://api.mailx.net", "https://mailx.net", ignoreCase = true)
            .trimEnd('/')
            .ifBlank { "https://mailx.net" }
    }

    fun emitUiPrefs(
        appLockEnabled: Boolean = prefs.appLockEnabled,
        screenshotProtection: Boolean = prefs.screenshotProtection,
        privacyMaskEnabled: Boolean = prefs.privacyMaskEnabled,
        autoClearClipboardEnabled: Boolean = prefs.autoClearClipboardEnabled,
        autoClearClipboardSeconds: UInt = prefs.autoClearClipboardSeconds,
    ) {
        onCommand(
            FfiCommand.SetUiPreferences(
                themeMode = prefs.themeMode,
                themePalette = prefs.themePalette,
                appIcon = prefs.appIcon,
                appLockEnabled = appLockEnabled,
                screenshotProtection = screenshotProtection,
                reducedMotion = prefs.reducedMotion,
                aliasCardStyle = prefs.aliasCardStyle,
                showRecessedCopyBar = prefs.showRecessedCopyBar,
                showCardTelemetryBar = prefs.showCardTelemetryBar,
                snackbarStyle = prefs.snackbarStyle,
                createAliasStyle = prefs.createAliasStyle,
                privacyMaskEnabled = privacyMaskEnabled,
                autoClearClipboardEnabled = autoClearClipboardEnabled,
                autoClearClipboardSeconds = autoClearClipboardSeconds,
            ),
        )
    }

    val confirmLockToggleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val target = pendingAppLockTarget
        pendingAppLockTarget = null
        if (result.resultCode == Activity.RESULT_OK && target != null) {
            if (target) onAppLockToggledOn()
            emitUiPrefs(appLockEnabled = target)
            onShowMessage(if (target) "App lock enabled" else "App lock disabled")
        }
    }

    fun requestAppLockToggle(desired: Boolean) {
        if (desired && keyguardManager?.isDeviceSecure != true) {
            onShowMessage("Set a screen lock (PIN, pattern, or biometric) in Android Settings first")
            return
        }
        val launchedNative = promptBiometricOrCredential(
            context = context,
            title = if (desired) "Enable App Lock" else "Disable App Lock",
            subtitle = "Confirm your device credentials to update Nythe App Lock",
            onSuccess = {
                if (desired) onAppLockToggledOn()
                emitUiPrefs(appLockEnabled = desired)
                onShowMessage(if (desired) "App lock enabled" else "App lock disabled")
            },
            onDismissed = {},
        )
        if (launchedNative) return

        val intent = keyguardManager?.let { km ->
            createDeviceCredentialIntent(
                keyguardManager = km,
                title = if (desired) "Enable App Lock" else "Disable App Lock",
                description = "Confirm your device credentials to update Nythe App Lock",
            )
        }
        if (intent != null) {
            pendingAppLockTarget = desired
            try {
                confirmLockToggleLauncher.launch(intent)
            } catch (_: Throwable) {
                pendingAppLockTarget = null
                onShowMessage("Unable to open device lock verification")
            }
        } else {
            if (desired) onAppLockToggledOn()
            emitUiPrefs(appLockEnabled = desired)
        }
    }

    fun openOfficialWeb() {
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(officialWebUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
        } catch (_: Throwable) {
            onShowMessage("No browser found")
        }
    }

    fun copySensitiveSecret(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText(label, text).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                description.extras = PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
        }
        clipboard.setPrimaryClip(clip)
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
            onShowMessage("Copied $label")
        }
    }

    LaunchedEffect(shouldAutoRefresh, isFullWeb) {
        if (shouldAutoRefresh && isFullWeb) {
            onAutoRefreshed()
            onCommand(FfiCommand.RefreshAccessKeys)
            onCommand(FfiCommand.RefreshCredentials)
        }
    }

    val backScale = if (reducedMotion) 1f else (1f - (backProgress * 0.045f)).coerceIn(0.95f, 1f)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            NytheSubScreenTopBar(
                title = "Security & Privacy",
                subtitle = if (isFullWeb) "Account auth, keys & device protection" else "On-device protection",
                onBack = onClose,
                trailing = {
                    Surface(
                        onClick = ::openOfficialWeb,
                        shape = CircleShape,
                        color = semanticColors.segBg,
                        border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "mailx.net",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Icon(
                                imageVector = NytheIcons.NorthEast,
                                contentDescription = "Open mailx.net",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                    }
                },
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .scale(backScale),
    ) { padding ->
        NythePullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = {
                if (isFullWeb) {
                    onCommand(FfiCommand.RefreshAccessKeys)
                    onCommand(FfiCommand.RefreshCredentials)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                if (isFullWeb) {
                    // Pending Email OTP Verification Card
                    if (state.awaitingEmailVerification) {
                        item(key = "sec_email_otp", contentType = "alert_card") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .nytheAtelierSurface(
                                        tokens = semanticColors.atelier,
                                        topRadius = 22.dp,
                                        borderColor = semanticColors.warning.copy(alpha = 0.42f),
                                        tintOverlay = semanticColors.warning.copy(alpha = 0.06f),
                                    )
                                    .padding(16.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        text = "Verify New Login Email",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = semanticColors.warning,
                                    )
                                    Text(
                                        text = "Enter the 6-digit code sent to ${state.userEmail}.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    NytheAtelierInputField(
                                        value = emailVerifyOtp,
                                        onValueChange = { emailVerifyOtp = it.filter(Char::isDigit).take(6) },
                                        placeholder = "6-digit verification code",
                                        monospace = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    )
                                    NytheConnectedDialogFooter(
                                        cancelLabel = "Resend",
                                        confirmLabel = "Verify Email",
                                        confirmEnabled = emailVerifyOtp.trim().length == 6 && !state.isBusy,
                                        onCancel = { onCommand(FfiCommand.SendAccountEmailOtp) },
                                        onConfirm = {
                                            val code = emailVerifyOtp.trim()
                                            emailVerifyOtp = ""
                                            onCommand(FfiCommand.VerifyAccountEmailOtp(code))
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // One-time TOTP Recovery Backup Code Card
                    state.lastTotpBackup?.let { backupCode ->
                        item(key = "sec_totp_backup", contentType = "alert_card") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .nytheAtelierSurface(
                                        tokens = semanticColors.atelier,
                                        topRadius = 22.dp,
                                        borderColor = semanticColors.success.copy(alpha = 0.44f),
                                        tintOverlay = semanticColors.success.copy(alpha = 0.06f),
                                    )
                                    .padding(16.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "Save Your 2FA Recovery Code",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = semanticColors.success,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = semanticColors.atelier.cardWell,
                                        border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = backupCode,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(14.dp),
                                        )
                                    }
                                    Text(
                                        text = "Store this code offline right now. Mailx shows it only once.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    NytheConnectedDialogFooter(
                                        cancelLabel = "Dismiss",
                                        confirmLabel = "Copy Code",
                                        onCancel = { onCommand(FfiCommand.ClearTotpBackup) },
                                        onConfirm = { copySensitiveSecret("2FA Backup Code", backupCode) },
                                    )
                                }
                            }
                        }
                    }

                    // 1. Account Authentication Unified Dossier Card (ALL rows full-row clickable!)
                    item(key = "sec_auth_card", contentType = "dossier_card") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            NytheSectionHeader(title = "Account Authentication")
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .nytheAtelierSurface(
                                        tokens = semanticColors.atelier,
                                        topRadius = 22.dp,
                                    ),
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    // Two-Factor Auth (FULL-ROW CLICKABLE — user specifically requested!)
                                    val totpSetup = state.pendingTotpSetup
                                    SecurityClickableRow(
                                        icon = if (state.totpEnabled) NytheIcons.VerifiedUser else NytheIcons.Security,
                                        iconTint = if (state.totpEnabled) semanticColors.success else MaterialTheme.colorScheme.primary,
                                        title = "Two-Factor Auth",
                                        subtitle = if (state.totpEnabled) {
                                            "Authenticator app active · Tap to manage"
                                        } else if (totpSetup != null) {
                                            "Finish authenticator setup below"
                                        } else {
                                            "Add TOTP authenticator protection"
                                        },
                                        trailingLabel = if (state.totpEnabled) "Active" else "Set up",
                                        trailingTint = if (state.totpEnabled) semanticColors.success else MaterialTheme.colorScheme.primary,
                                        onClick = {
                                            if (state.totpEnabled) {
                                                showDisableTotpDialog = true
                                            } else if (totpSetup == null && !state.isBusy) {
                                                onCommand(FfiCommand.StartTotpEnable)
                                            }
                                        },
                                    )

                                    // Inline TOTP Setup Flow when active
                                    if (totpSetup != null) {
                                        HorizontalDivider(color = semanticColors.hairlineBorder)
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                        ) {
                                            Text(
                                                text = "Add this secret key to your authenticator app:",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = semanticColors.atelier.cardWell,
                                                border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                                ) {
                                                    Text(
                                                        text = totpSetup.secret,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    IconButton(
                                                        onClick = { copySensitiveSecret("TOTP Secret", totpSetup.secret) },
                                                    ) {
                                                        Icon(
                                                            imageVector = NytheIcons.ContentCopy,
                                                            contentDescription = "Copy secret",
                                                            modifier = Modifier.size(17.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            if (totpSetup.uri.isNotBlank()) {
                                                Surface(
                                                    onClick = { copySensitiveSecret("otpauth URI", totpSetup.uri) },
                                                    shape = CircleShape,
                                                    color = semanticColors.segBg,
                                                ) {
                                                    Text(
                                                        text = "Copy otpauth:// URI",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = semanticColors.segFg,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                    )
                                                }
                                            }
                                            NytheAtelierInputField(
                                                value = totpConfirmCode,
                                                onValueChange = { totpConfirmCode = it.filter(Char::isDigit).take(6) },
                                                placeholder = "Enter 6-digit code to confirm",
                                                monospace = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            )
                                            NytheConnectedDialogFooter(
                                                cancelLabel = "Cancel",
                                                confirmLabel = "Confirm 2FA",
                                                confirmEnabled = totpConfirmCode.trim().length >= 6 && !state.isBusy,
                                                onCancel = {
                                                    totpConfirmCode = ""
                                                    onCommand(FfiCommand.CancelTotpEnable)
                                                },
                                                onConfirm = {
                                                    val code = totpConfirmCode.trim()
                                                    totpConfirmCode = ""
                                                    onCommand(FfiCommand.ConfirmTotpEnable(code))
                                                },
                                            )
                                        }
                                    }

                                    HorizontalDivider(color = semanticColors.hairlineBorder)

                                    // Account Password (adapts automatically via state.hasPassword)
                                    SecurityClickableRow(
                                        icon = NytheIcons.Lock,
                                        iconTint = MaterialTheme.colorScheme.primary,
                                        title = "Account Password",
                                        subtitle = if (state.hasPassword) {
                                            "Update your Mailx login password"
                                        } else {
                                            "Passkey-only account · Add a password"
                                        },
                                        trailingLabel = if (state.hasPassword) "Change" else "Set",
                                        onClick = { showPasswordDialog = true },
                                    )

                                    HorizontalDivider(color = semanticColors.hairlineBorder)

                                    // Login Email (always-colored @domain, respects Privacy Mask Mode)
                                    val displayedLoginEmail = if (prefs.privacyMaskEnabled) {
                                        maskEmailForPrivacy(state.userEmail)
                                    } else {
                                        state.userEmail
                                    }
                                    Surface(
                                        onClick = { showEmailDialog = true },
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
                                            SecurityRowIconBadge(
                                                icon = NytheIcons.MailOutline,
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Text(
                                                    text = "Login Email",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                                if (displayedLoginEmail.isNotBlank()) {
                                                    Text(
                                                        text = buildColoredEmailString(
                                                            email = displayedLoginEmail,
                                                            darkTheme = semanticColors.isDark,
                                                            localColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        ),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontFamily = FontFamily.Monospace,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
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
                            }
                        }
                    }

                    // 2. API Access Keys Dossier Card
                    item(key = "sec_access_keys", contentType = "dossier_card") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "API ACCESS KEYS",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = semanticColors.segBg,
                                    ) {
                                        Text(
                                            text = state.accessKeys.size.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = semanticColors.segFg,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { showCreateKeyDialog = true },
                                    shape = CircleShape,
                                    color = semanticColors.segActiveBg,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                    ) {
                                        Icon(
                                            imageVector = NytheIcons.Add,
                                            contentDescription = null,
                                            tint = semanticColors.segActiveFg,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = "New Key",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = semanticColors.segActiveFg,
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .nytheAtelierSurface(
                                        tokens = semanticColors.atelier,
                                        topRadius = 22.dp,
                                    ),
                            ) {
                                if (state.accessKeys.isEmpty()) {
                                    Text(
                                        text = "No API access keys created yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp),
                                    )
                                } else {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        state.accessKeys.forEachIndexed { idx, key ->
                                            val expiryDays = computeDaysUntilIso(key.expiresAtIso)
                                            val spineColor = when {
                                                expiryDays == null -> semanticColors.success
                                                expiryDays <= 0L -> MaterialTheme.colorScheme.error
                                                expiryDays <= 14L -> semanticColors.warning
                                                else -> semanticColors.success
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 12.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(3.dp)
                                                        .height(34.dp)
                                                        .clip(CircleShape)
                                                        .background(spineColor),
                                                )
                                                Column(
                                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Text(
                                                        text = key.name.ifBlank { "Unnamed key" },
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    val expText = when {
                                                        key.expiresAtIso.isBlank() -> "No expiry set"
                                                        expiryDays != null && expiryDays <= 0L -> "Expired · ${key.expiresAtIso.take(10)}"
                                                        expiryDays != null -> "${expiryDays}d left · ${key.expiresAtIso.take(10)}"
                                                        else -> "Expires ${key.expiresAtIso.take(10)}"
                                                    }
                                                    Text(
                                                        text = "${key.id.take(8)}… · $expText",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontFamily = FontFamily.Monospace,
                                                        color = if (expiryDays != null && expiryDays <= 14L) {
                                                            spineColor
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
                                                    )
                                                }
                                                IconButton(onClick = { revokeKeyTarget = key }) {
                                                    Icon(
                                                        imageVector = NytheIcons.Delete,
                                                        contentDescription = "Revoke key",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(19.dp),
                                                    )
                                                }
                                            }
                                            if (idx < state.accessKeys.lastIndex) {
                                                HorizontalDivider(color = semanticColors.hairlineBorder)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. Passkeys Dossier Card
                    item(key = "sec_passkeys", contentType = "dossier_card") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "PASSKEYS",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = semanticColors.segBg,
                                    ) {
                                        Text(
                                            text = state.credentials.size.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = semanticColors.segFg,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                                Surface(
                                    onClick = ::openOfficialWeb,
                                    shape = CircleShape,
                                    color = semanticColors.segBg,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    ) {
                                        Text(
                                            text = "Add on web",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = semanticColors.segFg,
                                        )
                                        Icon(
                                            imageVector = NytheIcons.NorthEast,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .nytheAtelierSurface(
                                        tokens = semanticColors.atelier,
                                        topRadius = 22.dp,
                                    ),
                            ) {
                                if (state.credentials.isEmpty()) {
                                    Text(
                                        text = "No passkeys registered. Register passkeys on mailx.net and manage or revoke them here.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp),
                                    )
                                } else {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        state.credentials.forEachIndexed { idx, cred ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 14.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
                                            ) {
                                                SecurityRowIconBadge(
                                                    icon = NytheIcons.Fingerprint,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                )
                                                Column(
                                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Text(
                                                        text = "Registered Passkey",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                    Text(
                                                        text = buildString {
                                                            append("ID ${cred.id.take(12)}…")
                                                            if (cred.createdAtIso.isNotBlank()) {
                                                                append(" · Added ${cred.createdAtIso.take(10)}")
                                                            }
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontFamily = FontFamily.Monospace,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                IconButton(onClick = { revokeCredentialTarget = cred }) {
                                                    Icon(
                                                        imageVector = NytheIcons.Delete,
                                                        contentDescription = "Revoke passkey",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(19.dp),
                                                    )
                                                }
                                            }
                                            if (idx < state.credentials.lastIndex) {
                                                HorizontalDivider(color = semanticColors.hairlineBorder)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Access Key session clarity banner
                    item(key = "sec_access_key_mode_note", contentType = "info_card") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .nytheAtelierSurface(
                                    tokens = semanticColors.atelier,
                                    topRadius = 20.dp,
                                )
                                .padding(14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SecurityRowIconBadge(
                                    icon = NytheIcons.Key,
                                    tint = semanticColors.warning,
                                )
                                Text(
                                    text = "Signed in with an Access Key. Account 2FA, password, and passkey controls require Email sign-in or mailx.net; all on-device protections below remain active.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // 4. Device Protection Unified Card (ALL SESSIONS — replaces standalone Settings rows!)
                item(key = "sec_device_protection", contentType = "dossier_card") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        NytheSectionHeader(title = "Device Protection")
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .nytheAtelierSurface(
                                    tokens = semanticColors.atelier,
                                    topRadius = 22.dp,
                                ),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                SecuritySwitchRow(
                                    icon = NytheIcons.Fingerprint,
                                    iconTint = if (prefs.appLockEnabled) semanticColors.success else MaterialTheme.colorScheme.primary,
                                    title = "App Lock",
                                    subtitle = "Require biometrics or device PIN on launch",
                                    checked = prefs.appLockEnabled,
                                    onCheckedChange = { requestAppLockToggle(it) },
                                )
                                HorizontalDivider(color = semanticColors.hairlineBorder)
                                SecuritySwitchRow(
                                    icon = NytheIcons.ScreenshotMonitor,
                                    iconTint = MaterialTheme.colorScheme.primary,
                                    title = "Privacy Screen",
                                    subtitle = "Block screenshots & hide preview in app switcher",
                                    checked = prefs.screenshotProtection,
                                    onCheckedChange = { emitUiPrefs(screenshotProtection = it) },
                                )
                                HorizontalDivider(color = semanticColors.hairlineBorder)
                                SecuritySwitchRow(
                                    icon = NytheIcons.VisibilityOff,
                                    iconTint = if (prefs.privacyMaskEnabled) semanticColors.warning else MaterialTheme.colorScheme.primary,
                                    title = "Privacy Mask Mode",
                                    subtitle = "Mask aliases, notes & Account ID on screen",
                                    checked = prefs.privacyMaskEnabled,
                                    onCheckedChange = { want ->
                                        if (want) {
                                            showPrivacyMaskWarning = true
                                        } else {
                                            emitUiPrefs(privacyMaskEnabled = false)
                                        }
                                    },
                                )
                                HorizontalDivider(color = semanticColors.hairlineBorder)
                                SecuritySwitchRow(
                                    icon = NytheIcons.ContentCopy,
                                    iconTint = if (prefs.autoClearClipboardEnabled) semanticColors.success else MaterialTheme.colorScheme.primary,
                                    title = "Auto-Clear Clipboard",
                                    subtitle = if (prefs.autoClearClipboardEnabled) {
                                        "Clears copied aliases after ${prefs.autoClearClipboardSeconds}s"
                                    } else {
                                        "Automatically wipe copied aliases & secrets"
                                    },
                                    checked = prefs.autoClearClipboardEnabled,
                                    onCheckedChange = { want ->
                                        if (want) {
                                            showAutoClearWarning = true
                                        } else {
                                            emitUiPrefs(autoClearClipboardEnabled = false)
                                        }
                                    },
                                )

                                AnimatedVisibility(visible = prefs.autoClearClipboardEnabled) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                                    ) {
                                        Text(
                                            text = "Clear timeout",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        NytheConnectedButtonGroup(
                                            options = listOf(
                                                NytheButtonGroupOption(30u, "30s"),
                                                NytheButtonGroupOption(60u, "60s"),
                                            ),
                                            selected = if (prefs.autoClearClipboardSeconds == 60u) 60u else 30u,
                                            onSelect = { emitUiPrefs(autoClearClipboardSeconds = it) },
                                            compact = true,
                                            height = 34.dp,
                                            modifier = Modifier.width(136.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Compact 1-Row Danger Trigger (Full Web only)
                if (isFullWeb) {
                    item(key = "sec_delete_row", contentType = "danger_row") {
                        Surface(
                            onClick = { showDeleteAccountModal = true },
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
                                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.34f),
                                        tintOverlay = MaterialTheme.colorScheme.error.copy(alpha = 0.05f),
                                    )
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                            ) {
                                SecurityRowIconBadge(
                                    icon = NytheIcons.DeleteForever,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Delete Mailx Account",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                    Text(
                                        text = if (state.pendingDeleteAccountOtp != null) {
                                            "Deletion confirmation code ready · Tap to finish"
                                        } else {
                                            "Permanently erase account, aliases & local data"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    imageVector = NytheIcons.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.78f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // --- 4B Sculpted Atelier Modals ---

    if (showPrivacyMaskWarning) {
        NytheAtelierDialog(
            onDismissRequest = { showPrivacyMaskWarning = false },
            icon = NytheIcons.VisibilityOff,
            iconTint = semanticColors.warning,
            title = "Enable Privacy Mask Mode?",
            subtitle = "On-screen stealth protection",
            confirmLabel = "Enable Mask",
            onConfirm = {
                showPrivacyMaskWarning = false
                emitUiPrefs(privacyMaskEnabled = true)
                onShowMessage("Privacy Mask Mode enabled")
            },
        ) {
            Text(
                text = "Alias addresses, personal notes, login email, and your Account ID will be visually masked on screen (e.g. ny••••@mailx.net) to prevent shoulder surfing.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Tapping Copy still copies the full, real address to your clipboard so daily use stays effortless.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showAutoClearWarning) {
        NytheAtelierDialog(
            onDismissRequest = { showAutoClearWarning = false },
            icon = NytheIcons.ContentCopy,
            iconTint = MaterialTheme.colorScheme.primary,
            title = "Enable Auto-Clear Clipboard?",
            subtitle = "Automatic clipboard hygiene",
            confirmLabel = "Enable Auto-Clear",
            onConfirm = {
                showAutoClearWarning = false
                emitUiPrefs(autoClearClipboardEnabled = true)
                onShowMessage("Auto-Clear Clipboard enabled (${prefs.autoClearClipboardSeconds}s)")
            },
        ) {
            Text(
                text = "Nythe marks copied aliases and keys as sensitive on Android 13+ and automatically clears your clipboard after ${prefs.autoClearClipboardSeconds} seconds if unchanged.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Note: Android restricts background clipboard access if the OS kills the app before the timer fires; your keyboard's own clipboard history may need to be cleared separately.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    // One-time reveal modal for newly created Access Key
    state.lastCreatedAccessKey?.let { token ->
        NytheAtelierDialog(
            onDismissRequest = { onCommand(FfiCommand.ClearLastCreatedAccessKey) },
            icon = NytheIcons.Key,
            iconTint = semanticColors.success,
            title = "Access Key Created",
            subtitle = "Shown once · Store securely",
            cancelLabel = "Close",
            confirmLabel = "Copy & Close",
            onConfirm = {
                copySensitiveSecret("Mailx Access Key", token)
                onCommand(FfiCommand.ClearLastCreatedAccessKey)
            },
        ) {
            Text(
                text = "Copy this 85-character Access Key now — Mailx never shows it again.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = semanticColors.atelier.cardWell,
                border = BorderStroke(1.dp, semanticColors.success.copy(alpha = 0.32f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = token,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }

    if (showCreateKeyDialog) {
        var keyName by remember { mutableStateOf("") }
        var expiryDays by remember { mutableIntStateOf(90) }
        NytheAtelierDialog(
            onDismissRequest = { showCreateKeyDialog = false },
            icon = NytheIcons.Key,
            title = "Create Access Key",
            subtitle = "Least-privilege alias API token",
            confirmLabel = "Create Key",
            confirmEnabled = keyName.isNotBlank() && !state.isBusy,
            onConfirm = {
                val exp = if (expiryDays == 365) {
                    ""
                } else {
                    Instant.now().plus(expiryDays.toLong(), ChronoUnit.DAYS).toString()
                }
                showCreateKeyDialog = false
                onCommand(FfiCommand.CreateAccessKey(name = keyName.trim(), expiresAt = exp))
            },
        ) {
            NytheAtelierInputField(
                value = keyName,
                onValueChange = { keyName = it },
                label = "Key label",
                placeholder = "Browser Extension",
                showPaste = false,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Expiration",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                NytheConnectedButtonGroup(
                    options = listOf(
                        NytheButtonGroupOption(7, "7d"),
                        NytheButtonGroupOption(30, "30d"),
                        NytheButtonGroupOption(90, "90d"),
                        NytheButtonGroupOption(365, "1 yr"),
                    ),
                    selected = expiryDays,
                    onSelect = { expiryDays = it },
                    compact = true,
                    height = 38.dp,
                )
            }
        }
    }

    revokeKeyTarget?.let { target ->
        NytheAtelierDialog(
            onDismissRequest = { revokeKeyTarget = null },
            icon = NytheIcons.Delete,
            iconTint = MaterialTheme.colorScheme.error,
            title = "Revoke Access Key?",
            subtitle = target.name.ifBlank { target.id.take(10) },
            confirmLabel = "Revoke Key",
            confirmDestructive = true,
            onConfirm = {
                revokeKeyTarget = null
                onCommand(FfiCommand.DeleteAccessKey(target.id))
            },
        ) {
            Text(
                text = "This immediately revokes \"${target.name.ifBlank { "Unnamed key" }}\" and signs out any API client using it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    revokeCredentialTarget?.let { target ->
        NytheAtelierDialog(
            onDismissRequest = { revokeCredentialTarget = null },
            icon = NytheIcons.Fingerprint,
            iconTint = MaterialTheme.colorScheme.error,
            title = "Remove Passkey?",
            subtitle = "ID ${target.id.take(12)}…",
            confirmLabel = "Remove",
            confirmDestructive = true,
            onConfirm = {
                revokeCredentialTarget = null
                onCommand(FfiCommand.DeleteCredential(target.id))
            },
        ) {
            Text(
                text = "Remove this registered passkey from your Mailx account? You will no longer be able to sign in with it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showDisableTotpDialog) {
        var code by remember { mutableStateOf("") }
        NytheAtelierDialog(
            onDismissRequest = { showDisableTotpDialog = false },
            icon = NytheIcons.VerifiedUser,
            iconTint = MaterialTheme.colorScheme.error,
            title = "Manage Two-Factor Auth",
            subtitle = "Disable TOTP authenticator",
            confirmLabel = "Disable 2FA",
            confirmEnabled = code.trim().length >= 6 && !state.isBusy,
            confirmDestructive = true,
            onConfirm = {
                showDisableTotpDialog = false
                onCommand(FfiCommand.DisableTotp(code.trim()))
            },
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.40f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.30f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Disabling 2FA lowers your account security. Enter your current 6-digit authenticator code or backup code to confirm.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp),
                )
            }
            NytheAtelierInputField(
                value = code,
                onValueChange = { code = it.replace(" ", "").take(12) },
                label = "Current 2FA or backup code",
                placeholder = "123456",
                monospace = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            )
        }
    }

    if (showPasswordDialog) {
        val oldPw = rememberTextFieldState()
        val newPw = rememberTextFieldState()
        val newPwStr = newPw.text.toString()
        val newPwValidationError = remember(newPwStr) {
            if (newPwStr.isEmpty()) {
                null
            } else {
                try {
                    validateNewPassword(newPwStr)
                    null
                } catch (e: FfiValidationException.Invalid) {
                    e.reason
                } catch (_: Throwable) {
                    null
                }
            }
        }
        NytheAtelierDialog(
            onDismissRequest = { showPasswordDialog = false },
            icon = NytheIcons.Lock,
            title = if (state.hasPassword) "Change Password" else "Set Account Password",
            subtitle = "12–64 chars · Upper, lower, number & symbol",
            confirmLabel = "Update Password",
            confirmEnabled = newPwStr.isNotEmpty() && newPwValidationError == null &&
                (!state.hasPassword || oldPw.text.isNotEmpty()) && !state.isBusy,
            onConfirm = {
                val oldStr = oldPw.text.toString()
                val newStr = newPw.text.toString()
                oldPw.clearText()
                newPw.clearText()
                showPasswordDialog = false
                onCommand(FfiCommand.ChangePassword(oldPassword = oldStr, newPassword = newStr))
            },
        ) {
            if (state.hasPassword) {
                OutlinedSecureTextField(
                    state = oldPw,
                    label = { Text("Current password") },
                    shape = RoundedCornerShape(16.dp),
                    textObfuscationMode = TextObfuscationMode.Hidden,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            OutlinedSecureTextField(
                state = newPw,
                label = { Text("New password") },
                shape = RoundedCornerShape(16.dp),
                textObfuscationMode = TextObfuscationMode.Hidden,
                modifier = Modifier.fillMaxWidth(),
            )
            if (newPwValidationError != null) {
                Text(
                    text = newPwValidationError,
                    style = MaterialTheme.typography.labelSmall,
                    color = semanticColors.warning,
                )
            } else if (newPwStr.isNotEmpty()) {
                Text(
                    text = "Meets Mailx password strength requirements",
                    style = MaterialTheme.typography.labelSmall,
                    color = semanticColors.success,
                )
            }
        }
    }

    if (showEmailDialog) {
        val currentPw = rememberTextFieldState()
        var newEmail by remember { mutableStateOf("") }
        NytheAtelierDialog(
            onDismissRequest = { showEmailDialog = false },
            icon = NytheIcons.MailOutline,
            title = "Change Login Email",
            subtitle = "Requires password confirmation",
            confirmLabel = "Continue",
            confirmEnabled = currentPw.text.length >= 12 && newEmail.contains("@") && !state.isBusy,
            onConfirm = {
                val pw = currentPw.text.toString()
                currentPw.clearText()
                showEmailDialog = false
                onCommand(FfiCommand.ChangeAccountEmail(currentPassword = pw, newEmail = newEmail.trim()))
            },
        ) {
            OutlinedSecureTextField(
                state = currentPw,
                label = { Text("Current password") },
                shape = RoundedCornerShape(16.dp),
                textObfuscationMode = TextObfuscationMode.Hidden,
                modifier = Modifier.fillMaxWidth(),
            )
            NytheAtelierInputField(
                value = newEmail,
                onValueChange = { newEmail = it },
                label = "New login email",
                placeholder = "you@domain.com",
                monospace = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            )
        }
    }

    // 2-Step Step-Up Password -> Server OTP Account Deletion 4B Modal
    if (showDeleteAccountModal) {
        val pendingOtp = state.pendingDeleteAccountOtp
        val currentPw = rememberTextFieldState()
        var deleteOtpInput by remember(pendingOtp) { mutableStateOf("") }

        if (pendingOtp == null) {
            NytheAtelierDialog(
                onDismissRequest = { showDeleteAccountModal = false },
                icon = NytheIcons.WarningAmber,
                iconTint = MaterialTheme.colorScheme.error,
                title = "Delete Mailx Account?",
                subtitle = "Step 1 of 2 · Permanent & irreversible",
                confirmLabel = if (state.hasPassword) "Request Code" else "Open mailx.net",
                confirmEnabled = !state.isBusy && (!state.hasPassword || currentPw.text.isNotBlank()),
                confirmDestructive = state.hasPassword,
                onConfirm = {
                    if (!state.hasPassword) {
                        showDeleteAccountModal = false
                        openOfficialWeb()
                    } else {
                        val pw = currentPw.text.toString()
                        currentPw.clearText()
                        onCommand(FfiCommand.RequestAccountDeletion(currentPassword = pw))
                    }
                },
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.42f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.34f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "All aliases stop immediately, custom domains, recipients, and rules are permanently erased, and Nythe's local vault is wiped. IVPN support cannot recover deleted accounts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp),
                    )
                }
                if (state.hasPassword) {
                    OutlinedSecureTextField(
                        state = currentPw,
                        label = { Text("Confirm current password") },
                        shape = RoundedCornerShape(16.dp),
                        textObfuscationMode = TextObfuscationMode.Hidden,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text(
                        text = "Your account uses passkey-only authentication. Complete step-up account deletion directly in your browser on mailx.net.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            NytheAtelierDialog(
                onDismissRequest = {
                    showDeleteAccountModal = false
                    onCommand(FfiCommand.CancelAccountDeletion)
                },
                icon = NytheIcons.DeleteForever,
                iconTint = MaterialTheme.colorScheme.error,
                title = "Confirm Permanent Deletion",
                subtitle = "Step 2 of 2 · Enter server code",
                confirmLabel = "Delete Forever",
                confirmEnabled = !state.isBusy && deleteOtpInput.trim() == pendingOtp,
                confirmDestructive = true,
                onConfirm = {
                    showDeleteAccountModal = false
                    onCommand(FfiCommand.ConfirmAccountDeletion(deleteOtpInput.trim()))
                },
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = semanticColors.atelier.cardWell,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.38f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(12.dp),
                    ) {
                        Text(
                            text = "Confirmation code from Mailx",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = pendingOtp,
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                NytheAtelierInputField(
                    value = deleteOtpInput,
                    onValueChange = { deleteOtpInput = it.take(8) },
                    label = "Type the 8-character code above",
                    placeholder = pendingOtp,
                    monospace = true,
                    showPaste = false,
                )
            }
        }
    }
}

@Composable
private fun SecurityRowIconBadge(
    icon: ImageVector,
    tint: Color,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = tint.copy(alpha = if (semanticColors.isDark) 0.14f else 0.11f),
        border = BorderStroke(1.dp, tint.copy(alpha = if (semanticColors.isDark) 0.25f else 0.18f)),
        modifier = Modifier.size(36.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun SecurityClickableRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    trailingLabel: String? = null,
    trailingTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            SecurityRowIconBadge(icon = icon, tint = iconTint)
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!trailingLabel.isNullOrBlank()) {
                Text(
                    text = trailingLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = trailingTint,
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

@Composable
private fun SecuritySwitchRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        SecurityRowIconBadge(icon = icon, tint = iconTint)
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        NytheSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun computeDaysUntilIso(iso: String): Long? {
    val trimmed = iso.trim()
    if (trimmed.isEmpty()) return null
    val instant = try {
        OffsetDateTime.parse(trimmed).toInstant()
    } catch (_: Throwable) {
        try {
            Instant.parse(trimmed)
        } catch (_: Throwable) {
            null
        }
    } ?: return null
    return ChronoUnit.DAYS.between(Instant.now(), instant)
}

internal fun maskEmailForPrivacy(email: String): String {
    val at = email.indexOf('@')
    if (at <= 0 || at >= email.lastIndex) return email
    val local = email.substring(0, at)
    val domain = email.substring(at + 1)
    val prefix = local.take(2)
    return "$prefix••••@$domain"
}

internal fun maskAccountIdForPrivacy(id: String): String {
    val trimmed = id.trim()
    if (trimmed.length <= 8) return "••••••••"
    return "${trimmed.take(4)}••••${trimmed.takeLast(4)}"
}

fun formatSecuritySummary(
    isFullWeb: Boolean,
    totpEnabled: Boolean,
    keyCount: Int,
    uiPrefs: FfiUiPrefs,
): String {
    val parts = buildList {
        if (isFullWeb) {
            add(if (totpEnabled) "2FA on" else "2FA off")
        }
        if (uiPrefs.appLockEnabled) add("App Lock")
        if (uiPrefs.privacyMaskEnabled) add("Mask on")
        if (isFullWeb) {
            add(if (keyCount == 1) "1 key" else "$keyCount keys")
        } else if (isEmpty()) {
            add("Device protection")
        }
    }
    return parts.joinToString(" · ")
}
