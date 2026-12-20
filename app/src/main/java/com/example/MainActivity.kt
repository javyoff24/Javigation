package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.example.core.model.GeoPoint
import com.example.core.model.Place
import com.example.ui.navigation.JavigationRoot

class MainActivity : ComponentActivity() {
    private val incomingPlaceState = mutableStateOf<Place?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        incomingPlaceState.value = parseGeoIntent(intent)
        val appContainer = (application as JavigationApp).container
        setContent {
            JavigationRoot(
                container = appContainer,
                incomingPlace = incomingPlaceState.value,
                onIncomingPlaceConsumed = { incomingPlaceState.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseGeoIntent(intent)?.let { incomingPlaceState.value = it }
    }

    override fun onDestroy() {
        if (isFinishing) (application as JavigationApp).container.voiceNavigator.shutdown()
        super.onDestroy()
    }

    private fun parseGeoIntent(intent: Intent?): Place? {
        if (intent?.action != Intent.ACTION_VIEW) return null
        val uri = intent.data ?: return null
        if (uri.scheme != "geo") return null
        val ssp = uri.schemeSpecificPart.orEmpty()
        val coordsPart = ssp.substringBefore("?").trim()
        val parts = coordsPart.split(",")
        if (parts.size < 2) return null
        val lat = parts[0].trim().toDoubleOrNull()?.takeIf { it in -90.0..90.0 } ?: return null
        val lon = parts[1].trim().toDoubleOrNull()?.takeIf { it in -180.0..180.0 } ?: return null
        val queryLabel = ssp.substringAfter("q=", "").substringBefore("&")
            .substringAfter("(", "").substringBefore(")")
            .takeIf { it.isNotBlank() }
        val label = queryLabel?.let { java.net.URLDecoder.decode(it, "UTF-8") }
            ?: String.format(java.util.Locale.US, "%.5f, %.5f", lat, lon)
        return Place(
            id = "geo_${lat}_$lon",
            name = label,
            subtitle = String.format(java.util.Locale.US, "%.5f, %.5f", lat, lon),
            address = label,
            location = GeoPoint(lat, lon)
        )
    }
}
