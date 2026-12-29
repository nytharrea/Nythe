package dev.nythe.app.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nythe.app.ui.components.NytheAtelierDialog
import dev.nythe.app.ui.components.NytheAtelierInputField
import dev.nythe.app.ui.components.NytheButtonGroupOption
import dev.nythe.app.ui.components.NytheConnectedButtonGroup
import dev.nythe.app.ui.components.NythePullToRefreshBox
import dev.nythe.app.ui.components.NytheSheetHeader
import dev.nythe.app.ui.components.NytheSwitch
import dev.nythe.app.ui.components.nytheAtelierSurface
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.app.ui.theme.buildColoredEmailString
import dev.nythe.ffi.FfiAppSnapshot
import dev.nythe.ffi.FfiCommand
import dev.nythe.ffi.FfiRecipient
import dev.nythe.ffi.FfiSessionKind
import dev.nythe.ffi.FfiValidationException
import dev.nythe.ffi.validatePgpKey

/**
 * Approved Recipients Redesign (Section 8.1 `Option C: Split Routing Deck` & Section 8.5 `Option A: Atelier Key Vault Sheet`):
 * - Upper deck: always-colored `@domain` email, routed alias count badge, Verified/Pending status, PGP status pill (zero duplicate Default pill).
 * - Lower deck: Boxvi connected action bar (`[ PGP Key | Default / Set Default | Remove ]`).
 * - Sculpted Atelier Modals (`4B`) for Add, Verify OTP, and Remove Recipient.
 * - Pure AMOLED OpenPGP Vault Sheet with Paste, `.asc File` picker, Clear, live Rust validation, and Boxvi `PGP/MIME | PGP/Inline`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecipientsScreen(
    state: FfiAppSnapshot,
    onCommand: (FfiCommand) -> Unit,
    onShowMessage: (String) -> Unit = {},
    addRequestTrigger: Int = 0,
) {
    val semanticColors = LocalNytheSemanticColors.current
    var showAddDialog by remember { mutableStateOf(false) }
    var activateTarget by remember { mutableStateOf<FfiRecipient?>(null) }
    var pgpTarget by remember { mutableStateOf<FfiRecipient?>(null) }
    var deleteTarget by remember { mutableStateOf<FfiRecipient?>(null) }

    LaunchedEffect(addRequestTrigger) {
        if (addRequestTrigger > 0) {
            showAddDialog = true
        }
    }

    if (state.sessionKind != FfiSessionKind.FULL_WEB) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
        ) {
            Text(
                text = "Recipient management requires Email & Password sign-in.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val activeDefaultEmail = state.accountSettings.recipient.ifBlank { state.defaults.defaultRecipient }

    // Count how many non-deleted aliases route to each recipient
    val aliasCountByRecipient = remember(state.visibleAliases, state.recipients) {
        val counts = mutableMapOf<String, Int>()
        for (alias in state.visibleAliases) {
            if (alias.deleted) continue
            for (raw in alias.recipients.split(',')) {
                val addr = raw.trim().lowercase()
                if (addr.isNotEmpty()) {
                    counts[addr] = (counts[addr] ?: 0) + 1
                }
            }
        }
        counts
    }

    NythePullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = { onCommand(FfiCommand.RefreshRecipients) },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 160.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (state.recipients.isEmpty()) {
                item(key = "recipients_empty", contentType = "empty_card") {
                    Surface(
                        shape = RoundedCornerShape(NytheTokens.CardRadius),
                        color = Color.Transparent,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .nytheAtelierSurface(
                                    tokens = semanticColors.atelier,
                                    topRadius = NytheTokens.CardRadius,
                                )
                                .padding(20.dp),
                        ) {
                            Text(
                                text = "No forwarding recipients yet",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Pull down to refresh or tap + Add Recipient below to verify a real inbox address.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(
                    items = state.recipients,
                    key = { it.id },
                    contentType = { "recipient_split_deck" },
                ) { recipient ->
                    val isDefault = recipient.email.equals(activeDefaultEmail, ignoreCase = true)
                    val routedCount = aliasCountByRecipient[recipient.email.lowercase()] ?: 0
                    SplitRoutingRecipientCard(
                        recipient = recipient,
                        isDefault = isDefault,
                        routedAliasCount = routedCount,
                        onSendOtp = { onCommand(FfiCommand.SendRecipientOtp(recipient.id)) },
                        onOpenActivate = { activateTarget = recipient },
                        onOpenPgp = { pgpTarget = recipient },
                        onSetDefault = { onCommand(FfiCommand.UpdateDefaultRecipient(recipient.email)) },
                        onOpenDelete = { deleteTarget = recipient },
                    )
                }
            }
        }
    }

    // Sculpted Atelier Modal (4B): Add Recipient
    if (showAddDialog) {
        var emailInput by remember { mutableStateOf("") }
        NytheAtelierDialog(
            onDismissRequest = { showAddDialog = false },
            icon = NytheIcons.PersonAdd,
            title = "Add Recipient",
            subtitle = "Mailx will send a 6-character verification code to this inbox",
            confirmLabel = "Add Recipient",
            confirmEnabled = emailInput.trim().contains('@') && emailInput.trim().contains('.'),
            onConfirm = {
                showAddDialog = false
                onCommand(FfiCommand.AddRecipient(emailInput.trim()))
            },
        ) {
            NytheAtelierInputField(
                value = emailInput,
                onValueChange = { emailInput = it },
                label = "Real inbox email",
                placeholder = "you@proton.me",
                monospace = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            )
        }
    }

    // Sculpted Atelier Modal (4B): Verify OTP
    activateTarget?.let { target ->
        var otpInput by remember(target.id) { mutableStateOf("") }
        NytheAtelierDialog(
            onDismissRequest = { activateTarget = null },
            icon = NytheIcons.MarkEmailRead,
            title = "Verify Recipient",
            subtitle = "Enter the 6-character code sent to ${target.email}",
            confirmLabel = "Verify Inbox",
            confirmEnabled = otpInput.trim().length == 6,
            onConfirm = {
                activateTarget = null
                onCommand(FfiCommand.ActivateRecipient(target.id, otpInput.trim()))
            },
        ) {
            NytheAtelierInputField(
                value = otpInput,
                onValueChange = { if (it.length <= 6) otpInput = it },
                label = "Verification code",
                placeholder = "6-character code",
                monospace = true,
            )
        }
    }

    // Option A: Atelier OpenPGP Key Vault Sheet
    pgpTarget?.let { target ->
        RecipientPgpSheet(
            recipient = target,
            isBusy = state.isBusy,
            onSave = { pgpKey, enabled, inline ->
                pgpTarget = null
                onCommand(
                    FfiCommand.UpdateRecipientPgp(
                        recipientId = target.id,
                        pgpKey = pgpKey,
                        pgpEnabled = enabled,
                        pgpInline = inline,
                    ),
                )
            },
            onShowMessage = onShowMessage,
            onDismiss = { pgpTarget = null },
        )
    }

    // Sculpted Atelier Modal (4B): Remove Recipient
    deleteTarget?.let { target ->
        val verifiedAlternatives = remember(state.recipients, target.id) {
            state.recipients.filter { it.isActive && it.id != target.id }
        }
        var replacement by remember(target.id) {
            mutableStateOf(verifiedAlternatives.firstOrNull()?.email.orEmpty())
        }

        NytheAtelierDialog(
            onDismissRequest = { deleteTarget = null },
            icon = NytheIcons.Delete,
            iconTint = MaterialTheme.colorScheme.error,
            title = "Remove Recipient?",
            subtitle = target.email,
            confirmLabel = "Remove",
            confirmDestructive = true,
            onConfirm = {
                deleteTarget = null
                onCommand(
                    FfiCommand.DeleteRecipient(
                        recipientId = target.id,
                        replacementRecipients = replacement,
                    ),
                )
            },
        ) {
            Text(
                text = "Optionally choose a verified replacement inbox for aliases currently forwarding to this recipient.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (verifiedAlternatives.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ReplacementRecipientChip(
                        label = "None",
                        isEmail = false,
                        selected = replacement.isEmpty(),
                        onClick = { replacement = "" },
                    )
                    for (alt in verifiedAlternatives) {
                        ReplacementRecipientChip(
                            label = alt.email,
                            isEmail = true,
                            selected = replacement == alt.email,
                            onClick = { replacement = alt.email },
                        )
                    }
                }
            } else {
                Text(
                    text = "No other verified recipient available for reassignment.",
                    style = MaterialTheme.typography.labelSmall,
                    color = semanticColors.warning,
                )
            }
        }
    }
}

@Composable
private fun ReplacementRecipientChip(
    label: String,
    isEmail: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) semanticColors.segActiveBg else semanticColors.atelier.cardWell,
        border = if (selected) null else BorderStroke(1.dp, semanticColors.atelier.cardBorder),
    ) {
        if (isEmail && !selected) {
            Text(
                text = buildColoredEmailString(
                    email = label,
                    darkTheme = semanticColors.isDark,
                    localColor = MaterialTheme.colorScheme.onSurface,
                ),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            )
        } else {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = if (isEmail) FontFamily.Monospace else FontFamily.Default,
                fontWeight = FontWeight.Bold,
                color = if (selected) semanticColors.segActiveFg else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            )
        }
    }
}

/**
 * Approved Option C — `Split Routing Deck`:
 * Upper identity deck (colored `@domain`, routed alias count, verified status, PGP pill — no duplicate Default pill)
 * separated by a crisp hairline from the lower Boxvi connected action bar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SplitRoutingRecipientCard(
    recipient: FfiRecipient,
    isDefault: Boolean,
    routedAliasCount: Int,
    onSendOtp: () -> Unit,
    onOpenActivate: () -> Unit,
    onOpenPgp: () -> Unit,
    onSetDefault: () -> Unit,
    onOpenDelete: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val radius = 22.dp

    Surface(
        shape = RoundedCornerShape(radius),
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .nytheAtelierSurface(
                    tokens = semanticColors.atelier,
                    topRadius = radius,
                    borderColor = if (isDefault) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.34f)
                    } else {
                        Color.Unspecified
                    },
                ),
        ) {
            // Upper Identity Deck
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 15.dp, vertical = 14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = buildColoredEmailString(
                            email = recipient.email,
                            darkTheme = semanticColors.isDark,
                            localColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = CircleShape,
                        color = semanticColors.atelier.cardWell,
                        border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                    ) {
                        Text(
                            text = "$routedAliasCount ${if (routedAliasCount == 1) "alias" else "aliases"}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (recipient.isActive) semanticColors.successContainer else semanticColors.warningContainer,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        ) {
                            Icon(
                                imageVector = if (recipient.isActive) NytheIcons.Verified else NytheIcons.Schedule,
                                contentDescription = null,
                                tint = if (recipient.isActive) semanticColors.success else semanticColors.warning,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = if (recipient.isActive) "Verified inbox" else "Pending OTP",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (recipient.isActive) semanticColors.success else semanticColors.warning,
                            )
                        }
                    }

                    if (recipient.hasPgpKey) {
                        val pgpActive = recipient.pgpEnabled
                        Surface(
                            shape = CircleShape,
                            color = if (pgpActive) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                semanticColors.atelier.cardWell
                            },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            ) {
                                Icon(
                                    imageVector = NytheIcons.EnhancedEncryption,
                                    contentDescription = null,
                                    tint = if (pgpActive) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = when {
                                        !pgpActive -> "PGP Off"
                                        recipient.pgpInline -> "PGP Inline"
                                        else -> "PGP Active"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (pgpActive) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = semanticColors.atelier.cardBorder)

            // Lower Connected Boxvi Action Bar
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
                    .height(38.dp),
            ) {
                if (!recipient.isActive) {
                    RecipientDeckButton(
                        label = "Send Code",
                        icon = NytheIcons.Email,
                        containerColor = semanticColors.segBg,
                        contentColor = semanticColors.segFg,
                        startRadius = 18.dp,
                        endRadius = 8.dp,
                        onClick = onSendOtp,
                        modifier = Modifier.weight(1f),
                    )
                    RecipientDeckButton(
                        label = "Verify",
                        icon = NytheIcons.MarkEmailRead,
                        containerColor = semanticColors.segActiveBg,
                        contentColor = semanticColors.segActiveFg,
                        startRadius = 8.dp,
                        endRadius = 8.dp,
                        onClick = onOpenActivate,
                        modifier = Modifier.weight(1f),
                    )
                    RecipientDeckButton(
                        label = "Remove",
                        icon = NytheIcons.Delete,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.error,
                        startRadius = 8.dp,
                        endRadius = 18.dp,
                        onClick = onOpenDelete,
                        modifier = Modifier.weight(0.95f),
                    )
                } else {
                    RecipientDeckButton(
                        label = if (recipient.hasPgpKey) "PGP Key" else "Add PGP",
                        icon = NytheIcons.Key,
                        containerColor = semanticColors.segBg,
                        contentColor = if (recipient.hasPgpKey && recipient.pgpEnabled) {
                            semanticColors.success
                        } else {
                            semanticColors.segFg
                        },
                        startRadius = 18.dp,
                        endRadius = 8.dp,
                        onClick = onOpenPgp,
                        modifier = Modifier.weight(1f),
                    )
                    RecipientDeckButton(
                        label = if (isDefault) "Default" else "Set Default",
                        icon = if (isDefault) NytheIcons.Check else NytheIcons.StarBorder,
                        containerColor = if (isDefault) semanticColors.segActiveBg else semanticColors.segBg,
                        contentColor = if (isDefault) semanticColors.segActiveFg else semanticColors.segFg,
                        startRadius = 8.dp,
                        endRadius = if (isDefault) 18.dp else 8.dp,
                        enabled = !isDefault,
                        onClick = onSetDefault,
                        modifier = Modifier.weight(1.05f),
                    )
                    if (!isDefault) {
                        RecipientDeckButton(
                            label = "Remove",
                            icon = NytheIcons.Delete,
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.error,
                            startRadius = 8.dp,
                            endRadius = 18.dp,
                            onClick = onOpenDelete,
                            modifier = Modifier.weight(0.92f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecipientDeckButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    startRadius: Dp,
    endRadius: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(
            topStart = startRadius,
            bottomStart = startRadius,
            topEnd = endRadius,
            bottomEnd = endRadius,
        ),
        color = containerColor,
        modifier = modifier.fillMaxHeight(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Approved Option A — `Atelier Key Vault Sheet` (Section 8.5):
 * Pure AMOLED sheet, always-colored recipient header, Public Key card with Paste / `.asc File` / Clear
 * toolbar + real-time Rust validation banner, unified Encryption + Boxvi `PGP/MIME | PGP/Inline` card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecipientPgpSheet(
    recipient: FfiRecipient,
    isBusy: Boolean,
    onSave: (String, Boolean, Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val semanticColors = LocalNytheSemanticColors.current
    val sheetState = rememberNytheModalSheetState()
    var newKeyArmor by remember(recipient.id) { mutableStateOf("") }
    var removeKey by remember(recipient.id) { mutableStateOf(false) }
    var pgpEnabled by remember(recipient.id, recipient.pgpEnabled) { mutableStateOf(recipient.pgpEnabled) }
    var pgpInline by remember(recipient.id, recipient.pgpInline) { mutableStateOf(recipient.pgpInline) }

    val ascFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            try {
                val content = context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader().readText()
                }.orEmpty().trim()
                if (content.isNotEmpty()) {
                    newKeyArmor = content
                    removeKey = false
                    if (!recipient.hasPgpKey) pgpEnabled = true
                } else {
                    onShowMessage("Selected file is empty")
                }
            } catch (_: Throwable) {
                onShowMessage("Unable to read selected key file")
            }
        }
    }

    val armorError = remember(newKeyArmor) {
        if (newKeyArmor.isBlank()) {
            null
        } else {
            try {
                validatePgpKey(newKeyArmor)
                null
            } catch (e: FfiValidationException.Invalid) {
                e.reason
            } catch (e: Exception) {
                e.message ?: "Invalid PGP public key"
            }
        }
    }

    val hasValidNewKey = newKeyArmor.isNotBlank() && armorError == null
    val hasEffectiveKey = !removeKey && (recipient.hasPgpKey || hasValidNewKey)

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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            NytheSheetHeader(
                icon = NytheIcons.EnhancedEncryption,
                title = "OpenPGP Encryption",
                subtitle = "Encrypt incoming forwarded emails with your public key",
                iconTint = MaterialTheme.colorScheme.primary,
            )

            // Colored Recipient Identity Strip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = semanticColors.atelier.cardWell,
                border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                ) {
                    Icon(
                        imageVector = NytheIcons.Email,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = buildColoredEmailString(
                            email = recipient.email,
                            darkTheme = semanticColors.isDark,
                            localColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Stored Key Fingerprint Card (when already present)
            if (recipient.hasPgpKey && !removeKey) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .nytheAtelierSurface(
                                tokens = semanticColors.atelier,
                                topRadius = 18.dp,
                                borderColor = semanticColors.success.copy(alpha = 0.30f),
                            )
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                    ) {
                        Icon(
                            imageVector = NytheIcons.Key,
                            contentDescription = null,
                            tint = semanticColors.success,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Stored Public Key Hash",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "${recipient.pgpKeyHash.take(22)}…",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Surface(
                            onClick = {
                                removeKey = true
                                newKeyArmor = ""
                                pgpEnabled = false
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer,
                        ) {
                            Text(
                                text = "Remove",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }

            // Public Key Block Card with embedded Paste / .asc File / Clear toolbar
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .nytheAtelierSurface(
                            tokens = semanticColors.atelier,
                            topRadius = 20.dp,
                            borderColor = when {
                                armorError != null -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                hasValidNewKey -> semanticColors.success.copy(alpha = 0.45f)
                                else -> Color.Unspecified
                            },
                        )
                        .padding(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (recipient.hasPgpKey) "Replace Public Key" else "Public Key Block",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            PgpToolbarPill(
                                label = "Paste",
                                icon = NytheIcons.ContentPaste,
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                                    if (!clipText.isNullOrEmpty()) {
                                        newKeyArmor = clipText
                                        removeKey = false
                                        if (!recipient.hasPgpKey) pgpEnabled = true
                                    } else {
                                        onShowMessage("Clipboard is empty")
                                    }
                                },
                            )
                            PgpToolbarPill(
                                label = ".asc File",
                                icon = NytheIcons.UploadFile,
                                onClick = {
                                    ascFileLauncher.launch(arrayOf("*/*"))
                                },
                            )
                            if (newKeyArmor.isNotEmpty()) {
                                PgpToolbarPill(
                                    label = "Clear",
                                    icon = NytheIcons.Close,
                                    onClick = { newKeyArmor = "" },
                                )
                            }
                        }
                    }

                    val keyFieldState = rememberTextFieldState(initialText = newKeyArmor)
                    LaunchedEffect(keyFieldState) {
                        snapshotFlow { keyFieldState.text.toString() }.collect { typed ->
                            if (typed != newKeyArmor) {
                                newKeyArmor = typed
                                if (typed.isNotBlank()) {
                                    removeKey = false
                                    if (!recipient.hasPgpKey) pgpEnabled = true
                                }
                            }
                        }
                    }
                    LaunchedEffect(newKeyArmor) {
                        if (newKeyArmor != keyFieldState.text.toString()) {
                            keyFieldState.setTextAndPlaceCursorAtEnd(newKeyArmor)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = semanticColors.atelier.cardWell,
                        border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                        ) {
                            if (keyFieldState.text.isEmpty()) {
                                Text(
                                    text = "-----BEGIN PGP PUBLIC KEY BLOCK-----\nPaste armored key or import a .asc file…",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                )
                            }
                            BasicTextField(
                                state = keyFieldState,
                                lineLimits = TextFieldLineLimits.MultiLine(
                                    minHeightInLines = 3,
                                    maxHeightInLines = 6,
                                ),
                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    // Live Rust Validation Banner
                    val bannerBg = when {
                        armorError != null -> MaterialTheme.colorScheme.errorContainer
                        hasValidNewKey -> semanticColors.successContainer
                        else -> semanticColors.atelier.cardWell
                    }
                    val bannerFg = when {
                        armorError != null -> MaterialTheme.colorScheme.error
                        hasValidNewKey -> semanticColors.success
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val bannerIcon = when {
                        armorError != null -> NytheIcons.ErrorOutline
                        hasValidNewKey -> NytheIcons.CheckCircle
                        else -> NytheIcons.Info
                    }
                    val bannerText = when {
                        armorError != null -> armorError
                        hasValidNewKey -> "Valid OpenPGP public key · v4 / PQC v6 ready"
                        else -> "Supports OpenPGP v4 and Post-Quantum v6 public keys. Private keys are rejected."
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = bannerBg,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        ) {
                            Icon(
                                imageVector = bannerIcon,
                                contentDescription = null,
                                tint = bannerFg,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = bannerText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (armorError != null || hasValidNewKey) FontWeight.SemiBold else FontWeight.Normal,
                                color = bannerFg,
                            )
                        }
                    }
                }
            }

            // Unified Encryption & Boxvi Format Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Encrypt forwarded mail",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (hasEffectiveKey) {
                                    "Encrypts inbound mail before forwarding"
                                } else {
                                    "Add a valid public key above to enable"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        NytheSwitch(
                            checked = pgpEnabled && hasEffectiveKey,
                            enabled = hasEffectiveKey,
                            onCheckedChange = { pgpEnabled = it },
                        )
                    }

                    if (pgpEnabled && hasEffectiveKey) {
                        HorizontalDivider(thickness = 1.dp, color = semanticColors.atelier.cardBorder)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            NytheConnectedButtonGroup(
                                options = listOf(
                                    NytheButtonGroupOption(false, "PGP/MIME"),
                                    NytheButtonGroupOption(true, "PGP/Inline"),
                                ),
                                selected = pgpInline,
                                onSelect = { pgpInline = it },
                                height = 38.dp,
                            )
                            Text(
                                text = if (pgpInline) {
                                    "PGP/Inline embeds encrypted plain text directly inside the body for legacy clients."
                                } else {
                                    "PGP/MIME (recommended) encrypts HTML formatting and file attachments cleanly."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val keyPayload = when {
                        removeKey -> ""
                        newKeyArmor.isNotBlank() -> newKeyArmor.trim()
                        else -> recipient.pgpKeyHash
                    }
                    val effectiveEnabled = pgpEnabled && hasEffectiveKey
                    onSave(keyPayload, effectiveEnabled, pgpInline && effectiveEnabled)
                },
                enabled = !isBusy && armorError == null,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Text("Save PGP Settings", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PgpToolbarPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = semanticColors.segBg,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = semanticColors.segFg,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = semanticColors.segFg,
            )
        }
    }
}
