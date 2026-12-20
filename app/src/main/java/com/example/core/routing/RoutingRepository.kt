package com.example.core.routing

import com.example.core.database.CachedRouteDao
import com.example.core.database.CachedRouteEntity
import com.example.core.model.AppLanguage
import com.example.core.model.AppSettings
import com.example.core.model.GeoPoint
import com.example.core.model.ManeuverType
import com.example.core.model.Place
import com.example.core.model.RouteOption
import com.example.core.model.RouteStep
import com.example.core.model.TransportMode
import com.example.core.network.OsrmApi
import com.example.core.network.ValhallaApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class RoutingRepository(
    private val valhallaApi: ValhallaApi,
    private val osrmApi: OsrmApi,
    private val cachedRouteDao: CachedRouteDao
) {
    val cachedRoutesFlow: Flow<List<CachedRouteEntity>> = cachedRouteDao.observeAll()

    suspend fun calculateRoutes(origin: GeoPoint, destination: Place, mode: TransportMode, settings: AppSettings): Result<List<RouteOption>> =
        withContext(Dispatchers.IO) {
            val avoidActive = mode == TransportMode.DRIVING && (settings.avoidTolls || settings.avoidHighways || settings.avoidFerries)
            val valhallaAttempt = if (avoidActive) runCatching { fetchValhallaRoutes(origin, destination.location, mode, settings) } else null
            if (valhallaAttempt?.isSuccess == true && !valhallaAttempt.getOrNull().isNullOrEmpty()) {
                val routes = valhallaAttempt.getOrThrow()
                cachePrimaryRoute(origin, destination, routes.first())
                return@withContext Result.success(routes)
            }
            val osrmAttempt = runCatching { fetchOsrmRoutes(origin, destination.location, mode, settings.language) }
            if (osrmAttempt.isSuccess && !osrmAttempt.getOrNull().isNullOrEmpty()) {
                val routes = osrmAttempt.getOrThrow()
                cachePrimaryRoute(origin, destination, routes.first())
                return@withContext Result.success(routes)
            }
            if (!avoidActive) {
                val valhallaFallback = runCatching { fetchValhallaRoutes(origin, destination.location, mode, settings) }
                if (valhallaFallback.isSuccess && !valhallaFallback.getOrNull().isNullOrEmpty()) {
                    val routes = valhallaFallback.getOrThrow()
                    cachePrimaryRoute(origin, destination, routes.first())
                    return@withContext Result.success(routes)
                }
            }
            val offlineMatch = findMatchingCachedRoute(origin, destination.location, mode)
            if (offlineMatch != null) return@withContext Result.success(listOf(offlineMatch))
            Result.failure(osrmAttempt.exceptionOrNull() ?: valhallaAttempt?.exceptionOrNull() ?: IllegalStateException("No route available"))
        }

    suspend fun loadCachedRouteById(id: Long): RouteOption? = withContext(Dispatchers.IO) {
        cachedRouteDao.getAll().firstOrNull { it.id == id }?.toRouteOption()
    }

    suspend fun deleteCachedRoute(id: Long) = withContext(Dispatchers.IO) { cachedRouteDao.deleteById(id) }

    private suspend fun fetchOsrmRoutes(origin: GeoPoint, dest: GeoPoint, mode: TransportMode, language: AppLanguage): List<RouteOption> {
        val coords = "${origin.longitude},${origin.latitude};${dest.longitude},${dest.latitude}"
        val root = JSONObject(osrmApi.route(mode.osrmBasePath, mode.osrmProfile, coords).string())
        if (root.optString("code") != "Ok") throw IllegalStateException("OSRM error: ${root.optString("code")}")
        val routesArr = root.optJSONArray("routes") ?: return emptyList()
        return buildList {
            for (i in 0 until routesArr.length()) {
                val r = routesArr.optJSONObject(i) ?: continue
                val coordsArr = r.optJSONObject("geometry")?.optJSONArray("coordinates") ?: JSONArray()
                val points = (0 until coordsArr.length()).mapNotNull { j ->
                    coordsArr.optJSONArray(j)?.takeIf { it.length() >= 2 }?.let { GeoPoint(it.optDouble(1), it.optDouble(0)) }
                }
                val steps = mutableListOf<RouteStep>()
                var mainSummary = ""
                val legs = r.optJSONArray("legs") ?: JSONArray()
                for (l in 0 until legs.length()) {
                    val leg = legs.optJSONObject(l) ?: continue
                    if (mainSummary.isBlank()) mainSummary = leg.optString("summary")
                    val stepsArr = leg.optJSONArray("steps") ?: continue
                    for (s in 0 until stepsArr.length()) {
                        val st = stepsArr.optJSONObject(s) ?: continue
                        val mv = st.optJSONObject("maneuver") ?: continue
                        val locArr = mv.optJSONArray("location")
                        val loc = if (locArr != null && locArr.length() >= 2) GeoPoint(locArr.optDouble(1), locArr.optDouble(0)) else points.firstOrNull() ?: origin
                        val street = st.optString("name")
                        val type = mv.optString("type"); val mod = mv.optString("modifier")
                        steps.add(RouteStep(buildHumanInstruction(type, mod, street, language), street, st.optDouble("distance"), st.optDouble("duration"), mapOsrmManeuver(type, mod), loc))
                    }
                }
                val fallbackSummary = localizedRouteSummary(i, language)
                add(RouteOption("osrm_${mode.key}_$i", mainSummary.ifBlank { fallbackSummary }, mode, r.optDouble("distance"), r.optDouble("duration"), points, steps, "OSRM"))
            }
        }
    }

    private suspend fun fetchValhallaRoutes(origin: GeoPoint, dest: GeoPoint, mode: TransportMode, settings: AppSettings): List<RouteOption> {
        val costingOptions = JSONObject().put(mode.valhallaCosting, JSONObject().apply {
            put("use_ferry", if (settings.avoidFerries) 0.0 else 0.5)
            if (mode == TransportMode.DRIVING) {
                put("use_tolls", if (settings.avoidTolls) 0.0 else 0.5)
                put("use_highways", if (settings.avoidHighways) 0.05 else 1.0)
            }
        })
        val req = JSONObject().apply {
            put("locations", JSONArray().put(JSONObject().put("lat", origin.latitude).put("lon", origin.longitude)).put(JSONObject().put("lat", dest.latitude).put("lon", dest.longitude)))
            put("costing", mode.valhallaCosting)
            put("costing_options", costingOptions)
            put("directions_options", JSONObject().put("language", if (settings.language == AppLanguage.RUSSIAN) "ru-RU" else "en-US").put("units", "kilometers"))
            put("alternates", 2)
        }.toString()
        val root = JSONObject(valhallaApi.route(req).string())
        val trips = mutableListOf<JSONObject>().apply {
            root.optJSONObject("trip")?.let(::add)
            root.optJSONArray("alternates")?.let { arr -> for (i in 0 until arr.length()) arr.optJSONObject(i)?.optJSONObject("trip")?.let(::add) }
        }
        return trips.mapIndexedNotNull { idx, trip ->
            val summary = trip.optJSONObject("summary") ?: return@mapIndexedNotNull null
            val legs = trip.optJSONArray("legs") ?: return@mapIndexedNotNull null
            val allPoints = mutableListOf<GeoPoint>()
            val allSteps = mutableListOf<RouteStep>()
            for (l in 0 until legs.length()) {
                val leg = legs.optJSONObject(l) ?: continue
                val legPoints = GeoMath.decodePolyline(leg.optString("shape"), 1e6)
                allPoints.addAll(legPoints)
                val mvs = leg.optJSONArray("maneuvers") ?: continue
                for (m in 0 until mvs.length()) {
                    val mv = mvs.optJSONObject(m) ?: continue
                    val loc = legPoints.getOrElse(mv.optInt("begin_shape_index", 0).coerceIn(0, (legPoints.size - 1).coerceAtLeast(0))) { origin }
                    val street = mv.optJSONArray("street_names")?.optString(0).orEmpty()
                    allSteps.add(RouteStep(mv.optString("instruction", "Continue"), street, mv.optDouble("length") * 1000.0, mv.optDouble("time"), mapValhallaManeuver(mv.optInt("type", 8)), loc))
                }
            }
            if (allPoints.isEmpty()) return@mapIndexedNotNull null
            val fallbackSummary = localizedRouteSummary(idx, settings.language)
            RouteOption("valhalla_${mode.key}_$idx", if (idx == 0) allSteps.firstOrNull { it.streetName.isNotBlank() }?.streetName?.let { "${viaPrefix(settings.language)} $it" } ?: fallbackSummary else fallbackSummary, mode, summary.optDouble("length") * 1000.0, summary.optDouble("time"), allPoints, allSteps, "Valhalla")
        }
    }

    private suspend fun cachePrimaryRoute(origin: GeoPoint, dest: Place, route: RouteOption) {
        val geomArr = JSONArray().apply { route.geometry.forEach { put(JSONArray().put(it.latitude).put(it.longitude)) } }
        val stepsArr = JSONArray().apply {
            route.steps.forEach { s -> put(JSONObject().put("i", s.instruction).put("s", s.streetName).put("d", s.distanceMeters).put("t", s.durationSeconds).put("m", s.maneuverType.name).put("lat", s.location.latitude).put("lon", s.location.longitude)) }
        }
        cachedRouteDao.insert(CachedRouteEntity(originLat = origin.latitude, originLon = origin.longitude, destLat = dest.location.latitude, destLon = dest.location.longitude, destName = dest.name, mode = route.mode.key, summary = route.summary, distanceMeters = route.distanceMeters, durationSeconds = route.durationSeconds, geometryJson = geomArr.toString(), stepsJson = stepsArr.toString(), providerName = route.providerName))
    }

    private suspend fun findMatchingCachedRoute(origin: GeoPoint, dest: GeoPoint, mode: TransportMode): RouteOption? =
        cachedRouteDao.getAll().firstOrNull {
            it.mode == mode.key && GeoMath.haversineMeters(origin, GeoPoint(it.originLat, it.originLon)) < 2500.0 && GeoMath.haversineMeters(dest, GeoPoint(it.destLat, it.destLon)) < 500.0
        }?.toRouteOption()

    private fun CachedRouteEntity.toRouteOption(): RouteOption {
        val geom = mutableListOf<GeoPoint>()
        runCatching { val arr = JSONArray(geometryJson); for (i in 0 until arr.length()) arr.optJSONArray(i)?.let { geom.add(GeoPoint(it.optDouble(0), it.optDouble(1))) } }
        val steps = mutableListOf<RouteStep>()
        runCatching {
            val arr = JSONArray(stepsJson)
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let {
                steps.add(RouteStep(it.optString("i"), it.optString("s"), it.optDouble("d"), it.optDouble("t"), runCatching { ManeuverType.valueOf(it.optString("m")) }.getOrDefault(ManeuverType.STRAIGHT), GeoPoint(it.optDouble("lat"), it.optDouble("lon"))))
            }
        }
        return RouteOption("cached_$id", summary, TransportMode.entries.firstOrNull { it.key == mode } ?: TransportMode.DRIVING, distanceMeters, durationSeconds, geom, steps, providerName, isOfflineCached = true)
    }

    private fun mapOsrmManeuver(type: String, mod: String): ManeuverType = when (type) {
        "depart" -> ManeuverType.DEPART; "arrive" -> ManeuverType.ARRIVE; "roundabout", "rotary" -> ManeuverType.ROUNDABOUT; "merge" -> ManeuverType.MERGE
        "fork" -> if (mod.contains("left")) ManeuverType.FORK_LEFT else ManeuverType.FORK_RIGHT
        else -> when (mod) {
            "slight left" -> ManeuverType.SLIGHT_LEFT; "left" -> ManeuverType.LEFT; "sharp left" -> ManeuverType.SHARP_LEFT
            "slight right" -> ManeuverType.SLIGHT_RIGHT; "right" -> ManeuverType.RIGHT; "sharp right" -> ManeuverType.SHARP_RIGHT
            "uturn" -> ManeuverType.UTURN; else -> ManeuverType.STRAIGHT
        }
    }

    private fun localizedRouteSummary(index: Int, language: AppLanguage): String = when (language) {
        AppLanguage.UZBEK -> if (index == 0) "Eng tez yo‘l" else "Variant ${index + 1}"
        AppLanguage.RUSSIAN -> if (index == 0) "Быстрый маршрут" else "Вариант ${index + 1}"
        AppLanguage.ENGLISH -> if (index == 0) "Fastest route" else "Alternative ${index + 1}"
    }

    private fun viaPrefix(language: AppLanguage): String = when (language) {
        AppLanguage.UZBEK -> "Orqali:"
        AppLanguage.RUSSIAN -> "Через"
        AppLanguage.ENGLISH -> "Via"
    }

    private fun buildHumanInstruction(type: String, mod: String, street: String, language: AppLanguage): String = when (language) {
        AppLanguage.UZBEK -> {
            val onto = if (street.isNotBlank()) " ($street)" else ""
            when (type) {
                "depart" -> "Harakatni boshlang$onto"
                "arrive" -> "Manzilga yetib keldingiz"
                "roundabout", "rotary" -> "Aylanma yo‘lga kiring$onto"
                "merge" -> "Yo‘lga qo‘shiling$onto"
                "fork" -> if (mod.contains("left")) "Chapdan yuring$onto" else "O‘ngdan yuring$onto"
                "continue", "new name" -> "To‘g‘riga davom eting$onto"
                "turn", "end of road", "on ramp", "off ramp" -> when (mod) {
                    "uturn" -> "Ortga qayriling$onto"
                    "slight left" -> "Biroz chapga yuring$onto"
                    "slight right" -> "Biroz o‘ngga yuring$onto"
                    "sharp left" -> "Keskin chapga buriling$onto"
                    "sharp right" -> "Keskin o‘ngga buriling$onto"
                    "left" -> "Chapga buriling$onto"
                    "right" -> "O‘ngga buriling$onto"
                    else -> "Davom eting$onto"
                }
                else -> "Davom eting$onto"
            }.trim()
        }
        AppLanguage.RUSSIAN -> {
            val onto = if (street.isNotBlank()) " на $street" else ""
            when (type) {
                "depart" -> "Начните движение$onto"
                "arrive" -> "Вы прибыли в пункт назначения"
                "roundabout", "rotary" -> "Въезжайте на кольцо$onto"
                "merge" -> "Перестройтесь$onto"
                "fork" -> if (mod.contains("left")) "Держитесь левее$onto" else "Держитесь правее$onto"
                "continue", "new name" -> "Двигайтесь прямо$onto"
                "turn", "end of road", "on ramp", "off ramp" -> when (mod) {
                    "uturn" -> "Выполните разворот$onto"
                    "slight left" -> "Держитесь чуть левее$onto"
                    "slight right" -> "Держитесь чуть правее$onto"
                    "sharp left" -> "Резко поверните налево$onto"
                    "sharp right" -> "Резко поверните направо$onto"
                    "left" -> "Поверните налево$onto"
                    "right" -> "Поверните направо$onto"
                    else -> "Продолжайте движение$onto"
                }
                else -> "Продолжайте движение$onto"
            }.trim()
        }
        AppLanguage.ENGLISH -> {
            val onto = if (street.isNotBlank()) " onto $street" else ""
            when (type) {
                "depart" -> "Head ${mod.ifBlank { "forward" }}$onto"
                "arrive" -> "Arrive at destination"
                "roundabout", "rotary" -> "Enter roundabout$onto"
                "merge" -> "Merge$onto"
                "fork" -> "Keep ${mod.ifBlank { "straight" }}$onto"
                "continue" -> "Continue ${mod.ifBlank { "straight" }}$onto"
                "new name" -> "Continue$onto"
                "turn", "end of road", "on ramp", "off ramp" -> when (mod) {
                    "uturn" -> "Make a U-turn$onto"
                    "slight left" -> "Keep slightly left$onto"
                    "slight right" -> "Keep slightly right$onto"
                    "sharp left" -> "Turn sharp left$onto"
                    "sharp right" -> "Turn sharp right$onto"
                    "left" -> "Turn left$onto"
                    "right" -> "Turn right$onto"
                    else -> "Continue$onto"
                }
                else -> "Continue$onto"
            }.trim()
        }
    }

    private fun mapValhallaManeuver(code: Int): ManeuverType = when (code) {
        1, 2, 3 -> ManeuverType.DEPART; 4, 5, 6 -> ManeuverType.ARRIVE
        9 -> ManeuverType.SLIGHT_RIGHT; 10 -> ManeuverType.RIGHT; 11 -> ManeuverType.SHARP_RIGHT
        12, 13 -> ManeuverType.UTURN; 14 -> ManeuverType.SHARP_LEFT; 15 -> ManeuverType.LEFT; 16 -> ManeuverType.SLIGHT_LEFT
        18, 21, 23 -> ManeuverType.FORK_RIGHT; 19, 20, 24 -> ManeuverType.FORK_LEFT; 25 -> ManeuverType.MERGE; 26, 27 -> ManeuverType.ROUNDABOUT
        else -> ManeuverType.STRAIGHT
    }
}
