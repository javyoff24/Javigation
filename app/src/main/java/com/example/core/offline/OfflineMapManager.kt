package com.example.core.offline

import android.content.Context
import com.example.core.database.OfflineRegionDao
import com.example.core.database.OfflineRegionEntity
import com.example.core.model.OfflineDownloadStatus
import com.example.core.model.OfflineRegionItem
import com.example.core.model.RegionPreset
import com.example.core.routing.GeoMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition
import java.nio.charset.StandardCharsets

class OfflineMapManager(
    private val context: Context,
    private val offlineRegionDao: OfflineRegionDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeHandles = mutableMapOf<Long, OfflineRegion>()

    val regionsFlow: Flow<List<OfflineRegionItem>> = offlineRegionDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val curatedPresets: List<RegionPreset> = listOf(
        RegionPreset("Tashkent", "Uzbekistan", 41.40, 41.20, 69.39, 69.12, 9.0, 14.0),
        RegionPreset("Samarkand", "Uzbekistan", 39.73, 39.59, 67.06, 66.88, 9.0, 14.0),
        RegionPreset("Bukhara", "Uzbekistan", 39.82, 39.72, 64.50, 64.36, 9.0, 14.0),
        RegionPreset("London Central", "United Kingdom", 51.56, 51.45, -0.02, -0.22, 9.0, 14.0),
        RegionPreset("Berlin", "Germany", 52.59, 52.45, 13.52, 13.28, 9.0, 14.0),
        RegionPreset("New York (Manhattan)", "United States", 40.82, 40.69, -73.92, -74.03, 10.0, 14.0),
        RegionPreset("Tokyo Central", "Japan", 35.75, 35.62, 139.82, 139.67, 10.0, 14.0),
        RegionPreset("Dubai", "UAE", 25.29, 25.12, 55.41, 55.16, 9.0, 14.0),
        RegionPreset("Istanbul", "Turkey", 41.10, 40.96, 29.10, 28.88, 9.0, 14.0),
        RegionPreset("Moscow Central", "Russia", 55.83, 55.68, 37.74, 37.49, 9.0, 14.0)
    )

    fun startRegionDownload(
        name: String, country: String, styleUrl: String,
        north: Double, south: Double, east: Double, west: Double,
        minZoom: Double = 9.0, maxZoom: Double = 14.0,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        val manager = runCatching { OfflineManager.getInstance(context) }.getOrElse { onResult(Result.failure(it)); return }
        val bounds = LatLngBounds.Builder()
            .include(LatLng(north.coerceIn(-85.0, 85.0), east.coerceIn(-180.0, 180.0)))
            .include(LatLng(south.coerceIn(-85.0, 85.0), west.coerceIn(-180.0, 180.0)))
            .build()
        val pixelRatio = context.resources.displayMetrics.density.coerceIn(1f, 2f)
        val definition = OfflineTilePyramidRegionDefinition(styleUrl, bounds, minZoom, maxZoom, pixelRatio)
        val estimatedBytes = GeoMath.estimateBytesForZoomBounds(north, south, east, west, minZoom, maxZoom)
        val metadata = JSONObject().put("name", name).put("country", country).toString().toByteArray(StandardCharsets.UTF_8)

        scope.launch {
            val dbId = offlineRegionDao.insert(
                OfflineRegionEntity(
                    name = name, country = country, styleUrl = styleUrl,
                    north = north, south = south, east = east, west = west,
                    minZoom = minZoom, maxZoom = maxZoom,
                    status = OfflineDownloadStatus.DOWNLOADING.name,
                    progressPercent = 0, completedResources = 0, requiredResources = 0,
                    sizeBytes = estimatedBytes, updatedAt = System.currentTimeMillis()
                )
            )
            manager.createOfflineRegion(definition, metadata, object : OfflineManager.CreateOfflineRegionCallback {
                override fun onCreate(offlineRegion: OfflineRegion) {
                    activeHandles[dbId] = offlineRegion
                    scope.launch { offlineRegionDao.getById(dbId)?.let { offlineRegionDao.update(it.copy(maplibreRegionId = offlineRegion.id)) } }
                    attachObserverAndStart(dbId, offlineRegion)
                    onResult(Result.success(Unit))
                }
                override fun onError(error: String) {
                    scope.launch { offlineRegionDao.getById(dbId)?.let { offlineRegionDao.update(it.copy(status = OfflineDownloadStatus.ERROR.name)) } }
                    onResult(Result.failure(IllegalStateException(error)))
                }
            })
        }
    }

    private fun attachObserverAndStart(dbId: Long, offlineRegion: OfflineRegion) {
        offlineRegion.setObserver(object : OfflineRegion.OfflineRegionObserver {
            override fun onStatusChanged(status: OfflineRegionStatus) {
                val pct = if (status.requiredResourceCount > 0) ((status.completedResourceCount.toDouble() / status.requiredResourceCount.toDouble()) * 100.0).toInt().coerceIn(0, 100) else 0
                val newStatus = when {
                    status.isComplete -> OfflineDownloadStatus.COMPLETED
                    status.downloadState == OfflineRegion.STATE_ACTIVE -> OfflineDownloadStatus.DOWNLOADING
                    else -> OfflineDownloadStatus.PAUSED
                }
                scope.launch {
                    offlineRegionDao.getById(dbId)?.let {
                        offlineRegionDao.update(it.copy(status = newStatus.name, progressPercent = if (status.isComplete) 100 else pct, completedResources = status.completedResourceCount, requiredResources = status.requiredResourceCount, sizeBytes = status.completedResourceSize.coerceAtLeast(it.sizeBytes), updatedAt = System.currentTimeMillis()))
                    }
                }
            }
            override fun onError(error: OfflineRegionError) {
                scope.launch { offlineRegionDao.getById(dbId)?.let { offlineRegionDao.update(it.copy(status = OfflineDownloadStatus.ERROR.name)) } }
            }
            override fun mapboxTileCountLimitExceeded(limit: Long) {
                scope.launch { offlineRegionDao.getById(dbId)?.let { offlineRegionDao.update(it.copy(status = OfflineDownloadStatus.ERROR.name)) } }
            }
        })
        offlineRegion.setDownloadState(OfflineRegion.STATE_ACTIVE)
    }

    fun pauseRegion(item: OfflineRegionItem) {
        activeHandles[item.id]?.setDownloadState(OfflineRegion.STATE_INACTIVE)
            ?: item.maplibreRegionId?.let { lookupRegion(it) { r -> r.setDownloadState(OfflineRegion.STATE_INACTIVE) } }
        scope.launch { offlineRegionDao.getById(item.id)?.let { offlineRegionDao.update(it.copy(status = OfflineDownloadStatus.PAUSED.name)) } }
    }

    fun resumeRegion(item: OfflineRegionItem) {
        activeHandles[item.id]?.let { attachObserverAndStart(item.id, it) }
            ?: item.maplibreRegionId?.let { lookupRegion(it) { r -> activeHandles[item.id] = r; attachObserverAndStart(item.id, r) } }
    }

    fun deleteRegion(item: OfflineRegionItem, onComplete: () -> Unit = {}) {
        val removeFromDb = { scope.launch { offlineRegionDao.deleteById(item.id); onComplete() } }
        val handle = activeHandles.remove(item.id)
        if (handle != null) {
            handle.setDownloadState(OfflineRegion.STATE_INACTIVE)
            handle.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                override fun onDelete() { removeFromDb() }
                override fun onError(error: String) { removeFromDb() }
            })
        } else if (item.maplibreRegionId != null) {
            lookupRegion(item.maplibreRegionId, onMissing = { removeFromDb() }) { region ->
                region.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                    override fun onDelete() { removeFromDb() }
                    override fun onError(error: String) { removeFromDb() }
                })
            }
        } else {
            removeFromDb()
        }
    }

    fun clearAmbientCache(onDone: (Boolean) -> Unit = {}) {
        runCatching {
            OfflineManager.getInstance(context).clearAmbientCache(object : OfflineManager.FileSourceCallback {
                override fun onSuccess() = onDone(true)
                override fun onError(message: String) = onDone(false)
            })
        }.onFailure { onDone(false) }
    }

    private fun lookupRegion(maplibreId: Long, onMissing: () -> Unit = {}, onFound: (OfflineRegion) -> Unit) {
        runCatching {
            OfflineManager.getInstance(context).listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
                override fun onList(offlineRegions: Array<OfflineRegion>?) {
                    val found = offlineRegions?.firstOrNull { it.id == maplibreId }
                    if (found != null) onFound(found) else onMissing()
                }
                override fun onError(error: String) = onMissing()
            })
        }.onFailure { onMissing() }
    }

    private fun OfflineRegionEntity.toDomain(): OfflineRegionItem = OfflineRegionItem(
        id, maplibreRegionId, name, country, styleUrl, north, south, east, west, minZoom, maxZoom,
        runCatching { OfflineDownloadStatus.valueOf(status) }.getOrDefault(OfflineDownloadStatus.NOT_DOWNLOADED),
        progressPercent, completedResources, requiredResources, sizeBytes, updatedAt
    )
}
