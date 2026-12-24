package com.wecontrol.router.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.wecontrol.router.R
import com.wecontrol.router.data.model.WifiBandConfig
import com.wecontrol.router.ui.components.LtrText
import com.wecontrol.router.ui.components.generateWifiQrBitmap
import com.wecontrol.router.ui.state.MainUiState
import com.wecontrol.router.ui.theme.StatusAmber
import com.wecontrol.router.ui.theme.StatusGreen
import com.wecontrol.router.ui.theme.StatusRed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WifiScreen(
    uiState: MainUiState,
    onSaveBand: (WifiBandConfig) -> Unit
) {
    val wifiConfig = uiState.snapshot.wifiConfig
    val has5G = wifiConfig.band5 != null
    var selected5G by remember { mutableStateOf(false) }

    val sourceBand = if (selected5G && wifiConfig.band5 != null) wifiConfig.band5 else wifiConfig.band24
    var draft by remember(sourceBand) { mutableStateOf(sourceBand) }
    var showPassword by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }
    var channelMenuExpanded by remember { mutableStateOf(false) }
    var bandwidthMenuExpanded by remember { mutableStateOf(false) }

    val channels = if (draft.is5GHz) listOf(0, 36, 40, 44, 48, 149, 153, 157, 161)
    else listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13)
    val bandwidths = if (draft.is5GHz) listOf("Auto", "20 MHz", "40 MHz", "80 MHz")
    else listOf("Auto", "20 MHz", "40 MHz", "20/40 MHz")

    val passScore = calculatePasswordStrength(draft.password)
    val passColor = when {
        passScore >= 0.75f -> StatusGreen
        passScore >= 0.45f -> StatusAmber
        else -> StatusRed
    }
    val passLabel = stringResource(
        when {
            passScore >= 0.75f -> R.string.strength_strong
            passScore >= 0.45f -> R.string.strength_medium
            else -> R.string.strength_weak
        }
    )
    val isPasswordValid = draft.securityMode.equals("None", ignoreCase = true) || draft.password.length >= 8

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = stringResource(R.string.wifi_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        if (has5G) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !selected5G,
                    onClick = { selected5G = false },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    label = { Text(stringResource(R.string.band_24g)) }
                )
                SegmentedButton(
                    selected = selected5G,
                    onClick = { selected5G = true },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    label = { Text(stringResource(R.string.band_5g)) }
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Wifi,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.wifi_enabled),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Switch(
                        checked = draft.enabled,
                        onCheckedChange = { draft = draft.copy(enabled = it) }
                    )
                }

                OutlinedTextField(
                    value = draft.ssid,
                    onValueChange = { draft = draft.copy(ssid = it) },
                    label = { Text(stringResource(R.string.wifi_ssid)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                OutlinedTextField(
                    value = draft.password,
                    onValueChange = { draft = draft.copy(password = it) },
                    label = { Text(stringResource(R.string.wifi_password)) },
                    singleLine = true,
                    isError = !isPasswordValid,
                    supportingText = if (!isPasswordValid) {
                        { Text(stringResource(R.string.wifi_password_short)) }
                    } else null,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                // Password Strength Bar
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.password_strength),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = passLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = passColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { passScore },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = passColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.wifi_hide_ssid),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Switch(
                        checked = draft.hidden,
                        onCheckedChange = { draft = draft.copy(hidden = it) }
                    )
                }

                // Channel & Bandwidth selectors
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ExposedDropdownMenuBox(
                        expanded = channelMenuExpanded,
                        onExpandedChange = { channelMenuExpanded = !channelMenuExpanded },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = if (draft.channel == 0) stringResource(R.string.wifi_auto) else "${draft.channel}",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.wifi_channel)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(channelMenuExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                        ExposedDropdownMenu(
                            expanded = channelMenuExpanded,
                            onDismissRequest = { channelMenuExpanded = false }
                        ) {
                            channels.forEach { ch ->
                                DropdownMenuItem(
                                    text = { Text(if (ch == 0) stringResource(R.string.wifi_auto) else "$ch") },
                                    onClick = {
                                        draft = draft.copy(channel = ch)
                                        channelMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = bandwidthMenuExpanded,
                        onExpandedChange = { bandwidthMenuExpanded = !bandwidthMenuExpanded },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = draft.bandwidthMhz,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.wifi_bandwidth)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(bandwidthMenuExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                        ExposedDropdownMenu(
                            expanded = bandwidthMenuExpanded,
                            onDismissRequest = { bandwidthMenuExpanded = false }
                        ) {
                            bandwidths.forEach { bw ->
                                DropdownMenuItem(
                                    text = { Text(bw) },
                                    onClick = {
                                        draft = draft.copy(bandwidthMhz = bw)
                                        bandwidthMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = { onSaveBand(draft) },
                    enabled = !uiState.isSavingWifi && isPasswordValid && draft.ssid.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (uiState.isSavingWifi) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                    } else {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(stringResource(R.string.save_wifi))
                }
            }
        }

        // QR Code Share Button
        OutlinedButton(
            onClick = { showQrDialog = true },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(16.dp),
            enabled = draft.ssid.isNotBlank()
        ) {
            Icon(Icons.Rounded.QrCode2, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.share_qr))
        }
    }

    if (showQrDialog) {
        val qrBitmap = remember(draft.ssid, draft.password, draft.securityMode, draft.hidden) {
            generateWifiQrBitmap(draft.ssid, draft.password, draft.securityMode, draft.hidden)
        }
        AlertDialog(
            onDismissRequest = { showQrDialog = false },
            title = { Text(stringResource(R.string.share_qr)) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(220.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "Wi-Fi QR Code",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    LtrText(
                        text = draft.ssid,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (draft.password.isNotEmpty()) {
                        LtrText(
                            text = draft.password,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQrDialog = false }) {
                    Text(stringResource(R.string.close))
                }
            }
        )
    }
}

private fun calculatePasswordStrength(password: String): Float {
    if (password.isEmpty()) return 0f
    var score = 0f
    if (password.length >= 8) score += 0.35f
    if (password.length >= 12) score += 0.2f
    if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score += 0.15f
    if (password.any { it.isDigit() }) score += 0.15f
    if (password.any { !it.isLetterOrDigit() }) score += 0.15f
    return score.coerceIn(0f, 1f)
}
