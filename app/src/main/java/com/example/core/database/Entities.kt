package com.example.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "saved_places")
data class SavedPlaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val category: String,
    val collectionId: Long? = null,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "place_collections")
data class PlaceCollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String = "bookmark",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "recent_searches",
    indices = [Index(value = ["placeName", "latitude", "longitude"], unique = true)]
)
data class RecentSearchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val query: String,
    val placeName: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "offline_regions")
data class OfflineRegionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val maplibreRegionId: Long? = null,
    val name: String,
    val country: String,
    val styleUrl: String,
    val north: Double,
    val south: Double,
    val east: Double,
    val west: Double,
    val minZoom: Double,
    val maxZoom: Double,
    val status: String,
    val progressPercent: Int,
    val completedResources: Long,
    val requiredResources: Long,
    val sizeBytes: Long,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_routes")
data class CachedRouteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val originLat: Double,
    val originLon: Double,
    val destLat: Double,
    val destLon: Double,
    val destName: String,
    val mode: String,
    val summary: String,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val geometryJson: String,
    val stepsJson: String,
    val providerName: String,
    val savedAt: Long = System.currentTimeMillis()
)
