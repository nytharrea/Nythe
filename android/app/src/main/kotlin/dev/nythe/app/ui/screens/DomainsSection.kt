package dev.nythe.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import dev.nythe.app.ui.components.NytheConnectedDialogFooter
import dev.nythe.app.ui.components.NythePullToRefreshBox
import dev.nythe.app.ui.components.NytheSectionHeader
import dev.nythe.app.ui.components.NytheSegmentedProgressBar
import dev.nythe.app.ui.components.NytheSheetHeader
import dev.nythe.app.ui.components.NytheSwitch
import dev.nythe.app.ui.components.nytheAtelierSurface
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.app.ui.theme.buildColoredEmailString
import dev.nythe.ffi.FfiAppSnapshot
import dev.nythe.ffi.FfiCommand
import dev.nythe.ffi.FfiCustomDomain
import dev.nythe.ffi.FfiDnsConfig
import dev.nythe.ffi.FfiDnsVerifyResult
import dev.nythe.ffi.FfiDomainHealth
import dev.nythe.ffi.FfiSessionKind

private data class BuiltInDomainTelemetry(
    val aliasCount: Int,
    val forwards: Long,
    val blocks: Long,
    val hasWildcard: Boolean,
)

private enum class DnsFilterMode { ALL, MISSING }

private data class DnsChecklistRecord(
    val id: String,
    val stepIndex: Int,
    val typeBadge: String,
    val title: String,
    val host: String,
    val value: String,
    val verified: Boolean,
    val errorText: String?,
)

/**
 * Approved Domains Redesign (Section 8.2 `Option A Refined` + Section 26 `Concept A: Guided DNS Checklist Cards`):
 * - Custom Domains on top with 3-axis live DNS status (`TXT · MX · Send`) & Boxvi action deck.
 * - Built-in Mailx Domains below as a clean 2-column tappable grid with ZERO left dot and ZERO empty radio circle,
 *   showing always-colored `@domain`, alias count, live `↗ Fwd · ⊘ Blk` telemetry, wildcard badge, and usage bar.
 * - Guided DNS Setup Sheet (`Concept A`) with separate 1-tap Copy tiles for Host & Value, `Copied ✓` session memory,
 *   auto-collapsed verified rows, and sticky Boxvi `[ Copy All | Verify DNS ]`.
 */
@Composable
fun DomainsSection(
    state: FfiAppSnapshot,
    onCommand: (FfiCommand) -> Unit,
    onShowMessage: (String) -> Unit,
    addRequestTrigger: Int = 0,
) {
    val semanticColors = LocalNytheSemanticColors.current
    var showAddDialog by remember { mutableStateOf(false) }
    var dnsTarget by remember { mutableStateOf<FfiCustomDomain?>(null) }
    var editTarget by remember { mutableStateOf<FfiCustomDomain?>(null) }
    var deleteTarget by remember { mutableStateOf<FfiCustomDomain?>(null) }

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
                text = "Custom domain management requires Email & Password sign-in.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val activeDefaultDomain = state.accountSettings.domain.ifBlank { state.defaults.defaultDomain }

    val domainTelemetry = remember(state.visibleAliases, state.defaults.builtInDomains, state.domains) {
        val map = mutableMapOf<String, BuiltInDomainTelemetry>()
        for (alias in state.visibleAliases) {
            if (alias.deleted) continue
            val dom = alias.domain.lowercase().ifBlank { alias.email.substringAfter('@', "").lowercase() }
            if (dom.isEmpty()) continue
            val prev = map[dom]
            map[dom] = BuiltInDomainTelemetry(
                aliasCount = (prev?.aliasCount ?: 0) + 1,
                forwards = (prev?.forwards ?: 0L) + alias.forwards,
                blocks = (prev?.blocks ?: 0L) + alias.blocks,
                hasWildcard = (prev?.hasWildcard ?: false) || alias.wildcard,
            )
        }
        map
    }
    val maxDomainAliasCount = remember(domainTelemetry) {
        domainTelemetry.values.maxOfOrNull { it.aliasCount }?.coerceAtLeast(1) ?: 1
    }

    val builtInPairs = remember(state.defaults.builtInDomains) {
        state.defaults.builtInDomains.chunked(2)
    }

    NythePullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = { onCommand(FfiCommand.RefreshDomains) },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 160.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // Custom Domains Section
            item(key = "domains_custom_header", contentType = "section_header") {
                NytheSectionHeader(
                    title = "Custom Domains",
                    meta = if (state.domains.isEmpty()) "None connected" else "${state.domains.size} connected",
                )
            }

            if (state.domains.isEmpty()) {
                item(key = "domains_empty", contentType = "empty_card") {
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
                                .padding(18.dp),
                        ) {
                            Text(
                                text = "Bring your own domain",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Tap + Add Domain below to connect your own domain with step-by-step DNS verification and catch-all routing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(
                    items = state.domains,
                    key = { it.id },
                    contentType = { "custom_domain_card" },
                ) { domain ->
                    val isDefault = domain.name.equals(activeDefaultDomain, ignoreCase = true)
                    val telemetry = domainTelemetry[domain.name.lowercase()]
                    CustomDomainAtelierCard(
                        domain = domain,
                        isDefault = isDefault,
                        aliasCount = telemetry?.aliasCount ?: 0,
                        onOpenDns = {
                            onCommand(FfiCommand.ClearLastDnsVerify)
                            dnsTarget = domain
                        },
                        onOpenEdit = { editTarget = domain },
                        onSetDefault = { onCommand(FfiCommand.UpdateDefaultDomain(domain.name)) },
                        onOpenDelete = { deleteTarget = domain },
                    )
                }
            }

            // Built-in Mailx Domains — Approved Option A Refined 2-Column Tappable Grid (Zero dots, Zero radio circles)
            if (builtInPairs.isNotEmpty()) {
                item(key = "domains_builtin_header", contentType = "section_header") {
                    NytheSectionHeader(
                        title = "Built-in Mailx Domains",
                        meta = "Tap to set default",
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }

                items(
                    items = builtInPairs,
                    key = { pair -> "builtin_${pair.joinToString("_")}" },
                    contentType = { "builtin_domain_grid_row" },
                ) { pair ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        for (domName in pair) {
                            val isDefault = domName.equals(activeDefaultDomain, ignoreCase = true)
                            val telemetry = domainTelemetry[domName.lowercase()]
                            BuiltInDomainGridTile(
                                domainName = domName,
                                isDefault = isDefault,
                                telemetry = telemetry,
                                maxAliasCount = maxDomainAliasCount,
                                onSelectDefault = {
                                    if (!isDefault) {
                                        onCommand(FfiCommand.UpdateDefaultDomain(domName))
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    // Sculpted Atelier Modal (4B): Add Custom Domain
    if (showAddDialog) {
        var fqdn by remember { mutableStateOf("") }
        val cleaned = fqdn.trim().lowercase().removePrefix("https://").removePrefix("http://").removePrefix("@").trimEnd('/')
        NytheAtelierDialog(
            onDismissRequest = { showAddDialog = false },
            icon = NytheIcons.Dns,
            title = "Add Custom Domain",
            subtitle = "Connect your domain or subdomain for custom Mailx aliases",
            confirmLabel = "Add Domain",
            confirmEnabled = cleaned.contains('.') && !cleaned.contains(' '),
            onConfirm = {
                showAddDialog = false
                onCommand(FfiCommand.AddDomain(cleaned))
            },
        ) {
            NytheAtelierInputField(
                value = fqdn,
                onValueChange = { fqdn = it },
                label = "Domain name",
                placeholder = "mail.example.com",
                monospace = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            if (cleaned.contains('.')) {
                val previewTint = NytheTokens.domainTint(cleaned, semanticColors.isDark)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = semanticColors.atelier.cardWell,
                    border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = "Preview:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "alias@$cleaned",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = previewTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    // Guided DNS Setup Checklist Sheet (Section 26 — Concept A)
    dnsTarget?.let { target ->
        val liveDomain = state.domains.find { it.id == target.id } ?: target
        val verifyResult = state.lastDnsVerify?.takeIf { it.domainId == target.id }
        DomainDnsSheet(
            domain = liveDomain,
            dnsConfig = state.dnsConfig,
            verifyResult = verifyResult,
            isBusy = state.isBusy,
            onVerify = { onCommand(FfiCommand.VerifyDomainDns(target.id)) },
            onShowMessage = onShowMessage,
            onDismiss = { dnsTarget = null },
        )
    }

    // Pure AMOLED Atelier Domain Edit Sheet
    editTarget?.let { target ->
        DomainEditSheet(
            domain = target,
            verifiedRecipients = state.defaults.verifiedRecipients,
            isBusy = state.isBusy,
            onSave = { desc, rcp, fromName, enabled, catchAll, createAlias ->
                editTarget = null
                onCommand(
                    FfiCommand.UpdateDomain(
                        domainId = target.id,
                        description = desc,
                        recipient = rcp,
                        fromName = fromName,
                        enabled = enabled,
                        catchAll = catchAll,
                        createAlias = createAlias,
                    ),
                )
            },
            onDismiss = { editTarget = null },
        )
    }

    // Sculpted Atelier Modal (4B): Delete Custom Domain
    deleteTarget?.let { target ->
        NytheAtelierDialog(
            onDismissRequest = { deleteTarget = null },
            icon = NytheIcons.Delete,
            iconTint = MaterialTheme.colorScheme.error,
            title = "Delete Custom Domain?",
            subtitle = target.name,
            confirmLabel = "Delete Domain",
            confirmDestructive = true,
            onConfirm = {
                deleteTarget = null
                onCommand(FfiCommand.DeleteDomain(target.id))
            },
        ) {
            Text(
                text = "Removing ${target.name} from Mailx will immediately stop forwarding for aliases using this domain.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CustomDomainAtelierCard(
    domain: FfiCustomDomain,
    isDefault: Boolean,
    aliasCount: Int,
    onOpenDns: () -> Unit,
    onOpenEdit: () -> Unit,
    onSetDefault: () -> Unit,
    onOpenDelete: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val domTint = NytheTokens.domainTint(domain.name, semanticColors.isDark)
    val isVerified = domain.health == FfiDomainHealth.FULLY_VERIFIED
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
                    borderColor = when {
                        isDefault -> domTint.copy(alpha = 0.44f)
                        !isVerified -> semanticColors.warning.copy(alpha = 0.34f)
                        else -> Color.Unspecified
                    },
                ),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(9.dp),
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
                        text = "@${domain.name}",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        color = domTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (isDefault) {
                        Surface(
                            shape = CircleShape,
                            color = semanticColors.segActiveBg,
                        ) {
                            Text(
                                text = "Default",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.segActiveFg,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            )
                        }
                    } else if (aliasCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = semanticColors.atelier.cardWell,
                            border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                        ) {
                            Text(
                                text = "$aliasCount ${if (aliasCount == 1) "alias" else "aliases"}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                // 3-Axis Live DNS Status Strip (✓ TXT · ✓ MX · ✓ Send)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DnsAxisPill("TXT", domain.ownerVerified)
                    DnsAxisPill("MX", domain.mxVerified)
                    DnsAxisPill("Send", domain.sendVerified)
                    if (!domain.enabled) {
                        Surface(
                            shape = CircleShape,
                            color = semanticColors.atelier.cardWell,
                        ) {
                            Text(
                                text = "Disabled",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                Text(
                    text = buildString {
                        append(if (domain.catchAll) "Catch-All On" else "Catch-All Off")
                        append(" · ")
                        append(if (domain.createAlias) "Auto-Alias" else "Manual")
                        if (domain.recipient.isNotBlank()) append(" · → ${domain.recipient}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            HorizontalDivider(thickness = 1.dp, color = semanticColors.atelier.cardBorder)

            // Connected Boxvi Action Bar
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
                    .height(38.dp),
            ) {
                DomainDeckButton(
                    label = if (isVerified) "DNS Records" else "Verify DNS",
                    icon = NytheIcons.Dns,
                    containerColor = if (isVerified) semanticColors.segBg else semanticColors.segActiveBg,
                    contentColor = if (isVerified) semanticColors.segFg else semanticColors.segActiveFg,
                    startRadius = 18.dp,
                    endRadius = 8.dp,
                    onClick = onOpenDns,
                    modifier = Modifier.weight(1.25f),
                )
                DomainDeckButton(
                    label = "Settings",
                    icon = NytheIcons.Tune,
                    containerColor = semanticColors.segBg,
                    contentColor = semanticColors.segFg,
                    startRadius = 8.dp,
                    endRadius = 8.dp,
                    onClick = onOpenEdit,
                    modifier = Modifier.weight(0.95f),
                )
                if (isVerified && !isDefault) {
                    DomainDeckButton(
                        label = "Default",
                        icon = NytheIcons.StarBorder,
                        containerColor = semanticColors.segBg,
                        contentColor = MaterialTheme.colorScheme.primary,
                        startRadius = 8.dp,
                        endRadius = 8.dp,
                        onClick = onSetDefault,
                        modifier = Modifier.weight(0.92f),
                    )
                }
                Surface(
                    onClick = onOpenDelete,
                    shape = RoundedCornerShape(
                        topStart = 8.dp,
                        bottomStart = 8.dp,
                        topEnd = 18.dp,
                        bottomEnd = 18.dp,
                    ),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .width(42.dp)
                        .fillMaxHeight(),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = NytheIcons.Delete,
                            contentDescription = "Delete domain",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DomainDeckButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    startRadius: Dp,
    endRadius: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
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
            modifier = Modifier.padding(horizontal = 6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(4.dp))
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

@Composable
private fun DnsAxisPill(label: String, verified: Boolean) {
    val semanticColors = LocalNytheSemanticColors.current
    Surface(
        shape = CircleShape,
        color = if (verified) semanticColors.successContainer else semanticColors.warningContainer,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Icon(
                imageVector = if (verified) NytheIcons.Check else NytheIcons.Schedule,
                contentDescription = null,
                tint = if (verified) semanticColors.success else semanticColors.warning,
                modifier = Modifier.size(11.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (verified) semanticColors.success else semanticColors.warning,
            )
        }
    }
}

/**
 * Approved Built-in Domain Tile (Section 8.2 Option A Refined):
 * - ZERO left colored dot and ZERO empty top-right radio circle.
 * - Shows always-colored `@domain`, bright `Default` pill only on the default domain,
 *   total alias count, live `↗ Fwd · ⊘ Blk` telemetry, wildcard badge, and subtle bottom proportion bar.
 */
@Composable
private fun BuiltInDomainGridTile(
    domainName: String,
    isDefault: Boolean,
    telemetry: BuiltInDomainTelemetry?,
    maxAliasCount: Int,
    onSelectDefault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val domTint = NytheTokens.domainTint(domainName, semanticColors.isDark)
    val aliasCount = telemetry?.aliasCount ?: 0
    val forwards = telemetry?.forwards ?: 0L
    val blocks = telemetry?.blocks ?: 0L
    val hasWildcard = telemetry?.hasWildcard ?: false
    val share = if (aliasCount == 0) 0f else (aliasCount.toFloat() / maxAliasCount.toFloat()).coerceIn(0.08f, 1f)
    val radius = 20.dp

    Surface(
        onClick = onSelectDefault,
        shape = RoundedCornerShape(radius),
        color = Color.Transparent,
        modifier = modifier,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .nytheAtelierSurface(
                    tokens = semanticColors.atelier,
                    topRadius = radius,
                    borderColor = if (isDefault) domTint.copy(alpha = 0.55f) else Color.Unspecified,
                    tintOverlay = if (isDefault) domTint.copy(alpha = 0.06f) else Color.Transparent,
                )
                .padding(horizontal = 13.dp, vertical = 12.dp),
        ) {
            // Top: colored @domain + optional Default pill (no dots or empty circles)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "@$domainName",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    color = domTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = "$aliasCount ${if (aliasCount == 1) "alias" else "aliases"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (isDefault) {
                        Surface(
                            shape = CircleShape,
                            color = semanticColors.segActiveBg,
                        ) {
                            Text(
                                text = "Default",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.segActiveFg,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp),
                            )
                        }
                    } else if (hasWildcard) {
                        Surface(
                            shape = CircleShape,
                            color = domTint.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = "* wildcard",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = domTint,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp),
                            )
                        }
                    }
                }
            }

            // Live Traffic Telemetry (↗ Fwd · ⊘ Blk)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                        text = forwards.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = NytheIcons.Shield,
                        contentDescription = "Blocked",
                        tint = if (blocks > 0L) semanticColors.shieldBlocked else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(11.dp),
                    )
                    Text(
                        text = blocks.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        color = if (blocks > 0L) semanticColors.shieldBlocked else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    )
                }
            }

            // Subtle domain-colored usage proportion bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(semanticColors.atelier.cardBorder),
            ) {
                if (share > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(share)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(domTint),
                    )
                }
            }
        }
    }
}

/**
 * Approved Section 26 — Concept A: `Guided DNS Checklist Cards`
 * - Pure AMOLED bottom sheet with top live verification progress header & `All | Missing` filter.
 * - Step-grouped checklist (`1 · Domain Ownership`, `2 · Receive Mail (MX)`, `3 · Send & Authenticate`).
 * - Separate full-width 1-tap Copy tiles for BOTH `Host / Name` AND `Value / Target` with `Copied ✓` session memory.
 * - Auto-collapsed verified rows (tap to expand anytime).
 * - Sticky Boxvi `[ Copy All | Verify DNS ]` footer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DomainDnsSheet(
    domain: FfiCustomDomain,
    dnsConfig: FfiDnsConfig,
    verifyResult: FfiDnsVerifyResult?,
    isBusy: Boolean,
    onVerify: () -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberNytheModalSheetState()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val semanticColors = LocalNytheSemanticColors.current
    val domTint = NytheTokens.domainTint(domain.name, semanticColors.isDark)

    var filterMode by remember(domain.id) { mutableStateOf(DnsFilterMode.ALL) }
    var copiedKeys by remember(domain.id) { mutableStateOf(setOf<String>()) }
    var manuallyExpandedIds by remember(domain.id) { mutableStateOf(setOf<String>()) }
    var copiedAll by remember(domain.id) { mutableStateOf(false) }

    val records = remember(domain, dnsConfig, verifyResult) {
        val checks = verifyResult?.checks.orEmpty()
        fun findCheck(vararg needles: String) = checks.firstOrNull { ch ->
            val lower = ch.name.lowercase()
            needles.any { lower.contains(it) }
        }
        buildList {
            if (dnsConfig.verify.isNotBlank()) {
                val chk = findCheck("owner", "verify", "txt")
                val passed = chk?.passed ?: domain.ownerVerified
                add(
                    DnsChecklistRecord(
                        id = "owner_txt",
                        stepIndex = 1,
                        typeBadge = "TXT",
                        title = "Domain Ownership Verification",
                        host = "@",
                        value = dnsConfig.verify,
                        verified = passed,
                        errorText = chk?.error?.takeIf { !passed && it.isNotBlank() },
                    ),
                )
            }
            dnsConfig.mxHosts.forEachIndexed { idx, mx ->
                val pri = (idx + 1) * 10
                val chk = findCheck("mx")
                val passed = chk?.passed ?: domain.mxVerified
                add(
                    DnsChecklistRecord(
                        id = "mx_$idx",
                        stepIndex = 2,
                        typeBadge = "MX · Pri $pri",
                        title = if (idx == 0) "Primary Mail Server" else "Backup Mail Server #$idx",
                        host = "@",
                        value = mx,
                        verified = passed,
                        errorText = chk?.error?.takeIf { !passed && it.isNotBlank() },
                    ),
                )
            }
            if (dnsConfig.domain.isNotBlank()) {
                val spfCheck = findCheck("spf")
                val spfPassed = spfCheck?.passed ?: domain.sendVerified
                add(
                    DnsChecklistRecord(
                        id = "spf_txt",
                        stepIndex = 3,
                        typeBadge = "TXT · SPF",
                        title = "Sender Policy Framework (SPF)",
                        host = "@",
                        value = "v=spf1 include:${dnsConfig.domain} ~all",
                        verified = spfPassed,
                        errorText = spfCheck?.error?.takeIf { !spfPassed && it.isNotBlank() },
                    ),
                )
                for (sel in dnsConfig.dkimSelectors) {
                    val dkimCheck = findCheck(sel.lowercase(), "dkim")
                    val dkimPassed = dkimCheck?.passed ?: domain.sendVerified
                    add(
                        DnsChecklistRecord(
                            id = "dkim_$sel",
                            stepIndex = 3,
                            typeBadge = "CNAME",
                            title = "DKIM Signing ($sel)",
                            host = "$sel._domainkey",
                            value = "$sel._domainkey.${dnsConfig.domain}",
                            verified = dkimPassed,
                            errorText = dkimCheck?.error?.takeIf { !dkimPassed && it.isNotBlank() },
                        ),
                    )
                }
            }
        }
    }

    val totalCount = records.size
    val verifiedCount = records.count { it.verified }
    val missingCount = (totalCount - verifiedCount).coerceAtLeast(0)
    val progress = if (totalCount == 0) 0f else verifiedCount.toFloat() / totalCount.toFloat()
    val progressPct = (progress * 100f).toInt()
    val allVerified = totalCount > 0 && missingCount == 0

    val displayedRecords = remember(records, filterMode) {
        if (filterMode == DnsFilterMode.MISSING && missingCount > 0) {
            records.filter { !it.verified }
        } else {
            records
        }
    }

    fun copyField(copyKey: String, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        copiedKeys = copiedKeys + copyKey
    }

    fun copyAllRecords() {
        val formatted = buildString {
            appendLine("# Mailx DNS Records for ${domain.name}")
            for (rec in records) {
                appendLine("${rec.typeBadge}\tHost: ${rec.host}\tValue: ${rec.value}")
            }
        }.trim()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("DNS records for ${domain.name}", formatted))
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        copiedAll = true
        onShowMessage("Copied all $totalCount DNS records")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = NytheTokens.SheetRadius, topEnd = NytheTokens.SheetRadius),
        containerColor = semanticColors.atelier.sheetBg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 16.dp),
            ) {
                // Header + Colored Domain
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = domTint.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, domTint.copy(alpha = 0.28f)),
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = NytheIcons.Dns,
                                contentDescription = null,
                                tint = domTint,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Guided DNS Setup",
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = domain.name,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = domTint,
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (allVerified) semanticColors.successContainer else semanticColors.warningContainer,
                    ) {
                        Text(
                            text = "$progressPct%",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = if (allVerified) semanticColors.success else semanticColors.warning,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                // Top Live Progress Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .nytheAtelierSurface(
                                tokens = semanticColors.atelier,
                                topRadius = 18.dp,
                                borderColor = if (allVerified) semanticColors.success.copy(alpha = 0.34f) else Color.Unspecified,
                            )
                            .padding(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (allVerified) {
                                    "All $totalCount DNS records verified"
                                } else {
                                    "$verifiedCount of $totalCount records verified"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (allVerified) semanticColors.success else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (allVerified) "Ready" else "$missingCount missing",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (allVerified) semanticColors.success else semanticColors.warning,
                            )
                        }
                        NytheSegmentedProgressBar(
                            progress = progress.coerceAtLeast(if (totalCount > 0) 0.05f else 0f),
                            fillColor = if (allVerified) semanticColors.success else MaterialTheme.colorScheme.primary,
                            height = 5.dp,
                        )
                        verifyResult?.message?.takeIf { it.isNotBlank() }?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (verifyResult.allPassed) semanticColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Boxvi All | Missing filter when partially verified
                if (missingCount in 1 until totalCount) {
                    NytheConnectedButtonGroup(
                        options = listOf(
                            NytheButtonGroupOption(DnsFilterMode.ALL, "All ($totalCount)"),
                            NytheButtonGroupOption(DnsFilterMode.MISSING, "Missing ($missingCount)"),
                        ),
                        selected = filterMode,
                        onSelect = { filterMode = it },
                        height = 38.dp,
                    )
                }

                // Step-Grouped Checklist Cards
                val steps = listOf(
                    1 to "1 · Domain Ownership",
                    2 to "2 · Receive Mail (MX)",
                    3 to "3 · Send & Authenticate",
                )
                for ((stepNum, stepTitle) in steps) {
                    val stepRecords = displayedRecords.filter { it.stepIndex == stepNum }
                    if (stepRecords.isEmpty()) continue

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        NytheSectionHeader(
                            title = stepTitle,
                            meta = "${stepRecords.count { it.verified }}/${stepRecords.size}",
                        )
                        for (rec in stepRecords) {
                            val isExpanded = !rec.verified || rec.id in manuallyExpandedIds
                            GuidedDnsRecordCard(
                                record = rec,
                                expanded = isExpanded,
                                hostCopied = "${rec.id}_host" in copiedKeys,
                                valueCopied = "${rec.id}_val" in copiedKeys,
                                onToggleExpand = {
                                    manuallyExpandedIds = if (rec.id in manuallyExpandedIds) {
                                        manuallyExpandedIds - rec.id
                                    } else {
                                        manuallyExpandedIds + rec.id
                                    }
                                },
                                onCopyHost = { copyField("${rec.id}_host", "${rec.typeBadge} Host", rec.host) },
                                onCopyValue = { copyField("${rec.id}_val", "${rec.typeBadge} Value", rec.value) },
                            )
                        }
                    }
                }
            }

            // Sticky Boxvi Connected Footer: [ Copy All | Verify DNS ]
            HorizontalDivider(thickness = 1.dp, color = semanticColors.atelier.cardBorder)
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .height(48.dp),
            ) {
                Surface(
                    onClick = ::copyAllRecords,
                    enabled = records.isNotEmpty(),
                    shape = RoundedCornerShape(
                        topStart = 24.dp,
                        bottomStart = 24.dp,
                        topEnd = 10.dp,
                        bottomEnd = 10.dp,
                    ),
                    color = if (copiedAll) semanticColors.successContainer else semanticColors.segBg,
                    modifier = Modifier
                        .weight(0.92f)
                        .fillMaxHeight(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        Icon(
                            imageVector = if (copiedAll) NytheIcons.Check else NytheIcons.ContentCopy,
                            contentDescription = null,
                            tint = if (copiedAll) semanticColors.success else semanticColors.segFg,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (copiedAll) "Copied All" else "Copy All",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (copiedAll) semanticColors.success else semanticColors.segFg,
                        )
                    }
                }

                Surface(
                    onClick = onVerify,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(
                        topStart = 10.dp,
                        bottomStart = 10.dp,
                        topEnd = 24.dp,
                        bottomEnd = 24.dp,
                    ),
                    color = semanticColors.segActiveBg,
                    modifier = Modifier
                        .weight(1.18f)
                        .fillMaxHeight(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 14.dp),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = semanticColors.segActiveFg,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Verifying…",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.segActiveFg,
                            )
                        } else {
                            Icon(
                                imageVector = NytheIcons.Verified,
                                contentDescription = null,
                                tint = semanticColors.segActiveFg,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Verify DNS",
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

@Composable
private fun GuidedDnsRecordCard(
    record: DnsChecklistRecord,
    expanded: Boolean,
    hostCopied: Boolean,
    valueCopied: Boolean,
    onToggleExpand: () -> Unit,
    onCopyHost: () -> Unit,
    onCopyValue: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val radius = 18.dp
    val statusBg = when {
        record.verified -> semanticColors.successContainer
        record.errorText != null -> MaterialTheme.colorScheme.errorContainer
        else -> semanticColors.warningContainer
    }
    val statusFg = when {
        record.verified -> semanticColors.success
        record.errorText != null -> MaterialTheme.colorScheme.error
        else -> semanticColors.warning
    }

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
                    borderColor = when {
                        record.verified -> semanticColors.success.copy(alpha = 0.28f)
                        record.errorText != null -> MaterialTheme.colorScheme.error.copy(alpha = 0.36f)
                        else -> Color.Unspecified
                    },
                ),
        ) {
            // Top Row (Always visible — auto-collapsed sleek 1-line row when verified!)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = record.verified, onClick = onToggleExpand)
                    .padding(horizontal = 13.dp, vertical = 11.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = semanticColors.atelier.cardWell,
                    border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                ) {
                    Text(
                        text = record.typeBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = CircleShape,
                    color = statusBg,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Icon(
                            imageVector = when {
                                record.verified -> NytheIcons.Check
                                record.errorText != null -> NytheIcons.ErrorOutline
                                else -> NytheIcons.Schedule
                            },
                            contentDescription = null,
                            tint = statusFg,
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            text = when {
                                record.verified -> "Verified"
                                record.errorText != null -> "Missing"
                                else -> "Pending"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = statusFg,
                        )
                    }
                }
                if (record.verified) {
                    Icon(
                        imageVector = if (expanded) NytheIcons.KeyboardArrowDown else NytheIcons.KeyboardArrowRight,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(120)),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 13.dp, end = 13.dp, bottom = 13.dp),
                ) {
                    if (!record.errorText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = record.errorText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                    }

                    // Separate Full-Width 1-Tap Copy Tile for Host / Name
                    DnsCopyFieldTile(
                        label = "HOST / NAME",
                        value = record.host,
                        copied = hostCopied,
                        onCopy = onCopyHost,
                    )

                    // Separate Full-Width 1-Tap Copy Tile for Value / Target
                    DnsCopyFieldTile(
                        label = "VALUE / TARGET",
                        value = record.value,
                        copied = valueCopied,
                        onCopy = onCopyValue,
                    )
                }
            }
        }
    }
}

@Composable
private fun DnsCopyFieldTile(
    label: String,
    value: String,
    copied: Boolean,
    onCopy: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Surface(
        onClick = onCopy,
        shape = RoundedCornerShape(14.dp),
        color = semanticColors.atelier.cardWell,
        border = BorderStroke(
            width = 1.dp,
            color = if (copied) semanticColors.success.copy(alpha = 0.50f) else semanticColors.atelier.cardBorder,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 8.dp, top = 9.dp, bottom = 9.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Surface(
                shape = CircleShape,
                color = if (copied) semanticColors.successContainer else semanticColors.segBg,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Icon(
                        imageVector = if (copied) NytheIcons.Check else NytheIcons.ContentCopy,
                        contentDescription = if (copied) "Copied" else "Copy",
                        tint = if (copied) semanticColors.success else semanticColors.segFg,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = if (copied) "Copied" else "Copy",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (copied) semanticColors.success else semanticColors.segFg,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DomainEditSheet(
    domain: FfiCustomDomain,
    verifiedRecipients: List<String>,
    isBusy: Boolean,
    onSave: (String, String, String, Boolean, Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberNytheModalSheetState()
    val semanticColors = LocalNytheSemanticColors.current
    val domTint = NytheTokens.domainTint(domain.name, semanticColors.isDark)

    var description by remember(domain.id) { mutableStateOf(domain.description) }
    var recipient by remember(domain.id) { mutableStateOf(domain.recipient) }
    var fromName by remember(domain.id) { mutableStateOf(domain.fromName) }
    var enabled by remember(domain.id) { mutableStateOf(domain.enabled) }
    var catchAll by remember(domain.id) { mutableStateOf(domain.catchAll) }
    var createAlias by remember(domain.id) { mutableStateOf(domain.createAlias) }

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
                icon = NytheIcons.Tune,
                title = "Domain Settings",
                subtitle = "@${domain.name}",
                iconTint = domTint,
            )

            NytheAtelierInputField(
                value = description,
                onValueChange = { description = it },
                label = "Description (optional)",
                placeholder = "Personal custom domain",
                showPaste = false,
            )

            NytheAtelierInputField(
                value = fromName,
                onValueChange = { fromName = it },
                label = "Default sender name (optional)",
                placeholder = "Displayed when replying via aliases",
                showPaste = false,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Default recipient for this domain",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DomainRecipientPill(
                        label = "Account Default",
                        isEmail = false,
                        selected = recipient.isEmpty(),
                        onClick = { recipient = "" },
                    )
                    for (rcp in verifiedRecipients) {
                        DomainRecipientPill(
                            label = rcp,
                            isEmail = true,
                            selected = recipient == rcp,
                            onClick = { recipient = rcp },
                        )
                    }
                }
            }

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
                        )
                        .padding(14.dp),
                ) {
                    SettingSwitchRow("Domain enabled", "Forward mail for aliases on this domain", enabled) { enabled = it }
                    HorizontalDivider(color = semanticColors.atelier.cardBorder)
                    SettingSwitchRow("Catch-All", "Accept mail sent to any address on @${domain.name}", catchAll) { catchAll = it }
                    HorizontalDivider(color = semanticColors.atelier.cardBorder)
                    SettingSwitchRow("Auto-create aliases", "Save catch-all addresses automatically on inbound mail", createAlias) { createAlias = it }
                }
            }

            NytheConnectedDialogFooter(
                cancelLabel = "Cancel",
                confirmLabel = "Save Domain",
                confirmEnabled = !isBusy,
                onCancel = onDismiss,
                onConfirm = { onSave(description, recipient, fromName, enabled, catchAll, createAlias) },
            )
        }
    }
}

@Composable
private fun DomainRecipientPill(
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

@Composable
private fun SettingSwitchRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        NytheSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
