# Cadence Desktop & Android Local Wi-Fi Sync Guide

Cadence syncs Tasks, Time Blocks, and Journal Entries directly between your **Windows Desktop App** and **Android App** over your local Wi-Fi network or Mobile Hotspot—with zero cloud dependency.

---

## Part 1: How Local Wi-Fi Sync Works (Architecture)

* **Desktop Web App & API Server:** Runs on port `3000` (`http://0.0.0`)
* **Dedicated Android LAN Sync Endpoint:** Runs on port `8765` (`http://0.0.0`)
* **Real-Time Live Updates:** WebSocket server at `/ws/host-sync`
* **Persistent Local Storage:** Saved automatically in `C:\Users\<YourUsername>\Cadence\AppData\cadence-data\cadence-db.json` (with automatic pre-sync backups in `\backups`).
* **Two-Phase Sync Protection:**
  * **Journal Entries** auto-merge safely without conflicts.
  * **Tasks & Time Blocks** show a side-by-side **Master Review** window whenever differences are detected so you choose which device wins.

---

## Part 2: Connecting & Syncing Over Wi-Fi / Mobile Hotspot

### Step 1: Put Both Devices on the Same Local Network
Choose **either** method:
* **Option A — Windows Mobile Hotspot (Recommended when away from home Wi-Fi):**
  1. On Windows, open **Settings -> Network & internet -> Mobile hotspot** and turn it **On**.
  2. Connect your Android phone to your laptop's hotspot Wi-Fi.
  3. Your Windows host IP will typically be `192.168.137.1` (port `8765`).
* **Option B — Shared Home/Office Wi-Fi Router:**
  1. Connect both your Windows PC and Android phone to the same Wi-Fi network.
  2. *(Note: Public or college Wi-Fi networks often enable "AP/Client Isolation" which blocks device-to-device traffic—use Option A if devices cannot see each other.)*

### Step 2: Allow Windows Firewall Access (First Launch Only)
1. Launch **`Cadence.exe`** on Windows.
2. When **Windows Defender Firewall** prompts for network access, check **both**:
   * **Private networks** (home Wi-Fi)
   * **Public networks** (Windows Mobile Hotspot)
3. Click **Allow access**.

### Step 3: Pair & Sync Desktop with Android
1. Open the **LAN / Wi-Fi Sync** panel inside **Cadence Desktop** to view:
   * Your **Desktop LAN URL** (e.g., `http://192.168.137.1:8765`)
   * Your **6-character Pairing Key** (e.g., `A1B2C3`)
2. Open **Cadence** on your Android phone and go to **Sync Settings**.
3. Either:
   * **Scan / Auto-Discover** your phone from the Desktop app (`Discover Phones`), **or**
   * Enter the **Desktop LAN URL** and **Pairing Key** into the Android app (or enter the **Phone URL** `http://<phone-ip>:8765` into Desktop).
4. Click **Sync Now**:
   * If Tasks or Time Blocks differ, review the items in the **Master Review** window and click **Commit Sync**.
   * Both devices update immediately and create a local backup on your PC.

---

## Part 3: Developer Preparation — Building & Updating the `.exe`

Follow these steps whenever updating Cadence from a new web source ZIP file:

### 1. Build the Web Frontend & Bundle the Backend
Open PowerShell in your extracted web source folder (`C:\Users\Bhoopesh M\cadence-web\Temp_web_app-main`):

```powershell
# 1. Install dependencies & build React frontend
npm config set strict-ssl false
npm install --legacy-peer-deps --no-audit --no-fund
npm config set strict-ssl true
npm run build

# 2. Bundle server.ts into a standalone CommonJS file for Electron
npx esbuild server.ts --bundle --platform=node --format=cjs --external:vite --outfile="C:\Users\Bhoopesh M\Cadence\server.cjs"

# 3. Point bundled static server to Electron's app-web folder
\$code = Get-Content "C:\Users\Bhoopesh M\Cadence\server.cjs" -Raw
code = code -replace 'process\.cwd\(\),\s*"dist"', '__dirname, "app-web"'
code = code -replace '"dist",\s*"index\.html"', '"app-web", "index.html"'
Set-Content "C:\Users\Bhoopesh M\Cadence\server.cjs" -Value \$code -Encoding UTF8

# 4. Copy fresh frontend build to Electron
Remove-Item -Recurse -Force "C:\Users\Bhoopesh M\Cadence\app-web" -ErrorAction SilentlyContinue
Copy-Item -Recurse -Force "dist" "C:\Users\Bhoopesh M\Cadence\app-web"
```

### 2. Required Electron Configuration (`C:\Users\Bhoopesh M\Cadence`)
* **`package.json`:** Ensure `"asar": false` is set under `"build"` and `"files"` includes `"main.js"`, `"server.cjs"`, and `"app-web/**/*"`.
* **`main.js`:** Sets `CADENCE_DATA_DIR` to `AppData\cadence-data`, loads `./server.cjs`, waits for `http://127.0.0`, and calls `process.exit(0)` on `window-all-closed` so background ports `3000` and `8765` close cleanly.

### 3. Package the Standalone `.exe`
```powershell
cd "C:\Users\Bhoopesh M\Cadence"
Remove-Item -Recurse -Force "dist" -ErrorAction SilentlyContinue
npm run dist
```

---

## Part 4: Troubleshooting Wi-Fi Sync

| Issue | Fix |
| :--- | :--- |
| **Phone cannot reach Desktop URL** | Ensure Windows Firewall allows `Cadence.exe` on both **Private** and **Public** networks. |
| **Devices on same Wi-Fi still fail to connect** | Router has Client/AP Isolation enabled. Switch to **Windows Mobile Hotspot** (`192.168.137.1`). |
| **HTTP 401 Unauthorized** | Verify the **Pairing Key** matches on both Desktop and Android (case-insensitive). |
| **Port 3000 / 8765 already in use** | Close any leftover `Cadence.exe` or `node.exe` processes in Task Manager and relaunch. |
