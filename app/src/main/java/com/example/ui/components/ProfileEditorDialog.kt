package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BrowserProfileEntity
import com.example.data.model.ProfileAccent
import com.example.data.model.UserAgentPreset
import com.example.privacy.NetworkDiagnostics
import com.example.privacy.ProxyParser
import com.example.privacy.WebPrivacyEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VelaRose
import com.example.ui.theme.VelaTeal
import java.util.TimeZone
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileEditorSheet(
    existingProfile: BrowserProfileEntity?,
    onDismiss: () -> Unit,
    onSave: (profile: BrowserProfileEntity, activateImmediately: Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = existingProfile != null
    val scope = rememberCoroutineScope()

    var name by remember(existingProfile) { mutableStateOf(existingProfile?.name.orEmpty()) }
    var notes by remember(existingProfile) { mutableStateOf(existingProfile?.notes.orEmpty()) }
    var accentHex by remember(existingProfile) {
        mutableLongStateOf(existingProfile?.accentHex ?: ProfileAccent.TEAL.hex)
    }
    var uaPresetId by remember(existingProfile) {
        mutableStateOf(existingProfile?.userAgentPresetId ?: UserAgentPreset.ANDROID_DEFAULT.id)
    }
    var customUa by remember(existingProfile) { mutableStateOf(existingProfile?.customUserAgent.orEmpty()) }
    var acceptLanguage by remember(existingProfile) { mutableStateOf(existingProfile?.acceptLanguage.orEmpty()) }
    var homepage by remember(existingProfile) {
        mutableStateOf(existingProfile?.homepageUrl ?: "https://whoer.net")
    }
    var proxyServer by remember(existingProfile) { mutableStateOf(existingProfile?.proxyServer.orEmpty()) }

    var ipBasedTimezone by remember(existingProfile) {
        mutableStateOf(existingProfile?.ipBasedTimezone ?: false)
    }
    var resolvedTimezone by remember(existingProfile) {
        mutableStateOf(existingProfile?.resolvedTimezone.orEmpty())
    }
    var resolvedIp by remember(existingProfile) {
        mutableStateOf(existingProfile?.resolvedIp.orEmpty())
    }
    var isDetectingTimezone by remember { mutableStateOf(false) }
    var timezoneDetectError by remember { mutableStateOf<String?>(null) }

    var blockTrackers by remember(existingProfile) { mutableStateOf(existingProfile?.blockTrackers ?: true) }
    var blockThirdPartyCookies by remember(existingProfile) { mutableStateOf(existingProfile?.blockThirdPartyCookies ?: true) }
    var sendDoNotTrack by remember(existingProfile) { mutableStateOf(existingProfile?.sendDoNotTrack ?: true) }
    var sendGpc by remember(existingProfile) { mutableStateOf(existingProfile?.sendGpc ?: true) }
    var httpsOnly by remember(existingProfile) { mutableStateOf(existingProfile?.httpsOnly ?: true) }
    var javaScriptEnabled by remember(existingProfile) { mutableStateOf(existingProfile?.javaScriptEnabled ?: true) }
    var blockPopups by remember(existingProfile) { mutableStateOf(existingProfile?.blockPopups ?: true) }
    var denyPermissions by remember(existingProfile) { mutableStateOf(existingProfile?.denyDevicePermissions ?: true) }
    var ephemeral by remember(existingProfile) { mutableStateOf(existingProfile?.ephemeralSession ?: false) }

    val canSave = name.trim().isNotEmpty()
    val proxySupported = remember { WebPrivacyEngine.isProxyOverrideSupported() }
    val systemTimezone = remember { TimeZone.getDefault().id }

    val parsedProxyPreview = remember(proxyServer) {
        if (proxyServer.isBlank()) null else ProxyParser.parse(proxyServer)
    }

    fun detectTimezoneFromIp() {
        if (isDetectingTimezone) return
        val trimmedProxy = proxyServer.trim()
        val parsedProxy = if (trimmedProxy.isNotEmpty()) ProxyParser.parse(trimmedProxy) else null
        if (trimmedProxy.isNotEmpty() && parsedProxy == null) {
            timezoneDetectError = "Invalid proxy format. Use host:port:user:pass or user:pass:host:port."
            return
        }
        scope.launch {
            isDetectingTimezone = true
            timezoneDetectError = null
            ipBasedTimezone = true
            val result = NetworkDiagnostics.fetchConnectionInfo(parsedProxy)
            result.fold(
                onSuccess = { info ->
                    resolvedTimezone = info.ipTimezone
                    resolvedIp = info.ip
                    if (info.suggestedAcceptLanguage.isNotBlank()) {
                        acceptLanguage = info.suggestedAcceptLanguage
                    }
                },
                onFailure = { err ->
                    timezoneDetectError = err.localizedMessage ?: "Could not detect IP timezone."
                }
            )
            isDetectingTimezone = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isEditing) stringResource(R.string.edit_profile) else stringResource(R.string.new_profile),
                    style = MaterialTheme.typography.headlineSmall
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_profile_editor_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close editor")
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Profile Name") },
                placeholder = { Text("e.g., Research, News, Sandbox") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_name_input")
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Purpose / Notes") },
                placeholder = { Text("Optional description for this session") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_notes_input")
            )

            // Accent Color Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Profile Badge Color",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProfileAccent.entries.forEach { accent ->
                        val selected = accent.hex == accentHex
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(accent.color.copy(alpha = if (selected) 0.95f else 0.35f))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) Color.White else accent.color.copy(alpha = 0.6f),
                                    shape = CircleShape
                                )
                                .clickable { accentHex = accent.hex }
                                .testTag("accent_${accent.label.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = stringResource(R.string.cd_profile_color),
                                    tint = MaterialTheme.colorScheme.background,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // User-Agent Presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "User-Agent Preset",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UserAgentPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = uaPresetId == preset.id,
                            onClick = { uaPresetId = preset.id },
                            label = { Text(preset.shortLabel) },
                            modifier = Modifier.testTag("ua_preset_${preset.id}")
                        )
                    }
                }
                if (uaPresetId == UserAgentPreset.CUSTOM.id) {
                    OutlinedTextField(
                        value = customUa,
                        onValueChange = { customUa = it },
                        label = { Text("Manual User-Agent String") },
                        placeholder = { Text("Mozilla/5.0 (...) Chrome/131.0.0.0 Safari/537.36") },
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_ua_input")
                    )
                }
            }

            // Timezone Mode Section (IP-Based ON/OFF vs Android System)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (ipBasedTimezone) VelaTeal.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (ipBasedTimezone) Icons.Rounded.Public else Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = if (ipBasedTimezone) VelaTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "IP-Based Timezone",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (ipBasedTimezone) "ON — Uses IP location timezone"
                                    else "OFF — Uses Android system timezone",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = ipBasedTimezone,
                            onCheckedChange = { enabled ->
                                ipBasedTimezone = enabled
                                if (enabled && resolvedTimezone.isBlank()) {
                                    detectTimezoneFromIp()
                                }
                            },
                            modifier = Modifier.testTag("profile_ip_timezone_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (ipBasedTimezone) "Active Timezone (IP)" else "Active Timezone (System)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (ipBasedTimezone) {
                                    resolvedTimezone.ifBlank { "Tap Detect to fetch from IP" }
                                } else {
                                    systemTimezone
                                },
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = if (ipBasedTimezone) VelaTeal else MaterialTheme.colorScheme.onSurface
                            )
                            if (ipBasedTimezone && resolvedIp.isNotBlank()) {
                                Text(
                                    text = "Detected IP: $resolvedIp",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (ipBasedTimezone) {
                            OutlinedButton(
                                enabled = !isDetectingTimezone,
                                onClick = { detectTimezoneFromIp() },
                                modifier = Modifier.testTag("detect_ip_timezone_button")
                            ) {
                                if (isDetectingTimezone) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Text("Set Timezone via IP", maxLines = 1)
                                }
                            }
                        } else {
                            OutlinedButton(
                                enabled = !isDetectingTimezone,
                                onClick = { detectTimezoneFromIp() },
                                modifier = Modifier.testTag("detect_ip_timezone_button")
                            ) {
                                Text("Set Timezone via IP", maxLines = 1)
                            }
                        }
                    }

                    timezoneDetectError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = VelaRose
                        )
                    }

                    Text(
                        text = "Android OS controls the global system clock; IP-based timezone is saved on this profile and compared in Shield diagnostics.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Accept-Language Header Preference
            val languagePresets = remember {
                listOf(
                    "Auto" to "",
                    "en-US" to "en-US,en;q=0.9",
                    "en-GB" to "en-GB,en;q=0.9",
                    "bn-BD" to "bn-BD,bn;q=0.9",
                    "de-DE" to "de-DE,de;q=0.9",
                    "fr-FR" to "fr-FR,fr;q=0.9",
                    "es-ES" to "es-ES,es;q=0.9",
                    "ja-JP" to "ja-JP,ja;q=0.9"
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Accept-Language HTTP Header",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    languagePresets.forEach { (label, value) ->
                        FilterChip(
                            selected = acceptLanguage == value,
                            onClick = { acceptLanguage = value },
                            label = { Text(label) },
                            modifier = Modifier.testTag("lang_preset_${label.lowercase()}")
                        )
                    }
                }
                OutlinedTextField(
                    value = acceptLanguage,
                    onValueChange = { acceptLanguage = it },
                    label = { Text("Custom Accept-Language (Optional)") },
                    placeholder = { Text("e.g., en-US,en;q=0.9") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("accept_language_input")
                )
            }

            OutlinedTextField(
                value = homepage,
                onValueChange = { homepage = it },
                label = { Text("Homepage URL") },
                placeholder = { Text("https://whoer.net") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_homepage_input")
            )

            OutlinedTextField(
                value = proxyServer,
                onValueChange = { proxyServer = it },
                label = { Text("Proxy Rule (Optional)") },
                placeholder = { Text("host:port:user:pass or user:pass:host:port") },
                isError = proxyServer.isNotBlank() && parsedProxyPreview == null,
                supportingText = {
                    when {
                        proxyServer.isNotBlank() && parsedProxyPreview == null -> {
                            Text(
                                text = "Unrecognized format. Use host:port:user:pass, user:pass:host:port, user:pass@host:port, or host:port.",
                                color = VelaRose
                            )
                        }
                        parsedProxyPreview != null -> {
                            val authLabel = if (parsedProxyPreview.hasAuth) {
                                "Auth: ${parsedProxyPreview.username}:***"
                            } else {
                                "No auth"
                            }
                            Text(
                                text = "Parsed: ${parsedProxyPreview.proxyRuleUrl} • $authLabel" +
                                    if (!proxySupported) " (Proxy override unsupported on this device)" else "",
                                color = VelaTeal
                            )
                        }
                        else -> {
                            Text(
                                if (proxySupported) "Supports host:port:user:pass, user:pass:host:port, or host:port. Leave blank for direct."
                                else "Note: This device does not support per-app proxy override."
                            )
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_proxy_input")
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Privacy Controls",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            EditorToggleRow("Block Known Trackers", "Filter analytics, ads & social pixels", blockTrackers) { blockTrackers = it }
            EditorToggleRow("Block Third-Party Cookies", "Isolate cross-site cookies", blockThirdPartyCookies) { blockThirdPartyCookies = it }
            EditorToggleRow("HTTPS-Only Upgrade", "Upgrade HTTP requests & block mixed content", httpsOnly) { httpsOnly = it }
            EditorToggleRow("Do Not Track (DNT: 1)", "Attach DNT privacy opt-out header", sendDoNotTrack) { sendDoNotTrack = it }
            EditorToggleRow("Global Privacy Control", "Attach Sec-GPC: 1 header", sendGpc) { sendGpc = it }
            EditorToggleRow("JavaScript Enabled", "Turn off for strict static browsing", javaScriptEnabled) { javaScriptEnabled = it }
            EditorToggleRow("Block Popups", "Prevent automatic window opening", blockPopups) { blockPopups = it }
            EditorToggleRow("Deny Geolocation & Media", "Auto-block location, camera & mic prompts", denyPermissions) { denyPermissions = it }
            EditorToggleRow(
                title = "Ephemeral Session",
                subtitle = "Auto-wipe cookies, cache & history on switch",
                checked = ephemeral,
                accentColor = MaterialTheme.colorScheme.error
            ) { ephemeral = it }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("cancel_profile_editor_button")
                ) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    enabled = canSave,
                    onClick = {
                        val base = existingProfile ?: BrowserProfileEntity(name = name.trim())
                        val updated = base.copy(
                            name = name.trim(),
                            notes = notes.trim(),
                            accentHex = accentHex,
                            userAgentPresetId = uaPresetId,
                            customUserAgent = customUa.trim(),
                            acceptLanguage = acceptLanguage.trim(),
                            homepageUrl = homepage.trim().ifBlank { "https://whoer.net" },
                            proxyServer = ProxyParser.normalizeForStorage(proxyServer),
                            ipBasedTimezone = ipBasedTimezone,
                            resolvedTimezone = if (ipBasedTimezone) resolvedTimezone.trim() else "",
                            resolvedIp = if (ipBasedTimezone) resolvedIp.trim() else "",
                            blockTrackers = blockTrackers,
                            blockThirdPartyCookies = blockThirdPartyCookies,
                            sendDoNotTrack = sendDoNotTrack,
                            sendGpc = sendGpc,
                            httpsOnly = httpsOnly,
                            javaScriptEnabled = javaScriptEnabled,
                            blockPopups = blockPopups,
                            denyDevicePermissions = denyPermissions,
                            ephemeralSession = ephemeral
                        )
                        onSave(updated, !isEditing)
                    },
                    modifier = Modifier.testTag("save_profile_button")
                ) {
                    Text(
                        text = if (isEditing) "Save Changes" else "Create & Open",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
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
            onCheckedChange = onCheckedChange
        )
    }
}
