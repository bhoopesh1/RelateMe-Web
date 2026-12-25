package com.example.data.lansync

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

/**
 * Validated private-LAN endpoint components used by [LanSyncClient].
 */
data class ValidatedLanEndpoint(
    val scheme: String,
    val host: String,
    val port: Int,
    val isTls: Boolean,
) {
    val baseUrl: String get() = "$scheme://$host:$port"
}

/**
 * Security controls for peer-to-peer Local Wi-Fi & Mobile Hotspot sync:
 * - Unambiguous 6-character case-insensitive Pairing Key via [SecureRandom]
 * - Constant-time pairing key verification via [MessageDigest.isEqual]
 * - Per-client failure rate limiter (5 attempts -> 30s lockout)
 * - Strict private-LAN / hotspot / loopback IPv4 allowlist (blocks public IPs, DNS, SSRF)
 */
object LanSecurityGuard {

    // Excludes visually ambiguous characters: 0, O, 1, I
    private const val PAIRING_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val PAIRING_KEY_LENGTH = 6
    private const val MAX_HEADER_BYTES = 8 * 1024

    private val IPV4_LITERAL_REGEX = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")
    private val secureRandom = SecureRandom()

    fun generatePairingKey(): String = buildString(PAIRING_KEY_LENGTH) {
        repeat(PAIRING_KEY_LENGTH) {
            append(PAIRING_ALPHABET[secureRandom.nextInt(PAIRING_ALPHABET.length)])
        }
    }

    fun normalizePairingKey(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.trim()
            .replace(" ", "")
            .replace("-", "")
            .uppercase()
    }

    /**
     * Constant-time pairing key verification so remote peers cannot infer characters via timing.
     */
    fun verifyPairingKey(candidate: String?, expected: String?): Boolean {
        val normCandidate = normalizePairingKey(candidate)
        val normExpected = normalizePairingKey(expected)
        if (normExpected.length != PAIRING_KEY_LENGTH || normCandidate.length != PAIRING_KEY_LENGTH) {
            return false
        }
        return MessageDigest.isEqual(
            normCandidate.toByteArray(Charsets.UTF_8),
            normExpected.toByteArray(Charsets.UTF_8)
        )
    }

    /**
     * Accepts user-entered values such as "192.168.137.1", "192.168.137.1:8765",
     * or "http://192.168.1.42:8765/" and normalizes them into a strict base URL.
     */
    fun normalizeEndpointInput(rawInput: String): String {
        val trimmed = rawInput.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "http://$trimmed"
        }
        return try {
            val uri = URI(withScheme)
            val scheme = uri.scheme?.lowercase() ?: return withScheme
            val host = uri.host ?: return withScheme
            val port = if (uri.port > 0) uri.port else LanSyncJson.DEFAULT_PORT
            "$scheme://$host:$port"
        } catch (_: Exception) {
            withScheme
        }
    }

    /**
     * Strictly validates that [rawUrl] targets a literal private-LAN, hotspot, link-local,
     * or loopback IPv4 address. Blocks public IPs, DNS hostnames (prevents DNS rebinding / SSRF),
     * cloud metadata (169.254.169.254), userinfo (`@`), and non-http(s) schemes.
     */
    fun validatePrivateLanUrl(rawUrl: String): Result<ValidatedLanEndpoint> {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter the desktop LAN URL first."))
        }
        if (trimmed.length > 256 || trimmed.any { it.code < 0x20 || it.code == 0x7F }) {
            return Result.failure(IllegalArgumentException("Invalid LAN URL format."))
        }

        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return Result.failure(IllegalArgumentException("Could not parse LAN URL. Example: http://192.168.137.1:8765"))
        }

        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "http" && scheme != "https") {
            return Result.failure(IllegalArgumentException("Only http:// or https:// local LAN URLs are supported."))
        }
        if (!uri.userInfo.isNullOrEmpty()) {
            return Result.failure(IllegalArgumentException("Credentials in LAN URLs are not allowed. Use the Pairing Key instead."))
        }

        val host = uri.host?.trim().orEmpty()
        if (host.isEmpty()) {
            return Result.failure(IllegalArgumentException("LAN URL must contain an IPv4 address."))
        }
        if (!isAllowedPrivateIpv4Literal(host)) {
            return Result.failure(
                IllegalArgumentException(
                    "For security, LAN Sync only connects to private Wi-Fi, hotspot, or loopback IPv4 addresses (e.g., 192.168.x.x, 10.x.x.x, 172.16-31.x.x)."
                )
            )
        }

        val port = if (uri.port == -1) LanSyncJson.DEFAULT_PORT else uri.port
        if (port !in 1..65535) {
            return Result.failure(IllegalArgumentException("Invalid port number. Expected 1–65535 (default 8765)."))
        }

        return Result.success(
            ValidatedLanEndpoint(
                scheme = scheme,
                host = host,
                port = port,
                isTls = scheme == "https"
            )
        )
    }

    fun isAllowedPrivateIpv4Literal(host: String): Boolean {
        val match = IPV4_LITERAL_REGEX.matchEntire(host.trim()) ?: return false
        val octets = match.groupValues.drop(1).map { it.toIntOrNull() ?: return false }
        if (octets.any { it !in 0..255 }) return false
        val (a, b, c, d) = octets
        // Explicitly reject link-local cloud metadata service.
        if (a == 169 && b == 254 && c == 169 && d == 254) return false
        return when {
            a == 127 -> true // loopback
            a == 10 -> true // RFC1918
            a == 172 && b in 16..31 -> true // RFC1918
            a == 192 && b == 168 -> true // RFC1918 + Windows Mobile Hotspot (192.168.137.1)
            a == 169 && b == 254 -> true // IPv4 link-local (hotspot/direct)
            else -> false
        }
    }

    /**
     * Server-side guard ensuring accepted socket connections originate from local networks.
     */
    fun isClientAddressAllowed(address: InetAddress?): Boolean {
        if (address == null) return false
        if (address.isLoopbackAddress || address.isSiteLocalAddress || address.isLinkLocalAddress) {
            return true
        }
        return when (address) {
            is Inet4Address -> isAllowedPrivateIpv4Literal(address.hostAddress.orEmpty())
            is Inet6Address -> {
                val raw = address.address
                // IPv6 Unique Local Address (fc00::/7)
                raw.isNotEmpty() && (raw[0].toInt() and 0xFE) == 0xFC
            }
            else -> false
        }
    }

    fun isValidHeaderLength(byteCount: Int): Boolean = byteCount in 0..MAX_HEADER_BYTES
}

/**
 * Thread-safe sliding lockout rate limiter for pairing-key authentication.
 * Locks out a remote client IP for 30 seconds after 5 consecutive invalid pairing attempts.
 */
class PairingRateLimiter(
    private val maxFailures: Int = 5,
    private val lockoutMillis: Long = 30_000L,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) {
    private data class AttemptState(
        val failures: Int = 0,
        val lockedUntilMillis: Long = 0L,
    )

    private val attempts = ConcurrentHashMap<String, AttemptState>()

    fun isLockedOut(clientKey: String): Boolean {
        val state = attempts[clientKey] ?: return false
        val now = nowProvider()
        if (state.lockedUntilMillis > now) return true
        if (state.lockedUntilMillis != 0L && state.lockedUntilMillis <= now) {
            attempts.remove(clientKey)
        }
        return false
    }

    fun remainingLockoutSeconds(clientKey: String): Long {
        val state = attempts[clientKey] ?: return 0L
        val remaining = state.lockedUntilMillis - nowProvider()
        return if (remaining > 0L) (remaining + 999L) / 1000L else 0L
    }

    fun recordFailure(clientKey: String) {
        val now = nowProvider()
        attempts.compute(clientKey) { _, prev ->
            val current = if (prev == null || (prev.lockedUntilMillis in 1..now)) {
                AttemptState()
            } else {
                prev
            }
            val nextFailures = current.failures + 1
            if (nextFailures >= maxFailures) {
                AttemptState(failures = nextFailures, lockedUntilMillis = now + lockoutMillis)
            } else {
                AttemptState(failures = nextFailures, lockedUntilMillis = 0L)
            }
        }
    }

    fun recordSuccess(clientKey: String) {
        attempts.remove(clientKey)
    }

    fun clearAll() {
        attempts.clear()
    }
}
