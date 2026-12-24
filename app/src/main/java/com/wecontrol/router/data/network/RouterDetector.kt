package com.wecontrol.router.data.network

import com.wecontrol.router.data.model.RouterModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

object RouterDetector {

    suspend fun detect(host: String, useHttps: Boolean): RouterModel = withContext(Dispatchers.IO) {
        val scheme = if (useHttps) "https" else "http"
        val cleanHost = host.trim().removePrefix("http://").removePrefix("https://").trimEnd('/')
        if (cleanHost.isBlank()) return@withContext RouterModel.AUTO

        val client = HttpClientFactory.createForRouter(cleanHost, useHttps, timeoutSeconds = 5L)

        val body = runCatching {
            val request = Request.Builder()
                .url("$scheme://$cleanHost/")
                .header("User-Agent", "RouterControl-Android/1.0")
                .build()
            client.newCall(request).execute().use { response ->
                response.body?.string().orEmpty().take(16_000)
            }
        }.getOrDefault("")

        if (body.isNotBlank()) {
            val lower = body.lowercase()
            return@withContext when {
                lower.contains("f670l") || lower.contains("zxhn f670") -> RouterModel.ZTE_F670L
                lower.contains("dg8045") -> RouterModel.HUAWEI_DG8045
                lower.contains("hg633") || lower.contains("hg630") || lower.contains("hg8245") ->
                    RouterModel.HUAWEI_HG633
                lower.contains("csrf_token") || lower.contains("csrf_param") || lower.contains("huawei") ->
                    RouterModel.HUAWEI_DG8045
                lower.contains("h188a") || lower.contains("h168n") || lower.contains("common_page") ||
                    lower.contains("_sessiontoken") -> RouterModel.ZTE_H168N
                lower.contains("h108n") || lower.contains("getpage.gch") || lower.contains("frm_logintoken") ->
                    RouterModel.ZTE_H108N
                lower.contains("zte") || lower.contains("zxhn") -> RouterModel.ZTE_F670L
                else -> probeEndpoints(client, scheme, cleanHost)
            }
        }
        probeEndpoints(client, scheme, cleanHost)
    }

    private fun probeEndpoints(client: okhttp3.OkHttpClient, scheme: String, host: String): RouterModel {
        val isHuawei = runCatching {
            val req = Request.Builder().url("$scheme://$host/api/system/deviceinfo").build()
            client.newCall(req).execute().use { it.code in 200..401 && it.body?.string()?.contains("csrf") != false }
        }.getOrDefault(false)
        if (isHuawei) return RouterModel.HUAWEI_DG8045

        val isZte = runCatching {
            val req = Request.Builder().url("$scheme://$host/function_module/login_module/login_page/logintoken_lua.lua").build()
            client.newCall(req).execute().use { it.code == 200 }
        }.getOrDefault(false)
        if (isZte) return RouterModel.ZTE_F670L

        return RouterModel.ZTE_F670L
    }
}
