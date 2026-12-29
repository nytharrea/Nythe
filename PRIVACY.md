<p align="center">
  <img src="docs/screenshots/nythe-icon.png" alt="Nythe App Icon" width="76" height="76" />
</p>

<h1 align="center">Nythe Privacy &amp; Architecture Policy</h1>

<p align="center">
  <strong>Zero telemetry. Minimal permissions. Encrypted on-device storage. 100% open source.</strong><br />
  <sub>Clear, verifiable facts about how Nythe handles your data, permissions, and security.</sub>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Telemetry-Zero-059669?style=for-the-badge&logo=shield&logoColor=white&labelColor=0B0C0F" alt="Zero Telemetry" />
  <img src="https://img.shields.io/badge/Ads%20%26%20Trackers-None-059669?style=for-the-badge&logo=adguard&logoColor=white&labelColor=0B0C0F" alt="No Ads or Trackers" />
  <img src="https://img.shields.io/badge/Vault%20v2-XChaCha20--Poly1305-1A56B0?style=for-the-badge&logo=keycdn&logoColor=white&labelColor=0B0C0F" alt="Vault v2 XChaCha20-Poly1305" />
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Permissions-3%20Minimal-B45309?style=flat-square&logo=android&logoColor=white&labelColor=0B0C0F" alt="3 Minimal Permissions" />
  <img src="https://img.shields.io/badge/Transport-TLS%201.3%20%C2%B7%20WebPKI-0284C7?style=flat-square&logo=letsencrypt&logoColor=white&labelColor=0B0C0F" alt="TLS 1.3 WebPKI" />
  <img src="https://img.shields.io/badge/Android%20Backup-Disabled-DC2626?style=flat-square&logo=android&logoColor=white&labelColor=0B0C0F" alt="allowBackup=false" />
  <img src="https://img.shields.io/badge/Core-100%25%20Rust%20(forbid%20unsafe)-F74C00?style=flat-square&logo=rust&logoColor=white&labelColor=0B0C0F" alt="100% Rust Core" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPLv3-1A56B0?style=flat-square&logo=gnu&logoColor=white&labelColor=0B0C0F" alt="GPLv3" /></a>
</p>

<p align="center">
  <a href="#data-collection">Data Collection</a> &nbsp;·&nbsp;
  <a href="#android-permissions">Permissions</a> &nbsp;·&nbsp;
  <a href="#security-architecture">Architecture</a> &nbsp;·&nbsp;
  <a href="#local-storage--wipe">Local Storage &amp; Wipe</a> &nbsp;·&nbsp;
  <a href="#build-integrity">Build Integrity</a>
</p>

---

> [!NOTE]
> **Plain-Language Summary:** Nythe does **not** operate any backend server, analytics service, crash collector, or ad network. Your device talks directly to **your chosen Mailx server** (`api.mailx.net` or your self-hosted instance) — never to the Nythe developers.

---

<a id="data-collection"></a>
<h2>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/eye-off-dark.svg" />
    <img src="docs/assets/icons/eye-off-light.svg" width="22" height="22" align="absmiddle" alt="" />
  </picture>
  &nbsp;What Data Is Collected?
</h2>

**Nythe developers collect zero data.** No personal information, no email addresses, no usage telemetry, no IP addresses, no device identifiers, and no crash reports ever leave your phone to any Nythe-controlled server.

| Destination | What Is Sent | When | Required? |
|---|---|---|---|
| **Nythe Developers** | **Nothing (0 bytes)** | Never | No |
| **Analytics / Ads / Crash SDKs** | **None exist in the app** — zero Google Play Services, zero Firebase/FCM, zero WebViews | Never | No |
| **Your Mailx Server** (`api.mailx.net` or self-hosted HTTPS URL) | Standard Mailx API requests (sign-in credentials or Access Key, alias CRUD, domains, rules, settings) | Only when you sign in, use the app, or enable optional Activity Alerts | Yes (core function) |
| **GitHub Releases** (`github.com/nytharrea/Nythe`) | Read-only check for the latest release metadata (`update.json` / GitHub Releases API) — no account or device info sent | Only when you manually tap **Check for Updates** in the `github` flavor *(completely compiled out of the `fdroid` flavor)* | Optional |

### Strictly Offline Features (Zero Network Requests)
- **Trackers Report Decoder:** Decoding `mailx.net/trackers-report#...` links happens **100% locally in Rust** without opening a browser or contacting any server.
- **Automation Rule Dry-Run Simulator:** Testing incoming email rules runs completely offline on-device.
- **Local Labels, Saved Reverse-Alias Contacts & Search:** Stored exclusively in your phone's encrypted local vault and never uploaded anywhere.

---

<a id="android-permissions"></a>
<h2>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/permissions-dark.svg" />
    <img src="docs/assets/icons/permissions-light.svg" width="22" height="22" align="absmiddle" alt="" />
  </picture>
  &nbsp;Android Permissions (Strictly Minimal)
</h2>

Nythe declares only **3 Android permissions** — zero camera, contacts, microphone, location, phone state, or external storage permissions. Every CI build and release enforces an automated `aapt2` manifest allowlist that **fails the build** if any extra permission ever enters the APK.

| Permission | Type | Why Nythe Requests It |
|---|---|---|
| `android.permission.INTERNET` | Required | Connects directly over HTTPS to `api.mailx.net` (or your self-hosted Mailx server). |
| `android.permission.POST_NOTIFICATIONS` | **Optional (Opt-In)** | Used only if you enable **Alias Activity Alerts** (local periodic `JobScheduler` checks — no Google FCM push). |
| `android.permission.USE_BIOMETRIC` | **Optional (Opt-In)** | Used only if you enable native **Biometric / PIN App Lock** (`BiometricPrompt`). |

*(AndroidX also automatically adds the standard internal app-scoped `dev.nythe.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, which is not a user-facing permission and cannot access any external data.)*

---

<a id="security-architecture"></a>
<h2>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/cpu-dark.svg" />
    <img src="docs/assets/icons/cpu-light.svg" width="22" height="22" align="absmiddle" alt="" />
  </picture>
  &nbsp;Security &amp; Privacy Architecture
</h2>

<h3>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/shield-dark.svg" />
    <img src="docs/assets/icons/shield-light.svg" width="19" height="19" align="absmiddle" alt="" />
  </picture>
  &nbsp;100% Rust Core + Thin Native UI
</h3>

- **Memory-safe Rust core (`#![forbid(unsafe_code)]`):** All networking, Mailx API scope enforcement (108 verified routes), encryption, Vault v2 storage, input validation, and application state run inside pure Rust compiled to native `libnythe_ffi.so` via UniFFI Kotlin-JNI (zero JNA, zero hand-written C/JNI glue, zero `unwrap()`/`expect()` in production crates).
- **Thin Jetpack Compose UI:** The Kotlin layer handles only Material 3 Expressive rendering and thin Android OS integrations — it never holds raw session cookies, never issues HTTP calls, and never touches SQLite directly.
- **Secret memory hygiene:** Sensitive secrets (passwords, session cookies, API Access Keys, encryption keys) are wrapped in `SecretString` / `SecretBytes` with `ZeroizeOnDrop` and redacted `Debug`/`Display` implementations.

<h3>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/network-dark.svg" />
    <img src="docs/assets/icons/network-light.svg" width="19" height="19" align="absmiddle" alt="" />
  </picture>
  &nbsp;Network Transport Hardening
</h3>

- **Strict HTTPS only:** Cleartext HTTP is blocked at both the Android manifest level (`android:usesCleartextTraffic="false"`) and inside the Rust HTTP client constructor.
- **Modern TLS stack:** Uses `rustls` (`ring` cryptography + `webpki-roots` public CAs only) with TLS 1.3 and HTTP/2.
- **No third-party middlemen:** Nythe never proxies traffic through intermediate servers and never embeds WebViews.

---

<a id="local-storage--wipe"></a>
<h2>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/database-dark.svg" />
    <img src="docs/assets/icons/database-light.svg" width="19" height="19" align="absmiddle" alt="" />
  </picture>
  &nbsp;On-Device Storage, Widgets &amp; Clean Wipe
</h2>

<h3>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/lock-dark.svg" />
    <img src="docs/assets/icons/lock-light.svg" width="19" height="19" align="absmiddle" alt="" />
  </picture>
  &nbsp;Vault v2 (Encrypted SQLite)
</h3>

- **Hardware-backed key wrapping:** A random 32-byte Data Encryption Key (DEK) is wrapped by **Android Keystore** (`AES-256-GCM`, StrongBox/TEE when available) and zeroed in memory immediately after handing off to Rust.
- **Domain-separated subkeys (`HKDF-SHA256`):** Derives separate encryption (`k_aead`) and primary-key blinding (`k_pk_mac`) keys.
- **Zero plaintext on disk:** All rows are encrypted with **`XChaCha20-Poly1305`** (row-bound AAD), and primary keys are blinded via **`HMAC-SHA256`**. SQLite runs with `secure_delete = ON`, `temp_store = MEMORY`, and zero plaintext columns, timestamps, or full-text search indexes.
- **No cloud backups:** Both `android:allowBackup="false"` and `android:fullBackupContent="false"` prevent Android Auto Backup or `adb backup` from extracting Nythe's local vault.

<h3>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/widgets-dark.svg" />
    <img src="docs/assets/icons/widgets-light.svg" width="19" height="19" align="absmiddle" alt="" />
  </picture>
  &nbsp;Encrypted Home-Screen Widget Cache
</h3>

- All 5 AMOLED widgets read from an encrypted binary cache (`noBackupFilesDir/nythe_widget.bin`) protected by a separate Android Keystore `AES-256-GCM` key (`setUnlockedDeviceRequired(true)` on Android 9+).
- When **App Lock** is turned on or when you **Sign Out**, the encrypted widget cache is immediately wiped so aliases cannot leak onto a locked home screen.
- Optional **Privacy Mask** hides unique alias suffixes on-screen and inside widgets while still copying the real address when tapped.

<h3>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/trash-dark.svg" />
    <img src="docs/assets/icons/trash-light.svg" width="19" height="19" align="absmiddle" alt="" />
  </picture>
  &nbsp;Instant Local Data Wipe
</h3>

- Signing out or deleting your Mailx account completely wipes the local Vault v2 database, encrypted widget cache, dynamic launcher shortcuts, and scheduled activity-alert jobs from your phone.
- **Screenshot Shield (`FLAG_SECURE`)** blocks screenshots, screen recording, and Android Recents previews when enabled.

---

<a id="build-integrity"></a>
<h2>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/verify-dark.svg" />
    <img src="docs/assets/icons/verify-light.svg" width="22" height="22" align="absmiddle" alt="" />
  </picture>
  &nbsp;F-Droid Cleanliness &amp; Supply-Chain Integrity
</h2>

- **Compile-time F-Droid isolation:** The `fdroid` product flavor compiles Rust with `--no-default-features` and `SELF_UPDATER_ENABLED = false`. CI scans every F-Droid `.so` and `.dex` binary to prove **0 GitHub self-updater strings** exist.
- **Hardened, auditable releases:** Every official release is built in zero-secret CI jobs with a pinned Rust toolchain (`rust-toolchain.toml`), deterministic timestamps (`SOURCE_DATE_EPOCH`), 16 KB ELF alignment, a **CycloneDX 1.5 SBOM** (`nythe-sbom.cdx.json`), and **GitHub Build Provenance Attestations**.
- **Pinned Signing Certificate (`EC secp521r1`, APK v2 + v3, `v1` disabled):**
  ```text
  E9:FA:A2:9D:FD:AC:AA:48:E2:5F:66:00:BE:C8:47:3C:DC:26:C6:CE:FC:66:A7:AB:BF:83:20:99:BF:3D:19:9E
  ```

---

## Questions or Security Reports

- **Security vulnerabilities:** Please report confidentially via **[GitHub Private Vulnerability Reporting](https://github.com/nytharrea/Nythe/security/advisories/new)** (see [`SECURITY.md`](SECURITY.md)).
- **Mailx server privacy:** Nythe is an independent unofficial client; for how `mailx.net` itself handles email forwarding and account data, refer to **[IVPN Mailx Privacy & Terms](https://mailx.net/tos)**.
