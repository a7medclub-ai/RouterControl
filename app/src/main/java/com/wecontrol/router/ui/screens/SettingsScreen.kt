package com.wecontrol.router.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.wecontrol.router.R
import com.wecontrol.router.data.model.AppLanguage
import com.wecontrol.router.data.model.AppTheme
import com.wecontrol.router.ui.components.LtrText
import com.wecontrol.router.ui.state.MainUiState
import com.wecontrol.router.ui.theme.StatusAmber
import com.wecontrol.router.ui.theme.StatusRed

@Composable
fun SettingsScreen(
    uiState: MainUiState,
    language: AppLanguage,
    theme: AppTheme,
    monthlyQuotaGb: Int,
    autoRefresh: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTheme: (AppTheme) -> Unit,
    onUpdateQuotaGb: (Int) -> Unit,
    onToggleAutoRefresh: (Boolean) -> Unit,
    onOpenWebAdmin: () -> Unit,
    onSwitchToDemo: () -> Unit,
    onRebootClick: () -> Unit,
    onDisconnect: () -> Unit
) {
    var showQuotaDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Router info card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.section_router),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Router, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            LtrText(
                                text = uiState.snapshot.systemInfo.modelName.ifBlank { uiState.session?.modelDisplayName ?: "Router" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            LtrText(
                                text = "${uiState.session?.host ?: uiState.credentials.host} • ${uiState.snapshot.systemInfo.firmwareVersion.ifBlank { "—" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.web_fallback_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // App Preferences
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.section_app),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    // Language selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(stringResource(R.string.language_label), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        }
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            val langs = listOf(
                                AppLanguage.ARABIC to stringResource(R.string.lang_ar),
                                AppLanguage.ENGLISH to stringResource(R.string.lang_en),
                                AppLanguage.SYSTEM to stringResource(R.string.lang_system)
                            )
                            langs.forEachIndexed { idx, (lang, label) ->
                                SegmentedButton(
                                    selected = language == lang,
                                    onClick = { onSelectLanguage(lang) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, langs.size),
                                    label = { Text(label, maxLines = 1) }
                                )
                            }
                        }
                    }

                    // Theme selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(stringResource(R.string.theme_label), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        }
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            val themes = listOf(
                                AppTheme.SYSTEM to stringResource(R.string.theme_system),
                                AppTheme.DARK to stringResource(R.string.theme_dark),
                                AppTheme.LIGHT to stringResource(R.string.theme_light)
                            )
                            themes.forEachIndexed { idx, (t, label) ->
                                SegmentedButton(
                                    selected = theme == t,
                                    onClick = { onSelectTheme(t) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, themes.size),
                                    label = { Text(label, maxLines = 1) }
                                )
                            }
                        }
                    }

                    HorizontalDivider()

                    // Monthly Quota
                    SettingsActionRow(
                        icon = Icons.Rounded.DataUsage,
                        title = stringResource(R.string.quota_setting_label),
                        subtitle = "$monthlyQuotaGb GB",
                        onClick = { showQuotaDialog = true }
                    )

                    // Auto Refresh
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(stringResource(R.string.auto_refresh_label), style = MaterialTheme.typography.bodyLarge)
                        }
                        Switch(checked = autoRefresh, onCheckedChange = onToggleAutoRefresh)
                    }
                }
            }
        }

        // Tools & Actions
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.section_tools),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(6.dp))
                    SettingsActionRow(
                        icon = Icons.Rounded.OpenInBrowser,
                        title = stringResource(R.string.web_admin_title),
                        subtitle = uiState.session?.host ?: uiState.credentials.host,
                        onClick = onOpenWebAdmin
                    )
                    HorizontalDivider()
                    if (uiState.session?.isDemo != true) {
                        SettingsActionRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = stringResource(R.string.switch_to_demo),
                            tint = StatusAmber,
                            onClick = onSwitchToDemo
                        )
                        HorizontalDivider()
                    }
                    SettingsActionRow(
                        icon = Icons.Rounded.RestartAlt,
                        title = stringResource(R.string.action_reboot),
                        tint = StatusRed,
                        onClick = onRebootClick
                    )
                    HorizontalDivider()
                    SettingsActionRow(
                        icon = Icons.Rounded.Logout,
                        title = stringResource(R.string.logout_button),
                        tint = StatusRed,
                        onClick = onDisconnect
                    )
                }
            }
        }

        // About
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(stringResource(R.string.about_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            stringResource(R.string.about_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showQuotaDialog) {
        var input by remember { mutableStateOf(monthlyQuotaGb.toString()) }
        AlertDialog(
            onDismissRequest = { showQuotaDialog = false },
            title = { Text(stringResource(R.string.quota_setting_label)) },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.filter(Char::isDigit) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    suffix = { Text("GB") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        input.toIntOrNull()?.let { onUpdateQuotaGb(it) }
                        showQuotaDialog = false
                    }
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showQuotaDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = tint, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                LtrText(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
