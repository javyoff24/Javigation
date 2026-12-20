package com.example.ui.screens.map

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.localization.LocalAppStrings
import com.example.core.map.JavigationMapView
import com.example.core.model.LocationState
import com.example.core.model.MapStyleOption
import com.example.core.model.Place
import com.example.core.model.SavedPlaceCategory
import com.example.core.model.UiResource
import com.example.ui.components.JavigationLogoMark
import com.example.ui.components.PermissionBannerCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(viewModel: MapViewModel, modifier: Modifier = Modifier) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val locationState by viewModel.locationState.collectAsStateWithLifecycle()
    val activeNav by viewModel.activeNav.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()

    val hasPermission = locationState !is LocationState.PermissionRequired && locationState !is LocationState.PermissionPermanentlyDenied

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true || grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onPermissionStateChanged(granted, permanentlyDenied = !granted)
    }

    LaunchedEffect(Unit) {
        val granted = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        viewModel.onPermissionStateChanged(granted)
    }

    BackHandler(enabled = activeNav != null || uiState.isRoutePlannerOpen || uiState.selectedPlace != null) {
        when {
            uiState.isRoutePlannerOpen -> viewModel.closeRoutePlanner()
            uiState.selectedPlace != null && activeNav == null -> viewModel.dismissSelectedPlace()
        }
    }

    val routesList = (uiState.routesState as? UiResource.Success)?.data ?: emptyList()

    Box(modifier = modifier.fillMaxSize()) {
        JavigationMapView(
            modifier = Modifier.fillMaxSize(),
            mapStyle = settings.mapStyle, is3DMode = settings.is3DMode, roadLayerHighlight = settings.trafficLayerEnabled,
            locationState = locationState, hasLocationPermission = hasPermission, followLocation = uiState.followLocation,
            isNavigating = activeNav != null, routes = if (activeNav != null) listOf(activeNav!!.route) else routesList,
            selectedRouteIndex = if (activeNav != null) 0 else uiState.selectedRouteIndex,
            selectedPlace = activeNav?.destination ?: uiState.selectedPlace,
            cameraCommand = uiState.cameraCommand, onCameraCommandConsumed = viewModel::consumeCameraCommand,
            onUserPanMap = viewModel::onUserPanMap, onMapLongPress = viewModel::onMapLongPress, onBoundsChanged = viewModel::onBoundsChanged
        )

        if (activeNav != null) {
            NavigationTopBanner(activeNav!!, settings.distanceUnit, viewModel::toggleNavVoiceMute, Modifier.align(Alignment.TopCenter))
        } else {
            Column(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp)) {
                Surface(onClick = { viewModel.openSearch(SearchTargetField.DESTINATION) }, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f), tonalElevation = 8.dp, modifier = Modifier.fillMaxWidth().height(54.dp).testTag("map_search_bar")) {
                    Row(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        JavigationLogoMark(size = 32.dp); Spacer(Modifier.width(12.dp))
                        Text(uiState.selectedPlace?.name ?: strings.searchPlaceholder, style = MaterialTheme.typography.bodyLarge, color = if (uiState.selectedPlace != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.Search, strings.searchPlaceholder, tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.height(8.dp))
                when (locationState) {
                    LocationState.PermissionRequired -> PermissionBannerCard(strings.locationPermissionTitle, strings.locationPermissionBody, strings.grantPermission, {
                        permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    })
                    LocationState.PermissionPermanentlyDenied -> PermissionBannerCard(strings.locationPermissionTitle, strings.locationPermissionDeniedBody, strings.openSettings, {
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                    })
                    LocationState.Disabled -> PermissionBannerCard(strings.gpsDisabledTitle, strings.gpsDisabledBody, strings.openSettings, {
                        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    })
                    LocationState.WaitingForFix -> Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)) {
                        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LocationOff, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
                            Text(strings.waitingForGps, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    is LocationState.Active -> Unit
                }
            }
        }

        if (activeNav == null && !uiState.isRoutePlannerOpen) {
            Column(modifier = Modifier.align(Alignment.CenterEnd).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                MapControlButton({ viewModel.setStyleSheetOpen(true) }, "map_style_button") { Icon(Icons.Rounded.Layers, strings.mapStyles, modifier = Modifier.size(22.dp)) }
                MapControlButton(viewModel::toggle3DMode, "map_3d_toggle") {
                    Text(if (settings.is3DMode) strings.mode3D else strings.mode2D, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = if (settings.is3DMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface)
                }
                MapControlButton(viewModel::zoomIn, "map_zoom_in") { Icon(Icons.Rounded.Add, "Zoom in", modifier = Modifier.size(22.dp)) }
                MapControlButton(viewModel::zoomOut, "map_zoom_out") { Icon(Icons.Rounded.Remove, "Zoom out", modifier = Modifier.size(22.dp)) }
                MapControlButton(
                    onClick = { if (hasPermission) viewModel.onCenterOnGps() else permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) },
                    testTag = "map_gps_button",
                    containerColor = if (uiState.followLocation && hasPermission) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
                ) {
                    Icon(Icons.Rounded.MyLocation, strings.followLocation, tint = if (uiState.followLocation && hasPermission) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                }
            }
        }

        Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            AnimatedVisibility(visible = activeNav != null, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                activeNav?.let { NavigationBottomTelemetry(it, settings.distanceUnit, viewModel::onCenterOnGps, viewModel::stopNavigation) }
            }
            AnimatedVisibility(visible = activeNav == null && uiState.isRoutePlannerOpen && uiState.selectedPlace != null, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                uiState.selectedPlace?.let { dest ->
                    RoutePlannerSheet(uiState.customOrigin, dest, uiState.transportMode, uiState.routesState, uiState.selectedRouteIndex, settings.distanceUnit,
                        { viewModel.openSearch(SearchTargetField.ORIGIN) }, { viewModel.openSearch(SearchTargetField.DESTINATION) }, viewModel::swapOriginAndDestination,
                        viewModel::setTransportMode, viewModel::selectRouteAlternative, viewModel::calculateCurrentRoute, viewModel::startNavigation, viewModel::closeRoutePlanner)
                }
            }
            AnimatedVisibility(visible = activeNav == null && !uiState.isRoutePlannerOpen && uiState.selectedPlace != null, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                uiState.selectedPlace?.let { place ->
                    SelectedPlaceCard(place, { viewModel.openRoutePlanner(place) }, { viewModel.saveSelectedPlace(SavedPlaceCategory.FAVORITE) }, { viewModel.saveSelectedPlace(SavedPlaceCategory.HOME) }, { viewModel.saveSelectedPlace(SavedPlaceCategory.WORK) }, viewModel::dismissSelectedPlace)
                }
            }
        }

        uiState.snackbarMessage?.let { msg ->
            LaunchedEffect(msg) { kotlinx.coroutines.delay(2200L); viewModel.consumeSnackbar() }
            Surface(modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 168.dp), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondaryContainer, tonalElevation = 8.dp) {
                Text(msg, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
            }
        }

        if (uiState.isSearchSheetOpen) {
            SearchOverlaySheet(uiState.searchQuery, uiState.searchTargetField, uiState.searchResults, recentSearches, settings.distanceUnit, viewModel::onSearchQueryChanged, viewModel::onPlaceSelectedFromSearch, viewModel::onRecentSearchClicked, viewModel::clearRecentSearches, viewModel::closeSearch)
        }

        if (uiState.isStyleSheetOpen) {
            ModalBottomSheet(onDismissRequest = { viewModel.setStyleSheetOpen(false) }, containerColor = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Text(strings.mapStyles, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(14.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(MapStyleOption.entries) { option ->
                            val selected = settings.mapStyle == option
                            Surface(onClick = { viewModel.selectMapStyle(option) }, shape = RoundedCornerShape(16.dp), color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.width(104.dp)) {
                                Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Rounded.Explore, null, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(6.dp))
                                    Text(strings.styleLabel(option), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Traffic, null, tint = MaterialTheme.colorScheme.secondary); Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.trafficOverlay, style = MaterialTheme.typography.titleMedium)
                            Text(strings.trafficUnavailableNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = settings.trafficLayerEnabled, onCheckedChange = { viewModel.toggleRoadOverlay() })
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun MapControlButton(onClick: () -> Unit, testTag: String, containerColor: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f), content: @Composable () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = containerColor, tonalElevation = 6.dp, modifier = Modifier.size(48.dp).testTag(testTag)) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun SelectedPlaceCard(place: Place, onRouteClick: () -> Unit, onSaveFavorite: () -> Unit, onSetHome: () -> Unit, onSetWork: () -> Unit, onDismiss: () -> Unit) {
    val strings = LocalAppStrings.current
    Surface(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 10.dp) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(place.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (place.subtitle.isNotBlank()) Text(place.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, strings.cancel) }
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onRouteClick, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(48.dp).testTag("selected_place_route_button")) {
                    Icon(Icons.Rounded.Directions, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(strings.directions)
                }
                OutlinedButton(onClick = onSaveFavorite, shape = RoundedCornerShape(14.dp), modifier = Modifier.height(48.dp).testTag("selected_place_save_button")) {
                    Icon(Icons.Rounded.BookmarkBorder, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text(strings.savePlace)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onSetHome).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Home, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(strings.setAsHome, style = MaterialTheme.typography.labelMedium)
                }
                Row(modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onSetWork).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Work, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(strings.setAsWork, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
