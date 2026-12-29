# Nythe — Native Android Design Guide (`docs/DESIGN.md`)

> **Pure Rust + Kotlin/Gradle Policy:** Zero Node.js, zero npm, zero CSS-to-Android token generators, and zero third-party web UI packages. This file is the single human- and agent-readable visual reference for **Nythe (`dev.nythe.app`)** written directly in **native Jetpack Compose units (`dp`, `sp`, `Color(0xFF...)`)**.
>
> All color, typography, radius, and spacing constants live directly in **`NytheTokens.kt`**, and every foreground/background contrast pair (`>= 4.5:1` WCAG AA) is enforced automatically in CI by a ~30-line pure Kotlin JUnit test (**`NytheContrastTest.kt`**) running on the real Compose `Color` constants.

---

## 1. Overview & Architecture Boundary

- **Application Core & Skeleton (~85–90%+):** 100% Rust (`1.100.1`), exposed via Mozilla UniFFI `0.33.0` (`uniffi-bindgen-kotlin-jni` Sprint 0 spike / `net.java.dev.jna:jna:5.19.1@aar` fallback — zero hand-written JNI).
- **UI & Platform Adapter (~10–15%):** Thin **Kotlin (`2.5.0`) + Jetpack Compose (`1.13.1`) + Material 3 Expressive (`1.5.0`)** layer that renders immutable Rust state snapshots using `NytheTokens.kt`.
- **License:** GNU `GPL-3.0-or-later`.
- **End-User UI Language:** **English only**.

---

## 2. Color Palettes (`NytheTokens.kt`)

Nythe ships **3 distinct built-in palettes** (each in **Pure AMOLED Dark `#000000`** and **Light** modes) plus **Android 12+ Material You Dynamic Color**.

### 2.1. Palette 1 — Nythe AMOLED (Default)

| Token | Dark (AMOLED) | Light | Role |
|---|---|---|---|
| `bg` | `#000000` | `#F4F7FC` | Main canvas background |
| `surf1` | `#0E1219` | `#FFFFFF` | Cards, sheets, floating nav bar |
| `surf2` | `#161C27` | `#E8EFF8` | Secondary chips, nested panels, inputs |
| `surf3` | `#1F2838` | `#DAE5F4` | Pressed / elevated inner elements |
| `text1` | `#ECF1FA` | `#101A28` | Primary readable text |
| `text2` | `#8E9BB2` | `#4E5D73` | Secondary subtitles & metadata |
| `primary` | `#78BCFF` | `#1565C0` | Primary accent & active indicators |
| `onPrimary` | `#002E57` | `#FFFFFF` | Text/icons on primary fill |
| `primaryCont` | `#0B3C6D` | `#D8EAFF` | Tonal buttons, active pills, FAB container |
| `onPrimaryCont` | `#D8EAFF` | `#0A3F7A` | Expressive tone-30 text/icons on primary container (`8.55:1` Light) |
| `secCont` | `#1A2638` | `#E0ECFA` | Secondary tonal pill (`Send`, subtle chips) |
| `onSecCont` | `#D2E4FF` | `#1E3F6B` | Expressive tone-30 text/icons on secondary container (`8.87:1` Light) |
| `snackBg` | `#ECF1FA` | `#122226` | Single M3 snackbar background |
| `snackFg` | `#0B1018` | `#F2FAFA` | Snackbar message text |
| `snackAccent` | `#0B3C6D` | `#78BCFF` | Snackbar action (`Undo`) & status icon |

### 2.2. Palette 2 — Turkish Turquoise

| Token | Dark (AMOLED) | Light |
|---|---|---|
| `bg` | `#000000` | `#F3F8F8` |
| `surf1` / `surf2` / `surf3` | `#0B1214` / `#121E21` / `#1A2B2F` | `#FFFFFF` / `#E6F1F1` / `#D7E7E8` |
| `text1` / `text2` | `#EDF6F7` / `#8CA3AA` | `#0D1D20` / `#496066` |
| `primary` / `onPrimary` | `#1CD4D4` / `#002B2D` | `#006F73` / `#FFFFFF` |
| `primaryCont` / `onPrimaryCont` | `#0A393E` / `#C5F2F3` | `#C5F2F3` / `#004F53` |
| `secCont` / `onSecCont` | `#12292D` / `#CBEBED` | `#DBF0F0` / `#154D51` |

### 2.3. Palette 3 — Crimson Midnight

| Token | Dark (AMOLED) | Light |
|---|---|---|
| `bg` | `#000000` | `#FCF5F6` |
| `surf1` / `surf2` / `surf3` | `#140D0F` / `#1F1418` / `#2D1D22` | `#FFFFFF` / `#F6E7E9` / `#EDD6DA` |
| `text1` / `text2` | `#FBF0F2` / `#B6959C` | `#241014` / `#66484E` |
| `primary` / `onPrimary` | `#FF6B7A` / `#42030A` | `#B71C1C` / `#FFFFFF` |
| `primaryCont` / `onPrimaryCont` | `#4D1119` / `#FFD9DD` | `#FDE4E6` / `#7A121C` |
| `secCont` / `onSecCont` | `#2C181C` / `#F6D6DA` | `#F7E1E4` / `#6B202A` |

### 2.4. Material You Dynamic Color (Android 12+ / API 31+) & `expressiveLightColorScheme()`

- Computed at runtime via `dynamicDarkColorScheme(context)` and `dynamicLightColorScheme(context)` inside `MaterialExpressiveTheme`.
- In Dark AMOLED mode, override `background` to `#000000` while preserving dynamic tonal containers.
- Built-in Light palettes follow M3 Expressive `expressiveLightColorScheme()` tone-30 chromatic `on*Container` roles (every pair verified `>= 7.7:1` AAA in `NytheContrastTest.kt`).
- Always keep semantic **`shieldBlocked`** (`#F59E0B` / `#B45309`) and **`destructive`** (`#FF4D58` / `#C90814`) distinct from the wallpaper accent.

### 2.5. Semantic Colors & Built-In Domain Tints

| Semantic Role | Dark (Text / Container) | Light (Text / Container) | Rule |
|---|---|---|---|
| **Shield Blocked** | `#F59E0B` on `#291B04` | `#B45309` on `#FEF3C7` | **Protection win, NOT an error** — spam counts, donut arcs, blocklist pills |
| **Destructive / Error** | `#FF4D58` on `#2B0407` *(filled `#E30A17` + `#FFFFFF`)* | `#C90814` on `#FDE6E8` | Strictly for Delete, Trash, Forget, Delete Account, failed logs, TLS/auth errors |
| **Replied / Verified** | `#34D399` on `#0A371E` | `#0F6B36` on `#D8F5E5` | Verified DNS/recipients, replies (`#0F6B36` passes WCAG AA `>= 4.5:1`) |
| **Sent** | `#818CF8` on `#171B3A` | `#4F46E5` on `#EEF2FF` | Reverse-alias outbound sends |
| **Warning / Paused** | `#FBBF24` on `#3A2504` | `#92400E` on `#FEF3C7` | Paused aliases, unverified warnings, rate limits |

**Calm Fixed Domain Tints** *(domains fetched dynamically from `GET /v1/defaults` `domains[]`)*:
- `mailx.net`: `#7AA6D4` (Dark) / `#2A5E91` (Light)
- `zeropost.net`: `#6DB6B0` (Dark) / `#1B6B65` (Light)
- `mailshift.net`: `#72BEA0` (Dark) / `#1D6E52` (Light)
- `layermail.net`: `#9AA6E6` (Dark) / `#4954A3` (Light)
- `ambox.net`: `#CFAF78` (Dark) / `#87601E` (Light)
- `spotsend.com`: `#6FB4C8` (Dark) / `#1A667A` (Light)

### 2.6. Pure Kotlin WCAG AA Enforcement (`NytheContrastTest.kt`)

Instead of an external Node.js linter, CI runs a ~30-line pure Kotlin JUnit test (`NytheContrastTest.kt`) directly against `NytheTokens.kt` using standard sRGB relative luminance:
- Asserts **`contrastRatio(fg, bg) >= 4.5`** across every foreground/background pair in all 3 built-in palettes (Dark + Light, including expressive tone-30 container pairs), semantic badges, filled buttons, snackbars, and domain tints on `surf1`.
- Runs in milliseconds inside `./gradlew testDebugUnitTest` with zero Node/npm dependencies.

---

## 3. Typography (`sp`) — M3 Expressive `1.5.0` Scale

- Configure `Typography(defaultFontFamily = RobotoFlex)` once at theme root (M3 `1.5.0` stable API) so brand sans propagates cleanly without boilerplate; keep `JetBrains Mono` (`fontFeatureSettings = "tnum"`) strictly for alias addresses and KPI counters.
- Apply M3E **`*Emphasized`** styles selectively (`headlineMediumEmphasized`, `displaySmallEmphasized`, `titleLargeEmphasized`) on top-level screen titles, `Stats` hero KPI counters, and `Alias Detail` hero local-part — never on dense metadata rows.

| Token / M3E Style | Font Family | Size | Weight | Line Height | Notes |
|---|---|---|---|---|---|
| `headlineLg` (`headlineMediumEmphasized`) | `Roboto Flex` | `20–22.sp` | `750` | `25.sp` | Top-level screen titles (`-0.025em` tracking) |
| `kpiHero` (`displaySmallEmphasized`) | `JetBrains Mono` | `26.sp` | `750` | `28.sp` | `Stats` hero total with `tnum` (zero digit jitter) |
| `titleMd` | `Roboto Flex` | `16.sp` | `600` | `22.sp` | Sheet titles, section headers |
| `bodyMd` | `Roboto Flex` | `14.sp` | `400` | `20.sp` | Primary descriptions & body copy |
| `bodySm` | `Roboto Flex` | `12.sp` | `400` | `17.sp` | **Strict `12.sp` readable floor** |
| `labelMd` | `Roboto Flex` | `12.sp` | `600` | `15.sp` | Chips, pills, nav captions (`>= 12.sp`) |
| `monoAlias` | `JetBrains Mono` | `14.sp` | `600` | `19.sp` | Local part (`text1`) + `@domain` (domain tint) |
| `monoCounter` | `JetBrains Mono` | `12.sp` | `700` | `14.sp` | `fontFeatureSettings = "tnum"` |

- **200% Font Scale Resilience (Android 14–17):** Avoid hard-coded text widths; allow wrapping or graceful truncation without clipping at `2.0x` system font scale.

---

## 4. Spacing, Shapes & Adaptive Layout (`dp`)

- **Spacing Scale:** `xxs = 4.dp`, `xs = 8.dp`, `sm = 12.dp`, `md = 16.dp`, `lg = 24.dp`, `xl = 32.dp`.
- **Minimum Touch Targets:** `48.dp × 48.dp` on every interactive icon button, chip, switch, and list row (`minimumInteractiveComponentSize()`).
- **Shapes (`RoundedCornerShape`):**
  - Small chips / checked `FilterChip` morph: `10.dp` (`sm`) · Inputs / inner segmented corners: `6.dp–12.dp`
  - `SegmentedListItem` groups: `24.dp` outer corners, `6.dp` inner seams (`3.dp` vertical gap), morphing smoothly toward `16.dp` on press
  - Alias / Mail / Rule cards: `24.dp` (`lg`)
  - Modal bottom sheets & floating capsule bar (`64.dp` height): `28.dp` (`xl`)
  - Action pills, `SplitButton` outer edges (`4.dp` split seam), `HorizontalFloatingToolbar`, status badges, Extended FAB: Full pill (`CircleShape`)
- **Adaptive 4-Tab Navigation (`ShortNavigationBar` + `WideNavigationRail` — Stable `1.5.0`):**
  - **Phones:** 4-tab compact `ShortNavigationBar` styled as a floating capsule (`Aliases` [default + top live Stats summary card], `Mail` [`Recipients` / `Domains` / `Blocklist`], `Rules`, `Settings`).
  - **Tablets / Foldables (`v1.x`):** Automatically adapts via a single navigation model to `WideNavigationRail` (`rememberWideNavigationRailState()`).
- **Card Density & Proportional Actions:**
  - `Spacious` (`10.dp` gap, default): Row 1 full-width email + status/pin; Row 2 full-width note/pause timer; Row 3 left traffic badges (`↗` / `🛡`) + right compact content-hugging `Send` / `Copy` pills (fixed `Copy` width so `✓ Copied` causes `0.dp` shift).
  - `Compact` (`4.dp` gap, trailing copy button) selectable in `Sort & View`.
  - Recipient, Domain, and Rule cards use compact single-row action pills so titles and subtitles fit cleanly at `360.dp` width without unnecessary ellipsis.
- **4 Adaptive Icons (`activity-alias`):** `Classic Nythe`, `Turkish Turquoise`, `AMOLED Stealth`, `Light Minimal` — each with `foreground`, `background`, and Android 13–17 `<monochrome>` layers.
- **Depth & Edge-to-Edge:** Communicate depth via AMOLED tonal steps (`#000000` → `surf1` → `surf2` → `surf3`) + `1.dp` hairline borders. Keep pure AMOLED `#000000` sharp — never apply heavy full-screen blur; use `enableEdgeToEdge()` and `WindowInsets` (`statusBars`, `navigationBars`, `ime`) across Android 8.0–17.

---

## 5. Material 3 Expressive `1.5.0` Components, Motion & Accessibility

### 5.1. Adopted M3 Expressive `1.5.0` & Compose `1.13` Components
- **`SegmentedListItem`** *(Stable)*: Grouped rows in `Settings`, `Alias Detail` (`Details`, `Delivery`, `Contacts & Events`), `Mail` (`Recipients` / `Domains` / `Blocklist`), and `Offline Cache` — native outer/inner corner segmenting and press morphing.
- **`SplitButton`** *(Stable)*:
  - **Alias Detail `Pause`:** Primary tap = instant `Pause 1h` (or `Resume` / `Enable`); trailing chevron opens an anchored `SelectableDropdownMenuItem` menu (`1h` / `4h` / `24h` / `7d` / `Custom…`) with rotating chevron — zero nested sheets.
  - **Reverse-Alias Send Sheet `Copy`:** Primary tap = 1-tap `Copy Address` (`✓ Copied` morph); trailing chevron reveals `Copy with From-Name` vs `Copy bare address`.
- **`ButtonGroup` + Shape-Morphing `ToggleButton` / `FilterChip`** *(Stable)*: Elastic width compression (`Modifier.animateWidth`) and checked shape morphing (`pill ↔ rounded-square`) on `Mail` (`Recipients · Domains · Blocklist`), `Alias Detail` (`Contacts · Events`), `Stats` (`7D · 90D` & leaderboard), `Sign-In` mode tabs, and all `FilterChip` rows (`Rules`, `Stats` series, `Recipients`, search tags).
- **`HorizontalFloatingToolbar`** *(Stable)*: Replaces any inline top bar during `Aliases` / `Trash` **Bulk Select** mode — smoothly swaps with the bottom navigation capsule to show floating `Enable` / `Disable` / `Pin` / `Trash` (or `Restore` / custom-domain-only `Forget`) + `⋯` overflow menu (`Unpin Selected`, `Exit Selection`).
- **`FloatingActionButtonMenu`** *(Stable)*: Official M3E `+ New Alias` menu (`ToggleFloatingActionButton` + `Scrim` + `Quick Random` / `Custom Alias` / `Wildcard Alias` with TalkBack & `Escape` handling).
- **`LoadingIndicator` / `PullToRefreshDefaults.LoadingIndicator`** *(`@ExperimentalMaterial3ExpressiveApi` in `1.5.0`)*: Official 35-shape (`MaterialShapes`) morphing indicator for `PullToRefreshBox` & sync states — gated by `NytheMotion` Reduced Motion to fall back to a static squircle.
- **Under-the-Hood `M3 1.5.0` + `Compose 1.13` Standards:**
  - Use **`TextFieldState`** + **`SecureTextField`** (`TextObfuscationMode.System`) on all inputs (legacy `value/onValueChange` overloads are deprecated).
  - Read springs via **`MaterialTheme.motionScheme`** (replaces deprecated `LocalMotionScheme`).
  - Use **`SelectableDropdownMenuItem` / `CheckableDropdownMenuItem`** for Sort, Pause duration, and Rule condition menus.
  - Use **`Text(color = ColorProducer)`** for zero-recomposition draw-phase color morphs (`✓ Copied`, live status badges).
  - Enable **`material3-ripple` Inset Focus Rings** for keyboard / D-pad / TalkBack navigation, **`ModalBottomSheet` deterministic anchors** (`rememberBottomSheetState`) with drag-down dismiss, and **draggable `Switch`**.

### 5.2. Motion Choreography (`NytheMotion`), Snackbar & TalkBack
- **Two-Tier Spring Calibration (`MaterialTheme.motionScheme`):**
  - **Spatial containers** (`SharedTransitionLayout`, `ModalBottomSheet`, `FloatingActionButtonMenu`, `HorizontalFloatingToolbar`, `PullToRefreshBox`) use **`MotionScheme.expressive()`** spatial springs.
  - **Frequent reflex actions** (`Copy`, `Switch`, `FilterChip`, `ButtonGroup`, `SplitButton` chevron) use **crisp effect springs** (`damping = 0.85–1.0`) so rapid daily usage feels snappy, never rubbery or sluggish.
- **Lists & Reorder:** `Modifier.animateItem()` on all dynamic `LazyColumn` lists (`Aliases`, `Mail`, `Rules`, `Trash`); `sh.calvin.reorderable:3.1.0` (Apache-2.0) + `↑`/`↓` buttons for `Rules` priority (`v1.x`).
- **Native Predictive Back & Single-Layer Sheets:** Let Android's native `Navigation 3` + `PredictiveBackHandler` handle back scaling; never apply iOS-style background scaling behind bottom sheets and never stack nested modal bottom sheets (swap sheet content in-place smoothly instead).
- **`NytheMotion` Reduced Motion Scope:** Compose honors `ANIMATOR_DURATION_SCALE`; `NytheMotion` additionally gates **(1)** infinite shape morph loops & spinners (`LoadingIndicator`, snackbar loading spinner → calm static indicator), **(2)** Stats `7D ↔ 90D` rolling digit ticker (→ instant snap), **(3)** launch splash (calm static fade instead of chevron/slash slide), and **(4)** optional `NytheHaptics` coordination.
- **Alias Detail `Contacts & Events` Module:** Below the 4-counter Activity Overview, render an M3E `ButtonGroup` (`Contacts` · `Events`) with smooth crossfade content swap. `Contacts` lists `XChaCha20-Poly1305` on-device reverse-alias targets (tapping opens single-layer Reverse-Alias sheet with `SplitButton` Copy). `Events` lists live `GET /v1/logs` entries matched to the alias (tapping opens Event Detail sheet with 1-tap `Block Sender` or smooth in-place swap to Reverse Send).
- **M3 Queued Single Snackbar (`SnackbarHostState`):** At most one snackbar at a time (FIFO queue, swipe-to-dismiss, never stacked decks), positioned cleanly above the Extended FAB / `HorizontalFloatingToolbar` when visible, supporting **Undo** and **in-place status morphs** (`Checking server… → Connected`).
- **Android 13+ Clipboard Rule (`API 33+`):** Do NOT show a duplicate Copy toast/snackbar on Android 13+; morph button inline to `✓ Copied` (`1.1s`) + `CONFIRM` haptic. Show Copy snackbar only on Android 12 and below (`API <= 32`). Never schedule a 30s background clipboard timer.
- **Honest TLS Copy (`TlsUntrustedIssuer`):** *"This server's certificate isn't publicly trusted. Nythe requires a certificate from a public CA (e.g. Let's Encrypt)."*
- **TalkBack Semantics:** `Modifier.semantics(mergeDescendants = true)` + `customActions` (`Copy alias`, `Send from alias`, `Pause / Resume`, `Pin / Unpin`) on alias cards, `LiveRegionMode.Polite` for status updates, inset focus rings, and focus trapping inside modal sheets/dialogs.

---

## 6. Do's and Don'ts

- **Do** keep 100% of business logic, state machine, networking, crypto, and storage in Rust; keep Kotlin strictly to Compose M3E `1.5.0` UI + Android platform adapter.
- **Do** keep `NytheTokens.kt` + `NytheContrastTest.kt` as the native single source of truth for colors, typography, radii, and WCAG AA contrast.
- **Do** reserve Shield Amber (`#F59E0B` / `#B45309`) for Blocked spam and Crimson (`#FF4D58` / `#E30A17` / `#C90814`) exclusively for errors and destructive actions.
- **Don't** put decorative `MaterialShapes` (cookies, hearts, bursts) on alias cards/list rows, put `LargeFlexibleTopAppBar` on detail screens, overuse `WavyLinearProgressIndicator`, or blur pure AMOLED `#000000` backgrounds heavily.
- **Don't** add Node.js, npm, JavaScript, WebView, CSS token pipelines, or third-party web UI packages to the repository or CI.
- **Don't** allow `http://`, user-installed CAs (`AndroidCAStore`), background polling/WorkManager services, nested sheets, or stacked toast decks.

<!-- Updated 8 Dec 2026: Full Material 3 Expressive 1.5.0 + Compose 1.13 adoption (9 upgrades + expressive Light tone-30 + two-tier NytheMotion springs) -->
