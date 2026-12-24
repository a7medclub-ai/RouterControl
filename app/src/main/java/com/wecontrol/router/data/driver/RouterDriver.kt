package com.wecontrol.router.data.driver

import com.wecontrol.router.data.model.ConnectedDevice
import com.wecontrol.router.data.model.LineStats
import com.wecontrol.router.data.model.RouterCapabilities
import com.wecontrol.router.data.model.RouterCredentials
import com.wecontrol.router.data.model.RouterSession
import com.wecontrol.router.data.model.SystemInfo
import com.wecontrol.router.data.model.UsageSummary
import com.wecontrol.router.data.model.WifiBandConfig
import com.wecontrol.router.data.model.WifiConfig
import java.security.MessageDigest

interface RouterDriver {
    val capabilities: RouterCapabilities

    suspend fun login(credentials: RouterCredentials): Result<RouterSession>
    suspend fun logout(): Result<Unit>
    suspend fun getSystemInfo(): Result<SystemInfo>
    suspend fun getLineStats(): Result<LineStats>
    suspend fun getConnectedDevices(): Result<List<ConnectedDevice>>
    suspend fun setDeviceBlocked(device: ConnectedDevice, blocked: Boolean): Result<Unit>
    suspend fun getWifiConfig(): Result<WifiConfig>
    suspend fun updateWifiBand(band: WifiBandConfig): Result<Unit>
    suspend fun setDeviceSpeedLimit(macAddress: String, downKbps: Int, upKbps: Int): Result<Unit>
    suspend fun getUsageStats(quotaGb: Int): Result<UsageSummary>
    suspend fun reboot(): Result<Unit>
}

class RouterAuthException(message: String) : Exception(message)
class RouterUnsupportedException(message: String) : Exception(message)

internal object RouterHashUtils {
    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun sha256Base64Hex(input: String): String {
        val hex = sha256Hex(input)
        return android.util.Base64.encodeToString(hex.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
    }
}
