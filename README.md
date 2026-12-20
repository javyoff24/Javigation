# Javigation — Modern OpenStreetMap Navigation App

Javigation is a modern Android navigation application built with **Kotlin**, **Jetpack Compose**, **Material 3**, and **MapLibre Native (OpenGL ES)** powered by **OpenStreetMap** data.

## Key Features
- **Interactive World Map (MapLibre Native)**: Smooth pan/zoom/rotate/tilt gestures, 2D & 3D building extrusion mode, 5 OpenFreeMap vector styles (`Liberty`, `Bright`, `Positron`, `Fiord`, `Dark`), OSM road hierarchy highlight overlay, GPS puck with bearing indicator, long-press reverse geocoding pins, and OpenStreetMap attribution.
- **Real GPS & Location Services**: Uses `FusedLocationProviderClient` with legacy `LocationManager` fallback, live speed & bearing, and graceful permission / disabled-GPS flows.
- **Search & Geocoding**: Fast autocomplete via **Photon** (`photon.komoot.io`) with **Nominatim** (`nominatim.openstreetmap.org`) fallback and recent search history persisted in Room.
- **Routing & Turn-by-Turn Voice Navigation**: Real routing using **OSRM** (`routing.openstreetmap.de`: `routed-car`, `routed-foot`, `routed-bike`) and **Valhalla** (`valhalla1.openstreetmap.de`) with avoid tolls/highways/ferries, alternative routes, ETA, remaining distance, live speedometer, off-route recalculation, Android `TextToSpeech` voice guidance, and automatic route caching for offline access.
- **Explore Nearby**: Real nearby OpenStreetMap POIs via **Overpass API** (with Photon fallback) across 9 categories.
- **Saved Places**: Local **Room** persistence for Home, Work, Favorites, custom collections, editing/deleting notes, and recent destinations.
- **Offline Maps & Cached Routes**: Real **MapLibre `OfflineManager`** (`OfflineTilePyramidRegionDefinition`) downloading vector tile regions (curated presets or current map viewport) with pause/resume/delete, storage meter, cache cleanup, and cached route access without internet.
- **Localization & Themes**: Instant switching between **English**, **Uzbek (Latin)**, and **Russian** (`en` / `uz` / `ru`) plus **Dark**, **Light**, and **System** themes persisted in **DataStore**.

## Build Instructions
```bash
./gradlew :app:assembleDebug        # Debug APK -> app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest    # Local JVM & Robolectric unit tests
./gradlew :app:assembleRelease      # Signed Release APK
```

## Attribution
Map tiles and data © OpenStreetMap contributors, styled via OpenFreeMap. Geocoding powered by Photon / Nominatim. Routing powered by Valhalla / OSRM public demonstration servers. No hardcoded API keys.
