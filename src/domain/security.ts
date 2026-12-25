const PBKDF2_ITERATIONS = 120_000;
const ENVELOPE_FORMAT = 'RELATE_ME_ENCRYPTED_BACKUP_V1';

export function stripControlAndBidi(value: string, maxLen = 500): string {
  return (value || '')
    .replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F\u202A-\u202E\u2066-\u2069]/g, '')
    .trim()
    .slice(0, maxLen);
}

export function sanitizeMediaUri(raw: string): string {
  const cleaned = stripControlAndBidi(raw, 1000);
  if (!cleaned) return '';
  if (cleaned.includes('..')) return '';
  try {
    const parsed = new URL(cleaned);
    if (parsed.protocol === 'https:' || parsed.protocol === 'http:') {
      return parsed.toString();
    }
    return '';
  } catch {
    return '';
  }
}

export function generateId(prefix = 'rm'): string {
  const bytes = new Uint8Array(6);
  crypto.getRandomValues(bytes);
  const hex = Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('');
  return `${prefix}_${Date.now().toString(36)}_${hex}`;
}

function bytesToBase64(bytes: Uint8Array): string {
  let binary = '';
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary);
}

function base64ToBytes(b64: string): Uint8Array {
  const binary = atob(b64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

function constantTimeEquals(a: Uint8Array, b: Uint8Array): boolean {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a[i] ^ b[i];
  }
  return diff === 0;
}

async function deriveKeyBits(secret: string, salt: Uint8Array, iterations = PBKDF2_ITERATIONS): Promise<Uint8Array> {
  const enc = new TextEncoder();
  const baseKey = await crypto.subtle.importKey('raw', enc.encode(secret), 'PBKDF2', false, ['deriveBits']);
  const bits = await crypto.subtle.deriveBits(
    {name: 'PBKDF2', salt: salt as BufferSource, iterations, hash: 'SHA-256'},
    baseKey,
    256,
  );
  return new Uint8Array(bits);
}

export async function hashPin(pin: string): Promise<string> {
  const salt = new Uint8Array(16);
  crypto.getRandomValues(salt);
  const digest = await deriveKeyBits(pin, salt);
  return `${bytesToBase64(salt)}:${bytesToBase64(digest)}`;
}

export async function verifyPin(pin: string, storedHash: string): Promise<boolean> {
  const parts = storedHash.split(':');
  if (parts.length !== 2) return false;
  try {
    const salt = base64ToBytes(parts[0]);
    const expected = base64ToBytes(parts[1]);
    const actual = await deriveKeyBits(pin, salt);
    return constantTimeEquals(actual, expected);
  } catch {
    return false;
  }
}

export async function encryptBackupPayload(plaintextJson: string, passphrase: string): Promise<string> {
  const salt = new Uint8Array(16);
  const iv = new Uint8Array(12);
  crypto.getRandomValues(salt);
  crypto.getRandomValues(iv);
  const keyBytes = await deriveKeyBits(passphrase, salt);
  const aesKey = await crypto.subtle.importKey('raw', keyBytes as BufferSource, {name: 'AES-GCM'}, false, ['encrypt']);
  const enc = new TextEncoder();
  const cipherBuf = await crypto.subtle.encrypt({name: 'AES-GCM', iv: iv as BufferSource}, aesKey, enc.encode(plaintextJson));
  return JSON.stringify(
    {
      format: ENVELOPE_FORMAT,
      iterations: PBKDF2_ITERATIONS,
      salt: bytesToBase64(salt),
      iv: bytesToBase64(iv),
      ciphertext: bytesToBase64(new Uint8Array(cipherBuf)),
    },
    null,
    2,
  );
}

export function isEncryptedEnvelope(rawText: string): boolean {
  try {
    const parsed = JSON.parse(rawText);
    return parsed?.format === ENVELOPE_FORMAT && typeof parsed?.ciphertext === 'string';
  } catch {
    return false;
  }
}

export async function decryptBackupPayload(envelopeText: string, passphrase: string): Promise<string> {
  const parsed = JSON.parse(envelopeText);
  if (parsed?.format !== ENVELOPE_FORMAT) {
    throw new Error('Unsupported backup envelope format.');
  }
  const iterations = Math.min(Math.max(Number(parsed.iterations) || PBKDF2_ITERATIONS, 10_000), 300_000);
  const salt = base64ToBytes(parsed.salt);
  const iv = base64ToBytes(parsed.iv);
  const ciphertext = base64ToBytes(parsed.ciphertext);
  const keyBytes = await deriveKeyBits(passphrase, salt, iterations);
  const aesKey = await crypto.subtle.importKey('raw', keyBytes as BufferSource, {name: 'AES-GCM'}, false, ['decrypt']);
  const plainBuf = await crypto.subtle.decrypt({name: 'AES-GCM', iv: iv as BufferSource}, aesKey, ciphertext as BufferSource);
  return new TextDecoder().decode(plainBuf);
}

export function getPinCooldownMs(failedAttempts: number): number {
  if (failedAttempts < 5) return 0;
  const exponent = Math.min(failedAttempts - 5, 4);
  return 15_000 * Math.pow(2, exponent); // 15s, 30s, 60s, 120s, 240s
}
