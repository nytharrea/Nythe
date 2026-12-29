package dev.nythe.app.os

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import dev.nythe.app.MainActivity
import dev.nythe.app.NytheApplication
import dev.nythe.app.createDeviceCredentialIntent
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTheme
import dev.nythe.ffi.FfiAliasFormat
import dev.nythe.ffi.FfiCommand
import dev.nythe.ffi.FfiPauseUnit
import dev.nythe.ffi.FfiSessionKind
import dev.nythe.ffi.FfiWildcardDelimiter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Transparent, zero-clutter overlay Activity for home-screen widget & Quick Settings Tile actions:
 * 1. `ACTION_INSTANT_GENERATE_COPY`: 1-tap instant random alias generation + clipboard copy.
 * 2. `ACTION_TOGGLE_PAUSE_ALIAS`: safe confirmed Pause (24h) / Resume card preventing accidental pauses.
 *
 * All networking, validation, and encrypted vault persistence run strictly in Rust (NytheEngine).
 * Holding brief window focus guarantees reliable Android 10–16 ClipboardManager copy and biometric App Lock.
 */
class QuickAliasActionActivity : ComponentActivity() {

    private var statusTitle by mutableStateOf("Creating alias…")
    private var statusSubtitle by mutableStateOf("Contacting Mailx via Rust core")
    private var isLoading by mutableStateOf(true)
    private var isSuccess by mutableStateOf(false)
    private var isError by mutableStateOf(false)
    private var awaitingPauseConfirmation by mutableStateOf(false)

    private var isPauseToggleAction = false
    private var targetAliasId = ""
    private var targetAliasEmail = ""
    private var targetAliasDisplay = ""
    private var targetCurrentlyPaused = false
    private var sensitiveClipboard = true

    private val unlockLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            proceedAfterAuth()
        } else {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        isPauseToggleAction = intent?.action == ACTION_TOGGLE_PAUSE_ALIAS
        targetAliasId = intent?.getStringExtra(EXTRA_ALIAS_ID)?.trim().orEmpty()
        targetAliasEmail = intent?.getStringExtra(EXTRA_ALIAS_EMAIL)?.trim().orEmpty()
        targetAliasDisplay = intent?.getStringExtra(EXTRA_ALIAS_MASKED)?.trim().orEmpty()
            .ifBlank { targetAliasEmail }
        targetCurrentlyPaused = intent?.getBooleanExtra(EXTRA_CURRENTLY_PAUSED, false) ?: false
        sensitiveClipboard = intent?.getBooleanExtra(EXTRA_SENSITIVE_CLIPBOARD, true) ?: true

        if (isPauseToggleAction) {
            isLoading = false
            awaitingPauseConfirmation = true
            statusTitle = if (targetCurrentlyPaused) "Resume alias?" else "Pause alias for 24 hours?"
            statusSubtitle = targetAliasDisplay
        }

        val engine = (application as NytheApplication).container.engine
        val initialSnap = engine.currentState()

        setContent {
            NytheTheme(
                themeMode = initialSnap.uiPrefs.themeMode,
                palette = initialSnap.uiPrefs.themePalette,
                reducedMotion = initialSnap.uiPrefs.reducedMotion,
                transparentBackdrop = true,
            ) {
                val semanticColors = LocalNytheSemanticColors.current
                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            if (!isLoading) finish()
                        }
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            when {
                                isSuccess -> semanticColors.success.copy(alpha = 0.5f)
                                isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                                awaitingPauseConfirmation -> semanticColors.warning.copy(alpha = 0.45f)
                                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            },
                        ),
                        shadowElevation = 10.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                when {
                                    isLoading -> CircularProgressIndicator(
                                        strokeWidth = 2.5.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    awaitingPauseConfirmation -> Icon(
                                        imageVector = if (targetCurrentlyPaused) NytheIcons.PlayCircle else NytheIcons.PauseCircle,
                                        contentDescription = null,
                                        tint = if (targetCurrentlyPaused) semanticColors.success else semanticColors.warning,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    isSuccess -> Icon(
                                        imageVector = NytheIcons.CheckCircle,
                                        contentDescription = null,
                                        tint = semanticColors.success,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    else -> Icon(
                                        imageVector = NytheIcons.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = statusTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = statusSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = if (isSuccess || awaitingPauseConfirmation) FontFamily.Monospace else FontFamily.Default,
                                        color = if (isSuccess) semanticColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            if (awaitingPauseConfirmation) {
                                Row(
                                    horizontalArrangement = Arrangement.End,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    TextButton(onClick = { finish() }) {
                                        Text("Cancel")
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            awaitingPauseConfirmation = false
                                            runPauseOrResume()
                                        },
                                        colors = if (targetCurrentlyPaused) {
                                            ButtonDefaults.buttonColors()
                                        } else {
                                            ButtonDefaults.buttonColors(
                                                containerColor = semanticColors.warningContainer,
                                                contentColor = semanticColors.warning,
                                            )
                                        },
                                    ) {
                                        Text(if (targetCurrentlyPaused) "Resume" else "Pause 24h")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (initialSnap.uiPrefs.appLockEnabled && km?.isDeviceSecure == true) {
            val unlockIntent = createDeviceCredentialIntent(
                keyguardManager = km,
                title = "Unlock Nythe",
                description = if (isPauseToggleAction) {
                    "Authenticate to update alias status"
                } else {
                    "Authenticate to generate and copy a new Mailx alias"
                },
            )
            if (unlockIntent != null) {
                runCatching { unlockLauncher.launch(unlockIntent) }.onFailure { finish() }
                return
            }
        }

        proceedAfterAuth()
    }

    private fun proceedAfterAuth() {
        if (isPauseToggleAction) {
            if (targetAliasId.isBlank()) {
                finish()
                return
            }
            // Wait for user confirmation tap inside the pill card
            return
        }
        runInstantCreate()
    }

    private fun runPauseOrResume() {
        val engine = (application as NytheApplication).container.engine
        isLoading = true
        statusTitle = if (targetCurrentlyPaused) "Resuming alias…" else "Pausing alias…"
        statusSubtitle = targetAliasDisplay

        lifecycleScope.launch {
            var snap = ensureSessionReady(engine)
            if (snap.sessionKind == FfiSessionKind.SIGNED_OUT) {
                openMainApp(MainActivity.ACTION_OPEN_ALIAS_DETAIL)
                finish()
                return@launch
            }

            val baselineSnackId = snap.snackbar?.id ?: 0uL
            val cmd = if (targetCurrentlyPaused) {
                FfiCommand.UnpauseAlias(aliasId = targetAliasId)
            } else {
                FfiCommand.PauseAlias(aliasId = targetAliasId, value = 1u, unit = FfiPauseUnit.DAYS)
            }

            withContext(Dispatchers.IO) {
                try {
                    engine.dispatch(cmd)
                } catch (_: Throwable) {
                }
            }

            var succeeded = false
            var errorMessage: String? = null
            for (i in 0 until 160) {
                delay(50)
                val cur = engine.currentState()
                val updated = cur.widgetAliases.firstOrNull { it.id == targetAliasId }
                if (updated != null && updated.paused != targetCurrentlyPaused) {
                    NytheWidgetStore.syncFromSnapshot(applicationContext, cur)
                    succeeded = true
                    break
                }
                val snack = cur.snackbar
                if (snack != null && snack.id != baselineSnackId) {
                    if (snack.isError) {
                        errorMessage = snack.message
                        break
                    } else {
                        NytheWidgetStore.syncFromSnapshot(applicationContext, cur)
                        succeeded = true
                        break
                    }
                }
            }

            isLoading = false
            if (succeeded) {
                isSuccess = true
                statusTitle = if (targetCurrentlyPaused) "Alias resumed" else "Alias paused for 24h"
                statusSubtitle = targetAliasDisplay
                delay(950)
                finish()
            } else {
                isError = true
                statusTitle = "Could not update alias"
                statusSubtitle = errorMessage ?: "Check your connection and try again"
                delay(1800)
                finish()
            }
        }
    }

    private fun runInstantCreate() {
        val engine = (application as NytheApplication).container.engine
        lifecycleScope.launch {
            var snap = ensureSessionReady(engine)
            if (snap.sessionKind == FfiSessionKind.SIGNED_OUT) {
                openMainApp(MainActivity.ACTION_QUICK_NEW_ALIAS)
                finish()
                return@launch
            }

            var defaults = snap.defaults
            if (defaults.defaultDomain.isBlank() && defaults.builtInDomains.isEmpty()) {
                for (i in 0 until 60) {
                    delay(50)
                    snap = engine.currentState()
                    defaults = snap.defaults
                    if (defaults.defaultDomain.isNotBlank() || defaults.builtInDomains.isNotEmpty()) break
                }
            }

            val domain = defaults.defaultDomain.ifBlank { defaults.builtInDomains.firstOrNull().orEmpty() }
            val recipient = defaults.defaultRecipient.ifBlank { defaults.verifiedRecipients.firstOrNull().orEmpty() }
            if (domain.isBlank() || recipient.isBlank()) {
                openMainApp(MainActivity.ACTION_QUICK_NEW_ALIAS)
                finish()
                return@launch
            }

            val customMatch = defaults.customDomains.firstOrNull {
                it.id == domain || it.name.equals(domain, ignoreCase = true)
            }
            val safeFormat = when (defaults.defaultAliasFormat) {
                FfiAliasFormat.CUSTOM, FfiAliasFormat.WILDCARD -> FfiAliasFormat.WORDS
                else -> defaults.defaultAliasFormat
            }

            val baselineSnackId = snap.snackbar?.id ?: 0uL
            withContext(Dispatchers.IO) {
                try {
                    engine.dispatch(FfiCommand.ClearLastCreatedAlias)
                    engine.dispatch(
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
                } catch (_: Throwable) {
                }
            }

            var createdEmail: String? = null
            var errorMessage: String? = null
            for (i in 0 until 240) {
                delay(50)
                val cur = engine.currentState()
                val created = cur.lastCreatedAliasEmail?.takeIf { it.isNotBlank() }
                if (created != null) {
                    createdEmail = created
                    NytheWidgetStore.syncFromSnapshot(applicationContext, cur)
                    break
                }
                val snack = cur.snackbar
                if (snack != null && snack.id != baselineSnackId && snack.isError) {
                    errorMessage = snack.message
                    break
                }
            }

            if (createdEmail != null) {
                NytheWidgetStore.copyAliasToClipboard(
                    context = applicationContext,
                    email = createdEmail,
                    sensitive = sensitiveClipboard,
                )
                withContext(Dispatchers.IO) {
                    try {
                        engine.dispatch(FfiCommand.ClearLastCreatedAlias)
                    } catch (_: Throwable) {
                    }
                }
                isLoading = false
                isSuccess = true
                statusTitle = "Alias created & copied"
                statusSubtitle = createdEmail
                delay(950)
                finish()
            } else {
                isLoading = false
                isError = true
                statusTitle = "Could not create alias"
                statusSubtitle = errorMessage ?: "Check your connection and try again"
                delay(1800)
                finish()
            }
        }
    }

    private suspend fun ensureSessionReady(
        engine: dev.nythe.ffi.NytheEngineHandle,
    ): dev.nythe.ffi.FfiAppSnapshot {
        var snap = engine.currentState()
        if (snap.sessionKind == FfiSessionKind.SIGNED_OUT) {
            withContext(Dispatchers.IO) {
                try {
                    engine.dispatch(FfiCommand.Initialize)
                } catch (_: Throwable) {
                }
            }
            for (i in 0 until 45) {
                delay(50)
                snap = engine.currentState()
                if (snap.sessionKind != FfiSessionKind.SIGNED_OUT) break
            }
        }
        return snap
    }

    private fun openMainApp(actionName: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = actionName
            if (targetAliasId.isNotBlank()) {
                putExtra(MainActivity.EXTRA_ALIAS_ID, targetAliasId)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(intent)
    }

    companion object {
        const val ACTION_INSTANT_GENERATE_COPY = "dev.nythe.app.action.INSTANT_GENERATE_COPY"
        const val ACTION_TOGGLE_PAUSE_ALIAS = "dev.nythe.app.action.TOGGLE_PAUSE_ALIAS"
        const val EXTRA_ALIAS_ID = "dev.nythe.app.extra.QUICK_ALIAS_ID"
        const val EXTRA_ALIAS_EMAIL = "dev.nythe.app.extra.QUICK_ALIAS_EMAIL"
        const val EXTRA_ALIAS_MASKED = "dev.nythe.app.extra.QUICK_ALIAS_MASKED"
        const val EXTRA_CURRENTLY_PAUSED = "dev.nythe.app.extra.QUICK_CURRENTLY_PAUSED"
        const val EXTRA_SENSITIVE_CLIPBOARD = "dev.nythe.app.extra.SENSITIVE_CLIPBOARD"
    }
}
