package dev.nythe.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nythe.app.ui.components.NytheAtelierDialog
import dev.nythe.app.ui.components.NytheAtelierInputField
import dev.nythe.app.ui.components.NytheButtonGroupOption
import dev.nythe.app.ui.components.NytheConnectedButtonGroup
import dev.nythe.app.ui.components.NytheConnectedDialogFooter
import dev.nythe.app.ui.components.NytheMorphChip
import dev.nythe.app.ui.components.NythePullToRefreshBox
import dev.nythe.app.ui.components.NytheSectionHeader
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
import dev.nythe.ffi.FfiRule
import dev.nythe.ffi.FfiRuleAction
import dev.nythe.ffi.FfiRuleCondition
import dev.nythe.ffi.FfiRuleDraft
import dev.nythe.ffi.FfiRuleDryRunInput
import dev.nythe.ffi.FfiSessionKind
import dev.nythe.ffi.previewRuleConflicts

private data class PickerOption(
    val wire: String,
    val label: String,
    val hint: String = "",
)

private data class PickerGroup(
    val title: String,
    val options: List<PickerOption>,
)

private val CONDITION_GROUPS = listOf(
    PickerGroup(
        title = "Sender",
        options = listOf(
            PickerOption("sender", "Sender email", "Full from address"),
            PickerOption("sender_domain", "Sender domain", "Domain after @"),
            PickerOption("sender_name", "Sender name", "Display name header"),
        ),
    ),
    PickerGroup(
        title = "Message",
        options = listOf(
            PickerOption("subject", "Subject", "Email subject line"),
            PickerOption("is_mailing_list", "Mailing list", "List-Unsubscribe header present"),
            PickerOption("has_attachments", "Has attachments", "Message contains files"),
        ),
    ),
    PickerGroup(
        title = "Alias & Destination",
        options = listOf(
            PickerOption("alias", "Alias", "Your Mailx alias address"),
            PickerOption("alias_description", "Alias note", "Mailx alias description"),
            PickerOption("destination", "Destination", "Target inbox address"),
            PickerOption("alias_is_wildcard", "Wildcard alias", "Matched via *@domain"),
        ),
    ),
)

private val ALL_CONDITION_OPTIONS = CONDITION_GROUPS.flatMap { it.options }

private val BOOLEAN_CONDITION_TYPES = setOf(
    "is_mailing_list",
    "has_attachments",
    "alias_is_wildcard",
)

private val OPERATOR_GROUPS = listOf(
    PickerGroup(
        title = "Positive Match",
        options = listOf(
            PickerOption("contains", "contains"),
            PickerOption("is", "equals"),
            PickerOption("starts_with", "starts with"),
            PickerOption("ends_with", "ends with"),
            PickerOption("matches", "matches regex"),
        ),
    ),
    PickerGroup(
        title = "Negative Match",
        options = listOf(
            PickerOption("not_contains", "does not contain"),
            PickerOption("is_not", "does not equal"),
            PickerOption("not_starts_with", "does not start with"),
            PickerOption("not_ends_with", "does not end with"),
            PickerOption("not_matches", "does not match regex"),
        ),
    ),
)

private val ALL_OPERATOR_OPTIONS = OPERATOR_GROUPS.flatMap { it.options }

private val ACTION_GROUPS = listOf(
    PickerGroup(
        title = "Protection",
        options = listOf(
            PickerOption("block", "Block message", "Silently drop incoming email"),
            PickerOption("deactivate_alias", "Deactivate alias", "Disable the matched alias"),
            PickerOption("blocklist_sender", "Blocklist sender", "Add sender to permanent blocklist"),
            PickerOption("blocklist_domain", "Blocklist domain", "Add sender domain to blocklist"),
        ),
    ),
    PickerGroup(
        title = "Routing",
        options = listOf(
            PickerOption("forward_to", "Forward to recipient", "Override target forwarding inbox"),
        ),
    ),
    PickerGroup(
        title = "Transform & Privacy",
        options = listOf(
            PickerOption("remove_attachments", "Remove attachments", "Strip files before forwarding"),
            PickerOption("replace_subject", "Replace subject", "Rewrite subject using {subject}"),
            PickerOption("set_display_name", "Set sender name", "Customize From display name"),
            PickerOption("set_alias_description", "Set alias note", "Update Mailx alias description"),
            PickerOption("disable_encryption", "Disable encryption", "Bypass OpenPGP for this match"),
        ),
    ),
    PickerGroup(
        title = "Flow Control",
        options = listOf(
            PickerOption("stop", "Stop more rules", "Prevent lower-priority rules from running"),
        ),
    ),
)

private val ALL_ACTION_OPTIONS = ACTION_GROUPS.flatMap { it.options }

private val ACTIONS_NEEDING_VALUE = setOf(
    "forward_to",
    "replace_subject",
    "set_display_name",
    "set_alias_description",
)

private data class StarterRuleRecipe(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val draftBuilder: (primaryRecipientId: String) -> FfiRuleDraft,
)

private val STARTER_RECIPES = listOf(
    StarterRuleRecipe(
        id = "block_spam_domain",
        title = "Block spam domain",
        subtitle = "Drop emails from noisy marketing domains",
        icon = NytheIcons.Block,
        draftBuilder = {
            FfiRuleDraft(
                name = "Block spam domain",
                operator = "AND",
                conditions = listOf(
                    FfiRuleCondition("sender_domain", "contains", listOf("promo-example.com")),
                ),
                actions = listOf(
                    FfiRuleAction("block", ""),
                ),
                forwards = true,
                replies = false,
                sends = false,
            )
        },
    ),
    StarterRuleRecipe(
        id = "vip_routing",
        title = "VIP inbox routing",
        subtitle = "Route priority senders straight to a chosen inbox",
        icon = NytheIcons.Star,
        draftBuilder = { primaryId ->
            FfiRuleDraft(
                name = "VIP inbox routing",
                operator = "AND",
                conditions = listOf(
                    FfiRuleCondition("sender", "contains", listOf("vip@example.com")),
                ),
                actions = listOf(
                    FfiRuleAction("forward_to", primaryId),
                    FfiRuleAction("stop", ""),
                ),
                forwards = true,
                replies = false,
                sends = false,
            )
        },
    ),
    StarterRuleRecipe(
        id = "clean_list_files",
        title = "Clean mailing list files",
        subtitle = "Strip attachments from bulk mailing lists",
        icon = NytheIcons.Shield,
        draftBuilder = {
            FfiRuleDraft(
                name = "Clean mailing list files",
                operator = "AND",
                conditions = listOf(
                    FfiRuleCondition("is_mailing_list", "", emptyList()),
                    FfiRuleCondition("has_attachments", "", emptyList()),
                ),
                actions = listOf(
                    FfiRuleAction("remove_attachments", ""),
                ),
                forwards = true,
                replies = false,
                sends = false,
            )
        },
    ),
    StarterRuleRecipe(
        id = "disable_leaked",
        title = "Auto-disable leaked alias",
        subtitle = "Pause & drop suspicious phishing bursts on a target alias",
        icon = NytheIcons.WarningAmber,
        draftBuilder = {
            FfiRuleDraft(
                name = "Auto-disable leaked alias",
                operator = "AND",
                conditions = listOf(
                    FfiRuleCondition("alias", "contains", listOf("leaked")),
                    FfiRuleCondition("subject", "contains", listOf("urgent", "verify account")),
                ),
                actions = listOf(
                    FfiRuleAction("deactivate_alias", ""),
                    FfiRuleAction("block", ""),
                ),
                forwards = true,
                replies = false,
                sends = false,
            )
        },
    ),
)

private fun conditionLabel(wire: String): String =
    ALL_CONDITION_OPTIONS.find { it.wire == wire }?.label ?: wire

private fun operatorLabel(wire: String): String =
    ALL_OPERATOR_OPTIONS.find { it.wire == wire }?.label ?: wire.replace('_', ' ')

private fun actionLabel(wire: String): String =
    ALL_ACTION_OPTIONS.find { it.wire == wire }?.label ?: wire

/**
 * Approved Rules Tab Redesign (Section 7):
 * - Single clean `Rules` header (zero duplicate titles, zero stray app icon) + `Test`, `Order`, `+ New`.
 * - Empty state with 4 real 1-tap Mailx starter recipes (plus compact bottom strip when rules exist).
 * - Atelier Rule Cards with left emerald status spine & natural-language `IF → THEN` pipeline.
 * - Categorized Sentence-Style Rule Builder replacing the 33-chip wall + interactive value chips.
 * - Prominent Offline Rust Dry-Run Simulator (`Test`).
 */
@Composable
fun RulesScreen(
    state: FfiAppSnapshot,
    onCommand: (FfiCommand) -> Unit,
) {
    if (state.sessionKind != FfiSessionKind.FULL_WEB) {
        val semanticColors = LocalNytheSemanticColors.current
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = semanticColors.warningContainer,
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = NytheIcons.Lock,
                            contentDescription = null,
                            tint = semanticColors.warning,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                Text(
                    text = "Email Sign-In Required",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Automation rules require signing in with Email & Password.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        return
    }

    val semanticColors = LocalNytheSemanticColors.current
    var editorDraftPreset by remember { mutableStateOf<FfiRuleDraft?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<FfiRule?>(null) }
    var deletingRule by remember { mutableStateOf<FfiRule?>(null) }
    var showDryRunSheet by remember { mutableStateOf(false) }
    var reorderMode by remember { mutableStateOf(false) }
    var activeFilter by remember { mutableStateOf("all") }

    val verifiedRecipients = remember(state.recipients) { state.recipients.filter { it.isActive } }
    val recipientById = remember(state.recipients) { state.recipients.associateBy { it.id } }

    val visibleRules = remember(state.rules, activeFilter, reorderMode) {
        if (reorderMode) {
            state.rules
        } else {
            state.rules.filter { r ->
                when (activeFilter) {
                    "active" -> r.active
                    "paused" -> !r.active
                    "forwards" -> r.forwards
                    "other" -> r.replies || r.sends
                    else -> true
                }
            }
        }
    }

    val activeCount = remember(state.rules) { state.rules.count { it.active } }
    val totalHits = remember(state.rules) { state.rules.sumOf { it.applied } }

    NythePullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = { onCommand(FfiCommand.RefreshRules) },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // Single clean Rules header (eliminates duplicate Rules / Automation Rules titles)
            item(key = "rules_header", contentType = "header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "Rules",
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.6).sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "$activeCount active · ${state.rules.size}/50 · $totalHits hits",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (state.rules.isNotEmpty() && !reorderMode) {
                            Surface(
                                onClick = {
                                    onCommand(FfiCommand.ClearRuleDryRun)
                                    showDryRunSheet = true
                                },
                                shape = RoundedCornerShape(
                                    topStart = 20.dp,
                                    bottomStart = 20.dp,
                                    topEnd = 8.dp,
                                    bottomEnd = 8.dp,
                                ),
                                color = semanticColors.segBg,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                ) {
                                    Icon(
                                        imageVector = NytheIcons.PlayArrow,
                                        contentDescription = null,
                                        tint = semanticColors.segFg,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = "Test",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = semanticColors.segFg,
                                    )
                                }
                            }
                        }

                        if (state.rules.size > 1) {
                            Surface(
                                onClick = { reorderMode = !reorderMode },
                                shape = if (reorderMode) CircleShape else RoundedCornerShape(8.dp),
                                color = if (reorderMode) semanticColors.segActiveBg else semanticColors.segBg,
                            ) {
                                Text(
                                    text = if (reorderMode) "Done" else "Order",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (reorderMode) semanticColors.segActiveFg else semanticColors.segFg,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                )
                            }
                        }

                        if (!reorderMode) {
                            Surface(
                                onClick = {
                                    editorDraftPreset = null
                                    showCreateSheet = true
                                },
                                shape = if (state.rules.isEmpty()) {
                                    CircleShape
                                } else {
                                    RoundedCornerShape(
                                        topStart = 8.dp,
                                        bottomStart = 8.dp,
                                        topEnd = 20.dp,
                                        bottomEnd = 20.dp,
                                    )
                                },
                                color = semanticColors.segActiveBg,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                ) {
                                    Icon(
                                        imageVector = NytheIcons.Add,
                                        contentDescription = null,
                                        tint = semanticColors.segActiveFg,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = "New",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = semanticColors.segActiveFg,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (reorderMode) {
                item(key = "rules_reorder_banner", contentType = "banner") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Reorder priority — Mailx evaluates active rules top-to-bottom until a rule stops further processing.",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            } else if (state.rules.isNotEmpty()) {
                item(key = "rules_filters", contentType = "filter_bar") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val filters = listOf(
                            "all" to "All",
                            "active" to "Active",
                            "paused" to "Paused",
                            "forwards" to "Forwards",
                            "other" to "Replies / Sends",
                        )
                        items(filters, key = { it.first }, contentType = { "filter_chip" }) { (k, label) ->
                            NytheMorphChip(
                                label = label,
                                selected = activeFilter == k,
                                onClick = { activeFilter = k },
                            )
                        }
                    }
                }
            }

            // Empty State with 4 Real 1-Tap Mailx Starter Recipes
            if (state.rules.isEmpty()) {
                item(key = "rules_empty_hero", contentType = "empty_card") {
                    Surface(
                        shape = RoundedCornerShape(NytheTokens.CardRadius),
                        color = Color.Transparent,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .nytheAtelierSurface(
                                    tokens = semanticColors.atelier,
                                    topRadius = NytheTokens.CardRadius,
                                )
                                .padding(18.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = NytheIcons.Rule,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Automate your Mailx shield",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = "Start from a 1-tap recipe below or tap + New above.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "rules_templates_header", contentType = "section_header") {
                    NytheSectionHeader(
                        title = "Quick Starter Recipes",
                        meta = "1-tap pre-fill",
                    )
                }

                items(
                    items = STARTER_RECIPES,
                    key = { it.id },
                    contentType = { "starter_recipe_card" },
                ) { recipe ->
                    StarterRecipeCard(
                        recipe = recipe,
                        onSelect = {
                            val primaryId = verifiedRecipients.firstOrNull()?.id.orEmpty()
                            editorDraftPreset = recipe.draftBuilder(primaryId)
                            showCreateSheet = true
                        },
                    )
                }
            } else if (visibleRules.isEmpty()) {
                item(key = "rules_filter_empty", contentType = "empty_card") {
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
                                text = "No rules match this filter",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Switch filters above or tap + New to create a rule.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = visibleRules,
                    key = { _, rule -> rule.id },
                    contentType = { _, _ -> "rule_atelier_card" },
                ) { _, rule ->
                    val realIdx = state.rules.indexOfFirst { it.id == rule.id }.coerceAtLeast(0)
                    RuleAtelierCard(
                        rule = rule,
                        position = realIdx + 1,
                        reorderMode = reorderMode,
                        canMoveUp = realIdx > 0,
                        canMoveDown = realIdx < state.rules.lastIndex,
                        recipientById = recipientById,
                        onToggleActive = { active ->
                            onCommand(FfiCommand.ToggleRuleActive(rule.id, active))
                        },
                        onMoveUp = { onCommand(FfiCommand.MoveRule(rule.id, moveUp = true)) },
                        onMoveDown = { onCommand(FfiCommand.MoveRule(rule.id, moveUp = false)) },
                        onEdit = { editingRule = rule },
                        onDelete = { deletingRule = rule },
                    )
                }

                // Compact Quick Templates strip at bottom even when rules exist
                if (!reorderMode) {
                    item(key = "rules_bottom_templates", contentType = "template_strip") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 6.dp),
                        ) {
                            NytheSectionHeader(
                                title = "Quick Templates",
                                meta = "Tap to customize",
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                items(STARTER_RECIPES, key = { "strip_${it.id}" }) { recipe ->
                                    Surface(
                                        onClick = {
                                            val primaryId = verifiedRecipients.firstOrNull()?.id.orEmpty()
                                            editorDraftPreset = recipe.draftBuilder(primaryId)
                                            showCreateSheet = true
                                        },
                                        shape = CircleShape,
                                        color = semanticColors.atelier.cardBg,
                                        border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        ) {
                                            Icon(
                                                imageVector = recipe.icon,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = recipe.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        RuleEditorSheet(
            initialRule = null,
            presetDraft = editorDraftPreset,
            verifiedRecipients = verifiedRecipients,
            isBusy = state.isBusy,
            onSave = { draft ->
                showCreateSheet = false
                editorDraftPreset = null
                onCommand(FfiCommand.CreateRule(draft))
            },
            onDismiss = {
                showCreateSheet = false
                editorDraftPreset = null
            },
        )
    }

    editingRule?.let { target ->
        RuleEditorSheet(
            initialRule = target,
            presetDraft = null,
            verifiedRecipients = verifiedRecipients,
            isBusy = state.isBusy,
            onSave = { draft ->
                editingRule = null
                onCommand(FfiCommand.UpdateRule(target.id, draft))
            },
            onDismiss = { editingRule = null },
        )
    }

    deletingRule?.let { target ->
        NytheAtelierDialog(
            onDismissRequest = { deletingRule = null },
            icon = NytheIcons.Delete,
            iconTint = MaterialTheme.colorScheme.error,
            title = "Delete Rule?",
            subtitle = target.name,
            confirmLabel = "Delete Rule",
            confirmDestructive = true,
            onConfirm = {
                deletingRule = null
                onCommand(FfiCommand.DeleteRule(target.id))
            },
        ) {
            Text(
                text = "This permanently removes \"${target.name}\" from your Mailx automation pipeline.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showDryRunSheet) {
        RuleDryRunSheet(
            state = state,
            onRun = { input -> onCommand(FfiCommand.RunRuleDryRun(input)) },
            onDismiss = {
                showDryRunSheet = false
                onCommand(FfiCommand.ClearRuleDryRun)
            },
        )
    }
}

@Composable
private fun StarterRecipeCard(
    recipe: StarterRuleRecipe,
    onSelect: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val radius = 20.dp
    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(radius),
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
                    topRadius = radius,
                )
                .padding(horizontal = 14.dp, vertical = 13.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = semanticColors.atelier.cardWell,
                border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = recipe.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = recipe.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = NytheIcons.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleAtelierCard(
    rule: FfiRule,
    position: Int,
    reorderMode: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    recipientById: Map<String, FfiRecipient>,
    onToggleActive: (Boolean) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val scopeText = remember(rule.forwards, rule.replies, rule.sends) {
        listOfNotNull(
            if (rule.forwards) "Forwards" else null,
            if (rule.replies) "Replies" else null,
            if (rule.sends) "Sends" else null,
        ).joinToString(" · ")
    }
    val cardRadius = 22.dp
    val spineColor = if (rule.active) semanticColors.success else semanticColors.atelier.cardBorder

    Surface(
        shape = RoundedCornerShape(cardRadius),
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .nytheAtelierSurface(
                    tokens = semanticColors.atelier,
                    topRadius = cardRadius,
                )
                .padding(start = 10.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
        ) {
            // Left vertical status spine (emerald when active)
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(spineColor),
            )

            Spacer(Modifier.width(11.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                // Row 1: Priority badge + Rule name + Switch / Reorder arrows
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = semanticColors.atelier.cardWell,
                        border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                    ) {
                        Text(
                            text = "#$position",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                    Text(
                        text = rule.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (reorderMode) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(
                                onClick = onMoveUp,
                                enabled = canMoveUp,
                                shape = CircleShape,
                                color = semanticColors.segBg,
                                modifier = Modifier.size(32.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = NytheIcons.ArrowUpward,
                                        contentDescription = "Move up",
                                        tint = if (canMoveUp) semanticColors.segFg else semanticColors.segFg.copy(alpha = 0.30f),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            Surface(
                                onClick = onMoveDown,
                                enabled = canMoveDown,
                                shape = CircleShape,
                                color = semanticColors.segBg,
                                modifier = Modifier.size(32.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = NytheIcons.ArrowDownward,
                                        contentDescription = "Move down",
                                        tint = if (canMoveDown) semanticColors.segFg else semanticColors.segFg.copy(alpha = 0.30f),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        NytheSwitch(checked = rule.active, onCheckedChange = onToggleActive)
                    }
                }

                if (reorderMode) {
                    Text(
                        text = "${rule.conditions.size} condition(s) → ${rule.actions.size} action(s) · $scopeText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    // Natural-language IF pipeline well (tap to edit)
                    Surface(
                        onClick = onEdit,
                        shape = RoundedCornerShape(15.dp),
                        color = semanticColors.atelier.cardWell,
                        border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(11.dp),
                        ) {
                            rule.conditions.forEachIndexed { idx, cond ->
                                val label = conditionLabel(cond.condType)
                                val desc = if (cond.condType in BOOLEAN_CONDITION_TYPES) {
                                    label
                                } else {
                                    "$label ${operatorLabel(cond.matchMode)} \"${cond.values.joinToString(", ")}\""
                                }
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (idx == 0) semanticColors.segBg else MaterialTheme.colorScheme.primaryContainer,
                                    ) {
                                        Text(
                                            text = if (idx == 0) "IF" else rule.operator,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = if (idx == 0) semanticColors.segFg else MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    // Color-coded THEN action pills
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = semanticColors.segBg,
                        ) {
                            Text(
                                text = "THEN",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.segFg,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            )
                        }
                        for (act in rule.actions) {
                            val label = actionLabel(act.actionType)
                            val displayValue = if (act.actionType == "forward_to" && act.value.isNotBlank()) {
                                act.value.split(",")
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                    .joinToString(", ") { id -> recipientById[id]?.email ?: id }
                            } else {
                                act.value
                            }
                            val text = if (displayValue.isBlank()) label else "$label: $displayValue"
                            val (pillBg, pillFg) = when (act.actionType) {
                                "block", "deactivate_alias", "blocklist_sender", "blocklist_domain" ->
                                    MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
                                "forward_to" ->
                                    semanticColors.successContainer to semanticColors.success
                                "remove_attachments", "stop", "disable_encryption" ->
                                    semanticColors.warningContainer to semanticColors.warning
                                else ->
                                    MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                            }
                            Surface(shape = CircleShape, color = pillBg) {
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pillFg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        if (rule.invalidRecipients) {
                            Surface(shape = CircleShape, color = semanticColors.warningContainer) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Icon(
                                        imageVector = NytheIcons.WarningAmber,
                                        contentDescription = null,
                                        tint = semanticColors.warning,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = "Invalid recipient",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = semanticColors.warning,
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = semanticColors.atelier.cardBorder)

                    // Scope, hits & connected Edit/Delete pills
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "$scopeText · ${rule.applied} hits",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Surface(
                                onClick = onEdit,
                                shape = RoundedCornerShape(
                                    topStart = 18.dp,
                                    bottomStart = 18.dp,
                                    topEnd = 8.dp,
                                    bottomEnd = 8.dp,
                                ),
                                color = semanticColors.segBg,
                                modifier = Modifier.height(30.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 11.dp),
                                ) {
                                    Icon(
                                        imageVector = NytheIcons.Edit,
                                        contentDescription = null,
                                        tint = semanticColors.segFg,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "Edit",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = semanticColors.segFg,
                                    )
                                }
                            }
                            Surface(
                                onClick = onDelete,
                                shape = RoundedCornerShape(
                                    topStart = 8.dp,
                                    bottomStart = 8.dp,
                                    topEnd = 18.dp,
                                    bottomEnd = 18.dp,
                                ),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier
                                    .width(34.dp)
                                    .height(30.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = NytheIcons.Delete,
                                        contentDescription = "Delete rule",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class BuilderCondition(
    val condType: String = "sender_domain",
    val matchMode: String = "contains",
    val values: List<String> = emptyList(),
    val pendingInput: String = "",
)

private data class BuilderAction(
    val actionType: String = "block",
    val value: String = "",
)

private sealed interface BuilderPickerTarget {
    data class ConditionField(val index: Int) : BuilderPickerTarget
    data class ConditionOperator(val index: Int) : BuilderPickerTarget
    data class ActionType(val index: Int) : BuilderPickerTarget
}

/**
 * Approved Categorized Sentence-Style Rule Builder (Section 7 — Replaces 33-Chip Wall):
 * - Live natural-language `IF → THEN` preview card + real-time Rust conflict warnings.
 * - Boxvi connected `Match ALL | Match ANY` and `Forwards | Replies | Sends`.
 * - Compact 2-pill Condition rows (`[ Field ▾ ]` + `[ Operator ▾ ]`) opening grouped modal pickers +
 *   interactive value chips (add/remove individual values cleanly).
 * - Grouped Action picker with contextual colored verified recipient pills for `Forward to`.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RuleEditorSheet(
    initialRule: FfiRule?,
    presetDraft: FfiRuleDraft?,
    verifiedRecipients: List<FfiRecipient>,
    isBusy: Boolean,
    onSave: (FfiRuleDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberNytheModalSheetState()
    val semanticColors = LocalNytheSemanticColors.current
    val recipientById = remember(verifiedRecipients) { verifiedRecipients.associateBy { it.id } }

    var name by remember { mutableStateOf(initialRule?.name ?: presetDraft?.name ?: "") }
    var operator by remember {
        mutableStateOf(
            initialRule?.operator?.ifBlank { "AND" }
                ?: presetDraft?.operator?.ifBlank { "AND" }
                ?: "AND",
        )
    }
    var forwards by remember { mutableStateOf(initialRule?.forwards ?: presetDraft?.forwards ?: true) }
    var replies by remember { mutableStateOf(initialRule?.replies ?: presetDraft?.replies ?: false) }
    var sends by remember { mutableStateOf(initialRule?.sends ?: presetDraft?.sends ?: false) }
    var conditions by remember {
        val src = initialRule?.conditions ?: presetDraft?.conditions
        mutableStateOf(
            src?.map {
                BuilderCondition(
                    condType = it.condType,
                    matchMode = it.matchMode.ifBlank { "contains" },
                    values = it.values,
                )
            }?.ifEmpty { listOf(BuilderCondition()) } ?: listOf(BuilderCondition()),
        )
    }
    var actions by remember {
        val src = initialRule?.actions ?: presetDraft?.actions
        mutableStateOf(
            src?.map { BuilderAction(it.actionType, it.value) }
                ?.ifEmpty { listOf(BuilderAction()) } ?: listOf(BuilderAction()),
        )
    }
    var activePicker by remember { mutableStateOf<BuilderPickerTarget?>(null) }

    val liveDraft = remember(name, operator, forwards, replies, sends, conditions, actions) {
        FfiRuleDraft(
            name = name.trim(),
            operator = operator,
            conditions = conditions.map { c ->
                val isBool = c.condType in BOOLEAN_CONDITION_TYPES
                val combined = buildList {
                    addAll(c.values)
                    val trailing = c.pendingInput.trim()
                    if (trailing.isNotEmpty() && trailing !in c.values) add(trailing)
                }
                FfiRuleCondition(
                    condType = c.condType,
                    matchMode = if (isBool) "" else c.matchMode,
                    values = if (isBool) emptyList() else combined,
                )
            },
            actions = actions.map { a ->
                FfiRuleAction(
                    actionType = a.actionType,
                    value = if (a.actionType in ACTIONS_NEEDING_VALUE) a.value.trim() else "",
                )
            },
            forwards = forwards,
            replies = replies,
            sends = sends,
        )
    }
    val liveWarnings = remember(liveDraft) { previewRuleConflicts(liveDraft) }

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
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                NytheSheetHeader(
                    icon = NytheIcons.Rule,
                    title = if (initialRule == null) "New Rule" else "Edit Rule",
                    subtitle = "Build a sentence-style automation rule",
                )

                // Live Natural-Language IF → THEN Preview Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .nytheAtelierSurface(
                                tokens = semanticColors.atelier,
                                topRadius = 18.dp,
                                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                            )
                            .padding(13.dp),
                    ) {
                        Text(
                            text = "LIVE PREVIEW",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        val ifSummary = liveDraft.conditions.joinToString(" ${liveDraft.operator} ") { cond ->
                            if (cond.condType in BOOLEAN_CONDITION_TYPES) {
                                conditionLabel(cond.condType)
                            } else {
                                val vals = if (cond.values.isEmpty()) "…" else "\"${cond.values.joinToString("\", \"")}\""
                                "${conditionLabel(cond.condType)} ${operatorLabel(cond.matchMode)} $vals"
                            }
                        }
                        val thenSummary = liveDraft.actions.joinToString(" + ") { act ->
                            val lbl = actionLabel(act.actionType)
                            val valText = if (act.actionType == "forward_to" && act.value.isNotBlank()) {
                                act.value.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                    .joinToString(", ") { id -> recipientById[id]?.email ?: id }
                            } else {
                                act.value
                            }
                            if (valText.isBlank()) lbl else "$lbl ($valText)"
                        }
                        Text(
                            text = "IF $ifSummary",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "THEN $thenSummary",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = semanticColors.success,
                        )
                    }
                }

                // Live Rust Conflict Check
                if (liveWarnings.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = semanticColors.warningContainer,
                        border = BorderStroke(1.dp, semanticColors.warning.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = NytheIcons.WarningAmber,
                                    contentDescription = null,
                                    tint = semanticColors.warning,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "Rule Tip & Conflict Check",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = semanticColors.warning,
                                )
                            }
                            for (warn in liveWarnings) {
                                Text(
                                    text = "• $warn",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semanticColors.warning,
                                )
                            }
                        }
                    }
                }

                NytheAtelierInputField(
                    value = name,
                    onValueChange = { if (it.length <= 50) name = it },
                    label = "Rule name (1–50 chars)",
                    placeholder = "Block noisy newsletters",
                    showPaste = false,
                )

                // Match Logic & Scope
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NytheSectionHeader(title = "Match Logic & Scope")
                    NytheConnectedButtonGroup(
                        options = listOf(
                            NytheButtonGroupOption("AND", "Match ALL (AND)"),
                            NytheButtonGroupOption("OR", "Match ANY (OR)"),
                        ),
                        selected = operator,
                        onSelect = { operator = it },
                        height = 38.dp,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp),
                    ) {
                        DirectionToggleSegment("Forwards", forwards, 19.dp, 8.dp, { forwards = !forwards }, Modifier.weight(1f))
                        DirectionToggleSegment("Replies", replies, 8.dp, 8.dp, { replies = !replies }, Modifier.weight(1f))
                        DirectionToggleSegment("Sends", sends, 8.dp, 19.dp, { sends = !sends }, Modifier.weight(1f))
                    }
                }

                // Conditions (Compact 2-Pill Sentence Rows + Interactive Value Chips)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        NytheSectionHeader(title = "Conditions (${conditions.size}/5)")
                        if (conditions.size < 5) {
                            Surface(
                                onClick = { conditions = conditions + BuilderCondition() },
                                shape = CircleShape,
                                color = semanticColors.segBg,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    Icon(NytheIcons.Add, contentDescription = null, tint = semanticColors.segFg, modifier = Modifier.size(14.dp))
                                    Text("Add", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = semanticColors.segFg)
                                }
                            }
                        }
                    }

                    conditions.forEachIndexed { idx, cond ->
                        val isBool = cond.condType in BOOLEAN_CONDITION_TYPES
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.Transparent,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(9.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .nytheAtelierSurface(
                                        tokens = semanticColors.atelier,
                                        topRadius = 18.dp,
                                    )
                                    .padding(13.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = if (idx == 0) "IF" else "$operator Condition ${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (conditions.size > 1) {
                                        Surface(
                                            onClick = { conditions = conditions.filterIndexed { i, _ -> i != idx } },
                                            shape = CircleShape,
                                            color = semanticColors.segBg,
                                            modifier = Modifier.size(24.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(NytheIcons.Close, contentDescription = "Remove condition", tint = semanticColors.segFg, modifier = Modifier.size(13.dp))
                                            }
                                        }
                                    }
                                }

                                // Compact 2-Pill Dropdown Triggers ([ Field ▾ ] + [ Operator ▾ ])
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    SentencePickerPill(
                                        label = conditionLabel(cond.condType),
                                        onClick = { activePicker = BuilderPickerTarget.ConditionField(idx) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (!isBool) {
                                        SentencePickerPill(
                                            label = operatorLabel(cond.matchMode),
                                            accent = MaterialTheme.colorScheme.primary,
                                            onClick = { activePicker = BuilderPickerTarget.ConditionOperator(idx) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }

                                // Interactive Value Chips (Hidden for boolean conditions)
                                if (!isBool) {
                                    fun commitPendingChip() {
                                        val token = cond.pendingInput.trim().trimEnd(',')
                                        if (token.isNotEmpty()) {
                                            conditions = conditions.mapIndexed { i, item ->
                                                if (i == idx) {
                                                    val nextVals = if (token in item.values) item.values else item.values + token
                                                    item.copy(values = nextVals, pendingInput = "")
                                                } else {
                                                    item
                                                }
                                            }
                                        }
                                    }

                                    if (cond.values.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            for (chipVal in cond.values) {
                                                Surface(
                                                    onClick = {
                                                        conditions = conditions.mapIndexed { i, item ->
                                                            if (i == idx) item.copy(values = item.values - chipVal) else item
                                                        }
                                                    },
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                        modifier = Modifier.padding(start = 10.dp, end = 7.dp, top = 5.dp, bottom = 5.dp),
                                                    ) {
                                                        Text(
                                                            text = chipVal,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontFamily = FontFamily.Monospace,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        )
                                                        Icon(
                                                            imageVector = NytheIcons.Close,
                                                            contentDescription = "Remove value",
                                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            modifier = Modifier.size(12.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        NytheAtelierInputField(
                                            value = cond.pendingInput,
                                            onValueChange = { raw ->
                                                if (raw.endsWith(",") || raw.endsWith("\n")) {
                                                    val cleaned = raw.trimEnd(',', '\n').trim()
                                                    conditions = conditions.mapIndexed { i, item ->
                                                        if (i == idx) {
                                                            val nextVals = if (cleaned.isNotEmpty() && cleaned !in item.values) {
                                                                item.values + cleaned
                                                            } else {
                                                                item.values
                                                            }
                                                            item.copy(values = nextVals, pendingInput = "")
                                                        } else {
                                                            item
                                                        }
                                                    }
                                                } else {
                                                    conditions = conditions.mapIndexed { i, item ->
                                                        if (i == idx) item.copy(pendingInput = raw) else item
                                                    }
                                                }
                                            },
                                            placeholder = "Add match value…",
                                            monospace = true,
                                            showPaste = false,
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                            onImeAction = { commitPendingChip() },
                                            modifier = Modifier.weight(1f),
                                        )
                                        Surface(
                                            onClick = ::commitPendingChip,
                                            enabled = cond.pendingInput.isNotBlank(),
                                            shape = CircleShape,
                                            color = if (cond.pendingInput.isNotBlank()) semanticColors.segActiveBg else semanticColors.segBg,
                                            modifier = Modifier.height(42.dp),
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                            ) {
                                                Text(
                                                    text = "+ Add",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (cond.pendingInput.isNotBlank()) semanticColors.segActiveFg else semanticColors.segFg.copy(alpha = 0.5f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Actions (Grouped Action Picker + Contextual Recipient Pills)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        NytheSectionHeader(title = "Actions (${actions.size}/5)")
                        if (actions.size < 5) {
                            Surface(
                                onClick = { actions = actions + BuilderAction(actionType = "stop") },
                                shape = CircleShape,
                                color = semanticColors.segBg,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    Icon(NytheIcons.Add, contentDescription = null, tint = semanticColors.segFg, modifier = Modifier.size(14.dp))
                                    Text("Add", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = semanticColors.segFg)
                                }
                            }
                        }
                    }

                    actions.forEachIndexed { idx, act ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.Transparent,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(9.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .nytheAtelierSurface(
                                        tokens = semanticColors.atelier,
                                        topRadius = 18.dp,
                                    )
                                    .padding(13.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = if (idx == 0) "THEN" else "AND Action ${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = semanticColors.success,
                                    )
                                    if (actions.size > 1) {
                                        Surface(
                                            onClick = { actions = actions.filterIndexed { i, _ -> i != idx } },
                                            shape = CircleShape,
                                            color = semanticColors.segBg,
                                            modifier = Modifier.size(24.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(NytheIcons.Close, contentDescription = "Remove action", tint = semanticColors.segFg, modifier = Modifier.size(13.dp))
                                            }
                                        }
                                    }
                                }

                                SentencePickerPill(
                                    label = actionLabel(act.actionType),
                                    accent = when (act.actionType) {
                                        "block", "deactivate_alias", "blocklist_sender", "blocklist_domain" -> MaterialTheme.colorScheme.error
                                        "forward_to" -> semanticColors.success
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    onClick = { activePicker = BuilderPickerTarget.ActionType(idx) },
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                if (act.actionType == "forward_to" && verifiedRecipients.isNotEmpty()) {
                                    val selectedIds = act.value.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        for (rcp in verifiedRecipients) {
                                            val isSel = rcp.id in selectedIds
                                            Surface(
                                                onClick = {
                                                    val updated = if (isSel) selectedIds - rcp.id else selectedIds + rcp.id
                                                    actions = actions.mapIndexed { i, item ->
                                                        if (i == idx) item.copy(value = updated.joinToString(",")) else item
                                                    }
                                                },
                                                shape = CircleShape,
                                                color = if (isSel) semanticColors.segActiveBg else semanticColors.atelier.cardWell,
                                                border = if (isSel) null else BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                                            ) {
                                                if (isSel) {
                                                    Text(
                                                        text = rcp.email,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.Bold,
                                                        color = semanticColors.segActiveFg,
                                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                                    )
                                                } else {
                                                    Text(
                                                        text = buildColoredEmailString(
                                                            email = rcp.email,
                                                            darkTheme = semanticColors.isDark,
                                                            localColor = MaterialTheme.colorScheme.onSurface,
                                                        ),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else if (act.actionType in ACTIONS_NEEDING_VALUE) {
                                    NytheAtelierInputField(
                                        value = act.value,
                                        onValueChange = { txt ->
                                            actions = actions.mapIndexed { i, item ->
                                                if (i == idx) item.copy(value = txt) else item
                                            }
                                        },
                                        label = when (act.actionType) {
                                            "replace_subject" -> "Subject template (use {subject})"
                                            "set_display_name" -> "Sender display name"
                                            "set_alias_description" -> "Alias description"
                                            else -> "Action value"
                                        },
                                        placeholder = if (act.actionType == "replace_subject") "[Tag] {subject}" else "Enter value…",
                                        showPaste = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Sticky Boxvi Footer
            HorizontalDivider(color = semanticColors.atelier.cardBorder)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                NytheConnectedDialogFooter(
                    cancelLabel = "Cancel",
                    confirmLabel = if (initialRule == null) "Create Rule" else "Save Rule",
                    confirmEnabled = name.isNotBlank() && !isBusy && (forwards || replies || sends),
                    onCancel = onDismiss,
                    onConfirm = { onSave(liveDraft) },
                )
            }
        }
    }

    // Grouped Modal Picker for Condition Field / Operator / Action Type
    activePicker?.let { target ->
        val (title, groups, currentWire) = when (target) {
            is BuilderPickerTarget.ConditionField ->
                Triple("Choose Condition Field", CONDITION_GROUPS, conditions.getOrNull(target.index)?.condType.orEmpty())
            is BuilderPickerTarget.ConditionOperator ->
                Triple("Choose Match Operator", OPERATOR_GROUPS, conditions.getOrNull(target.index)?.matchMode.orEmpty())
            is BuilderPickerTarget.ActionType ->
                Triple("Choose Action", ACTION_GROUPS, actions.getOrNull(target.index)?.actionType.orEmpty())
        }
        GroupedOptionPickerSheet(
            title = title,
            groups = groups,
            selectedWire = currentWire,
            onSelect = { wire ->
                when (target) {
                    is BuilderPickerTarget.ConditionField -> {
                        conditions = conditions.mapIndexed { i, item ->
                            if (i == target.index) item.copy(condType = wire) else item
                        }
                    }
                    is BuilderPickerTarget.ConditionOperator -> {
                        conditions = conditions.mapIndexed { i, item ->
                            if (i == target.index) item.copy(matchMode = wire) else item
                        }
                    }
                    is BuilderPickerTarget.ActionType -> {
                        actions = actions.mapIndexed { i, item ->
                            if (i == target.index) item.copy(actionType = wire, value = "") else item
                        }
                    }
                }
                activePicker = null
            },
            onDismiss = { activePicker = null },
        )
    }
}

@Composable
private fun DirectionToggleSegment(
    label: String,
    selected: Boolean,
    startRadius: androidx.compose.ui.unit.Dp,
    endRadius: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(
            topStart = startRadius,
            bottomStart = startRadius,
            topEnd = endRadius,
            bottomEnd = endRadius,
        ),
        color = if (selected) semanticColors.segActiveBg else semanticColors.segBg,
        modifier = modifier.fillMaxHeight(),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) semanticColors.segActiveFg else semanticColors.segFg,
            )
        }
    }
}

@Composable
private fun SentencePickerPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.onSurface,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = semanticColors.atelier.cardWell,
        border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
        modifier = modifier.height(40.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = NytheIcons.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupedOptionPickerSheet(
    title: String,
    groups: List<PickerGroup>,
    selectedWire: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberNytheModalSheetState()
    val semanticColors = LocalNytheSemanticColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = NytheTokens.SheetRadius, topEnd = NytheTokens.SheetRadius),
        containerColor = semanticColors.atelier.sheetBg,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
            )

            for (group in groups) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    NytheSectionHeader(title = group.title)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.Transparent,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .nytheAtelierSurface(
                                    tokens = semanticColors.atelier,
                                    topRadius = 18.dp,
                                ),
                        ) {
                            group.options.forEachIndexed { idx, opt ->
                                val isSel = opt.wire == selectedWire
                                if (idx > 0) {
                                    HorizontalDivider(color = semanticColors.atelier.cardBorder)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelect(opt.wire) }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = opt.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        )
                                        if (opt.hint.isNotBlank()) {
                                            Text(
                                                text = opt.hint,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    if (isSel) {
                                        Icon(
                                            imageVector = NytheIcons.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Approved Atelier Dry-Run Simulator (`Test` button — Section 7):
 * Wired directly to the offline Rust `dry_run_rules` engine with zero network calls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RuleDryRunSheet(
    state: FfiAppSnapshot,
    onRun: (FfiRuleDryRunInput) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberNytheModalSheetState()
    val semanticColors = LocalNytheSemanticColors.current

    var sender by remember { mutableStateOf("promo@newsletter.example") }
    var subject by remember { mutableStateOf("Weekly digest & deals") }
    var alias by remember { mutableStateOf(state.visibleAliases.firstOrNull()?.email ?: "shop@mailx.net") }
    var direction by remember { mutableStateOf("forward") }
    var isMailingList by remember { mutableStateOf(true) }
    var hasAttachments by remember { mutableStateOf(false) }

    val quickAliases = remember(state.visibleAliases) {
        state.visibleAliases.filter { !it.deleted }.take(5)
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
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            NytheSheetHeader(
                icon = NytheIcons.PlayArrow,
                title = "Rule Simulator",
                subtitle = "100% offline dry-run in exact priority order",
            )

            NytheAtelierInputField(
                value = sender,
                onValueChange = { sender = it },
                label = "Sample sender email",
                placeholder = "promo@newsletter.example",
                monospace = true,
            )
            NytheAtelierInputField(
                value = subject,
                onValueChange = { subject = it },
                label = "Sample subject",
                placeholder = "Weekly digest & deals",
                showPaste = false,
            )
            NytheAtelierInputField(
                value = alias,
                onValueChange = { alias = it },
                label = "Target alias",
                placeholder = "shop@mailx.net",
                monospace = true,
            )

            if (quickAliases.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickAliases, key = { it.id }) { item ->
                        NytheMorphChip(
                            label = item.note.ifBlank { item.localPart },
                            selected = alias.equals(item.email, ignoreCase = true),
                            onClick = { alias = item.email },
                        )
                    }
                }
            }

            NytheConnectedButtonGroup(
                options = listOf(
                    NytheButtonGroupOption("forward", "Forward"),
                    NytheButtonGroupOption("reply", "Reply"),
                    NytheButtonGroupOption("send", "Send"),
                ),
                selected = direction,
                onSelect = { direction = it },
                height = 38.dp,
            )

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .nytheAtelierSurface(
                            tokens = semanticColors.atelier,
                            topRadius = 18.dp,
                        )
                        .padding(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Mailing list header present", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        NytheSwitch(checked = isMailingList, onCheckedChange = { isMailingList = it })
                    }
                    HorizontalDivider(color = semanticColors.atelier.cardBorder)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Message has attachments", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        NytheSwitch(checked = hasAttachments, onCheckedChange = { hasAttachments = it })
                    }
                }
            }

            Button(
                onClick = {
                    onRun(
                        FfiRuleDryRunInput(
                            sender = sender.trim(),
                            senderName = "",
                            subject = subject.trim(),
                            alias = alias.trim(),
                            aliasDescription = "",
                            destination = sender.trim(),
                            direction = direction,
                            isMailingList = isMailingList,
                            hasAttachments = hasAttachments,
                            aliasIsWildcard = alias.trim().startsWith("*"),
                        ),
                    )
                },
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Icon(NytheIcons.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Run Offline Simulation", fontWeight = FontWeight.Bold)
            }

            if (state.ruleDryRunResults.isNotEmpty()) {
                NytheSectionHeader(
                    title = "Simulation Trace",
                    meta = "${state.ruleDryRunResults.count { it.matched }} matched",
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.ruleDryRunResults.forEachIndexed { idx, res ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Transparent,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .nytheAtelierSurface(
                                        tokens = semanticColors.atelier,
                                        topRadius = 16.dp,
                                        borderColor = if (res.matched) semanticColors.success.copy(alpha = 0.42f) else Color.Unspecified,
                                        tintOverlay = if (res.matched) semanticColors.success.copy(alpha = 0.06f) else Color.Transparent,
                                    )
                                    .padding(13.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = if (res.matched) NytheIcons.CheckCircle else NytheIcons.Close,
                                        contentDescription = null,
                                        tint = if (res.matched) semanticColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "#${idx + 1} ${res.ruleName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (res.stoppedProcessing) {
                                        Surface(
                                            shape = CircleShape,
                                            color = semanticColors.warningContainer,
                                        ) {
                                            Text(
                                                text = "Stopped",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = semanticColors.warning,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = if (res.matched) {
                                        "Actions: ${res.actionsSummary.joinToString(" · ")}"
                                    } else {
                                        "Did not match this sample email"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (res.matched) semanticColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
