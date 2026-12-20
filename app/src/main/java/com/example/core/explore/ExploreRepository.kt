package com.example.core.explore

import com.example.core.model.AppLanguage
import com.example.core.model.ExploreCategory
import com.example.core.model.GeoPoint
import com.example.core.model.Place
import com.example.core.network.OverpassApi
import com.example.core.network.PhotonApi
import com.example.core.routing.GeoMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

class ExploreRepository(
    private val overpassApi: OverpassApi,
    private val photonApi: PhotonApi
) {
    suspend fun fetchNearbyPlaces(center: GeoPoint, category: ExploreCategory, language: AppLanguage, radiusMeters: Int = 3500): Result<List<Place>> =
        withContext(Dispatchers.IO) {
            val ql = "[out:json][timeout:12];(${category.osmQueryFilter}(around:$radiusMeters,${center.latitude},${center.longitude});${category.osmQueryFilter.replace("node[", "way[")}(around:$radiusMeters,${center.latitude},${center.longitude}););out center tags 35;"
            val overpassResult = runCatching { parseOverpassResponse(overpassApi.query(ql).string(), center, category) }
            if (overpassResult.isSuccess && !overpassResult.getOrNull().isNullOrEmpty()) {
                return@withContext Result.success(overpassResult.getOrThrow().sortedBy { it.distanceMeters ?: Double.MAX_VALUE })
            }
            val langParam = if (language == AppLanguage.RUSSIAN) "ru" else "en"
            runCatching {
                val raw = photonApi.search(category.key.replace("_", " "), center.latitude, center.longitude, 20, langParam, category.photonTag).string()
                parsePhotonNearby(raw, center, category).sortedBy { it.distanceMeters ?: Double.MAX_VALUE }
            }.onSuccess { return@withContext Result.success(it) }
                .onFailure { return@withContext Result.failure(overpassResult.exceptionOrNull() ?: it) }
            Result.success(emptyList())
        }

    private fun parseOverpassResponse(rawJson: String, center: GeoPoint, category: ExploreCategory): List<Place> {
        val elements = JSONObject(rawJson).optJSONArray("elements") ?: return emptyList()
        val results = mutableListOf<Place>()
        val seenKeys = mutableSetOf<String>()
        for (i in 0 until elements.length()) {
            val el = elements.optJSONObject(i) ?: continue
            val tags = el.optJSONObject("tags") ?: continue
            val lat = if (el.has("lat")) el.optDouble("lat") else el.optJSONObject("center")?.optDouble("lat") ?: continue
            val lon = if (el.has("lon")) el.optDouble("lon") else el.optJSONObject("center")?.optDouble("lon") ?: continue
            val name = tags.optString("name").ifBlank { tags.optString("brand").ifBlank { tags.optString("operator").ifBlank {
                when (category) { ExploreCategory.PARKING -> "Parking"; ExploreCategory.ATMS -> "ATM"; ExploreCategory.GAS_STATIONS -> "Fuel Station"; else -> "" }
            } } }
            if (name.isBlank()) continue
            if (!seenKeys.add("${name.lowercase()}_${(lat * 1000).toInt()}_${(lon * 1000).toInt()}")) continue
            val street = listOfNotNull(tags.optString("addr:street").takeIf { it.isNotBlank() }, tags.optString("addr:housenumber").takeIf { it.isNotBlank() }).joinToString(" ")
            val subtitle = listOfNotNull(tags.optString("cuisine").takeIf { it.isNotBlank() }?.replace(";", " · "), street.takeIf { it.isNotBlank() }, tags.optString("opening_hours").takeIf { it.isNotBlank() }).joinToString(" · ")
                .ifBlank { category.key.replace("_", " ").replaceFirstChar { it.uppercase() } }
            val point = GeoPoint(lat, lon)
            results.add(Place("ov_${el.optLong("id")}", name, subtitle, street.ifBlank { subtitle }, point, category.key, GeoMath.haversineMeters(center, point)))
        }
        return results
    }

    private fun parsePhotonNearby(rawJson: String, center: GeoPoint, category: ExploreCategory): List<Place> {
        val features = JSONObject(rawJson).optJSONArray("features") ?: return emptyList()
        val places = mutableListOf<Place>()
        for (i in 0 until features.length()) {
            val feat = features.optJSONObject(i) ?: continue
            val coords = feat.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
            if (coords.length() < 2) continue
            val lon = coords.optDouble(0); val lat = coords.optDouble(1)
            val props = feat.optJSONObject("properties") ?: continue
            val name = props.optString("name").ifBlank { continue }
            val point = GeoPoint(lat, lon)
            val subtitle = listOfNotNull(props.optString("street").takeIf { it.isNotBlank() }, props.optString("city").takeIf { it.isNotBlank() }).joinToString(", ")
            places.add(Place("php_${props.optString("osm_id")}_$i", name, subtitle, subtitle, point, category.key, GeoMath.haversineMeters(center, point)))
        }
        return places
    }
}
