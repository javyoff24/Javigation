package com.example.ui.screens.map

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppStrings
import com.example.core.model.DistanceUnit
import com.example.core.model.Place
import com.example.core.model.RouteOption
import com.example.core.model.TransportMode
import com.example.core.model.UiResource
import com.example.core.routing.GeoMath
import com.example.ui.components.StatusDotBadge

@Composable
fun RoutePlannerSheet(
    origin: Place?, destination: Place, transportMode: TransportMode,
    routesState: UiResource<List<RouteOption>>, selectedRouteIndex: Int, distanceUnit: DistanceUnit,
    onOriginClick: () -> Unit, onDestinationClick: () -> Unit, onSwap: () -> Unit,
    onModeSelected: (TransportMode) -> Unit, onRouteSelected: (Int) -> Unit,
    onRetry: () -> Unit, onStartNavigation: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    Surface(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 10.dp) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(strings.directions, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_route_planner")) { Icon(Icons.Rounded.Close, strings.cancel) }
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Surface(onClick = onOriginClick, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().testTag("route_origin_field")) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.MyLocation, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(origin?.name ?: strings.yourLocation, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Surface(onClick = onDestinationClick, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().testTag("route_dest_field")) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Place, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(destination.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                IconButton(onClick = onSwap, modifier = Modifier.testTag("swap_route_points")) { Icon(Icons.Rounded.SwapVert, strings.swapPoints, tint = MaterialTheme.colorScheme.primary) }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModeChip(transportMode == TransportMode.DRIVING, strings.driving, Icons.Rounded.DirectionsCar, "mode_driving_chip", Modifier.weight(1f)) { onModeSelected(TransportMode.DRIVING) }
                ModeChip(transportMode == TransportMode.WALKING, strings.walking, Icons.AutoMirrored.Rounded.DirectionsWalk, "mode_walking_chip", Modifier.weight(1f)) { onModeSelected(TransportMode.WALKING) }
                ModeChip(transportMode == TransportMode.CYCLING, strings.cycling, Icons.AutoMirrored.Rounded.DirectionsBike, "mode_cycling_chip", Modifier.weight(1f)) { onModeSelected(TransportMode.CYCLING) }
            }
            Spacer(Modifier.height(12.dp))
            when (routesState) {
                UiResource.Loading -> Row(modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp); Spacer(Modifier.width(12.dp))
                    Text(strings.calculatingRoute, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                is UiResource.Error -> Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.error.copy(alpha = 0.1f)).padding(12.dp)) {
                    Text(strings.routeError, style = MaterialTheme.typography.bodySmall)
                    Text(routesState.message, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                    TextButton(onClick = onRetry) { Text(strings.retry) }
                }
                is UiResource.Success -> {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
                        itemsIndexed(routesState.data) { index, route ->
                            val isSelected = index == selectedRouteIndex
                            Column(
                                modifier = Modifier.width(185.dp).clip(RoundedCornerShape(16.dp))
                                    .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant)
                                    .border(if (isSelected) 2.dp else 1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                    .clickable { onRouteSelected(index) }.padding(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(GeoMath.formatDuration(route.durationSeconds), style = MaterialTheme.typography.titleLarge)
                                    Spacer(Modifier.weight(1f))
                                    Text(route.providerName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                }
                                Text(GeoMath.formatDistance(route.distanceMeters, distanceUnit), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text(route.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (route.isOfflineCached) { Spacer(Modifier.height(4.dp)); StatusDotBadge(strings.offlineCachedRouteBadge, MaterialTheme.colorScheme.secondary) }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onStartNavigation, shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary), modifier = Modifier.fillMaxWidth().height(52.dp).testTag("start_navigation_button")) {
                        Icon(Icons.Rounded.Navigation, null, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
                        Text(strings.startNavigation, style = MaterialTheme.typography.titleMedium)
                    }
                }
                UiResource.Idle -> Unit
            }
        }
    }
}

@Composable
private fun ModeChip(selected: Boolean, label: String, icon: ImageVector, testTag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FilterChip(
        selected = selected, onClick = onClick,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium) },
        leadingIcon = { Icon(icon, null, modifier = Modifier.size(18.dp)) },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer, selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer, selectedLeadingIconColor = MaterialTheme.colorScheme.primary),
        modifier = modifier.height(48.dp).testTag(testTag)
    )
}
