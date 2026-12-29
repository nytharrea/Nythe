@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package dev.nythe.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nythe.app.ui.components.NytheAliasText
import dev.nythe.app.ui.components.NytheButtonGroupOption
import dev.nythe.app.ui.components.NytheConnectedActionButton
import dev.nythe.app.ui.components.NytheConnectedActionRow
import dev.nythe.app.ui.components.NytheConnectedButtonGroup
import dev.nythe.app.ui.components.NytheSectionHeader
import dev.nythe.app.ui.components.NytheSwitch
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.app.ui.theme.buildColoredEmailString
import dev.nythe.ffi.FfiAliasFormat
import dev.nythe.ffi.FfiAppSnapshot
import dev.nythe.ffi.FfiCommand
import dev.nythe.ffi.FfiCreateAliasStyle
import dev.nythe.ffi.FfiWildcardDelimiter

private data class DomainChoice(
    val value: String,
    val rawName: String,
    val isCustom: Boolean,
)

private enum class ExpressMode { STANDARD, WILDCARD, CUSTOM }

/**
 * Approved New Alias Sheet (Section 5.4 & 11):
 * - Fixes custom domain pre-selection matching raw `cd.name` (FQDN) as well as `cd.id`.
 * - Supports all 3 approved selectable styles via `state.uiPrefs.createAliasStyle`:
 *   - 2A (`AIRLOCK_PREVIEW` default): Pinned live preview hero + inline status pill + 2-col colored `@domain` grid.
 *   - 2B (`EXPRESS3_MODE`): Boxvi `Standard | Wildcard | Custom` + horizontal `@domain` rail + Boxvi footer.
 *   - 2C (`COMPOSER_DECK`): 3 calm flat cards (Identity & Domain · Routing & Status · Optional Details).
 */
@Composable
fun CreateAliasSheet(
    state: FfiAppSnapshot,
    onCommand: (FfiCommand) -> Unit,
    onDismiss: () -> Unit,
    initialFormat: FfiAliasFormat? = null,
) {
    val sheetState = rememberNytheModalSheetState()
    val semanticColors = LocalNytheSemanticColors.current
    val defaults = state.defaults
    val sheetStyle = state.uiPrefs.createAliasStyle

    val domainChoices = remember(defaults) {
        buildList {
            for (d in defaults.builtInDomains) {
                add(DomainChoice(value = d, rawName = d, isCustom = false))
            }
            for (cd in defaults.customDomains) {
                if (cd.enabled) {
                    add(DomainChoice(value = cd.id, rawName = cd.name, isCustom = true))
                }
            }
            if (isEmpty() && defaults.defaultDomain.isNotBlank()) {
                add(DomainChoice(value = defaults.defaultDomain, rawName = defaults.defaultDomain, isCustom = false))
            }
        }
    }

    // Section 5.4 Fix: Match raw custom domain FQDN (`cd.name`) as well as UUID (`cd.id`).
    val initialDomain = remember(domainChoices, defaults.defaultDomain, initialFormat) {
        val defaultClean = defaults.defaultDomain.trim()
        val matchedDefault = domainChoices.firstOrNull { choice ->
            choice.value.equals(defaultClean, ignoreCase = true) ||
                choice.rawName.equals(defaultClean, ignoreCase = true)
        }
        if (initialFormat == FfiAliasFormat.CUSTOM) {
            if (matchedDefault?.isCustom == true) matchedDefault
            else domainChoices.firstOrNull { it.isCustom } ?: matchedDefault ?: domainChoices.firstOrNull()
        } else {
            matchedDefault ?: domainChoices.firstOrNull()
        }
    }

    var selectedDomain by remember(initialDomain) { mutableStateOf(initialDomain) }
    var format by remember(defaults.defaultAliasFormat, initialFormat, initialDomain) {
        val preferred = initialFormat ?: defaults.defaultAliasFormat
        mutableStateOf(
            if (preferred == FfiAliasFormat.CUSTOM && initialDomain?.isCustom != true) {
                FfiAliasFormat.WORDS
            } else {
                preferred
            },
        )
    }
    var localPart by remember { mutableStateOf("") }
    var wildcardLocalPart by remember { mutableStateOf("") }
    var wildcardDelimiter by remember { mutableStateOf(FfiWildcardDelimiter.PLUS) }
    var description by remember { mutableStateOf("") }
    var fromName by remember(defaults.defaultFromName) { mutableStateOf(defaults.defaultFromName) }
    var showFromName by remember(defaults.defaultFromName) { mutableStateOf(defaults.defaultFromName.isNotBlank()) }
    var enabled by remember { mutableStateOf(true) }

    val availableRecipients = remember(defaults.verifiedRecipients, defaults.defaultRecipient) {
        defaults.verifiedRecipients.ifEmpty {
            listOfNotNull(defaults.defaultRecipient.takeIf { it.isNotBlank() })
        }
    }
    val pgpEmails = remember(state.recipients) {
        state.recipients.filter { it.hasPgpKey && it.pgpEnabled }.map { it.email.lowercase() }.toSet()
    }
    var selectedRecipients by remember(availableRecipients, defaults.defaultRecipient) {
        mutableStateOf(
            if (defaults.defaultRecipient.isNotBlank()) {
                setOf(defaults.defaultRecipient)
            } else {
                availableRecipients.firstOrNull()?.let { setOf(it) } ?: emptySet()
            },
        )
    }

    val currentDomain = selectedDomain
    val hasCustomDomains = remember(domainChoices) { domainChoices.any { it.isCustom } }

    LaunchedEffect(format, currentDomain) {
        if (format == FfiAliasFormat.WILDCARD && currentDomain != null && !currentDomain.isCustom) {
            onCommand(FfiCommand.FetchWildcardDomainInfo(currentDomain.rawName))
        } else {
            onCommand(FfiCommand.ClearWildcardDomainInfo)
        }
    }

    val wcInfo = state.wildcardDomainInfo?.takeIf {
        format == FfiAliasFormat.WILDCARD &&
            currentDomain != null &&
            !currentDomain.isCustom &&
            it.domain.equals(currentDomain.rawName, ignoreCase = true)
    }
    val wcDelimiterWire = if (wildcardDelimiter == FfiWildcardDelimiter.PLUS) "+" else "."
    val wcDelimiterConflict = wcInfo != null && wcInfo.delimitersUsed.contains(wcDelimiterWire)
    val wcLimitReached = wcInfo != null && wcInfo.count >= wcInfo.limit

    val previewLocal = when (format) {
        FfiAliasFormat.WORDS -> "maple.cipher42"
        FfiAliasFormat.RANDOM -> "k9x4m2p8"
        FfiAliasFormat.UUID -> "7e2a…9f1c"
        FfiAliasFormat.CUSTOM -> localPart.trim().ifBlank { "custom-name" }
        FfiAliasFormat.WILDCARD -> {
            val suffix = wildcardLocalPart.trim().ifBlank { "suffix6" }
            "*$wcDelimiterWire$suffix"
        }
    }
    val previewDomain = currentDomain?.rawName ?: defaults.defaultDomain.ifBlank { "mailx.net" }

    val canSubmit = !state.isBusy &&
        currentDomain != null &&
        selectedRecipients.isNotEmpty() &&
        !wcLimitReached &&
        !wcDelimiterConflict &&
        when (format) {
            FfiAliasFormat.CUSTOM -> currentDomain.isCustom && localPart.isNotBlank()
            FfiAliasFormat.WILDCARD -> wildcardLocalPart.trim().length in 6..12
            else -> true
        }

    fun submit() {
        val domainChoice = currentDomain ?: return
        onCommand(
            FfiCommand.CreateAlias(
                domain = domainChoice.value,
                isCustomDomain = domainChoice.isCustom,
                format = format,
                enabled = enabled,
                description = description.trim(),
                recipients = selectedRecipients.joinToString(","),
                fromName = fromName.trim(),
                localPart = localPart.trim(),
                wildcardLocalPart = wildcardLocalPart.trim(),
                wildcardDelimiter = wildcardDelimiter,
            ),
        )
        onDismiss()
    }

    fun selectDomain(choice: DomainChoice) {
        selectedDomain = choice
        if (!choice.isCustom && format == FfiAliasFormat.CUSTOM) {
            format = FfiAliasFormat.WORDS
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
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            // Pinned Live Preview Hero (2A Airlock Preview & 2B Express)
            if (sheetStyle != FfiCreateAliasStyle.COMPOSER_DECK) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = semanticColors.atelier.cardBg,
                    border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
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
                                text = "NEW ALIAS PREVIEW",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Surface(
                                onClick = { enabled = !enabled },
                                shape = CircleShape,
                                color = if (enabled) semanticColors.successContainer else semanticColors.segBg,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Icon(
                                        imageVector = if (enabled) NytheIcons.CheckCircle else NytheIcons.PauseCircle,
                                        contentDescription = null,
                                        tint = if (enabled) semanticColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = if (enabled) "Active" else "Paused",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (enabled) semanticColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        NytheAliasText(
                            localPart = previewLocal,
                            domain = previewDomain,
                            enabled = enabled,
                            isWildcard = format == FfiAliasFormat.WILDCARD,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = semanticColors.atelier.cardBorder)
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                when (sheetStyle) {
                    FfiCreateAliasStyle.EXPRESS3_MODE -> {
                        // 2B: Top Express 3-Mode switcher
                        val currentExpress = when (format) {
                            FfiAliasFormat.WILDCARD -> ExpressMode.WILDCARD
                            FfiAliasFormat.CUSTOM -> ExpressMode.CUSTOM
                            else -> ExpressMode.STANDARD
                        }
                        NytheConnectedButtonGroup(
                            options = listOf(
                                NytheButtonGroupOption(ExpressMode.STANDARD, "Standard"),
                                NytheButtonGroupOption(ExpressMode.WILDCARD, "Wildcard"),
                                NytheButtonGroupOption(ExpressMode.CUSTOM, "Custom"),
                            ),
                            selected = currentExpress,
                            onSelect = { mode ->
                                when (mode) {
                                    ExpressMode.STANDARD -> if (format == FfiAliasFormat.WILDCARD || format == FfiAliasFormat.CUSTOM) format = FfiAliasFormat.WORDS
                                    ExpressMode.WILDCARD -> format = FfiAliasFormat.WILDCARD
                                    ExpressMode.CUSTOM -> {
                                        if (currentDomain?.isCustom != true) {
                                            domainChoices.firstOrNull { it.isCustom }?.let { selectedDomain = it }
                                        }
                                        format = FfiAliasFormat.CUSTOM
                                    }
                                }
                            },
                            height = 40.dp,
                        )
                        if (currentExpress == ExpressMode.STANDARD) {
                            NytheConnectedButtonGroup(
                                options = listOf(
                                    NytheButtonGroupOption(FfiAliasFormat.WORDS, "Words"),
                                    NytheButtonGroupOption(FfiAliasFormat.RANDOM, "Random"),
                                    NytheButtonGroupOption(FfiAliasFormat.UUID, "UUID"),
                                ),
                                selected = format,
                                onSelect = { format = it },
                                compact = true,
                                height = 36.dp,
                            )
                        }

                        // Horizontal scrollable @domain rail
                        NytheSectionHeader(title = "Domain")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(domainChoices, key = { it.value }, contentType = { "domain_rail_pill" }) { choice ->
                                val isSel = choice == currentDomain
                                val tint = NytheTokens.domainTint(choice.rawName, semanticColors.isDark)
                                Surface(
                                    onClick = { selectDomain(choice) },
                                    shape = CircleShape,
                                    color = if (isSel) tint.copy(alpha = 0.18f) else semanticColors.atelier.cardBg,
                                    border = BorderStroke(
                                        width = if (isSel) 1.5.dp else 1.dp,
                                        color = if (isSel) tint else semanticColors.atelier.cardBorder,
                                    ),
                                ) {
                                    Text(
                                        text = "@${choice.rawName}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = tint,
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                    )
                                }
                            }
                        }
                    }

                    FfiCreateAliasStyle.AIRLOCK_PREVIEW,
                    FfiCreateAliasStyle.COMPOSER_DECK,
                    -> {
                        if (sheetStyle == FfiCreateAliasStyle.COMPOSER_DECK) {
                            Text(
                                text = "New Alias",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }

                        // Format selector (Words | Random | UUID | Wildcard + Custom local part link)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            NytheSectionHeader(title = "Address Format")
                            NytheConnectedButtonGroup(
                                options = listOf(
                                    NytheButtonGroupOption(FfiAliasFormat.WORDS, "Words"),
                                    NytheButtonGroupOption(FfiAliasFormat.RANDOM, "Random"),
                                    NytheButtonGroupOption(FfiAliasFormat.UUID, "UUID"),
                                    NytheButtonGroupOption(FfiAliasFormat.WILDCARD, "Wildcard"),
                                ),
                                selected = format,
                                onSelect = { format = it },
                                compact = true,
                                height = 38.dp,
                            )
                            if (hasCustomDomains) {
                                Surface(
                                    onClick = {
                                        if (currentDomain?.isCustom != true) {
                                            domainChoices.firstOrNull { it.isCustom }?.let { selectedDomain = it }
                                        }
                                        format = if (format == FfiAliasFormat.CUSTOM) FfiAliasFormat.WORDS else FfiAliasFormat.CUSTOM
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (format == FfiAliasFormat.CUSTOM) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    } else {
                                        semanticColors.atelier.cardBg
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (format == FfiAliasFormat.CUSTOM) MaterialTheme.colorScheme.primary else semanticColors.atelier.cardBorder,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                imageVector = NytheIcons.Edit,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = "Custom local part (custom domain)",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                        Icon(
                                            imageVector = if (format == FfiAliasFormat.CUSTOM) NytheIcons.Check else NytheIcons.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }

                        // 2-Column Always-Colored @domain Grid
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            NytheSectionHeader(title = "Domain")
                            domainChoices.chunked(2).forEach { pair ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    pair.forEach { choice ->
                                        val isSel = choice == currentDomain
                                        val tint = NytheTokens.domainTint(choice.rawName, semanticColors.isDark)
                                        Surface(
                                            onClick = { selectDomain(choice) },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isSel) tint.copy(alpha = 0.16f) else semanticColors.atelier.cardBg,
                                            border = BorderStroke(
                                                width = if (isSel) 1.5.dp else 1.dp,
                                                color = if (isSel) tint else semanticColors.atelier.cardBorder,
                                            ),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            ) {
                                                Text(
                                                    text = "@${choice.rawName}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold,
                                                    color = tint,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (choice.isCustom) {
                                                    Text(
                                                        text = "Custom domain",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // Format-specific inputs (Custom / Wildcard)
                AnimatedVisibility(visible = format == FfiAliasFormat.CUSTOM) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (currentDomain?.isCustom != true) {
                            Text(
                                text = "Select a verified custom domain above to use a custom local part.",
                                style = MaterialTheme.typography.bodySmall,
                                color = semanticColors.warning,
                            )
                        }
                        OutlinedTextField(
                            value = localPart,
                            onValueChange = { localPart = it.take(64) },
                            label = { Text("Custom local part") },
                            placeholder = { Text("e.g. billing") },
                            suffix = {
                                Text(
                                    text = "@$previewDomain",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = NytheTokens.domainTint(previewDomain, semanticColors.isDark),
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                AnimatedVisibility(visible = format == FfiAliasFormat.WILDCARD) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = semanticColors.atelier.cardBg,
                        border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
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
                                    text = "Wildcard settings",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (wcInfo != null) {
                                    Text(
                                        text = "${wcInfo.count}/${wcInfo.limit} used",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = if (wcLimitReached) MaterialTheme.colorScheme.error else semanticColors.success,
                                    )
                                }
                            }
                            NytheConnectedButtonGroup(
                                options = listOf(
                                    NytheButtonGroupOption(FfiWildcardDelimiter.PLUS, "Plus (*+suffix)"),
                                    NytheButtonGroupOption(FfiWildcardDelimiter.DOT, "Dot (*.suffix)"),
                                ),
                                selected = wildcardDelimiter,
                                onSelect = { wildcardDelimiter = it },
                                compact = true,
                                height = 36.dp,
                            )
                            OutlinedTextField(
                                value = wildcardLocalPart,
                                onValueChange = { raw ->
                                    wildcardLocalPart = raw.filter { it.isLetterOrDigit() }.take(12)
                                },
                                label = { Text("Wildcard suffix (6–12 alphanumeric)") },
                                placeholder = { Text("e.g. shield26") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (wcLimitReached) {
                                Text(
                                    text = "Wildcard limit (${wcInfo.limit}) reached for $previewDomain.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            } else if (wcDelimiterConflict) {
                                Text(
                                    text = "You already have a wildcard using '$wcDelimiterWire' on $previewDomain. Switch delimiter.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semanticColors.warning,
                                )
                            }
                        }
                    }
                }

                // Forward To (PGP-badged always-colored @recipient rows)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NytheSectionHeader(title = "Forward To", meta = "${selectedRecipients.size} selected")
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = semanticColors.atelier.cardBg,
                        border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            availableRecipients.forEachIndexed { idx, email ->
                                val isChecked = selectedRecipients.contains(email)
                                val hasPgp = pgpEmails.contains(email.lowercase())
                                Surface(
                                    onClick = {
                                        selectedRecipients = if (isChecked && selectedRecipients.size > 1) {
                                            selectedRecipients - email
                                        } else {
                                            selectedRecipients + email
                                        }
                                    },
                                    color = if (isChecked) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                    } else {
                                        Color.Transparent
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isChecked) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            border = BorderStroke(
                                                1.5.dp,
                                                if (isChecked) MaterialTheme.colorScheme.primary else semanticColors.atelier.dockBorder,
                                            ),
                                            modifier = Modifier.size(20.dp),
                                        ) {
                                            if (isChecked) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = NytheIcons.Check,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                }
                                            }
                                        }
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
                                if (idx < availableRecipients.lastIndex) {
                                    HorizontalDivider(
                                        color = semanticColors.atelier.cardBorder,
                                        modifier = Modifier.padding(horizontal = 13.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Details (Note + expandable Sender display name + status toggle for Composer Deck)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = semanticColors.atelier.cardBg,
                    border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it.take(120) },
                            label = { Text("Note (optional)") },
                            placeholder = { Text("e.g. Shopping, Bank, Newsletter") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (sheetStyle == FfiCreateAliasStyle.COMPOSER_DECK || showFromName) {
                            OutlinedTextField(
                                value = fromName,
                                onValueChange = { fromName = it.take(64) },
                                label = { Text("Sender display name (optional)") },
                                placeholder = { Text("Shown when sending from this alias") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            Surface(
                                onClick = { showFromName = true },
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
                                        text = "Add sender display name",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = semanticColors.segFg,
                                    )
                                }
                            }
                        }

                        if (sheetStyle == FfiCreateAliasStyle.COMPOSER_DECK) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Start active & forwarding immediately",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                NytheSwitch(checked = enabled, onCheckedChange = { enabled = it })
                            }
                        }
                    }
                }
            }

            // Sticky Footer
            HorizontalDivider(color = semanticColors.atelier.cardBorder)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                if (sheetStyle == FfiCreateAliasStyle.EXPRESS3_MODE) {
                    NytheConnectedActionRow(
                        height = 48.dp,
                        actions = listOf(
                            NytheConnectedActionButton(
                                label = "Cancel",
                                onClick = onDismiss,
                            ),
                            NytheConnectedActionButton(
                                label = if (state.isBusy) "Creating…" else "Create Alias",
                                icon = NytheIcons.Add,
                                containerColor = semanticColors.segActiveBg,
                                contentColor = semanticColors.segActiveFg,
                                enabled = canSubmit,
                                weight = 1.4f,
                                onClick = ::submit,
                            ),
                        ),
                    )
                } else {
                    Surface(
                        onClick = ::submit,
                        enabled = canSubmit,
                        shape = CircleShape,
                        color = if (canSubmit) semanticColors.segActiveBg else semanticColors.segBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            if (state.isBusy) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = semanticColors.segActiveFg,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = NytheIcons.Add,
                                    contentDescription = null,
                                    tint = if (canSubmit) semanticColors.segActiveFg else semanticColors.segFg.copy(alpha = 0.45f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (state.isBusy) "Creating Alias…" else "Create Alias",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (canSubmit) semanticColors.segActiveFg else semanticColors.segFg.copy(alpha = 0.45f),
                            )
                        }
                    }
                }
            }
        }
    }
}
