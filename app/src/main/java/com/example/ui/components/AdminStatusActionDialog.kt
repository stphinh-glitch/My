package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.cloud.CloudAccount
import com.example.data.cloud.ExpiryDurationPreset
import com.example.data.cloud.StatusExpiryFormatter
import com.example.data.local.AccountStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VelaAmber
import com.example.ui.theme.VelaEmerald
import com.example.ui.theme.VelaRose
import com.example.ui.theme.VelaTeal

data class PendingAdminStatusAction(
    val account: CloudAccount,
    val targetStatus: String,
    val resetDevice: Boolean = false,
    val initialReason: String = ""
)

@Composable
fun AdminStatusActionDialog(
    action: PendingAdminStatusAction,
    onDismiss: () -> Unit,
    onConfirm: (targetUid: String, status: String, reason: String, resetDevice: Boolean, expiresAtMillis: Long?) -> Unit
) {
    val isApprove = action.targetStatus == AccountStatus.APPROVED
    val isSuspend = action.targetStatus == AccountStatus.SUSPENDED
    val isDecline = action.targetStatus == AccountStatus.DECLINED

    var selectedPreset by remember(action) {
        mutableStateOf(ExpiryDurationPreset.PERMANENT)
    }
    var customAmountText by remember(action) { mutableStateOf("12") }
    var customUnit by remember(action) { mutableIntStateOf(1) } // 0 = Minutes, 1 = Hours, 2 = Days
    var reason by remember(action) {
        mutableStateOf(
            action.initialReason.ifBlank {
                when (action.targetStatus) {
                    AccountStatus.SUSPENDED -> "Suspended by Admin"
                    AccountStatus.DECLINED -> "Declined by Admin"
                    else -> ""
                }
            }
        )
    }

    val customAmount = customAmountText.toLongOrNull()?.takeIf { it > 0L }
    val customDurationMs = remember(customAmount, customUnit) {
        val amount = customAmount ?: return@remember null
        when (customUnit) {
            0 -> amount * 60_000L
            1 -> amount * 3_600_000L
            else -> amount * 24 * 3_600_000L
        }
    }

    val computedDurationMs: Long? = when (selectedPreset) {
        ExpiryDurationPreset.PERMANENT -> null
        ExpiryDurationPreset.CUSTOM -> customDurationMs
        else -> selectedPreset.durationMillis
    }

    val previewExpiresAt = remember(computedDurationMs) {
        computedDurationMs?.let { System.currentTimeMillis() + it }
    }

    val canConfirm = selectedPreset != ExpiryDurationPreset.CUSTOM || customDurationMs != null

    val accentColor = when {
        isApprove -> VelaEmerald
        isSuspend || isDecline -> VelaRose
        else -> VelaAmber
    }

    val dialogTitle = when {
        action.resetDevice -> "Reset Device & Approve"
        isApprove -> "Approve User"
        isSuspend -> "Suspend User"
        isDecline -> "Reject / Decline User"
        else -> "Update User Status"
    }

    val expiryEffectNote = when {
        previewExpiresAt == null -> "No expiration — stays ${action.targetStatus} until Admin changes it."
        isApprove -> "After timer expires, account auto-locks (SUSPENDED) on next check or app sync."
        isSuspend || isDecline -> "After timer expires, account moves back to PENDING for review or key activation."
        else -> "Applies until the selected time."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
                Text(dialogTitle)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = action.account.email,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "Set Duration / Expiry Time",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExpiryDurationPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = selectedPreset == preset,
                            onClick = { selectedPreset = preset },
                            label = { Text(preset.label, maxLines = 1) },
                            modifier = Modifier.testTag("expiry_preset_${preset.name.lowercase()}")
                        )
                    }
                }

                if (selectedPreset == ExpiryDurationPreset.CUSTOM) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customAmountText,
                            onValueChange = { raw ->
                                customAmountText = raw.filter { it.isDigit() }.take(4)
                            },
                            label = { Text("Amount") },
                            singleLine = true,
                            isError = customAmount == null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .width(100.dp)
                                .testTag("custom_expiry_amount_input")
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Min", "Hours", "Days").forEachIndexed { idx, label ->
                                FilterChip(
                                    selected = customUnit == idx,
                                    onClick = { customUnit = idx },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("custom_expiry_unit_${label.lowercase()}")
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (previewExpiresAt != null) {
                                "Expires: ${StatusExpiryFormatter.formatDateTime(previewExpiresAt)}"
                            } else {
                                "Duration: Permanent (No expiry)"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (previewExpiresAt != null) VelaTeal else accentColor
                        )
                        Text(
                            text = expiryEffectNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isSuspend || isDecline) {
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(200) },
                        label = { Text("Reason (shown to user)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_action_reason_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canConfirm,
                onClick = {
                    val finalExpiry = computedDurationMs?.let { System.currentTimeMillis() + it }
                    val finalReason = when {
                        isApprove -> ""
                        else -> reason.trim().ifBlank {
                            if (isSuspend) "Suspended by Admin" else "Declined by Admin"
                        }
                    }
                    onConfirm(action.account.userId, action.targetStatus, finalReason, action.resetDevice, finalExpiry)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = MaterialTheme.colorScheme.background
                ),
                modifier = Modifier.testTag("confirm_admin_status_button")
            ) {
                Text("Confirm", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
