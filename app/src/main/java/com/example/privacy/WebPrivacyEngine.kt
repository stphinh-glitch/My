package com.example.privacy

import android.annotation.SuppressLint
import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.example.data.local.BrowserProfileEntity
import com.example.data.local.ProfileCookieEntity
import com.example.data.model.UserAgentPreset
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

object WebPrivacyEngine {
    private val proxyExecutor = Executors.newSingleThreadExecutor()

    @Volatile
    private var hasActiveProxyOverride = false

    @Volatile
    var activeParsedProxy: ParsedProxy? = null
        private set

    fun resolveUserAgent(profile: BrowserProfileEntity, defaultUserAgent: String): String {
        val preset = UserAgentPreset.fromId(profile.userAgentPresetId)
        return when (preset) {
            UserAgentPreset.ANDROID_DEFAULT -> sanitizeAndroidWebViewUa(defaultUserAgent)
            UserAgentPreset.CUSTOM -> profile.customUserAgent.trim().ifBlank { sanitizeAndroidWebViewUa(defaultUserAgent) }
            else -> preset.userAgent
        }
    }

    /**
     * Removes embedded WebView tokens ("; wv" and "Version/4.0 ") from the real Android
     * Chromium User-Agent so it matches the device's genuine OS and Chrome version.
     */
    fun sanitizeAndroidWebViewUa(rawUa: String): String {
        if (rawUa.isBlank()) return rawUa
        return rawUa
            .replace("; wv)", ")")
            .replace("; wv;", ";")
            .replace(Regex("Version/\\d+(?:\\.\\d+)*\\s+"), "")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }

    fun isUaOsMismatch(profile: BrowserProfileEntity): Boolean {
        val preset = UserAgentPreset.fromId(profile.userAgentPresetId)
        if (preset == UserAgentPreset.DESKTOP_CHROME || preset == UserAgentPreset.DESKTOP_FIREFOX) {
            return true
        }
        if (preset == UserAgentPreset.CUSTOM) {
            val ua = profile.customUserAgent.lowercase()
            if (ua.isNotBlank() && (ua.contains("windows") || ua.contains("macintosh") || ua.contains("x11;") || ua.contains("firefox/"))) {
                return true
            }
        }
        return false
    }

    fun buildPrivacyHeaders(profile: BrowserProfileEntity): Map<String, String> {
        val headers = mutableMapOf<String, String>()
        if (profile.sendDoNotTrack) {
            headers["DNT"] = "1"
        }
        if (profile.sendGpc) {
            headers["Sec-GPC"] = "1"
        }
        val lang = profile.acceptLanguage.trim()
        if (lang.isNotEmpty()) {
            headers["Accept-Language"] = lang
        }
        return headers
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun applyProfileSettings(webView: WebView, profile: BrowserProfileEntity, defaultUa: String) {
        runCatching {
            val settings = webView.settings

            // Hardened WebView defaults: disallow local file & content access
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            @Suppress("DEPRECATION")
            settings.allowFileAccessFromFileURLs = false
            @Suppress("DEPRECATION")
            settings.allowUniversalAccessFromFileURLs = false
            settings.setGeolocationEnabled(!profile.denyDevicePermissions)

            settings.javaScriptEnabled = profile.javaScriptEnabled
            settings.domStorageEnabled = true
            settings.javaScriptCanOpenWindowsAutomatically = !profile.blockPopups
            settings.setSupportMultipleWindows(false)
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.cacheMode = if (profile.ephemeralSession) {
                WebSettings.LOAD_NO_CACHE
            } else {
                WebSettings.LOAD_DEFAULT
            }
            settings.mixedContentMode = if (profile.httpsOnly) {
                WebSettings.MIXED_CONTENT_NEVER_ALLOW
            } else {
                WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { settings.safeBrowsingEnabled = profile.safeBrowsingEnabled }
            }

            val resolvedUa = resolveUserAgent(profile, defaultUa)
            if (settings.userAgentString != resolvedUa) {
                settings.userAgentString = resolvedUa
            }

            runCatching {
                val cookieManager = CookieManager.getInstance()
                cookieManager.setAcceptCookie(true)
                cookieManager.setAcceptThirdPartyCookies(webView, !profile.blockThirdPartyCookies)
            }
        }
    }

    fun isProxyOverrideSupported(): Boolean =
        runCatching { WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE) }
            .getOrDefault(false)

    fun applyProxy(
        proxyRule: String,
        webViewContext: android.content.Context? = null,
        onStatus: (String) -> Unit
    ) {
        val trimmed = proxyRule.trim()
        if (webViewContext != null) {
            runCatching {
                WebViewDatabase.getInstance(webViewContext).clearHttpAuthUsernamePassword()
            }
        }

        if (trimmed.isEmpty()) {
            activeParsedProxy = null
            if (!hasActiveProxyOverride) {
                onStatus("Direct connection")
                return
            }
            if (!isProxyOverrideSupported()) {
                hasActiveProxyOverride = false
                onStatus("Direct (Proxy API unavailable)")
                return
            }
            runCatching {
                ProxyController.getInstance().clearProxyOverride(proxyExecutor) {
                    hasActiveProxyOverride = false
                    onStatus("Direct connection")
                }
            }.onFailure {
                hasActiveProxyOverride = false
                onStatus("Direct connection")
            }
            return
        }

        val parsed = ProxyParser.parse(trimmed)
        if (parsed == null) {
            activeParsedProxy = null
            onStatus("Invalid proxy format (use host:port:user:pass or user:pass:host:port)")
            return
        }

        // Update active proxy immediately so HTTP 407 auth & IP checks can read credentials
        activeParsedProxy = parsed

        if (!isProxyOverrideSupported()) {
            onStatus("Proxy parsed (${parsed.displayLabel}), WebView override unsupported")
            return
        }

        runCatching {
            // Do NOT call .addDirect() so traffic never silently leaks the real IP on proxy failure
            val config = ProxyConfig.Builder()
                .addProxyRule(parsed.proxyRuleUrl)
                .build()
            ProxyController.getInstance().setProxyOverride(config, proxyExecutor) {
                hasActiveProxyOverride = true
                onStatus("Proxy active: ${parsed.displayLabel}")
            }
        }.onFailure { err ->
            onStatus("Proxy error: ${err.localizedMessage ?: "invalid rule"}")
        }
    }

    suspend fun applyProxyAndAwait(
        proxyRule: String,
        webViewContext: android.content.Context? = null
    ): String = suspendCancellableCoroutine { cont ->
        applyProxy(proxyRule, webViewContext) { status ->
            if (cont.isActive) cont.resume(status)
        }
    }

    suspend fun clearAllWebData(webView: WebView?) {
        val appContext = webView?.context?.applicationContext
        webView?.post {
            runCatching {
                webView.clearCache(true)
                webView.clearFormData()
                webView.clearHistory()
                webView.clearSslPreferences()
            }
        }
        if (appContext != null) {
            runCatching {
                WebViewDatabase.getInstance(appContext).clearHttpAuthUsernamePassword()
            }
        }
        runCatching { WebStorage.getInstance().deleteAllData() }
        val cookieManager = runCatching { CookieManager.getInstance() }.getOrNull() ?: return
        suspendCancellableCoroutine { cont ->
            runCatching {
                cookieManager.removeAllCookies {
                    cookieManager.flush()
                    if (cont.isActive) cont.resume(Unit)
                }
            }.onFailure {
                if (cont.isActive) cont.resume(Unit)
            }
        }
    }

    fun captureCookieHeader(origin: String): String {
        return runCatching {
            CookieManager.getInstance().getCookie(origin).orEmpty()
        }.getOrDefault("")
    }

    suspend fun restoreCookies(snapshots: List<ProfileCookieEntity>) {
        if (snapshots.isEmpty()) return
        runCatching {
            val cookieManager = CookieManager.getInstance()
            snapshots.forEach { snapshot ->
                val parts = snapshot.cookieHeader.split(';').map { it.trim() }.filter { it.isNotEmpty() }
                parts.forEach { cookiePair ->
                    cookieManager.setCookie(snapshot.origin, cookiePair)
                }
            }
            cookieManager.flush()
        }
    }
}
