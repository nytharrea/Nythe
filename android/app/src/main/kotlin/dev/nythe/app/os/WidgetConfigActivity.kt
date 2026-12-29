package dev.nythe.app.os

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nythe.app.NytheApplication
import dev.nythe.app.ui.components.NytheMorphChip
import dev.nythe.app.ui.components.NytheSegmentedItem
import dev.nythe.app.ui.components.SegmentedPosition
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.NytheTheme
import dev.nythe.app.ui.theme.NytheTokens

private enum class ConfigurableWidgetKind(val title: String, val subtitle: String) {
    QUICK_FORGE("Configure Airlock Quick Forge", "Pure AMOLED instant alias forge & copy readout"),
    ALIAS_DECK("Configure Airlock Alias Deck", "Pure AMOLED keycard deck with colored @domain"),
    SHIELD_PULSE("Configure Shield Pulse", "Pure AMOLED live Mailx traffic & 7-day sparkline"),
    SINGLE_ALIAS("Configure Single Alias Tile", "Pin one favorite alias with Copy & Pause 24h"),
}

private val WidgetAmoledCard = Color(0xFF08090C)
private val WidgetAmoledWell = Color(0xFF101319)
private val WidgetAmoledPill = Color(0xFF161A23)
private val WidgetAmoledInk = Color(0xFFE8EDF5)
private val WidgetAmoledOnInk = Color(0xFF090C12)
private val WidgetAmoledBorder = Color(0x1CFFFFFF)
private val WidgetAmoledSub = Color(0xFF96A0B4)
private val WidgetAmoledEmerald = Color(0xFF34D399)
private val WidgetAmoledAmber = Color(0xFFFBBF24)
private val WidgetAmoledSky = Color(0xFF60A5FA)

/**
 * Per-widget (`appWidgetId`) Compose configuration screen for all configurable pure-AMOLED
 * Atelier Nythe home-screen widgets (Quick Forge, Alias Deck, Shield Pulse, Single Alias Tile).
 */
class WidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setResult(RESULT_CANCELED)
        appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val manager = AppWidgetManager.getInstance(this)
        val providerClass = manager.getAppWidgetInfo(appWidgetId)?.provider?.className.orEmpty()
        val kind = when {
            providerClass.endsWith(QuickCreateWidgetProvider::class.java.simpleName) -> ConfigurableWidgetKind.QUICK_FORGE
            providerClass.endsWith(ShieldPulseWidgetProvider::class.java.simpleName) -> ConfigurableWidgetKind.SHIELD_PULSE
            providerClass.endsWith(SingleAliasWidgetProvider::class.java.simpleName) -> ConfigurableWidgetKind.SINGLE_ALIAS
            else -> ConfigurableWidgetKind.ALIAS_DECK
        }

        val initialConfig = NytheWidgetStore.readConfig(this, appWidgetId)
        val widgetState = NytheWidgetStore.readState(this)
        val engineSnap = (application as NytheApplication).container.engine.currentState()

        setContent {
            NytheTheme(
                themeMode = engineSnap.uiPrefs.themeMode,
                palette = engineSnap.uiPrefs.themePalette,
                reducedMotion = engineSnap.uiPrefs.reducedMotion,
            ) {
                WidgetConfigScreen(
                    kind = kind,
                    initialConfig = initialConfig,
                    widgetState = widgetState,
                    onCancel = { finish() },
                    onSave = { config ->
                        NytheWidgetStore.saveConfig(applicationContext, appWidgetId, config)
                        NytheWidgetStore.notifyAllWidgets(applicationContext)
                        val resultIntent = Intent().apply {
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        }
                        setResult(RESULT_OK, resultIntent)
                        finish()
                    },
                )
            }
        }
    }
}

@Composable
private fun WidgetConfigScreen(
    kind: ConfigurableWidgetKind,
    initialConfig: WidgetInstanceConfig,
    widgetState: WidgetSurfaceState,
    onCancel: () -> Unit,
    onSave: (WidgetInstanceConfig) -> Unit,
) {
    var listMode by remember { mutableStateOf(initialConfig.listMode) }
    var tapMode by remember { mutableStateOf(initialConfig.tapMode) }
    var privacyMasked by remember { mutableStateOf(initialConfig.privacyMasked) }
    var sensitiveClipboard by remember { mutableStateOf(initialConfig.sensitiveClipboard) }
    var focusedAliasId by remember { mutableStateOf(initialConfig.focusedAliasId) }
    var statsPeriod90d by remember { mutableStateOf(initialConfig.statsPeriod90d) }

    val fallbackEntry = remember {
        WidgetAliasEntry(
            id = "preview",
            email = "velvet.cedar42@mailx.net",
            maskedEmail = "ve••••@mailx.net",
            note = "Shopping",
            domain = "mailx.net",
            enabled = true,
            paused = false,
            pinned = true,
            forwards = 64,
            blocks = 11,
            createdAtEpoch = 0,
        )
    }

    val previewEntry = when (kind) {
        ConfigurableWidgetKind.SINGLE_ALIAS -> widgetState.resolveFocusAlias(focusedAliasId) ?: fallbackEntry
        else -> widgetState.latestAlias ?: fallbackEntry
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                IconButton(onClick = onCancel) {
                    Icon(NytheIcons.Close, contentDescription = "Close")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = kind.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = kind.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                // Live Pure-AMOLED Atelier Preview Card
                AmoledConfigPreviewCard(
                    kind = kind,
                    entry = previewEntry,
                    telemetry = widgetState.telemetry,
                    listMode = listMode,
                    tapMode = tapMode,
                    privacyMasked = privacyMasked,
                    statsPeriod90d = statsPeriod90d,
                )

                when (kind) {
                    ConfigurableWidgetKind.ALIAS_DECK -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Alias Source",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                WidgetListMode.entries.forEach { mode ->
                                    NytheMorphChip(
                                        label = when (mode) {
                                            WidgetListMode.PINNED -> "Pinned"
                                            WidgetListMode.RECENT -> "Recent"
                                            WidgetListMode.ALL -> "All Active"
                                        },
                                        selected = listMode == mode,
                                        onClick = { listMode = mode },
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Row Tap Action",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                NytheMorphChip(
                                    label = "Detail + Copy Pill",
                                    selected = tapMode == WidgetTapMode.DETAIL_AND_COPY,
                                    onClick = { tapMode = WidgetTapMode.DETAIL_AND_COPY },
                                )
                                NytheMorphChip(
                                    label = "Tap Row to Copy",
                                    selected = tapMode == WidgetTapMode.TAP_TO_COPY,
                                    onClick = { tapMode = WidgetTapMode.TAP_TO_COPY },
                                )
                            }
                            Text(
                                text = if (tapMode == WidgetTapMode.DETAIL_AND_COPY) {
                                    "Tap a keycard to open Alias Detail, or tap its Copy pill to copy immediately."
                                } else {
                                    "Tap anywhere on an alias row to copy immediately with extra horizontal room."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    ConfigurableWidgetKind.SHIELD_PULSE -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Default Telemetry Window",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                NytheMorphChip(
                                    label = "Last 7 Days (7D)",
                                    selected = !statsPeriod90d,
                                    onClick = { statsPeriod90d = false },
                                )
                                NytheMorphChip(
                                    label = "Last 90 Days (90D)",
                                    selected = statsPeriod90d,
                                    onClick = { statsPeriod90d = true },
                                )
                            }
                            Text(
                                text = "You can also tap the 7D / 90D badge directly on the widget to flip windows anytime.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    ConfigurableWidgetKind.SINGLE_ALIAS -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Pinned Focus Alias",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            if (widgetState.appLockEnabled) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = WidgetAmoledWell,
                                    border = BorderStroke(1.dp, WidgetAmoledBorder),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "App Lock is active. Unlock Nythe or leave Auto selected so your first pinned alias appears when unlocked.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WidgetAmoledSub,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }
                            } else if (widgetState.rows.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = WidgetAmoledWell,
                                    border = BorderStroke(1.dp, WidgetAmoledBorder),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Sign in and sync aliases in Nythe to pick a specific alias for this tile.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WidgetAmoledSub,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FocusAliasPickerRow(
                                        title = "Auto (First Pinned / Active)",
                                        email = null,
                                        domain = "",
                                        spineColor = WidgetAmoledSky,
                                        selected = focusedAliasId.isBlank(),
                                        onClick = { focusedAliasId = "" },
                                    )
                                    widgetState.rows.take(15).forEach { row ->
                                        FocusAliasPickerRow(
                                            title = row.noteLine(privacyMasked),
                                            email = row.email,
                                            domain = row.domain,
                                            spineColor = when {
                                                row.paused -> WidgetAmoledAmber
                                                !row.enabled -> Color(0xFF64748B)
                                                else -> WidgetAmoledEmerald
                                            },
                                            selected = focusedAliasId == row.id,
                                            onClick = { focusedAliasId = row.id },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ConfigurableWidgetKind.QUICK_FORGE -> Unit
                }

                // Privacy & Clipboard toggles (no Light/Glass/Translucent options)
                val showPrivacyOption = kind != ConfigurableWidgetKind.SHIELD_PULSE
                val showSensitiveOption = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                if (showPrivacyOption || showSensitiveOption) {
                    Column(verticalArrangement = Arrangement.spacedBy(NytheTokens.SegmentedGap)) {
                        if (showPrivacyOption) {
                            NytheSegmentedItem(
                                position = if (showSensitiveOption) SegmentedPosition.TOP else SegmentedPosition.SINGLE,
                                onClick = { privacyMasked = !privacyMasked },
                            ) {
                                WidgetSwitchRow(
                                    title = "Privacy Mask",
                                    subtitle = "Masks notes & shows ve••••@mailx.net on home screen (copy still uses full address)",
                                    checked = privacyMasked,
                                    onCheckedChange = { privacyMasked = it },
                                )
                            }
                        }
                        if (showSensitiveOption) {
                            NytheSegmentedItem(
                                position = if (showPrivacyOption) SegmentedPosition.BOTTOM else SegmentedPosition.SINGLE,
                                onClick = { sensitiveClipboard = !sensitiveClipboard },
                            ) {
                                WidgetSwitchRow(
                                    title = "Hide Clipboard Preview",
                                    subtitle = "Marks copied aliases sensitive in Android 13+ clipboard overlay",
                                    checked = sensitiveClipboard,
                                    onCheckedChange = { sensitiveClipboard = it },
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Button(
                    onClick = {
                        onSave(
                            WidgetInstanceConfig(
                                listMode = listMode,
                                tapMode = tapMode,
                                privacyMasked = privacyMasked,
                                sensitiveClipboard = sensitiveClipboard,
                                focusedAliasId = focusedAliasId,
                                statsPeriod90d = statsPeriod90d,
                            ),
                        )
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WidgetAmoledInk,
                        contentColor = WidgetAmoledOnInk,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Save AMOLED Widget",
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AmoledConfigPreviewCard(
    kind: ConfigurableWidgetKind,
    entry: WidgetAliasEntry,
    telemetry: WidgetTelemetrySummary,
    listMode: WidgetListMode,
    tapMode: WidgetTapMode,
    privacyMasked: Boolean,
    statsPeriod90d: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = WidgetAmoledCard,
        border = BorderStroke(1.dp, WidgetAmoledBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            when (kind) {
                ConfigurableWidgetKind.QUICK_FORGE -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(WidgetAmoledEmerald),
                            )
                            Text(
                                text = "LAST FORGED ALIAS",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = WidgetAmoledSub,
                            )
                        }
                        Text(
                            text = telemetry.defaultFormatLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = WidgetAmoledEmerald,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = WidgetAmoledWell,
                        border = BorderStroke(1.dp, WidgetAmoledBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            ColoredEmailText(
                                email = entry.email,
                                maskedEmail = entry.maskedEmail,
                                domain = entry.domain,
                                masked = privacyMasked,
                                modifier = Modifier.weight(1f),
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = WidgetAmoledPill,
                            ) {
                                Text(
                                    text = "Copy",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WidgetAmoledInk,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(topStart = 99.dp, bottomStart = 99.dp, topEnd = 10.dp, bottomEnd = 10.dp),
                            color = WidgetAmoledInk,
                            modifier = Modifier.weight(1.3f),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 7.dp)) {
                                Text("⚡ New + Copy", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WidgetAmoledOnInk)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = WidgetAmoledPill,
                            modifier = Modifier.weight(0.85f),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 7.dp)) {
                                Text("Custom", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WidgetAmoledInk)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 99.dp, bottomEnd = 99.dp),
                            color = WidgetAmoledPill,
                            modifier = Modifier.weight(0.95f),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 7.dp)) {
                                Text("Wildcard", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WidgetAmoledAmber)
                            }
                        }
                    }
                }

                ConfigurableWidgetKind.ALIAS_DECK -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = listMode.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF3F6FC),
                            )
                            Surface(shape = CircleShape, color = WidgetAmoledPill) {
                                Text(
                                    text = "3",
                                    fontSize = 10.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = WidgetAmoledInk,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Surface(shape = CircleShape, color = WidgetAmoledInk) {
                            Text(
                                text = "+ New",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = WidgetAmoledOnInk,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = WidgetAmoledWell,
                        border = BorderStroke(1.dp, WidgetAmoledBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.5.dp)
                                    .height(32.dp)
                                    .clip(CircleShape)
                                    .background(if (entry.paused) WidgetAmoledAmber else WidgetAmoledEmerald),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                val noteText = entry.noteLine(privacyMasked)
                                if (noteText != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = noteText,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFF3F6FC),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = "↗${entry.forwards}",
                                            fontSize = 10.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = WidgetAmoledEmerald,
                                        )
                                    }
                                    ColoredEmailText(
                                        email = entry.email,
                                        maskedEmail = entry.maskedEmail,
                                        domain = entry.domain,
                                        masked = privacyMasked,
                                    )
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        ColoredEmailText(
                                            email = entry.email,
                                            maskedEmail = entry.maskedEmail,
                                            domain = entry.domain,
                                            masked = privacyMasked,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = "↗${entry.forwards}",
                                            fontSize = 10.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = WidgetAmoledEmerald,
                                        )
                                    }
                                }
                            }
                            if (tapMode == WidgetTapMode.DETAIL_AND_COPY) {
                                Surface(shape = RoundedCornerShape(10.dp), color = WidgetAmoledPill) {
                                    Text(
                                        text = "Copy",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = WidgetAmoledInk,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                ConfigurableWidgetKind.SHIELD_PULSE -> {
                    val fwd = if (statsPeriod90d) telemetry.total90dForwards else telemetry.total7dForwards
                    val blk = if (statsPeriod90d) telemetry.total90dBlocks else telemetry.total7dBlocks
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(WidgetAmoledEmerald),
                            )
                            Text(
                                text = "Shield Active",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF3F6FC),
                            )
                        }
                        Surface(shape = CircleShape, color = WidgetAmoledPill) {
                            Text(
                                text = if (statsPeriod90d) "90D" else "7D",
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = WidgetAmoledInk,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = WidgetAmoledWell,
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Forwarded", fontSize = 10.5.sp, color = WidgetAmoledSub)
                                Text(
                                    text = "↗ ${NytheWidgetStore.formatCompactCount(fwd)}",
                                    fontSize = 17.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = WidgetAmoledEmerald,
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = WidgetAmoledWell,
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Blocked", fontSize = 10.5.sp, color = WidgetAmoledSub)
                                Text(
                                    text = "⊘ ${NytheWidgetStore.formatCompactCount(blk)}",
                                    fontSize = 17.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = WidgetAmoledAmber,
                                )
                            }
                        }
                    }
                }

                ConfigurableWidgetKind.SINGLE_ALIAS -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(74.dp)
                                .clip(CircleShape)
                                .background(if (entry.paused) WidgetAmoledAmber else WidgetAmoledEmerald),
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val noteText = entry.noteLine(privacyMasked)
                                    if (noteText != null) {
                                        Text(
                                            text = noteText,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFF3F6FC),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    ColoredEmailText(
                                        email = entry.email,
                                        maskedEmail = entry.maskedEmail,
                                        domain = entry.domain,
                                        masked = privacyMasked,
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = (if (entry.paused) WidgetAmoledAmber else WidgetAmoledEmerald).copy(alpha = 0.16f),
                                ) {
                                    Text(
                                        text = if (entry.paused) "Paused" else "Active",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (entry.paused) WidgetAmoledAmber else WidgetAmoledEmerald,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(topStart = 99.dp, bottomStart = 99.dp, topEnd = 10.dp, bottomEnd = 10.dp),
                                    color = WidgetAmoledInk,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 7.dp)) {
                                        Text("Copy Address", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WidgetAmoledOnInk)
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 99.dp, bottomEnd = 99.dp),
                                    color = WidgetAmoledPill,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 7.dp)) {
                                        Text(
                                            text = if (entry.paused) "Resume" else "Pause 24h",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = WidgetAmoledInk,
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

@Composable
private fun FocusAliasPickerRow(
    title: String?,
    email: String?,
    domain: String,
    spineColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) WidgetAmoledPill else WidgetAmoledWell,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) WidgetAmoledSky.copy(alpha = 0.65f) else WidgetAmoledBorder,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(spineColor),
            )
            Column(modifier = Modifier.weight(1f)) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF3F6FC),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (email != null) {
                    ColoredEmailText(
                        email = email,
                        maskedEmail = email,
                        domain = domain,
                        masked = false,
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = NytheIcons.CheckCircle,
                    contentDescription = "Selected",
                    tint = WidgetAmoledSky,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ColoredEmailText(
    email: String,
    maskedEmail: String,
    domain: String,
    masked: Boolean,
    modifier: Modifier = Modifier,
) {
    val raw = if (masked && maskedEmail.isNotBlank()) maskedEmail else email
    val at = raw.indexOf('@')
    val annotated = remember(raw, domain) {
        buildAnnotatedString {
            if (at > 0 && at < raw.length - 1) {
                val resolved = domain.ifBlank { raw.substring(at + 1) }
                withStyle(SpanStyle(color = Color(0xFFF3F6FC))) {
                    append(raw.substring(0, at))
                }
                withStyle(SpanStyle(color = NytheTokens.domainTint(resolved, darkTheme = true))) {
                    append(raw.substring(at))
                }
            } else {
                withStyle(SpanStyle(color = Color(0xFFF3F6FC))) {
                    append(raw)
                }
            }
        }
    }
    Text(
        text = annotated,
        fontSize = 11.5.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun WidgetSwitchRow(
    title: String,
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
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
