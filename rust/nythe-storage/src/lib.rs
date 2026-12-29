#![forbid(unsafe_code)]
#![deny(clippy::unwrap_used, clippy::expect_used)]

pub mod crypto;
pub mod vault;

pub use vault::{PersistedSession, StorageError, VaultStore};
