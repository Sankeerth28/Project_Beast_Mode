# PROJECT BEAST MODE — Backup Cryptography & Local Data Security Architecture

**Last Updated:** Phase 5.6 (2026-12-07)  
**Implementation Files:** `app/src/main/java/com/example/data/backup/EncryptedBackupCrypto.kt`, `app/src/main/java/com/example/data/backup/BackupExportManager.kt`

---

## 1. Threat Model & Honest Security Boundaries

Project Beast Mode is an **offline-first, single-device personal fitness app**. Security claims are intentionally conservative and transparent:

1. **What Encrypted Backups Protect Against:**
   - Accidental plaintext exposure of exported backup files stored in Downloads, Google Drive, cloud drives, messaging apps, or shared computers.
   - Tampering or silent corruption of encrypted backup files (authenticated encryption rejects any modified byte in ciphertext or header parameters).
2. **What Encrypted Backups and Biometric Lock Do NOT Do (Honest Disclosures):**
   - **Local Room SQLite Storage:** On-device Room database (`beast_mode.db`) relies on Android app-sandbox isolation and device full-disk/file-based encryption (FBE), **not** an additional SQLCipher database encryption layer.
   - **Biometric Lock:** System `BiometricPrompt` provides **UI-level access control** when opening or resuming the app. It does not encrypt the underlying SQLite database.
   - **Previously Exported Files:** Deleting data inside the app (including one-tap Women's Health deletion) wipes only the app's local database; it **cannot** remotely delete plaintext or encrypted backup files you previously exported to external storage or cloud folders.
   - **Password Recovery:** Encrypted backup passwords are **never** stored on device or sent anywhere. If you forget the password to an encrypted backup, that file cannot be decrypted.

---

## 2. Authenticated Encrypted Backup Specification (`BEAST_ENCRYPTED_BACKUP` v1)

Implemented exclusively using established Android JCA cryptographic primitives (zero custom algorithms):

| Parameter | Specification |
|---|---|
| Format Identifier | `"BEAST_ENCRYPTED_BACKUP"` |
| Crypto Envelope Version | `1` |
| Key Derivation Function (KDF) | `PBKDF2WithHmacSHA256` |
| KDF Salt | `16 bytes` (128-bit), freshly generated per export via `java.security.SecureRandom` |
| KDF Iteration Count | `210,000` default (accepted valid range `100,000..1,000,000`) |
| Derived Symmetric Key | `256-bit` AES key (`SecretKeySpec`), zeroized (`fill(0)`) in `finally` block; `PBEKeySpec.clearPassword()` called immediately |
| Cipher & Mode | `AES/GCM/NoPadding` (Authenticated Encryption with Associated Data) |
| Nonce / IV | `12 bytes` (96-bit), freshly generated per export via `java.security.SecureRandom` |
| Authentication Tag | `128-bit` GCM tag |
| Associated Authenticated Data (AAD) | UTF-8 string `"BEAST_ENCRYPTED_BACKUP|<cryptoVersion>|<kdf>|<iterations>|<cipher>"` — binds all envelope metadata so header tampering fails GCM tag verification |
| Pre-Encryption Compression | In-memory `GZIPOutputStream` (reduces export size with **zero** plaintext temp files written to disk) |
| Minimum Password Policy | At least `8` characters (`EncryptedBackupCrypto.MIN_PASSWORD_LENGTH`) |
| Binary Encoding | RFC 4648 Base64 (`saltB64`, `ivB64`, `ciphertextB64`) |

### Envelope JSON Schema (`.beastenc.json`)
```json
{
  "format": "BEAST_ENCRYPTED_BACKUP",
  "cryptoVersion": 1,
  "kdf": "PBKDF2WithHmacSHA256",
  "iterations": 210000,
  "cipher": "AES/GCM/NoPadding",
  "compression": "GZIP",
  "saltB64": "<base64-16-bytes>",
  "ivB64": "<base64-12-bytes>",
  "ciphertextB64": "<base64-gcm-ciphertext-and-16-byte-tag>"
}
```

---

## 3. Atomic Restore & Failure Rollback Flow

`BackupExportManager.restoreEncryptedBackupAtomic(...)` executes in strict sequence:
1. Parses and validates envelope header fields (`format`, `cryptoVersion`, `kdf`, `cipher`, `iterations`, salt/IV/ciphertext lengths).
2. Derives the 256-bit AES key via `PBKDF2WithHmacSHA256` and decrypts + verifies the 128-bit GCM authentication tag over both AAD and ciphertext **in memory**.
3. If the password is wrong, the ciphertext was modified, or the header (`iterations`, `kdf`, etc.) was tampered with, `AEADBadTagException` is caught and an error is returned **before touching Room**.
4. Only after authenticated decryption and JSON schema validation succeed does `restoreBackupJson(...)` apply all table restores inside a Room `withTransaction { ... }` block. Any unexpected error rolls back the entire transaction atomically.

---

## 4. Default Exclusion of Sensitive Women's Health Data

- All ordinary plaintext JSON exports (`exportFullBackupJson`), ZIP archives (`exportCompleteZipArchive`), and encrypted exports (`exportEncryptedBackup`) default to **`includeSensitiveWomensHealth = false`**.
- When `includeSensitiveWomensHealth = false`:
  - `menstrualCycles`, `wellnessSymptomLogs`, and `womensWellnessPreferences` are completely omitted from the payload.
  - `includesSensitiveWomensHealth` is explicitly recorded as `false`.
- Users must explicitly toggle opt-in inclusion to include Women's Health records, and the UI recommends using an **Encrypted Backup** whenever sensitive health records are included.

---

## 5. Automated Security Test Coverage

Verified in `Phase56FriendsBetaUnitTest` and `Phase56SecurityAndUiRobolectricTest`:
- Unique random salt and IV across repeated encryptions of identical plaintext.
- Zero plaintext leakage in encrypted envelope output.
- Weak password (`<8` chars) and empty password rejection.
- Wrong password rejection leaving existing Room database 100% intact.
- Ciphertext bit-flip tampering rejected by GCM tag leaving Room database 100% intact.
- Header AAD tampering (`iterations` modified) rejected by GCM tag leaving Room database 100% intact.
- Full-database encrypted round-trip restore preserving workouts, personalization, manual macro overrides, and opted-in menstrual records.
- Default exclusion of sensitive Women's Health records from ordinary exports.
