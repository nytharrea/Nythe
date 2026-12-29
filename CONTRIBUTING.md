# Contributing to Nythe

Thank you for your interest in contributing to **Nythe**!

Nythe is an independent, zero-telemetry, GNU **GPL-3.0-or-later** Android client for [IVPN Mailx](https://github.com/ivpn/mailx), built with a **100% Rust core** and a thin **Kotlin + Jetpack Compose Material 3 Expressive** interface.

---

## Core Principles

All contributions must respect Nythe's non-negotiable engineering and privacy standards:

1. **Zero Telemetry & Zero Proprietary SDKs:** No analytics, crash reporters, ad SDKs, Google Play Services, Firebase/FCM, or WebViews.
2. **Rust-First Core:** Networking, Mailx API contracts, cryptography, Vault v2 storage, validation, and application state live in `rust/` (`#![forbid(unsafe_code)]`, zero `unwrap()`/`expect()` in production crates). The Kotlin layer stays a thin Material 3 UI & Android OS adapter (`allWarningsAsErrors = true`).
3. **Minimal Android Permissions:** Only `INTERNET`, opt-in `POST_NOTIFICATIONS`, and opt-in `USE_BIOMETRIC` are permitted. CI rejects any unexpected manifest permission automatically.
4. **F-Droid Cleanliness:** Any GitHub self-update code must stay strictly behind Cargo's `self-updater` feature flag and Android's `BuildConfig.SELF_UPDATER_ENABLED` so the `fdroid` flavor compiles with zero updater references.
5. **100% English Codebase & Commits:** All UI copy, comments, documentation, PR descriptions, and commit messages must be written in clear English using [Conventional Commits](https://www.conventionalcommits.org/) (`feat(aliases): ...`, `fix(ui): ...`, `sec(vault): ...`).

---

## Local Development Setup

### Prerequisites
- **Rust** pinned via [`rust-toolchain.toml`](rust-toolchain.toml) (`rustup` installs it automatically along with `clippy`, `rustfmt`, and the 3 Android targets)
- **`cargo-ndk`** (`cargo install cargo-ndk --locked --version 4.1.2`)
- **JDK 21+** (CI uses Temurin 25) and **Android SDK** (`platforms;android-37.1`, `build-tools;37.0.0`, `ndk;30.0.16248370`)
- **Python 3.11+** (for contract & release tooling scripts)

### Run Checks Locally

```bash
# 1. Verify 108/108 Mailx API route contract
python3 scripts/sync_mailx_contract.py --check

# 2. Format, lint, and test the Rust workspace (including F-Droid --no-default-features)
cd rust
cargo fmt --all -- --check
cargo clippy --locked --workspace --all-targets -- -D warnings
cargo test --locked --workspace
cargo test --locked -p nythe-net --no-default-features
cargo check --locked -p nythe-ffi --no-default-features

# 3. Compile native library (arm64-v8a) & generate UniFFI Kotlin bindings
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/30.0.16248370"
cargo ndk --platform 26 -t arm64-v8a -o ../android/app/src/main/jniLibs build -p nythe-ffi --release --locked
cargo run --locked -p nythe-bindgen -- bindings src:nythe-ffi ../android/app/src/main/kotlin

# 4. Run Android WCAG contrast unit tests & build Debug APK
cd ../android
./gradlew testGithubDebugUnitTest assembleGithubDebug
```

---

## Submitting a Pull Request

1. Fork the repository and create a topic branch from `main`.
2. Keep pull requests focused and small; avoid mixing unrelated formatting or refactors.
3. Ensure all checks above pass locally before opening a PR.
4. Never commit keystores, `.so` binaries, generated UniFFI bindings, or personal email addresses.

---

## License

By contributing to Nythe, you agree that your contributions will be licensed under the **GNU General Public License v3.0 or later** ([LICENSE](LICENSE)).
