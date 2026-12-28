package com.example.privacy

import android.util.Base64
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Authenticator
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class ConnectionInfo(
    val ip: String,
    val country: String,
    val countryCode: String,
    val city: String,
    val ipTimezone: String,
    val isp: String,
    val deviceTimezone: String,
    val suggestedAcceptLanguage: String,
    val countryLanguageLabel: String,
    val viaProxyLabel: String = ""
) {
    val timezoneMatchesDevice: Boolean
        get() = ipTimezone.isNotBlank() && ipTimezone.equals(deviceTimezone, ignoreCase = true)
}

sealed interface ConnectionCheckState {
    data object Idle : ConnectionCheckState
    data object Loading : ConnectionCheckState
    data class Success(val info: ConnectionInfo) : ConnectionCheckState
    data class Error(val message: String) : ConnectionCheckState
}

object NetworkDiagnostics {
    @Volatile
    private var proxyAuthLock = Any()

    init {
        // Allow Basic proxy auth over HTTPS CONNECT tunnels on Android
        runCatching {
            System.setProperty("jdk.http.auth.tunneling.disabledSchemes", "")
            System.setProperty("jdk.http.auth.proxying.disabledSchemes", "")
        }
    }

    suspend fun fetchConnectionInfo(proxy: ParsedProxy? = null): Result<ConnectionInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val primary = runCatching { fetchFromIpWhoIs(proxy) }
                if (primary.isSuccess) return@runCatching primary.getOrThrow()

                // Fallback to plain HTTP endpoint (works reliably with HTTP proxies that reject CONNECT)
                val fallback = runCatching { fetchFromIpApi(proxy) }
                if (fallback.isSuccess) return@runCatching fallback.getOrThrow()

                val rootErr = primary.exceptionOrNull() ?: fallback.exceptionOrNull()
                if (proxy != null) {
                    error(
                        "Proxy ${proxy.host}:${proxy.port} failed: ${
                            rootErr?.localizedMessage ?: "Connection refused or invalid auth"
                        }"
                    )
                } else {
                    error(rootErr?.localizedMessage ?: "Unable to resolve IP metadata")
                }
            }
        }

    private fun fetchFromIpWhoIs(proxy: ParsedProxy?): ConnectionInfo {
        val body = executeGet("https://ipwho.is/", proxy)
        val json = JSONObject(body)
        if (json.has("success") && !json.optBoolean("success", true)) {
            error(json.optString("message").ifBlank { "Unable to resolve IP metadata" })
        }
        val ip = json.optString("ip").ifBlank { "Unknown" }
        val country = json.optString("country").ifBlank { "Unknown" }
        val countryCode = json.optString("country_code").uppercase()
        val city = json.optString("city")
        val tzObj = json.optJSONObject("timezone")
        val ipTimezone = tzObj?.optString("id").orEmpty().ifBlank { "Unknown" }
        val connObj = json.optJSONObject("connection")
        val isp = connObj?.optString("isp").orEmpty().ifBlank { "Unknown ISP" }
        return buildInfo(ip, country, countryCode, city, ipTimezone, isp, proxy)
    }

    private fun fetchFromIpApi(proxy: ParsedProxy?): ConnectionInfo {
        val body = executeGet(
            "http://ip-api.com/json/?fields=status,message,country,countryCode,city,timezone,isp,query",
            proxy
        )
        val json = JSONObject(body)
        if (json.optString("status") != "success") {
            error(json.optString("message").ifBlank { "Unable to resolve IP metadata" })
        }
        val ip = json.optString("query").ifBlank { "Unknown" }
        val country = json.optString("country").ifBlank { "Unknown" }
        val countryCode = json.optString("countryCode").uppercase()
        val city = json.optString("city")
        val ipTimezone = json.optString("timezone").ifBlank { "Unknown" }
        val isp = json.optString("isp").ifBlank { "Unknown ISP" }
        return buildInfo(ip, country, countryCode, city, ipTimezone, isp, proxy)
    }

    private fun buildInfo(
        ip: String,
        country: String,
        countryCode: String,
        city: String,
        ipTimezone: String,
        isp: String,
        proxy: ParsedProxy?
    ): ConnectionInfo {
        val (header, label) = countryLanguage(countryCode)
        return ConnectionInfo(
            ip = ip,
            country = country,
            countryCode = countryCode,
            city = city,
            ipTimezone = ipTimezone,
            isp = isp,
            deviceTimezone = TimeZone.getDefault().id,
            suggestedAcceptLanguage = header,
            countryLanguageLabel = label,
            viaProxyLabel = proxy?.displayLabel.orEmpty()
        )
    }

    private fun executeGet(urlStr: String, proxy: ParsedProxy?): String {
        return synchronized(proxyAuthLock) {
            if (proxy != null && proxy.hasAuth) {
                Authenticator.setDefault(object : Authenticator() {
                    override fun getPasswordAuthentication(): PasswordAuthentication? {
                        return if (requestorType == RequestorType.PROXY ||
                            requestingHost.equals(proxy.host, ignoreCase = true)
                        ) {
                            PasswordAuthentication(proxy.username, proxy.password.toCharArray())
                        } else {
                            null
                        }
                    }
                })
            } else {
                Authenticator.setDefault(null)
            }

            try {
                val url = URL(urlStr)
                val conn = if (proxy != null) {
                    val javaProxyType = if (proxy.scheme.startsWith("socks")) {
                        Proxy.Type.SOCKS
                    } else {
                        Proxy.Type.HTTP
                    }
                    val javaProxy = Proxy(javaProxyType, InetSocketAddress(proxy.host, proxy.port))
                    url.openConnection(javaProxy) as HttpURLConnection
                } else {
                    url.openConnection() as HttpURLConnection
                }

                conn.apply {
                    requestMethod = "GET"
                    connectTimeout = 12_000
                    readTimeout = 12_000
                    useCaches = false
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Android) VelaBrowser/1.0")
                    if (proxy != null && proxy.hasAuth && !proxy.scheme.startsWith("socks")) {
                        val rawCreds = "${proxy.username}:${proxy.password}"
                        val encoded = Base64.encodeToString(
                            rawCreds.toByteArray(StandardCharsets.UTF_8),
                            Base64.NO_WRAP
                        )
                        setRequestProperty("Proxy-Authorization", "Basic $encoded")
                    }
                }

                try {
                    val code = conn.responseCode
                    if (code == 407) {
                        error("Proxy authentication required (HTTP 407) — check username/password")
                    }
                    val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                    val body = if (stream != null) {
                        BufferedReader(InputStreamReader(stream)).use { it.readText() }
                    } else ""
                    if (code !in 200..299) {
                        error("HTTP $code")
                    }
                    body
                } finally {
                    conn.disconnect()
                }
            } finally {
                Authenticator.setDefault(null)
            }
        }
    }

    /**
     * Returns strictly the primary language header & label for the connected IP's country
     * (no mismatched English fallback mixed into non-English countries).
     */
    fun countryLanguage(countryCode: String): Pair<String, String> = when (countryCode.uppercase()) {
        "US" -> "en-US,en;q=0.9" to "English (US)"
        "GB" -> "en-GB,en;q=0.9" to "English (UK)"
        "CA" -> "en-CA,en;q=0.9" to "English (Canada)"
        "AU" -> "en-AU,en;q=0.9" to "English (Australia)"
        "NZ" -> "en-NZ,en;q=0.9" to "English (New Zealand)"
        "IE" -> "en-IE,en;q=0.9" to "English (Ireland)"
        "SG" -> "en-SG,en;q=0.9" to "English (Singapore)"
        "ZA" -> "en-ZA,en;q=0.9" to "English (South Africa)"
        "PH" -> "en-PH,en;q=0.9" to "English (Philippines)"
        "NG" -> "en-NG,en;q=0.9" to "English (Nigeria)"
        "BD" -> "bn-BD,bn;q=0.9" to "Bengali (Bangladesh)"
        "IN" -> "hi-IN,hi;q=0.9" to "Hindi (India)"
        "PK" -> "ur-PK,ur;q=0.9" to "Urdu (Pakistan)"
        "NP" -> "ne-NP,ne;q=0.9" to "Nepali (Nepal)"
        "LK" -> "si-LK,si;q=0.9" to "Sinhala (Sri Lanka)"
        "DE" -> "de-DE,de;q=0.9" to "German (Germany)"
        "AT" -> "de-AT,de;q=0.9" to "German (Austria)"
        "CH" -> "de-CH,de;q=0.9" to "German (Switzerland)"
        "FR" -> "fr-FR,fr;q=0.9" to "French (France)"
        "BE" -> "fr-BE,fr;q=0.9" to "French (Belgium)"
        "ES" -> "es-ES,es;q=0.9" to "Spanish (Spain)"
        "MX" -> "es-MX,es;q=0.9" to "Spanish (Mexico)"
        "AR" -> "es-AR,es;q=0.9" to "Spanish (Argentina)"
        "CO" -> "es-CO,es;q=0.9" to "Spanish (Colombia)"
        "CL" -> "es-CL,es;q=0.9" to "Spanish (Chile)"
        "IT" -> "it-IT,it;q=0.9" to "Italian (Italy)"
        "PT" -> "pt-PT,pt;q=0.9" to "Portuguese (Portugal)"
        "BR" -> "pt-BR,pt;q=0.9" to "Portuguese (Brazil)"
        "NL" -> "nl-NL,nl;q=0.9" to "Dutch (Netherlands)"
        "PL" -> "pl-PL,pl;q=0.9" to "Polish (Poland)"
        "RU" -> "ru-RU,ru;q=0.9" to "Russian (Russia)"
        "UA" -> "uk-UA,uk;q=0.9" to "Ukrainian (Ukraine)"
        "TR" -> "tr-TR,tr;q=0.9" to "Turkish (Turkey)"
        "GR" -> "el-GR,el;q=0.9" to "Greek (Greece)"
        "RO" -> "ro-RO,ro;q=0.9" to "Romanian (Romania)"
        "CZ" -> "cs-CZ,cs;q=0.9" to "Czech (Czechia)"
        "HU" -> "hu-HU,hu;q=0.9" to "Hungarian (Hungary)"
        "SE" -> "sv-SE,sv;q=0.9" to "Swedish (Sweden)"
        "NO" -> "nb-NO,nb;q=0.9" to "Norwegian (Norway)"
        "DK" -> "da-DK,da;q=0.9" to "Danish (Denmark)"
        "FI" -> "fi-FI,fi;q=0.9" to "Finnish (Finland)"
        "JP" -> "ja-JP,ja;q=0.9" to "Japanese (Japan)"
        "KR" -> "ko-KR,ko;q=0.9" to "Korean (South Korea)"
        "CN" -> "zh-CN,zh;q=0.9" to "Chinese (China)"
        "TW" -> "zh-TW,zh;q=0.9" to "Chinese (Taiwan)"
        "HK" -> "zh-HK,zh;q=0.9" to "Chinese (Hong Kong)"
        "ID" -> "id-ID,id;q=0.9" to "Indonesian (Indonesia)"
        "MY" -> "ms-MY,ms;q=0.9" to "Malay (Malaysia)"
        "TH" -> "th-TH,th;q=0.9" to "Thai (Thailand)"
        "VN" -> "vi-VN,vi;q=0.9" to "Vietnamese (Vietnam)"
        "SA" -> "ar-SA,ar;q=0.9" to "Arabic (Saudi Arabia)"
        "AE" -> "ar-AE,ar;q=0.9" to "Arabic (UAE)"
        "EG" -> "ar-EG,ar;q=0.9" to "Arabic (Egypt)"
        "QA" -> "ar-QA,ar;q=0.9" to "Arabic (Qatar)"
        "KW" -> "ar-KW,ar;q=0.9" to "Arabic (Kuwait)"
        "IL" -> "he-IL,he;q=0.9" to "Hebrew (Israel)"
        "IR" -> "fa-IR,fa;q=0.9" to "Persian (Iran)"
        else -> {
            val cc = countryCode.uppercase().take(2)
            if (cc.length == 2) "en-$cc,en;q=0.9" to "English ($cc)"
            else "en-US,en;q=0.9" to "English (US)"
        }
    }
}
