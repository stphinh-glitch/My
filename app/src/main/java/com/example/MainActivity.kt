package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Language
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppDestination
import com.example.ui.screens.AccessGateScreen
import com.example.ui.screens.AccessGateStore
import com.example.ui.screens.BrowserScreen
import com.example.ui.screens.ProfilesScreen
import com.example.ui.screens.ShieldScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.VelaBrowserTheme
import com.example.viewmodel.BrowserViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: BrowserViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            VelaBrowserTheme(darkTheme = true) {
                var isUnlocked by remember { mutableStateOf(AccessGateStore.isUnlocked(this)) }
                if (isUnlocked) {
                    VelaBrowserApp(viewModel = viewModel)
                } else {
                    AccessGateScreen(
                        onUnlocked = {
                            AccessGateStore.markUnlocked(this)
                            isUnlocked = true
                        },
                        onDeniedExit = {
                            Toast.makeText(this, "Invalid access code", Toast.LENGTH_SHORT).show()
                            finishAffinity()
                        }
                    )
                }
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
private fun VelaBrowserApp(viewModel: BrowserViewModel) {
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val activeProfileId by viewModel.activeProfileId.collectAsStateWithLifecycle()
    val activeDestination by viewModel.activeDestination.collectAsStateWithLifecycle()
    val tabsByProfile by viewModel.tabsByProfile.collectAsStateWithLifecycle()
    val activeTabIdByProfile by viewModel.activeTabIdByProfile.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val blockedLog by viewModel.blockedLog.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val isSwitchingProfile by viewModel.isSwitchingProfile.collectAsStateWithLifecycle()
    val pendingLoadUrl by viewModel.pendingLoadUrl.collectAsStateWithLifecycle()
    val sessionNonce by viewModel.sessionNonce.collectAsStateWithLifecycle()
    val connectionCheckState by viewModel.connectionCheckState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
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

    // Back navigation returns from secondary screens to Browser home
    BackHandler(enabled = activeDestination != AppDestination.BROWSER) {
        viewModel.navigateTo(AppDestination.BROWSER)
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
                labelRes = R.string.nav_profiles,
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
                destination = AppDestination.VAULT,
                labelRes = R.string.nav_vault,
                selectedIcon = Icons.Rounded.FolderCopy,
                unselectedIcon = Icons.Outlined.FolderCopy,
                testTag = "nav_vault"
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
                                onClick = { viewModel.navigateTo(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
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
                                onClick = { viewModel.navigateTo(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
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

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (activeDestination) {
                        AppDestination.BROWSER -> BrowserScreen(
                            activeProfile = activeProfile,
                            profiles = profiles,
                            currentTab = currentTab,
                            profileTabs = profileTabs,
                            bookmarks = bookmarks,
                            defaultUserAgent = viewModel.defaultUserAgent,
                            sessionNonce = sessionNonce,
                            pendingLoadUrl = pendingLoadUrl,
                            onConsumePendingLoad = viewModel::consumePendingLoadUrl,
                            onAttachWebView = viewModel::attachWebView,
                            onSubmitUrl = viewModel::submitUrlOrQuery,
                            onPageStarted = viewModel::onPageStarted,
                            onPageProgress = viewModel::onPageProgress,
                            onPageFinished = viewModel::onPageFinished,
                            onTrackerBlocked = viewModel::onTrackerBlocked,
                            onGoHome = viewModel::goHome,
                            onCreateNewTab = { viewModel.createNewTab() },
                            onSelectTab = viewModel::selectTab,
                            onCloseTab = viewModel::closeTab,
                            onToggleBookmark = viewModel::toggleBookmarkCurrentPage,
                            onSwitchProfile = { viewModel.switchProfile(it, openBrowser = true) },
                            onNavigateDestination = viewModel::navigateTo
                        )

                        AppDestination.PROFILES -> ProfilesScreen(
                            profiles = profiles,
                            activeProfileId = activeProfile?.id,
                            onSwitchProfile = { viewModel.switchProfile(it, openBrowser = true) },
                            onSaveProfile = viewModel::saveProfile,
                            onDuplicateProfile = viewModel::duplicateProfile,
                            onDeleteProfile = viewModel::deleteProfile,
                            onBulkCreateProfiles = viewModel::bulkCreateProfiles
                        )

                        AppDestination.SHIELD -> ShieldScreen(
                            activeProfile = activeProfile,
                            blockedLog = blockedLog,
                            connectionCheckState = connectionCheckState,
                            buildDiagnostics = viewModel::buildExposureDiagnostics,
                            onUpdateProfile = viewModel::updateActiveProfileSetting,
                            onCheckConnection = viewModel::checkConnectionInfo,
                            onApplySuggestedLanguage = viewModel::applySuggestedLanguage,
                            onClearBlockedLog = viewModel::clearBlockedLog,
                            onCopiedNotice = viewModel::showNotice
                        )

                        AppDestination.VAULT -> VaultScreen(
                            activeProfile = activeProfile,
                            bookmarks = bookmarks,
                            history = history,
                            onOpenUrl = viewModel::submitUrlOrQuery,
                            onDeleteBookmark = viewModel::deleteBookmark,
                            onDeleteHistory = viewModel::deleteHistoryEntry,
                            onWipeSession = viewModel::wipeActiveProfileSession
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
