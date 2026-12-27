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

    fun resolveUserAgent(profile: BrowserProfileEntity, defaultUserAgent: String): String {
        val preset = UserAgentPreset.fromId(profile.userAgentPresetId)
        return when (preset) {
            UserAgentPreset.ANDROID_DEFAULT -> defaultUserAgent
            UserAgentPreset.CUSTOM -> profile.customUserAgent.trim().ifBlank { defaultUserAgent }
            else -> preset.userAgent
        }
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

    fun applyProxy(proxyRule: String, onStatus: (String) -> Unit) {
        val trimmed = proxyRule.trim()
        if (trimmed.isEmpty()) {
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

        if (!isProxyOverrideSupported()) {
            onStatus("Unsupported on this WebView")
            return
        }

        runCatching {
            val config = ProxyConfig.Builder()
                .addProxyRule(trimmed)
                .addDirect()
                .build()
            ProxyController.getInstance().setProxyOverride(config, proxyExecutor) {
                hasActiveProxyOverride = true
                onStatus("Proxy active: $trimmed")
            }
        }.onFailure { err ->
            onStatus("Invalid proxy rule (${err.localizedMessage ?: "format error"})")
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
