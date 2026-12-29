package dev.nythe.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nythe.app.ui.components.NytheButtonGroupOption
import dev.nythe.app.ui.components.NytheConnectedButtonGroup
import dev.nythe.app.ui.components.NytheConnectedDialogFooter
import dev.nythe.app.ui.components.NytheSheetHeader
import dev.nythe.app.ui.components.nytheAtelierSurface
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.ffi.FfiAppSnapshot
import dev.nythe.ffi.FfiCommand
import java.time.LocalDate

private const val MAX_CSV_IMPORT_BYTES = 10 * 1024 * 1024

private enum class CsvTransferTab {
    EXPORT,
    IMPORT,
}

/**
 * Approved Concept A (`2-Tab Transfer Sheet` — Section 16):
 * - Pure AMOLED modal bottom sheet with Boxvi `Export CSV | Import CSV` switcher.
 * - Export: plain-English `Export Aliases (CSV)`, total alias count badge, plaintext &
 *   custom-domain re-import warnings, 2-line preview + Boxvi `[ Save .csv File | Copy CSV ]`.
 * - Import: upfront Mailx server limits strip (`Custom domains only`, `Max 500 rows`,
 *   `5 uploads / 24h`, `Verified recipients only`), 0-custom-domains guard with 1-tap jump
 *   to Mail Hub, and clean post-import server skip report.
 * - Strictly NO local CSV Pre-Flight Validator and NO Sample CSV generator.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CsvTransferSheet(
    state: FfiAppSnapshot,
    onCommand: (FfiCommand) -> Unit,
    onShowMessage: (String) -> Unit,
    onJumpToDomains: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val sheetState = rememberNytheModalSheetState()
    val context = LocalContext.current
    val semanticColors = LocalNytheSemanticColors.current
    var activeTab by remember { mutableStateOf(CsvTransferTab.EXPORT) }
    var autoLaunchedForCsv by remember { mutableStateOf<String?>(null) }

    val hasVerifiedCustomDomain = remember(state.domains, state.defaults.customDomains) {
        state.domains.any { it.enabled && it.ownerVerified } ||
            state.defaults.customDomains.any { it.enabled }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri: Uri? ->
        val csv = state.lastExportedCsv
        if (uri != null && csv != null) {
            try {
                val out = context.contentResolver.openOutputStream(uri)
                    ?: error("Unable to open destination file")
                out.use { stream ->
                    stream.write(csv.toByteArray(Charsets.UTF_8))
                }
                onCommand(FfiCommand.ClearExportedCsv)
                onShowMessage("CSV export saved")
            } catch (err: Throwable) {
                onShowMessage(err.message ?: "Failed to write CSV file")
            }
        }
    }

    val openCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val input = context.contentResolver.openInputStream(uri)
                    ?: error("Unable to read selected CSV file")
                val bytes = input.use { stream ->
                    val b = stream.readBytes()
                    require(b.isNotEmpty()) { "Selected CSV file is empty" }
                    require(b.size <= MAX_CSV_IMPORT_BYTES) { "CSV file exceeds the 10 MB limit" }
                    b
                }
                onCommand(FfiCommand.ImportAliasesCsv(csvBytes = bytes))
            } catch (err: Throwable) {
                onShowMessage(err.message ?: "Failed to read CSV file")
            }
        }
    }

    // Open Android Save File picker once an export completes
    LaunchedEffect(state.lastExportedCsv) {
        val csv = state.lastExportedCsv
        if (csv != null && autoLaunchedForCsv != csv) {
            autoLaunchedForCsv = csv
            val filename = "nythe-aliases-${LocalDate.now()}.csv"
            try {
                saveCsvLauncher.launch(filename)
            } catch (_: Throwable) {
                onShowMessage("No file manager available to save CSV")
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (state.lastExportedCsv != null) {
                onCommand(FfiCommand.ClearExportedCsv)
            }
            onDismiss()
        },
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            NytheSheetHeader(
                icon = NytheIcons.ImportExport,
                title = "Import & Export (CSV)",
                subtitle = "Transfer aliases using Mailx CSV format",
            )

            NytheConnectedButtonGroup(
                options = listOf(
                    NytheButtonGroupOption(CsvTransferTab.EXPORT, "Export CSV"),
                    NytheButtonGroupOption(CsvTransferTab.IMPORT, "Import CSV"),
                ),
                selected = activeTab,
                onSelect = { activeTab = it },
                height = 40.dp,
            )

            if (activeTab == CsvTransferTab.EXPORT) {
                // Export Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .nytheAtelierSurface(
                            tokens = semanticColors.atelier,
                            topRadius = 22.dp,
                        )
                        .padding(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Export Aliases",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Surface(
                                shape = CircleShape,
                                color = semanticColors.segBg,
                            ) {
                                Text(
                                    text = "${state.totalAliases} aliases",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = semanticColors.segFg,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                )
                            }
                        }

                        Text(
                            text = "Downloads a full CSV snapshot of every alias in your Mailx account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Surface(
                            onClick = {
                                autoLaunchedForCsv = null
                                onCommand(FfiCommand.ExportAliasesCsv)
                            },
                            enabled = !state.isBusy,
                            shape = CircleShape,
                            color = semanticColors.segActiveBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            ) {
                                if (state.isBusy) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(17.dp),
                                        color = semanticColors.segActiveFg,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Exporting…",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = semanticColors.segActiveFg,
                                    )
                                } else {
                                    Icon(
                                        imageVector = NytheIcons.Download,
                                        contentDescription = null,
                                        tint = semanticColors.segActiveFg,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Export Aliases (CSV)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = semanticColors.segActiveFg,
                                    )
                                }
                            }
                        }

                        state.lastExportedCsv?.let { readyCsv ->
                            val nonEmptyLines = remember(readyCsv) {
                                readyCsv.lines().filter { it.isNotBlank() }
                            }
                            val rowCount = (nonEmptyLines.size - 1).coerceAtLeast(0)
                            val previewSnippet = remember(nonEmptyLines) {
                                nonEmptyLines.take(2).joinToString("\n")
                            }

                            HorizontalDivider(color = semanticColors.hairlineBorder)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = NytheIcons.CheckCircle,
                                        contentDescription = null,
                                        tint = semanticColors.success,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Ready · $rowCount ${if (rowCount == 1) "alias" else "aliases"}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = semanticColors.success,
                                    )
                                }
                                if (previewSnippet.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = semanticColors.atelier.cardWell,
                                        border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = previewSnippet,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(10.dp),
                                        )
                                    }
                                }
                                NytheConnectedDialogFooter(
                                    cancelLabel = "Copy CSV",
                                    confirmLabel = "Save .csv File",
                                    onCancel = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("Nythe Aliases CSV", readyCsv))
                                        onShowMessage("CSV copied to clipboard")
                                    },
                                    onConfirm = {
                                        try {
                                            saveCsvLauncher.launch("nythe-aliases-${LocalDate.now()}.csv")
                                        } catch (_: Throwable) {
                                            onShowMessage("No file manager available to save CSV")
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                // Required Export Warnings (Plaintext security + Custom-domain re-import note)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .nytheAtelierSurface(
                            tokens = semanticColors.atelier,
                            topRadius = 20.dp,
                            borderColor = semanticColors.warning.copy(alpha = 0.32f),
                            tintOverlay = semanticColors.warning.copy(alpha = 0.05f),
                        )
                        .padding(14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CsvWarningLine(
                            icon = NytheIcons.WarningAmber,
                            tint = semanticColors.warning,
                            title = "Unencrypted plaintext file",
                            detail = "Your exported .csv is not encrypted. Store it securely and delete it from Downloads when done.",
                        )
                        HorizontalDivider(color = semanticColors.hairlineBorder)
                        CsvWarningLine(
                            icon = NytheIcons.Info,
                            tint = MaterialTheme.colorScheme.primary,
                            title = "Built-in vs. custom domains",
                            detail = "Export includes all aliases (built-in + custom). Mailx CSV Import only accepts verified custom-domain aliases.",
                        )
                    }
                }
            } else {
                // Tab 2: Import CSV — Upfront Mailx Limits & Warnings
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .nytheAtelierSurface(
                            tokens = semanticColors.atelier,
                            topRadius = 22.dp,
                        )
                        .padding(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Mailx Server Import Rules",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            CsvLimitPill("Custom domains only", semanticColors.warning)
                            CsvLimitPill("Max 500 rows", MaterialTheme.colorScheme.primary)
                            CsvLimitPill("5 uploads / 24h", MaterialTheme.colorScheme.primary)
                            CsvLimitPill("Verified recipients only", semanticColors.success)
                        }
                        Text(
                            text = "Requires an active Mailx subscription and 4 columns with header row: alias,description,enabled,recipients.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // 0 Custom Domains Guard (prevents wasted 5/24h quota)
                if (!hasVerifiedCustomDomain) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nytheAtelierSurface(
                                tokens = semanticColors.atelier,
                                topRadius = 20.dp,
                                borderColor = semanticColors.warning.copy(alpha = 0.42f),
                                tintOverlay = semanticColors.warning.copy(alpha = 0.06f),
                            )
                            .padding(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CsvWarningLine(
                                icon = NytheIcons.WarningAmber,
                                tint = semanticColors.warning,
                                title = "No verified custom domain found",
                                detail = "Mailx rejects built-in domains during CSV import. Verify a custom domain first so you don't spend your 5/24h upload quota.",
                            )
                            Surface(
                                onClick = {
                                    onDismiss()
                                    onJumpToDomains()
                                },
                                shape = CircleShape,
                                color = semanticColors.warning.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, semanticColors.warning.copy(alpha = 0.34f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = "Add Custom Domain in Mail Hub",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = semanticColors.warning,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = NytheIcons.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = semanticColors.warning,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Choose CSV File & Import CTA
                Surface(
                    onClick = {
                        try {
                            openCsvLauncher.launch(
                                arrayOf(
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "application/csv",
                                    "text/plain",
                                ),
                            )
                        } catch (_: Throwable) {
                            onShowMessage("No file picker available to open CSV")
                        }
                    },
                    enabled = !state.isBusy,
                    shape = CircleShape,
                    color = if (hasVerifiedCustomDomain) semanticColors.segActiveBg else semanticColors.segBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        val fg = if (hasVerifiedCustomDomain) semanticColors.segActiveFg else semanticColors.segFg
                        if (state.isBusy) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(17.dp),
                                color = fg,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Uploading…",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = fg,
                            )
                        } else {
                            Icon(
                                imageVector = NytheIcons.UploadFile,
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Choose .csv File & Import",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = fg,
                            )
                        }
                    }
                }

                // Post-Import Report (server validation & skipped rows)
                state.lastImportResult?.let { result ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nytheAtelierSurface(
                                tokens = semanticColors.atelier,
                                topRadius = 20.dp,
                                borderColor = if (result.skipped.isEmpty()) {
                                    semanticColors.success.copy(alpha = 0.34f)
                                } else {
                                    semanticColors.warning.copy(alpha = 0.36f)
                                },
                            )
                            .padding(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = if (result.skipped.isEmpty()) NytheIcons.CheckCircle else NytheIcons.WarningAmber,
                                        contentDescription = null,
                                        tint = if (result.skipped.isEmpty()) semanticColors.success else semanticColors.warning,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Imported ${result.count} ${if (result.count == 1u) "alias" else "aliases"}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Surface(
                                    onClick = { onCommand(FfiCommand.ClearImportResult) },
                                    shape = CircleShape,
                                    color = semanticColors.segBg,
                                ) {
                                    Text(
                                        text = "Clear",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = semanticColors.segFg,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            if (result.message.isNotBlank()) {
                                Text(
                                    text = result.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (result.skipped.isNotEmpty()) {
                                Surface(
                                    shape = CircleShape,
                                    color = semanticColors.warning.copy(alpha = 0.14f),
                                ) {
                                    Text(
                                        text = "${result.skipped.size} skipped ${if (result.skipped.size == 1) "row" else "rows"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = semanticColors.warning,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                    )
                                }
                                for (skip in result.skipped.take(25)) {
                                    Text(
                                        text = "Row ${skip.row} · ${skip.alias.ifBlank { "—" }} — ${skip.reason}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (result.skipped.size > 25) {
                                    Text(
                                        text = "… and ${result.skipped.size - 25} more skipped rows",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
private fun CsvWarningLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    title: String,
    detail: String,
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(17.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CsvLimitPill(
    label: String,
    tint: Color,
) {
    Surface(
        shape = CircleShape,
        color = tint.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.25f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            fontWeight = FontWeight.SemiBold,
            color = tint,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}
