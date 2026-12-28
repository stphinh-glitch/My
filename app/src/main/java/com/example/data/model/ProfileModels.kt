package com.example.data.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.VelaAmber
import com.example.ui.theme.VelaCyan
import com.example.ui.theme.VelaEmerald
import com.example.ui.theme.VelaRose
import com.example.ui.theme.VelaTeal
import com.example.ui.theme.VelaViolet

enum class UserAgentPreset(
    val id: String,
    val label: String,
    val shortLabel: String,
    val userAgent: String
) {
    ANDROID_DEFAULT(
        id = "android_default",
        label = "Android Mobile (Default)",
        shortLabel = "Mobile",
        userAgent = ""
    ),
    DESKTOP_CHROME(
        id = "desktop_chrome",
        label = "Desktop Chrome (Linux)",
        shortLabel = "Desktop Chrome",
        userAgent = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    ),
    DESKTOP_FIREFOX(
        id = "desktop_firefox",
        label = "Desktop Firefox (Linux)",
        shortLabel = "Desktop Firefox",
        userAgent = "Mozilla/5.0 (X11; Linux x86_64; rv:133.0) Gecko/20100101 Firefox/133.0"
    ),
    MINIMAL_PRIVACY(
        id = "minimal_privacy",
        label = "Minimal Mobile",
        shortLabel = "Minimal",
        userAgent = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Mobile Safari/537.36"
    ),
    CUSTOM(
        id = "custom",
        label = "Custom User-Agent",
        shortLabel = "Custom",
        userAgent = ""
    );

    companion object {
        fun fromId(id: String): UserAgentPreset =
            entries.firstOrNull { it.id == id } ?: ANDROID_DEFAULT
    }
}

enum class ProfileAccent(val hex: Long, val label: String) {
    TEAL(0xFF2DD4BF, "Teal"),
    CYAN(0xFF38BDF8, "Cyan"),
    EMERALD(0xFF34D399, "Emerald"),
    AMBER(0xFFF59E0B, "Amber"),
    VIOLET(0xFFA78BFA, "Violet"),
    ROSE(0xFFFB7185, "Rose");

    val color: Color
        get() = when (this) {
            TEAL -> VelaTeal
            CYAN -> VelaCyan
            EMERALD -> VelaEmerald
            AMBER -> VelaAmber
            VIOLET -> VelaViolet
            ROSE -> VelaRose
        }

    companion object {
        fun fromHex(hex: Long): ProfileAccent =
            entries.firstOrNull { it.hex == hex } ?: TEAL
    }
}

@Immutable
data class BrowserTab(
    val id: String,
    val profileId: Long,
    val url: String = "",
    val title: String = "New Tab",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecure: Boolean = true,
    val blockedCount: Int = 0
)

@Immutable
data class BlockedRequestEntry(
    val id: Long,
    val host: String,
    val category: String,
    val pageUrl: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Immutable
data class ExposureDiagnosticItem(
    val label: String,
    val value: String,
    val status: DiagnosticStatus,
    val detail: String,
    val copyable: Boolean = false
)

enum class DiagnosticStatus {
    PROTECTED,
    STANDARD,
    CAUTION
}

enum class AppDestination {
    BROWSER,
    PROFILES,
    SHIELD,
    PROFILE
}
