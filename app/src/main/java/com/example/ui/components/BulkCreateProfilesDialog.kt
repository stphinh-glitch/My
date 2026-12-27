package com.example.ui.components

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
import androidx.compose.ui.unit.dp
import com.example.data.model.UserAgentPreset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkCreateProfilesSheet(
    onDismiss: () -> Unit,
    onCreateBatch: (
        prefix: String,
        count: Int,
        userAgentPresetId: String,
        acceptLanguage: String,
        proxyServer: String,
        ephemeral: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var prefix by remember { mutableStateOf("Isolated") }
    var count by remember { mutableIntStateOf(3) }
    var uaPresetId by remember { mutableStateOf(UserAgentPreset.ANDROID_DEFAULT.id) }
    var acceptLanguage by remember { mutableStateOf("") }
    var proxyServer by remember { mutableStateOf("") }
    var ephemeral by remember { mutableStateOf(false) }

    val languagePresets = remember {
        listOf(
            "System" to "",
            "en-US" to "en-US,en;q=0.9",
            "en-GB" to "en-GB,en;q=0.9",
            "bn-BD" to "bn-BD,bn;q=0.9,en;q=0.8",
            "de-DE" to "de-DE,de;q=0.9,en;q=0.8"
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
                text = "Create multiple completely separate profiles at once. Each profile keeps its own cookies, history, cache, and fresh WebView session.",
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
                Column {
                    Text("Number of Profiles", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Between 2 and 20 isolated containers",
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

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Default User-Agent Preset",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UserAgentPreset.entries
                        .filter { it != UserAgentPreset.CUSTOM }
                        .forEach { preset ->
                            FilterChip(
                                selected = uaPresetId == preset.id,
                                onClick = { uaPresetId = preset.id },
                                label = { Text(preset.shortLabel) },
                                modifier = Modifier.testTag("bulk_ua_${preset.id}")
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

            OutlinedTextField(
                value = proxyServer,
                onValueChange = { proxyServer = it },
                label = { Text("Proxy Rule (Optional)") },
                placeholder = { Text("http://127.0.0.1:8080") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bulk_proxy_input")
            )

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
                            acceptLanguage,
                            proxyServer,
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
