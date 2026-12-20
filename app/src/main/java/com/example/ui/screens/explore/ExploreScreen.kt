package com.example.ui.screens.explore

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Atm
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.Museum
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.localization.LocalAppStrings
import com.example.core.model.ExploreCategory
import com.example.core.model.GeoPoint
import com.example.core.model.LocationState
import com.example.core.model.Place
import com.example.core.model.UiResource
import com.example.core.routing.GeoMath
import com.example.ui.components.EmptyStatePanel

@Composable
fun ExploreScreen(
    viewModel: ExploreViewModel, fallbackCenter: GeoPoint?,
    onLocationPermissionGranted: () -> Unit, onPlaceClick: (Place) -> Unit,
    onNavigateClick: (Place) -> Unit, modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val locationState by viewModel.locationState.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true || grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
            onLocationPermissionGranted(); viewModel.loadNearby(fallbackCenter = fallbackCenter)
        }
    }

    LaunchedEffect(locationState) {
        if (locationState is LocationState.Active && uiState.placesState is UiResource.Idle) viewModel.loadNearby(fallbackCenter = fallbackCenter)
    }

    val hasCenter = locationState is LocationState.Active || fallbackCenter != null

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).statusBarsPadding()) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Text(strings.exploreTitle, style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(4.dp))
                Text(strings.exploreSubtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ExploreCategory.entries) { cat ->
                    FilterChip(
                        selected = cat == uiState.selectedCategory,
                        onClick = { viewModel.selectCategory(cat, fallbackCenter) },
                        label = { Text(strings.categoryLabel(cat), maxLines = 1) },
                        leadingIcon = { Icon(categoryIcon(cat), null, modifier = Modifier.size(18.dp)) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary, selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary),
                        modifier = Modifier.height(48.dp).testTag("explore_cat_${cat.key}")
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            when {
                !hasCenter -> EmptyStatePanel(Icons.Rounded.MyLocation, strings.locationPermissionTitle, strings.exploreNeedsGps, actionLabel = strings.grantPermission, actionTestTag = "explore_grant_location") {
                    permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
                uiState.placesState is UiResource.Idle -> {
                    LaunchedEffect(uiState.selectedCategory, hasCenter) { viewModel.loadNearby(uiState.selectedCategory, fallbackCenter) }
                    Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                uiState.placesState is UiResource.Loading -> Box(modifier = Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                uiState.placesState is UiResource.Error -> EmptyStatePanel(Icons.Rounded.Explore, strings.exploreError, (uiState.placesState as UiResource.Error).message, actionLabel = strings.retry) { viewModel.loadNearby(fallbackCenter = fallbackCenter) }
                uiState.placesState is UiResource.Success -> {
                    val places = (uiState.placesState as UiResource.Success<List<Place>>).data
                    if (places.isEmpty()) EmptyStatePanel(categoryIcon(uiState.selectedCategory), strings.exploreEmpty, strings.exploreSubtitle, actionLabel = strings.retry) { viewModel.loadNearby(fallbackCenter = fallbackCenter) }
                    else LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(places, key = { it.id }) { place ->
                            Surface(onClick = { onPlaceClick(place) }, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                                        Icon(categoryIcon(uiState.selectedCategory), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(place.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(place.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        place.distanceMeters?.let { Text(GeoMath.formatDistance(it, settings.distanceUnit), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary) }
                                    }
                                    IconButton(onClick = { viewModel.saveFavorite(place) }) { Icon(Icons.Rounded.BookmarkBorder, strings.savePlace) }
                                    IconButton(onClick = { onNavigateClick(place) }) { Icon(Icons.Rounded.Directions, strings.navigateHere, tint = MaterialTheme.colorScheme.primary) }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}

private fun categoryIcon(category: ExploreCategory): ImageVector = when (category) {
    ExploreCategory.RESTAURANTS -> Icons.Rounded.Restaurant; ExploreCategory.CAFES -> Icons.Rounded.Coffee
    ExploreCategory.HOTELS -> Icons.Rounded.Hotel; ExploreCategory.HOSPITALS -> Icons.Rounded.LocalHospital
    ExploreCategory.GAS_STATIONS -> Icons.Rounded.LocalGasStation; ExploreCategory.SHOPPING -> Icons.Rounded.ShoppingBag
    ExploreCategory.ATTRACTIONS -> Icons.Rounded.Museum; ExploreCategory.PARKING -> Icons.Rounded.LocalParking
    ExploreCategory.ATMS -> Icons.Rounded.Atm
}
