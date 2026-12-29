package dev.nythe.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nythe.app.ui.components.NytheAtelierDialog
import dev.nythe.app.ui.components.NytheAtelierInputField
import dev.nythe.app.ui.components.NytheButtonGroupOption
import dev.nythe.app.ui.components.NytheConnectedButtonGroup
import dev.nythe.app.ui.components.NythePullToRefreshBox
import dev.nythe.app.ui.components.nytheAtelierSurface
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.app.ui.theme.buildColoredEmailString
import dev.nythe.ffi.FfiAppSnapshot
import dev.nythe.ffi.FfiBlocklistItem
import dev.nythe.ffi.FfiBlocklistType
import dev.nythe.ffi.FfiCommand
import dev.nythe.ffi.FfiSessionKind

private enum class BlocklistFilter { ALL, DOMAIN, EMAIL }

/**
 * Approved Blocklist Redesign (Section 8.3 `Option B: Filtered Shield View` + Section 8.4 `4B` Modal):
 * - Boxvi connected sub-filter bar (`All (N) | Domains | Emails`) + recessed search bar.
 * - Atelier shield cards with left amber (Domain) or rose (Email) spine, explicit `*.domain.com` wildcard
 *   notation vs colored `@domain` email, blocked hit counter, and 1-tap `Unblock`.
 * - Sculpted Atelier Modal with Boxvi `Domain | Email` switcher, 1-tap Paste, and live scope preview.
 */
@Composable
fun BlocklistSection(
    state: FfiAppSnapshot,
    onCommand: (FfiCommand) -> Unit,
    addRequestTrigger: Int = 0,
) {
    val semanticColors = LocalNytheSemanticColors.current
    var showAddDialog by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(BlocklistFilter.ALL) }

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
                text = "Blocklist management requires Email & Password sign-in.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val domainCount = remember(state.blocklist) {
        state.blocklist.count { it.itemType == FfiBlocklistType.DOMAIN }
    }
    val emailCount = remember(state.blocklist) {
        state.blocklist.count { it.itemType == FfiBlocklistType.EMAIL }
    }

    val visibleItems = remember(state.blocklist, query, filter) {
        val q = query.trim().lowercase()
        state.blocklist.filter { item ->
            val typeOk = when (filter) {
                BlocklistFilter.ALL -> true
                BlocklistFilter.DOMAIN -> item.itemType == FfiBlocklistType.DOMAIN
                BlocklistFilter.EMAIL -> item.itemType == FfiBlocklistType.EMAIL
            }
            typeOk && (q.isEmpty() || item.value.lowercase().contains(q))
        }
    }

    NythePullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = { onCommand(FfiCommand.RefreshBlocklist) },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 160.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (state.blocklist.isNotEmpty()) {
                item(key = "blocklist_filters", contentType = "filter_bar") {
                    NytheConnectedButtonGroup(
                        options = listOf(
                            NytheButtonGroupOption(BlocklistFilter.ALL, "All (${state.blocklist.size})"),
                            NytheButtonGroupOption(BlocklistFilter.DOMAIN, "Domains ($domainCount)"),
                            NytheButtonGroupOption(BlocklistFilter.EMAIL, "Emails ($emailCount)"),
                        ),
                        selected = filter,
                        onSelect = { filter = it },
                        height = 38.dp,
                    )
                }

                item(key = "blocklist_search", contentType = "search_bar") {
                    val searchFieldState = rememberTextFieldState(initialText = query)
                    LaunchedEffect(searchFieldState) {
                        snapshotFlow { searchFieldState.text.toString() }.collect { typed ->
                            if (typed != query) query = typed
                        }
                    }
                    LaunchedEffect(query) {
                        if (query != searchFieldState.text.toString()) {
                            searchFieldState.setTextAndPlaceCursorAtEnd(query)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.Transparent,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .nytheAtelierSurface(
                                    tokens = semanticColors.atelier,
                                    topRadius = 18.dp,
                                    borderColor = if (query.isNotEmpty()) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    } else {
                                        Color.Unspecified
                                    },
                                )
                                .padding(horizontal = 13.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                imageVector = NytheIcons.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp),
                            )
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.weight(1f),
                            ) {
                                if (searchFieldState.text.isEmpty()) {
                                    Text(
                                        text = "Filter blocked senders or domains…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                BasicTextField(
                                    state = searchFieldState,
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (query.isNotEmpty()) {
                                Surface(
                                    onClick = {
                                        query = ""
                                        searchFieldState.setTextAndPlaceCursorAtEnd("")
                                    },
                                    shape = CircleShape,
                                    color = semanticColors.segBg,
                                    modifier = Modifier.size(24.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = NytheIcons.Close,
                                            contentDescription = "Clear search",
                                            tint = semanticColors.segFg,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (visibleItems.isEmpty()) {
                item(key = "blocklist_empty", contentType = "empty_card") {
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
                                text = if (query.isNotEmpty()) "No matching entries" else "Blocklist is clear",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (query.isNotEmpty()) {
                                    "Try clearing your filter or switching tabs above."
                                } else {
                                    "Tap + Block Sender below to silently discard spam senders or entire domains including subdomains."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(
                    items = visibleItems,
                    key = { it.id },
                    contentType = { "blocklist_shield_card" },
                ) { item ->
                    BlocklistShieldCard(
                        item = item,
                        onRemove = { onCommand(FfiCommand.DeleteBlocklistItem(item.id)) },
                    )
                }
            }
        }
    }

    // Sculpted Atelier Modal (4B): Block Sender or Domain
    if (showAddDialog) {
        var entryType by remember { mutableStateOf(FfiBlocklistType.DOMAIN) }
        var valueInput by remember { mutableStateOf("") }
        val normalized = valueInput.trim().lowercase().removePrefix("*.").removePrefix("@")

        NytheAtelierDialog(
            onDismissRequest = { showAddDialog = false },
            icon = NytheIcons.Block,
            iconTint = semanticColors.shieldBlocked,
            title = "Block Sender or Domain",
            subtitle = "Matching incoming mail is silently discarded before delivery",
            confirmLabel = "Block",
            confirmEnabled = normalized.isNotEmpty() && (
                entryType == FfiBlocklistType.DOMAIN || normalized.contains('@')
                ),
            confirmDestructive = true,
            onConfirm = {
                showAddDialog = false
                onCommand(FfiCommand.AddBlocklistItem(entryType, normalized))
            },
        ) {
            NytheConnectedButtonGroup(
                options = listOf(
                    NytheButtonGroupOption(FfiBlocklistType.DOMAIN, "Domain"),
                    NytheButtonGroupOption(FfiBlocklistType.EMAIL, "Email"),
                ),
                selected = entryType,
                onSelect = { entryType = it },
                height = 38.dp,
            )

            NytheAtelierInputField(
                value = valueInput,
                onValueChange = { valueInput = it },
                label = if (entryType == FfiBlocklistType.DOMAIN) "Domain to block" else "Sender email to block",
                placeholder = if (entryType == FfiBlocklistType.DOMAIN) "spam.example.com" else "promo@spam.example.com",
                monospace = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (entryType == FfiBlocklistType.EMAIL) KeyboardType.Email else KeyboardType.Uri,
                ),
            )

            // Live Scope Preview Strip
            val previewAccent = if (entryType == FfiBlocklistType.DOMAIN) {
                semanticColors.shieldBlocked
            } else {
                MaterialTheme.colorScheme.error
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = previewAccent.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, previewAccent.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    Icon(
                        imageVector = NytheIcons.Shield,
                        contentDescription = null,
                        tint = previewAccent,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = if (entryType == FfiBlocklistType.DOMAIN) {
                            if (normalized.isNotEmpty()) {
                                "Blocks *.$normalized and all addresses on @$normalized"
                            } else {
                                "Blocks the entire domain and all subdomains automatically."
                            }
                        } else {
                            if (normalized.isNotEmpty()) {
                                "Blocks incoming mail strictly from $normalized"
                            } else {
                                "Blocks incoming mail from this exact sender address."
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = previewAccent,
                    )
                }
            }
        }
    }
}

/**
 * Approved Option B — Atelier Shield Card with left amber (Domain) or rose (Email) spine,
 * explicit `*.domain.com` wildcard notation vs colored `@domain` email, hit counter & 1-tap Unblock.
 */
@Composable
private fun BlocklistShieldCard(
    item: FfiBlocklistItem,
    onRemove: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val isDomain = item.itemType == FfiBlocklistType.DOMAIN
    val spineColor = if (isDomain) semanticColors.shieldBlocked else MaterialTheme.colorScheme.error
    val radius = 20.dp

    Surface(
        shape = RoundedCornerShape(radius),
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .nytheAtelierSurface(
                    tokens = semanticColors.atelier,
                    topRadius = radius,
                )
                .padding(start = 10.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        ) {
            // Left semantic vertical spine
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(spineColor),
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                if (isDomain) {
                    Text(
                        text = "*.${item.value.removePrefix("*.")}",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = spineColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text = buildColoredEmailString(
                            email = item.value,
                            darkTheme = semanticColors.isDark,
                            localColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (isDomain) "Domain + subdomains" else "Exact sender",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (item.blocked > 0L) {
                        Surface(
                            shape = CircleShape,
                            color = spineColor.copy(alpha = 0.14f),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Icon(
                                    imageVector = NytheIcons.Shield,
                                    contentDescription = null,
                                    tint = spineColor,
                                    modifier = Modifier.size(10.dp),
                                )
                                Text(
                                    text = "${item.blocked} stopped",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.5.sp,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = spineColor,
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                onClick = onRemove,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.height(32.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) {
                    Text(
                        text = "Unblock",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
