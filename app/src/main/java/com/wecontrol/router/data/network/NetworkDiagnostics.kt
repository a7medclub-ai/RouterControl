package com.wecontrol.router.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import com.wecontrol.router.data.model.LanScanHost
import com.wecontrol.router.data.model.PhoneNetworkInfo
import com.wecontrol.router.data.model.PingSample
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

class NetworkDiagnostics(private val context: Context) {

    @Suppress("DEPRECATION")
    fun getPhoneNetworkInfo(): PhoneNetworkInfo {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

        val activeNetwork = cm?.activeNetwork
        val caps = cm?.getNetworkCapabilities(activeNetwork)
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val linkProps = cm?.getLinkProperties(activeNetwork)

        val localIp = linkProps?.linkAddresses
            ?.map { it.address }
            ?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
            ?.hostAddress
            .orEmpty()

        val gatewayFromRoute = linkProps?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway
            ?.hostAddress

        val dnsServers = linkProps?.dnsServers
            ?.mapNotNull { it.hostAddress }
            .orEmpty()

        val wifiInfo = runCatching { wm?.connectionInfo }.getOrNull()
        val dhcpGateway = runCatching {
            val gw = wm?.dhcpInfo?.gateway ?: 0
            if (gw == 0) null else intToIp(gw)
        }.getOrNull()

        val rawSsid = wifiInfo?.ssid?.removePrefix("\"")?.removeSuffix("\"").orEmpty()
        val ssid = if (rawSsid == "<unknown ssid>") "" else rawSsid

        return PhoneNetworkInfo(
            ssid = ssid,
            localIp = localIp,
            gatewayIp = gatewayFromRoute ?: dhcpGateway ?: "192.168.1.1",
            dnsServers = dnsServers,
            rssiDbm = wifiInfo?.rssi ?: -60,
            linkSpeedMbps = wifiInfo?.linkSpeed ?: 0,
            frequencyMhz = wifiInfo?.frequency ?: 0,
            isWifiConnected = isWifi
        )
    }

    private fun intToIp(ip: Int): String =
        "${ip and 0xFF}.${ip shr 8 and 0xFF}.${ip shr 16 and 0xFF}.${ip shr 24 and 0xFF}"

    fun pingHost(host: String, count: Int = 6): Flow<PingSample> = flow {
        val cleanHost = host.trim().ifBlank { "192.168.1.1" }
        for (i in 1..count) {
            val latency = measurePingOnce(cleanHost)
            emit(
                PingSample(
                    sequence = i,
                    latencyMs = latency,
                    success = latency != null
                )
            )
            if (i < count) {
                kotlinx.coroutines.delay(350)
            }
        }
    }.flowOn(Dispatchers.IO)

    private fun measurePingOnce(host: String): Double? {
        // 1. Try system ping command (works on most Android devices without root)
        val systemPing = runCatching {
            val process = ProcessBuilder("ping", "-c", "1", "-W", "2", host)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().readText()
            process.waitFor()
            val match = Regex("time=([0-9.]+)\\s*ms").find(output)
            match?.groupValues?.get(1)?.toDoubleOrNull()
        }.getOrNull()
        if (systemPing != null) return systemPing

        // 2. Fallback: TCP connect timing to common ports (80/443/53)
        val ports = listOf(80, 443, 53)
        for (port in ports) {
            val tcpMs = runCatching {
                val start = System.nanoTime()
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, port), 1500)
                }
                (System.nanoTime() - start) / 1_000_000.0
            }.getOrNull()
            if (tcpMs != null) return tcpMs
        }
        return null
    }

    suspend fun scanSubnet(gatewayIp: String): List<LanScanHost> = withContext(Dispatchers.IO) {
        val parts = gatewayIp.split(".")
        if (parts.size != 4) return@withContext emptyList()
        val prefix = "${parts[0]}.${parts[1]}.${parts[2]}"
        val targets = (1..254).map { "$prefix.$it" }

        // Batch scan with bounded concurrency to stay fast and responsive on phones
        val results = mutableListOf<LanScanHost>()
        targets.chunked(32).forEach { batch ->
            val found = coroutineScope {
                batch.map { ip ->
                    async {
                        val start = System.nanoTime()
                        val reachable = runCatching {
                            InetAddress.getByName(ip).isReachable(280)
                        }.getOrDefault(false) || runCatching {
                            Socket().use { s ->
                                s.connect(InetSocketAddress(ip, 80), 180)
                                true
                            }
                        }.getOrDefault(false)
                        if (reachable) {
                            val elapsed = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
                            val name = runCatching {
                                val resolved = InetAddress.getByName(ip).canonicalHostName
                                if (resolved == ip) "" else resolved
                            }.getOrDefault("")
                            LanScanHost(ip = ip, hostName = name, responseMs = elapsed)
                        } else null
                    }
                }.awaitAll().filterNotNull()
            }
            results.addAll(found)
        }
        results.sortedBy { it.ip.substringAfterLast(".").toIntOrNull() ?: 999 }
    }
}
