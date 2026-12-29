@file:OptIn(ExperimentalMaterial3Api::class)

package dev.nythe.app.ui.screens

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable

/**
 * Valid enabled states for skip-partially-expanded modal bottom sheets on Material 3 1.5+.
 *
 * Material 3's `SheetState` requires both `SheetValue.Expanded` and the `initialValue`
 * (`SheetValue.Hidden`) to be present in `enabledValues`.
 */
internal val NYTHE_MODAL_SHEET_ENABLED_VALUES: Set<SheetValue> = setOf(
    SheetValue.Hidden,
    SheetValue.Expanded,
)

@Composable
internal fun rememberNytheModalSheetState(): SheetState = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = NYTHE_MODAL_SHEET_ENABLED_VALUES,
)
