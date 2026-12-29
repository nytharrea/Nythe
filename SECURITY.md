# Security Policy

## Reporting a Vulnerability

**Nythe** is a privacy-focused, zero-telemetry open-source Android client for IVPN Mailx. We take security and privacy vulnerabilities seriously.

If you discover a security issue in Nythe:

1. **Please do NOT open a public GitHub Issue.**
2. Report it confidentially using **[GitHub Private Vulnerability Reporting](https://github.com/nytharrea/Nythe/security/advisories/new)** on this repository.
3. Include clear reproduction steps, affected version/Android API level, and potential impact.

> **Note on Mailx Server Vulnerabilities:** Nythe is an unofficial community client and is not affiliated with IVPN or Mailx. Vulnerabilities in the Mailx backend service itself should be reported directly to IVPN / `ivpn/mailx`.

## Supported Versions

Only the latest stable release on the `main` branch receives security updates:

| Version | Supported |
|---|---|
| Latest `v*.*.*` release | ✅ Yes |
| Older releases | ❌ No |

## Verifying Official Releases

Every official Nythe release published on GitHub Releases is signed with the same EC (`secp521r1`) release signing key (`APK Signature Scheme v2 + v3`, `v1` disabled), built from a pinned Rust toolchain, and accompanied by `SHA256SUMS.txt`, a CycloneDX 1.5 SBOM (`nythe-sbom.cdx.json`), and GitHub Build Provenance Attestations. See [PRIVACY.md](PRIVACY.md) for our full privacy, permission, and Vault v2 architecture documentation.

**Official Signing Certificate SHA-256 Fingerprint:**
```text
E9:FA:A2:9D:FD:AC:AA:48:E2:5F:66:00:BE:C8:47:3C:DC:26:C6:CE:FC:66:A7:AB:BF:83:20:99:BF:3D:19:9E
```

```bash
sha256sum -c SHA256SUMS.txt --ignore-missing
apksigner verify -v --min-sdk-version 26 --print-certs app-arm64-v8a-release.apk
gh attestation verify app-arm64-v8a-release.apk --repo nytharrea/Nythe
```
