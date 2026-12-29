<p align="center">
  <img src="docs/screenshots/nythe-icon.png" alt="Nythe App Icon" width="72" height="72" />
</p>

<h1 align="center">Security Policy</h1>

<p align="center">
  <strong>Responsible disclosure, supported releases, and download verification for Nythe.</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Supported-1.0.x-2563EB?style=flat&labelColor=161B22" alt="Supported: 1.0.x" />
  <a href="https://github.com/nytharrea/Nythe/security/advisories/new"><img src="https://img.shields.io/badge/Reporting-Private%20Advisories-262C36?style=flat&labelColor=161B22" alt="Private Vulnerability Reporting" /></a>
  <a href="PRIVACY.md"><img src="https://img.shields.io/badge/Telemetry-Zero-262C36?style=flat&labelColor=161B22" alt="Zero Telemetry" /></a>
  <img src="https://img.shields.io/badge/Signing-SHA--256%20Pinned-262C36?style=flat&labelColor=161B22" alt="SHA-256 Pinned Signing" />
</p>

---

<h2>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/shield-dark.svg" />
    <img src="docs/assets/icons/shield-light.svg" width="22" height="22" align="absmiddle" alt="" />
  </picture>
  &nbsp;Supported Versions
</h2>

Security fixes are released for the latest stable version on the `main` branch. Please keep Nythe updated to the newest release.

| Version | Supported | Notes |
|---|:---:|---|
| **`1.0.x`** *(latest stable)* | **Yes** | Actively receives security and bug fixes |
| `1.0.0-rc.*` | No | Release candidate — upgrade to `v1.0.0` or newer |
| `< 1.0.0` | No | Pre-release development builds |

---

<h2>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/lock-dark.svg" />
    <img src="docs/assets/icons/lock-light.svg" width="22" height="22" align="absmiddle" alt="" />
  </picture>
  &nbsp;Reporting a Vulnerability
</h2>

> [!IMPORTANT]
> **Please do not report security vulnerabilities through public GitHub Issues or Discussions.**

If you discover a security or privacy issue in Nythe, report it privately using **[GitHub Private Vulnerability Reporting](https://github.com/nytharrea/Nythe/security/advisories/new)**.

Please include:
- A clear description of the issue and its potential impact.
- Step-by-step instructions to reproduce it.
- The affected Nythe version (e.g. `v1.0.0`) and Android version.

We aim to acknowledge private reports within **72 hours** and coordinate a fix before public disclosure.

### Scope
- **In scope:** The Nythe Android app, its Rust core (`nythe-*`), local encrypted storage (Vault v2), home-screen widget cache, and official release build/signing pipeline.
- **Out of scope:** Issues in the IVPN / Mailx backend service itself. Nythe is an unofficial, independent client — please report Mailx server vulnerabilities directly to [IVPN](https://www.ivpn.net) / [`ivpn/mailx`](https://github.com/ivpn/mailx).

---

<h2>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/icons/verify-dark.svg" />
    <img src="docs/assets/icons/verify-light.svg" width="22" height="22" align="absmiddle" alt="" />
  </picture>
  &nbsp;Verifying Official Releases
</h2>

Every official Nythe release published on [GitHub Releases](https://github.com/nytharrea/Nythe/releases) is signed with the same release certificate and accompanied by `SHA256SUMS.txt`, a CycloneDX 1.5 SBOM (`nythe-sbom.cdx.json`), and GitHub Build Provenance Attestations. For full encryption, permission, and data-handling details, see **[`PRIVACY.md`](PRIVACY.md)**.

**Official Signing Certificate SHA-256 Fingerprint:**
```text
E9:FA:A2:9D:FD:AC:AA:48:E2:5F:66:00:BE:C8:47:3C:DC:26:C6:CE:FC:66:A7:AB:BF:83:20:99:BF:3D:19:9E
```

```bash
# 1. Verify APK file checksum
sha256sum -c SHA256SUMS.txt --ignore-missing

# 2. Verify APK signing certificate matches the fingerprint above
apksigner verify -v --min-sdk-version 26 --print-certs app-arm64-v8a-release.apk

# 3. Verify GitHub Build Provenance (optional)
gh attestation verify app-arm64-v8a-release.apk --repo nytharrea/Nythe
```
