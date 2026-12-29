package dev.nythe.app

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.nythe.app.bridge.NytheViewModel
import dev.nythe.app.ui.components.NytheBrandIcon
import dev.nythe.app.ui.components.NytheLaunchSplashOverlay
import dev.nythe.app.ui.components.NytheMotion
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.screens.MainShellScreen
import dev.nythe.app.ui.screens.SignInScreen
import dev.nythe.app.ui.theme.LocalNytheReducedMotion
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTheme
import dev.nythe.ffi.FfiSessionKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val APP_LOCK_BACKGROUND_GRACE_MS = 15_000L

class MainActivity : ComponentActivity() {

    private val viewModel: NytheViewModel by viewModels {
        NytheViewModel.Factory((application as NytheApplication).container)
    }

    private var hasUnlockedSession by mutableStateOf(false)
    private var isPromptingUnlock by mutableStateOf(false)
    private var pendingQuickAction by mutableStateOf<String?>(null)
    private var pendingSharedEmail by mutableStateOf<String?>(null)
    private var pendingTrackersReport by mutableStateOf<String?>(null)
    private var pendingOpenAliasId by mutableStateOf<String?>(null)
    private var backgroundedAtElapsedMs: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { viewModel.state.value == null }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState != null) {
            hasUnlockedSession = savedInstanceState.getBoolean(KEY_UNLOCKED, false)
        }
        handleQuickActionIntent(intent)

        setContent {
            val nullableState by viewModel.state.collectAsStateWithLifecycle()
            val state = nullableState
            if (state == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                )
                return@setContent
            }

            val systemDark = isSystemInDarkTheme()
            val resolvedTheme = dev.nythe.app.ui.theme.resolveThemeMode(
                mode = state.uiPrefs.themeMode,
                systemDark = systemDark,
            )
            val isDark = resolvedTheme.isDark
            var showLaunchSplash by remember { mutableStateOf(savedInstanceState == null) }
            var unlockCelebration by remember { mutableStateOf(false) }
            val unlockScope = rememberCoroutineScope()

            val keyguardManager = remember {
                getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            }
            val deviceHasLock = keyguardManager?.isDeviceSecure == true
            val shouldShowLock = state.uiPrefs.appLockEnabled &&
                deviceHasLock &&
                !hasUnlockedSession

            var autoPromptedThisLock by remember { mutableStateOf(false) }

            fun completeUnlock() {
                if (state.uiPrefs.reducedMotion) {
                    unlockCelebration = false
                    hasUnlockedSession = true
                } else {
                    unlockCelebration = true
                    unlockScope.launch {
                        delay(260L)
                        hasUnlockedSession = true
                        delay(220L)
                        unlockCelebration = false
                    }
                }
            }

            val unlockLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult(),
            ) { result ->
                isPromptingUnlock = false
                if (result.resultCode == RESULT_OK) {
                    completeUnlock()
                }
            }

            fun requestUnlock(credentialOnly: Boolean = false) {
                if (isPromptingUnlock || unlockCelebration) return
                val launchedNative = promptBiometricOrCredential(
                    context = this@MainActivity,
                    title = "Unlock Nythe",
                    subtitle = "Verify your identity to access your aliases",
                    credentialOnly = credentialOnly,
                    onSuccess = {
                        isPromptingUnlock = false
                        completeUnlock()
                    },
                    onDismissed = {
                        isPromptingUnlock = false
                    },
                )
                if (launchedNative) {
                    isPromptingUnlock = true
                    return
                }
                val fallbackIntent = keyguardManager?.let { km ->
                    createDeviceCredentialIntent(
                        keyguardManager = km,
                        title = "Unlock Nythe",
                        description = "Verify your identity to access your Mailx aliases",
                    )
                }
                if (fallbackIntent != null) {
                    isPromptingUnlock = true
                    try {
                        unlockLauncher.launch(fallbackIntent)
                    } catch (_: Throwable) {
                        isPromptingUnlock = false
                        completeUnlock()
                    }
                } else {
                    completeUnlock()
                }
            }

            LaunchedEffect(shouldShowLock) {
                if (shouldShowLock && !autoPromptedThisLock) {
                    autoPromptedThisLock = true
                    requestUnlock(credentialOnly = false)
                } else if (!shouldShowLock) {
                    autoPromptedThisLock = false
                }
            }

            SideEffect {
                val style = if (isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    )
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)

                if (state.uiPrefs.screenshotProtection || shouldShowLock) {
                    window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE,
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            NytheTheme(
                themeMode = state.uiPrefs.themeMode,
                palette = state.uiPrefs.themePalette,
                reducedMotion = state.uiPrefs.reducedMotion,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (state.sessionKind == FfiSessionKind.SIGNED_OUT) {
                        SignInScreen(
                            state = state,
                            onCommand = viewModel::dispatch,
                        )
                        if (!shouldShowLock && pendingTrackersReport != null) {
                            dev.nythe.app.ui.screens.TrackersReportSheet(
                                initialInput = pendingTrackersReport.orEmpty(),
                                onShowMessage = {},
                                onDismiss = { pendingTrackersReport = null },
                            )
                        }
                    } else {
                        MainShellScreen(
                            state = state,
                            onCommand = viewModel::dispatch,
                            onAppLockToggledOn = { hasUnlockedSession = true },
                            onCheckAliasActivityNow = viewModel::checkAliasActivityNow,
                            pendingQuickAction = if (shouldShowLock) null else pendingQuickAction,
                            onConsumeQuickAction = { pendingQuickAction = null },
                            pendingSharedEmail = if (shouldShowLock) null else pendingSharedEmail,
                            onConsumeSharedEmail = { pendingSharedEmail = null },
                            pendingTrackersReport = if (shouldShowLock) null else pendingTrackersReport,
                            onConsumeTrackersReport = { pendingTrackersReport = null },
                            pendingOpenAliasId = if (shouldShowLock) null else pendingOpenAliasId,
                            onConsumeOpenAliasId = { pendingOpenAliasId = null },
                        )
                    }

                    AnimatedVisibility(
                        visible = shouldShowLock,
                        enter = fadeIn(tween(120)),
                        exit = if (state.uiPrefs.reducedMotion) {
                            fadeOut(tween(110))
                        } else {
                            scaleOut(tween(240), targetScale = 1.04f) + fadeOut(tween(220))
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        AppLockOverlay(
                            iconChoice = state.uiPrefs.appIcon,
                            unlockedFlash = unlockCelebration,
                            onUnlockBiometric = { requestUnlock(credentialOnly = false) },
                            onUnlockPin = { requestUnlock(credentialOnly = true) },
                        )
                    }

                    if (!shouldShowLock && showLaunchSplash) {
                        NytheLaunchSplashOverlay(
                            reducedMotion = state.uiPrefs.reducedMotion,
                            iconChoice = state.uiPrefs.appIcon,
                            onFinished = { showLaunchSplash = false },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleQuickActionIntent(intent)
    }

    private fun handleQuickActionIntent(intent: Intent?) {
        when (intent?.action) {
            ACTION_QUICK_NEW_ALIAS -> pendingQuickAction = ACTION_QUICK_NEW_ALIAS
            ACTION_QUICK_CUSTOM_ALIAS -> pendingQuickAction = ACTION_QUICK_CUSTOM_ALIAS
            ACTION_QUICK_WILDCARD_ALIAS -> pendingQuickAction = ACTION_QUICK_WILDCARD_ALIAS
            ACTION_QUICK_SEARCH -> pendingQuickAction = ACTION_QUICK_SEARCH
            ACTION_QUICK_STATS -> pendingQuickAction = ACTION_QUICK_STATS
            ACTION_OPEN_ALIAS_DETAIL -> {
                val id = intent.getStringExtra(EXTRA_ALIAS_ID)?.trim().orEmpty()
                if (id.isNotEmpty()) {
                    pendingOpenAliasId = id
                }
            }
            ACTION_OPEN_TRACKERS_REPORT -> {
                val payload = intent.getStringExtra(EXTRA_TRACKERS_PAYLOAD)?.trim().orEmpty()
                if (payload.isNotEmpty()) {
                    pendingTrackersReport = payload
                }
            }
            ACTION_SEND_TO_EMAIL -> {
                val target = intent.getStringExtra(EXTRA_TARGET_EMAIL)?.trim().orEmpty()
                if (target.isNotEmpty()) {
                    pendingSharedEmail = target
                }
            }
            Intent.ACTION_SEND -> {
                val shared = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                if (shared.contains("trackers-report#", ignoreCase = true)) {
                    pendingTrackersReport = shared.trim()
                } else {
                    val match = EMAIL_EXTRACT_REGEX.find(shared)?.value?.trim()
                    if (!match.isNullOrEmpty()) {
                        pendingSharedEmail = match
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (backgroundedAtElapsedMs > 0L) {
            val awayMs = SystemClock.elapsedRealtime() - backgroundedAtElapsedMs
            backgroundedAtElapsedMs = 0L
            if (awayMs >= APP_LOCK_BACKGROUND_GRACE_MS) {
                hasUnlockedSession = false
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !isPromptingUnlock) {
            backgroundedAtElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_UNLOCKED, hasUnlockedSession)
    }

    companion object {
        private const val KEY_UNLOCKED = "nythe_session_unlocked"
        private val EMAIL_EXTRACT_REGEX = Regex("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}")
        const val ACTION_QUICK_NEW_ALIAS = "dev.nythe.app.action.QUICK_NEW_ALIAS"
        const val ACTION_QUICK_CUSTOM_ALIAS = "dev.nythe.app.action.QUICK_CUSTOM_ALIAS"
        const val ACTION_QUICK_WILDCARD_ALIAS = "dev.nythe.app.action.QUICK_WILDCARD_ALIAS"
        const val ACTION_QUICK_SEARCH = "dev.nythe.app.action.QUICK_SEARCH"
        const val ACTION_QUICK_STATS = "dev.nythe.app.action.QUICK_STATS"
        const val ACTION_OPEN_ALIAS_DETAIL = "dev.nythe.app.action.OPEN_ALIAS_DETAIL"
        const val ACTION_OPEN_TRACKERS_REPORT = "dev.nythe.app.action.OPEN_TRACKERS_REPORT"
        const val ACTION_SEND_TO_EMAIL = "dev.nythe.app.action.SEND_TO_EMAIL"
        const val EXTRA_ALIAS_ID = "dev.nythe.app.extra.ALIAS_ID"
        const val EXTRA_TRACKERS_PAYLOAD = "dev.nythe.app.extra.TRACKERS_PAYLOAD"
        const val EXTRA_TARGET_EMAIL = "dev.nythe.app.extra.TARGET_EMAIL"
    }
}

/**
 * Native Android platform BiometricPrompt helper (zero Play Services, F-Droid clean):
 * - API 30+: BIOMETRIC_STRONG | DEVICE_CREDENTIAL (or DEVICE_CREDENTIAL only when PIN requested)
 * - API 29: setDeviceCredentialAllowed(true) when not forcing PIN-only
 * - API 26–28: returns false so caller cleanly falls back to KeyguardManager credential intent.
 */
@Suppress("DEPRECATION")
internal fun promptBiometricOrCredential(
    context: Context,
    title: String,
    subtitle: String,
    credentialOnly: Boolean = false,
    onSuccess: () -> Unit,
    onDismissed: () -> Unit,
): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && credentialOnly) return false

    return try {
        val builder = BiometricPrompt.Builder(context)
            .setTitle(title)
            .setSubtitle(subtitle)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val authenticators = if (credentialOnly) {
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            } else {
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            }
            builder.setAllowedAuthenticators(authenticators)
        } else {
            builder.setDeviceCredentialAllowed(true)
        }

        val prompt = builder.build()
        val signal = CancellationSignal()
        val executor = ContextCompat.getMainExecutor(context)
        prompt.authenticate(
            signal,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    onDismissed()
                }
            },
        )
        true
    } catch (_: Throwable) {
        false
    }
}

@Suppress("DEPRECATION")
internal fun createDeviceCredentialIntent(
    keyguardManager: KeyguardManager,
    title: String,
    description: String,
): Intent? = keyguardManager.createConfirmDeviceCredentialIntent(title, description)

/**
 * Approved Concept B (`Biometric Pulse Orb` — Section 25):
 * Pure AMOLED zero-leakage lock canvas with 56dp Nythe lockup and thumb-zone 96dp Fingerprint Orb
 * with gentle sonar accent pulse ring, emerald check unlock reveal, and secondary PIN/pattern link.
 */
@Composable
private fun AppLockOverlay(
    iconChoice: dev.nythe.ffi.FfiAppIconChoice,
    unlockedFlash: Boolean,
    onUnlockBiometric: () -> Unit,
    onUnlockPin: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val reducedMotion = LocalNytheReducedMotion.current
    val haptics = LocalHapticFeedback.current
    val orbInteraction = remember { MutableInteractionSource() }
    val orbPressed by orbInteraction.collectIsPressedAsState()

    val infiniteTransition = rememberInfiniteTransition(label = "lockOrbSonar")
    val sonarScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.46f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "lockSonarScale",
    )
    val sonarAlpha by infiniteTransition.animateFloat(
        initialValue = 0.42f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "lockSonarAlpha",
    )

    val orbScale by animateFloatAsState(
        targetValue = when {
            unlockedFlash && !reducedMotion -> 1.07f
            orbPressed && !reducedMotion -> 0.93f
            else -> 1f
        },
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "lockOrbScale",
    )
    val orbAccent by animateColorAsState(
        targetValue = if (unlockedFlash) semanticColors.success else MaterialTheme.colorScheme.primary,
        animationSpec = tween(160),
        label = "lockOrbAccent",
    )
    val orbFill by animateColorAsState(
        targetValue = if (unlockedFlash) {
            semanticColors.success.copy(alpha = if (semanticColors.isDark) 0.22f else 0.16f)
        } else {
            semanticColors.atelier.cardBg
        },
        animationSpec = tween(160),
        label = "lockOrbFill",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 42.dp),
    ) {
        // Centered top brand lockup (zero user email or alias info leakage)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp),
        ) {
            NytheBrandIcon(
                choice = iconChoice,
                cornerRadius = 16.dp,
                modifier = Modifier.size(56.dp),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Nythe",
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = if (unlockedFlash) "Unlocked" else "Locked for your privacy",
                style = MaterialTheme.typography.bodyMedium,
                color = if (unlockedFlash) semanticColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        // Thumb-zone 96dp Biometric Pulse Orb
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(144.dp),
            ) {
                if (!reducedMotion && !unlockedFlash) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Transparent,
                        border = BorderStroke(1.25.dp, orbAccent.copy(alpha = sonarAlpha)),
                        modifier = Modifier
                            .size(96.dp)
                            .scale(sonarScale),
                    ) {}
                }
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, orbAccent.copy(alpha = if (unlockedFlash) 0.45f else 0.16f)),
                    modifier = Modifier.size(114.dp),
                ) {}
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onUnlockBiometric()
                    },
                    interactionSource = orbInteraction,
                    shape = CircleShape,
                    color = orbFill,
                    border = BorderStroke(1.5.dp, orbAccent.copy(alpha = if (unlockedFlash) 0.78f else 0.52f)),
                    modifier = Modifier
                        .size(96.dp)
                        .scale(orbScale),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (unlockedFlash) NytheIcons.Check else NytheIcons.Fingerprint,
                            contentDescription = "Unlock with biometrics",
                            tint = orbAccent,
                            modifier = Modifier.size(42.dp),
                        )
                    }
                }
            }

            Text(
                text = if (unlockedFlash) "Identity verified" else "Tap to unlock with biometrics",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (unlockedFlash) semanticColors.success else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Text(
                text = "Use device PIN or pattern",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .alpha(if (unlockedFlash) 0f else 1f)
                    .clickable(enabled = !unlockedFlash) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onUnlockPin()
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}
