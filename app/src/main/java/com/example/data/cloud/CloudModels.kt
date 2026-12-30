package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

import java.text.DateFormat
import java.util.Date

const val ADMIN_EMAIL = "czsk23@gmail.com"

@Keep
@IgnoreExtraProperties
data class CloudAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val status: String = "PENDING",
    val boundDeviceId: String = "",
    val suspensionReason: String = "",
    val redeemedKeyCode: String = "",
    val statusExpiresAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val lastLoginAt: Timestamp? = null
) {
    fun expiryMillis(): Long? = statusExpiresAt?.toDate()?.time

    fun isStatusExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
        val exp = expiryMillis() ?: return false
        return exp <= nowMs
    }

    fun remainingExpiryMillis(nowMs: Long = System.currentTimeMillis()): Long? {
        val exp = expiryMillis() ?: return null
        return (exp - nowMs).coerceAtLeast(0L)
    }
}

enum class ExpiryDurationPreset(val label: String, val durationMillis: Long?) {
    PERMANENT("Permanent", null),
    ONE_HOUR("1 Hour", 3_600_000L),
    SIX_HOURS("6 Hours", 6 * 3_600_000L),
    ONE_DAY("24 Hours", 24 * 3_600_000L),
    THREE_DAYS("3 Days", 3 * 24 * 3_600_000L),
    SEVEN_DAYS("7 Days", 7 * 24 * 3_600_000L),
    THIRTY_DAYS("30 Days", 30L * 24 * 3_600_000L),
    CUSTOM("Custom", -1L)
}

object StatusExpiryFormatter {
    fun formatDateTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "Permanent"
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(date)
    }

    fun formatDateTime(millis: Long?): String {
        if (millis == null || millis <= 0L) return "Permanent"
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))
    }

    fun formatRemaining(remainingMs: Long): String {
        if (remainingMs <= 0L) return "Expired"
        val totalSeconds = remainingMs / 1000L
        val days = totalSeconds / 86_400L
        val hours = (totalSeconds % 86_400L) / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            days > 0 -> "${days}d ${hours}h left"
            hours > 0 -> "${hours}h ${minutes}m left"
            minutes > 0 -> "${minutes}m ${seconds}s left"
            else -> "${seconds}s left"
        }
    }
}

@Keep
@IgnoreExtraProperties
data class AccessKeyRecord(
    @DocumentId val id: String = "",
    val code: String = "",
    val used: Boolean = false,
    val redeemedByUid: String = "",
    val redeemedByEmail: String = "",
    val boundDeviceId: String = "",
    val createdAt: Timestamp? = null,
    val redeemedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DeviceLockRecord(
    @DocumentId val id: String = "",
    val deviceId: String = "",
    val boundUid: String = "",
    val boundEmail: String = "",
    val lockedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EmergencyNotice(
    val active: Boolean = false,
    val blocking: Boolean = false,
    val title: String = "",
    val message: String = "",
    val actionLabel: String = "",
    val actionUrl: String = "",
    val minVersionCode: Long = 0L,
    val latestVersionName: String = "",
    val updatedByEmail: String = "",
    val updatedAt: Timestamp? = null
)

sealed interface CloudAccountState {
    data object Loading : CloudAccountState
    data class Ready(val account: CloudAccount, val isAdmin: Boolean) : CloudAccountState
    data class Error(val message: String) : CloudAccountState
}

class DeviceLockedException(message: String) : IllegalStateException(message)
