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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Driver for Huawei Home Gateway routers commonly distributed by WE in Egypt & MENA:
 * - DG8045 (VDSL2 dual-band)
 * - HG633 / HG630 V2
 *
 * Uses Huawei's REST JSON API with CSRF token meta headers (`csrf_param` / `csrf_token`)
 * and SHA-256 salted password login (`api/system/user_login`).
 *
 * Note: Newer ISP firmware builds may restrict certain write endpoints (like QoS)
 * or switch to SCRAM auth; the app surfaces a clear fallback to the embedded Web Admin UI.
 */
class HuaweiDriver(
    private val modelHint: RouterModel = RouterModel.HUAWEI_DG8045
) : RouterDriver {

    override val capabilities = RouterCapabilities(
        supportsLineStats = true,
        supportsDualBandWifi = modelHint == RouterModel.HUAWEI_DG8045,
        supportsMacBlocking = true,
        supportsQoS = true,
        supportsUsageStats = true,
        supportsReboot = true
    )

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val cookieJar = InMemoryCookieJar()

    private var client: OkHttpClient? = null
    private var baseUrl: String = ""
    private var csrfParam: String = ""
    private var csrfToken: String = ""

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

                // Step 1: Fetch landing page to obtain initial CSRF meta tokens & session cookie
                fetchCsrfTokensFromPage("$baseUrl/")

                // Step 2: Hash password using Huawei's formula:
                // SHA256(username + Base64(Hex(SHA256(password))) + csrf_param + csrf_token)
                val hashedPass = if (csrfParam.isNotEmpty() && csrfToken.isNotEmpty()) {
                    val inner = RouterHashUtils.sha256Base64Hex(credentials.password)
                    RouterHashUtils.sha256Hex(credentials.username + inner + csrfParam + csrfToken)
                } else {
                    RouterHashUtils.sha256Base64Hex(credentials.password)
                }

                val payload = buildJsonObject {
                    putJsonObject("csrf") {
                        put("csrf_param", csrfParam)
                        put("csrf_token", csrfToken)
                    }
                    putJsonObject("data") {
                        put("UserName", credentials.username)
                        put("Password", hashedPass)
                    }
                }.toString()

                val responseText = postJson("/api/system/user_login", payload)
                val root = parseHuaweiJson(responseText)
                updateCsrfFromJson(root)

                val errorCategory = root["errorCategory"]?.jsonPrimitive?.contentOrNull
                val loginErr = root["errcode"]?.jsonPrimitive?.intOrNull
                if ((errorCategory != null && errorCategory != "ok") || (loginErr != null && loginErr != 0)) {
                    val msg = if (errorCategory?.contains("lock", ignoreCase = true) == true) {
                        "Router login temporarily locked. Try again in a minute."
                    } else {
                        "Invalid router username or password (error: ${errorCategory ?: loginErr})"
                    }
                    throw RouterAuthException(msg)
                }

                // Refresh CSRF after login (Huawei rotates CSRF tokens on auth)
                fetchCsrfTokensFromPage("$baseUrl/html/index.html")

                val info = getSystemInfo().getOrNull()
                RouterSession(
                    host = host,
                    useHttps = credentials.useHttps,
                    resolvedModel = modelHint,
                    modelDisplayName = info?.modelName?.ifBlank { null }
                        ?: if (modelHint == RouterModel.HUAWEI_HG633) "Huawei HG633/HG630" else "Huawei DG8045",
                    token = csrfToken
                )
            }
        }

    override suspend fun logout(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = csrfEnvelope().toString()
            postJson("/api/system/user_logout", payload)
            cookieJar.clear()
            Unit
        }
    }

    override suspend fun getSystemInfo(): Result<SystemInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val deviceRaw = getText("/api/system/deviceinfo")
            val deviceObj = parseHuaweiJson(deviceRaw)

            val wanObj = runCatching {
                val arr = parseJsonElement(getText("/api/ntwk/wan"))
                extractFirstObject(arr)
            }.getOrNull()

            val uptime = deviceObj.longOf("UpTime", "Uptime", "uptime") ?: 0L
            val wanIp = wanObj?.stringOf("ExternalIPAddress", "IPv4Address", "IPAddress").orEmpty()
            val wanStatus = wanObj?.stringOf("ConnectionStatus", "Status") ?: "Disconnected"

            SystemInfo(
                modelName = deviceObj.stringOf("FriendlyName", "ModelName", "ProductClass").ifBlank { "Huawei Router" },
                manufacturer = deviceObj.stringOf("Manufacturer").ifBlank { "Huawei" },
                serialNumber = deviceObj.stringOf("SerialNumber"),
                hardwareVersion = deviceObj.stringOf("HardwareVersion"),
                firmwareVersion = deviceObj.stringOf("SoftwareVersion", "FirmwareVersion"),
                uptimeSeconds = uptime,
                wanIp = wanIp,
                wanStatus = wanStatus,
                isOnline = wanStatus.equals("Connected", ignoreCase = true) || wanIp.isNotBlank(),
                gateway = wanObj?.stringOf("DefaultGateway").orEmpty(),
                dnsServers = wanObj?.stringOf("DNSServers").orEmpty().split(",").map { it.trim() }.filter { it.isNotBlank() },
                macAddress = wanObj?.stringOf("MACAddress") ?: deviceObj.stringOf("MACAddress")
            )
        }
    }

    override suspend fun getLineStats(): Result<LineStats> = withContext(Dispatchers.IO) {
        runCatching {
            val obj = extractFirstObject(parseJsonElement(getText("/api/ntwk/dslinfo")))
                ?: JsonObject(emptyMap())

            LineStats(
                status = obj.stringOf("Status", "LinkStatus").ifBlank { "Unknown" },
                modulation = obj.stringOf("ModulationType", "Modulation").ifBlank { "VDSL2" },
                downActualKbps = obj.intOf("DownstreamCurrRate", "DownCurrRate") ?: 0,
                upActualKbps = obj.intOf("UpstreamCurrRate", "UpCurrRate") ?: 0,
                downMaxKbps = obj.intOf("DownstreamMaxRate", "DownMaxRate") ?: 0,
                upMaxKbps = obj.intOf("UpstreamMaxRate", "UpMaxRate") ?: 0,
                downSnrDb = (obj.doubleOf("DownstreamNoiseMargin", "DownSNR") ?: 0.0).normalizeTenths(),
                upSnrDb = (obj.doubleOf("UpstreamNoiseMargin", "UpSNR") ?: 0.0).normalizeTenths(),
                downAttenuationDb = (obj.doubleOf("DownstreamAttenuation", "DownAttenuation") ?: 0.0).normalizeTenths(),
                upAttenuationDb = (obj.doubleOf("UpstreamAttenuation", "UpAttenuation") ?: 0.0).normalizeTenths(),
                downPowerDbm = (obj.doubleOf("DownstreamPower", "DownPower") ?: 0.0).normalizeTenths(),
                upPowerDbm = (obj.doubleOf("UpstreamPower", "UpPower") ?: 0.0).normalizeTenths(),
                crcErrorsDown = obj.longOf("DownstreamCRC", "CRCError") ?: 0L,
                crcErrorsUp = obj.longOf("UpstreamCRC") ?: 0L,
                fecErrorsDown = obj.longOf("DownstreamFEC", "FECError") ?: 0L,
                fecErrorsUp = obj.longOf("UpstreamFEC") ?: 0L
            )
        }
    }

    override suspend fun getConnectedDevices(): Result<List<ConnectedDevice>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val hostsElement = parseJsonElement(getText("/api/system/HostInfo"))
                val blockedMacs = runCatching { fetchBlockedMacs() }.getOrDefault(emptySet())

                val items = extractArray(hostsElement)
                items.mapIndexedNotNull { idx, element ->
                    val obj = element as? JsonObject ?: return@mapIndexedNotNull null
                    val mac = obj.stringOf("MACAddress", "MacAddress").uppercase()
                    val ip = obj.stringOf("IPAddress", "IpAddress")
                    if (mac.isBlank() && ip.isBlank()) return@mapIndexedNotNull null

                    val iface = obj.stringOf("Layer2Interface", "InterfaceType").lowercase()
                    val connType = when {
                        iface.contains("5g") || iface.contains("wlan5") || iface.contains("radio2") -> ConnectionType.WIFI_5G
                        iface.contains("wlan") || iface.contains("wifi") || iface.contains("2.4") -> ConnectionType.WIFI_24G
                        iface.contains("lan") || iface.contains("eth") -> ConnectionType.LAN
                        else -> ConnectionType.UNKNOWN
                    }
                    val hostName = obj.stringOf("HostName", "Name").ifBlank { ip }
                    val isBlocked = blockedMacs.contains(mac) ||
                        obj.stringOf("BlackList").equals("true", ignoreCase = true)

                    ConnectedDevice(
                        id = obj.stringOf("ID").ifBlank { "${idx + 1}" },
                        hostName = hostName,
                        ipAddress = ip,
                        macAddress = mac,
                        connectionTypeName = connType.name,
                        deviceTypeName = guessDeviceType(hostName).name,
                        rssiDbm = obj.intOf("RSSI", "SignalStrength") ?: -58,
                        isActive = obj["Active"]?.jsonPrimitive?.booleanOrNull ?: !isBlocked,
                        isBlocked = isBlocked,
                        rxBytes = obj.longOf("RxBytes", "BytesReceived") ?: 0L,
                        txBytes = obj.longOf("TxBytes", "BytesSent") ?: 0L
                    )
                }
            }
        }

    override suspend fun setDeviceBlocked(device: ConnectedDevice, blocked: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = buildJsonObject {
                    putJsonObject("csrf") {
                        put("csrf_param", csrfParam)
                        put("csrf_token", csrfToken)
                    }
                    put("action", if (blocked) "create" else "delete")
                    putJsonObject("data") {
                        put("SourceMACAddress", device.macAddress.uppercase())
                        put("MACAddress", device.macAddress.uppercase())
                        put("HostName", device.hostName)
                        put("Enable", blocked)
                    }
                }.toString()

                val response = postJson("/api/ntwk/WlanMacFilter", payload)
                updateCsrfFromJson(parseHuaweiJson(response))
                Unit
            }
        }

    override suspend fun getWifiConfig(): Result<WifiConfig> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = getText("/api/ntwk/WlanBasic")
            val items = extractArray(parseJsonElement(raw))
            val bands = items.mapNotNull { it as? JsonObject }.mapIndexed { idx, obj ->
                val bandStr = obj.stringOf("OperatingFrequencyBand", "Band", "Name").lowercase()
                val is5G = bandStr.contains("5") || obj.stringOf("ID").contains("Radio.2") || idx == 1
                WifiBandConfig(
                    id = obj.stringOf("ID").ifBlank { "${idx + 1}" },
                    is5GHz = is5G,
                    enabled = obj["Enable"]?.jsonPrimitive?.booleanOrNull ?: true,
                    ssid = obj.stringOf("SSID", "WifiSsid"),
                    password = obj.stringOf("PreSharedKey", "KeyPassphrase", "Password"),
                    hidden = !(obj["SSIDAdvertisementEnabled"]?.jsonPrimitive?.booleanOrNull ?: true),
                    securityMode = obj.stringOf("BeaconType", "SecurityMode").ifBlank { "WPA2-PSK" },
                    channel = obj.intOf("Channel") ?: 0,
                    bandwidthMhz = obj.stringOf("OperatingChannelBandwidth").ifBlank { "Auto" }
                )
            }

            val band24 = bands.firstOrNull { !it.is5GHz } ?: WifiBandConfig(id = "1", is5GHz = false)
            val band5 = bands.firstOrNull { it.is5GHz }
            WifiConfig(band24 = band24, band5 = band5)
        }
    }

    override suspend fun updateWifiBand(band: WifiBandConfig): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = buildJsonObject {
                    putJsonObject("csrf") {
                        put("csrf_param", csrfParam)
                        put("csrf_token", csrfToken)
                    }
                    put("action", "update")
                    putJsonObject("data") {
                        put("ID", band.id)
                        put("Enable", band.enabled)
                        put("SSID", band.ssid)
                        put("SSIDAdvertisementEnabled", !band.hidden)
                        put("BeaconType", band.securityMode)
                        if (band.password.isNotEmpty()) {
                            put("KeyPassphrase", band.password)
                            put("PreSharedKey", band.password)
                        }
                        if (band.channel >= 0) put("Channel", band.channel)
                        put("OperatingChannelBandwidth", band.bandwidthMhz)
                    }
                }.toString()

                val response = postJson("/api/ntwk/WlanBasic", payload)
                updateCsrfFromJson(parseHuaweiJson(response))
                Unit
            }
        }

    override suspend fun setDeviceSpeedLimit(macAddress: String, downKbps: Int, upKbps: Int): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = buildJsonObject {
                    putJsonObject("csrf") {
                        put("csrf_param", csrfParam)
                        put("csrf_token", csrfToken)
                    }
                    put("action", if (downKbps <= 0 && upKbps <= 0) "delete" else "update")
                    putJsonObject("data") {
                        put("SourceMACAddress", macAddress.uppercase())
                        put("MaxDownRate", downKbps)
                        put("MaxUpRate", upKbps)
                        put("Enable", downKbps > 0 || upKbps > 0)
                    }
                }.toString()

                val response = postJson("/api/ntwk/QoS", payload)
                updateCsrfFromJson(parseHuaweiJson(response))
                Unit
            }
        }

    override suspend fun getUsageStats(quotaGb: Int): Result<UsageSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val statsObj = runCatching {
                    extractFirstObject(parseJsonElement(getText("/api/ntwk/wanstats")))
                }.getOrNull() ?: JsonObject(emptyMap())

                val rx = statsObj.longOf("BytesReceived", "RxBytes", "TotalBytesReceived") ?: 0L
                val tx = statsObj.longOf("BytesSent", "TxBytes", "TotalBytesSent") ?: 0L
                UsageSummary(
                    rxBytes = rx,
                    txBytes = tx,
                    dailyHistoryGb = emptyList(),
                    quotaGb = quotaGb
                )
            }
        }

    override suspend fun reboot(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = csrfEnvelope().toString()
            postJson("/api/service/reboot.cgi", payload)
            Unit
        }
    }

    private fun fetchBlockedMacs(): Set<String> {
        val raw = getText("/api/ntwk/WlanMacFilter")
        val items = extractArray(parseJsonElement(raw))
        return items.mapNotNull { it as? JsonObject }
            .mapNotNull { it.stringOf("SourceMACAddress", "MACAddress").takeIf(String::isNotBlank) }
            .map { it.uppercase() }
            .toSet()
    }

    private fun fetchCsrfTokensFromPage(url: String) {
        val http = client ?: return
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 RouterControl/1.0")
            .build()
        runCatching {
            http.newCall(req).execute().use { res ->
                val html = res.body?.string().orEmpty()
                Regex("""name=["']csrf_param["']\s+content=["']([^"']+)["']""")
                    .find(html)?.groupValues?.get(1)?.let { csrfParam = it }
                Regex("""name=["']csrf_token["']\s+content=["']([^"']+)["']""")
                    .find(html)?.groupValues?.get(1)?.let { csrfToken = it }
            }
        }
    }

    private fun getText(path: String): String {
        val http = client ?: error("HTTP client not initialized")
        val req = Request.Builder()
            .url("$baseUrl$path")
            .header("Accept", "application/json, text/plain, */*")
            .header("Referer", "$baseUrl/html/index.html")
            .header("X-Requested-With", "XMLHttpRequest")
            .build()
        http.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw RouterUnsupportedException("HTTP ${res.code} on $path")
            return res.body?.string().orEmpty()
        }
    }

    private fun postJson(path: String, jsonBody: String): String {
        val http = client ?: error("HTTP client not initialized")
        val req = Request.Builder()
            .url("$baseUrl$path")
            .post(jsonBody.toRequestBody(jsonMediaType))
            .header("Accept", "application/json, text/plain, */*")
            .header("Content-Type", "application/json")
            .header("Referer", "$baseUrl/html/index.html")
            .header("X-Requested-With", "XMLHttpRequest")
            .build()
        http.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw RouterUnsupportedException("HTTP ${res.code} on $path")
            return res.body?.string().orEmpty()
        }
    }

    private fun csrfEnvelope(): JsonObject = buildJsonObject {
        putJsonObject("csrf") {
            put("csrf_param", csrfParam)
            put("csrf_token", csrfToken)
        }
    }

    private fun parseJsonElement(raw: String): JsonElement {
        // Huawei APIs sometimes prefix JSON responses with `while(1); /*` anti-XSSI guard
        val cleaned = raw.trim()
            .removePrefix("while(1); /*")
            .removeSuffix("*/")
            .trim()
        return runCatching { json.parseToJsonElement(cleaned) }
            .getOrDefault(JsonObject(emptyMap()))
    }

    private fun parseHuaweiJson(raw: String): JsonObject =
        parseJsonElement(raw) as? JsonObject ?: JsonObject(emptyMap())

    private fun updateCsrfFromJson(root: JsonObject) {
        val csrfObj = root["csrf"]?.let { it as? JsonObject }
        csrfObj?.get("csrf_param")?.jsonPrimitive?.contentOrNull?.let { csrfParam = it }
        csrfObj?.get("csrf_token")?.jsonPrimitive?.contentOrNull?.let { csrfToken = it }
    }

    private fun extractArray(element: JsonElement): JsonArray = when (element) {
        is JsonArray -> element
        is JsonObject -> element["data"]?.let { it as? JsonArray } ?: JsonArray(emptyList())
        else -> JsonArray(emptyList())
    }

    private fun extractFirstObject(element: JsonElement): JsonObject? = when (element) {
        is JsonObject -> element["data"]?.let { it as? JsonObject } ?: element
        is JsonArray -> element.firstOrNull() as? JsonObject
        else -> null
    }

    private fun JsonObject.stringOf(vararg keys: String): String {
        for (key in keys) {
            val v = this[key]?.jsonPrimitive?.contentOrNull
            if (!v.isNullOrBlank()) return v
        }
        return ""
    }

    private fun JsonObject.intOf(vararg keys: String): Int? {
        for (key in keys) {
            val v = this[key]?.jsonPrimitive?.intOrNull
                ?: this[key]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
            if (v != null) return v
        }
        return null
    }

    private fun JsonObject.longOf(vararg keys: String): Long? {
        for (key in keys) {
            val v = this[key]?.jsonPrimitive?.longOrNull
                ?: this[key]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
            if (v != null) return v
        }
        return null
    }

    private fun JsonObject.doubleOf(vararg keys: String): Double? {
        for (key in keys) {
            val v = this[key]?.jsonPrimitive?.doubleOrNull
                ?: this[key]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
            if (v != null) return v
        }
        return null
    }

    private fun Double.normalizeTenths(): Double =
        // Some Huawei firmwares report SNR/Attenuation as integers in tenths of dB (e.g., 142 => 14.2 dB)
        if (this > 80.0) this / 10.0 else this

    private fun guessDeviceType(name: String): DeviceType {
        val lower = name.lowercase()
        return when {
            lower.contains("phone") || lower.contains("iphone") || lower.contains("android") || lower.contains("galaxy") || lower.contains("redmi") -> DeviceType.PHONE
            lower.contains("tv") || lower.contains("samsung") || lower.contains("lg") || lower.contains("chromecast") -> DeviceType.TV
            lower.contains("pc") || lower.contains("laptop") || lower.contains("desktop") || lower.contains("macbook") -> DeviceType.LAPTOP
            lower.contains("ipad") || lower.contains("tab") -> DeviceType.TABLET
            lower.contains("ps4") || lower.contains("ps5") || lower.contains("xbox") || lower.contains("playstation") -> DeviceType.CONSOLE
            else -> DeviceType.UNKNOWN
        }
    }
}
