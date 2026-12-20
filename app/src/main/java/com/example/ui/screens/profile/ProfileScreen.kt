package com.example.ui.screens.profile

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.DirectionsBoat
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Toll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.localization.LocalAppStrings
import com.example.core.model.AppLanguage
import com.example.core.model.AppThemeMode
import com.example.core.model.DistanceUnit
import com.example.core.model.LocationState
import com.example.core.model.MapStyleOption
import com.example.ui.components.JavigationLogoMark
import com.example.ui.components.SectionHeader

@Composable
fun ProfileScreen(viewModel: ProfileViewModel, onOpenOfflineMaps: () -> Unit, modifier: Modifier = Modifier) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val locationState by viewModel.locationState.collectAsStateWithLifecycle()

    var showLanguageDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showUnitDialog by remember { mutableStateOf(false) }
    var showStyleDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    val hasPermission = locationState !is LocationState.PermissionRequired && locationState !is LocationState.PermissionPermanentlyDenied

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
        LazyColumn(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).statusBarsPadding(), contentPadding = PaddingValues(bottom = 28.dp)) {
            item {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    JavigationLogoMark(size = 52.dp); Spacer(Modifier.width(14.dp))
                    Column {
                        Text(strings.appName, style = MaterialTheme.typography.headlineLarge)
                        Text(strings.profileTitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item { SectionHeader(strings.sectionAppearance) }
            item {
                SettingsGroupCard {
                    SettingsActionRow(Icons.Rounded.Language, strings.languageLabel, "settings_language_row", settings.language.nativeName) { showLanguageDialog = true }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SettingsActionRow(Icons.Rounded.Palette, strings.themeLabel, "settings_theme_row", when (settings.themeMode) { AppThemeMode.SYSTEM -> strings.themeSystem; AppThemeMode.DARK -> strings.themeDark; AppThemeMode.LIGHT -> strings.themeLight }) { showThemeDialog = true }
                }
                Spacer(Modifier.height(14.dp))
            }
            item { SectionHeader(strings.sectionNavigation) }
            item {
                SettingsGroupCard {
                    SettingsSwitchRow(Icons.AutoMirrored.Rounded.VolumeUp, strings.voiceGuidanceLabel, settings.voiceGuidanceEnabled, "settings_voice_switch", strings.voiceGuidanceSub, viewModel::setVoiceEnabled)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SettingsActionRow(Icons.Rounded.Straighten, strings.distanceUnitLabel, "settings_unit_row", if (settings.distanceUnit == DistanceUnit.KILOMETERS) strings.unitKm else strings.unitMi) { showUnitDialog = true }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SettingsSwitchRow(Icons.Rounded.Toll, strings.avoidTollsLabel, settings.avoidTolls, "settings_avoid_tolls", onCheckedChange = viewModel::setAvoidTolls)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SettingsSwitchRow(Icons.Rounded.Route, strings.avoidHighwaysLabel, settings.avoidHighways, "settings_avoid_highways", onCheckedChange = viewModel::setAvoidHighways)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SettingsSwitchRow(Icons.Rounded.DirectionsBoat, strings.avoidFerriesLabel, settings.avoidFerries, "settings_avoid_ferries", onCheckedChange = viewModel::setAvoidFerries)
                }
                Spacer(Modifier.height(14.dp))
            }
            item { SectionHeader(strings.sectionMap) }
            item {
                SettingsGroupCard {
                    SettingsActionRow(Icons.Rounded.Layers, strings.mapStyleLabel, "settings_map_style_row", strings.styleLabel(settings.mapStyle)) { showStyleDialog = true }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SettingsActionRow(Icons.Rounded.OfflinePin, strings.manageOfflineMaps, "settings_offline_row", onClick = onOpenOfflineMaps)
                }
                Spacer(Modifier.height(14.dp))
            }
            item { SectionHeader(strings.sectionSystem) }
            item {
                SettingsGroupCard {
                    SettingsActionRow(Icons.Rounded.LocationOn, strings.locationPermissionStatus, "settings_permission_row", if (hasPermission) strings.permissionGranted else strings.permissionNotGranted) {
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SettingsActionRow(Icons.Rounded.Info, strings.aboutTitle, "settings_about_row", "v1.0 · OpenStreetMap") { showAboutDialog = true }
                }
            }
        }
    }

    if (showLanguageDialog) OptionPickerDialog(strings.languageLabel, AppLanguage.entries, settings.language, { "${it.nativeName} (${it.displayName})" }, { viewModel.setLanguage(it); showLanguageDialog = false }, { showLanguageDialog = false })
    if (showThemeDialog) OptionPickerDialog(strings.themeLabel, AppThemeMode.entries, settings.themeMode, { when (it) { AppThemeMode.SYSTEM -> strings.themeSystem; AppThemeMode.DARK -> strings.themeDark; AppThemeMode.LIGHT -> strings.themeLight } }, { viewModel.setThemeMode(it); showThemeDialog = false }, { showThemeDialog = false })
    if (showUnitDialog) OptionPickerDialog(strings.distanceUnitLabel, DistanceUnit.entries, settings.distanceUnit, { if (it == DistanceUnit.KILOMETERS) strings.unitKm else strings.unitMi }, { viewModel.setDistanceUnit(it); showUnitDialog = false }, { showUnitDialog = false })
    if (showStyleDialog) OptionPickerDialog(strings.mapStyleLabel, MapStyleOption.entries, settings.mapStyle, { strings.styleLabel(it) }, { viewModel.setMapStyle(it); showStyleDialog = false }, { showStyleDialog = false })
    if (showAboutDialog) AlertDialog(
        onDismissRequest = { showAboutDialog = false },
        title = { Text(strings.aboutTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(strings.aboutBody)
                Text(strings.attributionText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text(strings.done) } }
    )
}

@Composable
private fun SettingsGroupCard(content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) { Column { content() } }
}

@Composable
private fun SettingsActionRow(icon: ImageVector, title: String, testTag: String, subtitle: String? = null, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp).testTag(testTag), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsSwitchRow(icon: ImageVector, title: String, checked: Boolean, testTag: String, subtitle: String? = null, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(horizontal = 16.dp, vertical = 10.dp).testTag(testTag), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun <T> OptionPickerDialog(title: String, options: List<T>, selected: T, labelFor: (T) -> String, onSelect: (T) -> Unit, onDismiss: () -> Unit) {
    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                options.forEach { option ->
                    Row(modifier = Modifier.fillMaxWidth().clickable { onSelect(option) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = option == selected, onClick = { onSelect(option) }); Spacer(Modifier.width(8.dp))
                        Text(labelFor(option), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }, confirmButton = {}
    )
}
