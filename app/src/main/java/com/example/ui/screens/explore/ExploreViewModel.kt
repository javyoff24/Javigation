package com.example.ui.screens.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.explore.ExploreRepository
import com.example.core.location.LocationTracker
import com.example.core.model.AppSettings
import com.example.core.model.ExploreCategory
import com.example.core.model.GeoPoint
import com.example.core.model.LocationState
import com.example.core.model.Place
import com.example.core.model.UiResource
import com.example.core.repository.SavedPlacesRepository
import com.example.core.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExploreUiState(val selectedCategory: ExploreCategory = ExploreCategory.RESTAURANTS, val placesState: UiResource<List<Place>> = UiResource.Idle)

class ExploreViewModel(
    private val exploreRepository: ExploreRepository,
    private val locationTracker: LocationTracker,
    private val settingsRepository: SettingsRepository,
    private val savedPlacesRepository: SavedPlacesRepository
) : ViewModel() {
    val locationState: StateFlow<LocationState> = locationTracker.locationState
    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())
    private val _uiState = MutableStateFlow(ExploreUiState())
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    fun selectCategory(category: ExploreCategory, fallbackCenter: GeoPoint? = null) {
        _uiState.update { it.copy(selectedCategory = category) }
        loadNearby(category, fallbackCenter)
    }

    fun loadNearby(category: ExploreCategory = _uiState.value.selectedCategory, fallbackCenter: GeoPoint? = null) {
        val center = (locationTracker.locationState.value as? LocationState.Active)?.point ?: locationTracker.lastKnownPoint.value ?: fallbackCenter ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(placesState = UiResource.Loading) }
            exploreRepository.fetchNearbyPlaces(center, category, settings.value.language)
                .onSuccess { list -> _uiState.update { it.copy(placesState = UiResource.Success(list)) } }
                .onFailure { err -> _uiState.update { it.copy(placesState = UiResource.Error(err.message ?: "Failed to load places")) } }
        }
    }

    fun saveFavorite(place: Place) { viewModelScope.launch { savedPlacesRepository.addFavorite(place) } }
}
