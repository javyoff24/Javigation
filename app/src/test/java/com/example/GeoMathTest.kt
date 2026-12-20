package com.example

import com.example.core.model.DistanceUnit
import com.example.core.model.GeoPoint
import com.example.core.routing.GeoMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoMathTest {
    @Test fun haversine_tashkentToSamarkand_isAccurate() {
        val distanceKm = GeoMath.haversineMeters(GeoPoint(41.2995, 69.2401), GeoPoint(39.6542, 66.9597)) / 1000.0
        assertTrue("Expected ~268 km, got $distanceKm", distanceKm in 260.0..280.0)
    }

    @Test fun decodePolyline6_returnsValidCoordinates() {
        val points = GeoMath.decodePolyline("y~z}fA_~l`cB_ibE_seK", precision = 1e6)
        assertEquals(2, points.size)
        assertTrue(points[1].latitude > points[0].latitude)
    }

    @Test fun formatDistance_respectsUnitSystem() {
        assertEquals("450 m", GeoMath.formatDistance(452.0, DistanceUnit.KILOMETERS))
        assertEquals("2.5 km", GeoMath.formatDistance(2500.0, DistanceUnit.KILOMETERS))
        assertEquals("1.0 mi", GeoMath.formatDistance(1609.344, DistanceUnit.MILES))
    }

    @Test fun formatDuration_formatsHoursAndMinutes() {
        assertEquals("15 min", GeoMath.formatDuration(900.0))
        assertEquals("1h 30m", GeoMath.formatDuration(5400.0))
        assertEquals("2h", GeoMath.formatDuration(7200.0))
    }

    @Test fun distanceToPolyline_detectsOnRouteAndOffRoute() {
        val line = listOf(GeoPoint(41.3000, 69.2400), GeoPoint(41.3100, 69.2400))
        assertTrue(GeoMath.distanceToPolylineMeters(GeoPoint(41.3050, 69.2400), line).second < 5.0)
        assertTrue(GeoMath.distanceToPolylineMeters(GeoPoint(41.3050, 69.2420), line).second > 100.0)
    }

    @Test fun estimateBytesForZoomBounds_returnsPositiveValue() {
        assertTrue(GeoMath.estimateBytesForZoomBounds(41.40, 41.20, 69.39, 69.12, 9.0, 14.0) > 256_000L)
    }
}
