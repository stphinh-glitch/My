package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.ViewGroup
import android.webkit.GeolocationPermissions
import android.webkit.HttpAuthHandler
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.BookmarkEntity
import com.example.data.local.BrowserProfileEntity
import com.example.data.local.HistoryEntryEntity
import com.example.data.model.AppDestination
import com.example.data.model.BrowserTab
import com.example.data.model.ProfileAccent
import com.example.data.model.UserAgentPreset
import com.example.privacy.TrackerBlocklist
import com.example.privacy.UrlSanitizer
import com.example.privacy.WebPrivacyEngine
import com.example.ui.components.MetricStatCard
import com.example.ui.components.ProfileMonogramBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VelaAmber
import com.example.ui.theme.VelaCyan
import com.example.ui.theme.VelaObsidian
import com.example.ui.theme.VelaRose
import com.example.ui.theme.VelaTeal
import java.io.ByteArrayInputStream
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    activeProfile: BrowserProfileEntity?,
    profiles: List<BrowserProfileEntity>,
    currentTab: BrowserTab?,
    profileTabs: List<BrowserTab>,
    bookmarks: List<BookmarkEntity>,
    history: List<HistoryEntryEntity> = emptyList(),
    defaultUserAgent: String,
    sessionNonce: Long,
    pendingLoadUrl: String?,
    onConsumePendingLoad: () -> Unit,
    onAttachWebView: (WebView?) -> Unit,
    onSubmitUrl: (String) -> Unit,
    onPageStarted: (String, Boolean, Boolean, Long?, String?) -> Unit,
    onPageProgress: (Int, Long?, String?) -> Unit,
    onPageFinished: (String, String, Boolean, Boolean, Long?, String?) -> Unit,
    onTrackerBlocked: (String, String, String, Long?, String?) -> Unit,
    onGoHome: () -> Unit,
    onCreateNewTab: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onToggleBookmark: () -> Unit,
    onDeleteHistory: (Long) -> Unit = {},
    onSwitchProfile: (Long) -> Unit,
    onNavigateDestination: (AppDestination) -> Unit
) {
    val focusManager = LocalFocusManager.current
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var addressText by remember(currentTab?.id, currentTab?.url) {
        mutableStateOf(currentTab?.url.orEmpty())
    }
    var isAddressFocused by remember { mutableStateOf(false) }
    var showTabsSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showQuickSwitchSheet by remember { mutableStateOf(false) }

    val activeUrl = currentTab?.url.orEmpty()
    val showWebContent = activeUrl.isNotBlank()
    val isBookmarked = remember(bookmarks, activeUrl) {
        activeUrl.isNotBlank() && bookmarks.any { it.url == activeUrl }
    }
    val profileAccent = remember(activeProfile?.accentHex) {
        ProfileAccent.fromHex(activeProfile?.accentHex ?: ProfileAccent.TEAL.hex).color
    }

    // Track safe UI navigation callbacks without crashing on dead/destroyed WebViews
    var webErrorMessage by remember(activeUrl) { mutableStateOf<String?>(null) }
    var webRendererDied by remember { mutableStateOf(false) }
    var webRecreateNonce by remember { mutableStateOf(0) }

    // Intercept system back button to navigate WebView back first
    BackHandler(enabled = showWebContent) {
        val wv = webViewInstance
        val handled = runCatching {
            if (wv != null && wv.canGoBack()) {
                wv.goBack()
                true
            } else {
                false
            }
        }.getOrDefault(false)
        if (!handled) {
            onGoHome()
        }
    }

    LaunchedEffect(pendingLoadUrl, webViewInstance, activeProfile?.id) {
        val url = pendingLoadUrl ?: return@LaunchedEffect
        val wv = webViewInstance
        val profile = activeProfile
        if (wv != null && profile != null) {
            if (webRendererDied) {
                webRendererDied = false
                webErrorMessage = null
                webRecreateNonce++
                return@LaunchedEffect
            }
            webErrorMessage = null
            onConsumePendingLoad()
            runCatching {
                WebPrivacyEngine.applyProfileSettings(wv, profile, defaultUserAgent)
                val headers = WebPrivacyEngine.buildPrivacyHeaders(profile)
                if (headers.isNotEmpty()) {
                    wv.loadUrl(url, headers)
                } else {
                    wv.loadUrl(url)
                }
            }.onFailure { err ->
                webErrorMessage = err.localizedMessage ?: "Unable to open this page."
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sleek Omnibox Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Quick Profile Switcher Pill Button
                    Surface(
                        onClick = { showQuickSwitchSheet = true },
                        shape = CircleShape,
                        color = profileAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, profileAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("omnibox_profile_button")
                    ) {
                        Box(
                            modifier = Modifier.size(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = activeProfile?.name?.firstOrNull()?.uppercase() ?: "V",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = profileAccent
                            )
                        }
                    }

                    // Address Bar Input
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (isAddressFocused) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    !showWebContent -> Icons.Rounded.Search
                                    currentTab?.isSecure == true -> Icons.Rounded.Lock
                                    else -> Icons.Outlined.LockOpen
                                },
                                contentDescription = if (currentTab?.isSecure == true) {
                                    stringResource(R.string.cd_ssl_secure)
                                } else {
                                    stringResource(R.string.cd_ssl_insecure)
                                },
                                tint = when {
                                    !showWebContent -> MaterialTheme.colorScheme.onSurfaceVariant
                                    currentTab?.isSecure == true -> VelaTeal
                                    else -> VelaAmber
                                },
                                modifier = Modifier.size(16.dp)
                            )

                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (addressText.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.search_or_url_hint),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = addressText,
                                    onValueChange = { addressText = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontFamily = if (addressText.startsWith("http")) JetBrainsMonoFontFamily
                                        else MaterialTheme.typography.bodyMedium.fontFamily
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
                                        imeAction = ImeAction.Go
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onGo = {
                                            focusManager.clearFocus()
                                            onSubmitUrl(addressText)
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { isAddressFocused = it.isFocused }
                                        .testTag("address_bar_input")
                                )
                            }

                            if (isAddressFocused && addressText.isNotEmpty()) {
                                IconButton(
                                    onClick = { addressText = "" },
                                    modifier = Modifier.testTag("clear_address_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_clear_search),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else if (showWebContent) {
                                IconButton(
                                    onClick = {
                                        webErrorMessage = null
                                        runCatching {
                                            if (currentTab?.isLoading == true) {
                                                webViewInstance?.stopLoading()
                                            } else {
                                                webViewInstance?.reload()
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("reload_button")
                                ) {
                                    Icon(
                                        imageVector = if (currentTab?.isLoading == true) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                        contentDescription = if (currentTab?.isLoading == true) {
                                            stringResource(R.string.cd_stop)
                                        } else {
                                            stringResource(R.string.cd_reload)
                                        },
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Live Privacy Shield Pill
                    IconButton(
                        onClick = { onNavigateDestination(AppDestination.SHIELD) },
                        modifier = Modifier.testTag("omnibox_shield_button")
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = stringResource(R.string.cd_shield),
                                tint = if (activeProfile?.blockTrackers == true) VelaTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            val count = currentTab?.blockedCount ?: 0
                            if (count > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(15.dp)
                                        .clip(CircleShape)
                                        .background(VelaRose),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (count > 9) "9+" else count.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = showWebContent && currentTab?.isLoading == true) {
                    LinearProgressIndicator(
                        progress = { ((currentTab?.progress ?: 10).coerceIn(5, 100)) / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Always-visible Per-Profile Tab Strip with 1-tap + New Tab
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(profileTabs, key = { it.id }) { tab ->
                            val isSelected = tab.id == currentTab?.id
                            val tabLabel = when {
                                tab.title.isNotBlank() && tab.title != "New Tab" -> tab.title
                                tab.url.isNotBlank() -> UrlSanitizer.extractHostDisplay(tab.url)
                                else -> "New Tab"
                            }
                            Surface(
                                onClick = { onSelectTab(tab.id) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) profileAccent.copy(alpha = 0.18f)
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isSelected) profileAccent.copy(alpha = 0.65f)
                                    else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("tab_strip_item_${tab.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(
                                        start = 10.dp,
                                        end = if (profileTabs.size > 1) 4.dp else 10.dp,
                                        top = 6.dp,
                                        bottom = 6.dp
                                    ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = tabLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(if (tabLabel.length > 14) 96.dp else androidx.compose.ui.unit.Dp.Unspecified)
                                    )
                                    if (profileTabs.size > 1) {
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .clickable { onCloseTab(tab.id) }
                                                .testTag("tab_strip_close_${tab.id}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = stringResource(R.string.cd_close_tab),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Surface(
                        onClick = onCreateNewTab,
                        shape = RoundedCornerShape(10.dp),
                        color = profileAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, profileAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("tab_strip_new_tab_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.cd_new_tab),
                                tint = profileAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Tab",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = profileAccent
                            )
                        }
                    }
                }
            }
        }

        // Main Browser Viewport or New Tab Dashboard
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Isolate WebView history per (profile, tab) so switching tabs never mixes Back stacks
            if (showWebContent) {
                Box(modifier = Modifier.fillMaxSize()) {
                    key(activeProfile?.id, currentTab?.id, sessionNonce, webRecreateNonce) {
                        val ownerProfileId = activeProfile?.id
                        val ownerTabId = currentTab?.id
                        ChromiumWebViewHost(
                            activeProfile = activeProfile,
                            defaultUserAgent = defaultUserAgent,
                            initialUrl = activeUrl,
                            onWebViewReady = { wv ->
                                webRendererDied = false
                                webViewInstance = wv
                                onAttachWebView(wv)
                            },
                            onInitialUrlLoaded = {
                                onConsumePendingLoad()
                            },
                            onWebViewDisposed = {
                                webViewInstance = null
                                onAttachWebView(null)
                            },
                            onPageStarted = { url, canBack, canFwd ->
                                webErrorMessage = null
                                onPageStarted(url, canBack, canFwd, ownerProfileId, ownerTabId)
                            },
                            onPageProgress = { progress ->
                                onPageProgress(progress, ownerProfileId, ownerTabId)
                            },
                            onPageFinished = { url, title, canBack, canFwd ->
                                onPageFinished(url, title, canBack, canFwd, ownerProfileId, ownerTabId)
                            },
                            onTrackerBlocked = { host, category, pageUrl ->
                                onTrackerBlocked(host, category, pageUrl, ownerProfileId, ownerTabId)
                            },
                            onLoadError = { message ->
                                webErrorMessage = message
                            },
                            onRendererGone = { message ->
                                webRendererDied = true
                                webErrorMessage = message
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    val errText = webErrorMessage
                    if (errText != null) {
                        WebErrorOverlay(
                            url = activeUrl,
                            message = errText,
                            onRetry = {
                                webErrorMessage = null
                                if (webRendererDied || webViewInstance == null) {
                                    webRendererDied = false
                                    webRecreateNonce++
                                } else {
                                    runCatching { webViewInstance?.reload() }
                                        .onFailure {
                                            webRendererDied = false
                                            webRecreateNonce++
                                        }
                                }
                            },
                            onGoHome = {
                                webErrorMessage = null
                                webRendererDied = false
                                onGoHome()
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            } else {
                NewTabDashboard(
                    activeProfile = activeProfile,
                    profilesCount = profiles.size,
                    bookmarks = bookmarks,
                    onSearchSubmit = { onSubmitUrl(it) },
                    onOpenUrl = { onSubmitUrl(it) },
                    onOpenProfiles = { onNavigateDestination(AppDestination.PROFILES) },
                    onOpenShield = { onNavigateDestination(AppDestination.SHIELD) }
                )
            }
        }

        // Bottom Browser Control Bar (visible when browsing or managing tabs)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        enabled = showWebContent && currentTab?.canGoBack == true,
                        onClick = {
                            webErrorMessage = null
                            runCatching { webViewInstance?.goBack() }
                        },
                        modifier = Modifier.testTag("browser_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                    IconButton(
                        enabled = showWebContent && currentTab?.canGoForward == true,
                        onClick = {
                            webErrorMessage = null
                            runCatching { webViewInstance?.goForward() }
                        },
                        modifier = Modifier.testTag("browser_forward_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = stringResource(R.string.cd_forward)
                        )
                    }
                    IconButton(
                        onClick = onGoHome,
                        modifier = Modifier.testTag("browser_home_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Home,
                            contentDescription = stringResource(R.string.cd_home),
                            tint = if (!showWebContent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        enabled = showWebContent,
                        onClick = onToggleBookmark,
                        modifier = Modifier.testTag("browser_bookmark_button")
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = stringResource(R.string.cd_bookmark),
                            tint = if (isBookmarked) VelaTeal else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { showHistorySheet = true },
                        modifier = Modifier.testTag("browser_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = stringResource(R.string.tab_history),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { showTabsSheet = true },
                        modifier = Modifier.testTag("browser_tabs_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = profileTabs.size.coerceAtLeast(1).toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }

    // Per-Profile History Sheet
    if (showHistorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "${activeProfile?.name ?: "Profile"} History (${history.size})",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    IconButton(onClick = { showHistorySheet = false }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close history")
                    }
                }

                if (history.isEmpty()) {
                    Text(
                        text = stringResource(R.string.empty_history_tip),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 18.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(history, key = { "browser_hist_${it.id}" }) { entry ->
                            val timeLabel = remember(entry.visitedAt) {
                                DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(entry.visitedAt))
                            }
                            Surface(
                                onClick = {
                                    showHistorySheet = false
                                    onSubmitUrl(entry.url)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${UrlSanitizer.extractHostDisplay(entry.url)} • $timeLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteHistory(entry.id) },
                                        modifier = Modifier.testTag("delete_browser_history_${entry.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Delete,
                                            contentDescription = stringResource(R.string.cd_delete_item),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Tabs Switcher Sheet
    if (showTabsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showTabsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Layers, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "${activeProfile?.name ?: "Profile"} Tabs",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    TextButton(
                        onClick = {
                            onCreateNewTab()
                            showTabsSheet = false
                        },
                        modifier = Modifier.testTag("sheet_new_tab_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_new_tab))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Tab")
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(profileTabs, key = { it.id }) { tab ->
                        val isSelected = tab.id == currentTab?.id
                        Surface(
                            onClick = {
                                onSelectTab(tab.id)
                                showTabsSheet = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Language,
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tab.title.ifBlank { stringResource(R.string.new_tab_title) },
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (tab.url.isBlank()) "Start Dashboard" else UrlSanitizer.extractHostDisplay(tab.url),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onCloseTab(tab.id) },
                                    modifier = Modifier.testTag("close_tab_${tab.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_close_tab),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Quick Profile Switcher Sheet
    if (showQuickSwitchSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showQuickSwitchSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Switch Profile", style = MaterialTheme.typography.titleLarge)
                    }
                    TextButton(
                        onClick = {
                            showQuickSwitchSheet = false
                            onNavigateDestination(AppDestination.PROFILES)
                        }
                    ) {
                        Text("Manage")
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(profiles, key = { it.id }) { profile ->
                        val isCurrent = profile.id == activeProfile?.id
                        val accent = ProfileAccent.fromHex(profile.accentHex).color
                        Surface(
                            onClick = {
                                showQuickSwitchSheet = false
                                onSwitchProfile(profile.id)
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isCurrent) accent.copy(alpha = 0.12f)
                            else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                1.dp,
                                if (isCurrent) accent.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ProfileMonogramBadge(name = profile.name, accentColor = accent)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = UserAgentPreset.fromId(profile.userAgentPresetId).shortLabel +
                                            " • ${profile.activeShieldCount} shields",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isCurrent) {
                                    StatusPill(text = stringResource(R.string.active_badge), color = accent)
                                } else if (profile.ephemeralSession) {
                                    StatusPill(text = stringResource(R.string.ephemeral_badge), color = VelaRose)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun ChromiumWebViewHost(
    activeProfile: BrowserProfileEntity?,
    defaultUserAgent: String,
    initialUrl: String,
    onWebViewReady: (WebView) -> Unit,
    onInitialUrlLoaded: () -> Unit,
    onWebViewDisposed: () -> Unit,
    onPageStarted: (String, Boolean, Boolean) -> Unit,
    onPageProgress: (Int) -> Unit,
    onPageFinished: (String, String, Boolean, Boolean) -> Unit,
    onTrackerBlocked: (String, String, String) -> Unit,
    onLoadError: (String) -> Unit,
    onRendererGone: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestProfile by rememberUpdatedState(activeProfile)
    val latestOnTrackerBlocked by rememberUpdatedState(onTrackerBlocked)
    val latestOnLoadError by rememberUpdatedState(onLoadError)
    val latestOnRendererGone by rememberUpdatedState(onRendererGone)
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val stateHolder = remember { WebViewRuntimeState() }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            val created = runCatching { WebView(context) }.getOrNull()
            if (created == null) {
                mainHandler.post {
                    latestOnLoadError("Browser engine is temporarily unavailable or updating on this device.")
                }
                return@AndroidView android.widget.FrameLayout(context)
            }

            created.apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.parseColor("#0B1016"))
                stateHolder.isDestroyed = false
                stateHolder.lastMainFrameUrl = initialUrl
                stateHolder.upgradedHosts.clear()

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        if (stateHolder.isDestroyed || view == null || request == null) return true
                        val url = request.url?.toString() ?: return true
                        if (!UrlSanitizer.isSafeWebUrl(url)) {
                            return true // Block non-http(s) schemes safely
                        }
                        val profile = latestProfile
                        val host = request.url?.host?.lowercase().orEmpty()
                        if (profile != null &&
                            profile.httpsOnly &&
                            url.startsWith("http://", ignoreCase = true) &&
                            host.isNotEmpty() &&
                            stateHolder.upgradedHosts.add(host)
                        ) {
                            val upgraded = "https://" + url.substring(7)
                            val headers = WebPrivacyEngine.buildPrivacyHeaders(profile)
                            runCatching {
                                if (headers.isNotEmpty()) view.loadUrl(upgraded, headers)
                                else view.loadUrl(upgraded)
                            }
                            return true
                        }
                        return false
                    }

                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        // CRITICAL: Runs on Chromium's background thread — NEVER call any WebView method here!
                        if (stateHolder.isDestroyed) return null
                        val profile = latestProfile ?: return null
                        if (!profile.blockTrackers || request == null || request.isForMainFrame) {
                            return null
                        }
                        val host = runCatching { request.url?.host }.getOrNull() ?: return null
                        val category = TrackerBlocklist.matchHost(host) ?: return null
                        val currentPage = stateHolder.lastMainFrameUrl
                        mainHandler.post {
                            if (!stateHolder.isDestroyed) {
                                latestOnTrackerBlocked(host, category, currentPage)
                            }
                        }
                        return WebResourceResponse(
                            "text/plain",
                            "UTF-8",
                            ByteArrayInputStream(ByteArray(0))
                        )
                    }

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        if (stateHolder.isDestroyed || view == null || url == null) return
                        stateHolder.lastMainFrameUrl = url
                        stateHolder.authRetryCounts.clear()
                        runCatching {
                            onPageStarted(url, view.canGoBack(), view.canGoForward())
                        }
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        if (stateHolder.isDestroyed || view == null || url == null) return
                        stateHolder.lastMainFrameUrl = url
                        runCatching {
                            onPageFinished(
                                url,
                                view.title.orEmpty(),
                                view.canGoBack(),
                                view.canGoForward()
                            )
                        }
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        super.onReceivedError(view, request, error)
                        if (stateHolder.isDestroyed || request?.isForMainFrame != true) return
                        val description = runCatching { error?.description?.toString() }.getOrNull().orEmpty()
                        if (description.contains("ERR_ABORTED", ignoreCase = true)) return
                        mainHandler.post {
                            if (!stateHolder.isDestroyed) {
                                latestOnLoadError(description.ifBlank { "Failed to load this webpage." })
                            }
                        }
                    }

                    override fun onReceivedHttpAuthRequest(
                        view: WebView?,
                        handler: HttpAuthHandler?,
                        host: String?,
                        realm: String?
                    ) {
                        val proxy = WebPrivacyEngine.activeParsedProxy
                        if (proxy != null && proxy.hasAuth && handler != null) {
                            val key = "${host.orEmpty()}:${realm.orEmpty()}"
                            val attempts = (stateHolder.authRetryCounts[key] ?: 0) + 1
                            stateHolder.authRetryCounts[key] = attempts
                            if (attempts <= 2) {
                                handler.proceed(proxy.username, proxy.password)
                                return
                            }
                            handler.cancel()
                            if (!stateHolder.isDestroyed) {
                                mainHandler.post {
                                    if (!stateHolder.isDestroyed) {
                                        latestOnLoadError(
                                            "Proxy authentication failed for ${proxy.host}:${proxy.port}. Verify username and password."
                                        )
                                    }
                                }
                            }
                            return
                        }
                        super.onReceivedHttpAuthRequest(view, handler, host, realm)
                    }

                    override fun onReceivedSslError(
                        view: WebView?,
                        handler: SslErrorHandler?,
                        error: SslError?
                    ) {
                        handler?.cancel()
                        if (stateHolder.isDestroyed) return
                        mainHandler.post {
                            if (!stateHolder.isDestroyed) {
                                latestOnLoadError("Blocked insecure SSL certificate for this site.")
                            }
                        }
                    }

                    override fun onRenderProcessGone(
                        view: WebView?,
                        detail: RenderProcessGoneDetail?
                    ): Boolean {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            stateHolder.isDestroyed = true
                            mainHandler.post {
                                latestOnRendererGone("Renderer stopped unexpectedly. Tap Retry to reload.")
                            }
                            return true // Prevent app crash when WebView renderer stops
                        }
                        return super.onRenderProcessGone(view, detail)
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        if (!stateHolder.isDestroyed) {
                            onPageProgress(newProgress)
                        }
                    }

                    override fun onGeolocationPermissionsShowPrompt(
                        origin: String?,
                        callback: GeolocationPermissions.Callback?
                    ) {
                        val deny = latestProfile?.denyDevicePermissions ?: true
                        callback?.invoke(origin, !deny, false)
                    }

                    override fun onPermissionRequest(request: PermissionRequest?) {
                        if (latestProfile?.denyDevicePermissions != false) {
                            runCatching { request?.deny() }
                        } else {
                            super.onPermissionRequest(request)
                        }
                    }
                }

                activeProfile?.let { profile ->
                    stateHolder.lastSettingsKey = profileSettingsKey(profile)
                    WebPrivacyEngine.applyProfileSettings(this, profile, defaultUserAgent)
                }
                onWebViewReady(this)
                if (initialUrl.isNotBlank()) {
                    onInitialUrlLoaded()
                    val headers = activeProfile?.let { WebPrivacyEngine.buildPrivacyHeaders(it) }.orEmpty()
                    runCatching {
                        if (headers.isNotEmpty()) loadUrl(initialUrl, headers) else loadUrl(initialUrl)
                    }.onFailure { err ->
                        latestOnLoadError(err.localizedMessage ?: "Failed to load URL.")
                    }
                }
            }
        },
        update = { view ->
            val webView = view as? WebView ?: return@AndroidView
            if (stateHolder.isDestroyed) return@AndroidView
            val profile = activeProfile ?: return@AndroidView
            val key = profileSettingsKey(profile)
            if (stateHolder.lastSettingsKey != key) {
                stateHolder.lastSettingsKey = key
                WebPrivacyEngine.applyProfileSettings(webView, profile, defaultUserAgent)
            }
        },
        onRelease = { view ->
            stateHolder.isDestroyed = true
            mainHandler.removeCallbacksAndMessages(null)
            onWebViewDisposed()
            val webView = view as? WebView ?: return@AndroidView
            runCatching {
                webView.stopLoading()
                webView.webChromeClient = null
                webView.webViewClient = WebViewClient()
                webView.removeAllViews()
                webView.destroy()
            }
        }
    )
}

private class WebViewRuntimeState {
    @Volatile var isDestroyed: Boolean = false
    @Volatile var lastMainFrameUrl: String = ""
    var lastSettingsKey: String = ""
    val upgradedHosts: MutableSet<String> = mutableSetOf()
    val authRetryCounts: MutableMap<String, Int> = mutableMapOf()
}

private fun profileSettingsKey(profile: BrowserProfileEntity): String = listOf(
    profile.id,
    profile.userAgentPresetId,
    profile.customUserAgent,
    profile.acceptLanguage,
    profile.proxyServer,
    profile.blockThirdPartyCookies,
    profile.httpsOnly,
    profile.javaScriptEnabled,
    profile.blockPopups,
    profile.denyDevicePermissions,
    profile.safeBrowsingEnabled,
    profile.ephemeralSession
).joinToString("|")

@Composable
private fun WebErrorOverlay(
    url: String,
    message: String,
    onRetry: () -> Unit,
    onGoHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(VelaAmber.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = VelaAmber,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Could not load page",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (url.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = UrlSanitizer.extractHostDisplay(url),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(
                    onClick = onGoHome,
                    modifier = Modifier.testTag("error_home_button")
                ) {
                    Text("Home")
                }
                Button(
                    onClick = onRetry,
                    modifier = Modifier.testTag("error_retry_button")
                ) {
                    Text("Retry")
                }
            }
        }
    }
}

@Composable
private fun NewTabDashboard(
    activeProfile: BrowserProfileEntity?,
    profilesCount: Int,
    bookmarks: List<BookmarkEntity>,
    onSearchSubmit: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenShield: () -> Unit
) {
    val accent = ProfileAccent.fromHex(activeProfile?.accentHex ?: ProfileAccent.TEAL.hex).color
    var homeQuery by remember { mutableStateOf("") }
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_privacy_hero_1798313054872)
    } else {
        null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Banner Card with generated artwork
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = VelaObsidian,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                ) {
                    AsyncImage(
                        model = R.drawable.img_privacy_hero_1798313054872,
                        contentDescription = stringResource(R.string.cd_hero_banner),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        VelaObsidian.copy(alpha = 0.94f),
                                        VelaObsidian.copy(alpha = 0.72f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatusPill(
                            text = stringResource(R.string.hero_badge),
                            color = VelaTeal,
                            icon = Icons.Rounded.Shield
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.hero_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                modifier = Modifier.fillMaxWidth(0.78f)
                            )
                            Text(
                                text = stringResource(R.string.hero_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.fillMaxWidth(0.76f)
                            )
                        }
                    }
                }
            }
        }

        // Inline Private Search Bar
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (homeQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_or_url_hint),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BasicTextField(
                            value = homeQuery,
                            onValueChange = { homeQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    if (homeQuery.isNotBlank()) {
                                        onSearchSubmit(homeQuery)
                                        homeQuery = ""
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_search_input")
                        )
                    }
                }
            }
        }

        // Active Profile Strip
        item {
            Surface(
                onClick = onOpenProfiles,
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_active_profile_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProfileMonogramBadge(
                        name = activeProfile?.name ?: "Personal",
                        accentColor = accent,
                        size = 44.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.active_profile_label).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                        Text(
                            text = activeProfile?.name ?: "Loading...",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = UserAgentPreset.fromId(activeProfile?.userAgentPresetId ?: "").label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (activeProfile?.ephemeralSession == true) {
                        StatusPill(text = stringResource(R.string.ephemeral_badge), color = VelaRose)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = "Switch profile",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Live Privacy Metrics
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricStatCard(
                    label = stringResource(R.string.trackers_blocked_label),
                    value = (activeProfile?.totalTrackersBlocked ?: 0).toString(),
                    icon = Icons.Rounded.Shield,
                    accent = VelaTeal,
                    modifier = Modifier.weight(1f).clickable { onOpenShield() }
                )
                MetricStatCard(
                    label = stringResource(R.string.shields_active_label),
                    value = "${activeProfile?.activeShieldCount ?: 0}/8",
                    icon = Icons.Rounded.Lock,
                    accent = VelaCyan,
                    modifier = Modifier.weight(1f).clickable { onOpenShield() }
                )
                MetricStatCard(
                    label = stringResource(R.string.profiles_count_label),
                    value = profilesCount.toString(),
                    icon = Icons.Rounded.Groups,
                    accent = accent,
                    modifier = Modifier.weight(1f).clickable { onOpenProfiles() }
                )
            }
        }
    }
}
