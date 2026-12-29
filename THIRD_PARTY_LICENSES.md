# Third-Party Licenses

Nythe is licensed under **GNU GPL-3.0-or-later** (`LICENSE`). All dependencies below are OSI-approved and compatible with `GPL-3.0-or-later`, continuously enforced in CI via `cargo-deny` (`rust/deny.toml`).

## Rust Core & FFI Crates
| Crate | License | Usage |
|---|---|---|
| `uniffi` / `uniffi-bindgen-kotlin-jni` | MPL-2.0 | Auto-generated zero-handwritten-JNI FFI bridge |
| `tokio` | MIT | Async multi-threaded runtime |
| `reqwest` | MIT OR Apache-2.0 | HTTPS-only HTTP/2 client |
| `rustls` / `ring` / `webpki-roots` | Apache-2.0 / ISC / MIT / MPL-2.0 | TLS 1.3 + public WebPKI root CAs only |
| `rusqlite` (bundled SQLite) | MIT / Public Domain | Encrypted offline SQLite WAL vault (Vault v2) |
| `chacha20poly1305` | Apache-2.0 OR MIT | Column-level XChaCha20-Poly1305 AEAD encryption |
| `zeroize` | Apache-2.0 OR MIT | Memory zeroization for sensitive secrets |
| `serde` / `serde_json` | MIT OR Apache-2.0 | Serialization |
| `chrono` | MIT OR Apache-2.0 | Timestamps & pause expiry |
| `regex` | MIT OR Apache-2.0 | Local rule validation & search sanitization |
| `url` | MIT OR Apache-2.0 | Strict `https://` URL validation |
| `thiserror` | MIT OR Apache-2.0 | Typed Rust errors |
| `rand_core` | MIT OR Apache-2.0 | OS CSPRNG nonce generation for XChaCha20-Poly1305 |
| `wiremock` / `proptest` / `tempfile` *(dev-only)* | MIT OR Apache-2.0 | Offline HTTP contract, vault & property testing |

## Android / Kotlin UI Shell
| Library | License | Usage |
|---|---|---|
| AndroidX Compose / Material 3 Expressive (`1.5.0`) | Apache-2.0 | Material 3 Expressive UI components & theming |
| AndroidX Material Icons Rounded *(vector geometry)* | Apache-2.0 | Curated 80 vector icon paths inlined in `NytheIcons.kt` |
| AndroidX Activity / Lifecycle / Core / SplashScreen | Apache-2.0 | Thin Android platform adapters |
| Kotlin Standard Library / Coroutines | Apache-2.0 | UI state collection & async dispatch |
| JUnit 4 *(test-only)* | EPL-1.0 | Pure Kotlin WCAG AA contrast tests (`NytheContrastTest`) |
