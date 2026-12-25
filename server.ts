import 'dotenv/config';
import {Bonjour, Service} from 'bonjour-service';
import crypto from 'crypto';
import express, {NextFunction, Request, Response} from 'express';
import fs from 'fs';
import http from 'http';
import os from 'os';
import path from 'path';
import {WebSocket, WebSocketServer} from 'ws';

const WEB_PORT = Number(process.env.PORT) || 3000;
const LAN_SYNC_PORT = Number(process.env.LAN_SYNC_PORT) || 8765;
const MAX_HTTP_BYTES = 10 * 1024 * 1024; // 10 MB per DESKTOP_SYNC_PROTOCOL.md
const MAX_WS_PAYLOAD_BYTES = 1 * 1024 * 1024; // 1 MB max WS frame
const MDNS_SERVICE_TYPE = 'relate-me-sync'; // resolves to _relate-me-sync._tcp.
const RATE_LIMIT_MAX_FAILURES = 5;
const RATE_LIMIT_LOCKOUT_MS = 30_000; // 30s lockout after 5 consecutive failures

const DATA_DIR = path.resolve(
  process.env.RELATE_ME_DATA_DIR || path.join(process.cwd(), '.relate-me-data'),
);
const BACKUPS_DIR = path.join(DATA_DIR, 'backups');
const DB_FILE = path.join(DATA_DIR, 'relate-me-db.json');
const CONFIG_FILE = path.join(DATA_DIR, 'pairing-config.json');

const COLLECTION_KEYS = [
  'spaces',
  'trees',
  'persons',
  'privateContacts',
  'relationships',
  'customTemplates',
  'callingNames',
  'events',
  'memories',
  'lendingRecords',
] as const;

interface PairingConfig {
  pairingKey: string;
  deviceId: string;
  deviceName: string;
  lanPort: number;
  lastSyncedAt: number | null;
}

interface PendingIncoming {
  id: string;
  receivedAt: number;
  fromDeviceName: string;
  fromDeviceId: string;
  snapshot: Record<string, unknown>;
}

interface RateLimitState {
  failures: number;
  lockedUntil: number;
}

interface DiscoveredPeer {
  url: string;
  ip: string;
  port: number;
  deviceName: string;
  deviceId: string;
  app: string;
  protocolVersion: number;
  source: 'mdns' | 'subnet';
  latencyMs: number;
}

const KEY_ALPHABET = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';

function generatePairingKey(): string {
  const bytes = crypto.randomBytes(6);
  let out = '';
  for (let i = 0; i < 6; i++) {
    out += KEY_ALPHABET[bytes[i] % KEY_ALPHABET.length];
  }
  return out;
}

function normalizePairingKey(raw: string): string {
  return raw.replace(/[\s-]+/g, '').toUpperCase();
}

function safeResolveInside(baseDir: string, fileName: string): string | null {
  if (!fileName || fileName.includes('/') || fileName.includes('\\') || fileName.includes('..')) {
    return null;
  }
  const resolvedBase = path.resolve(baseDir);
  const resolvedTarget = path.resolve(resolvedBase, fileName);
  if (!resolvedTarget.startsWith(resolvedBase + path.sep)) return null;
  return resolvedTarget;
}

function ensureStorageDirs() {
  fs.mkdirSync(BACKUPS_DIR, {recursive: true});
}

function loadOrCreateConfig(): PairingConfig {
  ensureStorageDirs();
  if (fs.existsSync(CONFIG_FILE)) {
    try {
      const parsed = JSON.parse(fs.readFileSync(CONFIG_FILE, 'utf-8')) as Partial<PairingConfig>;
      const cleaned = parsed.pairingKey ? normalizePairingKey(parsed.pairingKey) : '';
      if (cleaned && /^[A-HJ-NP-Z2-9]{6}$/.test(cleaned)) {
        return {
          pairingKey: cleaned,
          deviceId: parsed.deviceId || `desk_${crypto.randomBytes(4).toString('hex')}`,
          deviceName: parsed.deviceName || `${os.hostname()} (Relate-Me Desktop)`,
          lanPort: LAN_SYNC_PORT,
          lastSyncedAt: typeof parsed.lastSyncedAt === 'number' ? parsed.lastSyncedAt : null,
        };
      }
    } catch {
      // Regenerate below if config is unreadable
    }
  }
  const fresh: PairingConfig = {
    pairingKey: generatePairingKey(),
    deviceId: `desk_${crypto.randomBytes(4).toString('hex')}`,
    deviceName: `${os.hostname()} (Relate-Me Desktop)`,
    lanPort: LAN_SYNC_PORT,
    lastSyncedAt: null,
  };
  saveConfig(fresh);
  return fresh;
}

function saveConfig(cfg: PairingConfig) {
  ensureStorageDirs();
  fs.writeFileSync(CONFIG_FILE, JSON.stringify(cfg, null, 2), 'utf-8');
}

function readDbSnapshot(): Record<string, unknown> | null {
  if (!fs.existsSync(DB_FILE)) return null;
  try {
    const parsed = JSON.parse(fs.readFileSync(DB_FILE, 'utf-8'));
    return validateSnapshot(parsed);
  } catch {
    return null;
  }
}

function writeDbSnapshot(snapshot: Record<string, unknown>) {
  ensureStorageDirs();
  fs.writeFileSync(DB_FILE, JSON.stringify(snapshot, null, 2), 'utf-8');
}

function countSnapshotRecords(snapshot: Record<string, unknown>): number {
  let total = 0;
  for (const key of COLLECTION_KEYS) {
    const arr = snapshot[key];
    if (Array.isArray(arr)) total += arr.length;
  }
  return total;
}

function writeBackupFile(snapshot: Record<string, unknown>, label: string): {fileName: string; backupId: string} {
  ensureStorageDirs();
  const now = Date.now();
  const stamp = new Date(now).toISOString().replace(/[:.]/g, '-');
  const safeTag = label.toLowerCase().replace(/[^a-z0-9]+/g, '-').slice(0, 32) || 'checkpoint';
  const shortHex = crypto.randomBytes(3).toString('hex');
  const backupId = `bkp_${now}_${shortHex}`;
  const fileName = `relate-me-${stamp}-${safeTag}.json`;
  const target = safeResolveInside(BACKUPS_DIR, fileName);
  if (!target) throw new Error('Invalid backup filename');
  fs.writeFileSync(
    target,
    JSON.stringify({backupId, label, createdAt: now, snapshot}, null, 2),
    'utf-8',
  );
  // Rotate backups keeping newest 20
  const files = fs
    .readdirSync(BACKUPS_DIR)
    .filter((f) => f.endsWith('.json'))
    .sort()
    .reverse();
  for (const old of files.slice(20)) {
    const oldPath = safeResolveInside(BACKUPS_DIR, old);
    if (oldPath && fs.existsSync(oldPath)) fs.unlinkSync(oldPath);
  }
  return {fileName, backupId};
}

function listBackupFiles(): {fileName: string; label: string; createdAt: number; sizeBytes: number}[] {
  ensureStorageDirs();
  const files = fs
    .readdirSync(BACKUPS_DIR)
    .filter((f) => f.endsWith('.json'))
    .sort()
    .reverse()
    .slice(0, 20);
  const items: {fileName: string; label: string; createdAt: number; sizeBytes: number}[] = [];
  for (const f of files) {
    const fp = safeResolveInside(BACKUPS_DIR, f);
    if (!fp) continue;
    try {
      const stat = fs.statSync(fp);
      const parsed = JSON.parse(fs.readFileSync(fp, 'utf-8')) as {label?: string; createdAt?: number};
      items.push({
        fileName: f,
        label: String(parsed.label || f),
        createdAt: Number(parsed.createdAt) || stat.mtimeMs,
        sizeBytes: stat.size,
      });
    } catch {
      // Skip malformed backup file
    }
  }
  return items;
}

function validateSnapshot(raw: unknown): Record<string, unknown> | null {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) return null;
  const obj = raw as Record<string, unknown>;
  const normalized: Record<string, unknown> = {
    schemaVersion: 1,
    app: 'Relate-Me',
    deviceId: typeof obj.deviceId === 'string' ? obj.deviceId.slice(0, 80) : 'remote_device',
    deviceName: typeof obj.deviceName === 'string' ? obj.deviceName.slice(0, 100) : 'Android Device',
    exportedAtMillis: Number(obj.exportedAtMillis) || Date.now(),
  };
  for (const key of COLLECTION_KEYS) {
    const arr = obj[key];
    normalized[key] = Array.isArray(arr) ? arr.slice(0, 5000) : [];
  }
  return normalized;
}

/**
 * Matches DESKTOP_SYNC_PROTOCOL.md Section 1:
 * Private IPv4 (192.168.x.x, 10.x.x.x, 172.16-31.x.x),
 * link-local (169.254.x.x excluding cloud metadata 169.254.169.254),
 * and loopback (127.x.x.x). Rejects DNS hostnames and metadata IP.
 */
function isAllowedLanIpv4(ip: string): boolean {
  if (ip === '169.254.169.254') return false;
  const parts = ip.split('.').map((p) => Number(p));
  if (parts.length !== 4 || parts.some((n) => !Number.isInteger(n) || n < 0 || n > 255)) {
    return false;
  }
  const [a, b] = parts;
  if (a === 192 && b === 168) return true;
  if (a === 10) return true;
  if (a === 172 && b >= 16 && b <= 31) return true;
  if (a === 169 && b === 254) return true;
  if (a === 127) return true;
  return false;
}

function isPrivateLanInterfaceIp(ip: string): boolean {
  if (ip === '169.254.169.254') return false;
  const parts = ip.split('.').map((p) => Number(p));
  if (parts.length !== 4 || parts.some((n) => !Number.isInteger(n) || n < 0 || n > 255)) {
    return false;
  }
  const [a, b] = parts;
  if (a === 192 && b === 168) return true;
  if (a === 10) return true;
  if (a === 172 && b >= 16 && b <= 31) return true;
  if (a === 169 && b === 254) return true;
  return false;
}

function validateLanBaseUrl(raw: unknown): URL | null {
  if (typeof raw !== 'string') return null;
  let normalized = raw.trim();
  if (!normalized) return null;
  if (!/^https?:\/\//i.test(normalized)) {
    normalized = `http://${normalized}`;
  }
  try {
    const url = new URL(normalized);
    if (url.protocol !== 'http:') return null;
    if (url.username || url.password) return null;
    if (!isAllowedLanIpv4(url.hostname)) return null;
    const port = url.port ? Number(url.port) : LAN_SYNC_PORT;
    if (!Number.isInteger(port) || port < 1 || port > 65535) return null;
    url.port = String(port);
    url.pathname = '';
    url.search = '';
    url.hash = '';
    return url;
  } catch {
    return null;
  }
}

function getLocalLanIps(): string[] {
  const ifaces = os.networkInterfaces();
  const ips: string[] = [];
  for (const entries of Object.values(ifaces)) {
    if (!entries) continue;
    for (const info of entries) {
      if (info.family === 'IPv4' && !info.internal && isPrivateLanInterfaceIp(info.address)) {
        ips.push(info.address);
      }
    }
  }
  // Prioritize Windows Mobile Hotspot (192.168.137.x) then 192.168.x.x
  return [...new Set(ips)].sort((a, b) => {
    const score = (ip: string) =>
      ip.startsWith('192.168.137.') ? 0 : ip.startsWith('192.168.') ? 1 : ip.startsWith('10.') ? 2 : 3;
    return score(a) - score(b);
  });
}

function getClientIp(req: http.IncomingMessage): string {
  const addr = req.socket?.remoteAddress || 'unknown';
  return addr.replace(/^::ffff:/i, '');
}

function extractIncomingKeyFromHttp(req: http.IncomingMessage, allowQuery = false): string {
  const headerRaw = req.headers['x-pairing-key'];
  if (typeof headerRaw === 'string' && headerRaw.trim()) {
    return normalizePairingKey(headerRaw);
  }
  const auth = req.headers.authorization;
  if (typeof auth === 'string' && /^Bearer\s+/i.test(auth)) {
    return normalizePairingKey(auth.replace(/^Bearer\s+/i, ''));
  }
  if (allowQuery && req.url) {
    try {
      const u = new URL(req.url, 'http://localhost');
      const qp = u.searchParams.get('key');
      if (qp && qp.trim()) return normalizePairingKey(qp);
    } catch {
      // Ignore malformed query string
    }
  }
  return '';
}

function timingSafeKeyEquals(expected: string, provided: string): boolean {
  const a = Buffer.from(normalizePairingKey(expected), 'utf-8');
  const b = Buffer.from(normalizePairingKey(provided), 'utf-8');
  if (a.length !== b.length) return false;
  return crypto.timingSafeEqual(a, b);
}

// Per-IP rate limiter (5 consecutive failures -> 30s HTTP 429 lockout)
const rateLimits = new Map<string, RateLimitState>();

function checkAuthWithRateLimit(
  ip: string,
  providedKey: string,
  expectedKey: string,
): {allowed: true} | {allowed: false; status: 401 | 429; code: 'UNAUTHORIZED' | 'RATE_LIMITED'; error: string; retryAfterSec?: number} {
  const now = Date.now();
  const state = rateLimits.get(ip);
  if (state && state.lockedUntil > now) {
    const retryAfterSec = Math.max(1, Math.ceil((state.lockedUntil - now) / 1000));
    return {
      allowed: false,
      status: 429,
      code: 'RATE_LIMITED',
      retryAfterSec,
      error: `Too many invalid pairing key attempts. Try again in ${retryAfterSec}s (HTTP 429).`,
    };
  }
  if (!providedKey || !timingSafeKeyEquals(expectedKey, providedKey)) {
    const prev = state && state.lockedUntil <= now && state.failures >= RATE_LIMIT_MAX_FAILURES ? 0 : state?.failures || 0;
    const failures = prev + 1;
    if (failures >= RATE_LIMIT_MAX_FAILURES) {
      rateLimits.set(ip, {failures, lockedUntil: now + RATE_LIMIT_LOCKOUT_MS});
      return {
        allowed: false,
        status: 429,
        code: 'RATE_LIMITED',
        retryAfterSec: Math.ceil(RATE_LIMIT_LOCKOUT_MS / 1000),
        error: 'Too many invalid pairing key attempts. Locked out for 30 seconds (HTTP 429).',
      };
    }
    rateLimits.set(ip, {failures, lockedUntil: 0});
    return {
      allowed: false,
      status: 401,
      code: 'UNAUTHORIZED',
      error: 'Invalid or missing X-Pairing-Key (HTTP 401).',
    };
  }
  rateLimits.delete(ip);
  return {allowed: true};
}

function createPairingGuard(getConfig: () => PairingConfig) {
  return (req: Request, res: Response, next: NextFunction) => {
    const ip = getClientIp(req);
    const provided = extractIncomingKeyFromHttp(req, false);
    const result = checkAuthWithRateLimit(ip, provided, getConfig().pairingKey);
    if (!result.allowed) {
      if (result.retryAfterSec) {
        res.setHeader('Retry-After', String(result.retryAfterSec));
      }
      res.status(result.status).json({error: result.error, code: result.code});
      return;
    }
    next();
  };
}

function isAllowedOrigin(origin: string | undefined): boolean {
  if (!origin) return true;
  try {
    const u = new URL(origin);
    return u.hostname === 'localhost' || u.hostname === '127.0.0.1' || isAllowedLanIpv4(u.hostname);
  } catch {
    return false;
  }
}

async function fetchJsonWithTimeout(
  url: string,
  options: RequestInit,
  timeoutMs: number,
): Promise<{ok: boolean; status: number; json: unknown}> {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), timeoutMs);
  try {
    const res = await fetch(url, {...options, signal: ctrl.signal});
    const text = await res.text();
    let json: unknown = null;
    try {
      json = text ? JSON.parse(text) : null;
    } catch {
      json = {raw: text.slice(0, 200)};
    }
    return {ok: res.ok, status: res.status, json};
  } finally {
    clearTimeout(timer);
  }
}

let config = loadOrCreateConfig();
let pendingIncoming: PendingIncoming | null = null;
let lanServerListening = false;
let lanServerError: string | null = null;
let mdnsAdvertising = false;
let bonjourInstance: Bonjour | null = null;
let mdnsPublished: Service | null = null;
let lastDataChangedBroadcastAt = 0;

// Dual WebSocket broadcast hubs:
// 1. desktopWsClients (port 3000 local UI)
// 2. lanWsClients (port 8765 Android peers authenticated via X-Pairing-Key or ?key=)
const desktopWsClients = new Set<WebSocket>();
const lanWsClients = new Set<WebSocket>();

type AndroidWsEventType =
  | 'hello'
  | 'ping'
  | 'pong'
  | 'data_changed'
  | 'sync_requested'
  | 'sync_committed';

function buildAndroidWsEvent(
  type: AndroidWsEventType,
  extra?: {syncId?: string; summary?: string},
) {
  return {
    type,
    deviceId: config.deviceId,
    deviceName: config.deviceName,
    syncId: extra?.syncId,
    summary: extra?.summary,
    timestampMillis: Date.now(),
  };
}

function broadcastToLanPeers(type: AndroidWsEventType, extra?: {syncId?: string; summary?: string}) {
  const msg = JSON.stringify(buildAndroidWsEvent(type, extra));
  for (const client of lanWsClients) {
    if (client.readyState === WebSocket.OPEN) {
      client.send(msg);
    }
  }
}

function broadcastToDesktopUi(
  event: string,
  payload: unknown,
  androidType?: AndroidWsEventType,
  extra?: {syncId?: string; summary?: string},
) {
  const msg = JSON.stringify({
    ...(androidType ? buildAndroidWsEvent(androidType, extra) : {}),
    event,
    payload,
    ts: Date.now(),
  });
  for (const client of desktopWsClients) {
    if (client.readyState === WebSocket.OPEN) {
      client.send(msg);
    }
  }
}

function buildStatusPayload() {
  const ips = getLocalLanIps();
  const urls = ips.map((ip) => `http://${ip}:${LAN_SYNC_PORT}`);
  const db = readDbSnapshot();
  return {
    app: 'Relate-Me',
    protocol: 'relate-me-sync-v1',
    protocolVersion: 1,
    protocolsSupported: ['api-sync-v1', 'legacy-lan-sync-v1'],
    mdnsServiceType: `_${MDNS_SERVICE_TYPE}._tcp.`,
    mdnsAdvertising,
    deviceId: config.deviceId,
    deviceName: config.deviceName,
    pairingKey: config.pairingKey,
    lanPort: LAN_SYNC_PORT,
    webPort: WEB_PORT,
    wsPath: '/ws/host-sync',
    hostIps: ips,
    lanUrls: urls,
    primaryLanUrl: urls[0] || `http://192.168.137.1:${LAN_SYNC_PORT}`,
    lanServerListening,
    lanServerError,
    wsClientCount: desktopWsClients.size + lanWsClients.size,
    lanPeerCount: lanWsClients.size,
    lastSyncedAt: config.lastSyncedAt,
    snapshotUpdatedAt: db ? Number(db.exportedAtMillis) || null : null,
    backupCount: listBackupFiles().length,
    hasPendingIncoming: Boolean(pendingIncoming),
    pendingIncomingMeta: pendingIncoming
      ? {
          id: pendingIncoming.id,
          receivedAt: pendingIncoming.receivedAt,
          fromDeviceName: pendingIncoming.fromDeviceName,
          fromDeviceId: pendingIncoming.fromDeviceId,
        }
      : null,
    dataDir: DATA_DIR,
  };
}

function buildAndroidStatusResponse() {
  return {
    app: 'Relate-Me',
    protocolVersion: 1,
    deviceId: config.deviceId,
    deviceName: config.deviceName,
    hostRole: 'desktop',
    port: LAN_SYNC_PORT,
    wsPath: '/ws/host-sync',
    pairingRequired: true,
    lastSyncMillis: config.lastSyncedAt || 0,
    timestampMillis: Date.now(),
  };
}

function startMdnsAdvertiser() {
  try {
    bonjourInstance = new Bonjour();
    const shortId = config.deviceId.replace(/[^a-zA-Z0-9]/g, '').slice(-6) || 'desk';
    mdnsPublished = bonjourInstance.publish({
      name: `RelateMe-${shortId}`,
      type: MDNS_SERVICE_TYPE,
      protocol: 'tcp',
      port: LAN_SYNC_PORT,
      txt: {
        app: 'Relate-Me',
        protocolVersion: '1',
        deviceId: config.deviceId,
        deviceName: config.deviceName.slice(0, 64),
        role: 'desktop',
        wsPath: '/ws/host-sync',
      },
    });
    mdnsAdvertising = true;
    mdnsPublished.on('error', () => {
      mdnsAdvertising = false;
    });
  } catch {
    mdnsAdvertising = false;
  }
}

async function discoverViaMdns(timeoutMs = 1400): Promise<DiscoveredPeer[]> {
  if (!bonjourInstance) return [];
  return new Promise((resolve) => {
    const found = new Map<string, DiscoveredPeer>();
    let browser: ReturnType<Bonjour['find']> | null = null;
    try {
      browser = bonjourInstance!.find({type: MDNS_SERVICE_TYPE, protocol: 'tcp'}, (service) => {
        const port = Number(service.port) || LAN_SYNC_PORT;
        const addrs = Array.isArray(service.addresses) ? service.addresses : [];
        const ipv4 = addrs.find((a) => isAllowedLanIpv4(a));
        if (!ipv4) return;
        const txt = (service.txt || {}) as Record<string, unknown>;
        const deviceId = String(txt.deviceId || ipv4);
        if (deviceId === config.deviceId) return; // Skip self
        const url = `http://${ipv4}:${port}`;
        found.set(url, {
          url,
          ip: ipv4,
          port,
          deviceName: String(txt.deviceName || service.name || `Relate-Me (${ipv4})`),
          deviceId,
          app: String(txt.app || 'Relate-Me'),
          protocolVersion: Number(txt.protocolVersion) || 1,
          source: 'mdns',
          latencyMs: 0,
        });
      });
    } catch {
      resolve([]);
      return;
    }

    setTimeout(() => {
      try {
        browser?.stop();
      } catch {
        // Ignore stop errors
      }
      resolve(Array.from(found.values()));
    }, timeoutMs);
  });
}

// ---------------------------------------------------------------------------
// 1. Dedicated LAN Sync HTTP Server (port 8765 — Dual Protocol!)
//    - Official Android v1: /api/sync/status, /pair, /snapshot (GET+POST), /commit
//    - Legacy compatible:   /lan-sync/info, /ws-info, /snapshot, /push, /commit
//    - WebSocket:           /ws/host-sync (requires X-Pairing-Key or ?key=)
// ---------------------------------------------------------------------------
const lanApp = express();
lanApp.use(express.json({limit: MAX_HTTP_BYTES}));
lanApp.use((req, res, next) => {
  const origin = req.header('origin');
  if (origin && isAllowedOrigin(origin)) {
    res.setHeader('Access-Control-Allow-Origin', origin);
    res.setHeader('Vary', 'Origin');
  }
  res.setHeader('Access-Control-Allow-Headers', 'Content-Type, Authorization, X-Pairing-Key');
  res.setHeader('Access-Control-Allow-Methods', 'GET, POST, OPTIONS');
  if (req.method === 'OPTIONS') {
    res.status(204).end();
    return;
  }
  next();
});

const requirePairingKey = createPairingGuard(() => config);

// --- Official Relate-Me Android Protocol v1 (/api/sync/*) ---
lanApp.get('/api/sync/status', (_req, res) => {
  res.json(buildAndroidStatusResponse());
});

lanApp.post('/api/sync/pair', requirePairingKey, (req, res) => {
  const clientName = typeof req.body?.deviceName === 'string' ? req.body.deviceName.slice(0, 80) : 'Android Peer';
  broadcastToDesktopUi('sync:peer-paired', {deviceName: clientName});
  res.json({
    paired: true,
    deviceId: config.deviceId,
    deviceName: config.deviceName,
    protocolVersion: 1,
    wsPath: '/ws/host-sync',
    serverTimeMillis: Date.now(),
  });
});

lanApp.get('/api/sync/snapshot', requirePairingKey, (_req, res) => {
  const db = readDbSnapshot();
  if (!db) {
    res.status(404).json({
      error: 'Desktop snapshot not initialized yet. Open Relate-Me Desktop first.',
      code: 'NOT_FOUND',
    });
    return;
  }
  res.json(db);
});

lanApp.post('/api/sync/snapshot', requirePairingKey, (req, res) => {
  const snapshot = validateSnapshot(req.body?.snapshot ?? req.body);
  if (!snapshot) {
    res.status(400).json({error: 'Invalid Relate-Me snapshot payload.', code: 'BAD_REQUEST'});
    return;
  }
  const syncId = `req_${crypto.randomBytes(4).toString('hex')}`;
  pendingIncoming = {
    id: syncId,
    receivedAt: Date.now(),
    fromDeviceName: String(snapshot.deviceName || 'Android Device'),
    fromDeviceId: String(snapshot.deviceId || 'android'),
    snapshot,
  };
  broadcastToLanPeers('sync_requested', {
    syncId,
    summary: `Pending review from ${pendingIncoming.fromDeviceName}`,
  });
  broadcastToDesktopUi(
    'sync:incoming-request',
    {
      id: pendingIncoming.id,
      receivedAt: pendingIncoming.receivedAt,
      fromDeviceName: pendingIncoming.fromDeviceName,
      fromDeviceId: pendingIncoming.fromDeviceId,
    },
    'sync_requested',
    {syncId, summary: `Pending review from ${pendingIncoming.fromDeviceName}`},
  );
  res.json({
    ok: true,
    accepted: true,
    syncId,
    status: 'review_pending',
    message: 'Snapshot staged. Open Master Review on Desktop to approve differences.',
  });
});

lanApp.post('/api/sync/commit', requirePairingKey, (req, res) => {
  const snapshot = validateSnapshot(req.body?.snapshot ?? req.body);
  if (!snapshot) {
    res.status(400).json({error: 'Invalid committed snapshot payload.', code: 'BAD_REQUEST'});
    return;
  }
  const syncId =
    typeof req.body?.syncId === 'string' && req.body.syncId.trim()
      ? req.body.syncId.slice(0, 64)
      : `sync_${crypto.randomBytes(4).toString('hex')}`;
  const current = readDbSnapshot();
  let backupId = '';
  if (current) {
    backupId = writeBackupFile(current, 'pre-android-commit').backupId;
  }
  const now = Date.now();
  const stamped = {...snapshot, exportedAtMillis: now};
  writeDbSnapshot(stamped);
  config.lastSyncedAt = now;
  saveConfig(config);
  pendingIncoming = null;
  const appliedCount = countSnapshotRecords(stamped);

  broadcastToLanPeers('sync_committed', {
    syncId,
    summary: `Committed ${appliedCount} records on Desktop`,
  });
  broadcastToDesktopUi(
    'sync:committed',
    {
      snapshot: stamped,
      source: 'android',
      syncId,
      lastSyncedAt: now,
    },
    'sync_committed',
    {syncId, summary: `Committed ${appliedCount} records`},
  );

  res.json({
    accepted: true,
    syncId,
    appliedCount,
    backupId: backupId || `bkp_${now}_init`,
    committedAtMillis: now,
    message: 'Committed cleanly on Desktop.',
  });
});

// --- Legacy /lan-sync/* Routes (Preserved for Backwards Compatibility) ---
lanApp.get('/lan-sync/info', (_req, res) => {
  const db = readDbSnapshot();
  res.json({
    app: 'Relate-Me',
    protocol: 'cadence-lan-v1',
    protocolVersion: 1,
    deviceId: config.deviceId,
    deviceName: config.deviceName,
    lanPort: LAN_SYNC_PORT,
    wsPath: '/ws/host-sync',
    requiresPairingKey: true,
    snapshotUpdatedAt: db ? Number(db.exportedAtMillis) || null : null,
  });
});

lanApp.get('/lan-sync/ws-info', (_req, res) => {
  const ips = getLocalLanIps();
  const hostIp = ips[0] || '192.168.137.1';
  res.json({
    wsUrl: `ws://${hostIp}:${LAN_SYNC_PORT}/ws/host-sync`,
    legacyWsUrl: `ws://${hostIp}:${WEB_PORT}/ws/host-sync`,
    webPort: WEB_PORT,
    lanPort: LAN_SYNC_PORT,
    wsPath: '/ws/host-sync',
  });
});

lanApp.get('/lan-sync/snapshot', requirePairingKey, (_req, res) => {
  const db = readDbSnapshot();
  if (!db) {
    res.status(404).json({
      error: 'Desktop snapshot not initialized yet. Open Relate-Me Desktop first.',
      code: 'NOT_FOUND',
    });
    return;
  }
  res.json(db);
});

lanApp.post('/lan-sync/push', requirePairingKey, (req, res) => {
  const snapshot = validateSnapshot(req.body?.snapshot ?? req.body);
  if (!snapshot) {
    res.status(400).json({error: 'Invalid Relate-Me snapshot payload.', code: 'BAD_REQUEST'});
    return;
  }
  pendingIncoming = {
    id: `inc_${crypto.randomBytes(6).toString('hex')}`,
    receivedAt: Date.now(),
    fromDeviceName: String(snapshot.deviceName || 'Android Device'),
    fromDeviceId: String(snapshot.deviceId || 'android'),
    snapshot,
  };
  broadcastToLanPeers('sync_requested', {
    syncId: pendingIncoming.id,
    summary: `Pending review from ${pendingIncoming.fromDeviceName}`,
  });
  broadcastToDesktopUi(
    'sync:incoming-request',
    {
      id: pendingIncoming.id,
      receivedAt: pendingIncoming.receivedAt,
      fromDeviceName: pendingIncoming.fromDeviceName,
      fromDeviceId: pendingIncoming.fromDeviceId,
    },
    'sync_requested',
    {syncId: pendingIncoming.id, summary: `Pending review from ${pendingIncoming.fromDeviceName}`},
  );
  res.json({
    ok: true,
    status: 'review_pending',
    message: 'Snapshot received. Open Master Review on Desktop to approve differences.',
    pendingId: pendingIncoming.id,
  });
});

lanApp.post('/lan-sync/commit', requirePairingKey, (req, res) => {
  const snapshot = validateSnapshot(req.body?.snapshot ?? req.body);
  if (!snapshot) {
    res.status(400).json({error: 'Invalid committed snapshot payload.', code: 'BAD_REQUEST'});
    return;
  }
  const current = readDbSnapshot();
  if (current) {
    writeBackupFile(current, 'pre-android-commit');
  }
  const now = Date.now();
  const stamped = {...snapshot, exportedAtMillis: now};
  writeDbSnapshot(stamped);
  config.lastSyncedAt = now;
  saveConfig(config);
  pendingIncoming = null;
  broadcastToLanPeers('sync_committed', {
    summary: `Committed ${countSnapshotRecords(stamped)} records on Desktop`,
  });
  broadcastToDesktopUi(
    'sync:committed',
    {
      snapshot: stamped,
      source: 'android',
      lastSyncedAt: now,
    },
    'sync_committed',
    {summary: `Committed ${countSnapshotRecords(stamped)} records`},
  );
  res.json({ok: true, lastSyncedAt: now});
});

// JSON body error handler (e.g. >10 MB payload)
lanApp.use((err: {type?: string; status?: number}, _req: Request, res: Response, next: NextFunction) => {
  if (err?.type === 'entity.too.large' || err?.status === 413) {
    res.status(413).json({
      error: 'Payload exceeds the 10 MB LAN sync limit.',
      code: 'PAYLOAD_TOO_LARGE',
    });
    return;
  }
  next(err);
});

const lanServer = http.createServer(lanApp);

// ---------------------------------------------------------------------------
// 2. Main Desktop Web App + Local API + WebSocket Server (port 3000)
// ---------------------------------------------------------------------------
const app = express();
app.use(express.json({limit: MAX_HTTP_BYTES}));

const handleDesktopStatus = (_req: Request, res: Response) => {
  res.json(buildStatusPayload());
};

const handleDesktopRotateKey = (_req: Request, res: Response) => {
  config = {...config, pairingKey: generatePairingKey()};
  saveConfig(config);
  broadcastToDesktopUi('sync:pairing-rotated', {pairingKey: config.pairingKey});
  res.json(buildStatusPayload());
};

const handleDesktopSeed = (req: Request, res: Response) => {
  const snapshot = validateSnapshot(req.body?.snapshot);
  if (!snapshot) {
    res.status(400).json({error: 'Invalid snapshot payload.', code: 'BAD_REQUEST'});
    return;
  }
  writeDbSnapshot(snapshot);
  const now = Date.now();
  // Throttle data_changed WS hints to paired Android peers
  if (req.body?.notifyPeers !== false && now - lastDataChangedBroadcastAt > 1200) {
    lastDataChangedBroadcastAt = now;
    broadcastToLanPeers('data_changed', {
      summary: 'Desktop updated local family records.',
    });
  }
  res.json({ok: true, savedAt: now});
};

const handleDesktopGetPending = (_req: Request, res: Response) => {
  res.json({pending: pendingIncoming});
};

const handleDesktopDeletePending = (_req: Request, res: Response) => {
  pendingIncoming = null;
  res.json({ok: true});
};

const handleDesktopListBackups = (_req: Request, res: Response) => {
  res.json({backups: listBackupFiles()});
};

const handleDesktopReadBackup = (req: Request, res: Response) => {
  const target = safeResolveInside(BACKUPS_DIR, req.params.fileName);
  if (!target || !fs.existsSync(target)) {
    res.status(404).json({error: 'Backup file not found.', code: 'NOT_FOUND'});
    return;
  }
  try {
    const content = fs.readFileSync(target, 'utf-8');
    res.type('application/json').send(content);
  } catch {
    res.status(500).json({error: 'Unable to read backup file.', code: 'INTERNAL_ERROR'});
  }
};

const handleDesktopDiscover = async (_req: Request, res: Response) => {
  const hostIps = getLocalLanIps();
  const discoveredMap = new Map<string, DiscoveredPeer>();

  // Phase 1: mDNS discovery (_relate-me-sync._tcp.)
  const mdnsPeers = await discoverViaMdns(1400);
  for (const p of mdnsPeers) {
    discoveredMap.set(p.url, p);
  }

  // Phase 2: Private subnet HTTP scan fallback (checks /api/sync/status first, then /lan-sync/info)
  const subnets = [...new Set(hostIps.map((ip) => ip.split('.').slice(0, 3).join('.')))];
  if (subnets.length > 0) {
    const hostIpSet = new Set(hostIps);
    const candidates: string[] = [];
    for (const prefix of subnets.slice(0, 2)) {
      for (let i = 1; i <= 254; i++) {
        const ip = `${prefix}.${i}`;
        if (!hostIpSet.has(ip) && !discoveredMap.has(`http://${ip}:${LAN_SYNC_PORT}`)) {
          candidates.push(ip);
        }
      }
    }

    const BATCH_SIZE = 32;
    for (let i = 0; i < candidates.length; i += BATCH_SIZE) {
      const batch = candidates.slice(i, i + BATCH_SIZE);
      const results = await Promise.all(
        batch.map(async (ip): Promise<DiscoveredPeer | null> => {
          const start = Date.now();
          for (const probePath of ['/api/sync/status', '/lan-sync/info']) {
            try {
              const r = await fetchJsonWithTimeout(
                `http://${ip}:${LAN_SYNC_PORT}${probePath}`,
                {method: 'GET'},
                360,
              );
              if (!r.ok || !r.json || typeof r.json !== 'object') continue;
              const info = r.json as Record<string, unknown>;
              if (String(info.app || '') !== 'Relate-Me' && !info.deviceName) continue;
              return {
                url: `http://${ip}:${LAN_SYNC_PORT}`,
                ip,
                port: LAN_SYNC_PORT,
                deviceName: String(info.deviceName || `Device (${ip})`),
                deviceId: String(info.deviceId || ip),
                app: String(info.app || 'Relate-Me'),
                protocolVersion: Number(info.protocolVersion) || 1,
                source: 'subnet',
                latencyMs: Date.now() - start,
              };
            } catch {
              // Continue to next probe path
            }
          }
          return null;
        }),
      );
      for (const found of results) {
        if (found) discoveredMap.set(found.url, found);
      }
    }
  }

  const devices = Array.from(discoveredMap.values());
  res.json({
    devices,
    scannedSubnets: subnets.slice(0, 2),
    mdnsUsed: Boolean(bonjourInstance),
    message:
      devices.length === 0 && subnets.length === 0
        ? 'No private Wi-Fi or Hotspot subnet detected on this host.'
        : undefined,
  });
};

const handleDesktopPull = async (req: Request, res: Response) => {
  const parsedUrl = validateLanBaseUrl(req.body?.phoneUrl);
  if (!parsedUrl) {
    res.status(400).json({
      error: 'Enter a valid local Wi-Fi HTTP URL (e.g. http://192.168.1.42:8765 or http://192.168.137.1:8765).',
      code: 'BAD_REQUEST',
    });
    return;
  }
  const key = normalizePairingKey(String(req.body?.pairingKey || config.pairingKey));
  if (!/^[A-Z0-9]{4,16}$/.test(key)) {
    res.status(400).json({error: 'Enter a valid pairing key.', code: 'BAD_REQUEST'});
    return;
  }

  try {
    // Try official Android v1 endpoint first, fall back to legacy /lan-sync/snapshot
    let usedProtocol: 'api-sync-v1' | 'legacy-lan-sync-v1' = 'api-sync-v1';
    let resp = await fetchJsonWithTimeout(
      `${parsedUrl.origin}/api/sync/snapshot`,
      {
        method: 'GET',
        headers: {
          'X-Pairing-Key': key,
          Authorization: `Bearer ${key}`,
        },
      },
      6000,
    );
    if (resp.status === 404) {
      usedProtocol = 'legacy-lan-sync-v1';
      resp = await fetchJsonWithTimeout(
        `${parsedUrl.origin}/lan-sync/snapshot`,
        {
          method: 'GET',
          headers: {
            'X-Pairing-Key': key,
            Authorization: `Bearer ${key}`,
          },
        },
        6000,
      );
    }
    if (resp.status === 401) {
      res.status(401).json({
        error: 'HTTP 401 Unauthorized — Pairing Key does not match the Android app.',
        code: 'UNAUTHORIZED',
      });
      return;
    }
    if (resp.status === 429) {
      res.status(429).json({
        error: 'HTTP 429 Too Many Requests — Wait 30 seconds before retrying.',
        code: 'RATE_LIMITED',
      });
      return;
    }
    if (!resp.ok) {
      res.status(502).json({error: `Phone returned HTTP ${resp.status}.`, code: 'BAD_GATEWAY'});
      return;
    }
    const snapshot = validateSnapshot(resp.json);
    if (!snapshot) {
      res.status(422).json({
        error: 'Phone response was not a valid Relate-Me snapshot.',
        code: 'INVALID_SNAPSHOT',
      });
      return;
    }
    res.json({ok: true, phoneUrl: parsedUrl.origin, protocol: usedProtocol, snapshot});
  } catch (err) {
    res.status(502).json({
      error:
        err instanceof Error && err.name === 'AbortError'
          ? 'Connection timed out. Confirm both devices share the same Wi-Fi or Windows Hotspot.'
          : 'Could not reach the Android app on port 8765. Check Firewall and Wi-Fi.',
      code: 'UNREACHABLE',
    });
  }
};

const handleDesktopCommit = async (req: Request, res: Response) => {
  const snapshot = validateSnapshot(req.body?.snapshot);
  if (!snapshot) {
    res.status(400).json({error: 'Invalid snapshot payload.', code: 'BAD_REQUEST'});
    return;
  }
  const label = typeof req.body?.label === 'string' ? req.body.label.slice(0, 80) : 'pre-sync';
  const previous = readDbSnapshot();
  let backupFile: string | null = null;
  if (previous) {
    backupFile = writeBackupFile(previous, label).fileName;
  }
  const now = Date.now();
  const syncId = `sync_${crypto.randomBytes(4).toString('hex')}`;
  const stamped = {...snapshot, exportedAtMillis: now};
  writeDbSnapshot(stamped);
  config.lastSyncedAt = now;
  saveConfig(config);
  pendingIncoming = null;

  let pushedToPhone = false;
  let phonePushError: string | null = null;
  if (req.body?.phoneUrl) {
    const parsedUrl = validateLanBaseUrl(req.body.phoneUrl);
    if (parsedUrl) {
      const key = normalizePairingKey(String(req.body?.pairingKey || config.pairingKey));
      const commitBody = JSON.stringify({
        syncId,
        sourceDeviceId: config.deviceId,
        sourceDeviceName: config.deviceName,
        committedAtMillis: now,
        snapshot: stamped,
      });
      try {
        let pushResp = await fetchJsonWithTimeout(
          `${parsedUrl.origin}/api/sync/commit`,
          {
            method: 'POST',
            headers: {
              'Content-Type': 'application/json',
              'X-Pairing-Key': key,
              Authorization: `Bearer ${key}`,
            },
            body: commitBody,
          },
          6000,
        );
        if (pushResp.status === 404) {
          pushResp = await fetchJsonWithTimeout(
            `${parsedUrl.origin}/lan-sync/commit`,
            {
              method: 'POST',
              headers: {
                'Content-Type': 'application/json',
                'X-Pairing-Key': key,
                Authorization: `Bearer ${key}`,
              },
              body: JSON.stringify({snapshot: stamped}),
            },
            6000,
          );
        }
        if (pushResp.ok) {
          pushedToPhone = true;
        } else {
          phonePushError = `Phone push returned HTTP ${pushResp.status}.`;
        }
      } catch {
        phonePushError = 'Saved locally, but could not push updated snapshot back to phone.';
      }
    }
  }

  broadcastToLanPeers('sync_committed', {
    syncId,
    summary: `Committed ${countSnapshotRecords(stamped)} records from Desktop`,
  });
  broadcastToDesktopUi(
    'sync:committed',
    {
      snapshot: stamped,
      source: 'desktop',
      syncId,
      lastSyncedAt: now,
    },
    'sync_committed',
    {syncId, summary: `Committed ${countSnapshotRecords(stamped)} records`},
  );

  res.json({
    ok: true,
    syncId,
    backupFile,
    pushedToPhone,
    phonePushError,
    lastSyncedAt: now,
  });
};

// Mount desktop UI sync routes under both /api/desktop-sync/* and /api/sync/* (port 3000)
for (const prefix of ['/api/desktop-sync', '/api/sync']) {
  app.get(`${prefix}/status`, handleDesktopStatus);
  app.post(`${prefix}/rotate-key`, handleDesktopRotateKey);
  app.post(`${prefix}/seed`, handleDesktopSeed);
  app.get(`${prefix}/pending`, handleDesktopGetPending);
  app.delete(`${prefix}/pending`, handleDesktopDeletePending);
  app.get(`${prefix}/backups`, handleDesktopListBackups);
  app.get(`${prefix}/backups/:fileName`, handleDesktopReadBackup);
  app.post(`${prefix}/discover`, handleDesktopDiscover);
  app.post(`${prefix}/pull`, handleDesktopPull);
  app.post(`${prefix}/commit`, handleDesktopCommit);
}

async function startServers() {
  const staticDir = process.env.RELATE_ME_STATIC_DIR
    ? path.resolve(process.env.RELATE_ME_STATIC_DIR)
    : path.resolve(process.cwd(), 'dist');

  if (process.env.NODE_ENV === 'production' && fs.existsSync(staticDir)) {
    app.use(express.static(staticDir));
    app.get('*', (req, res, next) => {
      if (req.path.startsWith('/api/') || req.path.startsWith('/ws/')) {
        next();
        return;
      }
      res.sendFile(path.join(staticDir, 'index.html'));
    });
  } else {
    const {createServer: createViteServer} = await import('vite');
    const vite = await createViteServer({
      server: {
        middlewareMode: true,
        hmr: false,
        ws: false,
      },
      appType: 'spa',
    });
    // Prevent Vite's dev client from opening a failing port-24678 WebSocket when HMR is disabled.
    app.get('/@vite/client', (_req, res) => {
      res.type('application/javascript').send(`
const sheetsMap = new Map();
let lastInsertedStyle;
export function updateStyle(id, content) {
  let style = sheetsMap.get(id);
  if (!style) {
    style = document.createElement('style');
    style.setAttribute('type', 'text/css');
    style.setAttribute('data-vite-dev-id', id);
    style.textContent = content;
    if (!lastInsertedStyle) {
      document.head.appendChild(style);
      setTimeout(() => { lastInsertedStyle = undefined; }, 0);
    } else {
      lastInsertedStyle.insertAdjacentElement('afterend', style);
    }
    lastInsertedStyle = style;
  } else if (style.textContent !== content) {
    style.textContent = content;
  }
  sheetsMap.set(id, style);
}
export function removeStyle(id) {
  const style = sheetsMap.get(id);
  if (style && style.parentNode) {
    style.parentNode.removeChild(style);
    sheetsMap.delete(id);
  }
}
export function injectQuery(url, queryToInject) {
  if (!url || (url[0] !== '.' && url[0] !== '/')) return url;
  const pathname = url.replace(/[?#].*$/, '');
  const { search, hash } = new URL(url, 'http://vite.dev');
  return pathname + '?' + queryToInject + (search ? '&' + search.slice(1) : '') + (hash || '');
}
export function createHotContext() {
  const noop = () => {};
  return {
    data: {},
    accept: noop,
    acceptExports: noop,
    dispose: noop,
    prune: noop,
    decline: noop,
    invalidate: noop,
    on: noop,
    off: noop,
    send: noop,
  };
}
export class ErrorOverlay extends HTMLElement {
  constructor() { super(); }
  close() { this.remove(); }
}
`);
    });
    app.use(vite.middlewares);
  }

  const webServer = http.createServer(app);

  // Port 3000 WebSocket for local Desktop browser UI
  const desktopWss = new WebSocketServer({
    server: webServer,
    path: '/ws/host-sync',
    maxPayload: MAX_WS_PAYLOAD_BYTES,
  });

  const wireWsPingPong = (ws: WebSocket) => {
    ws.on('message', (data) => {
      try {
        const parsed = JSON.parse(String(data)) as {type?: string};
        if (parsed?.type === 'ping') {
          ws.send(JSON.stringify(buildAndroidWsEvent('pong')));
        }
      } catch {
        // Ignore malformed text frames
      }
    });
  };

  desktopWss.on('connection', (ws) => {
    desktopWsClients.add(ws);
    wireWsPingPong(ws);
    ws.send(
      JSON.stringify({
        ...buildAndroidWsEvent('hello', {summary: 'Desktop UI live channel ready'}),
        event: 'sync:hello',
        payload: {
          app: 'Relate-Me',
          deviceId: config.deviceId,
          deviceName: config.deviceName,
          lanServerListening,
          lastSyncedAt: config.lastSyncedAt,
          wsClientCount: desktopWsClients.size + lanWsClients.size,
        },
        ts: Date.now(),
      }),
    );
    broadcastToDesktopUi('sync:presence', {wsClientCount: desktopWsClients.size + lanWsClients.size});

    ws.on('close', () => {
      desktopWsClients.delete(ws);
      broadcastToDesktopUi('sync:presence', {wsClientCount: desktopWsClients.size + lanWsClients.size});
    });
    ws.on('error', () => {
      desktopWsClients.delete(ws);
    });
  });

  // Port 8765 WebSocket for paired Android peers (enforces X-Pairing-Key or ?key=)
  const lanWss = new WebSocketServer({
    noServer: true,
    maxPayload: MAX_WS_PAYLOAD_BYTES,
  });

  lanServer.on('upgrade', (req, socket, head) => {
    let pathname = '';
    try {
      pathname = new URL(req.url || '/', 'http://localhost').pathname;
    } catch {
      socket.destroy();
      return;
    }
    if (pathname !== '/ws/host-sync') {
      socket.write('HTTP/1.1 404 Not Found\r\n\r\n');
      socket.destroy();
      return;
    }
    const ip = getClientIp(req);
    const key = extractIncomingKeyFromHttp(req, true);
    const auth = checkAuthWithRateLimit(ip, key, config.pairingKey);
    if (!auth.allowed) {
      const headers = [`HTTP/1.1 ${auth.status} ${auth.status === 429 ? 'Too Many Requests' : 'Unauthorized'}`];
      if (auth.retryAfterSec) headers.push(`Retry-After: ${auth.retryAfterSec}`);
      headers.push('Connection: close', '', '');
      socket.write(headers.join('\r\n'));
      socket.destroy();
      return;
    }
    lanWss.handleUpgrade(req, socket, head, (ws) => {
      lanWss.emit('connection', ws, req);
    });
  });

  lanWss.on('connection', (ws) => {
    lanWsClients.add(ws);
    wireWsPingPong(ws);
    ws.send(JSON.stringify(buildAndroidWsEvent('hello', {summary: 'Connected to Relate-Me Desktop'})));
    broadcastToDesktopUi('sync:presence', {wsClientCount: desktopWsClients.size + lanWsClients.size});

    ws.on('close', () => {
      lanWsClients.delete(ws);
      broadcastToDesktopUi('sync:presence', {wsClientCount: desktopWsClients.size + lanWsClients.size});
    });
    ws.on('error', () => {
      lanWsClients.delete(ws);
    });
  });

  lanServer.on('error', (err: NodeJS.ErrnoException) => {
    lanServerListening = false;
    lanServerError =
      err.code === 'EADDRINUSE'
        ? `Port ${LAN_SYNC_PORT} is already in use.`
        : `Port ${LAN_SYNC_PORT} unavailable (${err.code || err.message}).`;
    console.warn(`[Relate-Me LAN Sync] ${lanServerError}`);
  });

  lanServer.listen(LAN_SYNC_PORT, '0.0.0.0', () => {
    lanServerListening = true;
    lanServerError = null;
    startMdnsAdvertiser();
    console.log(
      `[Relate-Me LAN Sync] Dual-protocol (/api/sync/* + /lan-sync/*) listening on http://0.0.0.0:${LAN_SYNC_PORT}`,
    );
  });

  webServer.listen(WEB_PORT, '0.0.0.0', () => {
    console.log(`[Relate-Me Desktop] Listening on http://0.0.0.0:${WEB_PORT}`);
    console.log(`[Relate-Me Sync] Data dir: ${DATA_DIR} | Pairing key ready`);
  });

  const shutdown = () => {
    try {
      bonjourInstance?.unpublishAll();
      bonjourInstance?.destroy();
    } catch {
      // Ignore mDNS cleanup errors
    }
    for (const c of [...desktopWsClients, ...lanWsClients]) {
      try {
        c.close();
      } catch {
        // Ignore close errors during shutdown
      }
    }
    try {
      lanServer.close();
    } catch {
      // Ignore
    }
    try {
      webServer.close(() => process.exit(0));
    } catch {
      process.exit(0);
    }
  };

  process.on('SIGINT', shutdown);
  process.on('SIGTERM', shutdown);
}

startServers().catch((err) => {
  console.error('[Relate-Me Server] Fatal startup error:', err);
  process.exit(1);
});
