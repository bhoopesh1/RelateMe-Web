package com.example.data.lansync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SSLSocketFactory

/**
 * Pure-Kotlin HTTP/1.1 + RFC 6455 WebSocket client for private-LAN peer sync.
 *
 * Uses raw [Socket] (or [SSLSocketFactory] when `https://` is specified) strictly gated
 * by [LanSecurityGuard.validatePrivateLanUrl] so Android's OS-level
 * `usesCleartextTraffic="false"` and `network_security_config.xml` remain locked down
 * for all cloud/internet traffic.
 */
class LanSyncClient(
    private val connectTimeoutMs: Int = 5_000,
    private val readTimeoutMs: Int = 12_000,
) {
    private val random = SecureRandom()
    private val wsActive = AtomicBoolean(false)
    @Volatile private var wsSocket: Socket? = null
    @Volatile private var wsOutput: BufferedOutputStream? = null
    private val wsWriteLock = Any()

    data class HttpResult(val statusCode: Int, val body: String)

    val isWsConnected: Boolean get() = wsActive.get()

    suspend fun checkStatus(baseUrl: String): Result<LanSyncStatusResponse> = withContext(Dispatchers.IO) {
        val endpoint = LanSecurityGuard.validatePrivateLanUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
        executeHttp(endpoint, "GET", "/api/sync/status", pairingKey = null, jsonBody = null).mapCatching { resp ->
            if (resp.statusCode != 200) {
                throw mapHttpError(resp.statusCode, resp.body)
            }
            LanSyncJson.statusAdapter.fromJson(resp.body)
                ?: throw IllegalStateException("Invalid status response from peer.")
        }
    }

    suspend fun pair(
        baseUrl: String,
        pairingKey: String,
        deviceId: String,
        deviceName: String,
    ): Result<LanSyncPairResponse> = withContext(Dispatchers.IO) {
        val endpoint = LanSecurityGuard.validatePrivateLanUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
        val normalizedKey = LanSecurityGuard.normalizePairingKey(pairingKey)
        val reqBody = LanSyncJson.pairRequestAdapter.toJson(
            LanSyncPairRequest(
                deviceId = deviceId,
                deviceName = deviceName,
                clientRole = "android"
            )
        )
        executeHttp(endpoint, "POST", "/api/sync/pair", pairingKey = normalizedKey, jsonBody = reqBody).mapCatching { resp ->
            if (resp.statusCode != 200) {
                throw mapHttpError(resp.statusCode, resp.body)
            }
            LanSyncJson.pairResponseAdapter.fromJson(resp.body)
                ?: throw IllegalStateException("Invalid pair response from peer.")
        }
    }

    suspend fun fetchSnapshot(
        baseUrl: String,
        pairingKey: String,
    ): Result<LanSyncSnapshot> = withContext(Dispatchers.IO) {
        val endpoint = LanSecurityGuard.validatePrivateLanUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
        val normalizedKey = LanSecurityGuard.normalizePairingKey(pairingKey)
        executeHttp(endpoint, "GET", "/api/sync/snapshot", pairingKey = normalizedKey, jsonBody = null).mapCatching { resp ->
            if (resp.statusCode != 200) {
                throw mapHttpError(resp.statusCode, resp.body)
            }
            LanSyncJson.snapshotAdapter.fromJson(resp.body)
                ?: throw IllegalStateException("Invalid snapshot payload from desktop.")
        }
    }

    suspend fun pushCommit(
        baseUrl: String,
        pairingKey: String,
        commitRequest: LanSyncCommitRequest,
    ): Result<LanSyncCommitResponse> = withContext(Dispatchers.IO) {
        val endpoint = LanSecurityGuard.validatePrivateLanUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
        val normalizedKey = LanSecurityGuard.normalizePairingKey(pairingKey)
        val jsonBody = LanSyncJson.commitRequestAdapter.toJson(commitRequest)
        executeHttp(endpoint, "POST", "/api/sync/commit", pairingKey = normalizedKey, jsonBody = jsonBody).mapCatching { resp ->
            if (resp.statusCode != 200) {
                throw mapHttpError(resp.statusCode, resp.body)
            }
            LanSyncJson.commitResponseAdapter.fromJson(resp.body)
                ?: throw IllegalStateException("Invalid commit acknowledgement from desktop.")
        }
    }

    fun connectWebSocket(
        baseUrl: String,
        pairingKey: String,
        onConnected: () -> Unit,
        onEvent: (LanSyncWsEvent) -> Unit,
        onDisconnected: (String?) -> Unit,
    ) {
        disconnectWebSocket()
        val endpoint = LanSecurityGuard.validatePrivateLanUrl(baseUrl).getOrElse { err ->
            onDisconnected(err.message)
            return
        }
        val normalizedKey = LanSecurityGuard.normalizePairingKey(pairingKey)

        Thread({
            var socket: Socket? = null
            var failReason: String? = null
            try {
                socket = openSocket(endpoint, readTimeout = 0)
                val input = BufferedInputStream(socket.getInputStream())
                val output = BufferedOutputStream(socket.getOutputStream())

                val wsKeyBytes = ByteArray(16).also { random.nextBytes(it) }
                val wsKey = LanWebSocketCodec.encodeBase64(wsKeyBytes)
                val request = buildString {
                    append("GET /ws/host-sync?key=$normalizedKey HTTP/1.1\r\n")
                    append("Host: ${endpoint.host}:${endpoint.port}\r\n")
                    append("Upgrade: websocket\r\n")
                    append("Connection: Upgrade\r\n")
                    append("Sec-WebSocket-Key: $wsKey\r\n")
                    append("Sec-WebSocket-Version: 13\r\n")
                    append("X-Pairing-Key: $normalizedKey\r\n")
                    append("\r\n")
                }
                output.write(request.toByteArray(Charsets.ISO_8859_1))
                output.flush()

                val parsed = LanWebSocketCodec.readHttpHeaders(input)
                    ?: throw IllegalStateException("Peer closed WebSocket handshake.")
                val (statusLine, headers) = parsed
                if (!statusLine.contains(" 101 ")) {
                    throw IllegalStateException(
                        if (statusLine.contains(" 401 ")) "Pairing Key rejected (HTTP 401)."
                        else "WebSocket upgrade failed: $statusLine"
                    )
                }
                val expectedAccept = LanWebSocketCodec.computeAcceptKey(wsKey)
                val actualAccept = headers["sec-websocket-accept"].orEmpty()
                if (actualAccept != expectedAccept) {
                    throw IllegalStateException("Invalid WebSocket handshake signature.")
                }

                wsSocket = socket
                wsOutput = output
                wsActive.set(true)
                onConnected()

                while (wsActive.get() && !socket.isClosed) {
                    val frame = LanWebSocketCodec.readFrame(input) ?: break
                    when (frame.opcode) {
                        LanWebSocketCodec.OPCODE_TEXT -> {
                            val text = String(frame.payload, Charsets.UTF_8)
                            val evt = runCatching { LanSyncJson.wsEventAdapter.fromJson(text) }.getOrNull()
                            if (evt != null) onEvent(evt)
                        }
                        LanWebSocketCodec.OPCODE_PING -> sendWsFrame(LanWebSocketCodec.OPCODE_PONG, frame.payload)
                        LanWebSocketCodec.OPCODE_CLOSE -> break
                    }
                }
            } catch (e: Exception) {
                if (wsActive.get()) failReason = e.message
                else failReason = e.message
            } finally {
                val wasActive = wsActive.getAndSet(false)
                runCatching { socket?.close() }
                if (wsSocket === socket) {
                    wsSocket = null
                    wsOutput = null
                }
                if (wasActive || failReason != null) {
                    onDisconnected(failReason)
                }
            }
        }, "RelateMe-LanWsClient").apply {
            isDaemon = true
            start()
        }
    }

    fun sendWsEvent(event: LanSyncWsEvent): Boolean {
        if (!wsActive.get()) return false
        val payload = LanSyncJson.wsEventAdapter.toJson(event).toByteArray(Charsets.UTF_8)
        return sendWsFrame(LanWebSocketCodec.OPCODE_TEXT, payload)
    }

    fun disconnectWebSocket() {
        wsActive.set(false)
        runCatching { wsSocket?.close() }
        wsSocket = null
        wsOutput = null
    }

    private fun sendWsFrame(opcode: Int, payload: ByteArray): Boolean {
        val out = wsOutput ?: return false
        val maskKey = ByteArray(4).also { random.nextBytes(it) }
        return try {
            synchronized(wsWriteLock) {
                LanWebSocketCodec.writeFrame(out, opcode, payload, mask = true, maskKey = maskKey)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun executeHttp(
        endpoint: ValidatedLanEndpoint,
        method: String,
        path: String,
        pairingKey: String?,
        jsonBody: String?,
    ): Result<HttpResult> {
        var socket: Socket? = null
        return try {
            socket = openSocket(endpoint, readTimeoutMs)
            val input = BufferedInputStream(socket.getInputStream())
            val output = BufferedOutputStream(socket.getOutputStream())
            val bodyBytes = jsonBody?.toByteArray(Charsets.UTF_8) ?: ByteArray(0)

            val requestHead = buildString {
                append("$method $path HTTP/1.1\r\n")
                append("Host: ${endpoint.host}:${endpoint.port}\r\n")
                append("Connection: close\r\n")
                append("Accept: application/json\r\n")
                if (!pairingKey.isNullOrBlank()) {
                    append("X-Pairing-Key: $pairingKey\r\n")
                }
                if (bodyBytes.isNotEmpty() || method == "POST") {
                    append("Content-Type: application/json; charset=utf-8\r\n")
                    append("Content-Length: ${bodyBytes.size}\r\n")
                }
                append("\r\n")
            }

            output.write(requestHead.toByteArray(Charsets.ISO_8859_1))
            if (bodyBytes.isNotEmpty()) {
                output.write(bodyBytes)
            }
            output.flush()

            val parsed = LanWebSocketCodec.readHttpHeaders(input)
                ?: return Result.failure(IllegalStateException("Peer closed the connection without responding."))
            val (statusLine, headers) = parsed
            val statusCode = statusLine.split(' ').getOrNull(1)?.toIntOrNull()
                ?: return Result.failure(IllegalStateException("Invalid HTTP status line from peer."))

            val contentLength = headers["content-length"]?.toIntOrNull()
            val body = if (contentLength != null) {
                if (contentLength > LanSyncJson.MAX_PAYLOAD_BYTES) {
                    return Result.failure(IllegalStateException("Response exceeds 10 MB sync limit."))
                }
                String(LanWebSocketCodec.readFully(input, contentLength), Charsets.UTF_8)
            } else {
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                while (true) {
                    val n = input.read(buf)
                    if (n == -1) break
                    total += n
                    if (total > LanSyncJson.MAX_PAYLOAD_BYTES) {
                        return Result.failure(IllegalStateException("Response exceeds 10 MB sync limit."))
                    }
                    out.write(buf, 0, n)
                }
                out.toString(Charsets.UTF_8.name())
            }
            Result.success(HttpResult(statusCode = statusCode, body = body))
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "Could not reach ${endpoint.baseUrl}. Check Wi-Fi, Hotspot (192.168.137.1), or Firewall port ${endpoint.port}.",
                    e
                )
            )
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun openSocket(endpoint: ValidatedLanEndpoint, readTimeout: Int): Socket {
        val plain = Socket()
        plain.connect(InetSocketAddress(endpoint.host, endpoint.port), connectTimeoutMs)
        plain.soTimeout = readTimeout
        return if (endpoint.isTls) {
            (SSLSocketFactory.getDefault() as SSLSocketFactory)
                .createSocket(plain, endpoint.host, endpoint.port, true)
        } else {
            plain
        }
    }

    private fun mapHttpError(statusCode: Int, body: String): Exception {
        val serverMsg = runCatching { LanSyncJson.errorAdapter.fromJson(body)?.error }.getOrNull()
        val msg = when {
            !serverMsg.isNullOrBlank() -> serverMsg
            statusCode == 401 -> "Pairing Key mismatch (HTTP 401). Double-check the 6-character key on both devices."
            statusCode == 429 -> "Too many wrong Pairing Key attempts. Wait 30 seconds and retry."
            else -> "LAN Sync failed with HTTP $statusCode."
        }
        return IllegalStateException(msg)
    }
}
