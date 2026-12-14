use std::fs;
use std::path::{Path, PathBuf};

use base64::Engine;
use chacha20poly1305::aead::{Aead, KeyInit};
use chacha20poly1305::{ChaCha20Poly1305, Nonce};
use chrono::{DateTime, Utc};
use rand::RngCore;
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};
use thiserror::Error;
use uuid::Uuid;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub enum JournalStatus {
    Pending,
    Success,
    Failed,
}

/// Local transaction entry persisted on device.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct TransactionRecord {
    pub id: Uuid,
    pub recipient: String,
    pub amount_paise: u64,
    pub status: JournalStatus,
    pub created_at: DateTime<Utc>,
    pub network_message: Option<String>,
}

impl TransactionRecord {
    pub fn success(recipient: impl Into<String>, amount_paise: u64) -> Self {
        Self {
            id: Uuid::new_v4(),
            recipient: recipient.into(),
            amount_paise,
            status: JournalStatus::Success,
            created_at: Utc::now(),
            network_message: None,
        }
    }
}

#[derive(Debug, Error)]
pub enum JournalError {
    #[error("io error: {0}")]
    Io(#[from] std::io::Error),
    #[error("json error: {0}")]
    Json(#[from] serde_json::Error),
    #[error("encryption failed")]
    Encryption,
    #[error("decryption failed")]
    Decryption,
    #[error("invalid journal format")]
    InvalidFormat,
}

/// Filesystem-backed encrypted journal using a passphrase-derived key.
#[derive(Debug, Clone)]
pub struct EncryptedJournal {
    path: PathBuf,
    key: [u8; 32],
}

impl EncryptedJournal {
    /// Create a journal at `path` using a passphrase-derived symmetric key.
    pub fn new(path: impl Into<PathBuf>, passphrase: &str) -> Self {
        let key = derive_key(passphrase);
        Self {
            path: path.into(),
            key,
        }
    }

    pub fn path(&self) -> &Path {
        &self.path
    }

    pub fn append(&self, record: TransactionRecord) -> Result<(), JournalError> {
        let mut records = if self.path.exists() {
            self.read_all()?
        } else {
            Vec::new()
        };
        records.push(record);
        self.write_all(&records)
    }

    pub fn write_all(&self, records: &[TransactionRecord]) -> Result<(), JournalError> {
        if let Some(parent) = self.path.parent() {
            fs::create_dir_all(parent)?;
        }

        let json = serde_json::to_vec(records)?;
        let encrypted = encrypt(&json, &self.key)?;
        let payload = base64::engine::general_purpose::STANDARD.encode(encrypted);
        fs::write(&self.path, payload)?;
        Ok(())
    }

    pub fn read_all(&self) -> Result<Vec<TransactionRecord>, JournalError> {
        if !self.path.exists() {
            return Ok(Vec::new());
        }

        let payload = fs::read_to_string(&self.path)?;
        let encrypted = base64::engine::general_purpose::STANDARD
            .decode(payload.trim())
            .map_err(|_| JournalError::InvalidFormat)?;

        let plain = decrypt(&encrypted, &self.key)?;
        let records = serde_json::from_slice::<Vec<TransactionRecord>>(&plain)?;
        Ok(records)
    }
}

fn derive_key(passphrase: &str) -> [u8; 32] {
    let mut hasher = Sha256::new();
    hasher.update(passphrase.as_bytes());
    let output = hasher.finalize();
    let mut key = [0u8; 32];
    key.copy_from_slice(&output[..32]);
    key
}

fn encrypt(plaintext: &[u8], key_bytes: &[u8; 32]) -> Result<Vec<u8>, JournalError> {
    let cipher = ChaCha20Poly1305::new(key_bytes.into());
    let mut nonce = [0u8; 12];
    rand::rngs::OsRng.fill_bytes(&mut nonce);

    let ciphertext = cipher
        .encrypt(Nonce::from_slice(&nonce), plaintext)
        .map_err(|_| JournalError::Encryption)?;

    let mut packed = Vec::with_capacity(nonce.len() + ciphertext.len());
    packed.extend_from_slice(&nonce);
    packed.extend_from_slice(&ciphertext);
    Ok(packed)
}

fn decrypt(packed: &[u8], key_bytes: &[u8; 32]) -> Result<Vec<u8>, JournalError> {
    if packed.len() < 13 {
        return Err(JournalError::InvalidFormat);
    }

    let (nonce, ciphertext) = packed.split_at(12);
    let cipher = ChaCha20Poly1305::new(key_bytes.into());
    cipher
        .decrypt(Nonce::from_slice(nonce), ciphertext)
        .map_err(|_| JournalError::Decryption)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn round_trip_encrypt_and_read() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("journal.enc");
        let journal = EncryptedJournal::new(&path, "test-passphrase");

        journal
            .append(TransactionRecord::success("alice@upi", 5000))
            .unwrap();
        journal
            .append(TransactionRecord::success("9876543210", 1200))
            .unwrap();

        let records = journal.read_all().unwrap();
        assert_eq!(records.len(), 2);
        assert_eq!(records[0].recipient, "alice@upi");
        assert_eq!(records[1].amount_paise, 1200);
    }

    #[test]
    fn wrong_key_cannot_decrypt() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("journal.enc");

        let writer = EncryptedJournal::new(&path, "correct");
        writer
            .append(TransactionRecord::success("alice@upi", 999))
            .unwrap();

        let reader = EncryptedJournal::new(&path, "wrong");
        assert!(reader.read_all().is_err());
    }
}
