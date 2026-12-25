import React, {useCallback, useEffect, useState} from 'react';
import QRCode from 'qrcode';
import {
  AlertTriangle,
  Check,
  ChevronDown,
  ChevronUp,
  Copy,
  HardDrive,
  Laptop,
  RefreshCw,
  RotateCw,
  Smartphone,
  Wifi,
  WifiOff,
  X,
} from 'lucide-react';
import {RelateMeSnapshot} from '../domain/syncAndBackup';

export interface LanSyncStatusPayload {
  app: string;
  protocol: string;
  deviceId: string;
  deviceName: string;
  pairingKey: string;
  lanPort: number;
  webPort: number;
  wsPath: string;
  hostIps: string[];
  lanUrls: string[];
  primaryLanUrl: string;
  lanServerListening: boolean;
  lanServerError: string | null;
  mdnsAdvertising?: boolean;
  protocolsSupported?: string[];
  wsClientCount: number;
  lastSyncedAt: number | null;
  snapshotUpdatedAt: number | null;
  backupCount: number;
  hasPendingIncoming: boolean;
  pendingIncomingMeta: {
    id: string;
    receivedAt: number;
    fromDeviceName: string;
    fromDeviceId: string;
  } | null;
  dataDir: string;
}

export interface DiscoveredDevice {
  url: string;
  ip: string;
  port: number;
  deviceName: string;
  deviceId: string;
  app: string;
  latencyMs: number;
  source?: 'mdns' | 'subnet';
}

export interface DiskBackupItem {
  fileName: string;
  label: string;
  createdAt: number;
  sizeBytes: number;
}

export interface IncomingReviewSource {
  phoneUrl?: string;
  pairingKey?: string;
  sourceLabel: string;
}

interface LanWifiSyncPanelProps {
  wsConnected: boolean;
  refreshToken: number;
  onOpenReview: (snapshot: RelateMeSnapshot, source: IncomingReviewSource) => void;
  onNotify: (message: string, tone?: 'info' | 'success' | 'warning' | 'error') => void;
  compact?: boolean;
}

function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

export const LanWifiSyncPanel: React.FC<LanWifiSyncPanelProps> = ({
  wsConnected,
  refreshToken,
  onOpenReview,
  onNotify,
  compact = false,
}) => {
  const [status, setStatus] = useState<LanSyncStatusPayload | null>(null);
  const [statusError, setStatusError] = useState<string | null>(null);
  const [selectedLanUrl, setSelectedLanUrl] = useState('');
  const [qrDataUrl, setQrDataUrl] = useState('');
  const [copiedField, setCopiedField] = useState<'url' | 'key' | null>(null);

  const [phoneUrl, setPhoneUrl] = useState('');
  const [phoneKey, setPhoneKey] = useState('');
  const [scanning, setScanning] = useState(false);
  const [scanNote, setScanNote] = useState<string | null>(null);
  const [devices, setDevices] = useState<DiscoveredDevice[]>([]);
  const [pulling, setPulling] = useState(false);
  const [rotating, setRotating] = useState(false);
  const [loadingPending, setLoadingPending] = useState(false);

  const [backups, setBackups] = useState<DiskBackupItem[]>([]);
  const [showTips, setShowTips] = useState(false);
  const [showBackups, setShowBackups] = useState(!compact);

  const fetchStatusAndBackups = useCallback(async () => {
    try {
      const [statusRes, backupsRes] = await Promise.all([
        fetch('/api/sync/status', {cache: 'no-store'}),
        fetch('/api/sync/backups', {cache: 'no-store'}),
      ]);
      if (!statusRes.ok) {
        throw new Error(`Sync service responded with HTTP ${statusRes.status}.`);
      }
      const nextStatus = (await statusRes.json()) as LanSyncStatusPayload;
      setStatus(nextStatus);
      setStatusError(null);
      setSelectedLanUrl((prev) => {
        if (prev && nextStatus.lanUrls.includes(prev)) return prev;
        return nextStatus.primaryLanUrl;
      });
      if (backupsRes.ok) {
        const bJson = (await backupsRes.json()) as {backups?: DiskBackupItem[]};
        setBackups(Array.isArray(bJson.backups) ? bJson.backups : []);
      }
    } catch {
      setStatusError(
        'Local Wi-Fi sync backend is unreachable. Run via the desktop server or Electron wrapper to enable port 8765 sync.',
      );
    }
  }, []);

  useEffect(() => {
    fetchStatusAndBackups();
  }, [fetchStatusAndBackups, refreshToken]);

  useEffect(() => {
    if (!status || !selectedLanUrl) {
      setQrDataUrl('');
      return;
    }
    let cancelled = false;
    const payload = JSON.stringify({
      app: 'Relate-Me',
      protocol: 'cadence-lan-v1',
      url: selectedLanUrl,
      pairingKey: status.pairingKey,
      wsPath: status.wsPath || '/ws/host-sync',
      webPort: status.webPort,
    });
    QRCode.toDataURL(payload, {
      width: 172,
      margin: 1,
      errorCorrectionLevel: 'M',
      color: {
        dark: '#1c2a29',
        light: '#ffffff',
      },
    })
      .then((url) => {
        if (!cancelled) setQrDataUrl(url);
      })
      .catch(() => {
        if (!cancelled) setQrDataUrl('');
      });
    return () => {
      cancelled = true;
    };
  }, [status, selectedLanUrl]);

  const copyText = async (value: string, field: 'url' | 'key') => {
    try {
      await navigator.clipboard.writeText(value);
      setCopiedField(field);
      onNotify(field === 'key' ? 'Pairing key copied.' : 'Desktop URL copied.', 'success');
      window.setTimeout(() => setCopiedField(null), 1600);
    } catch {
      onNotify('Copy failed — select and copy manually.', 'warning');
    }
  };

  const handleRotateKey = async () => {
    setRotating(true);
    try {
      const res = await fetch('/api/sync/rotate-key', {method: 'POST'});
      if (!res.ok) throw new Error('Could not rotate pairing key.');
      const next = (await res.json()) as LanSyncStatusPayload;
      setStatus(next);
      onNotify('Generated a new 6-character pairing key.', 'info');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Rotate failed.', 'error');
    } finally {
      setRotating(false);
    }
  };

  const handleDiscover = async () => {
    setScanning(true);
    setScanNote(null);
    setDevices([]);
    try {
      const res = await fetch('/api/sync/discover', {method: 'POST'});
      const data = (await res.json()) as {
        devices?: DiscoveredDevice[];
        scannedSubnets?: string[];
        message?: string;
      };
      const found = Array.isArray(data.devices) ? data.devices : [];
      setDevices(found);
      if (found.length > 0) {
        const mdnsCount = found.filter((d) => d.source === 'mdns').length;
        const suffix = mdnsCount > 0 ? ` (${mdnsCount} via mDNS)` : '';
        setScanNote(
          `Found ${found.length} device${found.length === 1 ? '' : 's'} on port 8765${suffix}.`,
        );
        if (!phoneUrl) setPhoneUrl(found[0].url);
      } else {
        const subnets = data.scannedSubnets?.length ? ` (${data.scannedSubnets.join(', ')}.x)` : '';
        setScanNote(
          data.message ||
            `No phones responded on port 8765${subnets}. Open Relate-Me on Android and enter its URL below.`,
        );
      }
    } catch {
      setScanNote('Discovery scan failed. Check that both devices share the same Wi-Fi or Hotspot.');
    } finally {
      setScanning(false);
    }
  };

  const handlePullNow = async (e: React.FormEvent) => {
    e.preventDefault();
    const target = phoneUrl.trim();
    if (!target) {
      onNotify('Enter your Android phone URL (e.g. http://192.168.1.42:8765).', 'warning');
      return;
    }
    setPulling(true);
    try {
      const effectiveKey = (phoneKey.trim() || status?.pairingKey || '').toUpperCase();
      const res = await fetch('/api/sync/pull', {
        method: 'POST',
        headers: {'Content-Type': 'application/json'},
        body: JSON.stringify({phoneUrl: target, pairingKey: effectiveKey}),
      });
      const data = (await res.json()) as {
        ok?: boolean;
        error?: string;
        code?: string;
        phoneUrl?: string;
        snapshot?: RelateMeSnapshot;
      };
      if (!res.ok || !data.snapshot) {
        if (res.status === 429 || data.code === 'RATE_LIMITED') {
          onNotify(
            data.error || 'Too many failed pairing attempts — wait 30 seconds before retrying.',
            'warning',
          );
          return;
        }
        onNotify(data.error || 'Could not pull snapshot from phone.', 'error');
        return;
      }
      onOpenReview(data.snapshot, {
        phoneUrl: data.phoneUrl || target,
        pairingKey: effectiveKey,
        sourceLabel: `From Android (${data.phoneUrl || target})`,
      });
    } catch {
      onNotify('Unable to reach desktop sync API.', 'error');
    } finally {
      setPulling(false);
    }
  };

  const handleReviewPending = async () => {
    setLoadingPending(true);
    try {
      const res = await fetch('/api/sync/pending', {cache: 'no-store'});
      const data = (await res.json()) as {
        pending?: {
          fromDeviceName: string;
          snapshot: RelateMeSnapshot;
        } | null;
      };
      if (!data.pending?.snapshot) {
        onNotify('No pending incoming sync found.', 'info');
        fetchStatusAndBackups();
        return;
      }
      onOpenReview(data.pending.snapshot, {
        sourceLabel: `Pushed by ${data.pending.fromDeviceName || 'Android Device'}`,
      });
    } catch {
      onNotify('Could not load incoming Android snapshot.', 'error');
    } finally {
      setLoadingPending(false);
    }
  };

  const handleRestoreDiskBackup = async (fileName: string, label: string) => {
    try {
      const res = await fetch(`/api/sync/backups/${encodeURIComponent(fileName)}`, {
        cache: 'no-store',
      });
      if (!res.ok) throw new Error('Backup file unavailable.');
      const parsed = (await res.json()) as {snapshot?: RelateMeSnapshot};
      const snap = parsed.snapshot ?? (parsed as unknown as RelateMeSnapshot);
      onOpenReview(snap, {
        sourceLabel: `Disk Backup: ${label}`,
      });
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Failed to open backup.', 'error');
    }
  };

  if (statusError && !status) {
    return (
      <div className="rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface-alt)]/50 p-4 text-xs text-[var(--rm-ink-muted)]">
        <div className="flex items-start gap-2.5">
          <WifiOff className="mt-0.5 h-4 w-4 shrink-0 text-[var(--rm-ink-muted)]" />
          <div className="space-y-1">
            <p className="font-semibold text-[var(--rm-ink)]">Direct Wi-Fi Sync Unavailable</p>
            <p className="leading-relaxed">{statusError}</p>
            <button
              type="button"
              onClick={fetchStatusAndBackups}
              className="mt-2 inline-flex items-center gap-1.5 rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] px-3 py-1.5 text-xs font-medium text-[var(--rm-ink)] hover:border-[var(--rm-primary)] cursor-pointer"
            >
              <RefreshCw className="h-3.5 w-3.5" />
              Retry Connection
            </button>
          </div>
        </div>
      </div>
    );
  }

  const lanUrls = status?.lanUrls.length
    ? status.lanUrls
    : [status?.primaryLanUrl || 'http://192.168.137.1:8765'];

  return (
    <div className="space-y-4">
      {/* Live Host Status Bar */}
      <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface-alt)]/55 px-3.5 py-2.5 text-xs">
        <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
          <span className="inline-flex items-center gap-1.5 font-semibold text-[var(--rm-ink)]">
            {status?.lanServerListening ? (
              <Wifi className="h-3.5 w-3.5 text-emerald-600 dark:text-emerald-400" />
            ) : (
              <AlertTriangle className="h-3.5 w-3.5 text-amber-600 dark:text-amber-400" />
            )}
            <span className="tabular-nums">
              {status?.lanServerListening
                ? `Host listening · port ${status.lanPort}`
                : status?.lanServerError || 'LAN listener starting…'}
            </span>
          </span>
          <span className="text-[var(--rm-ink-muted)] tabular-nums">
            Live link: {wsConnected ? 'Connected' : 'Reconnecting'}
          </span>
          {status?.mdnsAdvertising && (
            <span className="text-[var(--rm-ink-muted)]">
              mDNS: _relate-me-sync._tcp.
            </span>
          )}
          <span className="text-[var(--rm-ink-muted)] tabular-nums">
            Last sync:{' '}
            {status?.lastSyncedAt
              ? new Date(status.lastSyncedAt).toLocaleTimeString([], {
                  hour: '2-digit',
                  minute: '2-digit',
                })
              : 'Never'}
          </span>
        </div>
        <button
          type="button"
          onClick={fetchStatusAndBackups}
          className="inline-flex items-center gap-1 rounded-md border border-[var(--rm-border)] bg-[var(--rm-surface)] px-2.5 py-1 text-[11px] font-medium text-[var(--rm-ink)] hover:border-[var(--rm-primary)] cursor-pointer"
        >
          <RefreshCw className="h-3 w-3" />
          Refresh
        </button>
      </div>

      {/* Incoming Android Push Banner */}
      {status?.hasPendingIncoming && (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[var(--rm-primary)]/40 bg-[var(--rm-primary-container)] px-4 py-3 text-xs text-[var(--rm-on-primary-container)]">
          <div className="flex items-start gap-2.5">
            <Smartphone className="mt-0.5 h-4 w-4 shrink-0" />
            <div>
              <p className="font-semibold">
                Incoming sync from {status.pendingIncomingMeta?.fromDeviceName || 'Android Phone'}
              </p>
              <p className="opacity-85 tabular-nums">
                Received{' '}
                {status.pendingIncomingMeta?.receivedAt
                  ? new Date(status.pendingIncomingMeta.receivedAt).toLocaleTimeString()
                  : 'just now'}{' '}
                — review every difference before committing.
              </p>
            </div>
          </div>
          <button
            type="button"
            disabled={loadingPending}
            onClick={handleReviewPending}
            className="rounded-lg bg-[var(--rm-primary)] px-3.5 py-1.5 text-xs font-semibold text-[var(--rm-on-primary)] hover:opacity-90 disabled:opacity-50 cursor-pointer"
          >
            {loadingPending ? 'Opening…' : 'Review Incoming Sync'}
          </button>
        </div>
      )}

      {/* Desktop Host Details + QR Code */}
      <div className="grid gap-4 rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-4 md:grid-cols-[1fr_auto]">
        <div className="space-y-3.5 min-w-0">
          <div>
            <div className="mb-1 flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-wide text-[var(--rm-ink-muted)]">
              <Laptop className="h-3.5 w-3.5" />
              Desktop Wi-Fi URL (enter on Android)
            </div>
            <div className="flex flex-wrap items-center gap-2">
              {lanUrls.length > 1 ? (
                <select
                  value={selectedLanUrl}
                  onChange={(e) => setSelectedLanUrl(e.target.value)}
                  className="min-w-0 flex-1 rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 font-mono-num text-xs text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
                >
                  {lanUrls.map((u) => (
                    <option key={u} value={u}>
                      {u}
                      {u.includes('192.168.137.') ? ' (Hotspot)' : ''}
                    </option>
                  ))}
                </select>
              ) : (
                <div className="min-w-0 flex-1 truncate rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 font-mono-num text-xs text-[var(--rm-ink)]">
                  {selectedLanUrl || 'http://192.168.137.1:8765'}
                </div>
              )}
              <button
                type="button"
                onClick={() => copyText(selectedLanUrl, 'url')}
                className="inline-flex shrink-0 items-center gap-1.5 rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-xs font-medium text-[var(--rm-ink)] hover:border-[var(--rm-primary)] cursor-pointer"
              >
                {copiedField === 'url' ? (
                  <Check className="h-3.5 w-3.5 text-emerald-600" />
                ) : (
                  <Copy className="h-3.5 w-3.5" />
                )}
                {copiedField === 'url' ? 'Copied' : 'Copy'}
              </button>
            </div>
            {status && status.hostIps.length === 0 && (
              <p className="mt-1.5 text-[11px] text-[var(--rm-ink-muted)]">
                No private Wi-Fi adapter detected on this host yet. On Windows, enable Wi-Fi or Mobile Hotspot (<span className="font-mono-num">192.168.137.1</span>).
              </p>
            )}
          </div>

          <div>
            <div className="mb-1 text-[11px] font-semibold uppercase tracking-wide text-[var(--rm-ink-muted)]">
              6-Character Pairing Key
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <span className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-4 py-2 font-mono-num text-base font-bold tracking-[0.22em] text-[var(--rm-ink)] select-all">
                {status?.pairingKey || '------'}
              </span>
              <button
                type="button"
                onClick={() => status && copyText(status.pairingKey, 'key')}
                className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-xs font-medium text-[var(--rm-ink)] hover:border-[var(--rm-primary)] cursor-pointer"
              >
                {copiedField === 'key' ? (
                  <Check className="h-3.5 w-3.5 text-emerald-600" />
                ) : (
                  <Copy className="h-3.5 w-3.5" />
                )}
                Copy Key
              </button>
              <button
                type="button"
                disabled={rotating}
                onClick={handleRotateKey}
                className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--rm-border)] px-3 py-2 text-xs font-medium text-[var(--rm-ink-muted)] hover:border-[var(--rm-primary)] hover:text-[var(--rm-ink)] disabled:opacity-50 cursor-pointer"
              >
                <RotateCw className={`h-3.5 w-3.5 ${rotating ? 'animate-spin' : ''}`} />
                Rotate Key
              </button>
            </div>
          </div>

          <p className="text-[11px] leading-relaxed text-[var(--rm-ink-muted)]">
            Every change synced over Wi-Fi opens <span className="font-semibold text-[var(--rm-ink)]">Master Review</span> so you approve every difference before saving. Supports Android <span className="font-mono-num">/api/sync/*</span> and legacy <span className="font-mono-num">/lan-sync/*</span> with <span className="font-mono-num">X-Pairing-Key</span> (30s lockout after 5 wrong tries).
          </p>
        </div>

        {/* Local QR Code (rendered as data URL image, zero HTML injection) */}
        <div className="flex flex-col items-center justify-center rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface-alt)]/40 p-3 text-center">
          {qrDataUrl ? (
            <img
              src={qrDataUrl}
              alt="Relate-Me Wi-Fi pairing QR code"
              width={148}
              height={148}
              className="h-[148px] w-[148px] rounded-lg border border-[var(--rm-border)] bg-white p-1"
            />
          ) : (
            <div className="flex h-[148px] w-[148px] items-center justify-center rounded-lg border border-dashed border-[var(--rm-border)] bg-white text-[11px] text-slate-500">
              Generating QR…
            </div>
          )}
          <span className="mt-2 text-[11px] font-medium text-[var(--rm-ink-muted)]">
            Scan from Android app
          </span>
        </div>
      </div>

      {/* Discover Phones & Pull From Android */}
      <div className="space-y-3 rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <Smartphone className="h-4 w-4 text-[var(--rm-primary)]" />
            <h3 className="text-sm font-semibold text-[var(--rm-ink)]">
              Connect to Relate-Me Android
            </h3>
          </div>
          <button
            type="button"
            disabled={scanning}
            onClick={handleDiscover}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-1.5 text-xs font-medium text-[var(--rm-ink)] hover:border-[var(--rm-primary)] disabled:opacity-55 cursor-pointer"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${scanning ? 'animate-spin' : ''}`} />
            {scanning ? 'Scanning Subnet…' : 'Discover Phones'}
          </button>
        </div>

        {scanNote && (
          <p className="text-xs text-[var(--rm-ink-muted)]">{scanNote}</p>
        )}

        {devices.length > 0 && (
          <div className="divide-y divide-[var(--rm-border)] rounded-lg border border-[var(--rm-border)]">
            {devices.map((dev) => (
              <div
                key={dev.url}
                className="flex items-center justify-between gap-3 px-3 py-2 text-xs"
              >
                <div className="min-w-0">
                  <div className="flex items-center gap-2">
                    <p className="truncate font-semibold text-[var(--rm-ink)]">{dev.deviceName}</p>
                    <span className="shrink-0 rounded border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-1.5 py-0.5 text-[10px] font-medium text-[var(--rm-ink-muted)]">
                      {dev.source === 'mdns' ? 'mDNS' : 'Subnet'}
                    </span>
                  </div>
                  <p className="font-mono-num text-[11px] text-[var(--rm-ink-muted)]">
                    {dev.url} · {dev.latencyMs} ms
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => {
                    setPhoneUrl(dev.url);
                    onNotify(`Selected ${dev.deviceName}.`, 'info');
                  }}
                  className="shrink-0 rounded-md border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-2.5 py-1 text-[11px] font-medium text-[var(--rm-ink)] hover:border-[var(--rm-primary)] cursor-pointer"
                >
                  Select
                </button>
              </div>
            ))}
          </div>
        )}

        <div className="flex flex-wrap items-center gap-2 text-[11px] text-[var(--rm-ink-muted)]">
          <span>Quick preset:</span>
          <button
            type="button"
            onClick={() => setPhoneUrl('http://192.168.137.1:8765')}
            className="rounded-md border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-2 py-0.5 font-mono-num text-[11px] text-[var(--rm-ink)] hover:border-[var(--rm-primary)] cursor-pointer"
          >
            Windows Hotspot (192.168.137.1:8765)
          </button>
        </div>

        <form onSubmit={handlePullNow} className="grid gap-2 sm:grid-cols-[1fr_140px_auto]">
          <input
            type="text"
            value={phoneUrl}
            onChange={(e) => setPhoneUrl(e.target.value)}
            placeholder="Phone URL, e.g. http://192.168.1.42:8765"
            className="min-w-0 rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 font-mono-num text-xs text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
          />
          <input
            type="text"
            value={phoneKey}
            onChange={(e) => setPhoneKey(e.target.value.toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 12))}
            placeholder={status?.pairingKey ? `Key (${status.pairingKey})` : 'Phone key'}
            className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 font-mono-num text-xs uppercase text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
          />
          <button
            type="submit"
            disabled={pulling}
            className="inline-flex items-center justify-center gap-1.5 rounded-lg bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] hover:opacity-90 disabled:opacity-50 cursor-pointer"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${pulling ? 'animate-spin' : ''}`} />
            {pulling ? 'Syncing…' : 'Sync Now'}
          </button>
        </form>
      </div>

      {/* Server Disk Backups */}
      <div className="rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)]">
        <button
          type="button"
          onClick={() => setShowBackups((v) => !v)}
          className="flex w-full items-center justify-between px-4 py-3 text-left text-xs font-semibold text-[var(--rm-ink)] cursor-pointer"
        >
          <span className="inline-flex items-center gap-2 tabular-nums">
            <HardDrive className="h-3.5 w-3.5 text-[var(--rm-primary)]" />
            Server Disk Backups ({backups.length}/20)
          </span>
          {showBackups ? <ChevronUp className="h-4 w-4" /> : <ChevronDown className="h-4 w-4" />}
        </button>
        {showBackups && (
          <div className="border-t border-[var(--rm-border)] px-4 py-3">
            {backups.length === 0 ? (
              <p className="text-xs text-[var(--rm-ink-muted)]">
                Timestamped backups are saved automatically on disk before every Wi-Fi sync commit.
              </p>
            ) : (
              <div className="max-h-44 divide-y divide-[var(--rm-border)] overflow-y-auto rounded-lg border border-[var(--rm-border)]">
                {backups.map((b) => (
                  <div
                    key={b.fileName}
                    className="flex items-center justify-between gap-2 px-3 py-2 text-xs"
                  >
                    <div className="min-w-0">
                      <p className="truncate font-medium text-[var(--rm-ink)]">{b.label}</p>
                      <p className="font-mono-num text-[11px] text-[var(--rm-ink-muted)]">
                        {new Date(b.createdAt).toLocaleString()} · {formatBytes(b.sizeBytes)}
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => handleRestoreDiskBackup(b.fileName, b.label)}
                      className="shrink-0 rounded border border-[var(--rm-border)] px-2.5 py-1 text-[11px] font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
                    >
                      Review & Restore
                    </button>
                  </div>
                ))}
              </div>
            )}
          </div>
        )}
      </div>

      {/* Troubleshooting & Windows Hotspot Guide */}
      <div className="rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface-alt)]/40">
        <button
          type="button"
          onClick={() => setShowTips((v) => !v)}
          className="flex w-full items-center justify-between px-4 py-2.5 text-left text-xs font-medium text-[var(--rm-ink)] cursor-pointer"
        >
          <span>Wi-Fi Hotspot & Firewall Troubleshooting</span>
          {showTips ? <ChevronUp className="h-4 w-4" /> : <ChevronDown className="h-4 w-4" />}
        </button>
        {showTips && (
          <div className="border-t border-[var(--rm-border)] px-4 py-3 text-xs text-[var(--rm-ink-muted)]">
            <div className="overflow-x-auto">
              <table className="w-full border-collapse text-left text-[11px]">
                <thead>
                  <tr className="border-b border-[var(--rm-border)] text-[var(--rm-ink)]">
                    <th className="py-1.5 pr-3 font-semibold">Symptom</th>
                    <th className="py-1.5 font-semibold">Fix</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[var(--rm-border)]">
                  <tr>
                    <td className="py-1.5 pr-3 font-medium text-[var(--rm-ink)]">Unable to reach port 8765</td>
                    <td className="py-1.5">Allow TCP ports 3000 and 8765 on Private network in Windows Defender Firewall, or connect via Windows Mobile Hotspot (192.168.137.1).</td>
                  </tr>
                  <tr>
                    <td className="py-1.5 pr-3 font-medium text-[var(--rm-ink)]">HTTP 401 Unauthorized</td>
                    <td className="py-1.5">Re-enter the exact 6-character Pairing Key above or re-scan the QR code (keys are case-insensitive).</td>
                  </tr>
                  <tr>
                    <td className="py-1.5 pr-3 font-medium text-[var(--rm-ink)]">Discover finds no phone</td>
                    <td className="py-1.5">Keep Relate-Me open on Android with Wi-Fi sync active, disable guest Wi-Fi client isolation, or paste the phone URL directly.</td>
                  </tr>
                  <tr>
                    <td className="py-1.5 pr-3 font-medium text-[var(--rm-ink)]">Cloud preview URL</td>
                    <td className="py-1.5">Cloud previews cannot reach your home Wi-Fi IP. Run the Windows Electron build locally to sync directly with your phone.</td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};

/* Quick-access modal triggered from the sidebar Wi-Fi Sync button */
export const LanSyncQuickModal: React.FC<{
  wsConnected: boolean;
  refreshToken: number;
  onClose: () => void;
  onOpenReview: (snapshot: RelateMeSnapshot, source: IncomingReviewSource) => void;
  onNotify: (message: string, tone?: 'info' | 'success' | 'warning' | 'error') => void;
}> = ({wsConnected, refreshToken, onClose, onOpenReview, onNotify}) => (
  <div
    className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
    onClick={onClose}
  >
    <div
      className="flex max-h-[90vh] w-full max-w-2xl flex-col overflow-hidden rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] shadow-2xl"
      onClick={(e) => e.stopPropagation()}
    >
      <div className="flex items-center justify-between border-b border-[var(--rm-border)] px-5 py-3.5">
        <div className="flex items-center gap-2.5">
          <Wifi className="h-4 w-4 text-[var(--rm-primary)]" />
          <div>
            <h2 className="text-base font-bold text-[var(--rm-ink)]">Local Wi-Fi Sync</h2>
            <p className="text-[11px] text-[var(--rm-ink-muted)]">
              Pair Relate-Me Desktop with Android over port 8765
            </p>
          </div>
        </div>
        <button
          type="button"
          onClick={onClose}
          className="rounded-md p-1 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] hover:text-[var(--rm-ink)] cursor-pointer"
          aria-label="Close Wi-Fi Sync"
        >
          <X className="h-4 w-4" />
        </button>
      </div>
      <div className="overflow-y-auto p-5">
        <LanWifiSyncPanel
          wsConnected={wsConnected}
          refreshToken={refreshToken}
          onOpenReview={(snap, src) => {
            onClose();
            onOpenReview(snap, src);
          }}
          onNotify={onNotify}
          compact
        />
      </div>
    </div>
  </div>
);
