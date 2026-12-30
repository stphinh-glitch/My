package com.example.viewmodel

import android.app.Application
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AccountSecurity
import com.example.data.local.BookmarkEntity
import com.example.data.local.BrowserProfileEntity
import com.example.data.local.HistoryEntryEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VelaDatabase
import com.example.data.model.AppDestination
import com.example.data.model.BlockedRequestEntry
import com.example.data.model.BrowserTab
import com.example.data.model.DiagnosticStatus
import com.example.data.model.ExposureDiagnosticItem
import com.example.data.repository.AccountActionResult
import com.example.data.repository.BrowserRepository
import com.example.privacy.ConnectionCheckState
import com.example.privacy.NetworkDiagnostics
import com.example.privacy.ProxyParser
import com.example.privacy.TrackerBlocklist
import com.example.privacy.UrlSanitizer
import com.example.privacy.WebPrivacyEngine
import java.lang.ref.WeakReference
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class BrowserViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = BrowserRepository(VelaDatabase.getInstance(application).browserDao())
    private val blockIdCounter = AtomicLong(1L)

    private var webViewRef: WeakReference<WebView>? = null
    private val visitedOriginsByProfile = mutableMapOf<Long, MutableSet<String>>()

    private val fallbackUserAgent: String =
        "Mozilla/5.0 (Linux; Android ${android.os.Build.VERSION.RELEASE}; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    @Volatile
    private var _cachedDefaultUa: String? = null

    val defaultUserAgent: String
        get() = _cachedDefaultUa ?: fallbackUserAgent

    val deviceId: String = AccountSecurity.getDeviceId(application)

    val profiles: StateFlow<List<BrowserProfileEntity>> = repository.profiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val accounts: StateFlow<List<UserAccountEntity>> = repository.accounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _signedInAccount = MutableStateFlow<UserAccountEntity?>(null)
    val signedInAccount: StateFlow<UserAccountEntity?> = _signedInAccount.asStateFlow()

    private val _accountError = MutableStateFlow<String?>(null)
    val accountError: StateFlow<String?> = _accountError.asStateFlow()

    private val _activeProfileId = MutableStateFlow<Long?>(null)
    val activeProfileId: StateFlow<Long?> = _activeProfileId.asStateFlow()

    private val _activeDestination = MutableStateFlow(AppDestination.BROWSER)
    val activeDestination: StateFlow<AppDestination> = _activeDestination.asStateFlow()

    private val _tabsByProfile = MutableStateFlow<Map<Long, List<BrowserTab>>>(emptyMap())
    val tabsByProfile: StateFlow<Map<Long, List<BrowserTab>>> = _tabsByProfile.asStateFlow()

    private val _activeTabIdByProfile = MutableStateFlow<Map<Long, String>>(emptyMap())
    val activeTabIdByProfile: StateFlow<Map<Long, String>> = _activeTabIdByProfile.asStateFlow()

    private val _blockedLogByProfile = MutableStateFlow<Map<Long, List<BlockedRequestEntry>>>(emptyMap())
    val blockedLog: StateFlow<List<BlockedRequestEntry>> = combine(
        _activeProfileId,
        _blockedLogByProfile
    ) { profileId, logMap ->
        if (profileId == null) emptyList() else logMap[profileId].orEmpty()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _proxyStatus = MutableStateFlow("Direct connection")
    val proxyStatus: StateFlow<String> = _proxyStatus.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isSwitchingProfile = MutableStateFlow(false)
    val isSwitchingProfile: StateFlow<Boolean> = _isSwitchingProfile.asStateFlow()

    private val _pendingLoadUrl = MutableStateFlow<String?>(null)
    val pendingLoadUrl: StateFlow<String?> = _pendingLoadUrl.asStateFlow()

    private val _sessionNonce = MutableStateFlow(0L)
    val sessionNonce: StateFlow<Long> = _sessionNonce.asStateFlow()

    private val _connectionCheckState = MutableStateFlow<ConnectionCheckState>(ConnectionCheckState.Idle)
    val connectionCheckState: StateFlow<ConnectionCheckState> = _connectionCheckState.asStateFlow()

    private val _isSyncingTimezones = MutableStateFlow(false)
    val isSyncingTimezones: StateFlow<Boolean> = _isSyncingTimezones.asStateFlow()

    private val _timezoneSyncProgress = MutableStateFlow<String?>(null)
    val timezoneSyncProgress: StateFlow<String?> = _timezoneSyncProgress.asStateFlow()

    val bookmarks: StateFlow<List<BookmarkEntity>> = _activeProfileId
        .filterNotNull()
        .flatMapLatest { repository.observeBookmarks(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<HistoryEntryEntity>> = _activeProfileId
        .filterNotNull()
        .flatMapLatest { repository.observeHistory(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            val savedId = AccountSecurity.getSavedAccountId(application)
            if (savedId > 0L) {
                val restored = withContext(Dispatchers.IO) { repository.getAccountById(savedId) }
                if (restored != null && restored.status == "APPROVED" &&
                    (restored.boundDeviceId.isBlank() || restored.boundDeviceId == deviceId)
                ) {
                    _signedInAccount.value = restored
                } else {
                    AccountSecurity.clearSignedInAccountId(application)
                }
            }
            repository.ensureDefaultProfiles()
            profiles.collect { list ->
                if (list.isNotEmpty() && (_activeProfileId.value == null || list.none { it.id == _activeProfileId.value })) {
                    val first = list.first()
                    _activeProfileId.value = first.id
                    _proxyStatus.value = WebPrivacyEngine.applyProxyAndAwait(first.proxyServer, getApplication())
                    val firstTab = ensureTabExists(first.id, useDefaultHomepage = true)
                    if (firstTab.url.isNotBlank()) _pendingLoadUrl.value = firstTab.url
                    if (first.ipBasedTimezone && first.resolvedTimezone.isBlank() || first.acceptLanguage.isBlank()) {
                        checkConnectionInfo(isManualRefresh = false)
                    }
                }
            }
        }
    }

    fun attachWebView(webView: WebView?) {
        webViewRef = if (webView != null) WeakReference(webView) else null
        if (webView != null && _cachedDefaultUa == null) {
            _cachedDefaultUa = runCatching { webView.settings.userAgentString }.getOrNull()
        }
    }

    fun currentActiveProfile(): BrowserProfileEntity? {
        val id = _activeProfileId.value ?: return profiles.value.firstOrNull()
        return profiles.value.firstOrNull { it.id == id } ?: profiles.value.firstOrNull()
    }

    fun currentTabFor(profileId: Long?): BrowserTab? {
        if (profileId == null) return null
        val list = _tabsByProfile.value[profileId].orEmpty()
        val selectedId = _activeTabIdByProfile.value[profileId]
        return list.firstOrNull { it.id == selectedId } ?: list.firstOrNull()
    }

    fun navigateTo(destination: AppDestination) {
        _activeDestination.value = destination
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showNotice(message: String) {
        _snackbarMessage.value = message
    }

    fun consumePendingLoadUrl() {
        _pendingLoadUrl.value = null
    }

    private fun defaultHomepageFor(profileId: Long): String {
        val raw = profiles.value.firstOrNull { it.id == profileId }?.homepageUrl.orEmpty().trim()
        return if (raw.isNotBlank() && UrlSanitizer.isSafeWebUrl(raw)) raw else "https://whoer.net"
    }

    private fun ensureTabExists(profileId: Long, useDefaultHomepage: Boolean = false): BrowserTab {
        val existing = _tabsByProfile.value[profileId]
        if (!existing.isNullOrEmpty()) {
            return currentTabFor(profileId) ?: existing.first()
        }
        val initialUrl = if (useDefaultHomepage) defaultHomepageFor(profileId) else ""
        val tab = BrowserTab(
            id = UUID.randomUUID().toString(),
            profileId = profileId,
            url = initialUrl,
            title = if (initialUrl.isBlank()) "New Tab" else UrlSanitizer.extractHostDisplay(initialUrl)
        )
        _tabsByProfile.update { it + (profileId to listOf(tab)) }
        _activeTabIdByProfile.update { it + (profileId to tab.id) }
        return tab
    }

    fun createNewTab(profileId: Long? = _activeProfileId.value, initialUrl: String = "") {
        val targetId = profileId ?: return
        val tab = BrowserTab(
            id = UUID.randomUUID().toString(),
            profileId = targetId,
            url = initialUrl,
            title = if (initialUrl.isBlank()) "New Tab" else UrlSanitizer.extractHostDisplay(initialUrl)
        )
        _tabsByProfile.update { map ->
            val current = map[targetId].orEmpty()
            map + (targetId to (current + tab))
        }
        _activeTabIdByProfile.update { it + (targetId to tab.id) }
        if (initialUrl.isNotBlank()) {
            _pendingLoadUrl.value = initialUrl
        }
    }

    fun openNewTabInProfile(profileId: Long) {
        if (_activeProfileId.value == profileId) {
            createNewTab(profileId)
            _activeDestination.value = AppDestination.BROWSER
        } else {
            switchProfile(targetProfileId = profileId, openBrowser = true, createFreshTab = true)
        }
    }

    fun selectTab(tabId: String) {
        val profileId = _activeProfileId.value ?: return
        _activeTabIdByProfile.update { it + (profileId to tabId) }
        val tab = _tabsByProfile.value[profileId]?.firstOrNull { it.id == tabId }
        if (tab != null && tab.url.isNotBlank()) {
            _pendingLoadUrl.value = tab.url
        }
    }

    fun closeTab(tabId: String) {
        val profileId = _activeProfileId.value ?: return
        val current = _tabsByProfile.value[profileId].orEmpty()
        val updated = current.filterNot { it.id == tabId }
        if (updated.isEmpty()) {
            val fresh = BrowserTab(id = UUID.randomUUID().toString(), profileId = profileId)
            _tabsByProfile.update { it + (profileId to listOf(fresh)) }
            _activeTabIdByProfile.update { it + (profileId to fresh.id) }
        } else {
            _tabsByProfile.update { it + (profileId to updated) }
            if (_activeTabIdByProfile.value[profileId] == tabId) {
                val next = updated.last()
                _activeTabIdByProfile.update { it + (profileId to next.id) }
                if (next.url.isNotBlank()) _pendingLoadUrl.value = next.url
            }
        }
    }

    fun submitUrlOrQuery(rawInput: String) {
        val profile = currentActiveProfile() ?: return
        val resolved = UrlSanitizer.resolveUserInput(rawInput, profile.httpsOnly)
        if (resolved.isBlank()) {
            _snackbarMessage.value = "Blocked unsupported URL scheme."
            return
        }
        val tab = ensureTabExists(profile.id)
        updateTab(profile.id, tab.id) {
            it.copy(
                url = resolved,
                title = UrlSanitizer.extractHostDisplay(resolved),
                isSecure = resolved.startsWith("https://"),
                blockedCount = 0,
                isLoading = true,
                progress = 10
            )
        }
        _activeDestination.value = AppDestination.BROWSER
        _pendingLoadUrl.value = resolved
    }

    fun goHome() {
        val profile = currentActiveProfile() ?: return
        val tab = ensureTabExists(profile.id)
        updateTab(profile.id, tab.id) {
            it.copy(
                url = "",
                title = "New Tab",
                isLoading = false,
                progress = 0,
                canGoBack = false,
                canGoForward = false,
                isSecure = true
            )
        }
    }

    fun onPageStarted(
        url: String,
        canGoBack: Boolean,
        canGoForward: Boolean,
        ownerProfileId: Long? = null,
        ownerTabId: String? = null
    ) {
        val profile = currentActiveProfile() ?: return
        if (ownerProfileId != null && ownerProfileId != profile.id) return
        if (_isSwitchingProfile.value) return
        val tabId = ownerTabId ?: ensureTabExists(profile.id).id
        UrlSanitizer.extractOrigin(url)?.let { origin ->
            visitedOriginsByProfile.getOrPut(profile.id) { mutableSetOf() }.add(origin)
        }
        updateTab(profile.id, tabId) {
            it.copy(
                url = url,
                isLoading = true,
                isSecure = url.startsWith("https://"),
                canGoBack = canGoBack,
                canGoForward = canGoForward,
                blockedCount = 0
            )
        }
    }

    fun onPageProgress(
        progress: Int,
        ownerProfileId: Long? = null,
        ownerTabId: String? = null
    ) {
        val profile = currentActiveProfile() ?: return
        if (ownerProfileId != null && ownerProfileId != profile.id) return
        if (_isSwitchingProfile.value) return
        val tabId = ownerTabId ?: ensureTabExists(profile.id).id
        updateTab(profile.id, tabId) {
            it.copy(progress = progress, isLoading = progress < 100)
        }
    }

    fun onPageFinished(
        url: String,
        title: String,
        canGoBack: Boolean,
        canGoForward: Boolean,
        ownerProfileId: Long? = null,
        ownerTabId: String? = null
    ) {
        val profile = currentActiveProfile() ?: return
        if (ownerProfileId != null && ownerProfileId != profile.id) return
        if (_isSwitchingProfile.value) return
        val tabId = ownerTabId ?: ensureTabExists(profile.id).id
        val cleanTitle = title.ifBlank { UrlSanitizer.extractHostDisplay(url) }
        updateTab(profile.id, tabId) {
            it.copy(
                url = url,
                title = cleanTitle,
                isLoading = false,
                progress = 100,
                isSecure = url.startsWith("https://"),
                canGoBack = canGoBack,
                canGoForward = canGoForward
            )
        }
        UrlSanitizer.extractOrigin(url)?.let { origin ->
            visitedOriginsByProfile.getOrPut(profile.id) { mutableSetOf() }.add(origin)
            if (!profile.ephemeralSession) {
                val header = WebPrivacyEngine.captureCookieHeader(origin)
                if (header.isNotBlank()) {
                    viewModelScope.launch(Dispatchers.IO) {
                        repository.saveCookieSnapshot(profile.id, origin, header)
                    }
                }
            }
        }
        if (!profile.ephemeralSession && UrlSanitizer.isSafeWebUrl(url)) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.recordHistory(profile.id, cleanTitle, url)
            }
        }
    }

    fun onTrackerBlocked(
        host: String,
        category: String,
        pageUrl: String,
        ownerProfileId: Long? = null,
        ownerTabId: String? = null
    ) {
        val profile = currentActiveProfile() ?: return
        if (ownerProfileId != null && ownerProfileId != profile.id) return
        if (_isSwitchingProfile.value) return
        val tabId = ownerTabId ?: currentTabFor(profile.id)?.id
        if (tabId != null) {
            updateTab(profile.id, tabId) { it.copy(blockedCount = it.blockedCount + 1) }
        }
        val entry = BlockedRequestEntry(
            id = blockIdCounter.getAndIncrement(),
            host = host,
            category = category,
            pageUrl = pageUrl
        )
        _blockedLogByProfile.update { map ->
            val current = map[profile.id].orEmpty()
            map + (profile.id to (listOf(entry) + current).take(60))
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.incrementTrackersBlocked(profile.id, 1)
        }
    }

    fun clearBlockedLog() {
        val profileId = _activeProfileId.value ?: return
        _blockedLogByProfile.update { it - profileId }
    }

    fun switchProfile(
        targetProfileId: Long,
        openBrowser: Boolean = true,
        createFreshTab: Boolean = false
    ) {
        val currentId = _activeProfileId.value
        val target = profiles.value.firstOrNull { it.id == targetProfileId } ?: return
        if (currentId == targetProfileId) {
            if (createFreshTab) createNewTab(targetProfileId)
            if (openBrowser) _activeDestination.value = AppDestination.BROWSER
            return
        }

        viewModelScope.launch {
            _isSwitchingProfile.value = true
            try {
                // Save outgoing profile's cookies (unless ephemeral)
                val outgoing = currentId?.let { id -> profiles.value.firstOrNull { it.id == id } }
                if (outgoing != null) {
                    if (outgoing.ephemeralSession) {
                        withContext(Dispatchers.IO) {
                            repository.clearCookieSnapshots(outgoing.id)
                            repository.clearHistory(outgoing.id)
                        }
                        visitedOriginsByProfile.remove(outgoing.id)
                    } else {
                        val origins = visitedOriginsByProfile[outgoing.id].orEmpty().toList()
                        withContext(Dispatchers.IO) {
                            origins.forEach { origin ->
                                val header = WebPrivacyEngine.captureCookieHeader(origin)
                                if (header.isNotBlank()) {
                                    repository.saveCookieSnapshot(outgoing.id, origin, header)
                                }
                            }
                        }
                    }
                }

                // Clear active WebView storage & cookies, then restore target profile cookies
                WebPrivacyEngine.clearAllWebData(webViewRef?.get())
                val snapshots = withContext(Dispatchers.IO) {
                    repository.getCookieSnapshots(target.id)
                }
                WebPrivacyEngine.restoreCookies(snapshots)

                withContext(Dispatchers.IO) {
                    repository.touchProfile(target.id)
                }

                _activeProfileId.value = target.id
                _sessionNonce.update { it + 1L }
                if (createFreshTab) {
                    createNewTab(target.id, initialUrl = defaultHomepageFor(target.id))
                } else {
                    ensureTabExists(target.id, useDefaultHomepage = true)
                }

                _proxyStatus.value = WebPrivacyEngine.applyProxyAndAwait(target.proxyServer, getApplication())

                val targetTab = currentTabFor(target.id)
                if (targetTab != null && targetTab.url.isNotBlank()) {
                    _pendingLoadUrl.value = targetTab.url
                }

                // Read-only lookup (only fills blank fields on brand-new profiles, never overwrites saved settings)
                checkConnectionInfo(isManualRefresh = false)

                if (openBrowser) _activeDestination.value = AppDestination.BROWSER
                _snackbarMessage.value = "Switched to ${target.name}"
            } finally {
                _isSwitchingProfile.value = false
            }
        }
    }

    fun saveProfile(profile: BrowserProfileEntity, activateImmediately: Boolean = false) {
        val normalizedProxy = ProxyParser.normalizeForStorage(profile.proxyServer)
        val previous = profiles.value.firstOrNull { it.id == profile.id }
        val proxyChanged = previous != null && previous.proxyServer != normalizedProxy
        val cleanProfile = profile.copy(
            proxyServer = normalizedProxy,
            resolvedIp = if (proxyChanged) "" else profile.resolvedIp,
            resolvedTimezone = if (proxyChanged) "" else profile.resolvedTimezone,
            lastUsedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            val savedId = withContext(Dispatchers.IO) {
                repository.saveProfile(cleanProfile)
            }
            if (activateImmediately || _activeProfileId.value == savedId) {
                _proxyStatus.value = WebPrivacyEngine.applyProxyAndAwait(cleanProfile.proxyServer, getApplication())
                webViewRef?.get()?.let { wv ->
                    WebPrivacyEngine.applyProfileSettings(wv, cleanProfile.copy(id = savedId), defaultUserAgent)
                }
                if (activateImmediately && _activeProfileId.value != savedId) {
                    switchProfile(savedId, openBrowser = true)
                } else {
                    checkConnectionInfo(isManualRefresh = false)
                    _snackbarMessage.value = "Profile saved"
                }
            } else {
                _snackbarMessage.value = "Created profile \"${cleanProfile.name}\""
            }
        }
    }

    fun duplicateProfile(profile: BrowserProfileEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.duplicateProfile(profile) }
            _snackbarMessage.value = "Duplicated ${profile.name}"
        }
    }

    fun bulkCreateProfiles(
        prefix: String,
        count: Int,
        fallbackUaPresetId: String,
        rotateUaPresets: Boolean,
        userAgentList: List<String>,
        acceptLanguage: String,
        proxyList: List<String>,
        ipBasedTimezone: Boolean,
        ephemeralSession: Boolean
    ) {
        viewModelScope.launch {
            val created = withContext(Dispatchers.IO) {
                repository.createBulkProfiles(
                    prefix = prefix,
                    count = count,
                    fallbackUserAgentPresetId = fallbackUaPresetId,
                    rotateUserAgentPresets = rotateUaPresets,
                    userAgentList = userAgentList,
                    acceptLanguage = acceptLanguage,
                    proxyList = proxyList,
                    ipBasedTimezone = ipBasedTimezone,
                    ephemeralSession = ephemeralSession
                )
            }
            _snackbarMessage.value = "Created $created profiles (1-to-1 UA/Proxy)"
        }
    }

    fun checkConnectionInfo(isManualRefresh: Boolean = false) {
        viewModelScope.launch {
            val active = currentActiveProfile()
            val rawProxy = active?.proxyServer?.trim().orEmpty()
            val parsedProxy = if (rawProxy.isNotEmpty()) ProxyParser.parse(rawProxy) else null

            if (rawProxy.isNotEmpty() && parsedProxy == null) {
                _connectionCheckState.value = ConnectionCheckState.Error(
                    "Invalid proxy format. Use hostname:port:username:password or username:password:hostname:port"
                )
                return@launch
            }

            _connectionCheckState.value = ConnectionCheckState.Loading
            val result = NetworkDiagnostics.fetchConnectionInfo(parsedProxy)
            result.fold(
                onSuccess = { info ->
                    _connectionCheckState.value = ConnectionCheckState.Success(info)
                    // Never overwrite already-saved profile fields on Refresh or re-check.
                    // Only fill blank initial fields on automatic first-time detection.
                    if (!isManualRefresh && active != null) {
                        val targetTz = if (active.ipBasedTimezone && active.resolvedTimezone.isBlank()) {
                            info.ipTimezone
                        } else {
                            active.resolvedTimezone
                        }
                        val targetIp = if (active.ipBasedTimezone && active.resolvedIp.isBlank()) {
                            info.ip
                        } else {
                            active.resolvedIp
                        }
                        val targetLang = if (active.acceptLanguage.isBlank()) {
                            info.suggestedAcceptLanguage
                        } else {
                            active.acceptLanguage
                        }
                        val changed = targetTz != active.resolvedTimezone ||
                            targetIp != active.resolvedIp ||
                            targetLang != active.acceptLanguage
                        if (changed) {
                            withContext(Dispatchers.IO) {
                                repository.updateProfileIpMeta(
                                    profileId = active.id,
                                    timezone = targetTz,
                                    ip = targetIp,
                                    acceptLanguage = targetLang
                                )
                            }
                            val updated = active.copy(
                                resolvedTimezone = targetTz,
                                resolvedIp = targetIp,
                                acceptLanguage = targetLang
                            )
                            webViewRef?.get()?.let { wv ->
                                WebPrivacyEngine.applyProfileSettings(wv, updated, defaultUserAgent)
                            }
                        }
                    }
                },
                onFailure = { err ->
                    _connectionCheckState.value = ConnectionCheckState.Error(
                        err.localizedMessage ?: "Connection check failed"
                    )
                }
            )
        }
    }

    fun setTimezoneViaIpForProfiles(profileIds: Set<Long>? = null) {
        if (_isSyncingTimezones.value) return
        viewModelScope.launch {
            val allProfiles = profiles.value
            val targets = if (profileIds.isNullOrEmpty()) {
                allProfiles
            } else {
                allProfiles.filter { it.id in profileIds }
            }
            if (targets.isEmpty()) {
                _snackbarMessage.value = "No profiles selected to sync timezone."
                return@launch
            }

            _isSyncingTimezones.value = true
            var succeeded = 0
            var failed = 0
            val activeId = _activeProfileId.value

            try {
                targets.forEachIndexed { index, profile ->
                    _timezoneSyncProgress.value = "Syncing ${index + 1}/${targets.size}: ${profile.name}..."
                    val rawProxy = profile.proxyServer.trim()
                    val parsedProxy = if (rawProxy.isNotEmpty()) ProxyParser.parse(rawProxy) else null
                    if (rawProxy.isNotEmpty() && parsedProxy == null) {
                        failed++
                        return@forEachIndexed
                    }

                    val result = NetworkDiagnostics.fetchConnectionInfo(parsedProxy)
                    result.fold(
                        onSuccess = { info ->
                            val newLang = info.suggestedAcceptLanguage.ifBlank { profile.acceptLanguage }
                            withContext(Dispatchers.IO) {
                                repository.updateProfileTimezoneAndIp(
                                    profileId = profile.id,
                                    ipBasedTimezone = true,
                                    timezone = info.ipTimezone,
                                    ip = info.ip,
                                    acceptLanguage = newLang
                                )
                            }
                            if (profile.id == activeId) {
                                _connectionCheckState.value = ConnectionCheckState.Success(info)
                                val updated = profile.copy(
                                    ipBasedTimezone = true,
                                    resolvedTimezone = info.ipTimezone,
                                    resolvedIp = info.ip,
                                    acceptLanguage = newLang
                                )
                                webViewRef?.get()?.let { wv ->
                                    WebPrivacyEngine.applyProfileSettings(wv, updated, defaultUserAgent)
                                }
                            }
                            succeeded++
                        },
                        onFailure = {
                            failed++
                        }
                    )
                }

                _snackbarMessage.value = buildString {
                    append("Timezone set via IP for $succeeded/${targets.size} profile(s)")
                    if (failed > 0) append(" ($failed failed — check proxy)")
                }
            } finally {
                _timezoneSyncProgress.value = null
                _isSyncingTimezones.value = false
            }
        }
    }

    fun clearAccountError() {
        _accountError.value = null
    }

    fun registerAccount(fullName: String, email: String, password: String) {
        viewModelScope.launch {
            _accountError.value = null
            when (val res = withContext(Dispatchers.IO) {
                repository.registerAccount(fullName, email, password, deviceId)
            }) {
                is AccountActionResult.Success -> {
                    if (res.account.status == "APPROVED") {
                        _signedInAccount.value = res.account
                        AccountSecurity.saveSignedInAccountId(getApplication(), res.account.id)
                    }
                    _snackbarMessage.value = res.message
                }
                is AccountActionResult.Error -> _accountError.value = res.message
            }
        }
    }

    fun loginAccount(email: String, password: String) {
        viewModelScope.launch {
            _accountError.value = null
            when (val res = withContext(Dispatchers.IO) {
                repository.loginAccount(email, password, deviceId)
            }) {
                is AccountActionResult.Success -> {
                    _signedInAccount.value = res.account
                    AccountSecurity.saveSignedInAccountId(getApplication(), res.account.id)
                    _snackbarMessage.value = res.message
                }
                is AccountActionResult.Error -> _accountError.value = res.message
            }
        }
    }

    fun logoutAccount() {
        AccountSecurity.clearSignedInAccountId(getApplication())
        _signedInAccount.value = null
        _accountError.value = null
        _snackbarMessage.value = "Signed out"
    }

    fun adminUpdateAccountStatus(
        accountId: Long,
        newStatus: String,
        reason: String,
        clearDeviceBinding: Boolean
    ) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.updateAccountStatus(accountId, newStatus, reason, clearDeviceBinding)
            }
            _snackbarMessage.value = when {
                clearDeviceBinding -> "Account reactivated & device binding reset"
                else -> "Account updated to $newStatus"
            }
        }
    }

    fun adminDeleteAccount(accountId: Long) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.deleteAccount(accountId) }
            _snackbarMessage.value = "Account deleted"
        }
    }

    fun applySuggestedLanguage(acceptLanguage: String) {
        if (acceptLanguage.isBlank()) return
        updateActiveProfileSetting { it.copy(acceptLanguage = acceptLanguage) }
        _snackbarMessage.value = "Updated Accept-Language header to $acceptLanguage"
    }

    fun deleteProfile(profile: BrowserProfileEntity) {
        if (profiles.value.size <= 1) {
            _snackbarMessage.value = "Keep at least one browser profile."
            return
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.deleteProfile(profile) }
            _tabsByProfile.update { it - profile.id }
            _activeTabIdByProfile.update { it - profile.id }
            _blockedLogByProfile.update { it - profile.id }
            visitedOriginsByProfile.remove(profile.id)
            _snackbarMessage.value = "Deleted ${profile.name}"
        }
    }

    fun bulkDeleteProfiles(ids: Set<Long>) {
        val current = profiles.value
        if (ids.isEmpty()) return
        val maxRemovable = (current.size - 1).coerceAtLeast(0)
        if (maxRemovable == 0) {
            _snackbarMessage.value = "Keep at least one browser profile."
            return
        }
        val toDelete = current.map { it.id }.filter { it in ids }.take(maxRemovable)
        if (toDelete.isEmpty()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.deleteProfilesByIds(toDelete) }
            val deleteSet = toDelete.toSet()
            _tabsByProfile.update { it - deleteSet }
            _activeTabIdByProfile.update { it - deleteSet }
            _blockedLogByProfile.update { it - deleteSet }
            toDelete.forEach { visitedOriginsByProfile.remove(it) }
            val skipped = ids.size - toDelete.size
            _snackbarMessage.value = if (skipped > 0) {
                "Deleted ${toDelete.size} profiles (kept 1 minimum session)"
            } else {
                "Deleted ${toDelete.size} profiles"
            }
        }
    }

    fun updateActiveProfileSetting(transform: (BrowserProfileEntity) -> BrowserProfileEntity) {
        val current = currentActiveProfile() ?: return
        val rawUpdated = transform(current)
        val proxyChanged = rawUpdated.proxyServer != current.proxyServer
        val updated = if (proxyChanged) {
            rawUpdated.copy(resolvedIp = "", resolvedTimezone = "")
        } else {
            rawUpdated
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.saveProfile(updated) }
            if (proxyChanged) {
                _proxyStatus.value = WebPrivacyEngine.applyProxyAndAwait(updated.proxyServer, getApplication())
                checkConnectionInfo(isManualRefresh = false)
            }
            webViewRef?.get()?.let { wv ->
                WebPrivacyEngine.applyProfileSettings(wv, updated, defaultUserAgent)
            }
        }
    }

    fun toggleBookmarkCurrentPage() {
        val profile = currentActiveProfile() ?: return
        val tab = currentTabFor(profile.id) ?: return
        if (tab.url.isBlank()) return
        viewModelScope.launch {
            val added = withContext(Dispatchers.IO) {
                repository.toggleBookmark(profile.id, tab.title, tab.url)
            }
            _snackbarMessage.value = if (added) "Saved to ${profile.name} bookmarks" else "Removed bookmark"
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { repository.deleteBookmark(id) }
    }

    fun deleteHistoryEntry(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { repository.deleteHistoryEntry(id) }
    }

    fun wipeActiveProfileSession(includeHistory: Boolean) {
        val profile = currentActiveProfile() ?: return
        viewModelScope.launch {
            WebPrivacyEngine.clearAllWebData(webViewRef?.get())
            withContext(Dispatchers.IO) {
                repository.clearCookieSnapshots(profile.id)
                if (includeHistory) repository.clearHistory(profile.id)
            }
            visitedOriginsByProfile.remove(profile.id)
            _blockedLogByProfile.update { it - profile.id }
            _sessionNonce.update { it + 1L }
            goHome()
            _snackbarMessage.value = "Wiped ${profile.name} cookies, cache & storage"
        }
    }

    fun buildExposureDiagnostics(
        profile: BrowserProfileEntity,
        viewportLabel: String
    ): List<ExposureDiagnosticItem> {
        val resolvedUa = WebPrivacyEngine.resolveUserAgent(profile, defaultUserAgent)
        val uaMismatch = WebPrivacyEngine.isUaOsMismatch(profile)
        val locale = Locale.getDefault().toLanguageTag()
        val deviceTz = java.util.TimeZone.getDefault().id
        val tzMismatch = profile.ipBasedTimezone &&
            profile.resolvedTimezone.isNotBlank() &&
            !profile.resolvedTimezone.equals(deviceTz, ignoreCase = true)
        return listOf(
            ExposureDiagnosticItem(
                label = "User-Agent Header",
                value = resolvedUa,
                status = if (uaMismatch) DiagnosticStatus.CAUTION else DiagnosticStatus.PROTECTED,
                detail = if (uaMismatch) {
                    "Warning: Desktop/Firefox UA mismatches this Android device's OS signals (sites like Whoer may flag this as automation). Use the Android Mobile preset for consistency."
                } else {
                    "Embedded markers removed so User-Agent stays aligned with standard Android Chrome."
                },
                copyable = true
            ),
            ExposureDiagnosticItem(
                label = "Tracker Filter Engine",
                value = if (profile.blockTrackers) "Active (${TrackerBlocklist.totalRules} domain rules)" else "Disabled",
                status = if (profile.blockTrackers) DiagnosticStatus.PROTECTED else DiagnosticStatus.CAUTION,
                detail = "Intercepts matching analytics, advertising, and social pixel requests."
            ),
            ExposureDiagnosticItem(
                label = "Third-Party Cookies",
                value = if (profile.blockThirdPartyCookies) "Blocked" else "Allowed",
                status = if (profile.blockThirdPartyCookies) DiagnosticStatus.PROTECTED else DiagnosticStatus.CAUTION,
                detail = "Controls cross-site cookie sharing across embedded iframes."
            ),
            ExposureDiagnosticItem(
                label = "Privacy Signals (DNT / GPC)",
                value = buildString {
                    append(if (profile.sendDoNotTrack) "DNT: 1" else "DNT: Off")
                    append(" • ")
                    append(if (profile.sendGpc) "Sec-GPC: 1" else "GPC: Off")
                },
                status = if (profile.sendDoNotTrack || profile.sendGpc) DiagnosticStatus.PROTECTED else DiagnosticStatus.STANDARD,
                detail = "Standard HTTP opt-out headers attached to top-level navigations."
            ),
            ExposureDiagnosticItem(
                label = "HTTPS Enforcement",
                value = if (profile.httpsOnly) "HTTPS-Only Upgrade" else "Mixed HTTP Allowed",
                status = if (profile.httpsOnly) DiagnosticStatus.PROTECTED else DiagnosticStatus.CAUTION,
                detail = "Automatically upgrades http:// requests and blocks mixed active content."
            ),
            ExposureDiagnosticItem(
                label = "Accept-Language Header",
                value = profile.acceptLanguage.trim().ifBlank { "System default ($locale)" },
                status = if (profile.acceptLanguage.isNotBlank()) DiagnosticStatus.PROTECTED else DiagnosticStatus.STANDARD,
                detail = "Sent on top-level HTTP requests. JS Intl locale follows Android OS settings.",
                copyable = true
            ),
            ExposureDiagnosticItem(
                label = "WebRTC & UDP Leak Control",
                value = if (profile.denyDevicePermissions) "Camera/Mic/Geo Blocked (UDP needs VPN)" else "Prompt Allowed",
                status = DiagnosticStatus.CAUTION,
                detail = "HTTP proxies cannot tunnel UDP STUN/WebRTC packets. Use a system VPN (button above) to eliminate real WebRTC UDP IP leaks."
            )
        )
    }

    private fun updateTab(profileId: Long, tabId: String, transform: (BrowserTab) -> BrowserTab) {
        _tabsByProfile.update { map ->
            val current = map[profileId].orEmpty()
            val updated = current.map { if (it.id == tabId) transform(it) else it }
            map + (profileId to updated)
        }
    }
}
