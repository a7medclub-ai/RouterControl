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
import com.wecontrol.router.data.network.HttpClientFactory
import com.wecontrol.router.data.network.InMemoryCookieJar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Driver for ZTE ZXHN routers commonly used with WE:
 * - H168N / H188A (modern Lua/XML interface: common_page login pages + _sessionTOKEN)
 * - H108N (legacy getpage.gch interface)
 */
class ZteDriver(
    private val modelHint: RouterModel = RouterModel.ZTE_H168N
) : RouterDriver {

    override val capabilities = RouterCapabilities(
        supportsLineStats = true,
        supportsDualBandWifi = modelHint == RouterModel.ZTE_H168N,
        supportsMacBlocking = true,
        supportsQoS = true,
        supportsUsageStats = true,
        supportsReboot = true
    )

    private val cookieJar = InMemoryCookieJar()
    private var client: OkHttpClient? = null
    private var baseUrl: String = ""
    private var sessionToken: String = ""
    private val isLegacy get() = modelHint == RouterModel.ZTE_H108N

    override suspend fun login(credentials: RouterCredentials): Result<RouterSession> =
        withContext(Dispatchers.IO) {
            runCatching {
                val host = credentials.host.trim()
                    .removePrefix("http://")
                    .removePrefix("https://")
                    .trimEnd('/')
                val scheme = if (credentials.useHttps) "https" else "http"
                baseUrl = "$scheme://$host"
                cookieJar.clear()
                client = HttpClientFactory.createForRouter(host, credentials.useHttps, cookieJar)

                if (isLegacy) {
                    loginLegacyH108N(credentials)
                } else {
                    loginModernLua(credentials)
                }

                val info = getSystemInfo().getOrNull()
                RouterSession(
                    host = host,
                    useHttps = credentials.useHttps,
                    resolvedModel = modelHint,
                    modelDisplayName = info?.modelName?.ifBlank { null }
                        ?: if (isLegacy) "ZTE ZXHN H108N" else "ZTE ZXHN H168N/H188A",
                    token = sessionToken
                )
            }
        }

    private fun loginModernLua(credentials: RouterCredentials) {
        // Step 1: Fetch login token XML
        val tokenXml = getText("/function_module/login_module/login_page/logintoken_lua.lua")
        val loginToken = Regex("<ajax_response_xml_root>([^<]+)</ajax_response_xml_root>")
            .find(tokenXml)?.groupValues?.get(1).orEmpty()

        val passwordHash = if (loginToken.isNotBlank()) {
            RouterHashUtils.sha256Hex(credentials.password + loginToken)
        } else {
            credentials.password
        }

        val form = FormBody.Builder()
            .add("action", "login")
            .add("Username", credentials.username)
            .add("Password", passwordHash)
            .build()

        val response = postForm("/", form)
        if (response.contains("login_error", ignoreCase = true) ||
            response.contains("incorrect", ignoreCase = true) ||
            response.contains("lockingTime", ignoreCase = true)
        ) {
            throw RouterAuthException("ZTE login failed. Check username/password or wait if locked.")
        }

        // Extract session token for subsequent write operations
        extractSessionToken(response)
        if (sessionToken.isBlank()) {
            val mainPage = runCatching { getText("/") }.getOrDefault("")
            extractSessionToken(mainPage)
        }
    }

    private fun loginLegacyH108N(credentials: RouterCredentials) {
        val landing = getText("/")
        val token = Regex("""Frm_Logintoken["']?\s*(?:value=|,)\s*["']?(\d+)""")
            .find(landing)?.groupValues?.get(1).orEmpty()

        val form = FormBody.Builder()
            .add("action", "login")
            .add("Username", credentials.username)
            .add("Password", credentials.password)
            .add("Frm_Logintoken", token)
            .add("frashnum", "1")
            .build()

        val response = postForm("/", form)
        if (response.contains("Frm_Logintoken") && response.contains("login")) {
            throw RouterAuthException("ZTE H108N login failed. Verify credentials.")
        }
        sessionToken = token
    }

    override suspend fun logout(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val form = FormBody.Builder()
                .add("IF_LogOff", "1")
                .add("_sessionTOKEN", sessionToken)
                .build()
            postForm("/", form)
            cookieJar.clear()
            Unit
        }
    }

    override suspend fun getSystemInfo(): Result<SystemInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val xml = runCatching {
                getText("/common_page/internet_wan_info_lua.lua")
            }.getOrDefault("")

            val wanIp = extractPara(xml, "IPAddress", "ExternalIPAddress", "IPv4Address")
            val status = extractPara(xml, "ConnStatus", "ConnectionStatus").ifBlank {
                if (wanIp.isNotBlank()) "Connected" else "Disconnected"
            }

            SystemInfo(
                modelName = extractPara(xml, "ModelName", "ProductClass").ifBlank {
                    if (isLegacy) "ZXHN H108N" else "ZXHN H168N / H188A"
                },
                manufacturer = "ZTE",
                serialNumber = extractPara(xml, "SerialNumber"),
                hardwareVersion = extractPara(xml, "HardwareVer"),
                firmwareVersion = extractPara(xml, "SoftwareVer"),
                uptimeSeconds = extractPara(xml, "UpTime").toLongOrNull() ?: 0L,
                wanIp = wanIp,
                wanStatus = status,
                isOnline = status.contains("connect", ignoreCase = true) || wanIp.isNotBlank(),
                gateway = extractPara(xml, "GateWay", "DefaultGateway"),
                dnsServers = listOfNotNull(
                    extractPara(xml, "DNS1").takeIf { it.isNotBlank() },
                    extractPara(xml, "DNS2").takeIf { it.isNotBlank() }
                ),
                macAddress = extractPara(xml, "MacAddress", "WorkIFMac")
            )
        }
    }

    override suspend fun getLineStats(): Result<LineStats> = withContext(Dispatchers.IO) {
        runCatching {
            val xml = getText("/common_page/internet_dsl_interface_lua.lua")
            val isFiber = xml.contains("Optical") || xml.contains("GPON") || xml.contains("RxPower")
            
            val rxPower = extractPara(xml, "RxPower", "OpticalRxPower").toDoubleOrNull()
            val txPower = extractPara(xml, "TxPower", "OpticalTxPower").toDoubleOrNull()
            val voltage = extractPara(xml, "Voltage").toDoubleOrNull()
            val temp = extractPara(xml, "Temperature").toDoubleOrNull()

            LineStats(
                status = extractPara(xml, "Status", "LinkStatus").ifBlank { "Unknown" },
                modulation = extractPara(xml, "ModulationType", "Modulation").ifBlank { if (isFiber) "GPON" else "VDSL2" },
                downActualKbps = extractPara(xml, "Downstream_current_rate", "DownstreamCurrRate").toIntOrNull() ?: 0,
                upActualKbps = extractPara(xml, "Upstream_current_rate", "UpstreamCurrRate").toIntOrNull() ?: 0,
                downMaxKbps = extractPara(xml, "Downstream_max_rate", "DownstreamMaxRate").toIntOrNull() ?: 0,
                upMaxKbps = extractPara(xml, "Upstream_max_rate", "UpstreamMaxRate").toIntOrNull() ?: 0,
                downSnrDb = (extractPara(xml, "Downstream_noise_margin", "DownstreamNoiseMargin").toDoubleOrNull() ?: 0.0).normalizeTenths(),
                upSnrDb = (extractPara(xml, "Upstream_noise_margin", "UpstreamNoiseMargin").toDoubleOrNull() ?: 0.0).normalizeTenths(),
                downAttenuationDb = (extractPara(xml, "Downstream_attenuation", "DownstreamAttenuation").toDoubleOrNull() ?: 0.0).normalizeTenths(),
                upAttenuationDb = (extractPara(xml, "Upstream_attenuation", "UpstreamAttenuation").toDoubleOrNull() ?: 0.0).normalizeTenths(),
                downPowerDbm = (extractPara(xml, "Downstream_power", "DownstreamPower").toDoubleOrNull() ?: 0.0).normalizeTenths(),
                upPowerDbm = (extractPara(xml, "Upstream_power", "UpstreamPower").toDoubleOrNull() ?: 0.0).normalizeTenths(),
                crcErrorsDown = extractPara(xml, "DownCrc_errors", "DownstreamCRC").toLongOrNull() ?: 0L,
                crcErrorsUp = extractPara(xml, "UpCrc_errors", "UpstreamCRC").toLongOrNull() ?: 0L,
                fecErrorsDown = extractPara(xml, "DownFec_errors", "DownstreamFEC").toLongOrNull() ?: 0L,
                fecErrorsUp = extractPara(xml, "UpFec_errors", "UpstreamFEC").toLongOrNull() ?: 0L,
                isFiber = isFiber,
                opticalRxPowerDbm = rxPower,
                opticalTxPowerDbm = txPower,
                opticalVoltageVolts = voltage,
                opticalTemperatureCelsius = temp
            )
        }
    }

    override suspend fun getConnectedDevices(): Result<List<ConnectedDevice>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val xml = getText("/common_page/home_LanDevs_lua.lua")
                val instances = Regex("<Instance>(.*?)</Instance>", RegexOption.DOT_MATCHES_ALL)
                    .findAll(xml)
                    .map { it.groupValues[1] }
                    .toList()

                instances.mapIndexedNotNull { idx, block ->
                    val mac = extractPara(block, "MACAddress", "MacAddr").uppercase()
                    val ip = extractPara(block, "IPAddress", "IPAddr")
                    if (mac.isBlank() && ip.isBlank()) return@mapIndexedNotNull null

                    val hostName = extractPara(block, "HostName", "AliasName").ifBlank { ip }
                    val iface = extractPara(block, "InterfaceType", "AliasName", "Port").lowercase()
                    val connType = when {
                        iface.contains("5g") || iface.contains("wlan2") -> ConnectionType.WIFI_5G
                        iface.contains("wlan") || iface.contains("wifi") -> ConnectionType.WIFI_24G
                        iface.contains("lan") || iface.contains("eth") -> ConnectionType.LAN
                        else -> ConnectionType.UNKNOWN
                    }
                    ConnectedDevice(
                        id = "${idx + 1}",
                        hostName = hostName,
                        ipAddress = ip,
                        macAddress = mac,
                        connectionTypeName = connType.name,
                        deviceTypeName = DeviceType.UNKNOWN.name,
                        rssiDbm = extractPara(block, "SignalStrength", "RSSI").toIntOrNull() ?: -58,
                        isActive = true,
                        isBlocked = extractPara(block, "BlackList") == "1"
                    )
                }
            }
        }

    override suspend fun setDeviceBlocked(device: ConnectedDevice, blocked: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val form = FormBody.Builder()
                    .add("IF_ACTION", if (blocked) "Apply" else "Delete")
                    .add("MACAddress", device.macAddress.uppercase())
                    .add("HostName", device.hostName)
                    .add("Enable", if (blocked) "1" else "0")
                    .add("Mode", "1") // Blacklist mode
                    .add("_sessionTOKEN", sessionToken)
                    .build()
                postForm("/common_page/Localnet_MacFilter_lua.lua", form)
                Unit
            }
        }

    override suspend fun getWifiConfig(): Result<WifiConfig> = withContext(Dispatchers.IO) {
        runCatching {
            val xml = getText("/common_page/Localnet_WlanBasicAdConf_lua.lua")
            val instances = Regex("<Instance>(.*?)</Instance>", RegexOption.DOT_MATCHES_ALL)
                .findAll(xml)
                .map { it.groupValues[1] }
                .toList()

            val parsed = instances.mapIndexed { idx, block ->
                val band = extractPara(block, "Band", "RFBand")
                val is5G = band.contains("5") || idx == 1
                WifiBandConfig(
                    id = extractPara(block, "_InstID").ifBlank { "${idx + 1}" },
                    is5GHz = is5G,
                    enabled = extractPara(block, "Enable", "RadioStatus") != "0",
                    ssid = extractPara(block, "ESSID", "SSID"),
                    password = extractPara(block, "KeyPassphrase", "WEPKey"),
                    hidden = extractPara(block, "ESSIDHideEnable") == "1",
                    securityMode = extractPara(block, "BeaconType", "AuthMode").ifBlank { "WPA2-PSK" },
                    channel = extractPara(block, "Channel").toIntOrNull() ?: 0,
                    bandwidthMhz = extractPara(block, "BandWidth").ifBlank { "Auto" }
                )
            }

            WifiConfig(
                band24 = parsed.firstOrNull { !it.is5GHz } ?: WifiBandConfig(id = "1", is5GHz = false),
                band5 = parsed.firstOrNull { it.is5GHz }
            )
        }
    }

    override suspend fun updateWifiBand(band: WifiBandConfig): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val form = FormBody.Builder()
                    .add("IF_ACTION", "Apply")
                    .add("_InstID", band.id)
                    .add("Enable", if (band.enabled) "1" else "0")
                    .add("ESSID", band.ssid)
                    .add("ESSIDHideEnable", if (band.hidden) "1" else "0")
                    .add("KeyPassphrase", band.password)
                    .add("Channel", band.channel.toString())
                    .add("_sessionTOKEN", sessionToken)
                    .build()
                postForm("/common_page/Localnet_WlanBasicAdConf_lua.lua", form)
                Unit
            }
        }

    override suspend fun setDeviceSpeedLimit(macAddress: String, downKbps: Int, upKbps: Int): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val form = FormBody.Builder()
                    .add("IF_ACTION", if (downKbps <= 0 && upKbps <= 0) "Delete" else "Apply")
                    .add("MACAddress", macAddress.uppercase())
                    .add("DownRate", downKbps.toString())
                    .add("UpRate", upKbps.toString())
                    .add("_sessionTOKEN", sessionToken)
                    .build()
                postForm("/common_page/Localnet_QoS_lua.lua", form)
                Unit
            }
        }

    override suspend fun getUsageStats(quotaGb: Int): Result<UsageSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val xml = runCatching { getText("/common_page/internet_wan_info_lua.lua") }.getOrDefault("")
                val rx = extractPara(xml, "BytesReceived", "InBytes").toLongOrNull() ?: 0L
                val tx = extractPara(xml, "BytesSent", "OutBytes").toLongOrNull() ?: 0L
                UsageSummary(rxBytes = rx, txBytes = tx, quotaGb = quotaGb)
            }
        }

    override suspend fun reboot(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val form = FormBody.Builder()
                .add("IF_ACTION", "devrestart")
                .add("flag", "1")
                .add("_sessionTOKEN", sessionToken)
                .build()
            postForm("/common_page/ManagDiag_DeviceManag_lua.lua", form)
            Unit
        }
    }

    private fun extractSessionToken(html: String) {
        val match = Regex("""_sessionTOKEN["']?\s*[:=]\s*["']([^"']+)["']""").find(html)
            ?: Regex("""var\s+session_token\s*=\s*["']([^"']+)["']""").find(html)
        match?.groupValues?.get(1)?.let { sessionToken = it }
    }

    private fun extractPara(xml: String, vararg names: String): String {
        for (name in names) {
            val regex = Regex(
                "<ParaName>${Regex.escape(name)}</ParaName>\\s*<ParaValue>([^<]*)</ParaValue>",
                RegexOption.IGNORE_CASE
            )
            regex.find(xml)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }

            // Also support direct tag format `<Name>Value</Name>`
            val tagRegex = Regex("<${Regex.escape(name)}>([^<]*)</${Regex.escape(name)}>", RegexOption.IGNORE_CASE)
            tagRegex.find(xml)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        }
        return ""
    }

    private fun getText(path: String): String {
        val http = client ?: error("HTTP client not initialized")
        val req = Request.Builder()
            .url("$baseUrl$path")
            .header("User-Agent", "Mozilla/5.0 RouterControl/1.0")
            .header("Referer", "$baseUrl/")
            .build()
        http.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw RouterUnsupportedException("HTTP ${res.code} on $path")
            return res.body?.string().orEmpty()
        }
    }

    private fun postForm(path: String, body: FormBody): String {
        val http = client ?: error("HTTP client not initialized")
        val req = Request.Builder()
            .url("$baseUrl$path")
            .post(body)
            .header("User-Agent", "Mozilla/5.0 RouterControl/1.0")
            .header("Referer", "$baseUrl/")
            .build()
        http.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw RouterUnsupportedException("HTTP ${res.code} on $path")
            return res.body?.string().orEmpty()
        }
    }

    private fun Double.normalizeTenths(): Double =
        if (this > 80.0) this / 10.0 else this
}
