package com.example.core.routing

import com.example.core.model.DistanceUnit
import com.example.core.model.GeoPoint
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object GeoMath {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun haversineMeters(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.latitude - a.latitude)
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val lat1 = Math.toRadians(a.latitude)
        val lat2 = Math.toRadians(b.latitude)
        val h = sin(dLat / 2.0).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2.0).pow(2)
        return 2.0 * EARTH_RADIUS_METERS * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    fun bearingDegrees(from: GeoPoint, to: GeoPoint): Float {
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val dLon = Math.toRadians(to.longitude - from.longitude)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        return ((Math.toDegrees(atan2(y, x)) + 360.0) % 360.0).toFloat()
    }

    fun distanceToPolylineMeters(point: GeoPoint, polyline: List<GeoPoint>): Pair<Int, Double> {
        if (polyline.isEmpty()) return 0 to Double.MAX_VALUE
        if (polyline.size == 1) return 0 to haversineMeters(point, polyline.first())
        var bestIndex = 0
        var bestDist = Double.MAX_VALUE
        val cosLat = cos(Math.toRadians(point.latitude)).coerceAtLeast(0.0001)
        for (i in 0 until polyline.lastIndex) {
            val a = polyline[i]
            val b = polyline[i + 1]
            val ax = (a.longitude - point.longitude) * 111_320.0 * cosLat
            val ay = (a.latitude - point.latitude) * 110_540.0
            val bx = (b.longitude - point.longitude) * 111_320.0 * cosLat
            val by = (b.latitude - point.latitude) * 110_540.0
            val dx = bx - ax
            val dy = by - ay
            val lenSq = dx * dx + dy * dy
            val t = if (lenSq > 0.0) (-(ax * dx + ay * dy) / lenSq).coerceIn(0.0, 1.0) else 0.0
            val projX = ax + t * dx
            val projY = ay + t * dy
            val dist = sqrt(projX * projX + projY * projY)
            if (dist < bestDist) {
                bestDist = dist
                bestIndex = i
            }
        }
        return bestIndex to bestDist
    }

    fun remainingDistanceAlongRoute(point: GeoPoint, polyline: List<GeoPoint>, startIndex: Int): Double {
        if (polyline.isEmpty()) return 0.0
        val idx = startIndex.coerceIn(0, polyline.lastIndex)
        var total = haversineMeters(point, polyline[idx])
        for (i in idx until polyline.lastIndex) {
            total += haversineMeters(polyline[i], polyline[i + 1])
        }
        return total
    }

    fun decodePolyline(encoded: String, precision: Double = 1e6): List<GeoPoint> {
        val points = mutableListOf<GeoPoint>()
        var index = 0
        val len = encoded.length
        var lat = 0L
        var lon = 0L
        while (index < len) {
            var b: Int
            var shift = 0
            var result = 0L
            do {
                if (index >= len) break
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f).toLong() shl shift)
                shift += 5
            } while (b >= 0x20)
            lat += if ((result and 1L) != 0L) (result shr 1).inv() else (result shr 1)
            shift = 0
            result = 0L
            do {
                if (index >= len) break
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f).toLong() shl shift)
                shift += 5
            } while (b >= 0x20)
            lon += if ((result and 1L) != 0L) (result shr 1).inv() else (result shr 1)
            points.add(GeoPoint(lat.toDouble() / precision, lon.toDouble() / precision))
        }
        return points
    }

    fun formatDistance(meters: Double, unit: DistanceUnit): String = when (unit) {
        DistanceUnit.KILOMETERS -> if (meters < 1000.0) {
            "${((meters / 10.0).roundToInt() * 10).coerceAtLeast(10)} m"
        } else {
            val km = meters / 1000.0
            if (km < 10.0) String.format("%.1f km", km) else "${km.roundToInt()} km"
        }
        DistanceUnit.MILES -> {
            val feet = meters * 3.28084
            if (feet < 1000.0) {
                "${((feet / 50.0).roundToInt() * 50).coerceAtLeast(50)} ft"
            } else {
                val mi = meters / 1609.344
                if (mi < 10.0) String.format("%.1f mi", mi) else "${mi.roundToInt()} mi"
            }
        }
    }

    fun formatDuration(seconds: Double): String {
        val totalMinutes = (seconds / 60.0).roundToInt().coerceAtLeast(1)
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "$totalMinutes min"
        }
    }

    fun formatSpeed(speedMps: Float, unit: DistanceUnit): Int = when (unit) {
        DistanceUnit.KILOMETERS -> (speedMps.coerceAtLeast(0f) * 3.6f).roundToInt()
        DistanceUnit.MILES -> (speedMps.coerceAtLeast(0f) * 2.23694f).roundToInt()
    }

    fun estimateBytesForZoomBounds(
        north: Double, south: Double, east: Double, west: Double,
        minZoom: Double, maxZoom: Double
    ): Long {
        val latSpan = kotlin.math.abs(north - south).coerceAtLeast(0.01)
        val lonSpan = kotlin.math.abs(east - west).coerceAtLeast(0.01)
        var totalTiles = 0.0
        val zStart = minZoom.roundToInt().coerceIn(1, 16)
        val zEnd = maxZoom.roundToInt().coerceIn(zStart, 16)
        for (z in zStart..zEnd) {
            val scale = 2.0.pow(z)
            totalTiles += ((lonSpan / 360.0) * scale).coerceAtLeast(1.0) * ((latSpan / 180.0) * scale).coerceAtLeast(1.0)
        }
        return (totalTiles * 24_576.0).toLong().coerceAtLeast(256_000L)
    }

    fun formatFileSize(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format("%.2f GB", gb)
            mb >= 1.0 -> String.format("%.1f MB", mb)
            kb >= 1.0 -> String.format("%.0f KB", kb)
            else -> "$bytes B"
        }
    }
}
