package com.wecontrol.router.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.NetworkPing
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wecontrol.router.R
import com.wecontrol.router.data.model.SignalQuality
import com.wecontrol.router.ui.components.LtrText
import com.wecontrol.router.ui.components.PingLineChart
import com.wecontrol.router.ui.components.StatusPill
import com.wecontrol.router.ui.state.MainUiState
import com.wecontrol.router.ui.theme.BrandIndigo
import com.wecontrol.router.ui.theme.StatusAmber
import com.wecontrol.router.ui.theme.StatusGreen
import com.wecontrol.router.ui.theme.StatusRed

@Composable
fun LineStatsScreen(
    uiState: MainUiState,
    onRefresh: () -> Unit,
    onStartPing: (String) -> Unit,
    onScanLan: () -> Unit,
    onResetUsage: () -> Unit
) {
    val line = uiState.snapshot.lineStats
    val usage = uiState.snapshot.usageSummary
    val ping = uiState.pingResult
    var pingTarget by remember { mutableStateOf(ping.host.ifBlank { "8.8.8.8" }) }

    val snrQuality = line.downSnrQuality()
    val snrColor = when (snrQuality) {
        SignalQuality.EXCELLENT, SignalQuality.GOOD -> StatusGreen
        SignalQuality.FAIR -> StatusAmber
        SignalQuality.POOR -> StatusRed
    }
    val snrLabel = stringResource(
        when (snrQuality) {
            SignalQuality.EXCELLENT -> R.string.quality_excellent
            SignalQuality.GOOD -> R.string.quality_good
            SignalQuality.FAIR -> R.string.quality_fair
            SignalQuality.POOR -> R.string.quality_poor
        }
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.line_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.refresh))
                }
            }
        }

        // DSL Line Stats Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // DSL or Fiber Status Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = stringResource(R.string.dsl_status),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        StatusPill(
                            text = line.status.ifBlank { "Up" },
                            color = if (line.status.equals("Up", ignoreCase = true) || line.status.equals("Showtime", ignoreCase = true)) StatusGreen else StatusAmber
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stringResource(R.string.modulation), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LtrText(line.modulation, fontWeight = FontWeight.SemiBold)
                    }

                    // Fiber Optical Stats (Conditional)
                    if (line.isFiber) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Optical Rx Power", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val rxColor = when(line.opticalRxQuality()) {
                                SignalQuality.EXCELLENT, SignalQuality.GOOD -> StatusGreen
                                SignalQuality.FAIR -> StatusAmber
                                else -> StatusRed
                            }
                            Text(
                                text = "%.1f dBm".format(line.opticalRxPowerDbm ?: 0.0),
                                color = rxColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (line.opticalTxPowerDbm != null) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Optical Tx Power", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("%.1f dBm".format(line.opticalTxPowerDbm), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    } else {
                        // Download sync vs max
                        RateProgressRow(
                            label = stringResource(R.string.download_sync),
                            actualMbps = line.downActualMbps,
                            maxMbps = line.downMaxMbps,
                            color = StatusGreen
                        )

                        // Upload sync vs max
                        RateProgressRow(
                            label = stringResource(R.string.upload_sync),
                            actualMbps = line.upActualMbps,
                            maxMbps = line.upMaxMbps,
                            color = BrandIndigo
                        )
                    }

                    HorizontalDivider()

                    // Table header
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Spacer(Modifier.weight(1.4f))
                        Text(
                            text = stringResource(R.string.download_sync),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = stringResource(R.string.upload_sync),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    LineStatTableRow(
                        label = stringResource(R.string.snr_margin),
                        down = "%.1f dB".format(line.downSnrDb),
                        up = "%.1f dB".format(line.upSnrDb),
                        badgeText = if (line.downSnrDb > 0) snrLabel else null,
                        badgeColor = snrColor
                    )
                    LineStatTableRow(
                        label = stringResource(R.string.attenuation),
                        down = "%.1f dB".format(line.downAttenuationDb),
                        up = "%.1f dB".format(line.upAttenuationDb)
                    )
                    LineStatTableRow(
                        label = stringResource(R.string.output_power),
                        down = "%.1f dBm".format(line.downPowerDbm),
                        up = "%.1f dBm".format(line.upPowerDbm)
                    )
                    LineStatTableRow(
                        label = stringResource(R.string.crc_errors),
                        down = "${line.crcErrorsDown}",
                        up = "${line.crcErrorsUp}"
                    )
                    LineStatTableRow(
                        label = stringResource(R.string.fec_errors),
                        down = "${line.fecErrorsDown}",
                        up = "${line.fecErrorsUp}"
                    )
                }
            }
        }

        // Ping Tool Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.NetworkPing, contentDescription = null, tint = BrandIndigo)
                        Text(
                            text = stringResource(R.string.ping_tool_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            uiState.phoneNetwork.gatewayIp.ifBlank { "192.168.1.1" },
                            "8.8.8.8",
                            "1.1.1.1",
                            "google.com"
                        ).distinct().forEach { preset ->
                            AssistChip(
                                onClick = {
                                    pingTarget = preset
                                    onStartPing(preset)
                                },
                                label = { LtrText(preset, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = pingTarget,
                            onValueChange = { pingTarget = it },
                            label = { Text(stringResource(R.string.ping_host_label)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        Button(
                            onClick = { onStartPing(pingTarget) },
                            enabled = !ping.isRunning,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(52.dp)
                        ) {
                            if (ping.isRunning) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(stringResource(R.string.start_ping))
                            }
                        }
                    }

                    if (ping.samples.isNotEmpty()) {
                        PingLineChart(values = ping.successfulLatencies, lineColor = BrandIndigo)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StatChip(stringResource(R.string.ping_avg), "%.1f ms".format(ping.avgMs))
                            StatChip(stringResource(R.string.ping_min), "%.1f ms".format(ping.minMs))
                            StatChip(stringResource(R.string.ping_max), "%.1f ms".format(ping.maxMs))
                            StatChip(
                                stringResource(R.string.ping_loss),
                                "${ping.lossPercent}%",
                                valueColor = if (ping.lossPercent > 0) StatusRed else StatusGreen
                            )
                        }
                    }
                }
            }
        }

        // Usage Tracker Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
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
                            Icon(Icons.Rounded.DataUsage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = stringResource(R.string.usage_tracker_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(onClick = onResetUsage) {
                            Text(stringResource(R.string.reset_usage_counter))
                        }
                    }
                    LinearProgressIndicator(
                        progress = { usage.quotaProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatChip(stringResource(R.string.downloaded), "%.2f GB".format(usage.rxGb))
                        StatChip(stringResource(R.string.uploaded), "%.2f GB".format(usage.txGb))
                        StatChip(stringResource(R.string.total_usage), "%.2f / %d GB".format(usage.totalGb, usage.quotaGb))
                    }
                }
            }
        }

        // Local Subnet Scanner Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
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
                            Icon(Icons.Rounded.Radar, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = stringResource(R.string.lan_scan_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = onScanLan,
                            enabled = !uiState.isScanningLan,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (uiState.isScanningLan) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.scanning))
                            } else {
                                Text(stringResource(R.string.scan_now))
                            }
                        }
                    }

                    if (uiState.lanHosts.isNotEmpty()) {
                        uiState.lanHosts.forEach { host ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    LtrText(host.ip, fontWeight = FontWeight.SemiBold)
                                    if (host.hostName.isNotBlank()) {
                                        LtrText(
                                            host.hostName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                LtrText(
                                    "${host.responseMs} ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusGreen
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RateProgressRow(label: String, actualMbps: Double, maxMbps: Double, color: Color) {
    val progress = if (maxMbps > 0) (actualMbps / maxMbps).toFloat().coerceIn(0f, 1f) else 0f
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            LtrText(
                text = if (maxMbps > 0) "%.1f / %.1f Mbps".format(actualMbps, maxMbps)
                else "%.1f Mbps".format(actualMbps),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = color
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50)),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
private fun LineStatTableRow(
    label: String,
    down: String,
    up: String,
    badgeText: String? = null,
    badgeColor: Color = StatusGreen
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1.4f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            if (badgeText != null) {
                Spacer(Modifier.height(2.dp))
                StatusPill(text = badgeText, color = badgeColor, showDot = false)
            }
        }
        LtrText(down, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        LtrText(up, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun StatChip(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LtrText(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = valueColor)
    }
}
