package com.example.ui.screens.map

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppStrings
import com.example.core.model.ActiveNavigationState
import com.example.core.model.DistanceUnit
import com.example.core.model.ManeuverType
import com.example.core.routing.GeoMath
import com.example.ui.components.maneuverIconFor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NavigationTopBanner(
    navState: ActiveNavigationState,
    distanceUnit: DistanceUnit,
    isVoiceFallbackToEnglish: Boolean = false,
    onToggleMute: () -> Unit,
    onOpenSteps: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val currentStep = navState.route.steps.getOrNull(navState.currentStepIndex)
    val nextStep = navState.route.steps.getOrNull(navState.currentStepIndex + 1)
    Surface(
        modifier = modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp).testTag("nav_top_banner"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.primary,
        tonalElevation = 10.dp
    ) {
        Column(modifier = Modifier.clickable(onClick = onOpenSteps).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(54.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                    Icon(if (navState.isRecalculating) Icons.Rounded.Sync else maneuverIconFor(currentStep?.maneuverType ?: ManeuverType.STRAIGHT), null, tint = Color.White, modifier = Modifier.size(34.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (navState.isRecalculating) strings.recalculating else GeoMath.formatDistance(navState.distanceToNextStepMeters, distanceUnit), style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    Text(currentStep?.instruction ?: navState.destination.name, style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.94f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onOpenSteps, modifier = Modifier.testTag("nav_steps_button")) {
                    Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, strings.routeStepsTitle, tint = Color.White)
                }
                IconButton(onClick = onToggleMute, modifier = Modifier.testTag("nav_voice_toggle")) {
                    Icon(if (navState.isVoiceMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp, strings.voiceGuidanceLabel, tint = Color.White)
                }
            }
            if (nextStep != null && !navState.isRecalculating) {
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.18f)).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(maneuverIconFor(nextStep.maneuverType), null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(nextStep.instruction, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (isVoiceFallbackToEnglish && !navState.isVoiceMuted) {
                Spacer(Modifier.height(8.dp))
                Text(strings.voicePackFallbackNote, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f), maxLines = 2)
            }
        }
    }
}

@Composable
fun NavigationBottomTelemetry(navState: ActiveNavigationState, distanceUnit: DistanceUnit, onRecenter: () -> Unit, onStopNavigation: () -> Unit, modifier: Modifier = Modifier) {
    val strings = LocalAppStrings.current
    val etaText = remember(navState.estimatedArrivalEpochMillis) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(navState.estimatedArrivalEpochMillis)) }
    val speed = GeoMath.formatSpeed(navState.currentSpeedMps, distanceUnit)
    val speedUnitLabel = if (distanceUnit == DistanceUnit.KILOMETERS) strings.speedUnitKmh else strings.speedUnitMph

    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f), tonalElevation = 6.dp) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$speed", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold))
                    Text(speedUnitLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
            }
            if (!navState.followUserLocation) {
                Surface(onClick = onRecenter, shape = CircleShape, color = MaterialTheme.colorScheme.secondary, tonalElevation = 8.dp, modifier = Modifier.testTag("nav_recenter_button")) {
                    Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.MyLocation, strings.followLocation, tint = MaterialTheme.colorScheme.onSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.followLocation, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondary)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (navState.hasArrived) {
            Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 10.dp) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(46.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Flag, null, tint = MaterialTheme.colorScheme.secondary) }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.arrivedTitle, style = MaterialTheme.typography.titleLarge)
                        Text(navState.destination.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(onClick = onStopNavigation, shape = RoundedCornerShape(14.dp), modifier = Modifier.height(48.dp).testTag("nav_arrived_done_button")) { Text(strings.done) }
                }
            }
        } else {
            Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f), tonalElevation = 10.dp) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(GeoMath.formatDuration(navState.durationRemainingSeconds), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.secondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(GeoMath.formatDistance(navState.distanceRemainingMeters, distanceUnit), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${strings.etaLabel} $etaText", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Button(onClick = onStopNavigation, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error), modifier = Modifier.height(48.dp).testTag("stop_navigation_button")) {
                        Icon(Icons.Rounded.Close, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(strings.stopNavigation)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteStepsSheet(
    navState: ActiveNavigationState,
    distanceUnit: DistanceUnit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text(strings.routeStepsTitle, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            LazyColumn(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                itemsIndexed(navState.route.steps) { index, step ->
                    val isCurrent = index == navState.currentStepIndex
                    val isPast = index < navState.currentStepIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isCurrent) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            maneuverIconFor(step.maneuverType),
                            null,
                            tint = when {
                                isCurrent -> MaterialTheme.colorScheme.primary
                                isPast -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                else -> MaterialTheme.colorScheme.secondary
                            },
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                step.instruction,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal),
                                color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                GeoMath.formatDistance(step.distanceMeters, distanceUnit),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (index < navState.route.steps.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}
