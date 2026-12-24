package com.wecontrol.router.data.network

import android.annotation.SuppressLint
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

class InMemoryCookieJar : CookieJar {
    private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val existing = store.getOrPut(url.host) { mutableListOf() }
        synchronized(existing) {
            cookies.forEach { incoming ->
                existing.removeAll { it.name == incoming.name }
                existing.add(incoming)
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val existing = store[url.host] ?: return emptyList()
        synchronized(existing) {
            val now = System.currentTimeMillis()
            existing.removeAll { it.expiresAt < now }
            return existing.toList()
        }
    }

    fun getCookieValue(host: String, name: String): String? {
        val existing = store[host] ?: return null
        synchronized(existing) {
            return existing.firstOrNull { it.name.equals(name, ignoreCase = true) }?.value
        }
    }

    fun clear() {
        store.clear()
    }
}

object HttpClientFactory {
    /**
     * Builds an OkHttpClient suitable for local router admin APIs.
     * Supports self-signed TLS certificates ONLY when the user explicitly toggles HTTPS
     * for a private LAN gateway (192.168.x.x / 10.x.x.x / 172.16-31.x.x).
     */
    fun createForRouter(
        host: String,
        useHttps: Boolean,
        cookieJar: InMemoryCookieJar = InMemoryCookieJar(),
        timeoutSeconds: Long = 10L
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)

        if (useHttps && isPrivateLanHost(host)) {
            applyLocalSelfSignedTls(builder, host)
        }
        return builder.build()
    }

    fun isPrivateLanHost(host: String): Boolean {
        val clean = host.substringBefore(":").lowercase()
        if (clean == "router.local" || clean == "myrouter.local" || clean == "localhost") return true
        val parts = clean.split(".").mapNotNull { it.toIntOrNull() }
        if (parts.size != 4) return false
        return (parts[0] == 192 && parts[1] == 168) ||
            (parts[0] == 10) ||
            (parts[0] == 172 && parts[1] in 16..31)
    }

    @SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
    private fun applyLocalSelfSignedTls(builder: OkHttpClient.Builder, allowedHost: String) {
        val trustManager = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf<TrustManager>(trustManager), SecureRandom())
        }
        val cleanAllowed = allowedHost.substringBefore(":")
        builder.sslSocketFactory(sslContext.socketFactory, trustManager)
        builder.hostnameVerifier { hostname, _ ->
            hostname.equals(cleanAllowed, ignoreCase = true) || isPrivateLanHost(hostname)
        }
    }
}
