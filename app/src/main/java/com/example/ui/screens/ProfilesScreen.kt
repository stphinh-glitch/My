package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BrowserProfileEntity
import com.example.data.model.BrowserTab
import com.example.data.model.ProfileAccent
import com.example.data.model.UserAgentPreset
import com.example.ui.components.BulkCreateProfilesSheet
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ProfileEditorSheet
import com.example.ui.components.ProfileMonogramBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VelaRose
import com.example.ui.theme.VelaTeal

@Composable
fun ProfilesScreen(
    profiles: List<BrowserProfileEntity>,
    activeProfileId: Long?,
    tabsByProfile: Map<Long, List<BrowserTab>>,
    isSyncingTimezones: Boolean = false,
    timezoneSyncProgress: String? = null,
    onSwitchProfile: (Long) -> Unit,
    onOpenNewTab: (Long) -> Unit,
    onSaveProfile: (BrowserProfileEntity, Boolean) -> Unit,
    onDuplicateProfile: (BrowserProfileEntity) -> Unit,
    onDeleteProfile: (BrowserProfileEntity) -> Unit,
    onBulkCreateProfiles: (String, Int, String, Boolean, List<String>, String, List<String>, Boolean, Boolean) -> Unit,
    onBulkDeleteProfiles: (Set<Long>) -> Unit,
    onSyncTimezonesViaIp: (Set<Long>?) -> Unit = {}
) {
    var query by remember { mutableStateOf("") }
    var editorOpen by remember { mutableStateOf(false) }
    var bulkOpen by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<BrowserProfileEntity?>(null) }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var confirmBulkDelete by remember { mutableStateOf(false) }

    val filtered = remember(profiles, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) profiles
        else profiles.filter {
            it.name.lowercase().contains(q) ||
                it.notes.lowercase().contains(q) ||
                UserAgentPreset.fromId(it.userAgentPresetId).label.lowercase().contains(q)
        }
    }

    val exitSelection: () -> Unit = {
        selectionMode = false
        selectedIds = emptySet()
    }

    val toggleSelected: (Long) -> Unit = { id ->
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (!selectionMode) {
                ExtendedFloatingActionButton(
                    onClick = {
                        editingProfile = null
                        editorOpen = true
                    },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.new_profile)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("create_profile_fab")
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.profiles_title),
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(R.string.profiles_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!selectionMode) {
                            OutlinedButton(
                                onClick = { bulkOpen = true },
                                modifier = Modifier.testTag("bulk_create_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Bulk Create", maxLines = 1)
                            }
                            FilledTonalButton(
                                enabled = !isSyncingTimezones && profiles.isNotEmpty(),
                                onClick = { onSyncTimezonesViaIp(null) },
                                modifier = Modifier.testTag("sync_all_timezones_button")
                            ) {
                                if (isSyncingTimezones) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(14.dp)
                                    )
                                } else {
                                    Icon(
                                        Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = VelaTeal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isSyncingTimezones) "Syncing..." else "Set Timezone via IP",
                                    maxLines = 1,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            OutlinedButton(
                                enabled = profiles.size > 1,
                                onClick = { selectionMode = true },
                                modifier = Modifier.testTag("bulk_delete_mode_button")
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteSweep,
                                    contentDescription = null,
                                    tint = if (profiles.size > 1) VelaRose else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Bulk Select", maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (isSyncingTimezones && !timezoneSyncProgress.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = VelaTeal.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, VelaTeal.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = VelaTeal,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = timezoneSyncProgress,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (selectionMode) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = VelaRose.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, VelaRose.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = exitSelection,
                                        modifier = Modifier.testTag("cancel_bulk_select_button")
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Cancel selection")
                                    }
                                    Text(
                                        text = "${selectedIds.size} selected",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        val allFilteredIds = filtered.map { it.id }.toSet()
                                        selectedIds = if (selectedIds.containsAll(allFilteredIds)) {
                                            emptySet()
                                        } else {
                                            allFilteredIds
                                        }
                                    },
                                    modifier = Modifier.testTag("bulk_select_all_button")
                                ) {
                                    Icon(Icons.Rounded.SelectAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("All")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    enabled = selectedIds.isNotEmpty() && !isSyncingTimezones,
                                    onClick = {
                                        val targetIds = selectedIds
                                        exitSelection()
                                        onSyncTimezonesViaIp(targetIds)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("bulk_sync_tz_button")
                                ) {
                                    Icon(Icons.Rounded.Public, contentDescription = null, tint = VelaTeal, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Set Timezone via IP", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Button(
                                    enabled = selectedIds.isNotEmpty(),
                                    onClick = { confirmBulkDelete = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VelaRose,
                                        contentColor = MaterialTheme.colorScheme.background
                                    ),
                                    modifier = Modifier.testTag("confirm_bulk_delete_trigger")
                                ) {
                                    Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Delete")
                                }
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.search_profiles_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profiles_search_input")
                )
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Outlined.Groups,
                        title = stringResource(R.string.empty_profiles_title),
                        subtitle = stringResource(R.string.empty_profiles_tip),
                        actionLabel = if (query.isNotBlank()) "Clear Filter" else stringResource(R.string.new_profile),
                        onAction = {
                            if (query.isNotBlank()) query = ""
                            else {
                                editingProfile = null
                                editorOpen = true
                            }
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { profile ->
                    val tabCount = tabsByProfile[profile.id]?.size?.coerceAtLeast(1) ?: 1
                    ProfileCard(
                        profile = profile,
                        isActive = profile.id == activeProfileId,
                        tabCount = tabCount,
                        canDelete = profiles.size > 1,
                        selectionMode = selectionMode,
                        isSelected = profile.id in selectedIds,
                        isSyncingTimezones = isSyncingTimezones,
                        onToggleSelect = { toggleSelected(profile.id) },
                        onLaunch = { onSwitchProfile(profile.id) },
                        onNewTab = { onOpenNewTab(profile.id) },
                        onSyncTimezone = { onSyncTimezonesViaIp(setOf(profile.id)) },
                        onEdit = {
                            editingProfile = profile
                            editorOpen = true
                        },
                        onDuplicate = { onDuplicateProfile(profile) },
                        onDelete = { onDeleteProfile(profile) }
                    )
                }
            }
        }
    }

    if (editorOpen) {
        ProfileEditorSheet(
            existingProfile = editingProfile,
            onDismiss = { editorOpen = false },
            onSave = { profile, activate ->
                editorOpen = false
                onSaveProfile(profile, activate)
            }
        )
    }

    if (bulkOpen) {
        BulkCreateProfilesSheet(
            onDismiss = { bulkOpen = false },
            onCreateBatch = { prefix, count, fallbackUaId, rotateUa, uaList, lang, proxyList, ipTz, ephemeral ->
                bulkOpen = false
                onBulkCreateProfiles(prefix, count, fallbackUaId, rotateUa, uaList, lang, proxyList, ipTz, ephemeral)
            }
        )
    }

    if (confirmBulkDelete) {
        val removableCount = selectedIds.size.coerceAtMost((profiles.size - 1).coerceAtLeast(0))
        val keepOneNotice = if (selectedIds.size >= profiles.size) {
            " At least 1 session will be kept so the browser stays usable."
        } else {
            ""
        }
        AlertDialog(
            onDismissRequest = { confirmBulkDelete = false },
            title = { Text("Delete $removableCount selected profiles?") },
            text = {
                Text("This permanently deletes the selected profiles, along with their bookmarks, history, and cookies.$keepOneNotice")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toDelete = selectedIds
                        confirmBulkDelete = false
                        exitSelection()
                        onBulkDeleteProfiles(toDelete)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VelaRose,
                        contentColor = MaterialTheme.colorScheme.background
                    ),
                    modifier = Modifier.testTag("dialog_confirm_bulk_delete")
                ) {
                    Text("Delete ($removableCount)")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmBulkDelete = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ProfileCard(
    profile: BrowserProfileEntity,
    isActive: Boolean,
    tabCount: Int,
    canDelete: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    isSyncingTimezones: Boolean,
    onToggleSelect: () -> Unit,
    onLaunch: () -> Unit,
    onNewTab: () -> Unit,
    onSyncTimezone: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = ProfileAccent.fromHex(profile.accentHex).color
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (selectionMode && isSelected) VelaRose.copy(alpha = 0.08f)
        else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (isActive || (selectionMode && isSelected)) 1.5.dp else 1.dp,
            color = when {
                selectionMode && isSelected -> VelaRose.copy(alpha = 0.7f)
                isActive -> accent.copy(alpha = 0.7f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (selectionMode) Modifier.clickable(onClick = onToggleSelect) else Modifier
            )
            .testTag("profile_card_${profile.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleSelect() },
                        modifier = Modifier.testTag("select_profile_${profile.id}")
                    )
                }

                ProfileMonogramBadge(name = profile.name, accentColor = accent, size = 46.dp)

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isActive) {
                            StatusPill(text = stringResource(R.string.active_badge), color = accent)
                        } else if (profile.ephemeralSession) {
                            StatusPill(text = stringResource(R.string.ephemeral_badge), color = VelaRose)
                        }
                    }
                    Text(
                        text = profile.notes.ifBlank {
                            UserAgentPreset.fromId(profile.userAgentPresetId).label
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!selectionMode) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Button(
                            onClick = onLaunch,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = MaterialTheme.colorScheme.background
                            ),
                            modifier = Modifier.testTag("run_profile_${profile.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "Run",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.testTag("profile_menu_${profile.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = stringResource(R.string.cd_more_options)
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.edit_profile)) },
                                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onEdit()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Set Timezone via IP") },
                                    leadingIcon = { Icon(Icons.Rounded.Public, contentDescription = null, tint = VelaTeal) },
                                    enabled = !isSyncingTimezones,
                                    onClick = {
                                        menuExpanded = false
                                        onSyncTimezone()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.duplicate_profile)) },
                                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onDuplicate()
                                    }
                                )
                                if (canDelete) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = stringResource(R.string.delete_profile),
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Outlined.Delete,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onDelete()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Metadata Tags Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = UserAgentPreset.fromId(profile.userAgentPresetId).shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = VelaTeal,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "${profile.activeShieldCount}/8 • ${profile.totalTrackersBlocked} blocked",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (tabCount == 1) "1 tab" else "$tabCount tabs",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (profile.ipBasedTimezone) VelaTeal.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = if (profile.ipBasedTimezone) {
                            "TZ: ${profile.resolvedTimezone.ifBlank { "IP Auto" }}"
                        } else {
                            "TZ: System"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (profile.ipBasedTimezone) VelaTeal
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (profile.proxyServer.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Router,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = profile.proxyServer,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!selectionMode) {
                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_profile_${profile.id}")
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Configure", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onNewTab,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("new_tab_profile_${profile.id}")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Tab", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                FilledTonalButton(
                    enabled = !isSyncingTimezones,
                    onClick = onSyncTimezone,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sync_tz_profile_${profile.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = VelaTeal,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Set Timezone via IP",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
