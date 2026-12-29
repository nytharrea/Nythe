@file:OptIn(ExperimentalMaterial3Api::class)

package dev.nythe.app.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nythe.app.bridge.AppIconSwitcher
import dev.nythe.app.ui.components.NytheBrandIcon
import dev.nythe.app.ui.components.NytheButtonGroupOption
import dev.nythe.app.ui.components.NytheConnectedButtonGroup
import dev.nythe.app.ui.components.NytheSectionHeader
import dev.nythe.app.ui.components.NytheSheetHeader
import dev.nythe.app.ui.components.NytheSwitch
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.ffi.FfiAliasCardStyle
import dev.nythe.ffi.FfiAliasRow
import dev.nythe.ffi.FfiAppIconChoice
import dev.nythe.ffi.FfiCommand
import dev.nythe.ffi.FfiCreateAliasStyle
import dev.nythe.ffi.FfiSnackbarStyle
import dev.nythe.ffi.FfiThemeMode
import dev.nythe.ffi.FfiThemePalette
import dev.nythe.ffi.FfiUiPrefs

/**
 * Finalized Appearance Sheet (Section 10 & 11 — Zero Bevels, Pure AMOLED Atelier):
 * - Pinned live morphing preview card
 * - 4-way Theme Mode (AMOLED default · Dark · Light · System)
 * - 6 Curated Color Palettes
 * - All 6 Alias Card Shapes (Airlock Keycard default) + 2 card feature toggles
 * - 3 Snackbar Styles (1A Floating Pill default · 1B Top Banner · 1C Split Card)
 * - 3 New Alias Sheet Styles (2A Airlock Preview default · 2B Express 3-Mode · 2C Composer Deck)
 * - 4 App Icons + Reduced Motion
 */
@Composable
fun ThemeAndIconSheet(
    prefs: FfiUiPrefs,
    onCommand: (FfiCommand) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberNytheModalSheetState()
    val context = LocalContext.current
    val semanticColors = LocalNytheSemanticColors.current

    fun updatePrefs(
        mode: FfiThemeMode = prefs.themeMode,
        palette: FfiThemePalette = prefs.themePalette,
        icon: FfiAppIconChoice = prefs.appIcon,
        reducedMotion: Boolean = prefs.reducedMotion,
        aliasCardStyle: FfiAliasCardStyle = prefs.aliasCardStyle,
        showRecessedCopyBar: Boolean = prefs.showRecessedCopyBar,
        showCardTelemetryBar: Boolean = prefs.showCardTelemetryBar,
        snackbarStyle: FfiSnackbarStyle = prefs.snackbarStyle,
        createAliasStyle: FfiCreateAliasStyle = prefs.createAliasStyle,
    ) {
        if (icon != prefs.appIcon) {
            AppIconSwitcher.apply(context, icon)
        }
        onCommand(
            FfiCommand.SetUiPreferences(
                themeMode = mode,
                themePalette = palette,
                appIcon = icon,
                appLockEnabled = prefs.appLockEnabled,
                screenshotProtection = prefs.screenshotProtection,
                reducedMotion = reducedMotion,
                aliasCardStyle = aliasCardStyle,
                showRecessedCopyBar = showRecessedCopyBar,
                showCardTelemetryBar = showCardTelemetryBar,
                snackbarStyle = snackbarStyle,
                createAliasStyle = createAliasStyle,
                privacyMaskEnabled = prefs.privacyMaskEnabled,
                autoClearClipboardEnabled = prefs.autoClearClipboardEnabled,
                autoClearClipboardSeconds = prefs.autoClearClipboardSeconds,
            ),
        )
    }

    val previewAlias = remember {
        FfiAliasRow(
            id = "preview",
            email = "nordic.falcon42@zeropost.net",
            maskedEmail = "nord••••@zeropost.net",
            localPart = "nordic.falcon42",
            domain = "zeropost.net",
            note = "Cloud Storage",
            recipients = "you@proton.me",
            fromName = "Nythe",
            enabled = true,
            pinned = true,
            paused = false,
            pausedUntilIso = "",
            deleted = false,
            wildcard = false,
            origin = 0,
            isCustomDomain = false,
            domainIssue = false,
            canForgetPermanently = false,
            forwards = 48,
            blocks = 6,
            replies = 3,
            sends = 2,
            createdAtEpoch = 0L,
            labelColor = 2u,
            labelTags = listOf("cloud", "billing"),
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = semanticColors.atelier.sheetBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            // Header + Pinned Live Preview Card
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                NytheSheetHeader(
                    icon = NytheIcons.Palette,
                    title = "Appearance",
                    subtitle = "Pure AMOLED Atelier surfaces, palettes & card layout",
                )

                NytheAliasCard(
                    alias = previewAlias,
                    style = prefs.aliasCardStyle,
                    showRecessedCopyBar = prefs.showRecessedCopyBar,
                    showTelemetryBar = prefs.showCardTelemetryBar,
                    privacyMasked = prefs.privacyMaskEnabled,
                    isSelectedBulk = false,
                    bulkModeActive = false,
                    isFullWebSession = true,
                    onOpenDetail = {},
                    onToggleBulk = {},
                    onCopy = {},
                    onPauseOrResume = {},
                    onSendFromAlias = {},
                    onTogglePin = {},
                    onRestore = {},
                    onForget = {},
                )
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = semanticColors.atelier.cardBorder)

            Column(
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                // 1. Theme Mode (4-way Boxvi)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NytheSectionHeader(title = "Theme Mode")
                    NytheConnectedButtonGroup(
                        options = listOf(
                            NytheButtonGroupOption(FfiThemeMode.AMOLED, "AMOLED"),
                            NytheButtonGroupOption(FfiThemeMode.DARK, "Dark"),
                            NytheButtonGroupOption(FfiThemeMode.LIGHT, "Light"),
                            NytheButtonGroupOption(FfiThemeMode.SYSTEM, "System"),
                        ),
                        selected = prefs.themeMode,
                        onSelect = { updatePrefs(mode = it) },
                        compact = true,
                        height = 38.dp,
                    )
                }

                // 2. Color Palette (6 Curated)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NytheSectionHeader(title = "Color Palette", meta = "6 curated")
                    val palettes = buildList {
                        add(PaletteOption(FfiThemePalette.OBSIDIAN, "Obsidian", Color(0xFF000000), NytheTokens.ObsidianDarkPrimary))
                        add(PaletteOption(FfiThemePalette.SAPPHIRE, "Sapphire", Color(0xFF0A0D13), NytheTokens.SapphireDarkPrimary))
                        add(PaletteOption(FfiThemePalette.IZNIK_TILE, "Iznik Tile", Color(0xFF09111A), NytheTokens.IznikDarkPrimary))
                        add(PaletteOption(FfiThemePalette.PURE_MONO, "Pure Mono", Color(0xFF0B0B0D), NytheTokens.MonoDarkPrimary))
                        add(PaletteOption(FfiThemePalette.BOTANICAL, "Botanical", Color(0xFF0A0F0C), NytheTokens.BotanicalDarkPrimary))
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            add(PaletteOption(FfiThemePalette.MATERIAL_YOU, "Material You", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary))
                        }
                    }
                    palettes.chunked(2).forEach { rowItems ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            rowItems.forEach { item ->
                                val selected = prefs.themePalette == item.palette
                                Surface(
                                    onClick = { updatePrefs(palette = item.palette) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                                    } else {
                                        semanticColors.atelier.cardBg
                                    },
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            semanticColors.atelier.cardBorder
                                        },
                                    ),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(item.swatchBg),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(item.swatchAccent),
                                            )
                                        }
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (selected) {
                                            Icon(
                                                imageVector = NytheIcons.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            if (rowItems.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                // 3. Alias Card Shape (All 6 Shapes + 2 Feature Toggles)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NytheSectionHeader(title = "Alias Card Shape", meta = "6 layouts")
                    val shapes = listOf(
                        CardStyleOption(FfiAliasCardStyle.AIRLOCK_KEYCARD, "Airlock Keycard", "Status spine + copy bar"),
                        CardStyleOption(FfiAliasCardStyle.SIDE_RAIL_PRO, "Side Rail Pro", "Full-height copy rail"),
                        CardStyleOption(FfiAliasCardStyle.SPLIT_CAPSULE, "Split Capsule", "Dual interlocking plates"),
                        CardStyleOption(FfiAliasCardStyle.ACTION_DOCK, "Action Dock", "Connected bottom buttons"),
                        CardStyleOption(FfiAliasCardStyle.TERMINAL, "Terminal", "Monospace key/value ledger"),
                        CardStyleOption(FfiAliasCardStyle.COMPACT_RIBBON, "Compact Ribbon", "High-density 2-row list"),
                    )
                    shapes.chunked(2).forEach { pair ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            pair.forEach { opt ->
                                val selected = prefs.aliasCardStyle == opt.style
                                Surface(
                                    onClick = { updatePrefs(aliasCardStyle = opt.style) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                                    } else {
                                        semanticColors.atelier.cardBg
                                    },
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else semanticColors.atelier.cardBorder,
                                    ),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = opt.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (selected) {
                                                Icon(
                                                    imageVector = NytheIcons.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = opt.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Card Feature Toggles
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = semanticColors.atelier.cardBg,
                        border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            AppearanceToggleRow(
                                title = "Recessed copy bar",
                                subtitle = "1-tap monospace copy capsule on cards",
                                checked = prefs.showRecessedCopyBar,
                                onCheckedChange = { updatePrefs(showRecessedCopyBar = it) },
                            )
                            HorizontalDivider(color = semanticColors.atelier.cardBorder, modifier = Modifier.padding(horizontal = 14.dp))
                            AppearanceToggleRow(
                                title = "Stats & health ratio bar",
                                subtitle = "Color-coded traffic counts & clean-delivery bar",
                                checked = prefs.showCardTelemetryBar,
                                onCheckedChange = { updatePrefs(showCardTelemetryBar = it) },
                            )
                        }
                    }
                }

                // 4. Snackbar & New Alias Sheet Styles (Section 11)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NytheSectionHeader(title = "Feedback & Composer")
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Snackbar & toast style",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        NytheConnectedButtonGroup(
                            options = listOf(
                                NytheButtonGroupOption(FfiSnackbarStyle.FLOATING_PILL, "Floating Pill"),
                                NytheButtonGroupOption(FfiSnackbarStyle.TOP_BANNER, "Top Banner"),
                                NytheButtonGroupOption(FfiSnackbarStyle.SPLIT_CARD, "Split Card"),
                            ),
                            selected = prefs.snackbarStyle,
                            onSelect = { updatePrefs(snackbarStyle = it) },
                            compact = true,
                            height = 38.dp,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "New Alias sheet layout",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        NytheConnectedButtonGroup(
                            options = listOf(
                                NytheButtonGroupOption(FfiCreateAliasStyle.AIRLOCK_PREVIEW, "Airlock"),
                                NytheButtonGroupOption(FfiCreateAliasStyle.EXPRESS3_MODE, "Express"),
                                NytheButtonGroupOption(FfiCreateAliasStyle.COMPOSER_DECK, "Deck"),
                            ),
                            selected = prefs.createAliasStyle,
                            onSelect = { updatePrefs(createAliasStyle = it) },
                            compact = true,
                            height = 38.dp,
                        )
                    }
                }

                // 5. App Icon (4 Choices)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NytheSectionHeader(title = "App Icon")
                    val icons = listOf(
                        FfiAppIconChoice.CLASSIC_BLUE_RED to "Classic",
                        FfiAppIconChoice.TURQUOISE to "Turquoise",
                        FfiAppIconChoice.MONOCHROME to "Mono",
                        FfiAppIconChoice.LIGHT_MINIMAL to "Light",
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        icons.forEach { (choice, label) ->
                            val selected = prefs.appIcon == choice
                            Surface(
                                onClick = { updatePrefs(icon = choice) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                                } else {
                                    semanticColors.atelier.cardBg
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else semanticColors.atelier.cardBorder,
                                ),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                ) {
                                    NytheBrandIcon(
                                        choice = choice,
                                        cornerRadius = 12.dp,
                                        modifier = Modifier.size(40.dp),
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                // 6. Reduced Motion
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = semanticColors.atelier.cardBg,
                    border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AppearanceToggleRow(
                        title = "Reduced motion",
                        subtitle = "Replace spring physics with crisp crossfades",
                        checked = prefs.reducedMotion,
                        onCheckedChange = { updatePrefs(reducedMotion = it) },
                    )
                }

                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

private data class PaletteOption(
    val palette: FfiThemePalette,
    val label: String,
    val swatchBg: Color,
    val swatchAccent: Color,
)

private data class CardStyleOption(
    val style: FfiAliasCardStyle,
    val title: String,
    val subtitle: String,
)

@Composable
private fun AppearanceToggleRow(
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
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        NytheSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
