package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.cloud.ADMIN_EMAIL
import com.example.data.cloud.CloudAccountState
import com.example.data.local.AccountSecurity
import com.example.data.local.AccountStatus
import com.example.data.model.AppDestination
import com.example.security.AppIntegrityGuard
import com.example.security.IntegrityStatus
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signOutUser
import com.example.ui.screens.BrowserScreen
import com.example.ui.screens.CloudAccountStatusGateScreen
import com.example.ui.screens.CloudSignInScreen
import com.example.ui.screens.DeviceLockedOutScreen
import com.example.ui.screens.EmergencyNoticeBlockingScreen
import com.example.ui.screens.EmergencyNoticeDialog
import com.example.ui.screens.ForceUpdateScreen
import com.example.ui.screens.IntegrityBlockedScreen
import com.example.ui.screens.ProfileAccountScreen
import com.example.ui.screens.ProfilesScreen
import com.example.ui.screens.ShieldScreen
import com.example.ui.screens.UpdateAppTopBanner
import com.example.ui.theme.VelaBrowserTheme
import com.example.viewmodel.BrowserViewModel
import com.example.viewmodel.CloudAccountViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private val browserViewModel: BrowserViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            VelaBrowserTheme(darkTheme = true) {
                AuthenticatedAppRoot(browserViewModel = browserViewModel)
            }
        }
    }
}

@Composable
private fun AuthenticatedAppRoot(browserViewModel: BrowserViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val deviceId = remember(context) { AccountSecurity.getDeviceId(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var authError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    authError = null
                    currentUser = Firebase.auth.currentUser
                },
                onUnauthenticated = { /* Interactive button remains visible */ },
                scope = scope
            )
        }
    }

    val user = currentUser
    val isVerifiedAdmin = user != null &&
        user.isEmailVerified &&
        user.email.equals(ADMIN_EMAIL, ignoreCase = true)
    val integrityStatus = remember(context, isVerifiedAdmin, user != null) {
        if (user == null || isVerifiedAdmin) IntegrityStatus.Verified
        else AppIntegrityGuard.evaluate(context)
    }

    if (integrityStatus is IntegrityStatus.Compromised) {
        IntegrityBlockedScreen(
            title = integrityStatus.title,
            reason = integrityStatus.reason
        )
        return
    }

    if (user == null) {
        CloudSignInScreen(
            deviceId = deviceId,
            errorMessage = authError,
            onAuthSuccess = {
                authError = null
                currentUser = Firebase.auth.currentUser
            },
            onAuthError = { msg -> authError = msg }
        )
    } else {
        val uid = user.uid
        key(uid) {
            val cloudViewModel: CloudAccountViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer { CloudAccountViewModel.build(context, uid) }
                }
            )
            val accountState by cloudViewModel.myAccountState.collectAsStateWithLifecycle()
            val isBootstrapping by cloudViewModel.isBootstrapping.collectAsStateWithLifecycle()
            val bootstrapError by cloudViewModel.bootstrapError.collectAsStateWithLifecycle()
            val isWorking by cloudViewModel.isWorking.collectAsStateWithLifecycle()
            val actionMessage by cloudViewModel.actionMessage.collectAsStateWithLifecycle()
            val actionError by cloudViewModel.actionError.collectAsStateWithLifecycle()
            val deviceLockedMessage by cloudViewModel.deviceLockedMessage.collectAsStateWithLifecycle()
            val emergencyNotice by cloudViewModel.emergencyNotice.collectAsStateWithLifecycle()
            var dismissedNoticeKey by remember { mutableStateOf<String?>(null) }

            val handleSignOut: () -> Unit = {
                signOutUser(
                    credentialManager = credentialManager,
                    scope = scope,
                    onComplete = { currentUser = null }
                )
            }

            val readyAccount = (accountState as? CloudAccountState.Ready)?.account
            var approvalNowMs by remember(readyAccount?.statusExpiresAt) {
                mutableLongStateOf(System.currentTimeMillis())
            }
            val isApprovalExpired = !cloudViewModel.isAdmin &&
                readyAccount?.status == AccountStatus.APPROVED &&
                readyAccount.isStatusExpired(approvalNowMs)

            LaunchedEffect(readyAccount?.status, readyAccount?.statusExpiresAt, cloudViewModel.isAdmin) {
                val exp = readyAccount?.expiryMillis() ?: return@LaunchedEffect
                if (cloudViewModel.isAdmin || readyAccount.status != AccountStatus.APPROVED) return@LaunchedEffect
                while (true) {
                    val now = System.currentTimeMillis()
                    approvalNowMs = now
                    val remaining = exp - now
                    if (remaining <= 0L) {
                        cloudViewModel.syncAccountAndDevice()
                        break
                    }
                    delay(remaining.coerceAtMost(30_000L))
                }
            }

            val isDeviceMatched = readyAccount?.boundDeviceId.isNullOrBlank() ||
                readyAccount?.boundDeviceId == deviceId
            val isApproved = (readyAccount?.status == AccountStatus.APPROVED &&
                !isApprovalExpired &&
                isDeviceMatched) || cloudViewModel.isAdmin

            val lockedMsg = deviceLockedMessage
            val activeNotice = emergencyNotice?.takeIf { it.active }
            val needsForceUpdate = !cloudViewModel.isAdmin &&
                activeNotice != null &&
                activeNotice.minVersionCode > 0L &&
                BuildConfig.VERSION_CODE.toLong() < activeNotice.minVersionCode
            val noticeKey = activeNotice?.let {
                "${it.title}|${it.message}|${it.minVersionCode}|${it.latestVersionName}|${it.updatedAt?.seconds ?: 0L}"
            }

            when {
                !cloudViewModel.isAdmin && !lockedMsg.isNullOrBlank() -> {
                    DeviceLockedOutScreen(
                        message = lockedMsg,
                        deviceId = deviceId,
                        onSignOut = handleSignOut
                    )
                }
                needsForceUpdate && activeNotice != null -> {
                    ForceUpdateScreen(
                        currentVersionName = BuildConfig.VERSION_NAME,
                        currentVersionCode = BuildConfig.VERSION_CODE,
                        notice = activeNotice
                    )
                }
                !cloudViewModel.isAdmin && activeNotice != null && activeNotice.blocking -> {
                    EmergencyNoticeBlockingScreen(notice = activeNotice)
                }
                isApproved && (readyAccount != null || cloudViewModel.isAdmin) -> {
                    VelaBrowserApp(
                        browserViewModel = browserViewModel,
                        cloudViewModel = cloudViewModel,
                        deviceId = deviceId,
                        onSignOut = handleSignOut
                    )
                }
                else -> {
                    val combinedError = actionError
                        ?: bootstrapError
                        ?: (accountState as? CloudAccountState.Error)?.message
                    CloudAccountStatusGateScreen(
                        account = readyAccount,
                        deviceId = deviceId,
                        isLoading = isBootstrapping || accountState is CloudAccountState.Loading,
                        isWorking = isWorking,
                        errorMessage = combinedError,
                        infoMessage = actionMessage,
                        onRetrySync = cloudViewModel::syncAccountAndDevice,
                        onRedeemKey = cloudViewModel::redeemAccessKey,
                        onSignOut = handleSignOut
                    )
                }
            }

            if (!cloudViewModel.isAdmin && activeNotice != null && !activeNotice.blocking && !needsForceUpdate && noticeKey != dismissedNoticeKey) {
                EmergencyNoticeDialog(
                    notice = activeNotice,
                    onDismiss = { dismissedNoticeKey = noticeKey }
                )
            }
        }
    }
}

private data class NavItem(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
private fun VelaBrowserApp(
    browserViewModel: BrowserViewModel,
    cloudViewModel: CloudAccountViewModel,
    deviceId: String,
    onSignOut: () -> Unit
) {
    val profiles by browserViewModel.profiles.collectAsStateWithLifecycle()
    val activeProfileId by browserViewModel.activeProfileId.collectAsStateWithLifecycle()
    val activeDestination by browserViewModel.activeDestination.collectAsStateWithLifecycle()
    val tabsByProfile by browserViewModel.tabsByProfile.collectAsStateWithLifecycle()
    val activeTabIdByProfile by browserViewModel.activeTabIdByProfile.collectAsStateWithLifecycle()
    val bookmarks by browserViewModel.bookmarks.collectAsStateWithLifecycle()
    val history by browserViewModel.history.collectAsStateWithLifecycle()
    val blockedLog by browserViewModel.blockedLog.collectAsStateWithLifecycle()
    val snackbarMessage by browserViewModel.snackbarMessage.collectAsStateWithLifecycle()
    val isSwitchingProfile by browserViewModel.isSwitchingProfile.collectAsStateWithLifecycle()
    val pendingLoadUrl by browserViewModel.pendingLoadUrl.collectAsStateWithLifecycle()
    val sessionNonce by browserViewModel.sessionNonce.collectAsStateWithLifecycle()
    val connectionCheckState by browserViewModel.connectionCheckState.collectAsStateWithLifecycle()
    val isSyncingTimezones by browserViewModel.isSyncingTimezones.collectAsStateWithLifecycle()
    val timezoneSyncProgress by browserViewModel.timezoneSyncProgress.collectAsStateWithLifecycle()

    val accountState by cloudViewModel.myAccountState.collectAsStateWithLifecycle()
    val cloudAccounts by cloudViewModel.allAccounts.collectAsStateWithLifecycle()
    val accessKeys by cloudViewModel.accessKeys.collectAsStateWithLifecycle()
    val emergencyNotice by cloudViewModel.emergencyNotice.collectAsStateWithLifecycle()
    val isWorking by cloudViewModel.isWorking.collectAsStateWithLifecycle()
    val cloudMessage by cloudViewModel.actionMessage.collectAsStateWithLifecycle()
    val cloudError by cloudViewModel.actionError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        browserViewModel.clearSnackbar()
    }

    LaunchedEffect(cloudMessage, cloudError) {
        val msg = cloudMessage ?: cloudError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        cloudViewModel.clearNotices()
    }

    val activeProfile = remember(profiles, activeProfileId) {
        profiles.firstOrNull { it.id == activeProfileId } ?: profiles.firstOrNull()
    }
    val profileTabs = remember(tabsByProfile, activeProfile?.id) {
        activeProfile?.id?.let { tabsByProfile[it] }.orEmpty()
    }
    val currentTab = remember(profileTabs, activeTabIdByProfile, activeProfile?.id) {
        val selectedId = activeProfile?.id?.let { activeTabIdByProfile[it] }
        profileTabs.firstOrNull { it.id == selectedId } ?: profileTabs.firstOrNull()
    }

    BackHandler(enabled = activeDestination != AppDestination.BROWSER) {
        browserViewModel.navigateTo(AppDestination.BROWSER)
    }

    val navItems = remember {
        listOf(
            NavItem(
                destination = AppDestination.BROWSER,
                labelRes = R.string.nav_browser,
                selectedIcon = Icons.Rounded.Language,
                unselectedIcon = Icons.Outlined.Language,
                testTag = "nav_browser"
            ),
            NavItem(
                destination = AppDestination.PROFILES,
                labelRes = R.string.nav_sessions,
                selectedIcon = Icons.Rounded.Groups,
                unselectedIcon = Icons.Outlined.Groups,
                testTag = "nav_profiles"
            ),
            NavItem(
                destination = AppDestination.SHIELD,
                labelRes = R.string.nav_shield,
                selectedIcon = Icons.Rounded.Shield,
                unselectedIcon = Icons.Outlined.Shield,
                testTag = "nav_shield"
            ),
            NavItem(
                destination = AppDestination.PROFILE,
                labelRes = R.string.nav_profile_account,
                selectedIcon = Icons.Rounded.Person,
                unselectedIcon = Icons.Outlined.PersonOutline,
                testTag = "nav_profile"
            )
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        navItems.forEach { item ->
                            val selected = activeDestination == item.destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { browserViewModel.navigateTo(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes), maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets(0, 0, 0, 0))
                    ) {
                        navItems.forEach { item ->
                            val selected = activeDestination == item.destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { browserViewModel.navigateTo(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes), maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    val activeUpdateNotice = emergencyNotice?.takeIf {
                        !cloudViewModel.isAdmin &&
                            it.active &&
                            it.latestVersionName.isNotBlank() &&
                            it.latestVersionName != BuildConfig.VERSION_NAME
                    }
                    if (activeUpdateNotice != null) {
                        UpdateAppTopBanner(notice = activeUpdateNotice)
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (activeDestination) {
                        AppDestination.BROWSER -> BrowserScreen(
                            activeProfile = activeProfile,
                            profiles = profiles,
                            currentTab = currentTab,
                            profileTabs = profileTabs,
                            bookmarks = bookmarks,
                            history = history,
                            defaultUserAgent = browserViewModel.defaultUserAgent,
                            sessionNonce = sessionNonce,
                            pendingLoadUrl = pendingLoadUrl,
                            onConsumePendingLoad = browserViewModel::consumePendingLoadUrl,
                            onAttachWebView = browserViewModel::attachWebView,
                            onSubmitUrl = browserViewModel::submitUrlOrQuery,
                            onPageStarted = browserViewModel::onPageStarted,
                            onPageProgress = browserViewModel::onPageProgress,
                            onPageFinished = browserViewModel::onPageFinished,
                            onTrackerBlocked = browserViewModel::onTrackerBlocked,
                            onGoHome = browserViewModel::goHome,
                            onCreateNewTab = { browserViewModel.createNewTab() },
                            onSelectTab = browserViewModel::selectTab,
                            onCloseTab = browserViewModel::closeTab,
                            onToggleBookmark = browserViewModel::toggleBookmarkCurrentPage,
                            onDeleteHistory = browserViewModel::deleteHistoryEntry,
                            onSwitchProfile = { browserViewModel.switchProfile(it, openBrowser = true) },
                            onNavigateDestination = browserViewModel::navigateTo
                        )

                        AppDestination.PROFILES -> ProfilesScreen(
                            profiles = profiles,
                            activeProfileId = activeProfile?.id,
                            tabsByProfile = tabsByProfile,
                            isSyncingTimezones = isSyncingTimezones,
                            timezoneSyncProgress = timezoneSyncProgress,
                            onSwitchProfile = { browserViewModel.switchProfile(it, openBrowser = true) },
                            onOpenNewTab = browserViewModel::openNewTabInProfile,
                            onSaveProfile = browserViewModel::saveProfile,
                            onDuplicateProfile = browserViewModel::duplicateProfile,
                            onDeleteProfile = browserViewModel::deleteProfile,
                            onBulkCreateProfiles = browserViewModel::bulkCreateProfiles,
                            onBulkDeleteProfiles = browserViewModel::bulkDeleteProfiles,
                            onSyncTimezonesViaIp = browserViewModel::setTimezoneViaIpForProfiles
                        )

                        AppDestination.SHIELD -> ShieldScreen(
                            activeProfile = activeProfile,
                            blockedLog = blockedLog,
                            connectionCheckState = connectionCheckState,
                            buildDiagnostics = browserViewModel::buildExposureDiagnostics,
                            onUpdateProfile = browserViewModel::updateActiveProfileSetting,
                            onCheckConnection = { browserViewModel.checkConnectionInfo(isManualRefresh = true) },
                            onApplySuggestedLanguage = browserViewModel::applySuggestedLanguage,
                            onClearBlockedLog = browserViewModel::clearBlockedLog,
                            onCopiedNotice = browserViewModel::showNotice
                        )

                        AppDestination.PROFILE -> ProfileAccountScreen(
                            deviceId = deviceId,
                            currentAccount = (accountState as? CloudAccountState.Ready)?.account,
                            isAdmin = cloudViewModel.isAdmin,
                            allAccounts = cloudAccounts,
                            accessKeys = accessKeys,
                            emergencyNotice = emergencyNotice,
                            isWorking = isWorking,
                            activeProfile = activeProfile,
                            bookmarks = bookmarks,
                            history = history,
                            onSignOut = onSignOut,
                            onAdminUpdateStatus = cloudViewModel::adminSetStatus,
                            onAdminDeleteAccount = cloudViewModel::adminDeleteAccount,
                            onAdminGenerateKeys = cloudViewModel::adminGenerateKeys,
                            onAdminDeleteKey = cloudViewModel::adminDeleteKey,
                            onAdminPublishNotice = cloudViewModel::adminPublishEmergencyNotice,
                            onAdminClearNotice = cloudViewModel::adminClearEmergencyNotice,
                            onNotice = browserViewModel::showNotice,
                            onOpenUrl = browserViewModel::submitUrlOrQuery,
                            onDeleteBookmark = browserViewModel::deleteBookmark,
                            onDeleteHistory = browserViewModel::deleteHistoryEntry,
                            onWipeSession = browserViewModel::wipeActiveProfileSession
                        )
                    }

                        if (isSwitchingProfile) {
                            LinearProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopCenter)
                            )
                        }
                    }
                }
            }
        }
    }
}
