package com.wecontrol.router.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tablet
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wecontrol.router.R
import com.wecontrol.router.data.model.ConnectedDevice
import com.wecontrol.router.data.model.ConnectionType
import com.wecontrol.router.data.model.DeviceType
import com.wecontrol.router.ui.components.LtrText
import com.wecontrol.router.ui.components.SignalBars
import com.wecontrol.router.ui.components.StatusPill
import com.wecontrol.router.ui.components.copyToClipboard
import com.wecontrol.router.ui.components.formatBytes
import com.wecontrol.router.ui.state.MainUiState
import com.wecontrol.router.ui.theme.BrandIndigo
import com.wecontrol.router.ui.theme.BrandTealDark
import com.wecontrol.router.ui.theme.StatusAmber
import com.wecontrol.router.ui.theme.StatusGreen
import com.wecontrol.router.ui.theme.StatusRed

private enum class DeviceFilter { ALL, WIFI_24, WIFI_5, LAN, BLOCKED }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicesScreen(
    uiState: MainUiState,
    onRefresh: () -> Unit,
    onToggleBlock: (ConnectedDevice) -> Unit,
    onSaveNickname: (String, String) -> Unit,
    onApplySpeedLimit: (String, Int, Int) -> Unit
) {
    val context = LocalContext.current
    val copiedMsg = stringResource(R.string.copied)
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(DeviceFilter.ALL) }
    var selectedDevice by remember { mutableStateOf<ConnectedDevice?>(null) }

    val allDevices = uiState.snapshot.devices
    val filtered = allDevices.filter { dev ->
        val matchesFilter = when (filter) {
            DeviceFilter.ALL -> true
            DeviceFilter.WIFI_24 -> dev.connectionType == ConnectionType.WIFI_24G
            DeviceFilter.WIFI_5 -> dev.connectionType == ConnectionType.WIFI_5G
            DeviceFilter.LAN -> dev.connectionType == ConnectionType.LAN
            DeviceFilter.BLOCKED -> dev.isBlocked
        }
        val q = searchQuery.trim().lowercase()
        val matchesQuery = q.isEmpty() ||
            dev.displayName.lowercase().contains(q) ||
            dev.ipAddress.contains(q) ||
            dev.macAddress.lowercase().contains(q)
        matchesFilter && matchesQuery
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${stringResource(R.string.devices_title)} (${allDevices.size})",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            IconButton(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.refresh))
            }
        }

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(stringResource(R.string.search_devices)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filter == DeviceFilter.ALL,
                onClick = { filter = DeviceFilter.ALL },
                label = { Text(stringResource(R.string.filter_all)) }
            )
            FilterChip(
                selected = filter == DeviceFilter.WIFI_24,
                onClick = { filter = DeviceFilter.WIFI_24 },
                label = { Text(stringResource(R.string.filter_24g)) }
            )
            FilterChip(
                selected = filter == DeviceFilter.WIFI_5,
                onClick = { filter = DeviceFilter.WIFI_5 },
                label = { Text(stringResource(R.string.filter_5g)) }
            )
            FilterChip(
                selected = filter == DeviceFilter.LAN,
                onClick = { filter = DeviceFilter.LAN },
                label = { Text(stringResource(R.string.filter_lan)) }
            )
            FilterChip(
                selected = filter == DeviceFilter.BLOCKED,
                onClick = { filter = DeviceFilter.BLOCKED },
                label = { Text(stringResource(R.string.filter_blocked)) }
            )
        }

        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.no_devices_found),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.macAddress + it.ipAddress }) { device ->
                    DeviceCard(
                        device = device,
                        onClick = { selectedDevice = device },
                        onToggleBlock = { onToggleBlock(device) }
                    )
                }
            }
        }
    }

    selectedDevice?.let { dev ->
        val fresh = allDevices.firstOrNull { it.macAddress == dev.macAddress } ?: dev
        DeviceDetailBottomSheet(
            device = fresh,
            onDismiss = { selectedDevice = null },
            onCopy = { label, value -> copyToClipboard(context, label, value, copiedMsg) },
            onSaveNickname = { nick -> onSaveNickname(fresh.macAddress, nick) },
            onApplySpeedLimit = { down, up -> onApplySpeedLimit(fresh.macAddress, down, up) },
            onToggleBlock = { onToggleBlock(fresh) }
        )
    }
}

@Composable
private fun DeviceCard(
    device: ConnectedDevice,
    onClick: () -> Unit,
    onToggleBlock: () -> Unit
) {
    val icon = deviceIcon(device.deviceType)
    val connBadge = when (device.connectionType) {
        ConnectionType.WIFI_24G -> "2.4G"
        ConnectionType.WIFI_5G -> "5G"
        ConnectionType.LAN -> "LAN"
        ConnectionType.UNKNOWN -> "?"
    }
    val connColor = when (device.connectionType) {
        ConnectionType.WIFI_5G -> BrandIndigo
        ConnectionType.WIFI_24G -> BrandTealDark
        ConnectionType.LAN -> StatusGreen
        ConnectionType.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (device.isBlocked) StatusRed.copy(alpha = 0.14f)
                        else connColor.copy(alpha = 0.14f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (device.isBlocked) StatusRed else connColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = device.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    StatusPill(text = connBadge, color = connColor, showDot = false)
                }
                Spacer(Modifier.height(2.dp))
                LtrText(
                    text = "${device.ipAddress}  •  ${device.macAddress}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (device.isBlocked) {
                        StatusPill(text = stringResource(R.string.device_blocked_badge), color = StatusRed)
                    } else if (device.downLimitKbps > 0 || device.upLimitKbps > 0) {
                        StatusPill(
                            text = "${device.downLimitKbps / 1000.0}↓ / ${device.upLimitKbps / 1000.0}↑ Mbps",
                            color = StatusAmber,
                            showDot = false
                        )
                    }
                    if (device.rxBytes + device.txBytes > 0) {
                        LtrText(
                            text = formatBytes(device.rxBytes + device.txBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                if (device.connectionType != ConnectionType.LAN && !device.isBlocked) {
                    SignalBars(rssiDbm = device.rssiDbm)
                    Spacer(Modifier.height(4.dp))
                }
                Switch(
                    checked = !device.isBlocked,
                    onCheckedChange = { onToggleBlock() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceDetailBottomSheet(
    device: ConnectedDevice,
    onDismiss: () -> Unit,
    onCopy: (String, String) -> Unit,
    onSaveNickname: (String) -> Unit,
    onApplySpeedLimit: (Int, Int) -> Unit,
    onToggleBlock: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nickname by remember(device.macAddress) { mutableStateOf(device.nickname) }
    var downMbps by remember(device.macAddress, device.downLimitKbps) {
        mutableFloatStateOf((device.downLimitKbps / 1000f).coerceIn(0f, 100f))
    }
    var upMbps by remember(device.macAddress, device.upLimitKbps) {
        mutableFloatStateOf((device.upLimitKbps / 1000f).coerceIn(0f, 50f))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = device.displayName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                StatusPill(
                    text = stringResource(if (device.isBlocked) R.string.device_blocked_badge else R.string.online),
                    color = if (device.isBlocked) StatusRed else StatusGreen
                )
            }

            // Copyable IP / MAC
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(stringResource(R.string.ip_address), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LtrText(device.ipAddress, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                }
                IconButton(onClick = { onCopy("IP", device.ipAddress) }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.copy), modifier = Modifier.size(18.dp))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(stringResource(R.string.mac_address), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LtrText(device.macAddress, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                }
                IconButton(onClick = { onCopy("MAC", device.macAddress) }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.copy), modifier = Modifier.size(18.dp))
                }
            }

            HorizontalDivider()

            // Custom Nickname
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text(stringResource(R.string.device_nickname)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                )
                Button(
                    onClick = { onSaveNickname(nickname) },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.save))
                }
            }

            HorizontalDivider()

            // Speed Limit (QoS)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = stringResource(R.string.speed_limit_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.download_limit), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = if (downMbps < 0.5f) stringResource(R.string.unlimited) else "${downMbps.toInt()} Mbps",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = downMbps,
                    onValueChange = { downMbps = it },
                    valueRange = 0f..100f
                )
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.upload_limit), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = if (upMbps < 0.5f) stringResource(R.string.unlimited) else "${upMbps.toInt()} Mbps",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = upMbps,
                    onValueChange = { upMbps = it },
                    valueRange = 0f..50f
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        downMbps = 0f
                        upMbps = 0f
                        onApplySpeedLimit(0, 0)
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.remove_limit))
                }
                Button(
                    onClick = {
                        onApplySpeedLimit((downMbps.toInt() * 1000), (upMbps.toInt() * 1000))
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.apply_limit))
                }
            }

            Button(
                onClick = onToggleBlock,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (device.isBlocked) StatusGreen else StatusRed
                )
            ) {
                Icon(
                    if (device.isBlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                    contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(if (device.isBlocked) R.string.unblock_device else R.string.block_device))
            }
        }
    }
}

private fun deviceIcon(type: DeviceType): ImageVector = when (type) {
    DeviceType.PHONE -> Icons.Rounded.Smartphone
    DeviceType.LAPTOP -> Icons.Rounded.Laptop
    DeviceType.TV -> Icons.Rounded.Tv
    DeviceType.TABLET -> Icons.Rounded.Tablet
    DeviceType.CONSOLE -> Icons.Rounded.SportsEsports
    DeviceType.IOT -> Icons.Rounded.Cable
    DeviceType.UNKNOWN -> Icons.Rounded.DevicesOther
}
