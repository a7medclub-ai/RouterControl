package com.wecontrol.router.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wecontrol.router.R
import com.wecontrol.router.data.model.AppLanguage
import com.wecontrol.router.ui.screens.DashboardScreen
import com.wecontrol.router.ui.screens.DevicesScreen
import com.wecontrol.router.ui.screens.LineStatsScreen
import com.wecontrol.router.ui.screens.LoginScreen
import com.wecontrol.router.ui.screens.SettingsScreen
import com.wecontrol.router.ui.screens.WebAdminScreen
import com.wecontrol.router.ui.screens.WifiScreen
import com.wecontrol.router.ui.state.MainViewModel
import com.wecontrol.router.ui.state.UiEvent
import com.wecontrol.router.ui.theme.StatusRed
import java.util.Locale

enum class MainTab(val labelRes: Int, val icon: ImageVector) {
    DASHBOARD(R.string.nav_dashboard, Icons.Rounded.Dashboard),
    DEVICES(R.string.nav_devices, Icons.Rounded.Devices),
    WIFI(R.string.nav_wifi, Icons.Rounded.Wifi),
    LINE(R.string.nav_line, Icons.Rounded.Speed),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings)
}

@Composable
fun AppRoot(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val monthlyQuotaGb by viewModel.monthlyQuotaGb.collectAsStateWithLifecycle()
    val autoRefresh by viewModel.autoRefresh.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.DASHBOARD) }
    var showWebAdmin by remember { mutableStateOf(false) }
    var showRebootDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val wifiSavedMsg = stringResource(R.string.wifi_saved)
    val rebootSentMsg = stringResource(R.string.reboot_sent)
    val deviceUpdatedMsg = stringResource(R.string.device_updated)

    val isArabic = when (language) {
        AppLanguage.ARABIC -> true
        AppLanguage.ENGLISH -> false
        AppLanguage.SYSTEM -> Locale.getDefault().language == "ar"
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Toast -> snackbarHostState.showSnackbar(event.message)
                UiEvent.WifiSaved -> snackbarHostState.showSnackbar(wifiSavedMsg)
                UiEvent.RebootSent -> snackbarHostState.showSnackbar(rebootSentMsg)
                UiEvent.DeviceUpdated -> snackbarHostState.showSnackbar(deviceUpdatedMsg)
                UiEvent.NavigateToWebAdmin -> showWebAdmin = true
            }
        }
    }

    if (showWebAdmin) {
        WebAdminScreen(
            url = viewModel.getRouterWebUrl(),
            onBack = { showWebAdmin = false }
        )
        return
    }

    if (uiState.session == null) {
        LoginScreen(
            uiState = uiState,
            currentLanguage = language,
            onToggleLanguage = {
                val next = if (language == AppLanguage.ENGLISH) AppLanguage.ARABIC else AppLanguage.ENGLISH
                viewModel.setLanguage(next)
            },
            onUpdateHost = { host -> viewModel.updateCredentials { it.copy(host = host) } },
            onUpdateUsername = { user -> viewModel.updateCredentials { it.copy(username = user) } },
            onUpdatePassword = { pass -> viewModel.updateCredentials { it.copy(password = pass) } },
            onUpdateModel = { model -> viewModel.updateCredentials { it.copy(model = model) } },
            onUpdateHttps = { https -> viewModel.updateCredentials { it.copy(useHttps = https) } },
            onUpdateRemember = { remember -> viewModel.updateCredentials { it.copy(remember = remember) } },
            onDetectRouter = viewModel::detectRouter,
            onConnect = viewModel::connect,
            onDemoMode = viewModel::enterDemoMode,
            onOpenWebAdmin = { showWebAdmin = true }
        )
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                MainTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(stringResource(tab.labelRes), maxLines = 1) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                MainTab.DASHBOARD -> DashboardScreen(
                    uiState = uiState,
                    isArabic = isArabic,
                    onRefresh = viewModel::refreshSnapshot,
                    onRebootClick = { showRebootDialog = true },
                    onOpenPing = {
                        currentTab = MainTab.LINE
                        viewModel.startPing("8.8.8.8")
                    },
                    onOpenWebAdmin = { showWebAdmin = true },
                    onOpenDevices = { currentTab = MainTab.DEVICES },
                    onScanLan = {
                        currentTab = MainTab.LINE
                        viewModel.scanLan()
                    }
                )

                MainTab.DEVICES -> DevicesScreen(
                    uiState = uiState,
                    onRefresh = viewModel::refreshSnapshot,
                    onToggleBlock = viewModel::toggleDeviceBlock,
                    onSaveNickname = viewModel::saveDeviceNickname,
                    onApplySpeedLimit = viewModel::applySpeedLimit
                )

                MainTab.WIFI -> WifiScreen(
                    uiState = uiState,
                    onSaveBand = viewModel::updateWifiBand
                )

                MainTab.LINE -> LineStatsScreen(
                    uiState = uiState,
                    onRefresh = viewModel::refreshSnapshot,
                    onStartPing = viewModel::startPing,
                    onScanLan = viewModel::scanLan,
                    onResetUsage = viewModel::resetLocalUsageCounter
                )

                MainTab.SETTINGS -> SettingsScreen(
                    uiState = uiState,
                    language = language,
                    theme = theme,
                    monthlyQuotaGb = monthlyQuotaGb,
                    autoRefresh = autoRefresh,
                    onSelectLanguage = viewModel::setLanguage,
                    onSelectTheme = viewModel::setTheme,
                    onUpdateQuotaGb = viewModel::setMonthlyQuotaGb,
                    onToggleAutoRefresh = viewModel::setAutoRefresh,
                    onOpenWebAdmin = { showWebAdmin = true },
                    onSwitchToDemo = viewModel::enterDemoMode,
                    onRebootClick = { showRebootDialog = true },
                    onDisconnect = {
                        currentTab = MainTab.DASHBOARD
                        viewModel.disconnect()
                    }
                )
            }
        }
    }

    if (showRebootDialog) {
        AlertDialog(
            onDismissRequest = { showRebootDialog = false },
            title = { Text(stringResource(R.string.reboot_confirm_title)) },
            text = { Text(stringResource(R.string.reboot_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRebootDialog = false
                        viewModel.rebootRouter()
                    }
                ) {
                    Text(stringResource(R.string.confirm), color = StatusRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRebootDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
