package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cloud.AccessKeyRecord
import com.example.data.cloud.CloudAccount
import com.example.data.cloud.CloudAccountRepository
import com.example.data.cloud.CloudAccountState
import com.example.data.cloud.DeviceLockedException
import com.example.data.cloud.EmergencyNotice
import com.example.data.cloud.StatusExpiryFormatter
import com.example.data.local.AccountSecurity
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CloudAccountViewModel(
    private val uid: String,
    private val deviceId: String,
    private val repository: CloudAccountRepository
) : ViewModel() {

    val isAdmin: Boolean = repository.isCurrentUserAdmin()

    private val _isBootstrapping = MutableStateFlow(true)
    val isBootstrapping: StateFlow<Boolean> = _isBootstrapping.asStateFlow()

    private val _bootstrapError = MutableStateFlow<String?>(null)
    val bootstrapError: StateFlow<String?> = _bootstrapError.asStateFlow()

    private val _isWorking = MutableStateFlow(false)
    val isWorking: StateFlow<Boolean> = _isWorking.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _deviceLockedMessage = MutableStateFlow<String?>(null)
    val deviceLockedMessage: StateFlow<String?> = _deviceLockedMessage.asStateFlow()

    val emergencyNotice: StateFlow<EmergencyNotice?> = repository.observeEmergencyNotice()
        .catch { err ->
            if (err is CancellationException) throw err
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val myAccountState: StateFlow<CloudAccountState> = repository.observeMyAccount(uid)
        .map<CloudAccount?, CloudAccountState> { acct ->
            if (acct == null) CloudAccountState.Loading
            else CloudAccountState.Ready(acct, isAdmin)
        }
        .catch { err ->
            val root = generateSequence(err) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
                ?: if (err is CancellationException) throw err else err
            emit(CloudAccountState.Error(root.message ?: "Failed to load cloud account"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = CloudAccountState.Loading
        )

    val allAccounts: StateFlow<List<CloudAccount>> = if (isAdmin) {
        repository.observeAllAccountsForAdmin()
            .catch { err ->
                val root = generateSequence(err) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                    ?: if (err is CancellationException) throw err else err
                _actionError.value = root.message ?: "Failed to load user list"
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    } else {
        flowOf(emptyList<CloudAccount>())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    }

    val accessKeys: StateFlow<List<AccessKeyRecord>> = if (isAdmin) {
        repository.observeAccessKeysForAdmin()
            .catch { err ->
                val root = generateSequence(err) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                    ?: if (err is CancellationException) throw err else err
                _actionError.value = root.message ?: "Failed to load access keys"
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    } else {
        flowOf(emptyList<AccessKeyRecord>())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    }

    init {
        syncAccountAndDevice()
    }

    fun clearNotices() {
        _actionMessage.value = null
        _actionError.value = null
    }

    fun syncAccountAndDevice() {
        viewModelScope.launch {
            _isBootstrapping.value = true
            _bootstrapError.value = null
            _deviceLockedMessage.value = null
            repository.ensureAccountAndCheckDevice(deviceId)
                .onFailure { err ->
                    if (err is DeviceLockedException) {
                        _deviceLockedMessage.value = err.message
                    }
                    _bootstrapError.value = err.message ?: "Failed to verify device lock"
                }
            _isBootstrapping.value = false
        }
    }

    fun redeemAccessKey(rawCode: String) {
        if (_isWorking.value) return
        viewModelScope.launch {
            _isWorking.value = true
            _actionError.value = null
            _actionMessage.value = null
            repository.redeemAccessKey(rawCode, deviceId)
                .onSuccess {
                    _actionMessage.value = "Key redeemed! Your account is now approved on this device."
                }
                .onFailure { err ->
                    _actionError.value = err.message ?: "Could not redeem access key"
                }
            _isWorking.value = false
        }
    }

    fun adminSetStatus(
        targetUid: String,
        newStatus: String,
        reason: String,
        resetDevice: Boolean,
        expiresAtMillis: Long? = null
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isWorking.value = true
            repository.adminUpdateAccount(targetUid, newStatus, reason, resetDevice, expiresAtMillis)
                .onSuccess {
                    val expirySuffix = if (expiresAtMillis != null && expiresAtMillis > 0L) {
                        " until ${StatusExpiryFormatter.formatDateTime(expiresAtMillis)}"
                    } else {
                        " (Permanent)"
                    }
                    _actionMessage.value = if (resetDevice) {
                        "Device reset & account set to $newStatus$expirySuffix"
                    } else {
                        "Account set to $newStatus$expirySuffix"
                    }
                }
                .onFailure { err ->
                    _actionError.value = err.message ?: "Failed to update account"
                }
            _isWorking.value = false
        }
    }

    fun adminDeleteAccount(targetUid: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isWorking.value = true
            repository.adminDeleteAccount(targetUid)
                .onSuccess { _actionMessage.value = "Account deleted" }
                .onFailure { err -> _actionError.value = err.message ?: "Delete failed" }
            _isWorking.value = false
        }
    }

    fun adminGenerateKeys(count: Int) {
        if (!isAdmin || _isWorking.value) return
        viewModelScope.launch {
            _isWorking.value = true
            repository.generateAccessKeysBatch(count)
                .onSuccess { created ->
                    _actionMessage.value = "Generated $created single-use keys"
                }
                .onFailure { err ->
                    _actionError.value = err.message ?: "Failed to generate keys"
                }
            _isWorking.value = false
        }
    }

    fun adminDeleteKey(code: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.deleteAccessKey(code)
                .onSuccess { _actionMessage.value = "Deleted key $code" }
                .onFailure { err -> _actionError.value = err.message ?: "Failed to delete key" }
        }
    }

    fun adminPublishEmergencyNotice(
        active: Boolean,
        blocking: Boolean,
        title: String,
        message: String,
        actionLabel: String,
        actionUrl: String,
        minVersionCode: Long = 0L,
        latestVersionName: String = ""
    ) {
        if (!isAdmin || _isWorking.value) return
        viewModelScope.launch {
            _isWorking.value = true
            repository.adminPublishEmergencyNotice(
                active = active,
                blocking = blocking,
                title = title,
                message = message,
                actionLabel = actionLabel,
                actionUrl = actionUrl,
                minVersionCode = minVersionCode,
                latestVersionName = latestVersionName
            ).onSuccess {
                _actionMessage.value = when {
                    minVersionCode > 0L -> "Force update rule live (min versionCode: $minVersionCode)!"
                    active -> "Emergency notice sent live to all users!"
                    else -> "Emergency notice saved (hidden)."
                }
            }.onFailure { err ->
                _actionError.value = err.message ?: "Failed to publish notice"
            }
            _isWorking.value = false
        }
    }

    fun adminClearEmergencyNotice() {
        if (!isAdmin || _isWorking.value) return
        viewModelScope.launch {
            _isWorking.value = true
            repository.adminClearEmergencyNotice()
                .onSuccess { _actionMessage.value = "Emergency notice cleared." }
                .onFailure { err -> _actionError.value = err.message ?: "Failed to clear notice" }
            _isWorking.value = false
        }
    }

    companion object {
        fun build(context: Context, uid: String): CloudAccountViewModel {
            val appCtx = context.applicationContext
            return CloudAccountViewModel(
                uid = uid,
                deviceId = AccountSecurity.getDeviceId(appCtx),
                repository = CloudAccountRepository(appCtx)
            )
        }
    }
}
