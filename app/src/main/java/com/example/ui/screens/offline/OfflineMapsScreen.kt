package com.example.ui.screens.offline

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AltRoute
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.localization.LocalAppStrings
import com.example.core.map.MapCameraBounds
import com.example.core.model.OfflineDownloadStatus
import com.example.core.model.OfflineRegionItem
import com.example.core.routing.GeoMath
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusDotBadge

@Composable
fun OfflineMapsScreen(viewModel: OfflineMapsViewModel, currentMapBounds: MapCameraBounds?, onOpenCachedRoute: (Long) -> Unit, modifier: Modifier = Modifier) {
    val strings = LocalAppStrings.current
    val regions by viewModel.regions.collectAsStateWithLifecycle()
    val cachedRoutes by viewModel.cachedRoutes.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val totalBytes = regions.sumOf { it.sizeBytes }

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
        LazyColumn(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).statusBarsPadding(), contentPadding = PaddingValues(bottom = 28.dp)) {
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                    Text(strings.offlineTitle, style = MaterialTheme.typography.headlineLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(strings.offlineSubtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(148.dp).clip(RoundedCornerShape(22.dp))) {
                    Image(painterResource(id = R.drawable.img_javigation_offline_banner_1797749346040), strings.offlineBannerTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC0B1220)))))
                    Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                        Text(strings.offlineBannerTitle, style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text(strings.offlineBannerBody, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f), maxLines = 2)
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Storage, null, tint = MaterialTheme.colorScheme.secondary); Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.storageUsed, style = MaterialTheme.typography.labelLarge)
                                Text(GeoMath.formatFileSize(totalBytes), style = MaterialTheme.typography.headlineMedium)
                            }
                            OutlinedButton(onClick = viewModel::clearCache, modifier = Modifier.height(48.dp).testTag("clear_offline_cache_button")) { Text(strings.clearCache) }
                        }
                        if (currentMapBounds != null) {
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { viewModel.downloadCurrentViewport(currentMapBounds) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp).testTag("download_current_view_button")) {
                                Icon(Icons.Rounded.Download, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(strings.downloadCurrentView)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            statusMsg?.let { msg ->
                item {
                    LaunchedEffect(msg) { kotlinx.coroutines.delay(3000L); viewModel.consumeMessage() }
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(12.dp))
                    }
                }
            }
            item { SectionHeader(strings.downloadedRegions) }
            if (regions.isEmpty()) item {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Text(strings.noOfflineRegions, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
                }
            } else items(regions, key = { "dl_${it.id}" }) { r ->
                DownloadedRegionCard(r, { viewModel.pauseRegion(r) }, { viewModel.resumeRegion(r) }, { viewModel.deleteRegion(r) })
            }
            item { Spacer(Modifier.height(14.dp)); SectionHeader(strings.availableRegions) }
            items(viewModel.presets, key = { it.name }) { preset ->
                val estBytes = GeoMath.estimateBytesForZoomBounds(preset.north, preset.south, preset.east, preset.west, preset.minZoom, preset.maxZoom)
                val already = regions.any { it.name == preset.name }
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Map, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp)); Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(preset.name, style = MaterialTheme.typography.titleMedium)
                            Text("${preset.country} · ~${GeoMath.formatFileSize(estBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (already) Icon(Icons.Rounded.CheckCircle, strings.downloaded, tint = MaterialTheme.colorScheme.secondary)
                        else IconButton(onClick = { viewModel.downloadPreset(preset) }, modifier = Modifier.testTag("download_region_${preset.name.lowercase().replace(" ", "_")}")) {
                            Icon(Icons.Rounded.Download, strings.download, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            if (cachedRoutes.isNotEmpty()) {
                item { Spacer(Modifier.height(16.dp)); SectionHeader(strings.cachedRoutesTitle) }
                items(cachedRoutes, key = { "rt_${it.id}" }) { route ->
                    Surface(onClick = { onOpenCachedRoute(route.id) }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AltRoute, null, tint = MaterialTheme.colorScheme.secondary); Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(route.destName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${GeoMath.formatDistance(route.distanceMeters, settings.distanceUnit)} · ${GeoMath.formatDuration(route.durationSeconds)} · ${route.providerName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { viewModel.deleteCachedRoute(route.id) }) { Icon(Icons.Rounded.DeleteOutline, strings.delete, tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadedRegionCard(region: OfflineRegionItem, onPause: () -> Unit, onResume: () -> Unit, onDelete: () -> Unit) {
    val strings = LocalAppStrings.current
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CloudDone, null, tint = if (region.status == OfflineDownloadStatus.COMPLETED) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(region.name, style = MaterialTheme.typography.titleMedium)
                    Text("${region.country} · ${GeoMath.formatFileSize(region.sizeBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (region.status == OfflineDownloadStatus.DOWNLOADING) IconButton(onClick = onPause) { Icon(Icons.Rounded.Pause, strings.pause) }
                else if (region.status == OfflineDownloadStatus.PAUSED) IconButton(onClick = onResume) { Icon(Icons.Rounded.PlayArrow, strings.resume) }
                IconButton(onClick = onDelete) { Icon(Icons.Rounded.DeleteOutline, strings.deleteRegion, tint = MaterialTheme.colorScheme.error) }
            }
            Spacer(Modifier.height(8.dp))
            if (region.status == OfflineDownloadStatus.DOWNLOADING || region.status == OfflineDownloadStatus.PAUSED) {
                LinearProgressIndicator(progress = { (region.progressPercent / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)))
                Spacer(Modifier.height(4.dp))
                Text("${region.progressPercent}% (${region.completedResources}/${region.requiredResources})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                StatusDotBadge(if (region.status == OfflineDownloadStatus.COMPLETED) strings.downloaded else region.status.name, if (region.status == OfflineDownloadStatus.COMPLETED) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error)
            }
        }
    }
}
