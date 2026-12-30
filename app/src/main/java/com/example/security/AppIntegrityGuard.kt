package com.example.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.security.MessageDigest

sealed interface IntegrityStatus {
    data object Verified : IntegrityStatus
    data class Compromised(val title: String, val reason: String) : IntegrityStatus
}

object AppIntegrityGuard {
    // Official signing certificate SHA-1 registered for com.aistudio.velabrowser.kqxmtz
    private const val EXPECTED_SIGNING_CERT_SHA1 = "7f8a56455e265d29d96fb9de3dbf00d7c43387d9"

    /**
     * Checks whether THIS app instance has been modified, re-signed, cloned,
     * or actively hooked at runtime. Merely having other apps (such as editors,
     * managers, patchers, or cloners) installed on the device does NOT block usage.
     */
    fun evaluate(context: Context): IntegrityStatus {
        // Skip hardware/cert enforcement inside JVM Robolectric unit tests
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            return IntegrityStatus.Verified
        }

        if (!verifyApkSignature(context)) {
            return IntegrityStatus.Compromised(
                title = "App Tampered",
                reason = "This copy of Vela Browser has been modified or re-signed. Please install the official version from velabrowser.site.je."
            )
        }

        if (isRunningInClonedSpace(context)) {
            return IntegrityStatus.Compromised(
                title = "Cloned App Blocked",
                reason = "Vela Browser cannot run inside an app cloner or virtual space. Install the official app directly on your device."
            )
        }

        if (isRuntimeHookDetected()) {
            return IntegrityStatus.Compromised(
                title = "Runtime Integrity Failed",
                reason = "An active patching or hooking framework was detected inside Vela Browser. Please launch the unmodified official app."
            )
        }

        return IntegrityStatus.Verified
    }

    private fun isRunningInClonedSpace(context: Context): Boolean {
        return runCatching {
            val path = context.filesDir.absolutePath.lowercase()
            val expectedSuffix = "/${context.packageName.lowercase()}/files"
            if (!path.endsWith(expectedSuffix)) return@runCatching true
            val suspiciousMarkers = listOf("parallel", "dualspace", "virtual", "cloner", "dkplugin", "lbe", "va_data")
            suspiciousMarkers.any { path.contains(it) }
        }.getOrDefault(false)
    }

    private fun verifyApkSignature(context: Context): Boolean {
        return runCatching {
            val pm = context.packageManager
            val certBytesList: List<ByteArray> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                val signingInfo = info.signingInfo ?: return false
                val sigs = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
                sigs?.map { it.toByteArray() }.orEmpty()
            } else {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                info.signatures?.map { it.toByteArray() }.orEmpty()
            }
            if (certBytesList.isEmpty()) return false
            val sha1List = certBytesList.map { bytes ->
                MessageDigest.getInstance("SHA-1")
                    .digest(bytes)
                    .joinToString("") { "%02x".format(it) }
            }
            sha1List.any { it.equals(EXPECTED_SIGNING_CERT_SHA1, ignoreCase = true) }
        }.getOrDefault(false)
    }

    private fun isRuntimeHookDetected(): Boolean {
        val hasXposed = runCatching {
            Class.forName("de.robv.android.xposed.XposedBridge")
            true
        }.getOrDefault(false)
        if (hasXposed) return true

        val hasHookMap = runCatching {
            val mapsFile = File("/proc/self/maps")
            if (!mapsFile.canRead()) return@runCatching false
            mapsFile.useLines { lines ->
                lines.any { line ->
                    line.contains("frida-agent", ignoreCase = true) ||
                        line.contains("frida-gadget", ignoreCase = true) ||
                        line.contains("XposedBridge.jar", ignoreCase = true) ||
                        line.contains("lsposed", ignoreCase = true) ||
                        line.contains("libsubstrate", ignoreCase = true)
                }
            }
        }.getOrDefault(false)
        return hasHookMap
    }
}
