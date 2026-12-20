package com.example.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.location.LocationTracker
import com.example.core.model.AppLanguage
import com.example.core.model.AppSettings
import com.example.core.model.AppThemeMode
import com.example.core.model.DistanceUnit
import com.example.core.model.LocationState
import com.example.core.model.MapStyleOption
import com.example.core.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val settingsRepository: SettingsRepository,
    private val locationTracker: LocationTracker
) : ViewModel() {
    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())
    val locationState: StateFlow<LocationState> = locationTracker.locationState

    fun setLanguage(language: AppLanguage) { viewModelScope.launch { settingsRepository.setLanguage(language) } }
    fun setThemeMode(mode: AppThemeMode) { viewModelScope.launch { settingsRepository.setThemeMode(mode) } }
    fun setVoiceEnabled(enabled: Boolean) { viewModelScope.launch { settingsRepository.setVoiceGuidanceEnabled(enabled) } }
    fun setDistanceUnit(unit: DistanceUnit) { viewModelScope.launch { settingsRepository.setDistanceUnit(unit) } }
    fun setMapStyle(style: MapStyleOption) { viewModelScope.launch { settingsRepository.setMapStyle(style) } }
    fun setAvoidTolls(avoid: Boolean) { viewModelScope.launch { settingsRepository.setAvoidTolls(avoid) } }
    fun setAvoidHighways(avoid: Boolean) { viewModelScope.launch { settingsRepository.setAvoidHighways(avoid) } }
    fun setAvoidFerries(avoid: Boolean) { viewModelScope.launch { settingsRepository.setAvoidFerries(avoid) } }
}
