package com.example.core.model

data class GeoPoint(
    val latitude: Double,
    val longitude: Double
)

enum class AppLanguage(val code: String, val displayName: String, val nativeName: String) {
    ENGLISH("en", "English", "English"),
    UZBEK("uz", "Uzbek (Latin)", "O‘zbekcha"),
    RUSSIAN("ru", "Russian", "Русский")
}

enum class AppThemeMode(val key: String) {
    SYSTEM("system"),
    DARK("dark"),
    LIGHT("light")
}

enum class DistanceUnit(val key: String) {
    KILOMETERS("km"),
    MILES("mi")
}

enum class MapStyleOption(
    val key: String,
    val styleUrl: String,
    val isDarkStyle: Boolean
) {
    LIBERTY("liberty", "https://tiles.openfreemap.org/styles/liberty", false),
    BRIGHT("bright", "https://tiles.openfreemap.org/styles/bright", false),
    POSITRON("positron", "https://tiles.openfreemap.org/styles/positron", false),
    FIORD("fiord", "https://tiles.openfreemap.org/styles/fiord", true),
    DARK("dark", "https://tiles.openfreemap.org/styles/dark", true)
}

enum class TransportMode(
    val key: String,
    val osrmProfile: String,
    val osrmBasePath: String,
    val valhallaCosting: String
) {
    DRIVING("driving", "driving", "routed-car", "auto"),
    WALKING("walking", "walking", "routed-foot", "pedestrian"),
    CYCLING("cycling", "cycling", "routed-bike", "bicycle")
}

enum class ExploreCategory(
    val key: String,
    val osmQueryFilter: String,
    val photonTag: String
) {
    RESTAURANTS("restaurants", "node[\"amenity\"=\"restaurant\"]", "amenity:restaurant"),
    CAFES("cafes", "node[\"amenity\"=\"cafe\"]", "amenity:cafe"),
    HOTELS("hotels", "node[\"tourism\"=\"hotel\"]", "tourism:hotel"),
    HOSPITALS("hospitals", "node[\"amenity\"=\"hospital\"]", "amenity:hospital"),
    GAS_STATIONS("gas_stations", "node[\"amenity\"=\"fuel\"]", "amenity:fuel"),
    SHOPPING("shopping", "node[\"shop\"~\"supermarket|mall|convenience\"]", "shop:supermarket"),
    ATTRACTIONS("attractions", "node[\"tourism\"~\"attraction|museum|viewpoint|monument\"]", "tourism:attraction"),
    PARKING("parking", "node[\"amenity\"=\"parking\"]", "amenity:parking"),
    ATMS("atms", "node[\"amenity\"=\"atm\"]", "amenity:atm")
}

enum class SavedPlaceCategory(val key: String) {
    HOME("home"),
    WORK("work"),
    FAVORITE("favorite"),
    CUSTOM("custom")
}

enum class ManeuverType {
    DEPART,
    ARRIVE,
    STRAIGHT,
    SLIGHT_LEFT,
    LEFT,
    SHARP_LEFT,
    SLIGHT_RIGHT,
    RIGHT,
    SHARP_RIGHT,
    UTURN,
    ROUNDABOUT,
    MERGE,
    FORK_LEFT,
    FORK_RIGHT
}

data class Place(
    val id: String,
    val name: String,
    val subtitle: String,
    val address: String,
    val location: GeoPoint,
    val category: String = "",
    val distanceMeters: Double? = null
)

data class RouteStep(
    val instruction: String,
    val streetName: String,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val maneuverType: ManeuverType,
    val location: GeoPoint
)

data class RouteOption(
    val id: String,
    val summary: String,
    val mode: TransportMode,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val geometry: List<GeoPoint>,
    val steps: List<RouteStep>,
    val providerName: String,
    val isOfflineCached: Boolean = false
)

data class SavedPlace(
    val id: Long = 0,
    val title: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val category: SavedPlaceCategory,
    val collectionId: Long? = null,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class PlaceCollection(
    val id: Long = 0,
    val name: String,
    val iconKey: String = "bookmark",
    val createdAt: Long = System.currentTimeMillis()
)

data class RecentSearch(
    val id: Long = 0,
    val query: String,
    val placeName: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long = System.currentTimeMillis()
)

enum class OfflineDownloadStatus {
    NOT_DOWNLOADED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    ERROR
}

data class OfflineRegionItem(
    val id: Long = 0,
    val maplibreRegionId: Long? = null,
    val name: String,
    val country: String,
    val styleUrl: String,
    val north: Double,
    val south: Double,
    val east: Double,
    val west: Double,
    val minZoom: Double = 9.0,
    val maxZoom: Double = 14.5,
    val status: OfflineDownloadStatus = OfflineDownloadStatus.NOT_DOWNLOADED,
    val progressPercent: Int = 0,
    val completedResources: Long = 0,
    val requiredResources: Long = 0,
    val sizeBytes: Long = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

data class RegionPreset(
    val name: String,
    val country: String,
    val north: Double,
    val south: Double,
    val east: Double,
    val west: Double,
    val minZoom: Double = 9.0,
    val maxZoom: Double = 14.0
)

data class AppSettings(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val voiceGuidanceEnabled: Boolean = true,
    val distanceUnit: DistanceUnit = DistanceUnit.KILOMETERS,
    val mapStyle: MapStyleOption = MapStyleOption.DARK,
    val avoidTolls: Boolean = false,
    val avoidHighways: Boolean = false,
    val avoidFerries: Boolean = false,
    val is3DMode: Boolean = true,
    val trafficLayerEnabled: Boolean = false
)

sealed interface LocationState {
    data object PermissionRequired : LocationState
    data object PermissionPermanentlyDenied : LocationState
    data object WaitingForFix : LocationState
    data object Disabled : LocationState
    data class Active(
        val point: GeoPoint,
        val speedMps: Float,
        val bearingDegrees: Float,
        val accuracyMeters: Float,
        val timestampMillis: Long
    ) : LocationState
}

data class ActiveNavigationState(
    val route: RouteOption,
    val destination: Place,
    val origin: Place,
    val currentStepIndex: Int = 0,
    val distanceToNextStepMeters: Double = 0.0,
    val distanceRemainingMeters: Double = 0.0,
    val durationRemainingSeconds: Double = 0.0,
    val estimatedArrivalEpochMillis: Long = 0L,
    val currentSpeedMps: Float = 0f,
    val isOffRoute: Boolean = false,
    val isRecalculating: Boolean = false,
    val hasArrived: Boolean = false,
    val followUserLocation: Boolean = true,
    val isVoiceMuted: Boolean = false
)

sealed interface UiResource<out T> {
    data object Idle : UiResource<Nothing>
    data object Loading : UiResource<Nothing>
    data class Success<T>(val data: T) : UiResource<T>
    data class Error(val message: String, val isOffline: Boolean = false) : UiResource<Nothing>
}
