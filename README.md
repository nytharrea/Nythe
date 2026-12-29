<p align="center">
  <img src="docs/screenshots/nythe-icon.png" alt="Nythe App Icon" width="104" height="104" />
</p>

<h1 align="center">Nythe</h1>

<p align="center">
  <strong>A fast, private, modern Android client for <a href="https://mailx.net">IVPN Mailx</a> email aliases.</strong><br />
  <sub>Create aliases in one tap, send &amp; reply privately, organize with rules and AMOLED widgets — with zero ads and zero tracking.</sub>
</p>

<p align="center">
  <a href="https://github.com/nytharrea/Nythe/releases/latest"><img src="https://img.shields.io/github/v/release/nytharrea/Nythe?include_prereleases&style=for-the-badge&label=Release&logo=github&logoColor=white&color=1A56B0&labelColor=0B0C0F" alt="Latest Release" /></a>
  <a href="https://github.com/nytharrea/Nythe/releases"><img src="https://img.shields.io/github/downloads/nytharrea/Nythe/total?style=for-the-badge&label=Downloads&logo=android&logoColor=white&color=059669&labelColor=0B0C0F" alt="Total Downloads" /></a>
  <a href="https://github.com/nytharrea/Nythe/actions/workflows/build.yml"><img src="https://img.shields.io/github/actions/workflow/status/nytharrea/Nythe/build.yml?branch=main&style=for-the-badge&label=CI&logo=githubactions&logoColor=white&labelColor=0B0C0F" alt="Build Status" /></a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white&labelColor=0B0C0F" alt="Android 8.0+" />
  <a href="PRIVACY.md"><img src="https://img.shields.io/badge/Telemetry-Zero-059669?style=flat-square&logo=shield&logoColor=white&labelColor=0B0C0F" alt="Zero Telemetry" /></a>
  <a href="PRIVACY.md"><img src="https://img.shields.io/badge/Core-100%25%20Rust-F74C00?style=flat-square&logo=rust&logoColor=white&labelColor=0B0C0F" alt="100% Rust Core" /></a>
  <a href="https://obtainium.imranr.dev/"><img src="https://img.shields.io/badge/Updates-Obtainium%20Ready-60A5FA?style=flat-square&logo=googleplay&logoColor=white&labelColor=0B0C0F" alt="Obtainium Ready" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPLv3-1A56B0?style=flat-square&logo=gnu&logoColor=white&labelColor=0B0C0F" alt="License: GPL-3.0-or-later" /></a>
</p>

<p align="center">
  <a href="#screenshots">Screenshots</a> &nbsp;·&nbsp;
  <a href="#features">Features</a> &nbsp;·&nbsp;
  <a href="#download--install">Download</a> &nbsp;·&nbsp;
  <a href="PRIVACY.md">Privacy Policy</a> &nbsp;·&nbsp;
  <a href="SECURITY.md">Security</a> &nbsp;·&nbsp;
  <a href="#verify-official-downloads-sha-256">Verify SHA-256</a>
</p>

---

> [!IMPORTANT]
> **Unofficial Community Client**
>
> **Nythe is NOT an official IVPN or Mailx application** and is not affiliated with, endorsed by, or sponsored by IVPN or Mailx (`mailx.net`).
>
> You need an existing [Mailx](https://mailx.net) account or your own self-hosted Mailx server to sign in. Nythe never creates accounts or handles payments — it simply gives you a fast, comfortable way to manage your email aliases on Android. See [NOTICE](NOTICE) and [Mailx Terms of Service](https://mailx.net/tos).

---

<a id="screenshots"></a>
<h2>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/gallery-dark.svg" />
    <img src="docs/assets/icons/gallery-light.svg" width="22" height="22" align="absmiddle" alt="" />
  </picture>
  &nbsp;Screenshots
</h2>

<table>
  <tr>
    <td align="center" width="25%">
      <img src="docs/screenshots/01-aliases-amoled.png" alt="Aliases - AMOLED Dark" width="100%" /><br />
      <sub><b>Aliases (AMOLED)</b></sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/02-alias-detail.png" alt="Alias Details and Reverse-Alias" width="100%" /><br />
      <sub><b>Alias Details &amp; Send</b></sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/03-mail-hub.png" alt="Mail Hub, Domains and Stats" width="100%" /><br />
      <sub><b>Mail Hub &amp; Domains</b></sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/04-rules-studio.png" alt="Automation Rules and Offline Dry-Run" width="100%" /><br />
      <sub><b>Rules &amp; Dry-Run</b></sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="25%">
      <img src="docs/screenshots/05-widgets-amoled.png" alt="5 Pure-AMOLED Home Screen Widgets" width="100%" /><br />
      <sub><b>5 AMOLED Widgets</b></sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/06-appearance-themes.png" alt="Themes, Card Styles and App Icons" width="100%" /><br />
      <sub><b>Themes &amp; Card Styles</b></sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/07-security-applock.png" alt="Security, Biometric App Lock and Vault v2" width="100%" /><br />
      <sub><b>Security &amp; App Lock</b></sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/08-aliases-light.png" alt="Aliases - Light Mode" width="100%" /><br />
      <sub><b>Aliases (Light Mode)</b></sub>
    </td>
  </tr>
</table>

---

<a id="features"></a>
<h2>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/sparkles-dark.svg" />
    <img src="docs/assets/icons/sparkles-light.svg" width="22" height="22" align="absmiddle" alt="" />
  </picture>
  &nbsp;Features
</h2>

<h3>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/alias-dark.svg" />
    <img src="docs/assets/icons/alias-light.svg" width="19" height="19" align="absmiddle" alt="" />
  </picture>
  &nbsp;Effortless Everyday Aliases
</h3>

- **Create &amp; copy in one tap** — Generate random-word, random-character, UUID, custom, or wildcard aliases (`example+*@example.org`) and copy them straight to your clipboard.
- **Find anything instantly** — Search by address, note, domain, or color tag, pin your favorites to the top, and filter by **Active**, **Paused**, **Pinned**, or **Trash**.
- **Send &amp; reply privately** — Reply or email anyone from your alias without exposing your real inbox, with frequent contacts remembered securely on your device.
- **Pause noisy aliases &amp; bulk manage** — Silence an alias for hours or days, organize with **8 colored local labels**, and manage multiple aliases at once.

<h3>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/widgets-dark.svg" />
    <img src="docs/assets/icons/widgets-light.svg" width="19" height="19" align="absmiddle" alt="" />
  </picture>
  &nbsp;5 Pure-AMOLED Widgets &amp; Android Shortcuts
</h3>

- **5 home-screen widgets** — *Airlock Quick Forge*, *Airlock Alias Deck*, *Shield Pulse*, *Single Focus Tile*, and *Minimal Command Strip* — crafted in true `#000000` AMOLED with an encrypted local cache and instant privacy mask.
- **Works everywhere on Android** — Create a new alias straight from your **Quick Settings tile**, **launcher shortcuts**, **Share menu**, or by highlighting any email/domain in another app (**Text Selection**).
- **Optional activity alerts** — Turn on gentle notifications when an alias forwards or blocks new mail, or when a new wildcard alias appears.

<h3>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/domains-dark.svg" />
    <img src="docs/assets/icons/domains-light.svg" width="19" height="19" align="absmiddle" alt="" />
  </picture>
  &nbsp;Domains, Automation &amp; Insights
</h3>

- **Custom domains made simple** — Guided DNS setup (Ownership, MX, SPF/DKIM) with one-tap record copy and live status checks.
- **Multiple inboxes &amp; OpenPGP** — Route aliases to one or more verified email addresses and attach your OpenPGP public key for encrypted forwarding.
- **Smart automation rules** — Automatically forward or block incoming mail by sender, subject, or alias, with conflict warnings and a built-in offline simulator.
- **Mail activity &amp; tracker reports** — See 7-day and 90-day delivery charts, inspect bounce logs, block spammers in one tap, decode Mailx tracker reports completely offline, and export/import aliases via CSV.

<h3>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/palette-dark.svg" />
    <img src="docs/assets/icons/palette-light.svg" width="19" height="19" align="absmiddle" alt="" />
  </picture>
  &nbsp;Built Around Your Style
</h3>

- **4 theme modes × 6 palettes** — True `#000000` **AMOLED**, **Dark**, **Light**, and **System** paired with *Obsidian*, *Sapphire*, *Iznik Tile*, *Pure Mono*, *Botanical*, and *Material You*.
- **6 alias card styles &amp; 4 adaptive icons** — Choose how dense or expressive your alias cards look (*Airlock, Side Rail, Split, Action Dock, Terminal, Compact*) and switch between 4 launcher icons (*Classic, Turquoise, Mono, Light*).
- **Smooth &amp; adaptable** — Fluid spring animations (with a Reduced Motion option) and automatic tablet/foldable navigation rail.

---

<a id="download--install"></a>
<h2>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/download-dark.svg" />
    <img src="docs/assets/icons/download-light.svg" width="22" height="22" align="absmiddle" alt="" />
  </picture>
  &nbsp;Download &amp; Install
</h2>

Official signed APKs are published directly on **[GitHub Releases](https://github.com/nytharrea/Nythe/releases)** *(F-Droid metadata is ready in-repo for future F-Droid listing)*.

| APK File | Recommended For |
|---|---|
| **`app-arm64-v8a-release.apk`** | Modern 64-bit Android phones *(smaller &amp; recommended for almost everyone)* |
| **`app-universal-release.apk`** | All Android devices *(includes `arm64-v8a`, `armeabi-v7a`, and `x86_64`)* |

1. Open **[GitHub Releases](https://github.com/nytharrea/Nythe/releases/latest)**.
2. Download **`app-arm64-v8a-release.apk`** (or `app-universal-release.apk`).
3. Tap the downloaded `.apk` file on your Android phone to install.

> [!TIP]
> **Automatic Updates with Obtainium:** Paste `https://github.com/nytharrea/Nythe` into **[Obtainium](https://obtainium.imranr.dev/)** to receive official signed updates automatically from GitHub Releases.

---

<h2>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/shield-dark.svg" />
    <img src="docs/assets/icons/shield-light.svg" width="22" height="22" align="absmiddle" alt="" />
  </picture>
  &nbsp;Privacy &amp; Security at a Glance
</h2>

| Pillar | What It Means for You |
|---|---|
| **Zero Ads &amp; Zero Tracking** | No analytics, no crash reporters, no ads, and no Google Play Services. |
| **Only 3 Minimal Permissions** | `INTERNET` to talk to Mailx, plus optional `POST_NOTIFICATIONS` (alerts) and `USE_BIOMETRIC` (App Lock). |
| **Encrypted On-Device Vault** | Your offline cache, labels, saved contacts, and widgets stay encrypted on your phone (`allowBackup=false`). |
| **Biometric Lock &amp; Clean Wipe** | Lock Nythe with fingerprint/PIN, block screenshots (`FLAG_SECURE`), and wipe all local data cleanly on Sign Out. |

Want the full breakdown of permissions, data flow, and encryption architecture? Read **[`PRIVACY.md`](PRIVACY.md)** and **[`SECURITY.md`](SECURITY.md)**.

---

<h2>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/heart-dark.svg" />
    <img src="docs/assets/icons/heart-light.svg" width="22" height="22" align="absmiddle" alt="" />
  </picture>
  &nbsp;Credits, Contributing &amp; License
</h2>

Nythe is inspired by the open-source privacy community and these great projects:

- **[IVPN Mailx (`ivpn/mailx`)](https://github.com/ivpn/mailx)** — Open-source, privacy-first email aliasing platform and public API.
- **[addy.io Android (`anonaddy/addy-android`)](https://github.com/anonaddy/addy-android)** — Inspiring open-source Android alias workflows and privacy UX.
- **[SimpleLogin Android (`simple-login/Simple-Login-Android`)](https://github.com/simple-login/Simple-Login-Android)** — Inspiring everyday usability and send-from-alias ergonomics on Android.

Interested in contributing or building from source? Check out **[`CONTRIBUTING.md`](CONTRIBUTING.md)**, **[`CHANGELOG.md`](CHANGELOG.md)**, and **[`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md)**.

Nythe is free and open-source software licensed under the **GNU General Public License v3.0 or later** ([`LICENSE`](LICENSE)).

---

<a id="verify-official-downloads-sha-256"></a>
<h2>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/verify-dark.svg" />
    <img src="docs/assets/icons/verify-light.svg" width="22" height="22" align="absmiddle" alt="" />
  </picture>
  &nbsp;Verify Official Downloads (SHA-256)
</h2>

Every official Nythe release is signed with the same **EC (`secp521r1`)** release certificate (`APK Signature Scheme v2 + v3`, `v1` disabled) and published alongside `SHA256SUMS.txt`, a CycloneDX 1.5 dependency inventory (`nythe-sbom.cdx.json`), and GitHub Build Provenance Attestations.

**Official Signing Certificate SHA-256 Fingerprint:**
```text
E9:FA:A2:9D:FD:AC:AA:48:E2:5F:66:00:BE:C8:47:3C:DC:26:C6:CE:FC:66:A7:AB:BF:83:20:99:BF:3D:19:9E
```

### How to Verify Your Downloaded APK

1. **Check the file checksum** *(download both the `.apk` and `SHA256SUMS.txt` from the release)*:
   ```bash
   sha256sum -c SHA256SUMS.txt --ignore-missing
   ```
   Confirm the output prints **`OK`** next to your APK filename.

2. **Verify the signing certificate matches the fingerprint above** *(using Android `apksigner`)*:
   ```bash
   apksigner verify -v --min-sdk-version 26 --print-certs app-arm64-v8a-release.apk
   ```
   Confirm `Verified using v2 scheme: true`, `Verified using v3 scheme: true`, and that `certificate SHA-256 digest` equals:
   `e9faa29dfdacaa48e25f6600bec8473cdc26c6cefc66a7abbf832099bf3d199e`

3. **Verify GitHub Build Provenance** *(optional — proves the APK was built directly by this repository's CI)*:
   ```bash
   gh attestation verify app-arm64-v8a-release.apk --repo nytharrea/Nythe
   ```
