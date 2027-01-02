# Changelog

All notable user-facing changes to **Nythe** are documented in this file.

## [1.0.3] - 2027-01-02

### Bug Fixes
- **Interface:** Prevent Material 3 ModalBottomSheet vertical jitter on nested scroll

## [1.0.2] - 2026-12-29

### Bug Fixes
- **Updates:** Emit clean plain-text update.json changelog, sanitize UpdateCheckSheet, and clear CI cache warnings

## [1.0.1] - 2026-12-29

- Stability and maintenance improvements for `v1.0.1`.

## [1.0.0] - 2026-12-29

### New Features
- **Widgets:** Add 5 pure-AMOLED home-screen widgets with encrypted cache, Quick Settings tile, launcher shortcuts, ProcessText, and opt-in activity alerts
- **Delivery Logs:** Add 7-day/90-day traffic analytics, delivery & raw SMTP log viewer, offline tracker report decoder, and CSV transfer
- **Rules:** Add ordered automation rule engine with live conflict warnings and offline dry-run simulator
- **Custom Domains:** Add Mail Hub with 3-axis custom domain DNS setup, multi-recipient OpenPGP support, and sender blocklist
- **Send From Alias:** Add private Send From Alias reverse-alias composer with wildcard prefix support and encrypted on-device contacts
- **Aliases:** Launch 100% Rust core for IVPN Mailx with 108-route API coverage, instant search, smart filters, bulk actions, and 8-color local labels

### Bug Fixes
- **Widgets:** Use clean example.* placeholder addresses in widget previews
- **Interface:** Add dock clearance in Stats, keep modal backdrop stationary, and remove Aliases notice banner
- **Announcements:** Parse Mailx HTML headings, dates, and rule regexes without Unicode tables in release builds

### Security & Privacy
- **Vault:** Harden local storage with Vault v2 (HKDF-SHA256, HMAC-blinded keys, XChaCha20-Poly1305 SQLite), native Biometric/PIN App Lock, FLAG_SECURE, and TOTP 2FA

### Design & UI
- **Themes & Icons:** Introduce Material 3 Expressive UI with 4 theme modes, 6 palettes, 6 alias card styles, 4 adaptive icons, and spring motion
