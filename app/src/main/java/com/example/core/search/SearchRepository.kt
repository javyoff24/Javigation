package com.example.core.search

import com.example.core.database.RecentSearchDao
import com.example.core.database.RecentSearchEntity
import com.example.core.database.SavedPlaceDao
import com.example.core.model.AppLanguage
import com.example.core.model.GeoPoint
import com.example.core.model.Place
import com.example.core.model.RecentSearch
import com.example.core.network.NominatimApi
import com.example.core.network.PhotonApi
import com.example.core.routing.GeoMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class SearchRepository(
    private val photonApi: PhotonApi,
    private val nominatimApi: NominatimApi,
    private val recentSearchDao: RecentSearchDao,
    private val savedPlaceDao: SavedPlaceDao
) {
    val recentSearches: Flow<List<RecentSearch>> = recentSearchDao.observeRecent().map { list ->
        list.map {
            RecentSearch(it.id, it.query, it.placeName, it.subtitle, it.latitude, it.longitude, it.timestamp)
        }
    }

    suspend fun searchPlaces(query: String, biasLocation: GeoPoint?, language: AppLanguage, limit: Int = 12): Result<List<Place>> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext Result.success(emptyList())
            val langParam = if (language == AppLanguage.RUSSIAN) "ru" else "en"
            val photonResult = runCatching {
                val raw = photonApi.search(trimmed, biasLocation?.latitude, biasLocation?.longitude, limit, langParam).string()
                parsePhotonFeatures(raw, biasLocation)
            }
            if (photonResult.isSuccess && !photonResult.getOrNull().isNullOrEmpty()) return@withContext photonResult
            runCatching {
                val raw = nominatimApi.search(trimmed, limit = limit.coerceAtMost(8), acceptLanguage = language.code).string()
                parseNominatimArray(raw, biasLocation)
            }.onSuccess { return@withContext Result.success(it) }
                .onFailure { err ->
                    val offlineMatches = searchLocalOfflinePlaces(trimmed, biasLocation)
                    if (offlineMatches.isNotEmpty()) return@withContext Result.success(offlineMatches)
                    return@withContext Result.failure(photonResult.exceptionOrNull() ?: err)
                }
            Result.success(emptyList())
        }

    private suspend fun searchLocalOfflinePlaces(query: String, biasLocation: GeoPoint?): List<Place> {
        val needle = query.lowercase()
        val savedMatches = savedPlaceDao.observeAll().first()
            .filter { it.title.lowercase().contains(needle) || it.address.lowercase().contains(needle) || it.note.lowercase().contains(needle) }
            .map {
                val pt = GeoPoint(it.latitude, it.longitude)
                Place("offline_saved_${it.id}", it.title, it.address.ifBlank { it.note }, it.address, pt, "offline_saved", biasLocation?.let { b -> GeoMath.haversineMeters(b, pt) })
            }
        val recentMatches = recentSearchDao.observeRecent().first()
            .filter { it.placeName.lowercase().contains(needle) || it.query.lowercase().contains(needle) || it.subtitle.lowercase().contains(needle) }
            .map {
                val pt = GeoPoint(it.latitude, it.longitude)
                Place("offline_rec_${it.id}", it.placeName, it.subtitle, it.subtitle, pt, "offline_recent", biasLocation?.let { b -> GeoMath.haversineMeters(b, pt) })
            }
        return (savedMatches + recentMatches).distinctBy { "${it.name}_${it.location.latitude}_${it.location.longitude}" }.take(12)
    }

    suspend fun reverseGeocode(point: GeoPoint, language: AppLanguage): Place? = withContext(Dispatchers.IO) {
        runCatching {
            val langParam = if (language == AppLanguage.RUSSIAN) "ru" else "en"
            parsePhotonFeatures(photonApi.reverse(point.latitude, point.longitude, langParam).string(), point).firstOrNull()
        }.getOrNull() ?: runCatching {
            val obj = JSONObject(nominatimApi.reverse(point.latitude, point.longitude, acceptLanguage = language.code).string())
            val display = obj.optString("display_name")
            val name = obj.optString("name").ifBlank { display.substringBefore(",") }
            Place("nom_${obj.optLong("place_id")}", name.ifBlank { "${String.format("%.4f", point.latitude)}, ${String.format("%.4f", point.longitude)}" }, display.substringAfter(",").trim(), display, point)
        }.getOrNull()
    }

    suspend fun saveRecentSearch(query: String, place: Place) {
        recentSearchDao.insert(RecentSearchEntity(query = query.ifBlank { place.name }, placeName = place.name, subtitle = place.subtitle.ifBlank { place.address }, latitude = place.location.latitude, longitude = place.location.longitude))
    }

    suspend fun clearRecentSearches() = recentSearchDao.clearAll()

    private fun parsePhotonFeatures(rawJson: String, referencePoint: GeoPoint?): List<Place> {
        val features = JSONObject(rawJson).optJSONArray("features") ?: return emptyList()
        val places = mutableListOf<Place>()
        for (i in 0 until features.length()) {
            val feat = features.optJSONObject(i) ?: continue
            val coords = feat.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
            if (coords.length() < 2) continue
            val lon = coords.optDouble(0); val lat = coords.optDouble(1)
            val props = feat.optJSONObject("properties") ?: JSONObject()
            val streetLine = listOfNotNull(props.optString("street").takeIf { it.isNotBlank() }, props.optString("housenumber").takeIf { it.isNotBlank() }).joinToString(" ")
            val name = props.optString("name").ifBlank { streetLine }.ifBlank { props.optString("city").ifBlank { props.optString("country") } }
            if (name.isBlank()) continue
            val subtitle = listOfNotNull(
                streetLine.takeIf { it.isNotBlank() && it != name },
                props.optString("district").takeIf { it.isNotBlank() && it != name },
                props.optString("city").takeIf { it.isNotBlank() && it != name },
                props.optString("country").takeIf { it.isNotBlank() && it != name }
            ).joinToString(", ")
            val point = GeoPoint(lat, lon)
            places.add(Place("ph_${props.optString("osm_id", "$lat,$lon")}_$i", name, subtitle, listOf(name, subtitle).filter { it.isNotBlank() }.joinToString(", "), point, props.optString("osm_value"), referencePoint?.let { GeoMath.haversineMeters(it, point) }))
        }
        return places
    }

    private fun parseNominatimArray(rawJson: String, referencePoint: GeoPoint?): List<Place> {
        val arr = JSONArray(rawJson)
        val places = mutableListOf<Place>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val lat = obj.optString("lat").toDoubleOrNull() ?: continue
            val lon = obj.optString("lon").toDoubleOrNull() ?: continue
            val display = obj.optString("display_name")
            val name = obj.optString("name").ifBlank { display.substringBefore(",").trim() }
            if (name.isBlank()) continue
            val point = GeoPoint(lat, lon)
            places.add(Place("nom_${obj.optLong("place_id")}_$i", name, display.substringAfter(",").trim(), display, point, obj.optString("type"), referencePoint?.let { GeoMath.haversineMeters(it, point) }))
        }
        return places
    }
}
