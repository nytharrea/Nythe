package dev.nythe.app

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import dev.nythe.app.ui.screens.NYTHE_MODAL_SHEET_CONTENT_INSET_SIDES
import dev.nythe.app.ui.screens.NYTHE_MODAL_SHEET_ENABLED_VALUES
import dev.nythe.app.ui.screens.NYTHE_MODAL_SHEET_TOP_INSET_SIDES
import dev.nythe.app.ui.screens.announcementFingerprint
import dev.nythe.app.ui.screens.parseChangelogHighlights
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM regression tests guarding Material 3 1.5 bottom sheet preconditions,
 * persistent Mailx announcement dismissal fingerprinting, and update changelog parsing.
 */
class NytheUiRegressionTest {

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun modalSheetEnabledValuesConstructSheetStateWithoutCrashing() {
        val state = SheetState(
            enabledValues = NYTHE_MODAL_SHEET_ENABLED_VALUES,
            positionalThreshold = { 56f },
            velocityThreshold = { 125f },
            initialValue = SheetValue.Hidden,
            confirmValueChange = { true },
        )
        assertEquals(SheetValue.Hidden, state.currentValue)
        assertTrue(SheetValue.Hidden in NYTHE_MODAL_SHEET_ENABLED_VALUES)
        assertTrue(SheetValue.Expanded in NYTHE_MODAL_SHEET_ENABLED_VALUES)
        assertTrue(SheetValue.PartiallyExpanded !in NYTHE_MODAL_SHEET_ENABLED_VALUES)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test(expected = IllegalArgumentException::class)
    fun partialExpandedOnlySetStillFailsMaterial3Precondition() {
        SheetState(
            enabledValues = setOf(SheetValue.PartiallyExpanded),
            positionalThreshold = { 56f },
            velocityThreshold = { 125f },
            initialValue = SheetValue.Hidden,
            confirmValueChange = { true },
        )
    }

    @Test
    fun announcementFingerprintIsStableAndDetectsNewNotices() {
        val a = announcementFingerprint("  New in Mailx  ", "Body text v1\n")
        val aSame = announcementFingerprint("New in Mailx", "Body text v1")
        val bNew = announcementFingerprint("New in Mailx 2026-12", "Body text v2")

        assertEquals(a, aSame)
        assertNotEquals(a, bNew)
    }

    @Test
    fun parseChangelogHighlightsStripsGithubReleaseMarkdownAndHtmlFooter() {
        val rawGithubRelease = """
            ## 🚀 Nythe v1.0.1

            🗓️ _2026-12-29_

            ### ✨ Highlights
            - Stability and reliability improvements for **v1.0.1**.
            - **Aliases:** Fixed `copy` action and [Mailx](https://mailx.net) sync &amp; status.

            ---

            ### 📱 Download Guide

            | APK File | Recommended For |
            |---|---|
            | **`app-arm64-v8a-release.apk`** | Modern 64-bit Android phones |

            > 💡 **Tip:** Use Obtainium

            <details>
            <summary><strong>Verify Signature</strong></summary>
            ```text
            E9:FA:A2
            ```
            </details>
        """.trimIndent()

        val bullets = parseChangelogHighlights(rawGithubRelease)
        assertEquals(
            listOf(
                "Stability and reliability improvements for v1.0.1.",
                "Aliases: Fixed copy action and Mailx sync & status.",
            ),
            bullets,
        )
    }

    @Test
    fun parseChangelogHighlightsKeepsPlainTextUpdateJsonBullets() {
        val plain = "• Aliases: One-tap alias creation\n• Security: Added App Lock\n"
        assertEquals(
            listOf(
                "Aliases: One-tap alias creation",
                "Security: Added App Lock",
            ),
            parseChangelogHighlights(plain),
        )
    }

    @Test
    fun modalSheetInsetsExcludeTopFromContentWindowInsets() {
        val density = Density(1f)
        val raw = WindowInsets(left = 12, top = 96, right = 12, bottom = 48)

        val outerTop = raw.only(NYTHE_MODAL_SHEET_TOP_INSET_SIDES)
        assertEquals(96, outerTop.getTop(density))
        assertEquals(0, outerTop.getBottom(density))
        assertEquals(0, outerTop.getLeft(density, LayoutDirection.Ltr))
        assertEquals(0, outerTop.getRight(density, LayoutDirection.Ltr))

        val innerContent = raw.only(NYTHE_MODAL_SHEET_CONTENT_INSET_SIDES)
        assertEquals(0, innerContent.getTop(density))
        assertEquals(48, innerContent.getBottom(density))
        assertEquals(0, innerContent.getLeft(density, LayoutDirection.Ltr))
        assertEquals(0, innerContent.getRight(density, LayoutDirection.Ltr))
    }
}
