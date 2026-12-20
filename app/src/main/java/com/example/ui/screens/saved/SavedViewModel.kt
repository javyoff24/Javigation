package com.example.ui.screens.saved

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.PlaceCollection
import com.example.core.model.RecentSearch
import com.example.core.model.SavedPlace
import com.example.core.repository.SavedPlacesRepository
import com.example.core.search.SearchRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SavedViewModel(
    private val savedPlacesRepository: SavedPlacesRepository,
    private val searchRepository: SearchRepository
) : ViewModel() {
    val savedPlaces: StateFlow<List<SavedPlace>> = savedPlacesRepository.allSavedPlaces.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val collections: StateFlow<List<PlaceCollection>> = savedPlacesRepository.collections.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val recentSearches: StateFlow<List<RecentSearch>> = searchRepository.recentSearches.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun createCollection(name: String) { if (name.isNotBlank()) viewModelScope.launch { savedPlacesRepository.createCollection(name) } }
    fun updateSavedPlace(place: SavedPlace) { viewModelScope.launch { savedPlacesRepository.updateSavedPlace(place) } }
    fun deleteSavedPlace(id: Long) { viewModelScope.launch { savedPlacesRepository.deleteSavedPlace(id) } }
    fun clearRecentSearches() { viewModelScope.launch { searchRepository.clearRecentSearches() } }
}
