package com.example.core.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.AppLanguage
import com.example.core.model.AppSettings
import com.example.core.model.AppThemeMode
import com.example.core.model.DistanceUnit
import com.example.core.model.MapStyleOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.javigationDataStore: DataStore<Preferences> by preferencesDataStore(name = "javigation_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val VOICE_ENABLED = booleanPreferencesKey("voice_enabled")
        val DISTANCE_UNIT = stringPreferencesKey("distance_unit")
        val MAP_STYLE = stringPreferencesKey("map_style")
        val AVOID_TOLLS = booleanPreferencesKey("avoid_tolls")
        val AVOID_HIGHWAYS = booleanPreferencesKey("avoid_highways")
        val AVOID_FERRIES = booleanPreferencesKey("avoid_ferries")
        val IS_3D_MODE = booleanPreferencesKey("is_3d_mode")
        val TRAFFIC_LAYER = booleanPreferencesKey("traffic_layer")
    }

    val settingsFlow: Flow<AppSettings> = context.javigationDataStore.data.map { prefs ->
        AppSettings(
            language = AppLanguage.entries.firstOrNull { it.code == prefs[Keys.LANGUAGE] } ?: AppLanguage.ENGLISH,
            themeMode = AppThemeMode.entries.firstOrNull { it.key == prefs[Keys.THEME_MODE] } ?: AppThemeMode.DARK,
            voiceGuidanceEnabled = prefs[Keys.VOICE_ENABLED] ?: true,
            distanceUnit = DistanceUnit.entries.firstOrNull { it.key == prefs[Keys.DISTANCE_UNIT] } ?: DistanceUnit.KILOMETERS,
            mapStyle = MapStyleOption.entries.firstOrNull { it.key == prefs[Keys.MAP_STYLE] } ?: MapStyleOption.DARK,
            avoidTolls = prefs[Keys.AVOID_TOLLS] ?: false,
            avoidHighways = prefs[Keys.AVOID_HIGHWAYS] ?: false,
            avoidFerries = prefs[Keys.AVOID_FERRIES] ?: false,
            is3DMode = prefs[Keys.IS_3D_MODE] ?: true,
            trafficLayerEnabled = prefs[Keys.TRAFFIC_LAYER] ?: false
        )
    }

    suspend fun setLanguage(language: AppLanguage) { context.javigationDataStore.edit { it[Keys.LANGUAGE] = language.code } }
    suspend fun setThemeMode(mode: AppThemeMode) { context.javigationDataStore.edit { it[Keys.THEME_MODE] = mode.key } }
    suspend fun setVoiceGuidanceEnabled(enabled: Boolean) { context.javigationDataStore.edit { it[Keys.VOICE_ENABLED] = enabled } }
    suspend fun setDistanceUnit(unit: DistanceUnit) { context.javigationDataStore.edit { it[Keys.DISTANCE_UNIT] = unit.key } }
    suspend fun setMapStyle(style: MapStyleOption) { context.javigationDataStore.edit { it[Keys.MAP_STYLE] = style.key } }
    suspend fun setAvoidTolls(avoid: Boolean) { context.javigationDataStore.edit { it[Keys.AVOID_TOLLS] = avoid } }
    suspend fun setAvoidHighways(avoid: Boolean) { context.javigationDataStore.edit { it[Keys.AVOID_HIGHWAYS] = avoid } }
    suspend fun setAvoidFerries(avoid: Boolean) { context.javigationDataStore.edit { it[Keys.AVOID_FERRIES] = avoid } }
    suspend fun set3DMode(enabled: Boolean) { context.javigationDataStore.edit { it[Keys.IS_3D_MODE] = enabled } }
    suspend fun setTrafficLayerEnabled(enabled: Boolean) { context.javigationDataStore.edit { it[Keys.TRAFFIC_LAYER] = enabled } }
}
