package com.example.ui.screens.offline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.database.CachedRouteEntity
import com.example.core.map.MapCameraBounds
import com.example.core.model.AppSettings
import com.example.core.model.OfflineRegionItem
import com.example.core.model.RegionPreset
import com.example.core.offline.OfflineMapManager
import com.example.core.routing.RoutingRepository
import com.example.core.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class OfflineMapsViewModel(
    private val offlineMapManager: OfflineMapManager,
    private val routingRepository: RoutingRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {
    val regions: StateFlow<List<OfflineRegionItem>> = offlineMapManager.regionsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val cachedRoutes: StateFlow<List<CachedRouteEntity>> = routingRepository.cachedRoutesFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())
    val presets: List<RegionPreset> = offlineMapManager.curatedPresets
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun downloadPreset(preset: RegionPreset) {
        offlineMapManager.startRegionDownload(preset.name, preset.country, settings.value.mapStyle.styleUrl, preset.north, preset.south, preset.east, preset.west, preset.minZoom, preset.maxZoom) { res ->
            res.onFailure { _statusMessage.value = it.message ?: "Download failed" }
        }
    }

    fun downloadCurrentViewport(bounds: MapCameraBounds) {
        val halfLat = ((bounds.north - bounds.south) / 2.0).coerceIn(0.03, 0.20)
        val halfLon = ((bounds.east - bounds.west) / 2.0).coerceIn(0.03, 0.25)
        val label = "Map Area (${String.format("%.2f", bounds.center.latitude)}, ${String.format("%.2f", bounds.center.longitude)})"
        offlineMapManager.startRegionDownload(label, "Custom region", settings.value.mapStyle.styleUrl, bounds.center.latitude + halfLat, bounds.center.latitude - halfLat, bounds.center.longitude + halfLon, bounds.center.longitude - halfLon, 9.0, 14.0) { res ->
            res.onFailure { _statusMessage.value = it.message ?: "Viewport download failed" }
        }
    }

    fun pauseRegion(item: OfflineRegionItem) = offlineMapManager.pauseRegion(item)
    fun resumeRegion(item: OfflineRegionItem) = offlineMapManager.resumeRegion(item)
    fun deleteRegion(item: OfflineRegionItem) = offlineMapManager.deleteRegion(item)
    fun clearCache() = offlineMapManager.clearAmbientCache { ok -> _statusMessage.value = if (ok) "Map cache cleared" else "Could not clear cache" }
    fun deleteCachedRoute(id: Long) { viewModelScope.launch { routingRepository.deleteCachedRoute(id) } }
    fun consumeMessage() { _statusMessage.value = null }
}
