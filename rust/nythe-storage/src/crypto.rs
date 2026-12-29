use chacha20poly1305::aead::{Aead, KeyInit, Payload};
use chacha20poly1305::{XChaCha20Poly1305, XNonce};
use rand_core::{OsRng, TryRngCore};
use ring::{hkdf, hmac};
use zeroize::Zeroizing;

use crate::vault::StorageError;

pub const DEK_LEN: usize = 32;
const NONCE_LEN: usize = 24;
const HKDF_SALT: &[u8] = b"nythe-vault-v2-kdf-salt";
const INFO_AEAD: &[u8] = b"nythe-vault-v2-aead";
const INFO_PK_MAC: &[u8] = b"nythe-vault-v2-pk-mac";

struct DerivedKeyType;

impl hkdf::KeyType for DerivedKeyType {
    fn len(&self) -> usize {
        DEK_LEN
    }
}

/// Hardware-unwrapped 32-byte master DEK expanded via HKDF-SHA256 into independent
/// AEAD (`k_aead`) and primary-key blinding (`k_pk_mac`) subkeys, all zeroized on drop.
/// Retains `legacy_raw` exclusively for transparent one-shot v1 -> v2 vault migration.
pub struct Dek {
    legacy_raw: Zeroizing<[u8; DEK_LEN]>,
    k_aead: Zeroizing<[u8; DEK_LEN]>,
    k_pk_mac: Zeroizing<[u8; DEK_LEN]>,
}

impl Dek {
    pub fn from_slice(raw: &[u8]) -> Result<Self, StorageError> {
        let arr: [u8; DEK_LEN] = raw.try_into().map_err(|_| StorageError::InvalidDekLength)?;
        let salt = hkdf::Salt::new(hkdf::HKDF_SHA256, HKDF_SALT);
        let prk = salt.extract(&arr);

        let k_aead = expand_subkey(&prk, INFO_AEAD)?;
        let k_pk_mac = expand_subkey(&prk, INFO_PK_MAC)?;

        Ok(Self {
            legacy_raw: Zeroizing::new(arr),
            k_aead,
            k_pk_mac,
        })
    }

    /// Computes a deterministic blinded hex primary key via `HMAC-SHA256(k_pk_mac, namespace || 0x1F || raw_id)`
    /// so key names (`"session"`, `"alias_contacts"`, alias UUIDs) never appear in plaintext on disk.
    pub fn blind_pk(&self, namespace: &str, raw_id: &str) -> String {
        let key = hmac::Key::new(hmac::HMAC_SHA256, &*self.k_pk_mac);
        let mut ctx = hmac::Context::with_key(&key);
        ctx.update(namespace.as_bytes());
        ctx.update(&[0x1F]);
        ctx.update(raw_id.as_bytes());
        let tag = ctx.sign();
        hex_encode(tag.as_ref())
    }

    pub fn encrypt(&self, aad: &[u8], plaintext: &[u8]) -> Result<Vec<u8>, StorageError> {
        encrypt_with_key(&self.k_aead, aad, plaintext)
    }

    pub fn decrypt(&self, aad: &[u8], blob: &[u8]) -> Result<Vec<u8>, StorageError> {
        decrypt_with_key(&self.k_aead, aad, blob)
    }

    /// One-shot migration helper decrypting v1 rows encrypted directly under the raw DEK.
    pub fn legacy_decrypt(&self, aad: &[u8], blob: &[u8]) -> Result<Vec<u8>, StorageError> {
        decrypt_with_key(&self.legacy_raw, aad, blob)
    }
}

pub(crate) fn encrypt_with_key(
    key: &[u8; DEK_LEN],
    aad: &[u8],
    plaintext: &[u8],
) -> Result<Vec<u8>, StorageError> {
    let cipher = XChaCha20Poly1305::new(key.into());
    let mut nonce_bytes = [0u8; NONCE_LEN];
    OsRng
        .try_fill_bytes(&mut nonce_bytes)
        .map_err(|_| StorageError::CryptoFailure)?;
    let nonce = XNonce::from(nonce_bytes);
    let ct = cipher
        .encrypt(
            &nonce,
            Payload {
                msg: plaintext,
                aad,
            },
        )
        .map_err(|_| StorageError::CryptoFailure)?;
    let mut out = Vec::with_capacity(NONCE_LEN + ct.len());
    out.extend_from_slice(&nonce_bytes);
    out.extend_from_slice(&ct);
    Ok(out)
}

pub(crate) fn decrypt_with_key(
    key: &[u8; DEK_LEN],
    aad: &[u8],
    blob: &[u8],
) -> Result<Vec<u8>, StorageError> {
    if blob.len() <= NONCE_LEN {
        return Err(StorageError::CryptoFailure);
    }
    let (nonce_bytes, ct) = blob.split_at(NONCE_LEN);
    let cipher = XChaCha20Poly1305::new(key.into());
    let nonce = XNonce::try_from(nonce_bytes).map_err(|_| StorageError::CryptoFailure)?;
    cipher
        .decrypt(&nonce, Payload { msg: ct, aad })
        .map_err(|_| StorageError::CryptoFailure)
}

fn expand_subkey(prk: &hkdf::Prk, info: &[u8]) -> Result<Zeroizing<[u8; DEK_LEN]>, StorageError> {
    let info_slice = [info];
    let okm = prk
        .expand(&info_slice, DerivedKeyType)
        .map_err(|_| StorageError::CryptoFailure)?;
    let mut out = Zeroizing::new([0u8; DEK_LEN]);
    okm.fill(&mut *out)
        .map_err(|_| StorageError::CryptoFailure)?;
    Ok(out)
}

fn hex_encode(bytes: &[u8]) -> String {
    const HEX: &[u8; 16] = b"0123456789abcdef";
    let mut out = String::with_capacity(bytes.len() * 2);
    for &b in bytes {
        out.push(HEX[(b >> 4) as usize] as char);
        out.push(HEX[(b & 0x0F) as usize] as char);
    }
    out
}
