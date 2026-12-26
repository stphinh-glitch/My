package com.example.privacy

import android.net.Uri
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

object UrlSanitizer {
    private val trackingParams = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "utm_id", "fbclid", "gclid", "dclid", "msclkid", "mc_eid", "yclid", "_hsenc", "_hsmi"
    )

    private val allowedSchemes = setOf("http", "https")

    fun resolveUserInput(rawInput: String, httpsOnly: Boolean): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ""

        // Direct URL with explicit scheme
        val lower = trimmed.lowercase(Locale.ROOT)
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            val upgraded = if (httpsOnly && lower.startsWith("http://")) {
                "https://" + trimmed.substring(7)
            } else {
                trimmed
            }
            return stripTrackingParams(upgraded)
        }

        // Disallow dangerous/unsupported schemes from address bar
        if (lower.startsWith("javascript:") || lower.startsWith("file:") || lower.startsWith("content:") || lower.startsWith("data:")) {
            return ""
        }

        // Heuristic: treat as domain if contains a dot without spaces
        val looksLikeDomain = !trimmed.contains(' ') &&
            trimmed.contains('.') &&
            trimmed.indexOf('.') in 1 until (trimmed.length - 1)

        return if (looksLikeDomain) {
            val scheme = if (httpsOnly) "https://" else "http://"
            stripTrackingParams("$scheme$trimmed")
        } else {
            val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
            "https://duckduckgo.com/?q=$encoded"
        }
    }

    fun isSafeWebUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val scheme = runCatching { Uri.parse(url).scheme?.lowercase(Locale.ROOT) }.getOrNull()
        return scheme in allowedSchemes
    }

    fun extractOrigin(url: String?): String? {
        if (!isSafeWebUrl(url)) return null
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        val port = uri.port
        return if (port != -1 && ((scheme == "http" && port != 80) || (scheme == "https" && port != 443))) {
            "$scheme://$host:$port"
        } else {
            "$scheme://$host"
        }
    }

    fun extractHostDisplay(url: String?): String {
        if (url.isNullOrBlank()) return "New Tab"
        return runCatching { Uri.parse(url).host?.removePrefix("www.") ?: url }.getOrDefault(url)
    }

    fun stripTrackingParams(url: String): String {
        return runCatching {
            val uri = Uri.parse(url)
            val queryNames = uri.queryParameterNames
            if (queryNames.isEmpty() || queryNames.none { it.lowercase(Locale.ROOT) in trackingParams }) {
                return url
            }
            val builder = uri.buildUpon().clearQuery()
            for (name in queryNames) {
                if (name.lowercase(Locale.ROOT) !in trackingParams) {
                    uri.getQueryParameters(name).forEach { value ->
                        builder.appendQueryParameter(name, value)
                    }
                }
            }
            builder.build().toString()
        }.getOrDefault(url)
    }
}
