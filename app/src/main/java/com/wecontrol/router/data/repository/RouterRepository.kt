package com.wecontrol.router.data.repository

import android.content.Context
import com.wecontrol.router.data.driver.DemoRouterDriver
import com.wecontrol.router.data.driver.HuaweiDriver
import com.wecontrol.router.data.driver.RouterDriver
import com.wecontrol.router.data.driver.ZteDriver
import com.wecontrol.router.data.local.PreferencesStore
import com.wecontrol.router.data.model.AppLanguage
import com.wecontrol.router.data.model.AppTheme
import com.wecontrol.router.data.model.ConnectedDevice
import com.wecontrol.router.data.model.DashboardSnapshot
import com.wecontrol.router.data.model.LanScanHost
import com.wecontrol.router.data.model.PhoneNetworkInfo
import com.wecontrol.router.data.model.PingSample
import com.wecontrol.router.data.model.RouterCredentials
import com.wecontrol.router.data.model.RouterModel
import com.wecontrol.router.data.model.RouterSession
import com.wecontrol.router.data.model.WifiBandConfig
import com.wecontrol.router.data.network.NetworkDiagnostics
import com.wecontrol.router.data.network.RouterDetector
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class RouterRepository(context: Context) {

    val prefs = PreferencesStore(context.applicationContext)
    val diagnostics = NetworkDiagnostics(context.applicationContext)

    private var activeDriver: RouterDriver = DemoRouterDriver()
    var currentSession: RouterSession? = null
        private set

    val languageFlow: Flow<AppLanguage> = prefs.languageFlow
    val themeFlow: Flow<AppTheme> = prefs.themeFlow
    val monthlyQuotaGbFlow: Flow<Int> = prefs.monthlyQuotaGbFlow
    val autoRefreshFlow: Flow<Boolean> = prefs.autoRefreshFlow

    suspend fun getSavedCredentials(): RouterCredentials = prefs.getSavedCredentials()

    fun getPhoneNetworkInfo(): PhoneNetworkInfo = diagnostics.getPhoneNetworkInfo()

    suspend fun detectRouterModel(host: String, useHttps: Boolean): RouterModel =
        RouterDetector.detect(host, useHttps)

    suspend fun connect(credentials: RouterCredentials): Result<RouterSession> {
        val resolvedModel = when (credentials.model) {
            RouterModel.AUTO -> RouterDetector.detect(credentials.host, credentials.useHttps)
            else -> credentials.model
        }

        val driver = createDriver(resolvedModel)
        val result = driver.login(credentials.copy(model = resolvedModel))
        return result.onSuccess { session ->
            activeDriver = driver
            currentSession = session
            if (!session.isDemo) {
                prefs.saveCredentials(credentials.copy(model = resolvedModel))
            }
        }
    }

    suspend fun connectDemo(): Result<RouterSession> {
        val demoDriver = DemoRouterDriver()
        val result = demoDriver.login(
            RouterCredentials(host = "192.168.1.1", username = "admin", model = RouterModel.DEMO)
        )
        return result.onSuccess { session ->
            activeDriver = demoDriver
            currentSession = session
        }
    }

    suspend fun disconnect() {
        runCatching { activeDriver.logout() }
        currentSession = null
    }

    suspend fun fetchSnapshot(): Result<DashboardSnapshot> {
        val quotaGb = prefs.monthlyQuotaGbFlow.first()
        val nicknames = prefs.getDeviceNicknames()
        val localLimits = prefs.getLocalSpeedLimits()
        val (offsetRx, offsetTx) = prefs.getUsageOffsets()

        val sysResult = activeDriver.getSystemInfo()
        val lineResult = activeDriver.getLineStats()
        val devicesResult = activeDriver.getConnectedDevices()
        val wifiResult = activeDriver.getWifiConfig()
        val usageResult = activeDriver.getUsageStats(quotaGb)

        // If every single call failed, surface the first failure
        if (sysResult.isFailure && lineResult.isFailure && devicesResult.isFailure) {
            return Result.failure(sysResult.exceptionOrNull() ?: Exception("Failed to fetch router data"))
        }

        val enrichedDevices = devicesResult.getOrDefault(emptyList()).map { dev ->
            val key = dev.macAddress.uppercase()
            val nick = nicknames[key].orEmpty()
            val localLimit = localLimits[key]?.split(",")
            val downLimit = dev.downLimitKbps.takeIf { it > 0 }
                ?: localLimit?.getOrNull(0)?.toIntOrNull() ?: 0
            val upLimit = dev.upLimitKbps.takeIf { it > 0 }
                ?: localLimit?.getOrNull(1)?.toIntOrNull() ?: 0
            dev.copy(
                nickname = nick,
                downLimitKbps = downLimit,
                upLimitKbps = upLimit
            )
        }

        val rawUsage = usageResult.getOrDefault(com.wecontrol.router.data.model.UsageSummary(quotaGb = quotaGb))
        val adjustedUsage = rawUsage.copy(
            rxBytes = (rawUsage.rxBytes - offsetRx).coerceAtLeast(0L),
            txBytes = (rawUsage.txBytes - offsetTx).coerceAtLeast(0L),
            quotaGb = quotaGb
        )

        return Result.success(
            DashboardSnapshot(
                systemInfo = sysResult.getOrDefault(com.wecontrol.router.data.model.SystemInfo()),
                lineStats = lineResult.getOrDefault(com.wecontrol.router.data.model.LineStats()),
                devices = enrichedDevices,
                wifiConfig = wifiResult.getOrDefault(com.wecontrol.router.data.model.WifiConfig()),
                usageSummary = adjustedUsage,
                capabilities = activeDriver.capabilities,
                lastUpdatedMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun setDeviceBlocked(device: ConnectedDevice, blocked: Boolean): Result<Unit> =
        activeDriver.setDeviceBlocked(device, blocked)

    suspend fun setDeviceNickname(macAddress: String, nickname: String) {
        prefs.setDeviceNickname(macAddress, nickname)
    }

    suspend fun setDeviceSpeedLimit(macAddress: String, downKbps: Int, upKbps: Int): Result<Unit> {
        val result = activeDriver.setDeviceSpeedLimit(macAddress, downKbps, upKbps)
        // Always persist user preference locally as well so it's reflected in UI
        if (result.isSuccess) {
            prefs.setLocalSpeedLimit(macAddress, downKbps, upKbps)
        }
        return result
    }

    suspend fun updateWifiBand(band: WifiBandConfig): Result<Unit> =
        activeDriver.updateWifiBand(band)

    suspend fun rebootRouter(): Result<Unit> = activeDriver.reboot()

    suspend fun resetLocalUsageCounter() {
        val quotaGb = prefs.monthlyQuotaGbFlow.first()
        val raw = activeDriver.getUsageStats(quotaGb).getOrNull() ?: return
        prefs.setUsageOffsets(raw.rxBytes, raw.txBytes)
    }

    fun pingHost(host: String, count: Int = 6): Flow<PingSample> = diagnostics.pingHost(host, count)

    suspend fun scanSubnet(gatewayIp: String): List<LanScanHost> = diagnostics.scanSubnet(gatewayIp)

    private fun createDriver(model: RouterModel): RouterDriver = when (model) {
        RouterModel.HUAWEI_DG8045 -> HuaweiDriver(RouterModel.HUAWEI_DG8045)
        RouterModel.HUAWEI_HG633 -> HuaweiDriver(RouterModel.HUAWEI_HG633)
        RouterModel.ZTE_F670L -> ZteDriver(RouterModel.ZTE_F670L)
        RouterModel.ZTE_H168N -> ZteDriver(RouterModel.ZTE_H168N)
        RouterModel.ZTE_H108N -> ZteDriver(RouterModel.ZTE_H108N)
        RouterModel.DEMO -> DemoRouterDriver()
        RouterModel.AUTO -> HuaweiDriver(RouterModel.HUAWEI_DG8045)
    }
}
