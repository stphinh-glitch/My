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

    private val KNOWN_PATCHER_PACKAGES = listOf(
        // Patching / Cracking tools
        "com.chelpus.lackypatch",
        "com.chelpus.luckypatcher",
        "com.dimonvideo.luckypatcher",
        "com.forpda.lp",
        "com.android.vending.billing.InAppBillingService.COIN",
        "com.android.vending.billing.InAppBillingService.LUCK",
        "com.android.vending.billing.InAppBillingService.CLON",
        "ru.aaaaaxax.installer",
        "cc.madkite.freedom",
        "org.sbtools.gamehack",
        "com.zune.gamekiller",
        "catch_.me_.if_.you_.can_",
        // APK modification / manager / editor tools
        "com.vanced.manager",
        "app.revanced.manager.flutter",
        "bin.mt.plus",
        "bin.mt.plus.canary",
        "com.gmail.heagoo.apkeditor",
        "com.gmail.heagoo.apkeditor.pro",
        "ru.maximoff.apktool",
        "com.player.npmanager",
        // App cloners used to bypass single-device lock
        "com.applisto.appcloner",
        "com.lbe.parallel.intl",
        "com.ludashi.dualspace",
        "com.excelliance.dualaid"
    )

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

        val detectedPatcher = findInstalledPatcher(context)
        if (detectedPatcher != null) {
            return IntegrityStatus.Compromised(
                title = "Security Alert",
                reason = "A restricted patching, editing, or cloning tool was detected on this device. Remove it to continue using Vela Browser."
            )
        }

        if (isRuntimeHookDetected()) {
            return IntegrityStatus.Compromised(
                title = "Runtime Integrity Failed",
                reason = "An unauthorized hooking framework was detected. Vela Browser cannot run in a tampered environment."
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

    private fun findInstalledPatcher(context: Context): String? {
        val pm = context.packageManager
        for (pkg in KNOWN_PATCHER_PACKAGES) {
            val installed = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            }.getOrDefault(false)
            if (installed) return pkg
        }
        return null
    }

    private fun isRuntimeHookDetected(): Boolean {
        val hasXposed = runCatching {
            Class.forName("de.robv.android.xposed.XposedBridge")
            true
        }.getOrDefault(false)
        if (hasXposed) return true

        val hasFridaMap = runCatching {
            val mapsFile = File("/proc/self/maps")
            if (!mapsFile.canRead()) return@runCatching false
            mapsFile.useLines { lines ->
                lines.any { line ->
                    line.contains("frida-agent", ignoreCase = true) ||
                        line.contains("frida-gadget", ignoreCase = true) ||
                        line.contains("XposedBridge.jar", ignoreCase = true)
                }
            }
        }.getOrDefault(false)
        return hasFridaMap
    }
}
