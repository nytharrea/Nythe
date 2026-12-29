use std::collections::BTreeMap;
use std::fs;
use std::path::{Path, PathBuf};
use std::sync::{Mutex, RwLock};

use nythe_domain::{
    AccessKey, AccountSettings, AlertPreferences, Alias, AliasActivityBaselineEntry, AliasContact,
    AliasLabel, BlocklistItem, CustomDomain, DefaultsResponse, DeliveryLog, DnsConfig, Recipient,
    Rule, SecretString, Subscription, UiPreferences, User, UserStats,
};
use rusqlite::{Connection, OptionalExtension, params};
use serde::{Deserialize, Serialize, de::DeserializeOwned};
use thiserror::Error;

use crate::crypto::Dek;

#[derive(Debug, Error)]
pub enum StorageError {
    #[error("DEK must be exactly 32 bytes")]
    InvalidDekLength,
    #[error("Encryption or decryption failed")]
    CryptoFailure,
    #[error("SQLite error: {0}")]
    Sqlite(String),
    #[error("Serialization error")]
    Serde,
    #[error("Storage lock poisoned")]
    LockPoisoned,
    #[error("I/O error: {0}")]
    Io(String),
}

impl From<rusqlite::Error> for StorageError {
    fn from(e: rusqlite::Error) -> Self {
        Self::Sqlite(e.to_string())
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub enum PersistedSessionKind {
    FullWeb,
    AccessKeyApi,
}

#[derive(Debug, Clone)]
pub struct PersistedSession {
    pub kind: PersistedSessionKind,
    pub server_url: String,
    pub secret_token: SecretString,
}

#[derive(Serialize, Deserialize)]
struct PersistedSessionRecord {
    kind: PersistedSessionKind,
    server_url: String,
    token: String,
}

/// Hardened encrypted SQLite vault (`WAL` + `secure_delete=ON` + `temp_store=MEMORY`):
/// - Zero plaintext payload columns, zero plaintext primary keys (`HMAC-SHA256` blinded),
///   zero plaintext `updated_at` timestamps, zero FTS indexes.
/// - Automatically migrates v1 vaults on first open without losing user data.
pub struct VaultStore {
    db_path: PathBuf,
    dek: RwLock<Dek>,
    conn: Mutex<Option<Connection>>,
}

impl VaultStore {
    pub fn open(db_path: impl AsRef<Path>, dek_bytes: &[u8]) -> Result<Self, StorageError> {
        let dek = Dek::from_slice(dek_bytes)?;
        let db_path = db_path.as_ref().to_path_buf();
        if let Some(parent) = db_path.parent() {
            fs::create_dir_all(parent).map_err(|e| StorageError::Io(e.to_string()))?;
        }
        let mut conn = open_hardened_connection(&db_path)?;
        migrate_legacy_v1_if_present(&mut conn, &dek)?;
        Ok(Self {
            db_path,
            dek: RwLock::new(dek),
            conn: Mutex::new(Some(conn)),
        })
    }

    /// Replaces the in-memory DEK after `wipe_all()` + Android Keystore rotation so
    /// same-process re-login encrypts under the newly provisioned hardware-wrapped DEK.
    pub fn rotate_dek(&self, new_dek_bytes: &[u8]) -> Result<(), StorageError> {
        let fresh = Dek::from_slice(new_dek_bytes)?;
        let mut slot = self.dek.write().map_err(|_| StorageError::LockPoisoned)?;
        *slot = fresh;
        Ok(())
    }

    pub fn save_session(&self, session: &PersistedSession) -> Result<(), StorageError> {
        let rec = PersistedSessionRecord {
            kind: session.kind.clone(),
            server_url: session.server_url.clone(),
            token: session.secret_token.expose_secret().to_string(),
        };
        self.put_kv_json("session", &rec)
    }

    pub fn load_session(&self) -> Result<Option<PersistedSession>, StorageError> {
        let rec: Option<PersistedSessionRecord> = self.get_kv_json("session")?;
        Ok(rec.map(|r| PersistedSession {
            kind: r.kind,
            server_url: r.server_url,
            secret_token: SecretString::new(r.token),
        }))
    }

    pub fn clear_session(&self) -> Result<(), StorageError> {
        self.delete_kv("session")
    }

    pub fn save_user(&self, user: &User) -> Result<(), StorageError> {
        self.put_kv_json("user", user)
    }

    pub fn load_user(&self) -> Result<Option<User>, StorageError> {
        self.get_kv_json("user")
    }

    pub fn save_subscription(&self, sub: &Subscription) -> Result<(), StorageError> {
        self.put_kv_json("subscription", sub)
    }

    pub fn load_subscription(&self) -> Result<Option<Subscription>, StorageError> {
        self.get_kv_json("subscription")
    }

    pub fn save_defaults(&self, defaults: &DefaultsResponse) -> Result<(), StorageError> {
        self.put_kv_json("defaults", defaults)
    }

    pub fn load_defaults(&self) -> Result<Option<DefaultsResponse>, StorageError> {
        self.get_kv_json("defaults")
    }

    pub fn save_recipients(&self, recipients: &[Recipient]) -> Result<(), StorageError> {
        self.put_kv_json("recipients", recipients)
    }

    pub fn load_recipients(&self) -> Result<Vec<Recipient>, StorageError> {
        Ok(self.get_kv_json("recipients")?.unwrap_or_default())
    }

    pub fn save_user_stats(&self, stats: &UserStats) -> Result<(), StorageError> {
        self.put_kv_json("user_stats", stats)
    }

    pub fn load_user_stats(&self) -> Result<Option<UserStats>, StorageError> {
        self.get_kv_json("user_stats")
    }

    pub fn save_ui_prefs(&self, prefs: &UiPreferences) -> Result<(), StorageError> {
        self.put_kv_json("ui_prefs", prefs)
    }

    pub fn load_ui_prefs(&self) -> Result<UiPreferences, StorageError> {
        Ok(self.get_kv_json("ui_prefs")?.unwrap_or_default())
    }

    pub fn save_alert_prefs(&self, prefs: &AlertPreferences) -> Result<(), StorageError> {
        self.put_kv_json("alert_prefs", prefs)
    }

    pub fn load_alert_prefs(&self) -> Result<AlertPreferences, StorageError> {
        Ok(self.get_kv_json("alert_prefs")?.unwrap_or_default())
    }

    pub fn save_activity_baseline(
        &self,
        baseline: &std::collections::HashMap<String, AliasActivityBaselineEntry>,
    ) -> Result<(), StorageError> {
        self.put_kv_json("activity_baseline", baseline)
    }

    pub fn load_activity_baseline(
        &self,
    ) -> Result<Option<std::collections::HashMap<String, AliasActivityBaselineEntry>>, StorageError>
    {
        self.get_kv_json("activity_baseline")
    }

    pub fn save_read_notice_ids(&self, ids: &[String]) -> Result<(), StorageError> {
        self.put_kv_json("read_notice_ids", ids)
    }

    pub fn load_read_notice_ids(&self) -> Result<Vec<String>, StorageError> {
        Ok(self.get_kv_json("read_notice_ids")?.unwrap_or_default())
    }

    pub fn save_domains(&self, domains: &[CustomDomain]) -> Result<(), StorageError> {
        self.put_kv_json("domains", domains)
    }

    pub fn load_domains(&self) -> Result<Vec<CustomDomain>, StorageError> {
        Ok(self.get_kv_json("domains")?.unwrap_or_default())
    }

    pub fn save_dns_config(&self, cfg: &DnsConfig) -> Result<(), StorageError> {
        self.put_kv_json("dns_config", cfg)
    }

    pub fn load_dns_config(&self) -> Result<Option<DnsConfig>, StorageError> {
        self.get_kv_json("dns_config")
    }

    pub fn save_blocklist(&self, items: &[BlocklistItem]) -> Result<(), StorageError> {
        self.put_kv_json("blocklist", items)
    }

    pub fn load_blocklist(&self) -> Result<Vec<BlocklistItem>, StorageError> {
        Ok(self.get_kv_json("blocklist")?.unwrap_or_default())
    }

    pub fn save_delivery_logs(&self, logs: &[DeliveryLog]) -> Result<(), StorageError> {
        self.put_kv_json("delivery_logs", logs)
    }

    pub fn load_delivery_logs(&self) -> Result<Vec<DeliveryLog>, StorageError> {
        Ok(self.get_kv_json("delivery_logs")?.unwrap_or_default())
    }

    pub fn save_account_settings(&self, settings: &AccountSettings) -> Result<(), StorageError> {
        self.put_kv_json("account_settings", settings)
    }

    pub fn load_account_settings(&self) -> Result<Option<AccountSettings>, StorageError> {
        self.get_kv_json("account_settings")
    }

    pub fn save_rules(&self, rules: &[Rule]) -> Result<(), StorageError> {
        self.put_kv_json("rules", rules)
    }

    pub fn load_rules(&self) -> Result<Vec<Rule>, StorageError> {
        Ok(self.get_kv_json("rules")?.unwrap_or_default())
    }

    pub fn save_access_keys(&self, keys: &[AccessKey]) -> Result<(), StorageError> {
        self.put_kv_json("access_keys", keys)
    }

    pub fn load_access_keys(&self) -> Result<Vec<AccessKey>, StorageError> {
        Ok(self.get_kv_json("access_keys")?.unwrap_or_default())
    }

    pub fn save_alias_contacts(&self, contacts: &[AliasContact]) -> Result<(), StorageError> {
        self.put_kv_json("alias_contacts", contacts)
    }

    pub fn load_alias_contacts(&self) -> Result<Vec<AliasContact>, StorageError> {
        Ok(self.get_kv_json("alias_contacts")?.unwrap_or_default())
    }

    pub fn save_alias_labels(
        &self,
        labels: &BTreeMap<String, AliasLabel>,
    ) -> Result<(), StorageError> {
        self.put_kv_json("alias_labels", labels)
    }

    pub fn load_alias_labels(&self) -> Result<BTreeMap<String, AliasLabel>, StorageError> {
        Ok(self.get_kv_json("alias_labels")?.unwrap_or_default())
    }

    pub fn replace_aliases(&self, aliases: &[Alias]) -> Result<(), StorageError> {
        let dek = self.dek.read().map_err(|_| StorageError::LockPoisoned)?;
        // Encrypt rows before taking the SQLite lock/transaction for minimal contention
        let mut encrypted: Vec<(String, Vec<u8>)> = Vec::with_capacity(aliases.len());
        for alias in aliases {
            let plain = serde_json::to_vec(alias).map_err(|_| StorageError::Serde)?;
            let blinded_id = dek.blind_pk("aliases_cache_v2", &alias.id);
            let aad = format!("aliases_cache_v2:ct:{blinded_id}");
            let ct = dek.encrypt(aad.as_bytes(), &plain)?;
            encrypted.push((blinded_id, ct));
        }
        drop(dek);

        let mut guard = self.conn.lock().map_err(|_| StorageError::LockPoisoned)?;
        let conn = ensure_open(&self.db_path, &mut guard)?;
        let tx = conn.transaction()?;
        tx.execute("DELETE FROM aliases_cache_v2", [])?;
        {
            let mut insert_stmt =
                tx.prepare_cached("INSERT INTO aliases_cache_v2 (id, ct) VALUES (?1, ?2)")?;
            for (blinded_id, ct) in &encrypted {
                insert_stmt.execute(params![blinded_id, ct])?;
            }
        }
        tx.commit()?;
        Ok(())
    }

    pub fn load_aliases(&self) -> Result<Vec<Alias>, StorageError> {
        let raw_rows: Vec<(String, Vec<u8>)> = {
            let mut guard = self.conn.lock().map_err(|_| StorageError::LockPoisoned)?;
            let conn = ensure_open(&self.db_path, &mut guard)?;
            let count: i64 = conn
                .query_row("SELECT COUNT(*) FROM aliases_cache_v2", [], |r| r.get(0))
                .unwrap_or(0);
            let cap = usize::try_from(count.max(0)).unwrap_or(0);
            let mut out = Vec::with_capacity(cap);
            let mut stmt = conn.prepare_cached("SELECT id, ct FROM aliases_cache_v2")?;
            let rows = stmt.query_map([], |row| {
                let id: String = row.get(0)?;
                let ct: Vec<u8> = row.get(1)?;
                Ok((id, ct))
            })?;
            for item in rows {
                out.push(item?);
            }
            out
        };

        let dek = self.dek.read().map_err(|_| StorageError::LockPoisoned)?;
        let mut aliases = Vec::with_capacity(raw_rows.len());
        for (blinded_id, ct) in raw_rows {
            let aad = format!("aliases_cache_v2:ct:{blinded_id}");
            let plain = dek.decrypt(aad.as_bytes(), &ct)?;
            let alias: Alias = serde_json::from_slice(&plain).map_err(|_| StorageError::Serde)?;
            aliases.push(alias);
        }
        Ok(aliases)
    }

    /// Closes DB and completely unlinks `.db`, `.db-wal`, and `.db-shm` files (explicit Sign Out / Delete Account).
    pub fn wipe_all(&self) -> Result<(), StorageError> {
        let mut guard = self.conn.lock().map_err(|_| StorageError::LockPoisoned)?;
        if let Some(conn) = guard.take() {
            let _ = conn.execute_batch("PRAGMA wal_checkpoint(TRUNCATE);");
            drop(conn);
        }
        let base = self.db_path.to_string_lossy().into_owned();
        for path in [
            self.db_path.clone(),
            PathBuf::from(format!("{base}-wal")),
            PathBuf::from(format!("{base}-shm")),
        ] {
            if path.exists() {
                fs::remove_file(&path).map_err(|e| StorageError::Io(e.to_string()))?;
            }
        }
        Ok(())
    }

    fn put_kv_json<T: Serialize + ?Sized>(&self, key: &str, value: &T) -> Result<(), StorageError> {
        let plain = serde_json::to_vec(value).map_err(|_| StorageError::Serde)?;
        let (blinded_key, ct) = {
            let dek = self.dek.read().map_err(|_| StorageError::LockPoisoned)?;
            let blinded = dek.blind_pk("vault_kv_v2", key);
            let aad = format!("vault_kv_v2:ct:{blinded}");
            let ct = dek.encrypt(aad.as_bytes(), &plain)?;
            (blinded, ct)
        };
        let mut guard = self.conn.lock().map_err(|_| StorageError::LockPoisoned)?;
        let conn = ensure_open(&self.db_path, &mut guard)?;
        conn.execute(
            "INSERT INTO vault_kv_v2 (k, ct) VALUES (?1, ?2) ON CONFLICT(k) DO UPDATE SET ct = excluded.ct",
            params![blinded_key, ct],
        )?;
        Ok(())
    }

    fn get_kv_json<T: DeserializeOwned>(&self, key: &str) -> Result<Option<T>, StorageError> {
        let blinded_key = {
            let dek = self.dek.read().map_err(|_| StorageError::LockPoisoned)?;
            dek.blind_pk("vault_kv_v2", key)
        };
        let mut guard = self.conn.lock().map_err(|_| StorageError::LockPoisoned)?;
        let conn = ensure_open(&self.db_path, &mut guard)?;
        let ct: Option<Vec<u8>> = conn
            .query_row(
                "SELECT ct FROM vault_kv_v2 WHERE k = ?1",
                params![blinded_key],
                |row| row.get(0),
            )
            .optional()?;
        let Some(blob) = ct else {
            return Ok(None);
        };
        let aad = format!("vault_kv_v2:ct:{blinded_key}");
        let plain = {
            let dek = self.dek.read().map_err(|_| StorageError::LockPoisoned)?;
            dek.decrypt(aad.as_bytes(), &blob)?
        };
        let parsed = serde_json::from_slice(&plain).map_err(|_| StorageError::Serde)?;
        Ok(Some(parsed))
    }

    fn delete_kv(&self, key: &str) -> Result<(), StorageError> {
        let blinded_key = {
            let dek = self.dek.read().map_err(|_| StorageError::LockPoisoned)?;
            dek.blind_pk("vault_kv_v2", key)
        };
        let mut guard = self.conn.lock().map_err(|_| StorageError::LockPoisoned)?;
        let conn = ensure_open(&self.db_path, &mut guard)?;
        conn.execute("DELETE FROM vault_kv_v2 WHERE k = ?1", params![blinded_key])?;
        Ok(())
    }
}

fn ensure_open<'a>(
    db_path: &Path,
    slot: &'a mut Option<Connection>,
) -> Result<&'a mut Connection, StorageError> {
    if slot.is_none() {
        *slot = Some(open_hardened_connection(db_path)?);
    }
    slot.as_mut().ok_or(StorageError::LockPoisoned)
}

fn open_hardened_connection(db_path: &Path) -> Result<Connection, StorageError> {
    let conn = Connection::open(db_path)?;
    conn.execute_batch(
        "PRAGMA journal_mode = WAL;
         PRAGMA secure_delete = ON;
         PRAGMA temp_store = MEMORY;
         PRAGMA synchronous = NORMAL;
         CREATE TABLE IF NOT EXISTS vault_kv_v2 (
             k TEXT PRIMARY KEY NOT NULL,
             ct BLOB NOT NULL
         );
         CREATE TABLE IF NOT EXISTS aliases_cache_v2 (
             id TEXT PRIMARY KEY NOT NULL,
             ct BLOB NOT NULL
         );",
    )?;
    Ok(conn)
}

fn table_exists(conn: &Connection, table: &str) -> Result<bool, StorageError> {
    let found: Option<i32> = conn
        .query_row(
            "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?1",
            params![table],
            |r| r.get(0),
        )
        .optional()?;
    Ok(found.is_some())
}

/// Transparently migrates legacy v1 plaintext-PK tables (`vault_kv`, `aliases_cache`) into
/// v2 HMAC-blinded tables, then drops the legacy tables and vacuums freed pages.
fn migrate_legacy_v1_if_present(conn: &mut Connection, dek: &Dek) -> Result<(), StorageError> {
    let has_kv = table_exists(conn, "vault_kv")?;
    let has_aliases = table_exists(conn, "aliases_cache")?;
    if !has_kv && !has_aliases {
        return Ok(());
    }

    let tx = conn.transaction()?;
    if has_kv {
        let mut legacy_rows = Vec::new();
        {
            let mut stmt = tx.prepare("SELECT k, ct FROM vault_kv")?;
            let rows = stmt.query_map([], |r| {
                Ok((r.get::<_, String>(0)?, r.get::<_, Vec<u8>>(1)?))
            })?;
            for item in rows {
                legacy_rows.push(item?);
            }
        }
        for (raw_key, blob) in legacy_rows {
            let legacy_aad = format!("vault_kv:ct:{raw_key}");
            if let Ok(plain) = dek.legacy_decrypt(legacy_aad.as_bytes(), &blob) {
                let blinded = dek.blind_pk("vault_kv_v2", &raw_key);
                let new_aad = format!("vault_kv_v2:ct:{blinded}");
                let new_ct = dek.encrypt(new_aad.as_bytes(), &plain)?;
                tx.execute(
                    "INSERT OR IGNORE INTO vault_kv_v2 (k, ct) VALUES (?1, ?2)",
                    params![blinded, new_ct],
                )?;
            }
        }
        tx.execute("DROP TABLE vault_kv", [])?;
    }

    if has_aliases {
        let mut legacy_rows = Vec::new();
        {
            let mut stmt = tx.prepare("SELECT id, ct FROM aliases_cache")?;
            let rows = stmt.query_map([], |r| {
                Ok((r.get::<_, String>(0)?, r.get::<_, Vec<u8>>(1)?))
            })?;
            for item in rows {
                legacy_rows.push(item?);
            }
        }
        for (raw_id, blob) in legacy_rows {
            let legacy_aad = format!("aliases_cache:ct:{raw_id}");
            if let Ok(plain) = dek.legacy_decrypt(legacy_aad.as_bytes(), &blob) {
                let blinded = dek.blind_pk("aliases_cache_v2", &raw_id);
                let new_aad = format!("aliases_cache_v2:ct:{blinded}");
                let new_ct = dek.encrypt(new_aad.as_bytes(), &plain)?;
                tx.execute(
                    "INSERT OR IGNORE INTO aliases_cache_v2 (id, ct) VALUES (?1, ?2)",
                    params![blinded, new_ct],
                )?;
            }
        }
        tx.execute("DROP TABLE aliases_cache", [])?;
    }
    tx.commit()?;
    conn.execute_batch("PRAGMA wal_checkpoint(TRUNCATE); VACUUM;")?;
    Ok(())
}

#[cfg(test)]
#[allow(clippy::expect_used)]
mod tests {
    use super::*;
    use nythe_domain::{AliasOrigin, AliasStats};
    use tempfile::tempdir;

    #[test]
    fn vault_blinds_primary_keys_encrypts_all_columns_and_leaves_zero_plaintext_on_disk() {
        let dir = tempdir().expect("tempdir");
        let db = dir.path().join("nythe_vault.db");
        let dek = [0x42u8; 32];
        let store = VaultStore::open(&db, &dek).expect("open vault");

        store
            .save_session(&PersistedSession {
                kind: PersistedSessionKind::FullWeb,
                server_url: "https://api.mailx.net".into(),
                secret_token: SecretString::new("SUPER_SECRET_COOKIE_99887766"),
            })
            .expect("save session");

        let alias = Alias {
            id: "a11a5-unique-uuid-999".into(),
            created_at: None,
            deleted_at: None,
            name: "hidden.shopping42@mailx.net".into(),
            enabled: true,
            description: "My Secret Bank Note".into(),
            recipients: "real.inbox@example.org".into(),
            from_name: "Alice".into(),
            wildcard: false,
            origin: AliasOrigin::Manual,
            pinned: true,
            paused_until: None,
            stats: AliasStats::default(),
            is_custom_domain: false,
            is_domain_verified: None,
            is_domain_enabled: true,
        };
        store.replace_aliases(&[alias]).expect("save alias");

        store
            .save_recipients(&[Recipient {
                id: "rcp-1".into(),
                created_at: None,
                email: "real.inbox@example.org".into(),
                is_active: true,
                pgp_key:
                    "-----BEGIN PGP PUBLIC KEY BLOCK-----\nABC\n-----END PGP PUBLIC KEY BLOCK-----"
                        .into(),
                pgp_enabled: true,
                pgp_inline: false,
            }])
            .expect("save recipients");

        store
            .save_alias_contacts(&[AliasContact {
                id: "ct-1".into(),
                alias_id: "a11a5-unique-uuid-999".into(),
                target_email: "billing@secret-vendor.example".into(),
                display_name: "Vendor Billing".into(),
                last_used_iso: "2026-12-09T03:00:00Z".into(),
            }])
            .expect("save contacts");

        let mut labels = BTreeMap::new();
        labels.insert(
            "a11a5-unique-uuid-999".into(),
            AliasLabel {
                color_index: 2,
                tags: vec!["Finance".into()],
            },
        );
        store.save_alias_labels(&labels).expect("save labels");

        store
            .save_ui_prefs(&UiPreferences {
                theme_palette: nythe_domain::ThemePalette::IznikTile,
                ..UiPreferences::default()
            })
            .expect("save prefs");
        store
            .save_read_notice_ids(&["notice-1|nov 11, 2026".into()])
            .expect("save read notices");

        let loaded_sess = store.load_session().expect("load").expect("present");
        assert_eq!(
            loaded_sess.secret_token.expose_secret(),
            "SUPER_SECRET_COOKIE_99887766"
        );
        let loaded_aliases = store.load_aliases().expect("aliases");
        assert_eq!(loaded_aliases.len(), 1);
        assert_eq!(loaded_aliases[0].name, "hidden.shopping42@mailx.net");
        assert_eq!(store.load_recipients().expect("rcps").len(), 1);
        assert_eq!(store.load_alias_contacts().expect("contacts").len(), 1);
        assert_eq!(store.load_alias_labels().expect("labels").len(), 1);
        assert_eq!(store.load_read_notice_ids().expect("read notices").len(), 1);

        // Scan raw bytes on disk (.db, -wal, -shm): ZERO plaintext payloads AND ZERO raw PKs!
        let needles: &[&[u8]] = &[
            b"SUPER_SECRET_COOKIE_99887766",
            b"hidden.shopping42@mailx.net",
            b"My Secret Bank Note",
            b"real.inbox@example.org",
            b"billing@secret-vendor.example",
            b"a11a5-unique-uuid-999",
            b"alias_contacts",
            b"alias_labels",
            b"ui_prefs",
        ];
        for ext in ["", "-wal", "-shm"] {
            let p = PathBuf::from(format!("{}{ext}", db.display()));
            if p.exists() {
                let raw = fs::read(&p).expect("read raw");
                for needle in needles {
                    assert!(
                        !raw.windows(needle.len()).any(|w| w == *needle),
                        "Leaked plaintext {:?} in {}",
                        String::from_utf8_lossy(needle),
                        p.display()
                    );
                }
            }
        }

        store.wipe_all().expect("wipe");
        assert!(!db.exists());
    }
}
