package com.wecontrol.router.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.NetworkPing
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wecontrol.router.R
import com.wecontrol.router.ui.components.LtrText
import com.wecontrol.router.ui.components.MetricCard
import com.wecontrol.router.ui.components.MiniBarChart
import com.wecontrol.router.ui.components.SectionHeader
import com.wecontrol.router.ui.components.SignalBars
import com.wecontrol.router.ui.components.StatusPill
import com.wecontrol.router.ui.components.formatUptime
import com.wecontrol.router.ui.state.MainUiState
import com.wecontrol.router.ui.theme.BrandIndigo
import com.wecontrol.router.ui.theme.BrandTeal
import com.wecontrol.router.ui.theme.BrandTealDark
import com.wecontrol.router.ui.theme.StatusAmber
import com.wecontrol.router.ui.theme.StatusGreen
import com.wecontrol.router.ui.theme.StatusRed

@Composable
fun DashboardScreen(
    uiState: MainUiState,
    isArabic: Boolean,
    onRefresh: () -> Unit,
    onRebootClick: () -> Unit,
    onOpenPing: () -> Unit,
    onOpenWebAdmin: () -> Unit,
    onOpenDevices: () -> Unit,
    onScanLan: () -> Unit
) {
    val snap = uiState.snapshot
    val sys = snap.systemInfo
    val line = snap.lineStats
    val usage = snap.usageSummary
    val activeDevices = snap.devices.count { !it.isBlocked }
    val blockedDevices = snap.devices.count { it.isBlocked }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.dashboard_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (uiState.session?.isDemo == true) {
                        Spacer(Modifier.height(4.dp))
                        StatusPill(
                            text = stringResource(R.string.demo_mode_badge),
                            color = StatusAmber
                        )
                    }
                }
                IconButton(onClick = onRefresh, enabled = !uiState.isRefreshing) {
                    if (uiState.isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.refresh))
                    }
                }
            }
        }

        // Router Hero Status Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = if (sys.isOnline) {
                                    listOf(BrandTealDark, BrandTeal)
                                } else {
                                    listOf(Color(0xFF475569), Color(0xFF334155))
                                }
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Router,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Column {
                                    LtrText(
                                        text = sys.modelName.ifBlank { uiState.session?.modelDisplayName ?: "Router" },
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    LtrText(
                                        text = uiState.session?.host ?: uiState.credentials.host,
                                        color = Color.White.copy(alpha = 0.85f),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                            StatusPill(
                                text = stringResource(if (sys.isOnline) R.string.online else R.string.offline),
                                color = if (sys.isOnline) Color(0xFFA7F3D0) else Color(0xFFFECACA)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            HeroInfoColumn(
                                label = stringResource(R.string.wan_ip),
                                value = sys.wanIp.ifBlank { "—" }
                            )
                            HeroInfoColumn(
                                label = stringResource(R.string.uptime),
                                value = formatUptime(sys.uptimeSeconds, isArabic),
                                isLtr = false
                            )
                            HeroInfoColumn(
                                label = stringResource(R.string.snr_margin),
                                value = if (line.downSnrDb > 0) "%.1f dB".format(line.downSnrDb) else "—"
                            )
                        }
                    }
                }
            }
        }

        // 2x2 Metrics Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricCard(
                    title = stringResource(R.string.download_sync),
                    value = if (line.downActualMbps > 0) "%.1f Mbps".format(line.downActualMbps) else "—",
                    subtitle = if (line.downMaxMbps > 0) "Max %.1f".format(line.downMaxMbps) else null,
                    icon = Icons.Rounded.ArrowDownward,
                    tint = StatusGreen,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = stringResource(R.string.upload_sync),
                    value = if (line.upActualMbps > 0) "%.1f Mbps".format(line.upActualMbps) else "—",
                    subtitle = if (line.upMaxMbps > 0) "Max %.1f".format(line.upMaxMbps) else null,
                    icon = Icons.Rounded.ArrowUpward,
                    tint = BrandIndigo,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricCard(
                    title = stringResource(R.string.connected_devices),
                    value = "$activeDevices",
                    icon = Icons.Rounded.Devices,
                    tint = BrandTealDark,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenDevices() }
                )
                MetricCard(
                    title = stringResource(R.string.blocked_count),
                    value = "$blockedDevices",
                    icon = Icons.Rounded.Block,
                    tint = StatusRed,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenDevices() }
                )
            }
        }

        // Quick Actions
        item {
            SectionHeader(title = stringResource(R.string.quick_actions))
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.RestartAlt,
                    label = stringResource(R.string.action_reboot),
                    tint = StatusRed,
                    onClick = onRebootClick,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.NetworkPing,
                    label = stringResource(R.string.action_ping),
                    tint = BrandIndigo,
                    onClick = onOpenPing,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.Radar,
                    label = stringResource(R.string.action_scan_lan),
                    tint = BrandTealDark,
                    onClick = onScanLan,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.OpenInBrowser,
                    label = stringResource(R.string.action_web_ui),
                    tint = StatusAmber,
                    onClick = onOpenWebAdmin,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Data Usage Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.usage_overview),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        LtrText(
                            text = "%.1f / %d GB".format(usage.totalGb, usage.quotaGb),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    LinearProgressIndicator(
                        progress = { usage.quotaProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50)),
                        color = when {
                            usage.quotaProgress > 0.85f -> StatusRed
                            usage.quotaProgress > 0.65f -> StatusAmber
                            else -> MaterialTheme.colorScheme.primary
                        },
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${stringResource(R.string.downloaded)}: %.1f GB".format(usage.rxGb),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${stringResource(R.string.uploaded)}: %.1f GB".format(usage.txGb),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (usage.dailyHistoryGb.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        MiniBarChart(values = usage.dailyHistoryGb)
                    }
                }
            }
        }

        // Phone Wi-Fi Connection Info
        item {
            val phone = uiState.phoneNetwork
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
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
                                Icons.Rounded.Wifi,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.phone_wifi_info),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (phone.isWifiConnected) {
                            SignalBars(rssiDbm = phone.rssiDbm)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PhoneInfoItem(stringResource(R.string.local_ip), phone.localIp.ifBlank { "—" })
                        PhoneInfoItem(stringResource(R.string.gateway_ip), phone.gatewayIp.ifBlank { "—" })
                        PhoneInfoItem(
                            stringResource(R.string.link_speed),
                            if (phone.linkSpeedMbps > 0) "${phone.linkSpeedMbps} Mbps" else "—"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroInfoColumn(label: String, value: String, isLtr: Boolean = true) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.78f)
        )
        Spacer(Modifier.height(2.dp))
        if (isLtr) {
            LtrText(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
        } else {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PhoneInfoItem(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        LtrText(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}
