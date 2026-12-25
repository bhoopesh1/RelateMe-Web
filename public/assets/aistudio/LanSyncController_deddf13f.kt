package com.example.ui.viewmodel

import android.app.Application
import android.os.Build
import com.example.data.lansync.LanConnectionState
import com.example.data.lansync.LanNetworkHelper
import com.example.data.lansync.LanNsdHelper
import com.example.data.lansync.LanSecurityGuard
import com.example.data.lansync.LanSyncClient
import com.example.data.lansync.LanSyncCommitRequest
import com.example.data.lansync.LanSyncCommitResponse
import com.example.data.lansync.LanSyncDiffEngine
import com.example.data.lansync.LanSyncJson
import com.example.data.lansync.LanSyncServer
import com.example.data.lansync.LanSyncUiState
import com.example.data.lansync.LanSyncWsEvent
import com.example.data.lansync.PreSyncBackupManager
import com.example.data.lansync.PreSyncBackupMeta
import com.example.data.lansync.SyncResolutionChoice
import com.example.data.repository.FamilyRepository
import com.example.data.repository.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Coordinates Local Wi-Fi & Mobile Hotspot sync for Relate-Me:
 * - On-demand port 8765 HTTP + WebSocket (`/ws/host-sync`) host server
 * - Private-LAN client for pairing, live WebSocket updates, and snapshot pull/commit
 * - Android NSD mDNS peer discovery (`_relate-me-sync._tcp.`)
 * - Two-phase Master Review across all 10 collections
 * - Rolling automatic AES-256-GCM pre-sync backups (latest 10)
 */
class LanSyncController(
    private val application: Application,
    private val scope: CoroutineScope,
    private val repo: FamilyRepository,
    private val prefsRepo: UserPreferencesRepository,
    private val activeUidProvider: () -> String,
    private val isGuestModeProvider: () -> Boolean,
    private val onStatusBanner: (String) -> Unit,
) {
    private val client = LanSyncClient()
    private val backupManager = PreSyncBackupManager.fromContext(application)
    private val nsdHelper = LanNsdHelper(application)
    private val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "Relate-Me Android" }

    private val _state = MutableStateFlow(LanSyncUiState())
    val state: StateFlow<LanSyncUiState> = _state.asStateFlow()

    @Volatile
    private var initialized = false

    private val server = LanSyncServer(
        port = LanSyncJson.DEFAULT_PORT,
        deviceIdProvider = { _state.value.deviceId.ifBlank { "android" } },
        deviceNameProvider = { deviceName },
        pairingKeyProvider = { _state.value.pairingKey },
        lastSyncMillisProvider = { _state.value.lastSyncMillis },
        snapshotProvider = {
            repo.exportFullLanSnapshot(
                deviceId = _state.value.deviceId.ifBlank { "android" },
                deviceName = deviceName
            )
        },
        onCommitReceived = { commitReq -> handleIncomingRemoteCommit(commitReq) },
        onWsEvent = { evt -> handleWsEvent(evt) },
        onClientCountChanged = { count ->
            _state.update { it.copy(wsConnected = count > 0 || client.isWsConnected) }
        }
    )

    init {
        scope.launch(Dispatchers.IO) {
            val prefs = prefsRepo.preferencesFlow.first()
            val ensuredDeviceId = prefs.lanDeviceId.ifBlank {
                "rm_${UUID.randomUUID().toString().replace("-", "").take(10)}".also {
                    prefsRepo.updateLanDeviceId(it)
                }
            }
            val ensuredKey = prefs.lanPairingKey.ifBlank {
                LanSecurityGuard.generatePairingKey().also {
                    prefsRepo.updateLanPairingKey(it)
                }
            }
            val ip = LanNetworkHelper.findLocalPrivateIpv4()
            val backups = backupManager.listBackups()
            _state.update {
                it.copy(
                    hostEnabled = prefs.lanSyncHostEnabled,
                    deviceId = ensuredDeviceId,
                    pairingKey = ensuredKey,
                    localIpAddress = ip,
                    peerUrlInput = prefs.lanPeerUrl.ifBlank { LanSyncJson.WINDOWS_HOTSPOT_URL },
                    lastSyncMillis = prefs.lanLastSyncMillis,
                    lastBackupId = prefs.lanLastBackupId,
                    backups = backups
                )
            }
            initialized = true
            if (prefs.lanSyncHostEnabled) {
                startHostServerInternal(notifyOnFailure = false)
            }
        }
    }

    fun openDashboard() {
        val freshIp = LanNetworkHelper.findLocalPrivateIpv4()
        val backups = backupManager.listBackups()
        _state.update {
            it.copy(
                showDashboard = true,
                localIpAddress = freshIp,
                backups = backups,
                errorMessage = ""
            )
        }
    }

    fun closeDashboard() {
        nsdHelper.stopDiscovery()
        _state.update { it.copy(showDashboard = false, discovering = false, showRestoreConfirmFor = null) }
    }

    fun togglePairingKeyVisibility() {
        _state.update { it.copy(pairingKeyRevealed = !it.pairingKeyRevealed) }
    }

    fun rotatePairingKey() {
        val newKey = LanSecurityGuard.generatePairingKey()
        _state.update { it.copy(pairingKey = newKey, statusMessage = "Generated a new 6-character Pairing Key.") }
        scope.launch(Dispatchers.IO) {
            prefsRepo.updateLanPairingKey(newKey)
        }
    }

    fun setHostEnabled(enabled: Boolean) {
        scope.launch(Dispatchers.IO) {
            prefsRepo.updateLanHostEnabled(enabled)
            _state.update { it.copy(hostEnabled = enabled, errorMessage = "") }
            if (enabled) {
                startHostServerInternal(notifyOnFailure = true)
            } else {
                stopHostServerInternal()
            }
        }
    }

    private fun startHostServerInternal(notifyOnFailure: Boolean) {
        val ip = LanNetworkHelper.findLocalPrivateIpv4()
        server.start()
            .onSuccess { port ->
                nsdHelper.registerHostService(port, _state.value.deviceId)
                _state.update {
                    it.copy(
                        hostRunning = true,
                        hostPort = port,
                        localIpAddress = ip,
                        statusMessage = if (ip.isNotBlank()) "LAN Host ready on http://$ip:$port" else "LAN Host running on port $port (connect to Wi-Fi or Hotspot)",
                        errorMessage = ""
                    )
                }
            }
            .onFailure { err ->
                val msg = err.message ?: "Could not start port 8765 host server."
                _state.update { it.copy(hostRunning = false, errorMessage = msg) }
                if (notifyOnFailure) onStatusBanner(msg)
            }
    }

    private fun stopHostServerInternal() {
        nsdHelper.unregisterHostService()
        server.stop()
        _state.update {
            it.copy(
                hostRunning = false,
                wsConnected = client.isWsConnected,
                statusMessage = "LAN Host stopped."
            )
        }
    }

    fun updatePeerUrlInput(raw: String) {
        _state.update { it.copy(peerUrlInput = raw, errorMessage = "") }
    }

    fun applyHotspotPreset() {
        _state.update {
            it.copy(
                peerUrlInput = LanSyncJson.WINDOWS_HOTSPOT_URL,
                statusMessage = "Set Windows Mobile Hotspot address (${LanSyncJson.WINDOWS_HOTSPOT_URL}).",
                errorMessage = ""
            )
        }
    }

    fun updatePeerPairingKeyInput(raw: String) {
        val cleaned = raw.uppercase().filter { it.isLetterOrDigit() }.take(LanSecurityGuard.PAIRING_KEY_LENGTH)
        _state.update { it.copy(peerPairingKeyInput = cleaned, errorMessage = "") }
    }

    fun toggleDiscovery() {
        if (_state.value.discovering) {
            nsdHelper.stopDiscovery()
            _state.update { it.copy(discovering = false, statusMessage = "Stopped peer discovery.") }
            return
        }
        _state.update { it.copy(discovering = true, discoveredPeers = emptyList(), statusMessage = "Searching local Wi-Fi for Relate-Me desktop...", errorMessage = "") }
        nsdHelper.startDiscovery(
            onPeerFound = { peer ->
                _state.update { current ->
                    val merged = (current.discoveredPeers + peer).distinctBy { it.baseUrl }
                    current.copy(discoveredPeers = merged)
                }
            },
            onFinished = { err ->
                _state.update { it.copy(discovering = false, errorMessage = err.orEmpty()) }
            }
        )
    }

    fun selectDiscoveredPeer(url: String) {
        nsdHelper.stopDiscovery()
        _state.update { it.copy(peerUrlInput = url, discovering = false, statusMessage = "Selected $url") }
    }

    fun testAndConnect() {
        val normalizedUrl = LanSecurityGuard.normalizeEndpointInput(_state.value.peerUrlInput)
        val key = LanSecurityGuard.normalizePairingKey(_state.value.peerPairingKeyInput)
        if (key.length != LanSecurityGuard.PAIRING_KEY_LENGTH) {
            _state.update { it.copy(errorMessage = "Enter the 6-character Pairing Key shown on your desktop app.") }
            return
        }

        _state.update {
            it.copy(
                peerUrlInput = normalizedUrl,
                isBusy = true,
                connectionState = LanConnectionState.CONNECTING,
                errorMessage = "",
                statusMessage = "Connecting to $normalizedUrl..."
            )
        }

        scope.launch(Dispatchers.IO) {
            prefsRepo.updateLanPeerUrl(normalizedUrl)
            val statusRes = client.checkStatus(normalizedUrl)
            statusRes.onFailure { err ->
                _state.update {
                    it.copy(
                        isBusy = false,
                        connectionState = LanConnectionState.ERROR,
                        errorMessage = err.message ?: "Could not reach desktop."
                    )
                }
                return@launch
            }
            val pairRes = client.pair(
                baseUrl = normalizedUrl,
                pairingKey = key,
                deviceId = _state.value.deviceId.ifBlank { "android" },
                deviceName = deviceName
            )
            pairRes.onSuccess { resp ->
                _state.update {
                    it.copy(
                        isBusy = false,
                        connectionState = LanConnectionState.CONNECTED,
                        connectedPeerName = resp.deviceName.ifBlank { "Desktop" },
                        statusMessage = "Paired with ${resp.deviceName.ifBlank { normalizedUrl }}. Opening live sync channel...",
                        errorMessage = ""
                    )
                }
                client.connectWebSocket(
                    baseUrl = normalizedUrl,
                    pairingKey = key,
                    onConnected = {
                        _state.update { it.copy(wsConnected = true, statusMessage = "Live sync channel active (/ws/host-sync).") }
                    },
                    onEvent = { evt -> handleWsEvent(evt) },
                    onDisconnected = { reason ->
                        _state.update {
                            it.copy(
                                wsConnected = server.connectedWsCount > 0,
                                statusMessage = if (reason.isNullOrBlank()) "Live channel closed." else "Live channel paused: $reason"
                            )
                        }
                    }
                )
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isBusy = false,
                        connectionState = LanConnectionState.ERROR,
                        errorMessage = err.message ?: "Pairing failed."
                    )
                }
            }
        }
    }

    /**
     * Phase 1 of Two-Phase Sync Protection:
     * Fetches desktop snapshot, computes canonical SHA-256 diff across all 10 collections,
     * and opens Master Review so the user explicitly approves every differing item.
     */
    fun startTwoPhaseSyncReview() {
        val normalizedUrl = LanSecurityGuard.normalizeEndpointInput(_state.value.peerUrlInput)
        val key = LanSecurityGuard.normalizePairingKey(_state.value.peerPairingKeyInput)
        if (key.length != LanSecurityGuard.PAIRING_KEY_LENGTH) {
            _state.update { it.copy(errorMessage = "Enter the 6-character Pairing Key before syncing.") }
            return
        }

        _state.update {
            it.copy(
                peerUrlInput = normalizedUrl,
                isBusy = true,
                connectionState = LanConnectionState.SYNCING,
                errorMessage = "",
                statusMessage = "Comparing phone and desktop records..."
            )
        }

        scope.launch(Dispatchers.IO) {
            val remoteRes = client.fetchSnapshot(normalizedUrl, key)
            val remoteSnapshot = remoteRes.getOrElse { err ->
                _state.update {
                    it.copy(
                        isBusy = false,
                        connectionState = LanConnectionState.ERROR,
                        errorMessage = err.message ?: "Failed to fetch desktop snapshot."
                    )
                }
                return@launch
            }

            val phoneSnapshot = repo.exportFullLanSnapshot(
                deviceId = _state.value.deviceId.ifBlank { "android" },
                deviceName = deviceName
            )
            val diffItems = LanSyncDiffEngine.computeDiff(phoneSnapshot, remoteSnapshot)
            if (diffItems.isEmpty()) {
                val now = System.currentTimeMillis()
                prefsRepo.recordLanSyncSuccess(now, _state.value.lastBackupId)
                _state.update {
                    it.copy(
                        isBusy = false,
                        connectionState = LanConnectionState.CONNECTED,
                        lastSyncMillis = now,
                        statusMessage = "Everything matches — phone and desktop are already in sync."
                    )
                }
                onStatusBanner("LAN Sync: All records are already up to date.")
                return@launch
            }

            val defaults = LanSyncDiffEngine.defaultResolutionsFor(diffItems)
            val previewMerged = LanSyncDiffEngine.buildMergedSnapshot(
                phone = phoneSnapshot,
                desktop = remoteSnapshot,
                diffItems = diffItems,
                resolutions = defaults,
                deviceId = _state.value.deviceId.ifBlank { "android" },
                deviceName = deviceName
            )
            val warnings = LanSyncDiffEngine.computeIntegrityWarnings(previewMerged)

            _state.update {
                it.copy(
                    isBusy = false,
                    connectionState = LanConnectionState.CONNECTED,
                    phoneSnapshotPending = phoneSnapshot,
                    remoteSnapshotPending = remoteSnapshot,
                    pendingDiffItems = diffItems,
                    resolutions = defaults,
                    integrityWarnings = warnings,
                    showMasterReview = true,
                    statusMessage = "Found ${diffItems.size} difference(s). Review before committing."
                )
            }
        }
    }

    fun setItemResolution(key: String, choice: SyncResolutionChoice) {
        _state.update { current ->
            val updatedMap = current.resolutions + (key to choice)
            val warnings = computeWarningsSafe(current, updatedMap)
            current.copy(resolutions = updatedMap, integrityWarnings = warnings)
        }
    }

    fun bulkKeepAllPhone() {
        _state.update { current ->
            val updatedMap = current.pendingDiffItems.associate { it.key to SyncResolutionChoice.KEEP_PHONE }
            val warnings = computeWarningsSafe(current, updatedMap)
            current.copy(resolutions = updatedMap, integrityWarnings = warnings)
        }
    }

    fun bulkKeepAllDesktop() {
        _state.update { current ->
            val updatedMap = current.pendingDiffItems.associate { it.key to SyncResolutionChoice.KEEP_DESKTOP }
            val warnings = computeWarningsSafe(current, updatedMap)
            current.copy(resolutions = updatedMap, integrityWarnings = warnings)
        }
    }

    fun cancelMasterReview() {
        _state.update {
            it.copy(
                showMasterReview = false,
                phoneSnapshotPending = null,
                remoteSnapshotPending = null,
                pendingDiffItems = emptyList(),
                resolutions = emptyMap(),
                integrityWarnings = emptyList()
            )
        }
    }

    /**
     * Phase 2 of Two-Phase Sync Protection:
     * 1) Saves an encrypted automatic pre-sync backup (rolling latest 10)
     * 2) Applies the approved merged snapshot locally (+ best-effort cloud bridge if signed in)
     * 3) Commits the same merged snapshot to the desktop peer
     * 4) Broadcasts `sync_committed` on `/ws/host-sync`
     */
    fun commitMasterReview() {
        val current = _state.value
        val phone = current.phoneSnapshotPending ?: return
        val desktop = current.remoteSnapshotPending ?: return
        val normalizedUrl = LanSecurityGuard.normalizeEndpointInput(current.peerUrlInput)
        val key = LanSecurityGuard.normalizePairingKey(current.peerPairingKeyInput)

        _state.update {
            it.copy(
                isBusy = true,
                connectionState = LanConnectionState.SYNCING,
                statusMessage = "Saving pre-sync backup and committing changes...",
                errorMessage = ""
            )
        }

        scope.launch(Dispatchers.IO) {
            val backupMeta = backupManager.createBackup(phone, "Before LAN sync commit").getOrElse { err ->
                _state.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = "Aborted commit because backup failed: ${err.message}"
                    )
                }
                return@launch
            }

            val merged = LanSyncDiffEngine.buildMergedSnapshot(
                phone = phone,
                desktop = desktop,
                diffItems = current.pendingDiffItems,
                resolutions = current.resolutions,
                deviceId = current.deviceId.ifBlank { "android" },
                deviceName = deviceName
            )

            val applyRes = repo.applyLanSnapshot(
                snapshot = merged,
                activeUid = activeUidProvider(),
                isGuestMode = isGuestModeProvider()
            )
            applyRes.onFailure { err ->
                _state.update {
                    it.copy(
                        isBusy = false,
                        connectionState = LanConnectionState.ERROR,
                        errorMessage = "Local apply failed (backup ${backupMeta.id} saved): ${err.message}"
                    )
                }
                return@launch
            }

            val syncId = "sync_${UUID.randomUUID().toString().take(8)}"
            val commitReq = LanSyncCommitRequest(
                syncId = syncId,
                sourceDeviceId = current.deviceId.ifBlank { "android" },
                sourceDeviceName = deviceName,
                committedAtMillis = System.currentTimeMillis(),
                snapshot = merged
            )
            val pushRes = client.pushCommit(normalizedUrl, key, commitReq)
            val now = System.currentTimeMillis()
            prefsRepo.recordLanSyncSuccess(now, backupMeta.id)

            val wsEvent = LanSyncWsEvent(
                type = "sync_committed",
                deviceId = current.deviceId.ifBlank { "android" },
                deviceName = deviceName,
                syncId = syncId,
                summary = "Committed ${current.pendingDiffItems.size} reviewed change(s)"
            )
            client.sendWsEvent(wsEvent)
            server.broadcastEvent(wsEvent)

            val refreshedBackups = backupManager.listBackups()
            val statusText = if (pushRes.isSuccess) {
                "Sync complete! Applied ${merged.totalRecordCount} record(s) on phone & desktop."
            } else {
                "Saved locally (backup ready), but desktop commit failed: ${pushRes.exceptionOrNull()?.message}"
            }

            _state.update {
                it.copy(
                    isBusy = false,
                    connectionState = if (pushRes.isSuccess) LanConnectionState.CONNECTED else LanConnectionState.ERROR,
                    showMasterReview = false,
                    phoneSnapshotPending = null,
                    remoteSnapshotPending = null,
                    pendingDiffItems = emptyList(),
                    resolutions = emptyMap(),
                    integrityWarnings = emptyList(),
                    lastSyncMillis = now,
                    lastBackupId = backupMeta.id,
                    backups = refreshedBackups,
                    statusMessage = statusText,
                    errorMessage = if (pushRes.isSuccess) "" else (pushRes.exceptionOrNull()?.message.orEmpty())
                )
            }
            onStatusBanner(statusText)
        }
    }

    fun requestRestoreBackup(meta: PreSyncBackupMeta) {
        _state.update { it.copy(showRestoreConfirmFor = meta) }
    }

    fun cancelRestoreBackup() {
        _state.update { it.copy(showRestoreConfirmFor = null) }
    }

    fun confirmRestoreBackup() {
        val meta = _state.value.showRestoreConfirmFor ?: return
        _state.update { it.copy(isBusy = true, showRestoreConfirmFor = null, errorMessage = "") }
        scope.launch(Dispatchers.IO) {
            // Take a safety backup of the current state before restoring an older snapshot
            val currentSnap = repo.exportFullLanSnapshot(
                deviceId = _state.value.deviceId.ifBlank { "android" },
                deviceName = deviceName
            )
            backupManager.createBackup(currentSnap, "Before restore")

            val loaded = backupManager.loadBackup(meta.id).getOrElse { err ->
                _state.update {
                    it.copy(isBusy = false, errorMessage = err.message ?: "Could not load backup.")
                }
                return@launch
            }
            repo.applyLanSnapshot(
                snapshot = loaded,
                activeUid = activeUidProvider(),
                isGuestMode = isGuestModeProvider()
            ).onSuccess { count ->
                _state.update {
                    it.copy(
                        isBusy = false,
                        backups = backupManager.listBackups(),
                        statusMessage = "Restored $count record(s) from pre-sync backup."
                    )
                }
                onStatusBanner("Restored $count record(s) from pre-sync backup.")
            }.onFailure { err ->
                _state.update {
                    it.copy(isBusy = false, errorMessage = err.message ?: "Restore failed.")
                }
            }
        }
    }

    private suspend fun handleIncomingRemoteCommit(commitReq: LanSyncCommitRequest): Result<LanSyncCommitResponse> {
        val currentSnap = repo.exportFullLanSnapshot(
            deviceId = _state.value.deviceId.ifBlank { "android" },
            deviceName = deviceName
        )
        val backupMeta = backupManager.createBackup(currentSnap, "Before desktop commit").getOrElse { err ->
            return Result.failure(err)
        }
        val appliedRes = repo.applyLanSnapshot(
            snapshot = commitReq.snapshot,
            activeUid = activeUidProvider(),
            isGuestMode = isGuestModeProvider()
        )
        return appliedRes.map { count ->
            val now = System.currentTimeMillis()
            prefsRepo.recordLanSyncSuccess(now, backupMeta.id)
            _state.update {
                it.copy(
                    lastSyncMillis = now,
                    lastBackupId = backupMeta.id,
                    backups = backupManager.listBackups(),
                    statusMessage = "Received sync commit ($count records) from ${commitReq.sourceDeviceName.ifBlank { "Desktop" }}."
                )
            }
            onStatusBanner("LAN Sync updated $count record(s) from desktop.")
            LanSyncCommitResponse(
                accepted = true,
                syncId = commitReq.syncId.ifBlank { "sync_${UUID.randomUUID().toString().take(8)}" },
                appliedCount = count,
                backupId = backupMeta.id,
                committedAtMillis = now,
                message = "Committed cleanly on Android."
            )
        }
    }

    private fun handleWsEvent(event: LanSyncWsEvent) {
        when (event.type) {
            "data_changed" -> {
                _state.update {
                    it.copy(statusMessage = "Desktop changed data — tap Sync Now to review.")
                }
            }
            "sync_committed" -> {
                _state.update {
                    it.copy(statusMessage = "Peer confirmed sync: ${event.summary.ifBlank { "up to date" }}")
                }
            }
            "sync_requested" -> {
                _state.update {
                    it.copy(statusMessage = event.summary.ifBlank { "Desktop requested a sync review." })
                }
            }
        }
    }

    private fun computeWarningsSafe(
        current: LanSyncUiState,
        resolutions: Map<String, SyncResolutionChoice>,
    ): List<String> {
        val phone = current.phoneSnapshotPending ?: return emptyList()
        val desktop = current.remoteSnapshotPending ?: return emptyList()
        val merged = LanSyncDiffEngine.buildMergedSnapshot(
            phone = phone,
            desktop = desktop,
            diffItems = current.pendingDiffItems,
            resolutions = resolutions,
            deviceId = current.deviceId.ifBlank { "android" },
            deviceName = deviceName
        )
        return LanSyncDiffEngine.computeIntegrityWarnings(merged)
    }

    fun shutdown() {
        nsdHelper.stopDiscovery()
        nsdHelper.unregisterHostService()
        client.disconnectWebSocket()
        server.stop()
    }
}
