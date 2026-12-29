@file:OptIn(ExperimentalMaterial3Api::class)

package dev.nythe.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.nythe.app.ui.components.NytheAliasText
import dev.nythe.app.ui.components.NytheConnectedActionButton
import dev.nythe.app.ui.components.NytheConnectedActionRow
import dev.nythe.app.ui.components.NytheMorphChip
import dev.nythe.app.ui.components.NytheSheetHeader
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.ffi.FfiAliasContact
import dev.nythe.ffi.FfiAliasRow
import dev.nythe.ffi.FfiFormattedReverseAlias
import dev.nythe.ffi.FfiValidationException
import dev.nythe.ffi.formatSendFromAlias
import kotlinx.coroutines.delay

/**
 * Approved Send From Alias (`1A Unified Envelope Composer` — Section 24):
 * Powered directly by Rust `formatSendFromAlias` for wildcard prefix sanitization,
 * 3-part syntax-colored reverse-alias split, and RFC 5322 `"From-Name" <address>` formatting.
 */
@Composable
fun SendFromAliasSheet(
    alias: FfiAliasRow,
    savedContacts: List<FfiAliasContact> = emptyList(),
    initialTargetEmail: String = "",
    initialDisplayName: String = "",
    onRecordContact: (targetEmail: String, displayName: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val sheetState = rememberNytheModalSheetState()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val semanticColors = LocalNytheSemanticColors.current

    val isWildcardTemplate = alias.wildcard || alias.email.startsWith("*")
    var wildcardPrefix by remember(alias.id) { mutableStateOf("") }
    var targetEmail by remember(alias.id, initialTargetEmail) { mutableStateOf(initialTargetEmail) }
    var contactName by remember(alias.id, initialDisplayName) { mutableStateOf(initialDisplayName) }
    var showContactLabelField by remember(alias.id, initialDisplayName) { mutableStateOf(initialDisplayName.isNotBlank()) }
    var includeFromName by remember(alias.id) { mutableStateOf(false) }
    var justCopied by remember(alias.id) { mutableStateOf(false) }

    LaunchedEffect(justCopied) {
        if (justCopied) {
            delay(1400)
            justCopied = false
        }
    }

    val reverseResult: Result<FfiFormattedReverseAlias>? = remember(
        alias.email,
        isWildcardTemplate,
        wildcardPrefix,
        targetEmail,
        alias.fromName,
    ) {
        if (targetEmail.isBlank()) {
            null
        } else {
            runCatching {
                formatSendFromAlias(
                    aliasEmail = alias.email,
                    isWildcard = isWildcardTemplate,
                    wildcardPrefix = wildcardPrefix,
                    targetEmail = targetEmail,
                    fromName = alias.fromName,
                )
            }
        }
    }

    val formatted = reverseResult?.getOrNull()
    val errorText = (reverseResult?.exceptionOrNull() as? FfiValidationException.Invalid)?.reason
        ?: reverseResult?.exceptionOrNull()?.message

    val primaryRecipient = remember(alias.recipients) {
        alias.recipients.split(',').firstOrNull { it.isNotBlank() }?.trim().orEmpty()
    }
    val hasFromName = alias.fromName.isNotBlank()
    val activeCopyPayload = when {
        formatted == null -> ""
        includeFromName && hasFromName -> formatted.formattedWithName
        else -> formatted.address
    }

    fun copyToClipboard(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText("Reverse alias", text).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                description.extras = PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
        }
        cm.setPrimaryClip(clip)
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        justCopied = true
        onRecordContact(targetEmail.trim(), contactName.trim())
        onMessage("Copied reverse alias: ${formatted?.address ?: text}")
    }

    fun openMailApp(reverseAddress: String) {
        onRecordContact(targetEmail.trim(), contactName.trim())
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:${Uri.encode(reverseAddress)}")
        }
        try {
            context.startActivity(intent)
            onDismiss()
        } catch (_: ActivityNotFoundException) {
            copyToClipboard(reverseAddress)
            onMessage("No email app found — reverse alias copied instead")
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = semanticColors.atelier.cardWell,
        unfocusedContainerColor = semanticColors.atelier.cardWell,
        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
        unfocusedBorderColor = semanticColors.atelier.cardBorder,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = semanticColors.atelier.sheetBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
        ) {
            NytheSheetHeader(
                icon = NytheIcons.Send,
                title = "Send From Alias",
                subtitle = "Compose anonymously without exposing your real inbox",
            )

            // Unified Hairline From -> To Envelope Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = semanticColors.atelier.cardBg,
                border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // FROM section
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "FROM ALIAS",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (isWildcardTemplate) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                ) {
                                    Text(
                                        text = "Wildcard",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }

                        if (isWildcardTemplate) {
                            OutlinedTextField(
                                value = wildcardPrefix,
                                onValueChange = { wildcardPrefix = it.take(24) },
                                label = { Text("Wildcard prefix") },
                                placeholder = { Text("e.g. support, billing") },
                                suffix = {
                                    Text(
                                        text = alias.email.removePrefix("*"),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = NytheTokens.domainTint(alias.domain, semanticColors.isDark),
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            NytheAliasText(
                                localPart = alias.localPart,
                                domain = alias.domain,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }

                    HorizontalDivider(color = semanticColors.atelier.cardBorder)

                    // TO section
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "TO RECIPIENT",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (formatted != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = NytheIcons.CheckCircle,
                                        contentDescription = null,
                                        tint = semanticColors.success,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "Valid email",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = semanticColors.success,
                                    )
                                }
                            }
                        }

                        if (savedContacts.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(savedContacts, key = { it.id }, contentType = { "saved_contact_pill" }) { contact ->
                                    val label = contact.displayName.ifBlank { contact.targetEmail }
                                    NytheMorphChip(
                                        label = label,
                                        selected = targetEmail.equals(contact.targetEmail, ignoreCase = true),
                                        showCheckmark = false,
                                        onClick = {
                                            targetEmail = contact.targetEmail
                                            if (contact.displayName.isNotBlank()) {
                                                contactName = contact.displayName
                                                showContactLabelField = true
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = targetEmail,
                            onValueChange = { targetEmail = it },
                            placeholder = { Text("recipient@example.com") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            trailingIcon = {
                                if (targetEmail.isNotEmpty()) {
                                    Surface(
                                        onClick = { targetEmail = "" },
                                        shape = CircleShape,
                                        color = semanticColors.segBg,
                                        modifier = Modifier.size(26.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = NytheIcons.Close,
                                                contentDescription = "Clear",
                                                tint = semanticColors.segFg,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (!showContactLabelField) {
                            Surface(
                                onClick = { showContactLabelField = true },
                                shape = RoundedCornerShape(10.dp),
                                color = semanticColors.segBg,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = NytheIcons.Add,
                                        contentDescription = null,
                                        tint = semanticColors.segFg,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "Add contact label (optional)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = semanticColors.segFg,
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = showContactLabelField) {
                            OutlinedTextField(
                                value = contactName,
                                onValueChange = { contactName = it.take(48) },
                                label = { Text("Contact label") },
                                placeholder = { Text("e.g. Support Team") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            // Private Send Address Output Card (3-part syntax colored from Rust)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (formatted != null) {
                    semanticColors.atelier.cardWell
                } else {
                    semanticColors.atelier.cardBg
                },
                border = BorderStroke(
                    1.dp,
                    when {
                        errorText != null -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                        formatted != null -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        else -> semanticColors.atelier.cardBorder
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "PRIVATE SEND ADDRESS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (hasFromName) {
                            NytheMorphChip(
                                label = "+ From-Name",
                                selected = includeFromName,
                                onClick = { includeFromName = !includeFromName },
                            )
                        }
                    }

                    when {
                        formatted != null -> {
                            val domainColor = NytheTokens.domainTint(formatted.domain, semanticColors.isDark)
                            Text(
                                text = buildAnnotatedString {
                                    if (includeFromName && hasFromName) {
                                        withStyle(
                                            SpanStyle(
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = FontWeight.Medium,
                                            ),
                                        ) {
                                            append("\"${alias.fromName.trim()}\" <")
                                        }
                                    }
                                    withStyle(
                                        SpanStyle(
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    ) {
                                        append(formatted.localPart)
                                    }
                                    withStyle(
                                        SpanStyle(
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    ) {
                                        append(formatted.encodedTarget)
                                    }
                                    withStyle(
                                        SpanStyle(
                                            color = domainColor,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    ) {
                                        append("@")
                                        append(formatted.domain)
                                    }
                                    if (includeFromName && hasFromName) {
                                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                                            append(">")
                                        }
                                    }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (primaryRecipient.isNotEmpty()) {
                                    "Send from $primaryRecipient — your real mailbox stays hidden"
                                } else {
                                    "Send from your verified recipient inbox — your real address stays hidden"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        errorText != null -> {
                            Text(
                                text = errorText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        else -> {
                            Text(
                                text = "Enter a recipient email above to generate a reverse-alias address.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))

            // Boxvi Connected Footer: [ Copy Address | Open Mail ]
            NytheConnectedActionRow(
                height = 48.dp,
                actions = listOf(
                    NytheConnectedActionButton(
                        label = if (justCopied) "Copied" else "Copy Address",
                        icon = if (justCopied) NytheIcons.Check else NytheIcons.ContentCopy,
                        containerColor = if (justCopied) semanticColors.successContainer else semanticColors.segBg,
                        contentColor = if (justCopied) semanticColors.success else semanticColors.segFg,
                        enabled = formatted != null,
                        onClick = { copyToClipboard(activeCopyPayload) },
                    ),
                    NytheConnectedActionButton(
                        label = "Open Mail",
                        icon = NytheIcons.OpenInNew,
                        containerColor = semanticColors.segActiveBg,
                        contentColor = semanticColors.segActiveFg,
                        enabled = formatted != null,
                        weight = 1.1f,
                        onClick = { formatted?.let { openMailApp(it.address) } },
                    ),
                ),
            )
        }
    }
}
