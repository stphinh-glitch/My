package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.UserAgentPreset
import com.example.privacy.ProxyParser
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VelaRose

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkCreateProfilesSheet(
    onDismiss: () -> Unit,
    onCreateBatch: (
        prefix: String,
        count: Int,
        fallbackUaPresetId: String,
        rotateUaPresets: Boolean,
        userAgentList: List<String>,
        acceptLanguage: String,
        proxyList: List<String>,
        ipBasedTimezone: Boolean,
        ephemeral: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var prefix by remember { mutableStateOf("Profile") }
    var count by remember { mutableIntStateOf(3) }
    var uaMode by remember { mutableIntStateOf(1) } // 0 = Single Preset, 1 = Auto-Rotate Presets, 2 = Bulk List
    var uaPresetId by remember { mutableStateOf(UserAgentPreset.ANDROID_DEFAULT.id) }
    var bulkUaText by remember { mutableStateOf("") }
    var acceptLanguage by remember { mutableStateOf("") }
    var bulkProxyText by remember { mutableStateOf("") }
    var ipBasedTimezone by remember { mutableStateOf(true) }
    var ephemeral by remember { mutableStateOf(false) }

    val rotatablePresets = remember {
        UserAgentPreset.entries.filter { it != UserAgentPreset.CUSTOM }
    }
    val useBulkUaList = uaMode == 2
    val rotateUaPresets = uaMode == 1

    val parsedUaList = remember(bulkUaText, useBulkUaList) {
        if (!useBulkUaList) emptyList()
        else bulkUaText.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
    }

    val rawProxyLines = remember(bulkProxyText) {
        bulkProxyText.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
    }

    val invalidProxyCount = remember(rawProxyLines) {
        rawProxyLines.count { ProxyParser.parse(it) == null }
    }

    val parsedProxyList = remember(rawProxyLines) {
        rawProxyLines.map { ProxyParser.normalizeForStorage(it) }
    }

    val maxListCount = maxOf(parsedUaList.size, parsedProxyList.size)

    val languagePresets = remember {
        listOf(
            "Auto" to "",
            "en-US" to "en-US,en;q=0.9",
            "en-GB" to "en-GB,en;q=0.9",
            "bn-BD" to "bn-BD,bn;q=0.9",
            "de-DE" to "de-DE,de;q=0.9"
        )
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
                    text = "Bulk Create Profiles",
                    style = MaterialTheme.typography.headlineSmall
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_bulk_sheet_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close bulk creator")
                }
            }

            Text(
                text = "Paste multiple User-Agents and Proxies (1 per line). Every profile receives strictly 1 User-Agent and 1 Proxy — never mixed or stacked.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = prefix,
                onValueChange = { prefix = it },
                label = { Text("Profile Name Prefix") },
                placeholder = { Text("e.g., Session, QA, Work") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bulk_prefix_input")
            )

            // Count Stepper (2..20)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Number of Profiles", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Between 2 and 20 separate profiles",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        enabled = count > 2,
                        onClick = { count = (count - 1).coerceAtLeast(2) },
                        modifier = Modifier.testTag("bulk_decrement_button")
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease count")
                    }
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    IconButton(
                        enabled = count < 20,
                        onClick = { count = (count + 1).coerceAtMost(20) },
                        modifier = Modifier.testTag("bulk_increment_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase count")
                    }
                }
            }

            if (maxListCount in 2..20 && maxListCount != count) {
                TextButton(
                    onClick = { count = maxListCount },
                    modifier = Modifier.testTag("bulk_match_count_button")
                ) {
                    Text("Match profile count to list ($maxListCount)")
                }
            }

            // User-Agent Section: Preset vs Bulk 1-per-line list
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "User-Agent Assignment",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = uaMode == 1,
                        onClick = { uaMode = 1 },
                        label = { Text("Auto-Rotate Presets") },
                        modifier = Modifier.testTag("bulk_ua_mode_rotate")
                    )
                    FilterChip(
                        selected = uaMode == 0,
                        onClick = { uaMode = 0 },
                        label = { Text("Single Preset") },
                        modifier = Modifier.testTag("bulk_ua_mode_preset")
                    )
                    FilterChip(
                        selected = uaMode == 2,
                        onClick = { uaMode = 2 },
                        label = { Text("Bulk List (1 per line)") },
                        modifier = Modifier.testTag("bulk_ua_mode_list")
                    )
                }

                when (uaMode) {
                    1 -> {
                        Text(
                            text = "Assigns distinct real browser presets in rotation (${rotatablePresets.joinToString(" → ") { it.shortLabel }}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    0 -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rotatablePresets.forEach { preset ->
                                FilterChip(
                                    selected = uaPresetId == preset.id,
                                    onClick = { uaPresetId = preset.id },
                                    label = { Text(preset.shortLabel) },
                                    modifier = Modifier.testTag("bulk_ua_${preset.id}")
                                )
                            }
                        }
                    }
                    else -> {
                        OutlinedTextField(
                            value = bulkUaText,
                            onValueChange = { bulkUaText = it },
                            label = { Text("User-Agents (1 per line)") },
                            placeholder = { Text("Mozilla/5.0 (...) Chrome/131...\nMozilla/5.0 (...) Firefox/133...") },
                            supportingText = {
                                Text(
                                    "${parsedUaList.size} UA(s) detected — assigned 1-to-1 (extra profiles fall back to ${
                                        UserAgentPreset.fromId(uaPresetId).shortLabel
                                    })."
                                )
                            },
                            minLines = 3,
                            maxLines = 6,
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bulk_ua_list_input")
                        )
                    }
                }
            }

            // Proxy / IP Section: Bulk 1-per-line list
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Proxy / IP List (1 per line)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = bulkProxyText,
                    onValueChange = { bulkProxyText = it },
                    label = { Text("Proxies (Optional, 1 per profile)") },
                    placeholder = { Text("hostname:port:username:password\nusername:password:hostname:port\nhostname:port") },
                    isError = invalidProxyCount > 0,
                    supportingText = {
                        if (invalidProxyCount > 0) {
                            Text(
                                text = "$invalidProxyCount invalid proxy line(s) detected. Use host:port:user:pass, user:pass:host:port, or host:port.",
                                color = VelaRose
                            )
                        } else {
                            Text("${parsedProxyList.size} proxy line(s) detected — profile #1 gets line #1, #2 gets #2, extras stay direct.")
                        }
                    },
                    minLines = 3,
                    maxLines = 6,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bulk_proxy_input")
                )
            }

            // Live 1-to-1 Assignment Preview
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "1-to-1 Mapping Preview",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    val cleanPrefix = prefix.trim().ifBlank { "Profile" }
                    val previewRows = minOf(count, 4)
                    for (idx in 0 until previewRows) {
                        val uaLabel = when {
                            parsedUaList.getOrNull(idx) != null ->
                                parsedUaList[idx].take(28).let { "$it..." }
                            rotateUaPresets && rotatablePresets.isNotEmpty() ->
                                rotatablePresets[idx % rotatablePresets.size].shortLabel
                            else -> UserAgentPreset.fromId(uaPresetId).shortLabel
                        }
                        val proxyLabel = parsedProxyList.getOrNull(idx)?.let { raw ->
                            ProxyParser.parse(raw)?.displayLabel ?: raw
                        } ?: "Direct"
                        Text(
                            text = "${cleanPrefix} #${idx + 1}: UA=[$uaLabel] • Proxy=[$proxyLabel]",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (count > 4) {
                        Text(
                            text = "...and ${count - 4} more profiles",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Accept-Language Header",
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
                            label = { Text(label) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("IP-Based Timezone", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = if (ipBasedTimezone) "ON: tap \"Set Timezone via IP\" after creation to sync all profiles"
                        else "OFF: use Android system timezone",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = ipBasedTimezone,
                    onCheckedChange = { ipBasedTimezone = it },
                    modifier = Modifier.testTag("bulk_ip_timezone_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Ephemeral Auto-Wipe", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Clear each profile's cookies & history when switching away",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = ephemeral,
                    onCheckedChange = { ephemeral = it },
                    modifier = Modifier.testTag("bulk_ephemeral_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        onCreateBatch(
                            prefix,
                            count,
                            uaPresetId,
                            rotateUaPresets,
                            parsedUaList,
                            acceptLanguage,
                            parsedProxyList,
                            ipBasedTimezone,
                            ephemeral
                        )
                    },
                    modifier = Modifier.testTag("confirm_bulk_create_button")
                ) {
                    Text("Create $count Profiles", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
