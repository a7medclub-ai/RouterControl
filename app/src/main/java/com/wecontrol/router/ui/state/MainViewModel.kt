package com.wecontrol.router.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wecontrol.router.data.model.AppLanguage
import com.wecontrol.router.data.model.AppTheme
import com.wecontrol.router.data.model.ConnectedDevice
import com.wecontrol.router.data.model.DashboardSnapshot
import com.wecontrol.router.data.model.LanScanHost
import com.wecontrol.router.data.model.PhoneNetworkInfo
import com.wecontrol.router.data.model.PingResult
import com.wecontrol.router.data.model.RouterCredentials
import com.wecontrol.router.data.model.RouterModel
import com.wecontrol.router.data.model.RouterSession
import com.wecontrol.router.data.model.WifiBandConfig
import com.wecontrol.router.data.repository.RouterRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val credentials: RouterCredentials = RouterCredentials(),
    val session: RouterSession? = null,
    val detectedModel: RouterModel? = null,
    val isDetecting: Boolean = false,
    val isConnecting: Boolean = false,
    val isRefreshing: Boolean = false,
    val isSavingWifi: Boolean = false,
    val errorMessage: String? = null,
    val snapshot: DashboardSnapshot = DashboardSnapshot(),
    val phoneNetwork: PhoneNetworkInfo = PhoneNetworkInfo(),
    val pingResult: PingResult = PingResult(host = "8.8.8.8"),
    val lanHosts: List<LanScanHost> = emptyList(),
    val isScanningLan: Boolean = false
)

sealed interface UiEvent {
    data class Toast(val message: String) : UiEvent
    data object WifiSaved : UiEvent
    data object RebootSent : UiEvent
    data object DeviceUpdated : UiEvent
    data object NavigateToWebAdmin : UiEvent
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = RouterRepository(application)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    val language: StateFlow<AppLanguage> = repository.languageFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppLanguage.ARABIC)

    val theme: StateFlow<AppTheme> = repository.themeFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppTheme.SYSTEM)

    val monthlyQuotaGb: StateFlow<Int> = repository.monthlyQuotaGbFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, 250)

    val autoRefresh: StateFlow<Boolean> = repository.autoRefreshFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    private var refreshJob: Job? = null
    private var pingJob: Job? = null

    init {
        viewModelScope.launch {
            val saved = repository.getSavedCredentials()
            val phoneNet = repository.getPhoneNetworkInfo()
            val hostToUse = if (saved.host.isBlank() || saved.host == "192.168.1.1") {
                phoneNet.gatewayIp.ifBlank { "192.168.1.1" }
            } else saved.host
            _uiState.update {
                it.copy(
                    credentials = saved.copy(host = hostToUse),
                    phoneNetwork = phoneNet
                )
            }
        }
    }

    fun updateCredentials(transform: (RouterCredentials) -> RouterCredentials) {
        _uiState.update { it.copy(credentials = transform(it.credentials), errorMessage = null) }
    }

    fun refreshPhoneNetwork() {
        _uiState.update { it.copy(phoneNetwork = repository.getPhoneNetworkInfo()) }
    }

    fun detectRouter() {
        val creds = _uiState.value.credentials
        viewModelScope.launch {
            _uiState.update { it.copy(isDetecting = true, errorMessage = null) }
            val model = repository.detectRouterModel(creds.host, creds.useHttps)
            _uiState.update {
                it.copy(
                    isDetecting = false,
                    detectedModel = model,
                    credentials = it.credentials.copy(model = model)
                )
            }
        }
    }

    fun connect() {
        val creds = _uiState.value.credentials
        viewModelScope.launch {
            _uiState.update { it.copy(isConnecting = true, errorMessage = null) }
            val result = repository.connect(creds)
            result.onSuccess { session ->
                _uiState.update { it.copy(isConnecting = false, session = session, errorMessage = null) }
                refreshSnapshot()
                startAutoRefreshLoop()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isConnecting = false,
                        errorMessage = err.message ?: "Connection failed"
                    )
                }
            }
        }
    }

    fun enterDemoMode() {
        viewModelScope.launch {
            _uiState.update { it.copy(isConnecting = true, errorMessage = null) }
            repository.connectDemo().onSuccess { session ->
                _uiState.update { it.copy(isConnecting = false, session = session, errorMessage = null) }
                refreshSnapshot()
                startAutoRefreshLoop()
            }
        }
    }

    fun disconnect() {
        refreshJob?.cancel()
        pingJob?.cancel()
        viewModelScope.launch {
            repository.disconnect()
            _uiState.update {
                it.copy(
                    session = null,
                    snapshot = DashboardSnapshot(),
                    errorMessage = null
                )
            }
        }
    }

    fun refreshSnapshot() {
        if (_uiState.value.session == null) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, phoneNetwork = repository.getPhoneNetworkInfo()) }
            val result = repository.fetchSnapshot()
            result.onSuccess { snap ->
                _uiState.update { it.copy(isRefreshing = false, snapshot = snap, errorMessage = null) }
            }.onFailure { err ->
                _uiState.update { it.copy(isRefreshing = false, errorMessage = err.message) }
            }
        }
    }

    private fun startAutoRefreshLoop() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            while (true) {
                delay(15_000L)
                if (_uiState.value.session != null && autoRefresh.value && !_uiState.value.isRefreshing) {
                    refreshSnapshot()
                }
            }
        }
    }

    fun toggleDeviceBlock(device: ConnectedDevice) {
        val targetBlocked = !device.isBlocked
        viewModelScope.launch {
            val result = repository.setDeviceBlocked(device, targetBlocked)
            result.onSuccess {
                _events.emit(UiEvent.DeviceUpdated)
                refreshSnapshot()
            }.onFailure { err ->
                _events.emit(UiEvent.Toast(err.message ?: "Action failed"))
            }
        }
    }

    fun saveDeviceNickname(macAddress: String, nickname: String) {
        viewModelScope.launch {
            repository.setDeviceNickname(macAddress, nickname)
            _events.emit(UiEvent.DeviceUpdated)
            refreshSnapshot()
        }
    }

    fun applySpeedLimit(macAddress: String, downKbps: Int, upKbps: Int) {
        viewModelScope.launch {
            val result = repository.setDeviceSpeedLimit(macAddress, downKbps, upKbps)
            result.onSuccess {
                _events.emit(UiEvent.DeviceUpdated)
                refreshSnapshot()
            }.onFailure { err ->
                _events.emit(UiEvent.Toast(err.message ?: "QoS update failed on this firmware"))
            }
        }
    }

    fun updateWifiBand(band: WifiBandConfig) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingWifi = true) }
            val result = repository.updateWifiBand(band)
            _uiState.update { it.copy(isSavingWifi = false) }
            result.onSuccess {
                _events.emit(UiEvent.WifiSaved)
                refreshSnapshot()
            }.onFailure { err ->
                _events.emit(UiEvent.Toast(err.message ?: "Failed to update Wi-Fi"))
            }
        }
    }

    fun rebootRouter() {
        viewModelScope.launch {
            val result = repository.rebootRouter()
            result.onSuccess {
                _events.emit(UiEvent.RebootSent)
                refreshSnapshot()
            }.onFailure { err ->
                _events.emit(UiEvent.Toast(err.message ?: "Reboot command failed"))
            }
        }
    }

    fun startPing(host: String) {
        val target = host.trim().ifBlank { _uiState.value.phoneNetwork.gatewayIp.ifBlank { "192.168.1.1" } }
        pingJob?.cancel()
        _uiState.update { it.copy(pingResult = PingResult(host = target, samples = emptyList(), isRunning = true)) }
        pingJob = viewModelScope.launch {
            repository.pingHost(target, count = 6).collect { sample ->
                _uiState.update { state ->
                    state.copy(
                        pingResult = state.pingResult.copy(
                            samples = state.pingResult.samples + sample
                        )
                    )
                }
            }
            _uiState.update { state ->
                state.copy(pingResult = state.pingResult.copy(isRunning = false))
            }
        }
    }

    fun scanLan() {
        if (_uiState.value.isScanningLan) return
        val gw = _uiState.value.phoneNetwork.gatewayIp.ifBlank { "192.168.1.1" }
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningLan = true) }
            val hosts = repository.scanSubnet(gw)
            _uiState.update { it.copy(isScanningLan = false, lanHosts = hosts) }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { repository.prefs.setLanguage(language) }
    }

    fun setTheme(theme: AppTheme) {
        viewModelScope.launch { repository.prefs.setTheme(theme) }
    }

    fun setMonthlyQuotaGb(quotaGb: Int) {
        viewModelScope.launch {
            repository.prefs.setMonthlyQuotaGb(quotaGb)
            refreshSnapshot()
        }
    }

    fun setAutoRefresh(enabled: Boolean) {
        viewModelScope.launch { repository.prefs.setAutoRefresh(enabled) }
    }

    fun resetLocalUsageCounter() {
        viewModelScope.launch {
            repository.resetLocalUsageCounter()
            refreshSnapshot()
        }
    }

    fun getRouterWebUrl(): String {
        val creds = _uiState.value.credentials
        val session = _uiState.value.session
        val host = session?.host ?: creds.host.trim().ifBlank { "192.168.1.1" }
        val https = session?.useHttps ?: creds.useHttps
        val scheme = if (https) "https" else "http"
        return "$scheme://${host.removePrefix("http://").removePrefix("https://").trimEnd('/')}"
    }
}
