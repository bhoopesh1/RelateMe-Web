# Relate-Me Desktop & Android Local Wi-Fi Sync Guide (Electron Packaging)

This guide matches the Cadence port `8765` local Wi-Fi sync protocol for **Relate-Me Desktop** on Windows. It bundles the React UI and local Express/WebSocket/LAN server into a standalone Windows desktop app that pairs directly with **Relate-Me Android**.

---

## 1. Sync Protocol Summary

| Setting | Value |
| --- | --- |
| Desktop Web UI & API | `http://localhost:3000` (configurable via `PORT`) |
| Android LAN Sync Server | `http://0.0.0.0:8765` (configurable via `LAN_SYNC_PORT`) |
| mDNS Service Type | `_relate-me-sync._tcp.` (`RelateMe-*` prefix) |
| Live WebSocket Channel | `ws://<host>:3000/ws/host-sync` and `ws://<host>:8765/ws/host-sync` |
| Auth Header | `X-Pairing-Key: <6-char>` or `Authorization: Bearer <6-char>` (30s lockout after 5 wrong tries) |
| Payload Caps | `10 MB` HTTP JSON snapshot / `1 MB` WebSocket message |
| Local Data Directory | `RELATE_ME_DATA_DIR` (defaults to `./.relate-me-data`) |
| Primary DB Snapshot | `<RELATE_ME_DATA_DIR>/relate-me-db.json` |
| Pairing Config | `<RELATE_ME_DATA_DIR>/pairing-config.json` |
| Automatic Disk Backups | `<RELATE_ME_DATA_DIR>/backups/` (keeps newest 20) |

### Endpoints Exposed on Port `8765` (Dual Protocol)

**Official Android v1 (`/api/sync/*`)**
- `GET /api/sync/status` — host status, `protocolVersion: 1`, `hostRole: "desktop"`
- `POST /api/sync/pair` — validates 6-character pairing key (constant-time + rate limit)
- `GET /api/sync/snapshot` — returns the 10-collection snapshot (`X-Pairing-Key` required)
- `POST /api/sync/snapshot` — queues an incoming snapshot from Android for **Master Review** (`X-Pairing-Key` required)
- `POST /api/sync/commit` — creates a pre-commit disk backup, saves approved snapshot, returns `{ accepted, syncId, appliedCount, backupId, committedAtMillis, message }`

**Legacy Compatibility (`/lan-sync/*`)**
- `GET /lan-sync/info` — public device metadata (used by discovery scans)
- `GET /lan-sync/ws-info` — returns WebSocket path and web port
- `GET /lan-sync/snapshot` — returns the 10-collection snapshot (pairing key required)
- `POST /lan-sync/push` — queues an incoming snapshot from Android and triggers a live **Master Review** alert on Desktop (pairing key required)
- `POST /lan-sync/commit` — writes a pre-commit disk backup, saves the approved snapshot, and broadcasts `sync:committed` (pairing key required)

---

## 2. Build the Web App & Standalone Server Bundle

Run from your Relate-Me Desktop repository root (PowerShell):

```powershell
# 1. Install dependencies
npm install

# 2. Build the React + Vite frontend into dist/
npm run build

# 3. Bundle server.ts into a single CommonJS file (server.cjs)
npm run bundle:server
```

Copy the built assets into your Electron wrapper folder:

```powershell
$ELECTRON_DIR = "..\RelateMeElectron"
New-Item -ItemType Directory -Force -Path $ELECTRON_DIR | Out-Null

# Replace app-web/ with fresh dist/ output
Remove-Item -Recurse -Force "$ELECTRON_DIR\app-web" -ErrorAction SilentlyContinue
Copy-Item -Recurse "dist" "$ELECTRON_DIR\app-web"

# Copy the bundled backend server
Copy-Item -Force "server.cjs" "$ELECTRON_DIR\server.cjs"
```

---

## 3. Electron `main.js`

Create `main.js` inside your Electron folder (`..\RelateMeElectron\main.js`):

```js
const { app, BrowserWindow } = require('electron');
const { spawn } = require('child_process');
const http = require('http');
const path = require('path');

let serverProcess = null;
let mainWindow = null;

function waitForServer(url, timeoutMs = 15000) {
  const started = Date.now();
  return new Promise((resolve, reject) => {
    const check = () => {
      const req = http.get(url, (res) => {
        res.resume();
        resolve();
      });
      req.on('error', () => {
        if (Date.now() - started > timeoutMs) {
          reject(new Error('Relate-Me server timed out waiting on port 3000.'));
          return;
        }
        setTimeout(check, 250);
      });
    };
    check();
  });
}

function startBackend() {
  const dataDir = path.join(app.getPath('userData'), 'relate-me-data');
  const staticDir = path.join(__dirname, 'app-web');
  const serverEntry = path.join(__dirname, 'server.cjs');

  serverProcess = spawn(process.execPath, [serverEntry], {
    env: {
      ...process.env,
      ELECTRON_RUN_AS_NODE: '1',
      NODE_ENV: 'production',
      PORT: '3000',
      LAN_SYNC_PORT: '8765',
      RELATE_ME_DATA_DIR: dataDir,
      RELATE_ME_STATIC_DIR: staticDir,
    },
    stdio: 'ignore',
  });
}

function stopBackend() {
  if (serverProcess && !serverProcess.killed) {
    try {
      serverProcess.kill('SIGTERM');
    } catch {
      // Ignore shutdown error
    }
    serverProcess = null;
  }
}

async function createWindow() {
  startBackend();
  await waitForServer('http://127.0.0.1:3000/api/sync/status');

  mainWindow = new BrowserWindow({
    width: 1280,
    height: 820,
    title: 'Relate-Me Desktop',
    webPreferences: {
      contextIsolation: true,
      nodeIntegration: false,
    },
  });

  await mainWindow.loadURL('http://127.0.0.1:3000');
  mainWindow.on('closed', () => {
    mainWindow = null;
  });
}

app.whenReady().then(createWindow);

app.on('window-all-closed', () => {
  stopBackend();
  if (process.platform !== 'darwin') app.quit();
});

app.on('before-quit', stopBackend);
```

---

## 4. Electron `package.json` (`asar: false`)

Keep `asar: false` so the spawned Node runtime can read `server.cjs` and serve `app-web/` cleanly:

```json
{
  "name": "relate-me-desktop",
  "version": "1.0.0",
  "main": "main.js",
  "scripts": {
    "start": "electron .",
    "dist": "electron-builder --win nsis"
  },
  "build": {
    "appId": "com.relateme.desktop",
    "productName": "Relate-Me Desktop",
    "asar": false,
    "files": ["main.js", "server.cjs", "app-web/**/*"],
    "win": {
      "target": "nsis"
    }
  },
  "devDependencies": {
    "electron": "^35.0.0",
    "electron-builder": "^25.1.8"
  }
}
```

---

## 5. Pairing Checklist (Windows + Android)

1. Connect your PC and Android phone to the **same Wi-Fi network** (or turn on **Windows Mobile Hotspot**, where the PC is normally `http://192.168.137.1:8765`).
2. Start **Relate-Me Desktop** and click **Wi-Fi Sync** in the sidebar footer (or open **Settings → LAN / Wi-Fi Sync**).
3. On Android, either scan the **QR Code** or enter the **Desktop Wi-Fi URL** and **6-character Pairing Key**.
4. Tap **Discover Phones** or paste the Android phone's URL (`http://<phone-ip>:8765`), then click **Sync Now**.
5. Review every difference in **Master Review** and click **Commit Sync** — Desktop saves a timestamped backup first and pushes the approved snapshot back to Android.

---

## 6. Troubleshooting

| Symptom | Fix |
| --- | --- |
| Port `8765` unreachable | Allow inbound TCP ports `3000` and `8765` on **Private** networks in Windows Defender Firewall. |
| `EADDRINUSE` warning on startup | Close any previous `Relate-Me` or `node` process holding port `3000` or `8765`. |
| `HTTP 401 Unauthorized` | Re-enter the exact 6-character Pairing Key (or rotate and re-scan the QR code). |
| Discovery finds 0 phones | Disable Wi-Fi router guest/AP isolation, or use Windows Mobile Hotspot (`192.168.137.1`) and paste the phone IP directly. |
| Changes only appear on one device | Always click **Commit Sync** in Master Review; Desktop then pushes the merged snapshot to the connected phone URL. |
