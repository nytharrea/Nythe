@file:OptIn(ExperimentalMaterial3Api::class)

package dev.nythe.app.ui.screens

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens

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

/**
 * Window-inset sides split across [NytheModalBottomSheet]:
 * - Top safe-drawing clearance (status bar + display cutout) is applied statically outside
 *   the sheet's draggable anchors via [Modifier.windowInsetsPadding].
 * - Inner `contentWindowInsets` applies only [WindowInsetsSides.Bottom] (navigation bar + IME).
 *
 * Material 3 1.5's default `BottomSheetDefaults.windowInsets` combines `Top + Bottom` with
 * dynamic `SheetWindowInsets(sheetState)`, which changes the sheet's measured height as its
 * vertical offset moves through the status bar region. When dragging downward from inside a
 * `verticalScroll` container (`nestedScroll` -> `dispatchRawDelta`, which does not lock
 * `AnchoredDraggableState.dragMutex`), that height change recalculates anchors mid-drag and
 * triggers `updateAnchors` -> `trySnapTo(Expanded)` on every frame, causing visible vertical
 * jitter on near-full-height sheets such as `AboutNytheSheet`.
 */
internal val NYTHE_MODAL_SHEET_TOP_INSET_SIDES: WindowInsetsSides = WindowInsetsSides.Top
internal val NYTHE_MODAL_SHEET_CONTENT_INSET_SIDES: WindowInsetsSides = WindowInsetsSides.Bottom

@Composable
internal fun rememberNytheModalSheetState(): SheetState = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = NYTHE_MODAL_SHEET_ENABLED_VALUES,
)

@Composable
internal fun NytheModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberNytheModalSheetState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier.windowInsetsPadding(
            WindowInsets.safeDrawing.only(NYTHE_MODAL_SHEET_TOP_INSET_SIDES),
        ),
        sheetState = sheetState,
        shape = RoundedCornerShape(
            topStart = NytheTokens.SheetRadius,
            topEnd = NytheTokens.SheetRadius,
        ),
        containerColor = semanticColors.atelier.sheetBg,
        contentWindowInsets = {
            WindowInsets.safeDrawing.only(NYTHE_MODAL_SHEET_CONTENT_INSET_SIDES)
        },
        content = content,
    )
}
