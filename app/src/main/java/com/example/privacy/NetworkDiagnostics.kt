package com.example.privacy

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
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
    val suggestedAcceptLanguage: String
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
    suspend fun fetchConnectionInfo(): Result<ConnectionInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL("https://ipwho.is/")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/json")
            }
            try {
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = BufferedReader(InputStreamReader(stream)).use { it.readText() }
                if (code !in 200..299) {
                    error("Connection lookup failed (HTTP $code)")
                }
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
                val deviceTimezone = TimeZone.getDefault().id
                ConnectionInfo(
                    ip = ip,
                    country = country,
                    countryCode = countryCode,
                    city = city,
                    ipTimezone = ipTimezone,
                    isp = isp,
                    deviceTimezone = deviceTimezone,
                    suggestedAcceptLanguage = suggestAcceptLanguage(countryCode)
                )
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun suggestAcceptLanguage(countryCode: String): String = when (countryCode) {
        "US" -> "en-US,en;q=0.9"
        "GB" -> "en-GB,en;q=0.9"
        "CA" -> "en-CA,en;q=0.9,fr-CA;q=0.8"
        "AU" -> "en-AU,en;q=0.9"
        "BD" -> "bn-BD,bn;q=0.9,en;q=0.8"
        "IN" -> "en-IN,en;q=0.9,hi;q=0.8"
        "DE" -> "de-DE,de;q=0.9,en;q=0.8"
        "FR" -> "fr-FR,fr;q=0.9,en;q=0.8"
        "ES" -> "es-ES,es;q=0.9,en;q=0.8"
        "IT" -> "it-IT,it;q=0.9,en;q=0.8"
        "JP" -> "ja-JP,ja;q=0.9,en;q=0.8"
        "KR" -> "ko-KR,ko;q=0.9,en;q=0.8"
        "SG" -> "en-SG,en;q=0.9"
        "NL" -> "nl-NL,nl;q=0.9,en;q=0.8"
        "BR" -> "pt-BR,pt;q=0.9,en;q=0.8"
        else -> "en-US,en;q=0.9"
    }
}
