package com.wecontrol.router.data.driver

import com.wecontrol.router.data.model.ConnectedDevice
import com.wecontrol.router.data.model.ConnectionType
import com.wecontrol.router.data.model.DeviceType
import com.wecontrol.router.data.model.LineStats
import com.wecontrol.router.data.model.RouterCapabilities
import com.wecontrol.router.data.model.RouterCredentials
import com.wecontrol.router.data.model.RouterModel
import com.wecontrol.router.data.model.RouterSession
import com.wecontrol.router.data.model.SystemInfo
import com.wecontrol.router.data.model.UsageSummary
import com.wecontrol.router.data.model.WifiBandConfig
import com.wecontrol.router.data.model.WifiConfig
import kotlinx.coroutines.delay
import kotlin.random.Random

/**
 * Full-featured simulator representing a WE Huawei DG8045 VDSL2 router so every
 * screen and action can be tested offline without a physical router.
 */
class DemoRouterDriver : RouterDriver {

    override val capabilities = RouterCapabilities(
        supportsLineStats = true,
        supportsDualBandWifi = true,
        supportsMacBlocking = true,
        supportsQoS = true,
        supportsUsageStats = true,
        supportsReboot = true
    )

    private var uptimeBase = 4 * 86400L + 7 * 3600L + 23 * 60L
    private var rxBytes = (142.4 * 1024 * 1024 * 1024).toLong()
    private var txBytes = (18.7 * 1024 * 1024 * 1024).toLong()

    private var wifiConfig = WifiConfig(
        band24 = WifiBandConfig(
            id = "1",
            is5GHz = false,
            enabled = true,
            ssid = "WE_Home_2.4G",
            password = "WeHome@2026",
            hidden = false,
            securityMode = "WPA2-PSK",
            channel = 6,
            bandwidthMhz = "20/40 MHz"
        ),
        band5 = WifiBandConfig(
            id = "2",
            is5GHz = true,
            enabled = true,
            ssid = "WE_Home_5G",
            password = "WeHome@2026",
            hidden = false,
            securityMode = "WPA2-PSK",
            channel = 36,
            bandwidthMhz = "80 MHz"
        )
    )

    private val devices = mutableListOf(
        ConnectedDevice(
            id = "1",
            hostName = "Ahmed-Phone",
            ipAddress = "192.168.1.101",
            macAddress = "A4:5E:60:C1:8F:12",
            connectionTypeName = ConnectionType.WIFI_5G.name,
            deviceTypeName = DeviceType.PHONE.name,
            rssiDbm = -44,
            rxBytes = 14_200_000_000L,
            txBytes = 1_650_000_000L
        ),
        ConnectedDevice(
            id = "2",
            hostName = "Work-Laptop",
            ipAddress = "192.168.1.104",
            macAddress = "3C:7C:3F:92:11:AB",
            connectionTypeName = ConnectionType.WIFI_5G.name,
            deviceTypeName = DeviceType.LAPTOP.name,
            rssiDbm = -51,
            downLimitKbps = 0,
            upLimitKbps = 0,
            rxBytes = 38_900_000_000L,
            txBytes = 9_400_000_000L
        ),
        ConnectedDevice(
            id = "3",
            hostName = "Samsung-SmartTV",
            ipAddress = "192.168.1.108",
            macAddress = "64:1C:B0:45:DE:21",
            connectionTypeName = ConnectionType.LAN.name,
            deviceTypeName = DeviceType.TV.name,
            rssiDbm = -30,
            downLimitKbps = 15000,
            upLimitKbps = 2000,
            rxBytes = 64_100_000_000L,
            txBytes = 1_100_000_000L
        ),
        ConnectedDevice(
            id = "4",
            hostName = "PS5-LivingRoom",
            ipAddress = "192.168.1.112",
            macAddress = "BC:D1:D3:77:0A:4F",
            connectionTypeName = ConnectionType.LAN.name,
            deviceTypeName = DeviceType.CONSOLE.name,
            rssiDbm = -30,
            rxBytes = 18_300_000_000L,
            txBytes = 2_400_000_000L
        ),
        ConnectedDevice(
            id = "5",
            hostName = "Kids-Tablet",
            ipAddress = "192.168.1.115",
            macAddress = "F8:FF:C2:20:65:9C",
            connectionTypeName = ConnectionType.WIFI_24G.name,
            deviceTypeName = DeviceType.TABLET.name,
            rssiDbm = -63,
            downLimitKbps = 5000,
            upLimitKbps = 1000,
            rxBytes = 6_400_000_000L,
            txBytes = 750_000_000L
        ),
        ConnectedDevice(
            id = "6",
            hostName = "Guest-Android",
            ipAddress = "192.168.1.123",
            macAddress = "D0:37:45:8A:33:E0",
            connectionTypeName = ConnectionType.WIFI_24G.name,
            deviceTypeName = DeviceType.PHONE.name,
            rssiDbm = -72,
            isBlocked = true,
            isActive = false,
            rxBytes = 510_000_000L,
            txBytes = 42_000_000L
        )
    )

    override suspend fun login(credentials: RouterCredentials): Result<RouterSession> {
        delay(350)
        return Result.success(
            RouterSession(
                host = credentials.host.ifBlank { "192.168.1.1" },
                useHttps = false,
                resolvedModel = RouterModel.DEMO,
                modelDisplayName = "WE Huawei DG8045 (Demo)",
                token = "demo-token",
                isDemo = true
            )
        )
    }

    override suspend fun logout(): Result<Unit> = Result.success(Unit)

    override suspend fun getSystemInfo(): Result<SystemInfo> {
        delay(120)
        uptimeBase += 5
        return Result.success(
            SystemInfo(
                modelName = "DG8045 (WE VDSL2)",
                manufacturer = "Huawei",
                serialNumber = "WE2026DG8045DEMO",
                hardwareVersion = "VER.A",
                firmwareVersion = "V100R001C1306B112",
                uptimeSeconds = uptimeBase,
                wanIp = "197.48.132.74",
                wanStatus = "Connected",
                isOnline = true,
                gateway = "197.48.132.1",
                dnsServers = listOf("163.121.128.134", "163.121.128.135"),
                macAddress = "E4:68:A3:11:22:33"
            )
        )
    }

    override suspend fun getLineStats(): Result<LineStats> {
        delay(120)
        val jitter = Random.nextDouble(-0.3, 0.3)
        return Result.success(
            LineStats(
                status = "Up",
                modulation = "VDSL2 (Profile 17a)",
                downActualKbps = 68420,
                upActualKbps = 11240,
                downMaxKbps = 82600,
                upMaxKbps = 18400,
                downSnrDb = (14.2 + jitter).coerceAtLeast(6.0),
                upSnrDb = (16.8 + jitter).coerceAtLeast(6.0),
                downAttenuationDb = 11.4,
                upAttenuationDb = 5.8,
                downPowerDbm = 13.5,
                upPowerDbm = 8.2,
                crcErrorsDown = 12,
                crcErrorsUp = 1,
                fecErrorsDown = 348,
                fecErrorsUp = 19
            )
        )
    }

    override suspend fun getConnectedDevices(): Result<List<ConnectedDevice>> {
        delay(120)
        return Result.success(devices.toList())
    }

    override suspend fun setDeviceBlocked(device: ConnectedDevice, blocked: Boolean): Result<Unit> {
        delay(200)
        val index = devices.indexOfFirst { it.macAddress.equals(device.macAddress, ignoreCase = true) }
        if (index >= 0) {
            devices[index] = devices[index].copy(isBlocked = blocked, isActive = !blocked)
        }
        return Result.success(Unit)
    }

    override suspend fun getWifiConfig(): Result<WifiConfig> {
        delay(100)
        return Result.success(wifiConfig)
    }

    override suspend fun updateWifiBand(band: WifiBandConfig): Result<Unit> {
        delay(250)
        wifiConfig = if (band.is5GHz) {
            wifiConfig.copy(band5 = band)
        } else {
            wifiConfig.copy(band24 = band)
        }
        return Result.success(Unit)
    }

    override suspend fun setDeviceSpeedLimit(macAddress: String, downKbps: Int, upKbps: Int): Result<Unit> {
        delay(200)
        val index = devices.indexOfFirst { it.macAddress.equals(macAddress, ignoreCase = true) }
        if (index >= 0) {
            devices[index] = devices[index].copy(
                downLimitKbps = downKbps.coerceAtLeast(0),
                upLimitKbps = upKbps.coerceAtLeast(0)
            )
        }
        return Result.success(Unit)
    }

    override suspend fun getUsageStats(quotaGb: Int): Result<UsageSummary> {
        delay(100)
        rxBytes += Random.nextLong(5_000_000L, 18_000_000L)
        txBytes += Random.nextLong(800_000L, 3_000_000L)
        return Result.success(
            UsageSummary(
                rxBytes = rxBytes,
                txBytes = txBytes,
                dailyHistoryGb = listOf(4.2f, 6.8f, 5.1f, 9.4f, 7.6f, 11.2f, 6.3f),
                quotaGb = quotaGb
            )
        )
    }

    override suspend fun reboot(): Result<Unit> {
        delay(450)
        uptimeBase = 0L
        return Result.success(Unit)
    }
}
