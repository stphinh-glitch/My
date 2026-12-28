package com.example.privacy

import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class ParsedProxy(
    val scheme: String,
    val host: String,
    val port: Int,
    val username: String = "",
    val password: String = ""
) {
    val hasAuth: Boolean
        get() = username.isNotEmpty() || password.isNotEmpty()

    /** Scheme + host + port only — valid for AndroidX ProxyConfig.Builder.addProxyRule(). */
    val proxyRuleUrl: String
        get() = "$scheme://$host:$port"

    /** Masked label suitable for UI display without exposing passwords. */
    val displayLabel: String
        get() = if (hasAuth) "$host:$port (auth)" else "$host:$port"

    /** Canonical lossless storage format preserving scheme, host, port, and auth. */
    val canonicalString: String
        get() = if (hasAuth) "$scheme://$host:$port:$username:$password" else "$scheme://$host:$port"
}

object ProxyParser {
    private val VALID_SCHEMES = setOf("http", "https", "socks5", "socks4")

    fun normalizeForStorage(raw: String): String {
        val trimmed = raw.lineSequence().firstOrNull()?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        return parse(trimmed)?.canonicalString ?: trimmed
    }

    /**
     * Parses common proxy formats:
     * - hostname:port:username:password
     * - username:password:hostname:port
     * - http://hostname:port:username:password
     * - http://username:password@hostname:port (or without scheme)
     * - hostname:port (or http://hostname:port, socks5://hostname:port)
     */
    fun parse(raw: String): ParsedProxy? {
        val firstLine = raw.lineSequence().firstOrNull()?.trim().orEmpty()
        if (firstLine.isEmpty()) return null

        var scheme = "http"
        var body = firstLine

        val schemeIdx = firstLine.indexOf("://")
        if (schemeIdx > 0) {
            val candidateScheme = firstLine.substring(0, schemeIdx).lowercase()
            scheme = when (candidateScheme) {
                "socks" -> "socks5"
                in VALID_SCHEMES -> candidateScheme
                else -> return null
            }
            body = firstLine.substring(schemeIdx + 3)
        }

        // Strip trailing path/slash if any
        val slashIdx = body.indexOf('/')
        if (slashIdx >= 0) {
            body = body.substring(0, slashIdx)
        }
        body = body.trim()
        if (body.isEmpty() || body.any { it.isWhitespace() }) return null

        // Case 1: user:pass@host:port
        val atIdx = body.lastIndexOf('@')
        if (atIdx >= 0) {
            val authPart = body.substring(0, atIdx)
            val hostPortPart = body.substring(atIdx + 1)
            val colonIdx = hostPortPart.lastIndexOf(':')
            if (colonIdx <= 0) return null
            val host = hostPortPart.substring(0, colonIdx).trim()
            val port = hostPortPart.substring(colonIdx + 1).toIntOrNull() ?: return null
            if (!isValidHost(host) || port !in 1..65535) return null

            val authColon = authPart.indexOf(':')
            val rawUser = if (authColon >= 0) authPart.substring(0, authColon) else authPart
            val rawPass = if (authColon >= 0) authPart.substring(authColon + 1) else ""
            return ParsedProxy(
                scheme = scheme,
                host = host,
                port = port,
                username = decodeIfEncoded(rawUser),
                password = decodeIfEncoded(rawPass)
            )
        }

        val parts = body.split(':')
        return when {
            // Case 2: hostname:port
            parts.size == 2 -> {
                val host = parts[0].trim()
                val port = parts[1].toIntOrNull() ?: return null
                if (!isValidHost(host) || port !in 1..65535) return null
                ParsedProxy(scheme = scheme, host = host, port = port)
            }

            // Case 3: hostname:port:username:password OR username:password:hostname:port
            parts.size >= 4 -> {
                val secondAsPort = parts[1].toIntOrNull()
                val lastAsPort = parts.last().toIntOrNull()

                when {
                    // Standard: host:port:user:pass (pass may contain ':')
                    secondAsPort != null && secondAsPort in 1..65535 && isValidHost(parts[0]) -> {
                        ParsedProxy(
                            scheme = scheme,
                            host = parts[0].trim(),
                            port = secondAsPort,
                            username = parts[2],
                            password = parts.drop(3).joinToString(":")
                        )
                    }
                    // Alternate: user:pass:host:port
                    lastAsPort != null && lastAsPort in 1..65535 && isValidHost(parts[parts.size - 2]) -> {
                        val hostIdx = parts.size - 2
                        ParsedProxy(
                            scheme = scheme,
                            host = parts[hostIdx].trim(),
                            port = lastAsPort,
                            username = parts[0],
                            password = parts.subList(1, hostIdx).joinToString(":")
                        )
                    }
                    else -> null
                }
            }

            else -> null
        }
    }

    private fun isValidHost(host: String): Boolean {
        val h = host.trim()
        return h.isNotEmpty() &&
            !h.contains(' ') &&
            !h.contains('@') &&
            !h.contains('/') &&
            (h.contains('.') || h.equals("localhost", ignoreCase = true))
    }

    private fun decodeIfEncoded(value: String): String {
        if (!value.contains('%')) return value
        return runCatching {
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
        }.getOrDefault(value)
    }
}
