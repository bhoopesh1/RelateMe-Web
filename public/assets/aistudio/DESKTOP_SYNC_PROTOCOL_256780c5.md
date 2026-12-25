# Relate-Me Desktop & Android Local Wi-Fi Sync Protocol

This specification defines the exact peer-to-peer LAN sync contract implemented by **Relate-Me Android** so a matching Windows desktop or local web companion app can pair, exchange live events, and run two-phase sync safely over Wi-Fi or Windows Mobile Hotspot (`192.168.137.1`).

---

## 1. Network Transport & Discovery

| Setting | Value |
| :--- | :--- |
| **HTTP Port** | `8765` (TCP) |
| **WebSocket Path** | `/ws/host-sync` (RFC 6455) |
| **mDNS / NSD Service** | `_relate-me-sync._tcp.` (service prefix `RelateMe-`) |
| **Windows Mobile Hotspot Preset** | `http://192.168.137.1:8765` |
| **Max HTTP Payload** | `10 MB` (`10485760` bytes) |
| **Allowed Peer Networks** | Private IPv4 (`192.168.x.x`, `10.x.x.x`, `172.16–31.x.x`), link-local (`169.254.x.x` excluding `169.254.169.254`), and loopback (`127.x.x.x`) |

> **Security**: Do **not** enable wildcard CORS (`Access-Control-Allow-Origin: *`). Validate `X-Pairing-Key` in constant time and rate-limit repeated invalid attempts (Android locks out an IP for 30 seconds after 5 consecutive failures).

---

## 2. Authentication (`X-Pairing-Key`)

- Format: **6-character uppercase alphanumeric** code from alphabet `ABCDEFGHJKLMNPQRSTUVWXYZ23456789` (excludes ambiguous `0`, `O`, `1`, `I`).
- Case-insensitive on input (trim spaces/hyphens, uppercase before comparing).
- Send in HTTP header:
  ```http
  X-Pairing-Key: K7M4PX
  ```
- For WebSocket upgrade (`/ws/host-sync`), send either `X-Pairing-Key: K7M4PX` header or query parameter `?key=K7M4PX`.
- Wrong/missing key returns `HTTP 401 Unauthorized`; repeated failures return `HTTP 429 Too Many Requests` with `Retry-After`.

---

## 3. HTTP Endpoints (Port `8765`)

### `GET /api/sync/status` (Unauthenticated, non-sensitive metadata)
Response `200 OK`:
```json
{
  "app": "Relate-Me",
  "protocolVersion": 1,
  "deviceId": "rm_a1b2c3d4e5",
  "deviceName": "Pixel 8",
  "hostRole": "android",
  "port": 8765,
  "wsPath": "/ws/host-sync",
  "pairingRequired": true,
  "lastSyncMillis": 1734930000000,
  "timestampMillis": 1734930123456
}
```

### `POST /api/sync/pair` (Requires `X-Pairing-Key`)
Request:
```json
{
  "deviceId": "desk_987654",
  "deviceName": "Windows PC",
  "clientRole": "desktop"
}
```
Response `200 OK`:
```json
{
  "paired": true,
  "deviceId": "rm_a1b2c3d4e5",
  "deviceName": "Pixel 8",
  "protocolVersion": 1,
  "wsPath": "/ws/host-sync",
  "serverTimeMillis": 1734930123456
}
```

### `GET /api/sync/snapshot` (Requires `X-Pairing-Key`)
Returns the full decrypted snapshot across **all 10 collections** (including all spaces, private contacts, and lending records):
```json
{
  "schemaVersion": 1,
  "app": "Relate-Me",
  "deviceId": "rm_a1b2c3d4e5",
  "deviceName": "Pixel 8",
  "exportedAtMillis": 1734930123456,
  "spaces": [],
  "trees": [],
  "persons": [],
  "privateContacts": [],
  "relationships": [],
  "customTemplates": [],
  "callingNames": [],
  "events": [],
  "memories": [],
  "lendingRecords": []
}
```

### `POST /api/sync/snapshot` (Optional stage notification, Requires `X-Pairing-Key`)
Accepts a `LanSyncSnapshot` JSON body and broadcasts a `sync_requested` event on `/ws/host-sync` so the peer can display pending review status.

### `POST /api/sync/commit` (Requires `X-Pairing-Key`)
Request:
```json
{
  "syncId": "sync_4f8a2b1c",
  "sourceDeviceId": "desk_987654",
  "sourceDeviceName": "Windows PC",
  "committedAtMillis": 1734930200000,
  "snapshot": { "...full merged LanSyncSnapshot..." }
}
```
The receiving peer:
1. Saves an **automatic encrypted pre-sync backup** (rolling latest 10).
2. Applies the merged snapshot to local storage (and bridges to Firebase cloud if signed in).
3. Broadcasts `sync_committed` on `/ws/host-sync`.

Response `200 OK`:
```json
{
  "accepted": true,
  "syncId": "sync_4f8a2b1c",
  "appliedCount": 42,
  "backupId": "bkp_1734930200000_a1b2c3",
  "committedAtMillis": 1734930200500,
  "message": "Committed cleanly on Android."
}
```

### Error Format
```json
{
  "error": "Invalid or missing X-Pairing-Key (HTTP 401).",
  "code": "UNAUTHORIZED"
}
```

---

## 4. WebSocket Live Channel (`/ws/host-sync`)

All WebSocket text frames are JSON matching `LanSyncWsEvent`:
```json
{
  "type": "hello | ping | pong | data_changed | sync_requested | sync_committed",
  "deviceId": "rm_a1b2c3d4e5",
  "deviceName": "Pixel 8",
  "syncId": "sync_4f8a2b1c",
  "summary": "Committed 3 reviewed change(s)",
  "timestampMillis": 1734930200500
}
```

- When desktop modifies a record locally, emit `{"type":"data_changed","deviceId":"...","deviceName":"..."}` so Android alerts the user to review & sync.
- Android responds to `{"type":"ping"}` with `{"type":"pong",...}`.

---

## 5. Two-Phase Diff & Commit Workflow

1. **Phase 1 (Read & Diff)**:
   - Call `GET /api/sync/snapshot`.
   - Compute a canonical SHA-256 digest per record across all 10 collections.
   - Surface every `ONLY_ON_PHONE`, `ONLY_ON_DESKTOP`, and `MODIFIED` record in **Master Review** with choices: `KEEP_PHONE`, `KEEP_DESKTOP`, or `SKIP` (plus bulk `Keep All Phone` / `Keep All Desktop`).
2. **Phase 2 (Backup & Commit)**:
   - Save an automatic pre-sync backup of current local state.
   - Apply the merged snapshot locally.
   - Send `POST /api/sync/commit` with the same merged snapshot to the peer.
   - Emit `sync_committed` over `/ws/host-sync`.

---

## 6. Record JSON Schemas (All 10 Collections)

- **`spaces[]`**: `id`, `ownerId`, `spaceName`, `selfPersonId`, `memberUids[]`
- **`trees[]`**: `id`, `spaceId`, `ownerId`, `memberUids[]`, `treeName`, `description`, `branchCategory`, `referencePersonId`, `parentTreeId`, `anchorPersonId`, `rootPersonIds[]`, `personIds[]`, `archived`, `approvalRequired`, `version`, `updatedBy`
- **`persons[]`**: `id`, `spaceId`, `ownerId`, `memberUids[]`, `fullName`, `nickname`, `gender`, `birthDate`, `deathDate`, `age`, `birthOrder`, `birthOrderRank`, `living`, `photoUri`, `country`, `state`, `district`, `city`, `place`, `occupation`, `languagesSpoken[]`, `notes`, `hiddenFromGuests`, `version`, `updatedBy`
- **`privateContacts[]`** (keyed by `spaceId:personId`): `personId`, `spaceId`, `ownerId`, `phone`, `email`, `privateNotes`
- **`relationships[]`**: `id`, `spaceId`, `ownerId`, `memberUids[]`, `personAId`, `personBId`, `relationshipType`, `biologicalStatus`, `partnershipStatus`, `startDate`, `endDate`, `customForwardLabel`, `customInverseLabel`, `symmetric`, `customCategory`, `customColorToken`, `customLineStyle`, `customTemplateId`, `notes`, `version`, `updatedBy`
- **`customTemplates[]`**: `id`, `spaceId`, `ownerId`, `memberUids[]`, `templateName`, `forwardLabel`, `inverseLabel`, `symmetric`, `categoryTag`, `colorToken`, `lineStyle`
- **`callingNames[]`**: `id`, `spaceId`, `ownerId`, `memberUids[]`, `targetType`, `targetId`, `languageCode`, `callingName`, `transliteration`, `pronunciation`, `familyTradition`, `preferred`
- **`events[]`**: `id`, `spaceId`, `ownerId`, `memberUids[]`, `personId`, `title`, `eventType`, `eventDate`, `timezoneId`, `description`, `reminderEnabled`
- **`memories[]`**: `id`, `spaceId`, `ownerId`, `memberUids[]`, `title`, `description`, `memoryType`, `eventDate`, `mediaUri`, `voiceNoteUri`, `linkedPersonIds[]`, `createdAtMillis`
- **`lendingRecords[]`**: `id`, `spaceId`, `ownerId`, `memberUids[]`, `personId`, `personNameSnapshot`, `direction`, `itemName`, `notes`, `givenOrTakenDate`, `returnDate`, `returned`, `version`, `updatedBy`

---

## 7. Windows Desktop Setup & Troubleshooting

1. **Firewall**: Allow inbound **TCP port `8765`** on both **Private** and **Public** Windows Firewall profiles for your desktop app binary.
2. **Router AP / Client Isolation**: If Wi-Fi blocks phone-to-PC traffic, enable **Windows Mobile Hotspot** on your PC, connect your phone to it, and tap the **Windows Hotspot (`192.168.137.1`)** preset in Relate-Me Android.
3. **HTTP 401**: Ensure the 6-character Pairing Key matches on both sides.
4. **Port 8765 Busy**: Close any stale instance of your sync server or toggle **Phone Host Server** off and back on.
5. **Recommended Desktop Stack**: In Node.js/Electron/Tauri, bind `0.0.0.0:8765` with Express/Fastify + `ws` on `/ws/host-sync`, advertise `_relate-me-sync._tcp.` via `bonjour-service`, and persist the 10 collections in SQLite/JSON with automatic pre-sync backups.
