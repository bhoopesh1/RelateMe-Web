package com.example.data.lansync

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * On-demand pure-Kotlin HTTP/1.1 + RFC 6455 WebSocket LAN Sync server (default port 8765).
 *
 * Security hardening:
 * - Accepts only private-LAN, hotspot, link-local, or loopback clients.
 * - No wildcard CORS headers.
 * - Enforces constant-time 6-char `X-Pairing-Key` check + per-IP failure lockout (5 -> 30s).
 * - Enforces strict HTTP header (8 KB) and body (10 MB) caps.
 * - Only runs while the user enables LAN Sync Host inside the app.
 */
class LanSyncServer(
    private val port: Int = LanSyncJson.DEFAULT_PORT,
    private val deviceIdProvider: () -> String,
    private val deviceNameProvider: () -> String,
    private val pairingKeyProvider: () -> String,
    private val lastSyncMillisProvider: () -> Long,
    private val snapshotProvider: suspend () -> LanSyncSnapshot,
    private val onCommitReceived: suspend (LanSyncCommitRequest) -> Result<LanSyncCommitResponse>,
    private val onWsEvent: (LanSyncWsEvent) -> Unit = {},
    private val onClientCountChanged: (Int) -> Unit = {},
    private val rateLimiter: PairingRateLimiter = PairingRateLimiter(),
) {
    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var executor: ExecutorService? = null
    private val wsClients = CopyOnWriteArrayList<WsClient>()

    private class WsClient(
        val socket: Socket,
        val output: OutputStream,
    ) {
        val lock = Any()
        fun sendText(text: String): Boolean {
            return try {
                synchronized(lock) {
                    LanWebSocketCodec.writeFrame(
                        output = output,
                        opcode = LanWebSocketCodec.OPCODE_TEXT,
                        payload = text.toByteArray(Charsets.UTF_8),
                        mask = false
                    )
                }
                true
            } catch (_: Exception) {
                false
            }
        }

        fun sendPong(payload: ByteArray) {
            runCatching {
                synchronized(lock) {
                    LanWebSocketCodec.writeFrame(
                        output = output,
                        opcode = LanWebSocketCodec.OPCODE_PONG,
                        payload = payload,
                        mask = false
                    )
                }
            }
        }

        fun closeQuietly() {
            runCatching { socket.close() }
        }
    }

    val isRunning: Boolean get() = running.get()

    val boundPort: Int
        get() = serverSocket?.localPort ?: port

    val connectedWsCount: Int
        get() = wsClients.size

    fun start(): Result<Int> {
        if (running.get()) {
            return Result.success(boundPort)
        }
        return try {
            val socket = ServerSocket()
            socket.reuseAddress = true
            socket.bind(InetSocketAddress(port))
            serverSocket = socket
            val pool = Executors.newCachedThreadPool { r ->
                Thread(r, "RelateMe-LanSync").apply { isDaemon = true }
            }
            executor = pool
            running.set(true)

            pool.execute { acceptLoop(socket, pool) }
            Result.success(socket.localPort)
        } catch (e: Exception) {
            stop()
            Result.failure(
                IllegalStateException(
                    "Could not start LAN Sync server on port $port. Another app may be using it. (${e.message ?: "bind error"})",
                    e
                )
            )
        }
    }

    fun stop() {
        running.set(false)
        wsClients.forEach { it.closeQuietly() }
        wsClients.clear()
        onClientCountChanged(0)
        runCatching { serverSocket?.close() }
        serverSocket = null
        executor?.shutdownNow()
        executor = null
    }

    fun broadcastEvent(event: LanSyncWsEvent) {
        val json = LanSyncJson.wsEventAdapter.toJson(event)
        val dead = mutableListOf<WsClient>()
        for (client in wsClients) {
            if (!client.sendText(json)) {
                dead.add(client)
            }
        }
        if (dead.isNotEmpty()) {
            dead.forEach { it.closeQuietly() }
            wsClients.removeAll(dead.toSet())
            onClientCountChanged(wsClients.size)
        }
    }

    private fun acceptLoop(server: ServerSocket, pool: ExecutorService) {
        while (running.get() && !server.isClosed) {
            try {
                val client = server.accept()
                if (!LanSecurityGuard.isClientAddressAllowed(client.inetAddress)) {
                    runCatching { client.close() }
                    continue
                }
                pool.execute { handleConnection(client) }
            } catch (_: SocketException) {
                break
            } catch (_: IOException) {
                if (!running.get()) break
            }
        }
    }

    private fun handleConnection(socket: Socket) {
        val clientIp = socket.inetAddress?.hostAddress ?: "unknown"
        var upgradedToWs = false
        try {
            socket.soTimeout = 15_000
            val input = BufferedInputStream(socket.getInputStream())
            val output = BufferedOutputStream(socket.getOutputStream())

            val parsed = LanWebSocketCodec.readHttpHeaders(input) ?: return
            val (requestLine, headers) = parsed
            val parts = requestLine.split(' ')
            if (parts.size < 2) {
                sendError(output, 400, "Malformed request line.", "BAD_REQUEST")
                return
            }
            val method = parts[0].uppercase()
            val fullTarget = parts[1]
            val path = fullTarget.substringBefore('?')
            val queryParams = LanWebSocketCodec.parseQueryParams(
                fullTarget.substringAfter('?', "")
            )

            // Route 1: WebSocket live channel (/ws/host-sync)
            val isWsUpgrade = headers["upgrade"]?.equals("websocket", ignoreCase = true) == true
            if (path == "/ws/host-sync" && method == "GET" && isWsUpgrade) {
                val keyCandidate = headers["x-pairing-key"] ?: queryParams["key"]
                if (!authorizeRequest(clientIp, keyCandidate, output)) return
                val wsKey = headers["sec-websocket-key"]
                if (wsKey.isNullOrBlank()) {
                    sendError(output, 400, "Missing Sec-WebSocket-Key header.", "BAD_REQUEST")
                    return
                }
                val acceptKey = LanWebSocketCodec.computeAcceptKey(wsKey)
                val handshake = buildString {
                    append("HTTP/1.1 101 Switching Protocols\r\n")
                    append("Upgrade: websocket\r\n")
                    append("Connection: Upgrade\r\n")
                    append("Sec-WebSocket-Accept: $acceptKey\r\n")
                    append("\r\n")
                }
                output.write(handshake.toByteArray(Charsets.ISO_8859_1))
                output.flush()

                upgradedToWs = true
                socket.soTimeout = 0 // persistent live stream
                handleWebSocketSession(socket, input, output)
                return
            }

            // Route 2: Minimal unauthenticated discovery/status endpoint (no PII)
            if (path == "/api/sync/status" && method == "GET") {
                val resp = LanSyncStatusResponse(
                    app = LanSyncJson.APP_NAME,
                    protocolVersion = LanSyncJson.PROTOCOL_VERSION,
                    deviceId = deviceIdProvider(),
                    deviceName = deviceNameProvider(),
                    hostRole = "android",
                    port = boundPort,
                    wsPath = "/ws/host-sync",
                    pairingRequired = true,
                    lastSyncMillis = lastSyncMillisProvider(),
                    timestampMillis = System.currentTimeMillis()
                )
                sendJson(output, 200, LanSyncJson.statusAdapter.toJson(resp))
                return
            }

            // Protected routes below require X-Pairing-Key
            val headerKey = headers["x-pairing-key"]
            if (!authorizeRequest(clientIp, headerKey, output)) return

            when {
                path == "/api/sync/pair" && method == "POST" -> {
                    val body = readBody(input, headers, output) ?: return
                    // Optional payload validation
                    if (body.isNotBlank()) {
                        runCatching { LanSyncJson.pairRequestAdapter.fromJson(body) }
                    }
                    val resp = LanSyncPairResponse(
                        paired = true,
                        deviceId = deviceIdProvider(),
                        deviceName = deviceNameProvider(),
                        protocolVersion = LanSyncJson.PROTOCOL_VERSION,
                        wsPath = "/ws/host-sync",
                        serverTimeMillis = System.currentTimeMillis()
                    )
                    sendJson(output, 200, LanSyncJson.pairResponseAdapter.toJson(resp))
                }

                path == "/api/sync/snapshot" && method == "GET" -> {
                    val snapshot = kotlinx.coroutines.runBlocking { snapshotProvider() }
                    sendJson(output, 200, LanSyncJson.snapshotAdapter.toJson(snapshot))
                }

                path == "/api/sync/snapshot" && method == "POST" -> {
                    val body = readBody(input, headers, output) ?: return
                    val incoming = runCatching { LanSyncJson.snapshotAdapter.fromJson(body) }.getOrNull()
                    if (incoming == null) {
                        sendError(output, 400, "Invalid snapshot JSON payload.", "INVALID_SNAPSHOT")
                        return
                    }
                    broadcastEvent(
                        LanSyncWsEvent(
                            type = "sync_requested",
                            deviceId = incoming.deviceId,
                            deviceName = incoming.deviceName,
                            summary = "Peer staged ${incoming.totalRecordCount} record(s) for review"
                        )
                    )
                    val resp = LanSyncCommitResponse(
                        accepted = true,
                        syncId = "",
                        appliedCount = incoming.totalRecordCount,
                        message = "Snapshot received. Proceed to /api/sync/commit after review."
                    )
                    sendJson(output, 200, LanSyncJson.commitResponseAdapter.toJson(resp))
                }

                path == "/api/sync/commit" && method == "POST" -> {
                    val body = readBody(input, headers, output) ?: return
                    val commitReq = runCatching { LanSyncJson.commitRequestAdapter.fromJson(body) }.getOrNull()
                    if (commitReq == null) {
                        sendError(output, 400, "Invalid commit JSON payload.", "INVALID_COMMIT")
                        return
                    }
                    val result = kotlinx.coroutines.runBlocking { onCommitReceived(commitReq) }
                    result.onSuccess { resp ->
                        broadcastEvent(
                            LanSyncWsEvent(
                                type = "sync_committed",
                                deviceId = deviceIdProvider(),
                                deviceName = deviceNameProvider(),
                                syncId = resp.syncId,
                                summary = "Applied ${resp.appliedCount} synced record(s)"
                            )
                        )
                        sendJson(output, 200, LanSyncJson.commitResponseAdapter.toJson(resp))
                    }.onFailure { err ->
                        sendError(output, 500, err.message ?: "Failed to apply sync commit.", "COMMIT_FAILED")
                    }
                }

                else -> sendError(output, 404, "Endpoint not found.", "NOT_FOUND")
            }
        } catch (_: Exception) {
            // Silently close malformed/aborted LAN socket
        } finally {
            if (!upgradedToWs) {
                runCatching { socket.close() }
            }
        }
    }

    private fun handleWebSocketSession(
        socket: Socket,
        input: BufferedInputStream,
        output: BufferedOutputStream,
    ) {
        val wsClient = WsClient(socket, output)
        wsClients.add(wsClient)
        onClientCountChanged(wsClients.size)

        // Greet connected desktop peer immediately
        wsClient.sendText(
            LanSyncJson.wsEventAdapter.toJson(
                LanSyncWsEvent(
                    type = "hello",
                    deviceId = deviceIdProvider(),
                    deviceName = deviceNameProvider(),
                    summary = "Connected to Relate-Me Android LAN Host"
                )
            )
        )

        try {
            while (running.get() && !socket.isClosed) {
                val frame = LanWebSocketCodec.readFrame(input) ?: break
                when (frame.opcode) {
                    LanWebSocketCodec.OPCODE_TEXT -> {
                        val text = String(frame.payload, Charsets.UTF_8)
                        val event = runCatching { LanSyncJson.wsEventAdapter.fromJson(text) }.getOrNull()
                        if (event != null) {
                            if (event.type == "ping") {
                                wsClient.sendText(
                                    LanSyncJson.wsEventAdapter.toJson(
                                        LanSyncWsEvent(
                                            type = "pong",
                                            deviceId = deviceIdProvider(),
                                            deviceName = deviceNameProvider()
                                        )
                                    )
                                )
                            } else {
                                onWsEvent(event)
                            }
                        }
                    }
                    LanWebSocketCodec.OPCODE_PING -> wsClient.sendPong(frame.payload)
                    LanWebSocketCodec.OPCODE_CLOSE -> break
                }
            }
        } catch (_: Exception) {
            // Peer disconnected cleanly or timed out
        } finally {
            wsClients.remove(wsClient)
            wsClient.closeQuietly()
            onClientCountChanged(wsClients.size)
        }
    }

    private fun authorizeRequest(
        clientIp: String,
        candidateKey: String?,
        output: OutputStream,
    ): Boolean {
        if (rateLimiter.isLockedOut(clientIp)) {
            val retryAfter = rateLimiter.remainingLockoutSeconds(clientIp)
            sendError(
                output = output,
                statusCode = 429,
                message = "Too many invalid pairing attempts. Try again in ${retryAfter}s.",
                code = "RATE_LIMITED",
                extraHeaders = mapOf("Retry-After" to retryAfter.toString())
            )
            return false
        }
        val expected = pairingKeyProvider()
        if (!LanSecurityGuard.verifyPairingKey(candidateKey, expected)) {
            rateLimiter.recordFailure(clientIp)
            sendError(
                output = output,
                statusCode = 401,
                message = "Invalid or missing X-Pairing-Key (HTTP 401). Check the 6-character code on your phone.",
                code = "UNAUTHORIZED"
            )
            return false
        }
        rateLimiter.recordSuccess(clientIp)
        return true
    }

    private fun readBody(
        input: BufferedInputStream,
        headers: Map<String, String>,
        output: OutputStream,
    ): String? {
        val lenRaw = headers["content-length"] ?: return ""
        val length = lenRaw.toIntOrNull()
        if (length == null || length < 0) {
            sendError(output, 400, "Invalid Content-Length header.", "BAD_REQUEST")
            return null
        }
        if (length > LanSyncJson.MAX_PAYLOAD_BYTES) {
            sendError(output, 413, "Sync payload exceeds 10 MB limit.", "PAYLOAD_TOO_LARGE")
            return null
        }
        if (length == 0) return ""
        val bytes = LanWebSocketCodec.readFully(input, length)
        return String(bytes, Charsets.UTF_8)
    }

    private fun sendJson(
        output: OutputStream,
        statusCode: Int,
        jsonBody: String,
        extraHeaders: Map<String, String> = emptyMap(),
    ) {
        val bodyBytes = jsonBody.toByteArray(Charsets.UTF_8)
        val reason = when (statusCode) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            404 -> "Not Found"
            413 -> "Payload Too Large"
            429 -> "Too Many Requests"
            else -> "Internal Server Error"
        }
        val head = buildString {
            append("HTTP/1.1 $statusCode $reason\r\n")
            append("Content-Type: application/json; charset=utf-8\r\n")
            append("Content-Length: ${bodyBytes.size}\r\n")
            append("Cache-Control: no-store\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Connection: close\r\n")
            extraHeaders.forEach { (k, v) -> append("$k: $v\r\n") }
            append("\r\n")
        }
        output.write(head.toByteArray(Charsets.ISO_8859_1))
        output.write(bodyBytes)
        output.flush()
    }

    private fun sendError(
        output: OutputStream,
        statusCode: Int,
        message: String,
        code: String,
        extraHeaders: Map<String, String> = emptyMap(),
    ) {
        val payload = LanSyncJson.errorAdapter.toJson(LanSyncErrorResponse(error = message, code = code))
        sendJson(output, statusCode, payload, extraHeaders)
    }
}
