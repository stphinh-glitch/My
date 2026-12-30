package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.data.local.AccountStatus
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import java.security.SecureRandom
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudAccountRepository(context: Context) {
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id)
    )
    private val accountsCol = db.collection("accounts")
    private val keysCol = db.collection("access_keys")
    private val deviceLocksCol = db.collection("device_locks")
    private val emergencyNoticeDoc = db.collection("app_config").document("emergency_notice")

    private fun requireUserId(): String =
        Firebase.auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google")

    fun isCurrentUserAdmin(): Boolean {
        val user = Firebase.auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(ADMIN_EMAIL, ignoreCase = true)
    }

    fun observeMyAccount(uid: String): Flow<CloudAccount?> =
        accountsCol.document(uid)
            .snapshots()
            .map { snap ->
                snap.toObject(CloudAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeAllAccountsForAdmin(): Flow<List<CloudAccount>> =
        accountsCol
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { querySnap ->
                querySnap.documents.mapNotNull { doc ->
                    doc.toObject(CloudAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }

    fun observeAccessKeysForAdmin(): Flow<List<AccessKeyRecord>> =
        keysCol
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { querySnap ->
                querySnap.documents.mapNotNull { doc ->
                    doc.toObject(AccessKeyRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }

    fun observeEmergencyNotice(): Flow<EmergencyNotice?> =
        emergencyNoticeDoc
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(EmergencyNotice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    suspend fun adminPublishEmergencyNotice(
        active: Boolean,
        blocking: Boolean,
        title: String,
        message: String,
        actionLabel: String,
        actionUrl: String,
        minVersionCode: Long = 0L,
        latestVersionName: String = ""
    ): Result<Unit> {
        val user = Firebase.auth.currentUser
            ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!isCurrentUserAdmin()) {
            return Result.failure(IllegalStateException("Admin permission required"))
        }
        val cleanUrl = actionUrl.trim()
        if (cleanUrl.isNotEmpty() && !cleanUrl.startsWith("https://") && !cleanUrl.startsWith("http://")) {
            return Result.failure(IllegalArgumentException("Action URL must start with https:// or http://"))
        }
        return try {
            val payload = mapOf(
                "active" to active,
                "blocking" to blocking,
                "title" to title.trim().take(100),
                "message" to message.trim().take(500),
                "actionLabel" to actionLabel.trim().take(40),
                "actionUrl" to cleanUrl.take(300),
                "minVersionCode" to minVersionCode.coerceIn(0L, 1_000_000L),
                "latestVersionName" to latestVersionName.trim().take(40),
                "updatedByEmail" to user.email.orEmpty(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            emergencyNoticeDoc.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, "app_config/emergency_notice"))
        }
    }

    suspend fun adminClearEmergencyNotice(): Result<Unit> {
        requireUserId()
        return adminPublishEmergencyNotice(
            active = false,
            blocking = false,
            title = "",
            message = "",
            actionLabel = "",
            actionUrl = "",
            minVersionCode = 0L,
            latestVersionName = ""
        )
    }

    suspend fun ensureAccountAndCheckDevice(deviceId: String): Result<CloudAccount> {
        val user = Firebase.auth.currentUser
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        val email = user.email.orEmpty()
        val displayName = user.displayName.orEmpty().ifBlank { email.substringBefore("@") }
        val isAdmin = isCurrentUserAdmin()
        val docRef = accountsCol.document(uid)

        return try {
            // Hard one-device = one-account lock (Admin device is exempt)
            if (!isAdmin && deviceId.isNotBlank()) {
                val lockRef = deviceLocksCol.document(deviceId)
                val lockSnap = lockRef.get().await()
                if (lockSnap.exists()) {
                    val lockedUid = lockSnap.getString("boundUid").orEmpty()
                    val lockedEmail = lockSnap.getString("boundEmail").orEmpty()
                    if (lockedUid.isNotBlank() && lockedUid != uid) {
                        val maskedEmail = lockedEmail.ifBlank { "another account" }
                        return Result.failure(
                            DeviceLockedException(
                                "This device is permanently locked to $maskedEmail. Visit velabrowser.site.je"
                            )
                        )
                    }
                } else {
                    val lockPayload = mapOf(
                        "deviceId" to deviceId,
                        "boundUid" to uid,
                        "boundEmail" to email,
                        "lockedAt" to FieldValue.serverTimestamp()
                    )
                    lockRef.set(lockPayload).await()
                }
            }

            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "email" to email,
                    "displayName" to displayName,
                    "status" to if (isAdmin) AccountStatus.APPROVED else AccountStatus.PENDING,
                    "boundDeviceId" to deviceId,
                    "suspensionReason" to "",
                    "redeemedKeyCode" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "lastLoginAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                val created = docRef.get().await()
                val account = created.toObject(CloudAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: CloudAccount(
                        id = uid,
                        userId = uid,
                        email = email,
                        displayName = displayName,
                        status = if (isAdmin) AccountStatus.APPROVED else AccountStatus.PENDING,
                        boundDeviceId = deviceId
                    )
                Result.success(account)
            } else {
                val existing = snap.toObject(CloudAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: return Result.failure(IllegalStateException("Invalid account document"))

                // Check if a timed status (Approve / Suspend / Decline) has expired
                if (!isAdmin && existing.isStatusExpired()) {
                    when (existing.status) {
                        AccountStatus.APPROVED -> {
                            val expiredReason = "Approval period expired. Visit velabrowser.site.je"
                            val applied = try {
                                docRef.update(
                                    mapOf(
                                        "status" to AccountStatus.SUSPENDED,
                                        "suspensionReason" to expiredReason,
                                        "statusExpiresAt" to FieldValue.delete(),
                                        "lastLoginAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                                true
                            } catch (fe: FirebaseFirestoreException) {
                                // Server time may be slightly behind device clock; keep waiting safely
                                if (fe.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) false
                                else throw fe
                            }
                            if (applied) {
                                return Result.success(
                                    existing.copy(
                                        status = AccountStatus.SUSPENDED,
                                        suspensionReason = expiredReason,
                                        statusExpiresAt = null
                                    )
                                )
                            }
                        }

                        AccountStatus.SUSPENDED, AccountStatus.DECLINED -> {
                            val applied = try {
                                docRef.update(
                                    mapOf(
                                        "status" to AccountStatus.PENDING,
                                        "suspensionReason" to "",
                                        "statusExpiresAt" to FieldValue.delete(),
                                        "lastLoginAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                                true
                            } catch (fe: FirebaseFirestoreException) {
                                if (fe.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) false
                                else throw fe
                            }
                            if (applied) {
                                return Result.success(
                                    existing.copy(
                                        status = AccountStatus.PENDING,
                                        suspensionReason = "",
                                        statusExpiresAt = null
                                    )
                                )
                            }
                        }
                    }
                }

                // Enforce single-device binding for non-admin approved accounts
                if (!isAdmin &&
                    existing.status == AccountStatus.APPROVED &&
                    existing.boundDeviceId.isNotBlank() &&
                    existing.boundDeviceId != deviceId
                ) {
                    val reason = "Multiple device login detected ($deviceId vs ${existing.boundDeviceId})"
                    docRef.update(
                        mapOf(
                            "status" to AccountStatus.SUSPENDED,
                            "suspensionReason" to reason,
                            "lastLoginAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    return Result.success(
                        existing.copy(status = AccountStatus.SUSPENDED, suspensionReason = reason)
                    )
                }

                val updates = mutableMapOf<String, Any>(
                    "displayName" to displayName,
                    "lastLoginAt" to FieldValue.serverTimestamp()
                )
                if (existing.boundDeviceId.isBlank()) {
                    updates["boundDeviceId"] = deviceId
                }
                docRef.update(updates).await()
                Result.success(
                    existing.copy(
                        displayName = displayName,
                        boundDeviceId = existing.boundDeviceId.ifBlank { deviceId }
                    )
                )
            }
        } catch (e: DeviceLockedException) {
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, "accounts/$uid"))
        }
    }

    suspend fun adminUpdateAccount(
        targetUid: String,
        newStatus: String,
        reason: String,
        resetDevice: Boolean,
        expiresAtMillis: Long? = null
    ): Result<Unit> {
        requireUserId()
        return try {
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus,
                "suspensionReason" to reason,
                "lastLoginAt" to FieldValue.serverTimestamp()
            )
            if (resetDevice) {
                val oldSnap = accountsCol.document(targetUid).get().await()
                val oldDeviceId = oldSnap.getString("boundDeviceId").orEmpty()
                if (oldDeviceId.isNotBlank()) {
                    runCatching { deviceLocksCol.document(oldDeviceId).delete().await() }
                }
                updates["boundDeviceId"] = ""
            }
            if (expiresAtMillis != null && expiresAtMillis > 0L) {
                updates["statusExpiresAt"] = Timestamp(Date(expiresAtMillis))
            } else {
                updates["statusExpiresAt"] = FieldValue.delete()
            }
            accountsCol.document(targetUid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "accounts/$targetUid"))
        }
    }

    suspend fun adminDeleteAccount(targetUid: String): Result<Unit> {
        requireUserId()
        return try {
            val oldSnap = accountsCol.document(targetUid).get().await()
            val oldDeviceId = oldSnap.getString("boundDeviceId").orEmpty()
            accountsCol.document(targetUid).delete().await()
            if (oldDeviceId.isNotBlank()) {
                val lockSnap = runCatching { deviceLocksCol.document(oldDeviceId).get().await() }.getOrNull()
                if (lockSnap != null && lockSnap.exists() && lockSnap.getString("boundUid") == targetUid) {
                    runCatching { deviceLocksCol.document(oldDeviceId).delete().await() }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, "accounts/$targetUid"))
        }
    }

    suspend fun generateAccessKeysBatch(count: Int): Result<Int> {
        requireUserId()
        val targetCount = count.coerceIn(1, 100)
        val rng = SecureRandom()
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        fun randomChunk(): String = buildString {
            repeat(4) { append(alphabet[rng.nextInt(alphabet.length)]) }
        }
        val codes = linkedSetOf<String>()
        while (codes.size < targetCount) {
            codes.add("VELA-${randomChunk()}-${randomChunk()}-${randomChunk()}")
        }
        return try {
            val batch = db.batch()
            codes.forEach { code ->
                val data = mapOf(
                    "code" to code,
                    "used" to false,
                    "redeemedByUid" to "",
                    "redeemedByEmail" to "",
                    "boundDeviceId" to "",
                    "createdAt" to FieldValue.serverTimestamp()
                )
                batch.set(keysCol.document(code), data)
            }
            batch.commit().await()
            Result.success(codes.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, "access_keys"))
        }
    }

    suspend fun deleteAccessKey(code: String): Result<Unit> {
        requireUserId()
        return try {
            keysCol.document(code).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, "access_keys/$code"))
        }
    }

    suspend fun redeemAccessKey(rawCode: String, deviceId: String): Result<Unit> {
        val user = Firebase.auth.currentUser
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val code = rawCode.trim().uppercase()
        if (code.length < 8) {
            return Result.failure(IllegalArgumentException("Enter a valid access key."))
        }
        return try {
            val keyRef = keysCol.document(code)
            val acctRef = accountsCol.document(user.uid)
            val keySnap: DocumentSnapshot = keyRef.get().await()
            if (!keySnap.exists()) {
                return Result.failure(IllegalArgumentException("Access key not found."))
            }
            val alreadyUsed = keySnap.getBoolean("used") ?: true
            if (alreadyUsed) {
                return Result.failure(IllegalStateException("This access key has already been used."))
            }
            val acctSnap: DocumentSnapshot = acctRef.get().await()
            if (!acctSnap.exists()) {
                return Result.failure(IllegalStateException("Account record not found."))
            }
            val currentStatus = acctSnap.getString("status").orEmpty()
            if (currentStatus != AccountStatus.PENDING) {
                return Result.failure(IllegalStateException("Only PENDING accounts can redeem a key."))
            }

            val batch = db.batch()
            batch.update(
                keyRef,
                mapOf(
                    "used" to true,
                    "redeemedByUid" to user.uid,
                    "redeemedByEmail" to user.email.orEmpty(),
                    "boundDeviceId" to deviceId,
                    "redeemedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                acctRef,
                mapOf(
                    "status" to AccountStatus.APPROVED,
                    "redeemedKeyCode" to code,
                    "boundDeviceId" to deviceId,
                    "lastLoginAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, "access_keys/$code"))
        }
    }
}
