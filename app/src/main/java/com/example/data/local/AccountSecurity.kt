package com.example.data.local

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID

object AccountSecurity {
    private const val PREFS_NAME = "vela_account_session"
    private const val KEY_DEVICE_ID = "stable_device_id"
    private const val KEY_SIGNED_IN_ACCOUNT_ID = "signed_in_account_id"

    @SuppressLint("HardwareIds")
    fun getDeviceId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty()

        if (androidId.isNotBlank() && androidId != "9774d56d682e549c") {
            val deviceId = "dev-${androidId.take(12).lowercase()}"
            prefs.edit().putString(KEY_DEVICE_ID, deviceId).apply()
            return deviceId
        }

        val cached = prefs.getString(KEY_DEVICE_ID, null)
        if (!cached.isNullOrBlank()) return cached

        val fallback = "dev-${UUID.randomUUID().toString().replace("-", "").take(12).lowercase()}"
        prefs.edit().putString(KEY_DEVICE_ID, fallback).apply()
        return fallback
    }

    fun getSavedAccountId(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_SIGNED_IN_ACCOUNT_ID, -1L)
    }

    fun saveSignedInAccountId(context: Context, accountId: Long) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putLong(KEY_SIGNED_IN_ACCOUNT_ID, accountId).apply()
    }

    fun clearSignedInAccountId(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_SIGNED_IN_ACCOUNT_ID).apply()
    }

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.toHex()
    }

    fun hashPassword(password: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$salt:$password".toByteArray(StandardCharsets.UTF_8))
        return digest.toHex()
    }

    fun verifyPassword(password: String, salt: String, expectedHex: String): Boolean {
        val computed = MessageDigest.getInstance("SHA-256")
            .digest("$salt:$password".toByteArray(StandardCharsets.UTF_8))
        val expected = hexToBytes(expectedHex) ?: return false
        return MessageDigest.isEqual(computed, expected)
    }

    private fun ByteArray.toHex(): String =
        joinToString("") { "%02x".format(it) }

    private fun hexToBytes(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        return runCatching {
            ByteArray(hex.length / 2) { idx ->
                val hi = Character.digit(hex[idx * 2], 16)
                val lo = Character.digit(hex[idx * 2 + 1], 16)
                require(hi >= 0 && lo >= 0)
                ((hi shl 4) + lo).toByte()
            }
        }.getOrNull()
    }
}
