package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "browser_profiles")
data class BrowserProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val notes: String = "",
    val accentHex: Long = 0xFF2DD4BF,
    val userAgentPresetId: String = "android_default",
    val customUserAgent: String = "",
    val acceptLanguage: String = "",
    val homepageUrl: String = "https://duckduckgo.com",
    val blockTrackers: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val sendDoNotTrack: Boolean = true,
    val sendGpc: Boolean = true,
    val httpsOnly: Boolean = true,
    val javaScriptEnabled: Boolean = true,
    val blockPopups: Boolean = true,
    val denyDevicePermissions: Boolean = true,
    val safeBrowsingEnabled: Boolean = true,
    val ephemeralSession: Boolean = false,
    val proxyServer: String = "",
    val ipBasedTimezone: Boolean = false,
    val resolvedTimezone: String = "",
    val resolvedIp: String = "",
    val totalTrackersBlocked: Int = 0,
    val lastUsedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
) {
    val activeShieldCount: Int
        get() = listOf(
            blockTrackers,
            blockThirdPartyCookies,
            sendDoNotTrack,
            sendGpc,
            httpsOnly,
            blockPopups,
            denyDevicePermissions,
            safeBrowsingEnabled
        ).count { it }
}

@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = BrowserProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val title: String,
    val url: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "history_entries",
    foreignKeys = [
        ForeignKey(
            entity = BrowserProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class HistoryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "profile_cookies",
    primaryKeys = ["profileId", "origin"],
    foreignKeys = [
        ForeignKey(
            entity = BrowserProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class ProfileCookieEntity(
    val profileId: Long,
    val origin: String,
    val cookieHeader: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "user_accounts",
    indices = [Index(value = ["email"], unique = true)]
)
data class UserAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val email: String,
    val passwordHash: String,
    val passwordSalt: String,
    val status: String = AccountStatus.PENDING,
    val isAdmin: Boolean = false,
    val boundDeviceId: String = "",
    val suspensionReason: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val lastLoginAt: Long = 0L
)

object AccountStatus {
    const val PENDING = "PENDING"
    const val APPROVED = "APPROVED"
    const val DECLINED = "DECLINED"
    const val SUSPENDED = "SUSPENDED"
}
