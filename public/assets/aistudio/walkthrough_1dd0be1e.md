# Security Summary

**Reviewed Files**: 28  
**Issues Resolved**: 11

### Issues Resolved
| Area | File | Line | What Was Happening | Impact | Status | How It Was Fixed |
|---|---|---|---|---|---|---|
| Cloud Cross-Tenant Access & Member Escalation | `firestore.rules` | 32 | Subcollections validated `memberUids` inside the child document without checking membership in the parent `/spaces/{spaceId}` document on creates and updates, and collaborators could edit `memberUids`. | High | Fixed | Added `isParentSpaceMember(spaceId)` and `isParentSpaceOwner(spaceId)` checks across both `create` and `update` rules, restricted `memberUids` edits to the owner (`canManageSubdocMemberUids()`), and enforced strict field, version, and invite status validation. |
| Plaintext Private Contacts & Sensitive Notes in Local Storage | `app/src/main/java/com/example/data/local/LocalEntities.kt` | 151 | Private contact fields plus personal birth/death dates, notes, memory stories/URIs, and lending notes were saved unencrypted in Room SQLite. | High | Fixed | Encrypted sensitive fields across `CachedPrivateContactEntity`, `CachedPersonEntity`, `CachedMemoryEntity`, and `CachedLendingRecordEntity` via `LocalCryptoHelper` (Android Keystore AES-256-GCM) with legacy row compatibility. |
| Cloud Data Retained After Sign-Out | `app/src/main/java/com/example/data/repository/FamilyRepository.kt` | 283 | Signing out cleared Firebase Auth state without purging previously synced cloud family data from the local Room database. | High | Fixed | Added `clearCloudCacheOnSignOut()` invoked on sign-out and `wipeAllLocalVaultData()` invoked on PIN reset to clear cached Room tables and sync queues cleanly. |
| Missing App-Level Access Gate & Brute-Force Lockout | `app/src/main/java/com/example/MainActivity.kt` | 64 | Reopening the app or leaving it in the background lacked an opt-in PIN lock gate, leaving locally cached data accessible on an unlocked phone. | High | Fixed | Added `AppLockScreen` gated by DataStore-backed PBKDF2-HMAC-SHA256 salted PIN hashing (120,000 iterations, constant-time `MessageDigest.isEqual`), auto-locking on `ON_STOP`, exponential lockout backoff after 5 bad guesses, and an emergency local vault wipe reset option. |
| Unencrypted JSON Backup Exports & Unbounded Imports | `app/src/main/java/com/example/data/local/BackupManager.kt` | 340 | Backup exports were always plaintext JSON and imports lacked size/count limits or URI sanitization. | High | Fixed | Added AES-256-GCM passphrase-sealed export/import (`RELATE_ME_ENCRYPTED_BACKUP_V1`, 120k PBKDF2 iterations), 2 MB JSON cap, per-collection limits, and `SecuritySanitizer.sanitizeMediaUri()` / BiDi character stripping. |
| Low-Entropy & Auto-Exposed Invite Codes | `app/src/main/java/com/example/data/repository/FamilyRepository.kt` | 1996 | Invitation secrets lacked a dedicated high-entropy token generator and were shown unmasked in UI banners and dialogs. | Medium | Fixed | Switched token generation to `LocalCryptoHelper.generateSecureToken(20)` backed by `SecureRandom`, stored only its SHA-256 hash (`tokenHash`) in Firestore, and masked invite secrets by default with tap-to-reveal. |
| PII & Auth Error Exposure in Release Logs | `app/src/main/java/com/example/core/FirestoreErrorHandler.kt` | 32 | Full UID/email strings and detailed Firestore/Credential Manager exception payloads could be emitted to logs. | Medium | Fixed | Suppressed detailed diagnostics outside `BuildConfig.DEBUG`, stripped `Log.v`/`d`/`i` calls in ProGuard Release config, and redacted UIDs and emails via `SecuritySanitizer`. |
| Prompt Injection & Unbounded AI Tokens | `app/src/main/java/com/example/domain/ai/RelativeDescriptionParser.kt` | 90 | Natural-language sentences were embedded directly into prompts without isolation markers and token extraction lacked a separate filtering helper. | Medium | Fixed | Sanitized and capped input text, wrapped user sentences inside `<user_sentence>...</user_sentence>` data boundaries, and filtered output steps through `sanitizeChainTokens()` with an 8-hop cap. |
| Device Backup, Cleartext Traffic, Intent Extras & Screen Privacy | `app/src/main/AndroidManifest.xml` | 10 | App backups were enabled, cleartext traffic was not blocked explicitly, release extras could enter unvalidated, and users had no screenshot shield toggle. | Medium | Fixed | Disabled Android auto-backup (`android:allowBackup="false"`), enforced HTTPS-only network security config, enabled Release R8 minification, stripped unexpected intent extras in `!BuildConfig.DEBUG`, validated App Check debug tokens, and added an opt-in **Screen Privacy Shield** (`FLAG_SECURE`). |

### Safeguards Verified
| Area | File | How It's Protected |
|---|---|---|
| Cloud Database Rules | `firestore.rules` | Deployed rules enforce authentication, path-ID syntax (`isValidId`), parent space membership on create & update, field allowlists, safe media URIs, monotonic versions, and owner-only invite management. |
| Cryptography, PIN & Hashing | `app/src/main/java/com/example/core/LocalCryptoHelper.kt` | Uses Android Keystore AES-256-GCM with unique 12-byte random IVs per encryption, salted PBKDF2-HMAC-SHA256 (120k iterations) with constant-time verification for PINs, passphrase-sealed backup envelopes, `SecureRandom` invite tokens, and SHA-256 digests. |
| App Access Gate & Emergency Reset | `app/src/main/java/com/example/ui/screens/AppLockScreen.kt` | Enforces opt-in PIN entry on cold start and background resume (`ON_STOP`), applies exponential brute-force cooldown after 5 failed attempts, and supports verified emergency vault wipe. |
| Input & URI Sanitization | `app/src/main/java/com/example/core/SecuritySanitizer.kt` | Rejects `file://`, `http://`, `javascript:`, `data:`, `intent:`, and `..` path traversal; removes control/BiDi characters; validates IDs, roles, emails, and debug tokens. |
| Network & App Hardening | `app/src/main/res/xml/network_security_config.xml` | Blocks cleartext HTTP traffic at the platform level and pairs with Release ProGuard/R8 stripping of `Log.v`/`d`/`i` and Release intent-extra sanitization. |
| Sign-In & App Check | `app/src/main/java/com/example/ui/auth/GoogleSignInHelper.kt` | Uses Jetpack Credential Manager with Google ID tokens and validates App Check debug extras in `AppCheckInit.kt`. |

---

## PoC Verification

### 1. Cross-Tenant Cloud Write & Member-List Escalation
#### Summary
| Field | Value |
|---|---|
| Issue Type | Cross-Tenant Authorization Bypass & Privilege Escalation |
| Impact | High |
| Affected File | `firestore.rules:32-46` |
| Test Scenario | A signed-in user outside `/spaces/{spaceId}` attempts to create a forged document under `/spaces/{spaceId}/persons/{personId}` naming themselves in `memberUids`, or an existing collaborator attempts to add an unauthorized UID to `memberUids`. |

#### How It Was Fixed
Subcollection `create` rules now require `isParentSpaceMember(spaceId)` (verified directly against the parent `/spaces/{spaceId}` document) and `update` rules require `canManageSubdocMemberUids()` so only `ownerId` can alter `memberUids`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Forged `create` or `update` reaches `match /persons/{personId}` (`firestore.rules:327-342`) | Enters rule evaluation |
| 2 | `create` invokes `isParentSpaceMember(spaceId)` (`firestore.rules:32-36`), reading the parent space's `memberUids`; `update` invokes `canManageSubdocMemberUids()` (`firestore.rules:43-46`) | Rejects caller UID missing from parent space or collaborator modifying `memberUids` |
| 3 | Request returns `PERMISSION_DENIED` (verified by `firestore.test.js` rule definitions and deployed via `deploy_firebase`) | **Handled Safely** |

#### Conclusion
**Fix Verified** - Attackers cannot inject documents into another user's space or escalate membership lists on shared records.

---

### 2. Local SQLite Exposure of Private Contacts
#### Summary
| Field | Value |
|---|---|
| Issue Type | Unencrypted Local Sensitive Data Storage |
| Impact | High |
| Affected File | `app/src/main/java/com/example/data/local/LocalEntities.kt:200` |
| Test Scenario | Persisting `PersonPrivateContact(phone = "+91 98765 43210", email = "aunt@example.com", privateNotes = "Medical info")` into `CachedPrivateContactEntity` and inspecting raw stored columns and tampered ciphertext decryption. |

#### How It Was Fixed
`CachedPrivateContactEntity.fromDomain()` encrypts `phone`, `email`, and `privateNotes` using `LocalCryptoHelper.encrypt()` (AES-256-GCM with fresh 12-byte IVs prefixed with `enc:v1:`) before Room stores the row.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | `CachedPrivateContactEntity.fromDomain()` (`LocalEntities.kt:200-207`) sanitizes and passes values to `LocalCryptoHelper.encrypt()` | Generates 12-byte IV & AES-256-GCM tag |
| 2 | Raw Room fields start with `enc:v1:` and contain no plaintext phone/email/notes | Plaintext absent from SQLite columns |
| 3 | Verified in `SecurityHardeningTest` (`./gradlew :app:testDebugUnitTest`): plaintext never appears in entity strings and tampered bytes fail AEAD tag verification (`decryptStrict` failure) | **Handled Safely** |

#### Conclusion
**Fix Verified** - Sensitive personal contact fields are encrypted and integrity-protected before touching local SQLite storage.

---

### 3. Malicious URIs & Oversized JSON in Backup Imports
#### Summary
| Field | Value |
|---|---|
| Issue Type | Unsafe URI Scheme Injection & Resource Exhaustion |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/data/local/BackupManager.kt:340` |
| Test Scenario | Importing either a JSON payload larger than `2_000_000` bytes or a backup record containing `photoUri = "javascript:alert(1)"`, `voiceNoteUri = "file:///etc/passwd"`, and BiDi override characters (`\u202E`). |

#### How It Was Fixed
`BackupManager.parseAndPreviewImport()` enforces a 2 MB size limit and per-collection batch limits upfront, then passes every imported string, ID, enum, and media URI through `SecuritySanitizer`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Payload enters `parseAndPreviewImport()` (`BackupManager.kt:340`) | Oversized payload > 2 MB immediately returns `Result.failure` |
| 2 | Valid-sized records pass `photoUri` and `voiceNoteUri` into `SecuritySanitizer.sanitizeMediaUri()` (`BackupManager.kt:384`, `SecuritySanitizer.kt:20-52`) | Non-`content://`/non-`https://` schemes (`javascript:`, `file://`, `..`) return `""` |
| 3 | Verified in `SecurityHardeningTest` (`./gradlew :app:testDebugUnitTest`): oversized JSON fails safely, disallowed URIs become empty, and BiDi overrides are stripped | **Handled Safely** |

#### Conclusion
**Fix Verified** - Oversized backups cannot exhaust memory and unsafe URIs or spoofed BiDi text cannot enter state or image loaders.

---

### 4. Prompt Injection & Out-of-Allowlist AI Relationship Chains
#### Summary
| Field | Value |
|---|---|
| Issue Type | Untrusted Input Delimiter Escape & Unvalidated Model Output |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/domain/ai/RelativeDescriptionParser.kt:90` |
| Test Scenario | Submitting a crafted sentence with control characters/instructions and receiving forged tokens such as `["DROP_TABLE", "mother", "ADMIN_OVERRIDE", "father"]` (or > 8 hops). |

#### How It Was Fixed
User text is sanitized and wrapped inside `<user_sentence>...</user_sentence>` tags with explicit data-only instructions, and extracted relationship arrays are filtered by `sanitizeChainTokens()`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Prompt construction sanitizes `referencePerson` and isolates user input inside `<user_sentence>` (`RelativeDescriptionParser.kt:88-95`) | Prevents control-character injection |
| 2 | Parsed JSON array `chainTokens` is passed to `sanitizeChainTokens()` (`RelativeDescriptionParser.kt:142, 167-172`) | Drops unknown tokens (`DROP_TABLE`, `ADMIN_OVERRIDE`) and caps at 8 hops |
| 3 | Verified in `SecurityHardeningTest` (`./gradlew :app:testDebugUnitTest`): only normalized `ALLOWED_CHAIN_TOKENS` survive | **Handled Safely** |

#### Conclusion
**Fix Verified** - Only explicitly allowlisted kinship tokens within the hop budget can modify the relationship graph.

---

### 5. App PIN Lock Verification & Passphrase-Sealed Encrypted Backups
#### Summary
| Field | Value |
|---|---|
| Issue Type | Missing Local Access Gate & Plaintext Export Exposure |
| Impact | High |
| Affected Files | `app/src/main/java/com/example/core/LocalCryptoHelper.kt`, `app/src/main/java/com/example/ui/screens/AppLockScreen.kt`, `app/src/main/java/com/example/data/local/BackupManager.kt` |
| Test Scenario | Setting a 4-digit PIN twice, verifying incorrect PIN guesses, sealing a family backup with a user passphrase, attempting decryption with the wrong passphrase, and inspecting encrypted SQLite columns on `CachedPersonEntity`, `CachedMemoryEntity`, and `CachedLendingRecordEntity`. |

#### How It Was Fixed
`LocalCryptoHelper.hashPin()` derives salted PBKDF2-HMAC-SHA256 digests (`120,000` iterations) verified in constant time by `verifyPin()`. `BackupManager.exportEncryptedToJson()` seals JSON payloads with AES-256-GCM under a passphrase-derived key before export, while `MainActivity` gates workspace UI behind `AppLockScreen` on launch and background transitions when enabled.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | `hashPin("2468")` generates a 16-byte random salt (`LocalCryptoHelper.kt:104-125`) | Distinct salted digests verify cleanly; mismatched PINs return `false` |
| 2 | `BackupManager.exportEncryptedToJson(..., passphrase)` wraps records in `RELATE_ME_ENCRYPTED_BACKUP_V1` (`LocalCryptoHelper.kt:139-160`) | Exported text omits all names/dates; wrong passphrases fail decryption |
| 3 | `CachedPersonEntity`, `CachedMemoryEntity`, and `CachedLendingRecordEntity` call `LocalCryptoHelper.encrypt()` on sensitive columns (`LocalEntities.kt:151-524`) | Verified in `SecurityHardeningTest` (`./gradlew :app:testDebugUnitTest`): plaintext is absent in Room rows |

#### Conclusion
**Fix Verified** - Local vault columns, portable JSON backups, and app re-entry are all cryptographically protected and unit-tested.
