package com.wecontrol.router.data.model

import kotlinx.serialization.Serializable

enum class RouterModel(val id: String) {
    AUTO("auto"),
    HUAWEI_DG8045("huawei_dg8045"),
    HUAWEI_HG633("huawei_hg633"),
    ZTE_H168N("zte_h168n"),
    ZTE_F670L("zte_f670l"),
    ZTE_H108N("zte_h108n"),
    DEMO("demo");

    companion object {
        fun fromId(id: String?): RouterModel =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class AppLanguage(val code: String) {
    SYSTEM("system"),
    ARABIC("ar"),
    ENGLISH("en");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ARABIC
    }
}

enum class AppTheme(val code: String) {
    SYSTEM("system"),
    DARK("dark"),
    LIGHT("light");

    companion object {
        fun fromCode(code: String?): AppTheme =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

enum class ConnectionType {
    WIFI_24G,
    WIFI_5G,
    LAN,
    UNKNOWN
}

enum class DeviceType {
    PHONE,
    LAPTOP,
    TV,
    TABLET,
    CONSOLE,
    IOT,
    UNKNOWN
}

enum class SignalQuality {
    EXCELLENT,
    GOOD,
    FAIR,
    POOR
}

data class RouterCredentials(
    val host: String = "192.168.1.1",
    val username: String = "admin",
    val password: String = "",
    val model: RouterModel = RouterModel.AUTO,
    val useHttps: Boolean = false,
    val remember: Boolean = true
)

data class RouterSession(
    val host: String,
    val useHttps: Boolean,
    val resolvedModel: RouterModel,
    val modelDisplayName: String,
    val token: String = "",
    val isDemo: Boolean = false
)

data class RouterCapabilities(
    val supportsLineStats: Boolean = true,
    val supportsDualBandWifi: Boolean = true,
    val supportsMacBlocking: Boolean = true,
    val supportsQoS: Boolean = true,
    val supportsUsageStats: Boolean = true,
    val supportsReboot: Boolean = true
)

data class SystemInfo(
    val modelName: String = "",
    val manufacturer: String = "",
    val serialNumber: String = "",
    val hardwareVersion: String = "",
    val firmwareVersion: String = "",
    val uptimeSeconds: Long = 0L,
    val wanIp: String = "",
    val wanStatus: String = "Disconnected",
    val isOnline: Boolean = false,
    val gateway: String = "",
    val dnsServers: List<String> = emptyList(),
    val macAddress: String = ""
)

data class LineStats(
    val status: String = "Up",
    val modulation: String = "VDSL2",
    val downActualKbps: Int = 0,
    val upActualKbps: Int = 0,
    val downMaxKbps: Int = 0,
    val upMaxKbps: Int = 0,
    val downSnrDb: Double = 0.0,
    val upSnrDb: Double = 0.0,
    val downAttenuationDb: Double = 0.0,
    val upAttenuationDb: Double = 0.0,
    val downPowerDbm: Double = 0.0,
    val upPowerDbm: Double = 0.0,
    val crcErrorsDown: Long = 0L,
    val crcErrorsUp: Long = 0L,
    val fecErrorsDown: Long = 0L,
    val fecErrorsUp: Long = 0L,
    val isFiber: Boolean = false,
    val opticalRxPowerDbm: Double? = null,
    val opticalTxPowerDbm: Double? = null,
    val opticalVoltageVolts: Double? = null,
    val opticalTemperatureCelsius: Double? = null
) {
    val downActualMbps: Double get() = downActualKbps / 1000.0
    val upActualMbps: Double get() = upActualKbps / 1000.0
    val downMaxMbps: Double get() = downMaxKbps / 1000.0
    val upMaxMbps: Double get() = upMaxKbps / 1000.0

    fun downSnrQuality(): SignalQuality = when {
        downSnrDb >= 15.0 -> SignalQuality.EXCELLENT
        downSnrDb >= 10.0 -> SignalQuality.GOOD
        downSnrDb >= 6.0 -> SignalQuality.FAIR
        else -> SignalQuality.POOR
    }

    fun opticalRxQuality(): SignalQuality = when {
        opticalRxPowerDbm == null -> SignalQuality.POOR
        opticalRxPowerDbm >= -24.0 -> SignalQuality.EXCELLENT
        opticalRxPowerDbm >= -27.0 -> SignalQuality.GOOD
        opticalRxPowerDbm >= -29.0 -> SignalQuality.FAIR
        else -> SignalQuality.POOR
    }
}

@Serializable
data class ConnectedDevice(
    val id: String,
    val hostName: String,
    val nickname: String = "",
    val ipAddress: String,
    val macAddress: String,
    val connectionTypeName: String = ConnectionType.WIFI_24G.name,
    val deviceTypeName: String = DeviceType.UNKNOWN.name,
    val rssiDbm: Int = -55,
    val isActive: Boolean = true,
    val isBlocked: Boolean = false,
    val downLimitKbps: Int = 0, // 0 = unlimited
    val upLimitKbps: Int = 0,
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L
) {
    val connectionType: ConnectionType
        get() = runCatching { ConnectionType.valueOf(connectionTypeName) }.getOrDefault(ConnectionType.UNKNOWN)

    val deviceType: DeviceType
        get() = runCatching { DeviceType.valueOf(deviceTypeName) }.getOrDefault(DeviceType.UNKNOWN)

    val displayName: String
        get() = nickname.ifBlank { hostName.ifBlank { ipAddress } }
}

data class WifiBandConfig(
    val id: String = "1",
    val is5GHz: Boolean = false,
    val enabled: Boolean = true,
    val ssid: String = "",
    val password: String = "",
    val hidden: Boolean = false,
    val securityMode: String = "WPA2-PSK",
    val channel: Int = 0, // 0 = Auto
    val bandwidthMhz: String = "Auto"
)

data class WifiConfig(
    val band24: WifiBandConfig = WifiBandConfig(id = "1", is5GHz = false),
    val band5: WifiBandConfig? = null
)

data class UsageSummary(
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L,
    val dailyHistoryGb: List<Float> = emptyList(),
    val quotaGb: Int = 250
) {
    val rxGb: Double get() = rxBytes / (1024.0 * 1024.0 * 1024.0)
    val txGb: Double get() = txBytes / (1024.0 * 1024.0 * 1024.0)
    val totalGb: Double get() = (rxBytes + txBytes) / (1024.0 * 1024.0 * 1024.0)
    val quotaProgress: Float
        get() = if (quotaGb <= 0) 0f else (totalGb / quotaGb).toFloat().coerceIn(0f, 1f)
}

data class PhoneNetworkInfo(
    val ssid: String = "",
    val localIp: String = "",
    val gatewayIp: String = "192.168.1.1",
    val dnsServers: List<String> = emptyList(),
    val rssiDbm: Int = -50,
    val linkSpeedMbps: Int = 0,
    val frequencyMhz: Int = 0,
    val isWifiConnected: Boolean = false
)

data class PingSample(
    val sequence: Int,
    val latencyMs: Double?,
    val success: Boolean
)

data class PingResult(
    val host: String,
    val samples: List<PingSample> = emptyList(),
    val isRunning: Boolean = false
) {
    val successfulLatencies: List<Double>
        get() = samples.mapNotNull { if (it.success) it.latencyMs else null }
    val avgMs: Double
        get() = if (successfulLatencies.isEmpty()) 0.0 else successfulLatencies.average()
    val minMs: Double
        get() = successfulLatencies.minOrNull() ?: 0.0
    val maxMs: Double
        get() = successfulLatencies.maxOrNull() ?: 0.0
    val lossPercent: Int
        get() = if (samples.isEmpty()) 0 else {
            val lost = samples.count { !it.success }
            ((lost * 100.0) / samples.size).toInt()
        }
}

data class LanScanHost(
    val ip: String,
    val hostName: String,
    val responseMs: Long
)

data class DashboardSnapshot(
    val systemInfo: SystemInfo = SystemInfo(),
    val lineStats: LineStats = LineStats(),
    val devices: List<ConnectedDevice> = emptyList(),
    val wifiConfig: WifiConfig = WifiConfig(),
    val usageSummary: UsageSummary = UsageSummary(),
    val capabilities: RouterCapabilities = RouterCapabilities(),
    val lastUpdatedMillis: Long = 0L
)
