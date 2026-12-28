package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BrowserProfileEntity
import com.example.data.model.BlockedRequestEntry
import com.example.data.model.DiagnosticStatus
import com.example.data.model.ExposureDiagnosticItem
import com.example.data.model.ProfileAccent
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ScopeNoticeCard
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import com.example.privacy.ConnectionCheckState
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VelaAmber
import com.example.ui.theme.VelaCyan
import com.example.ui.theme.VelaRose
import com.example.ui.theme.VelaTeal

@Composable
fun ShieldScreen(
    activeProfile: BrowserProfileEntity?,
    blockedLog: List<BlockedRequestEntry>,
    connectionCheckState: ConnectionCheckState,
    buildDiagnostics: (BrowserProfileEntity, String) -> List<ExposureDiagnosticItem>,
    onUpdateProfile: ((BrowserProfileEntity) -> BrowserProfileEntity) -> Unit,
    onCheckConnection: () -> Unit,
    onApplySuggestedLanguage: (String) -> Unit,
    onClearBlockedLog: () -> Unit,
    onCopiedNotice: (String) -> Unit
) {
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        if (connectionCheckState is ConnectionCheckState.Idle) {
            onCheckConnection()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val viewportLabel = "${maxWidth.value.toInt()}×${maxHeight.value.toInt()} dp"
        val profile = activeProfile
        val diagnostics = remember(profile, viewportLabel) {
            if (profile != null) buildDiagnostics(profile, viewportLabel) else emptyList()
        }
        val accent = ProfileAccent.fromHex(profile?.accentHex ?: ProfileAccent.TEAL.hex).color

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.shield_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.shield_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (profile != null) {
                // Hero Status Summary
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${profile.name} Shield",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${profile.activeShieldCount} of 8 protections active • ${profile.totalTrackersBlocked} trackers blocked total",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Read-Only IP & Timezone Diagnostic Check
                item {
                    ConnectionTimezoneCard(
                        state = connectionCheckState,
                        onCheck = onCheckConnection,
                        onApplyLanguage = onApplySuggestedLanguage
                    )
                }

                // Interactive Protection Controls
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            ShieldSwitchRow(
                                title = "Block Trackers & Analytics",
                                subtitle = "Intercept known ad, telemetry & pixel domains",
                                checked = profile.blockTrackers,
                                testTag = "shield_toggle_trackers"
                            ) { enabled -> onUpdateProfile { it.copy(blockTrackers = enabled) } }
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                            ShieldSwitchRow(
                                title = "Block Third-Party Cookies",
                                subtitle = "Prevent cross-site cookie tracking",
                                checked = profile.blockThirdPartyCookies,
                                testTag = "shield_toggle_cookies"
                            ) { enabled -> onUpdateProfile { it.copy(blockThirdPartyCookies = enabled) } }
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                            ShieldSwitchRow(
                                title = "HTTPS-Only Mode",
                                subtitle = "Upgrade HTTP URLs & block mixed content",
                                checked = profile.httpsOnly,
                                testTag = "shield_toggle_https"
                            ) { enabled -> onUpdateProfile { it.copy(httpsOnly = enabled) } }
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                            ShieldSwitchRow(
                                title = "Do Not Track (DNT: 1)",
                                subtitle = "Request sites not to track your session",
                                checked = profile.sendDoNotTrack,
                                testTag = "shield_toggle_dnt"
                            ) { enabled -> onUpdateProfile { it.copy(sendDoNotTrack = enabled) } }
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                            ShieldSwitchRow(
                                title = "Global Privacy Control (GPC)",
                                subtitle = "Send Sec-GPC: 1 opt-out header",
                                checked = profile.sendGpc,
                                testTag = "shield_toggle_gpc"
                            ) { enabled -> onUpdateProfile { it.copy(sendGpc = enabled) } }
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                            ShieldSwitchRow(
                                title = "JavaScript",
                                subtitle = "Disable for strict low-surface browsing",
                                checked = profile.javaScriptEnabled,
                                testTag = "shield_toggle_js"
                            ) { enabled -> onUpdateProfile { it.copy(javaScriptEnabled = enabled) } }
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                            ShieldSwitchRow(
                                title = "Deny Location, Camera & Mic",
                                subtitle = "Automatically reject site sensor prompts",
                                checked = profile.denyDevicePermissions,
                                testTag = "shield_toggle_permissions"
                            ) { enabled -> onUpdateProfile { it.copy(denyDevicePermissions = enabled) } }
                        }
                    }
                }

                // Transparent Exposure Audit
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.diagnostics_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.diagnostics_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(diagnostics, key = { it.label }) { item ->
                    val statusColor = when (item.status) {
                        DiagnosticStatus.PROTECTED -> VelaTeal
                        DiagnosticStatus.STANDARD -> VelaCyan
                        DiagnosticStatus.CAUTION -> VelaAmber
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    StatusPill(
                                        text = item.status.name,
                                        color = statusColor
                                    )
                                }
                                Text(
                                    text = item.value,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily
                                    ),
                                    color = statusColor,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (item.copyable) {
                                IconButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText(item.label, item.value))
                                        onCopiedNotice("Copied ${item.label}")
                                    },
                                    modifier = Modifier.testTag("copy_diagnostic_${item.label.lowercase().replace(' ', '_')}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = stringResource(R.string.cd_copy_value),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Recent Blocked Trackers Log
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.recent_blocked_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (blockedLog.isNotEmpty()) {
                            TextButton(
                                onClick = onClearBlockedLog,
                                modifier = Modifier.testTag("clear_blocked_log_button")
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Clear")
                            }
                        }
                    }
                }

                if (blockedLog.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Outlined.VerifiedUser,
                            title = "All Clear",
                            subtitle = stringResource(R.string.empty_blocked_tip)
                        )
                    }
                } else {
                    items(blockedLog.take(20), key = { it.id }) { entry ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Block,
                                    contentDescription = null,
                                    tint = VelaRose,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.host,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Category: ${entry.category}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(text = entry.category, color = VelaRose)
                            }
                        }
                    }
                }

                item {
                    ScopeNoticeCard()
                }
            }
        }
    }
}

@Composable
private fun ShieldSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun ConnectionTimezoneCard(
    state: ConnectionCheckState,
    onCheck: () -> Unit,
    onApplyLanguage: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "IP & Timezone Check",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                OutlinedButton(
                    enabled = state !is ConnectionCheckState.Loading,
                    onClick = onCheck,
                    modifier = Modifier.testTag("check_connection_button")
                ) {
                    if (state is ConnectionCheckState.Loading) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                    }
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(if (state is ConnectionCheckState.Idle) "Check" else "Refresh")
                }
            }

            when (state) {
                ConnectionCheckState.Idle -> {
                    Text(
                        text = "Tap Check to verify your IP, region timezone, and country language through the active profile's proxy (or direct if none).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ConnectionCheckState.Loading -> {
                    Text(
                        text = "Checking IP, timezone, and country language...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                is ConnectionCheckState.Error -> {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = VelaRose
                    )
                }
                is ConnectionCheckState.Success -> {
                    val info = state.info
                    val tzColor = if (info.timezoneMatchesDevice) VelaTeal else VelaAmber
                    val routeLabel = if (info.viaProxyLabel.isNotBlank()) "Proxy: ${info.viaProxyLabel}" else "Direct"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = info.ip,
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = listOfNotNull(
                                    info.city.takeIf { it.isNotBlank() },
                                    info.country
                                ).joinToString(", ") + " • ${info.isp}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        StatusPill(
                            text = if (info.timezoneMatchesDevice) "TZ MATCH" else "TZ DIFF",
                            color = tzColor
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = routeLabel,
                            color = if (info.viaProxyLabel.isNotBlank()) VelaCyan else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "IP Timezone: ${info.ipTimezone}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = tzColor
                            )
                            Text(
                                text = "Android OS Timezone: ${info.deviceTimezone}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Country Language: ${info.countryLanguageLabel} (${info.suggestedAcceptLanguage}) — saved profile unchanged on refresh",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = VelaTeal
                            )
                            Text(
                                text = "Note: Normal Android apps cannot modify OS timezone or spoof WebView JS Intl timezone/language automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = { onApplyLanguage(info.suggestedAcceptLanguage) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("apply_region_language_button")
                    ) {
                        Text("Apply Country Language: ${info.suggestedAcceptLanguage}")
                    }
                    if (!info.timezoneMatchesDevice) {
                        val settingsContext = LocalContext.current
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    settingsContext.startActivity(Intent(Settings.ACTION_DATE_SETTINGS))
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_timezone_settings_button")
                        ) {
                            Text("Open Android Date & Time Settings")
                        }
                    }
                }
            }
        }
    }
}
