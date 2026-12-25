package com.example.core

import java.net.URI

/**
 * Central input, URI, identifier, and log redaction sanitizer.
 */
object SecuritySanitizer {

    private val VALID_ID_REGEX = Regex("[^a-zA-Z0-9_\\-]")
    private val DEBUG_TOKEN_REGEX = Regex("^[a-fA-F0-9\\-]{24,64}$")
    private val ALLOWED_INVITE_ROLES = setOf("ADMIN", "EDITOR", "CONTRIBUTOR", "VIEWER")

    // Dangerous Unicode BiDi overrides/isolates that can spoof rendered strings.
    private val BIDI_CONTROL_CHARS = setOf(
        '\u202A', '\u202B', '\u202C', '\u202D', '\u202E',
        '\u2066', '\u2067', '\u2068', '\u2069'
    )

    fun sanitizeMediaUri(raw: String?, maxLength: Int = 1000): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        if (trimmed.length > maxLength) return ""
        if (trimmed.any { it.code < 0x20 || it.code == 0x7F }) return ""
        if (trimmed.contains('\\')) return ""

        val lower = trimmed.lowercase()
        if (lower.startsWith("content://")) {
            val afterScheme = trimmed.substring(10)
            val authority = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
            if (authority.isBlank() || authority.contains('@')) return ""
            val segments = afterScheme.substringAfter('/', "").substringBefore('?').substringBefore('#').split('/')
            if (segments.any { it == ".." }) return ""
            return trimmed
        }

        if (!lower.startsWith("https://")) return ""

        val parsed = try {
            URI(trimmed)
        } catch (_: Exception) {
            return ""
        }
        val scheme = parsed.scheme?.lowercase() ?: return ""
        if (scheme != "https") return ""
        if (parsed.host.isNullOrBlank()) return ""

        val pathSegments = parsed.rawPath.orEmpty().split('/')
        if (pathSegments.any { it == ".." }) return ""

        return trimmed
    }

    fun sanitizeText(
        raw: String?,
        maxLength: Int = 500,
        allowNewlines: Boolean = true,
    ): String {
        if (raw.isNullOrEmpty()) return ""
        val sb = StringBuilder(minOf(raw.length, maxLength))
        for (ch in raw) {
            if (sb.length >= maxLength) break
            if (ch in BIDI_CONTROL_CHARS) continue
            val isCtrl = ch.code < 0x20 || ch.code == 0x7F
            if (isCtrl) {
                if (allowNewlines && (ch == '\n' || ch == '\t')) {
                    sb.append(ch)
                } else if (ch == '\r') {
                    // Normalize CR out
                    continue
                }
                continue
            }
            sb.append(ch)
        }
        return sb.toString().trim()
    }

    fun sanitizeEmail(raw: String?, maxLength: Int = 160): String {
        val cleaned = sanitizeText(raw, maxLength = maxLength, allowNewlines = false)
        if (cleaned.isEmpty()) return ""
        val atCount = cleaned.count { it == '@' }
        if (atCount != 1 || cleaned.startsWith('@') || cleaned.endsWith('@') || cleaned.contains(' ')) {
            return ""
        }
        return cleaned
    }

    fun sanitizeId(raw: String?, maxLength: Int = 128): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        return VALID_ID_REGEX.replace(trimmed, "").take(maxLength)
    }

    fun sanitizeInviteRole(role: String?): String {
        val normalized = role?.trim()?.uppercase().orEmpty()
        return if (normalized in ALLOWED_INVITE_ROLES) normalized else "VIEWER"
    }

    fun isValidDebugToken(token: String?): Boolean =
        !token.isNullOrBlank() && DEBUG_TOKEN_REGEX.matches(token.trim())

    fun redactUid(uid: String?): String {
        val trimmed = uid?.trim().orEmpty()
        if (trimmed.isEmpty()) return "none"
        return if (trimmed.length <= 4) "***" else "uid_***${trimmed.takeLast(4)}"
    }

    fun redactEmail(email: String?): String {
        val trimmed = email?.trim().orEmpty()
        val atIdx = trimmed.indexOf('@')
        if (atIdx <= 0 || atIdx >= trimmed.lastIndex) return "redacted"
        val local = trimmed.substring(0, atIdx)
        val domain = trimmed.substring(atIdx + 1)
        return "${local.first()}***@$domain"
    }
}
