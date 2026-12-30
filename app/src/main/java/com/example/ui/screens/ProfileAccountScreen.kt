package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.cloud.AccessKeyRecord
import com.example.data.cloud.CloudAccount
import com.example.data.cloud.EmergencyNotice
import com.example.data.cloud.StatusExpiryFormatter
import com.example.data.local.AccountStatus
import com.example.data.local.BookmarkEntity
import com.example.data.local.BrowserProfileEntity
import com.example.data.local.HistoryEntryEntity
import com.example.privacy.UrlSanitizer
import com.example.ui.components.AdminStatusActionDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PendingAdminStatusAction
import com.example.ui.components.StatusPill
import com.example.ui.components.WipeSessionDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VelaAmber
import com.example.ui.theme.VelaEmerald
import com.example.ui.theme.VelaRose
import com.example.ui.theme.VelaTeal
import java.text.DateFormat
import java.util.Date

@Composable
fun ProfileAccountScreen(
    deviceId: String,
    currentAccount: CloudAccount?,
    isAdmin: Boolean,
    allAccounts: List<CloudAccount>,
    accessKeys: List<AccessKeyRecord>,
    emergencyNotice: EmergencyNotice? = null,
    isWorking: Boolean,
    activeProfile: BrowserProfileEntity?,
    bookmarks: List<BookmarkEntity>,
    history: List<HistoryEntryEntity>,
    onSignOut: () -> Unit,
    onAdminUpdateStatus: (targetUid: String, status: String, reason: String, resetDevice: Boolean, expiresAtMillis: Long?) -> Unit,
    onAdminDeleteAccount: (targetUid: String) -> Unit,
    onAdminGenerateKeys: (count: Int) -> Unit,
    onAdminDeleteKey: (code: String) -> Unit,
    onAdminPublishNotice: (
        active: Boolean,
        blocking: Boolean,
        title: String,
        message: String,
        actionLabel: String,
        actionUrl: String,
        minVersionCode: Long,
        latestVersionName: String
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onAdminClearNotice: () -> Unit = {},
    onNotice: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onDeleteHistory: (Long) -> Unit,
    onWipeSession: (includeHistory: Boolean) -> Unit
) {
    val context = LocalContext.current
    var selectedSection by remember { mutableIntStateOf(0) } // 0=Account, 1=Admin, 2=Data
    var adminSubTab by remember { mutableIntStateOf(0) } // 0=Users, 1=Keys, 2=Notice
    var showWipeDialog by remember { mutableStateOf(false) }
    var pendingStatusAction by remember { mutableStateOf<PendingAdminStatusAction?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(selectedSection, allAccounts, currentAccount?.statusExpiresAt) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    val pendingCount = remember(allAccounts) {
        allAccounts.count { it.status == AccountStatus.PENDING }
    }
    val unusedKeys = remember(accessKeys) { accessKeys.filter { !it.used } }
    val usedKeysCount = remember(accessKeys) { accessKeys.count { it.used } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.profile_account_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.profile_account_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedSection == 0,
                    onClick = { selectedSection = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                    icon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("profile_tab_account")
                ) {
                    Text("Account", maxLines = 1)
                }
                SegmentedButton(
                    selected = selectedSection == 1,
                    onClick = { selectedSection = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                    icon = { Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("profile_tab_admin")
                ) {
                    Text(if (isAdmin && pendingCount > 0) "Admin ($pendingCount)" else "Admin", maxLines = 1)
                }
                SegmentedButton(
                    selected = selectedSection == 2,
                    onClick = { selectedSection = 2 },
                    shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                    icon = { Icon(Icons.Rounded.FolderCopy, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("profile_tab_data")
                ) {
                    Text("Data", maxLines = 1)
                }
            }
        }

        when (selectedSection) {
            0 -> {
                item {
                    if (currentAccount != null) {
                        CloudSignedInCard(
                            account = currentAccount,
                            isAdmin = isAdmin,
                            deviceId = deviceId,
                            nowMs = nowMs,
                            onSignOut = onSignOut
                        )
                    }
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.access_contact_banner),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                }
            }

            1 -> {
                if (!isAdmin) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Outlined.AdminPanelSettings,
                            title = "Admin Access Restricted",
                            subtitle = "Only the verified Admin email can approve/decline accounts and generate single-use access keys."
                        )
                    }
                } else {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = adminSubTab == 0,
                                onClick = { adminSubTab = 0 },
                                label = { Text("Users (${allAccounts.size})") },
                                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("admin_subtab_users")
                            )
                            FilterChip(
                                selected = adminSubTab == 1,
                                onClick = { adminSubTab = 1 },
                                label = { Text("Keys (${unusedKeys.size} free)") },
                                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("admin_subtab_keys")
                            )
                            FilterChip(
                                selected = adminSubTab == 2,
                                onClick = { adminSubTab = 2 },
                                label = { Text(if (emergencyNotice?.active == true) "Notice (LIVE)" else "Notice") },
                                leadingIcon = { Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("admin_subtab_notice")
                            )
                        }
                    }

                    if (adminSubTab == 0) {
                        if (allAccounts.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.CloudDone,
                                    title = "No Users Yet",
                                    subtitle = "Users who sign in with Google will appear here for approval or decline."
                                )
                            }
                        } else {
                            items(allAccounts, key = { it.id.ifBlank { it.userId } }) { user ->
                                AdminCloudUserCard(
                                    account = user,
                                    isSelfAdmin = user.userId == currentAccount?.userId,
                                    nowMs = nowMs,
                                    onApprove = {
                                        pendingStatusAction = PendingAdminStatusAction(user, AccountStatus.APPROVED)
                                    },
                                    onDecline = {
                                        pendingStatusAction = PendingAdminStatusAction(
                                            account = user,
                                            targetStatus = AccountStatus.DECLINED,
                                            initialReason = "Declined by Admin"
                                        )
                                    },
                                    onSuspend = {
                                        pendingStatusAction = PendingAdminStatusAction(
                                            account = user,
                                            targetStatus = AccountStatus.SUSPENDED,
                                            initialReason = "Suspended by Admin"
                                        )
                                    },
                                    onResetDevice = {
                                        pendingStatusAction = PendingAdminStatusAction(
                                            account = user,
                                            targetStatus = AccountStatus.APPROVED,
                                            resetDevice = true
                                        )
                                    },
                                    onEditTimer = {
                                        pendingStatusAction = PendingAdminStatusAction(
                                            account = user,
                                            targetStatus = user.status,
                                            initialReason = user.suspensionReason
                                        )
                                    },
                                    onDelete = { onAdminDeleteAccount(user.userId) }
                                )
                            }
                        }
                    } else if (adminSubTab == 1) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, VelaTeal.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Single-Use Access Keys",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Unused: ${unusedKeys.size} • Used: $usedKeysCount. Each key works ONCE on ONE device — redeemed keys lock permanently.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            enabled = !isWorking,
                                            onClick = { onAdminGenerateKeys(100) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("generate_100_keys_button")
                                        ) {
                                            if (isWorking) {
                                                CircularProgressIndicator(
                                                    strokeWidth = 2.dp,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            } else {
                                                Text("Generate 100")
                                            }
                                        }
                                        OutlinedButton(
                                            enabled = !isWorking,
                                            onClick = { onAdminGenerateKeys(10) },
                                            modifier = Modifier.testTag("generate_10_keys_button")
                                        ) {
                                            Text("+10")
                                        }
                                    }
                                    if (unusedKeys.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = {
                                                val joined = unusedKeys.joinToString("\n") { it.code }
                                                copyToClipboard(context, "Vela Access Keys", joined)
                                                onNotice("Copied ${unusedKeys.size} unused keys to clipboard")
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("copy_all_keys_button")
                                        ) {
                                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Copy All Unused Keys (${unusedKeys.size})")
                                        }
                                    }
                                }
                            }
                        }

                        if (accessKeys.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.Key,
                                    title = "No Access Keys Issued",
                                    subtitle = "Tap Generate 100 to create random single-use keys for single-device activation."
                                )
                            }
                        } else {
                            items(accessKeys, key = { it.code }) { keyRec ->
                                AccessKeyRowCard(
                                    record = keyRec,
                                    onCopy = {
                                        copyToClipboard(context, "Vela Key", keyRec.code)
                                        onNotice("Copied ${keyRec.code}")
                                    },
                                    onDelete = { onAdminDeleteKey(keyRec.code) }
                                )
                            }
                        }
                    } else {
                        item {
                            AdminNoticePublisherCard(
                                current = emergencyNotice,
                                isWorking = isWorking,
                                onPublish = onAdminPublishNotice,
                                onClear = onAdminClearNotice
                            )
                        }
                    }
                }
            }

            2 -> {
                item {
                    Button(
                        onClick = { showWipeDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wipe_session_button")
                    ) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("${stringResource(R.string.wipe_session)} (${activeProfile?.name ?: "Session"})")
                    }
                }

                item {
                    Text(
                        text = "${stringResource(R.string.tab_bookmarks)} (${bookmarks.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                if (bookmarks.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Outlined.BookmarkBorder,
                            title = stringResource(R.string.empty_bookmarks_title),
                            subtitle = stringResource(R.string.empty_bookmarks_tip)
                        )
                    }
                } else {
                    items(bookmarks, key = { "bm_${it.id}" }) { item ->
                        SavedVaultRow(
                            title = item.title,
                            subtitle = UrlSanitizer.extractHostDisplay(item.url),
                            meta = null,
                            isBookmark = true,
                            onOpen = { onOpenUrl(item.url) },
                            onDelete = { onDeleteBookmark(item.id) }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${stringResource(R.string.tab_history)} (${history.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                if (history.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Outlined.History,
                            title = stringResource(R.string.empty_history_title),
                            subtitle = stringResource(R.string.empty_history_tip)
                        )
                    }
                } else {
                    items(history, key = { "hist_${it.id}" }) { entry ->
                        val formatted = remember(entry.visitedAt) {
                            DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(entry.visitedAt))
                        }
                        SavedVaultRow(
                            title = entry.title,
                            subtitle = UrlSanitizer.extractHostDisplay(entry.url),
                            meta = formatted,
                            isBookmark = false,
                            onOpen = { onOpenUrl(entry.url) },
                            onDelete = { onDeleteHistory(entry.id) }
                        )
                    }
                }
            }
        }
    }

    if (showWipeDialog) {
        WipeSessionDialog(
            profileName = activeProfile?.name ?: "Active Session",
            onDismiss = { showWipeDialog = false },
            onConfirm = { includeHistory ->
                showWipeDialog = false
                onWipeSession(includeHistory)
            }
        )
    }

    pendingStatusAction?.let { action ->
        AdminStatusActionDialog(
            action = action,
            onDismiss = { pendingStatusAction = null },
            onConfirm = { targetUid, status, reason, resetDevice, expiresAtMillis ->
                pendingStatusAction = null
                onAdminUpdateStatus(targetUid, status, reason, resetDevice, expiresAtMillis)
            }
        )
    }
}

@Composable
private fun AdminNoticePublisherCard(
    current: EmergencyNotice?,
    isWorking: Boolean,
    onPublish: (
        active: Boolean,
        blocking: Boolean,
        title: String,
        message: String,
        actionLabel: String,
        actionUrl: String,
        minVersionCode: Long,
        latestVersionName: String
    ) -> Unit,
    onClear: () -> Unit
) {
    var title by remember(current?.updatedAt) { mutableStateOf(current?.title.orEmpty()) }
    var message by remember(current?.updatedAt) { mutableStateOf(current?.message.orEmpty()) }
    var actionLabel by remember(current?.updatedAt) { mutableStateOf(current?.actionLabel.orEmpty()) }
    var actionUrl by remember(current?.updatedAt) { mutableStateOf(current?.actionUrl.orEmpty()) }
    var blocking by remember(current?.updatedAt) { mutableStateOf(current?.blocking ?: false) }
    var minVersionCodeText by remember(current?.updatedAt) {
        mutableStateOf(
            current?.minVersionCode?.takeIf { it > 0L }?.toString().orEmpty()
        )
    }
    var latestVersionName by remember(current?.updatedAt) {
        mutableStateOf(current?.latestVersionName.orEmpty())
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (current?.active == true) VelaAmber.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant
        ),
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
                    Icon(Icons.Rounded.Campaign, contentDescription = null, tint = VelaAmber)
                    Text(
                        text = "Emergency Notice & Updates",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                StatusPill(
                    text = if (current?.active == true) "LIVE" else "OFF",
                    color = if (current?.active == true) VelaAmber else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Current build: v${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE}). Set a higher Min Version Code to block all older APKs and force users to update. Your Admin device is never blocked.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = {
                    val nextCode = BuildConfig.VERSION_CODE + 1
                    title = "Update Your App"
                    message = "Please update Vela Browser from the official website to continue."
                    actionLabel = "Update Your App"
                    actionUrl = "https://velabrowser.site.je"
                    minVersionCodeText = nextCode.toString()
                    latestVersionName = "$nextCode.0"
                    blocking = false
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_notice_update_preset_button")
            ) {
                Text("Use \"Update App from Website\" Preset")
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Notice Title") },
                placeholder = { Text("Update Your App") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_notice_title_input")
            )
            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                label = { Text("Notice Message") },
                placeholder = { Text("Update app from velabrowser.site.je") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("admin_notice_message_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = minVersionCodeText,
                    onValueChange = { raw -> minVersionCodeText = raw.filter { it.isDigit() }.take(7) },
                    label = { Text("Min Version Code") },
                    placeholder = { Text("${BuildConfig.VERSION_CODE + 1}") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_notice_min_version_input")
                )
                OutlinedTextField(
                    value = latestVersionName,
                    onValueChange = { latestVersionName = it.take(40) },
                    label = { Text("Latest Version") },
                    placeholder = { Text("${BuildConfig.VERSION_CODE + 1}.0") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_notice_latest_version_input")
                )
            }
            OutlinedTextField(
                value = actionLabel,
                onValueChange = { actionLabel = it },
                label = { Text("Button Text (Optional)") },
                placeholder = { Text("Update Your App") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = actionUrl,
                onValueChange = { actionUrl = it },
                label = { Text("Website URL (Optional)") },
                placeholder = { Text("https://velabrowser.site.je") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Force Block All Users", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Locks all regular users regardless of version until cleared",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = blocking,
                    onCheckedChange = { blocking = it },
                    modifier = Modifier.testTag("admin_notice_blocking_switch")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    enabled = !isWorking && title.isNotBlank() && message.isNotBlank(),
                    onClick = {
                        val minCode = minVersionCodeText.toLongOrNull()?.coerceIn(0L, 1_000_000L) ?: 0L
                        onPublish(
                            true,
                            blocking,
                            title,
                            message,
                            actionLabel,
                            actionUrl,
                            minCode,
                            latestVersionName.trim()
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_notice_publish_button")
                ) {
                    Text("Send Live Notice")
                }
                if (current?.active == true) {
                    OutlinedButton(
                        enabled = !isWorking,
                        onClick = onClear,
                        modifier = Modifier.testTag("admin_notice_clear_button")
                    ) {
                        Text("Clear")
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudSignedInCard(
    account: CloudAccount,
    isAdmin: Boolean,
    deviceId: String,
    nowMs: Long,
    onSignOut: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, VelaTeal.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(VelaTeal.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = account.displayName.firstOrNull()?.uppercase()
                            ?: account.email.firstOrNull()?.uppercase() ?: "U",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = VelaTeal
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = account.displayName.ifBlank { "Google User" },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        StatusPill(
                            text = if (isAdmin) "ADMIN" else account.status,
                            color = cloudStatusColor(account.status)
                        )
                    }
                    Text(
                        text = account.email,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhoneAndroid,
                    contentDescription = null,
                    tint = VelaTeal,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "Cloud Device Binding (1 email = 1 device)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = account.boundDeviceId.ifBlank { deviceId },
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (account.redeemedKeyCode.isNotBlank()) {
                Text(
                    text = "Activated via Key: ${account.redeemedKeyCode}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = VelaEmerald
                )
            }

            if (!isAdmin) {
                val remaining = account.remainingExpiryMillis(nowMs)
                val expiryText = if (account.statusExpiresAt != null && remaining != null) {
                    "Access Valid Until: ${StatusExpiryFormatter.formatDateTime(account.statusExpiresAt)} (${StatusExpiryFormatter.formatRemaining(remaining)})"
                } else {
                    "Access Duration: Permanent"
                }
                Text(
                    text = expiryText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = if (remaining != null && remaining <= 3_600_000L) VelaAmber else VelaTeal
                )
            }

            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_logout_button")
            ) {
                Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }
}

@Composable
private fun AdminCloudUserCard(
    account: CloudAccount,
    isSelfAdmin: Boolean,
    nowMs: Long,
    onApprove: () -> Unit,
    onDecline: () -> Unit,
    onSuspend: () -> Unit,
    onResetDevice: () -> Unit,
    onEditTimer: () -> Unit,
    onDelete: () -> Unit
) {
    val badgeColor = cloudStatusColor(account.status)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = account.displayName.ifBlank { account.email.substringBefore("@") },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = account.email,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusPill(
                    text = if (isSelfAdmin) "ADMIN" else account.status,
                    color = badgeColor
                )
            }

            Text(
                text = "Device: ${account.boundDeviceId.ifBlank { "Reset (awaiting bind)" }}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (account.suspensionReason.isNotBlank()) {
                Text(
                    text = "Reason: ${account.suspensionReason}",
                    style = MaterialTheme.typography.labelSmall,
                    color = VelaRose
                )
            }

            if (!isSelfAdmin) {
                val remaining = account.remainingExpiryMillis(nowMs)
                val timerText = if (account.statusExpiresAt != null && remaining != null) {
                    val label = if (account.status == AccountStatus.APPROVED) "Expires" else "Ends"
                    "$label: ${StatusExpiryFormatter.formatDateTime(account.statusExpiresAt)} (${StatusExpiryFormatter.formatRemaining(remaining)})"
                } else {
                    "Duration: Permanent"
                }
                val timerColor = when {
                    remaining == null -> MaterialTheme.colorScheme.onSurfaceVariant
                    remaining <= 0L -> VelaRose
                    account.status == AccountStatus.APPROVED -> VelaEmerald
                    else -> VelaAmber
                }
                Text(
                    text = timerText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = timerColor
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (account.status != AccountStatus.APPROVED) {
                        Button(
                            onClick = onApprove,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VelaEmerald.copy(alpha = 0.2f),
                                contentColor = VelaEmerald
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Approve", maxLines = 1)
                        }
                    }
                    if (account.status == AccountStatus.PENDING) {
                        OutlinedButton(
                            onClick = onDecline,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Decline", maxLines = 1)
                        }
                    } else if (account.status == AccountStatus.APPROVED) {
                        OutlinedButton(
                            onClick = onSuspend,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Suspend", maxLines = 1)
                        }
                    } else {
                        TextButton(
                            onClick = onResetDevice,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset Device", maxLines = 1)
                        }
                    }
                    IconButton(
                        onClick = onEditTimer,
                        modifier = Modifier.testTag("admin_edit_timer_${account.userId}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = "Set status expiry timer",
                            tint = VelaTeal
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete account",
                            tint = VelaRose
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccessKeyRowCard(
    record: AccessKeyRecord,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    val color = if (record.used) VelaRose else VelaEmerald
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, color.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = record.code,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (record.used) {
                        "Used by ${record.redeemedByEmail} • ${record.boundDeviceId}"
                    } else {
                        "Unused • Single-use"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (record.used) VelaRose else VelaEmerald,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!record.used) {
                IconButton(onClick = onCopy) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy key", modifier = Modifier.size(18.dp))
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete key",
                    tint = VelaRose,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SavedVaultRow(
    title: String,
    subtitle: String,
    meta: String?,
    isBookmark: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isBookmark) Icons.Rounded.Bookmark else Icons.Outlined.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (meta != null) {
                        Text(
                            text = "• $meta",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_vault_item")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_item),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun cloudStatusColor(status: String): Color = when (status) {
    AccountStatus.APPROVED -> VelaEmerald
    AccountStatus.PENDING -> VelaAmber
    AccountStatus.DECLINED, AccountStatus.SUSPENDED -> VelaRose
    else -> VelaTeal
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
