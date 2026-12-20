package com.example.ui.screens.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.location.LocationTracker
import com.example.core.map.MapCameraBounds
import com.example.core.map.MapCameraCommand
import com.example.core.model.ActiveNavigationState
import com.example.core.model.AppSettings
import com.example.core.model.GeoPoint
import com.example.core.model.LocationState
import com.example.core.model.MapStyleOption
import com.example.core.model.Place
import com.example.core.model.RecentSearch
import com.example.core.model.RouteOption
import com.example.core.model.SavedPlaceCategory
import com.example.core.model.TransportMode
import com.example.core.model.UiResource
import com.example.core.offline.OfflineMapManager
import com.example.core.repository.SavedPlacesRepository
import com.example.core.routing.GeoMath
import com.example.core.routing.RoutingRepository
import com.example.core.search.SearchRepository
import com.example.core.settings.SettingsRepository
import com.example.core.voice.VoiceNavigator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SearchTargetField { DESTINATION, ORIGIN }

data class MapScreenUiState(
    val isSearchSheetOpen: Boolean = false,
    val searchTargetField: SearchTargetField = SearchTargetField.DESTINATION,
    val searchQuery: String = "",
    val searchResults: UiResource<List<Place>> = UiResource.Idle,
    val selectedPlace: Place? = null,
    val isRoutePlannerOpen: Boolean = false,
    val customOrigin: Place? = null,
    val transportMode: TransportMode = TransportMode.DRIVING,
    val routesState: UiResource<List<RouteOption>> = UiResource.Idle,
    val selectedRouteIndex: Int = 0,
    val followLocation: Boolean = true,
    val isStyleSheetOpen: Boolean = false,
    val cameraCommand: MapCameraCommand? = null,
    val lastBounds: MapCameraBounds? = null,
    val cameraBearing: Double = 0.0,
    val snackbarMessage: String? = null
)

class MapViewModel(
    private val locationTracker: LocationTracker,
    private val searchRepository: SearchRepository,
    private val routingRepository: RoutingRepository,
    private val savedPlacesRepository: SavedPlacesRepository,
    private val settingsRepository: SettingsRepository,
    private val voiceNavigator: VoiceNavigator,
    private val offlineMapManager: OfflineMapManager
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())
    val locationState: StateFlow<LocationState> = locationTracker.locationState
    val recentSearches: StateFlow<List<RecentSearch>> = searchRepository.recentSearches.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val voiceLanguageFallback: StateFlow<Boolean> = voiceNavigator.languageFallbackToEnglish

    private val _uiState = MutableStateFlow(MapScreenUiState())
    val uiState: StateFlow<MapScreenUiState> = _uiState.asStateFlow()

    private val _activeNav = MutableStateFlow<ActiveNavigationState?>(null)
    val activeNav: StateFlow<ActiveNavigationState?> = _activeNav.asStateFlow()

    private var searchJob: Job? = null
    private var lastRecalcTimeMillis = 0L

    init {
        viewModelScope.launch { settings.collect { voiceNavigator.setLanguage(it.language) } }
        viewModelScope.launch { locationTracker.locationState.collect { if (it is LocationState.Active) updateActiveNavigationWithLocation(it) } }
    }

    fun onPermissionStateChanged(granted: Boolean, permanentlyDenied: Boolean = false) {
        when {
            granted -> locationTracker.startTracking(highAccuracy = true)
            permanentlyDenied -> locationTracker.markPermissionPermanentlyDenied()
            else -> locationTracker.refreshPermissionState()
        }
    }

    fun openSearch(target: SearchTargetField = SearchTargetField.DESTINATION) {
        _uiState.update { it.copy(isSearchSheetOpen = true, searchTargetField = target, searchQuery = "", searchResults = UiResource.Idle) }
    }

    fun closeSearch() { _uiState.update { it.copy(isSearchSheetOpen = false) } }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.trim().length < 2) { _uiState.update { it.copy(searchResults = UiResource.Idle) }; return }
        searchJob = viewModelScope.launch {
            delay(350L)
            _uiState.update { it.copy(searchResults = UiResource.Loading) }
            val bias = locationTracker.lastKnownPoint.value ?: _uiState.value.lastBounds?.center
            searchRepository.searchPlaces(query, bias, settings.value.language)
                .onSuccess { list -> _uiState.update { it.copy(searchResults = UiResource.Success(list)) } }
                .onFailure { err -> _uiState.update { it.copy(searchResults = UiResource.Error(err.message ?: "Search failed")) } }
        }
    }

    fun onPlaceSelectedFromSearch(place: Place) {
        viewModelScope.launch { searchRepository.saveRecentSearch(_uiState.value.searchQuery, place) }
        if (_uiState.value.searchTargetField == SearchTargetField.ORIGIN) {
            _uiState.update { it.copy(isSearchSheetOpen = false, customOrigin = place, isRoutePlannerOpen = true) }
            calculateCurrentRoute()
        } else {
            _uiState.update { it.copy(isSearchSheetOpen = false, selectedPlace = place, followLocation = false, cameraCommand = MapCameraCommand.FlyTo(place.location, 15.2)) }
        }
    }

    fun onRecentSearchClicked(recent: RecentSearch) = onPlaceSelectedFromSearch(
        Place("rec_${recent.id}", recent.placeName, recent.subtitle, recent.subtitle, GeoPoint(recent.latitude, recent.longitude))
    )

    fun clearRecentSearches() { viewModelScope.launch { searchRepository.clearRecentSearches() } }

    fun onExternalPlaceSelected(place: Place, startRouteImmediately: Boolean = false) {
        _uiState.update { it.copy(selectedPlace = place, followLocation = false, isSearchSheetOpen = false, cameraCommand = MapCameraCommand.FlyTo(place.location, 15.2)) }
        if (startRouteImmediately) openRoutePlanner(place)
    }

    fun onMapLongPress(point: GeoPoint) {
        val temp = Place("pin_${point.latitude}_${point.longitude}", String.format("%.5f, %.5f", point.latitude, point.longitude), "Dropped pin", String.format("%.5f, %.5f", point.latitude, point.longitude), point)
        _uiState.update { it.copy(selectedPlace = temp, followLocation = false, cameraCommand = MapCameraCommand.FlyTo(point, maxOf(_uiState.value.lastBounds?.zoom ?: 14.0, 14.0))) }
        viewModelScope.launch {
            val resolved = searchRepository.reverseGeocode(point, settings.value.language)
            if (resolved != null && _uiState.value.selectedPlace?.location == point) _uiState.update { it.copy(selectedPlace = resolved) }
        }
    }

    fun dismissSelectedPlace() {
        if (_activeNav.value != null) return
        _uiState.update { it.copy(selectedPlace = null, isRoutePlannerOpen = false, routesState = UiResource.Idle) }
    }

    fun openRoutePlanner(destination: Place? = _uiState.value.selectedPlace) {
        val dest = destination ?: return
        _uiState.update { it.copy(selectedPlace = dest, isRoutePlannerOpen = true, followLocation = false) }
        calculateCurrentRoute()
    }

    fun closeRoutePlanner() { _uiState.update { it.copy(isRoutePlannerOpen = false, routesState = UiResource.Idle, selectedRouteIndex = 0) } }

    fun setTransportMode(mode: TransportMode) {
        if (_uiState.value.transportMode == mode) return
        _uiState.update { it.copy(transportMode = mode, selectedRouteIndex = 0) }
        calculateCurrentRoute()
    }

    fun swapOriginAndDestination() {
        val dest = _uiState.value.selectedPlace ?: return
        val orig = _uiState.value.customOrigin ?: currentOriginPlace() ?: return
        _uiState.update { it.copy(customOrigin = dest, selectedPlace = orig, selectedRouteIndex = 0) }
        calculateCurrentRoute()
    }

    fun selectRouteAlternative(index: Int) {
        val routes = (_uiState.value.routesState as? UiResource.Success)?.data ?: return
        if (index in routes.indices) _uiState.update { it.copy(selectedRouteIndex = index, cameraCommand = MapCameraCommand.FitBounds(routes[index].geometry)) }
    }

    fun calculateCurrentRoute() {
        val dest = _uiState.value.selectedPlace ?: return
        val originPlace = _uiState.value.customOrigin ?: currentOriginPlace()
        if (originPlace == null) {
            _uiState.update { it.copy(routesState = UiResource.Error("Enable GPS or choose a starting point to calculate a route.")) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(routesState = UiResource.Loading) }
            routingRepository.calculateRoutes(originPlace.location, dest, _uiState.value.transportMode, settings.value)
                .onSuccess { routes ->
                    _uiState.update { it.copy(routesState = UiResource.Success(routes), selectedRouteIndex = 0, cameraCommand = routes.firstOrNull()?.geometry?.let { pts -> MapCameraCommand.FitBounds(pts) }) }
                }
                .onFailure { err -> _uiState.update { it.copy(routesState = UiResource.Error(err.message ?: "Route calculation failed")) } }
        }
    }

    fun startNavigation() {
        val routes = (_uiState.value.routesState as? UiResource.Success)?.data ?: return
        val route = routes.getOrNull(_uiState.value.selectedRouteIndex) ?: return
        val dest = _uiState.value.selectedPlace ?: return
        val origin = _uiState.value.customOrigin ?: currentOriginPlace() ?: Place("origin", "Start", "", "", route.geometry.firstOrNull() ?: dest.location)
        voiceNavigator.resetTracking()
        val now = System.currentTimeMillis()
        _activeNav.value = ActiveNavigationState(
            route = route, destination = dest, origin = origin, currentStepIndex = 0,
            distanceToNextStepMeters = route.steps.firstOrNull()?.distanceMeters ?: route.distanceMeters,
            distanceRemainingMeters = route.distanceMeters, durationRemainingSeconds = route.durationSeconds,
            estimatedArrivalEpochMillis = now + (route.durationSeconds * 1000.0).toLong(),
            currentSpeedMps = (locationState.value as? LocationState.Active)?.speedMps ?: 0f,
            followUserLocation = true, isVoiceMuted = !settings.value.voiceGuidanceEnabled
        )
        _uiState.update { it.copy(isRoutePlannerOpen = false, followLocation = true, cameraCommand = route.geometry.firstOrNull()?.let { p -> MapCameraCommand.FlyTo(p, 17.0) }) }
        route.steps.firstOrNull()?.let { voiceNavigator.announceStepIfNeeded(0, it, 500.0, settings.value.distanceUnit, settings.value.voiceGuidanceEnabled) }
    }

    fun stopNavigation() {
        _activeNav.value = null
        voiceNavigator.resetTracking()
        _uiState.update { it.copy(routesState = UiResource.Idle, selectedRouteIndex = 0, isRoutePlannerOpen = false) }
    }

    fun toggleNavVoiceMute() { _activeNav.value?.let { _activeNav.value = it.copy(isVoiceMuted = !it.isVoiceMuted) } }

    fun saveSelectedPlace(category: SavedPlaceCategory) {
        val place = _uiState.value.selectedPlace ?: return
        viewModelScope.launch {
            when (category) {
                SavedPlaceCategory.HOME, SavedPlaceCategory.WORK -> savedPlacesRepository.setHomeOrWork(place, category)
                else -> savedPlacesRepository.addFavorite(place)
            }
            _uiState.update { it.copy(snackbarMessage = "Saved ${place.name}") }
        }
    }

    fun onCenterOnGps() {
        val active = locationState.value as? LocationState.Active
        if (active != null) {
            _uiState.update { it.copy(followLocation = true, cameraCommand = MapCameraCommand.FlyTo(active.point, 16.0)) }
            _activeNav.value?.let { _activeNav.value = it.copy(followUserLocation = true) }
        } else locationTracker.startTracking(highAccuracy = true)
    }

    fun onUserPanMap() {
        if (_uiState.value.followLocation) _uiState.update { it.copy(followLocation = false) }
        _activeNav.value?.let { if (it.followUserLocation) _activeNav.value = it.copy(followUserLocation = false) }
    }

    fun toggle3DMode() { viewModelScope.launch { settingsRepository.set3DMode(!settings.value.is3DMode) } }
    fun toggleRoadOverlay() { viewModelScope.launch { settingsRepository.setTrafficLayerEnabled(!settings.value.trafficLayerEnabled) } }
    fun setStyleSheetOpen(open: Boolean) { _uiState.update { it.copy(isStyleSheetOpen = open) } }
    fun selectMapStyle(style: MapStyleOption) { viewModelScope.launch { settingsRepository.setMapStyle(style) } }
    fun zoomIn() { _uiState.update { it.copy(cameraCommand = MapCameraCommand.ZoomIn, followLocation = false) } }
    fun zoomOut() { _uiState.update { it.copy(cameraCommand = MapCameraCommand.ZoomOut, followLocation = false) } }
    fun resetNorth() { _uiState.update { it.copy(cameraCommand = MapCameraCommand.ResetNorth) } }
    fun onBearingChanged(bearing: Double) {
        if (kotlin.math.abs(_uiState.value.cameraBearing - bearing) > 0.5) {
            _uiState.update { it.copy(cameraBearing = bearing) }
        }
    }
    fun consumeCameraCommand() { _uiState.update { it.copy(cameraCommand = null) } }
    fun onBoundsChanged(bounds: MapCameraBounds) { _uiState.update { it.copy(lastBounds = bounds) } }
    fun showSnackbar(message: String) { _uiState.update { it.copy(snackbarMessage = message) } }
    fun consumeSnackbar() { _uiState.update { it.copy(snackbarMessage = null) } }

    fun loadCachedRouteAndPreview(routeId: Long) {
        viewModelScope.launch {
            val cached = routingRepository.loadCachedRouteById(routeId) ?: return@launch
            val endPt = cached.geometry.lastOrNull() ?: return@launch
            _uiState.update {
                it.copy(selectedPlace = Place("cached_dest_$routeId", cached.summary, "Offline cached route", "", endPt), routesState = UiResource.Success(listOf(cached)), selectedRouteIndex = 0, isRoutePlannerOpen = true, followLocation = false, cameraCommand = MapCameraCommand.FitBounds(cached.geometry))
            }
        }
    }

    private fun currentOriginPlace(): Place? = (locationState.value as? LocationState.Active)?.let { Place("gps_origin", "Your GPS location", "", "", it.point) }

    private fun updateActiveNavigationWithLocation(loc: LocationState.Active) {
        val nav = _activeNav.value ?: return
        if (nav.hasArrived) return
        if (GeoMath.haversineMeters(loc.point, nav.destination.location) < 32.0) {
            _activeNav.value = nav.copy(distanceRemainingMeters = 0.0, durationRemainingSeconds = 0.0, currentSpeedMps = loc.speedMps, hasArrived = true)
            voiceNavigator.announceArrival(settings.value.voiceGuidanceEnabled && !nav.isVoiceMuted)
            return
        }
        val (nearestIdx, offRouteMeters) = GeoMath.distanceToPolylineMeters(loc.point, nav.route.geometry)
        val remainingMeters = GeoMath.remainingDistanceAlongRoute(loc.point, nav.route.geometry, nearestIdx)
        val ratio = if (nav.route.distanceMeters > 1.0) (remainingMeters / nav.route.distanceMeters).coerceIn(0.0, 1.5) else 1.0
        val remainingSeconds = nav.route.durationSeconds * ratio
        val steps = nav.route.steps
        var nextIdx = nav.currentStepIndex.coerceIn(0, (steps.size - 1).coerceAtLeast(0))
        while (nextIdx < steps.lastIndex && GeoMath.haversineMeters(loc.point, steps[nextIdx].location) < 28.0) nextIdx++
        val distToNext = steps.getOrNull(nextIdx)?.let { GeoMath.haversineMeters(loc.point, it.location) } ?: remainingMeters
        val isOffRoute = offRouteMeters > 65.0
        _activeNav.value = nav.copy(currentStepIndex = nextIdx, distanceToNextStepMeters = distToNext, distanceRemainingMeters = remainingMeters, durationRemainingSeconds = remainingSeconds, estimatedArrivalEpochMillis = System.currentTimeMillis() + (remainingSeconds * 1000.0).toLong(), currentSpeedMps = loc.speedMps, isOffRoute = isOffRoute)
        steps.getOrNull(nextIdx)?.let { voiceNavigator.announceStepIfNeeded(nextIdx, it, distToNext, settings.value.distanceUnit, settings.value.voiceGuidanceEnabled && !nav.isVoiceMuted) }
        val now = System.currentTimeMillis()
        if (isOffRoute && !nav.isRecalculating && now - lastRecalcTimeMillis > 12_000L) { lastRecalcTimeMillis = now; recalculateActiveRoute(loc.point) }
    }

    private fun recalculateActiveRoute(currentPoint: GeoPoint) {
        val nav = _activeNav.value ?: return
        _activeNav.value = nav.copy(isRecalculating = true)
        voiceNavigator.announceRecalculating(settings.value.voiceGuidanceEnabled && !nav.isVoiceMuted)
        viewModelScope.launch {
            routingRepository.calculateRoutes(currentPoint, nav.destination, nav.route.mode, settings.value)
                .onSuccess { routes ->
                    val fresh = routes.firstOrNull() ?: return@onSuccess
                    voiceNavigator.resetTracking()
                    _uiState.update { it.copy(routesState = UiResource.Success(routes), selectedRouteIndex = 0) }
                    _activeNav.value = _activeNav.value?.copy(route = fresh, currentStepIndex = 0, distanceRemainingMeters = fresh.distanceMeters, durationRemainingSeconds = fresh.durationSeconds, isOffRoute = false, isRecalculating = false)
                }
                .onFailure { _activeNav.value = _activeNav.value?.copy(isRecalculating = false) }
        }
    }
}
