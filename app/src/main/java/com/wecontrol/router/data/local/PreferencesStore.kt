package com.wecontrol.router.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.wecontrol.router.data.model.AppLanguage
import com.wecontrol.router.data.model.AppTheme
import com.wecontrol.router.data.model.RouterCredentials
import com.wecontrol.router.data.model.RouterModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.routerDataStore: DataStore<Preferences> by preferencesDataStore(name = "router_control_prefs")

class PreferencesStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val HOST = stringPreferencesKey("host")
        val USERNAME = stringPreferencesKey("username")
        val PASSWORD_ENC = stringPreferencesKey("password_enc")
        val MODEL = stringPreferencesKey("model")
        val USE_HTTPS = booleanPreferencesKey("use_https")
        val REMEMBER = booleanPreferencesKey("remember")
        val LANGUAGE = stringPreferencesKey("language")
        val THEME = stringPreferencesKey("theme")
        val MONTHLY_QUOTA_GB = intPreferencesKey("monthly_quota_gb")
        val AUTO_REFRESH = booleanPreferencesKey("auto_refresh")
        val USAGE_OFFSET_RX = longPreferencesKey("usage_offset_rx")
        val USAGE_OFFSET_TX = longPreferencesKey("usage_offset_tx")
        val DEVICE_NICKNAMES = stringPreferencesKey("device_nicknames_json")
        val LOCAL_LIMITS = stringPreferencesKey("device_limits_json")
    }

    val languageFlow: Flow<AppLanguage> = context.routerDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[Keys.LANGUAGE])
    }

    val themeFlow: Flow<AppTheme> = context.routerDataStore.data.map { prefs ->
        AppTheme.fromCode(prefs[Keys.THEME])
    }

    val monthlyQuotaGbFlow: Flow<Int> = context.routerDataStore.data.map { prefs ->
        prefs[Keys.MONTHLY_QUOTA_GB] ?: 250
    }

    val autoRefreshFlow: Flow<Boolean> = context.routerDataStore.data.map { prefs ->
        prefs[Keys.AUTO_REFRESH] ?: true
    }

    suspend fun getSavedCredentials(): RouterCredentials {
        val prefs = context.routerDataStore.data.first()
        val remember = prefs[Keys.REMEMBER] ?: true
        val encryptedPass = if (remember) prefs[Keys.PASSWORD_ENC].orEmpty() else ""
        return RouterCredentials(
            host = prefs[Keys.HOST] ?: "192.168.1.1",
            username = prefs[Keys.USERNAME] ?: "admin",
            password = CryptoHelper.decrypt(encryptedPass),
            model = RouterModel.fromId(prefs[Keys.MODEL]),
            useHttps = prefs[Keys.USE_HTTPS] ?: false,
            remember = remember
        )
    }

    suspend fun saveCredentials(creds: RouterCredentials) {
        context.routerDataStore.edit { prefs ->
            prefs[Keys.HOST] = creds.host.trim()
            prefs[Keys.USERNAME] = creds.username.trim()
            prefs[Keys.MODEL] = creds.model.id
            prefs[Keys.USE_HTTPS] = creds.useHttps
            prefs[Keys.REMEMBER] = creds.remember
            if (creds.remember) {
                prefs[Keys.PASSWORD_ENC] = CryptoHelper.encrypt(creds.password)
            } else {
                prefs.remove(Keys.PASSWORD_ENC)
            }
        }
    }

    suspend fun clearPassword() {
        context.routerDataStore.edit { prefs ->
            prefs.remove(Keys.PASSWORD_ENC)
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.routerDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setTheme(theme: AppTheme) {
        context.routerDataStore.edit { it[Keys.THEME] = theme.code }
    }

    suspend fun setMonthlyQuotaGb(quotaGb: Int) {
        context.routerDataStore.edit { it[Keys.MONTHLY_QUOTA_GB] = quotaGb.coerceIn(10, 5000) }
    }

    suspend fun setAutoRefresh(enabled: Boolean) {
        context.routerDataStore.edit { it[Keys.AUTO_REFRESH] = enabled }
    }

    suspend fun getUsageOffsets(): Pair<Long, Long> {
        val prefs = context.routerDataStore.data.first()
        return (prefs[Keys.USAGE_OFFSET_RX] ?: 0L) to (prefs[Keys.USAGE_OFFSET_TX] ?: 0L)
    }

    suspend fun setUsageOffsets(rxBytes: Long, txBytes: Long) {
        context.routerDataStore.edit { prefs ->
            prefs[Keys.USAGE_OFFSET_RX] = rxBytes
            prefs[Keys.USAGE_OFFSET_TX] = txBytes
        }
    }

    suspend fun getDeviceNicknames(): Map<String, String> {
        val raw = context.routerDataStore.data.first()[Keys.DEVICE_NICKNAMES].orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrDefault(emptyMap())
    }

    suspend fun setDeviceNickname(mac: String, nickname: String) {
        val key = mac.uppercase()
        context.routerDataStore.edit { prefs ->
            val current = prefs[Keys.DEVICE_NICKNAMES]
                ?.let { runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull() }
                ?.toMutableMap() ?: mutableMapOf()
            if (nickname.isBlank()) current.remove(key) else current[key] = nickname.trim()
            prefs[Keys.DEVICE_NICKNAMES] = json.encodeToString(current)
        }
    }

    suspend fun getLocalSpeedLimits(): Map<String, String> {
        val raw = context.routerDataStore.data.first()[Keys.LOCAL_LIMITS].orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrDefault(emptyMap())
    }

    suspend fun setLocalSpeedLimit(mac: String, downKbps: Int, upKbps: Int) {
        val key = mac.uppercase()
        context.routerDataStore.edit { prefs ->
            val current = prefs[Keys.LOCAL_LIMITS]
                ?.let { runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull() }
                ?.toMutableMap() ?: mutableMapOf()
            if (downKbps <= 0 && upKbps <= 0) current.remove(key)
            else current[key] = "$downKbps,$upKbps"
            prefs[Keys.LOCAL_LIMITS] = json.encodeToString(current)
        }
    }
}
