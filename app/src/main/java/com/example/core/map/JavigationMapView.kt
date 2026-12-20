package com.example.core.map

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.model.GeoPoint
import com.example.core.model.LocationState
import com.example.core.model.MapStyleOption
import com.example.core.model.Place
import com.example.core.model.RouteOption
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.LocationComponentOptions
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillExtrusionLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

data class MapCameraBounds(
    val north: Double, val south: Double, val east: Double, val west: Double,
    val center: GeoPoint, val zoom: Double
)

private const val SRC_ROUTE_PRIMARY = "jvg-route-primary-src"
private const val SRC_ROUTE_ALT = "jvg-route-alt-src"
private const val SRC_SELECTED_PLACE = "jvg-selected-place-src"
private const val LYR_ROUTE_ALT = "jvg-route-alt-lyr"
private const val LYR_ROUTE_CASING = "jvg-route-casing-lyr"
private const val LYR_ROUTE_PRIMARY = "jvg-route-primary-lyr"
private const val LYR_SELECTED_HALO = "jvg-selected-halo-lyr"
private const val LYR_SELECTED_PIN = "jvg-selected-pin-lyr"
private const val LYR_3D_BUILDINGS = "jvg-3d-buildings-lyr"
private const val LYR_ROAD_HIGHLIGHT = "jvg-road-highlight-lyr"

@SuppressLint("MissingPermission")
@Composable
fun JavigationMapView(
    modifier: Modifier = Modifier,
    mapStyle: MapStyleOption,
    is3DMode: Boolean,
    roadLayerHighlight: Boolean,
    locationState: LocationState,
    hasLocationPermission: Boolean,
    followLocation: Boolean,
    isNavigating: Boolean,
    routes: List<RouteOption>,
    selectedRouteIndex: Int,
    selectedPlace: Place?,
    cameraCommand: MapCameraCommand?,
    onCameraCommandConsumed: () -> Unit,
    onUserPanMap: () -> Unit,
    onMapLongPress: (GeoPoint) -> Unit,
    onBoundsChanged: (MapCameraBounds) -> Unit,
    onBearingChanged: (Double) -> Unit = {},
    onSelectAlternativeRoute: (Int) -> Unit = {}
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }
    var appliedStyleUrl by remember { mutableStateOf<String?>(null) }

    val latestLongPress by rememberUpdatedState(onMapLongPress)
    val latestUserPan by rememberUpdatedState(onUserPanMap)
    val latestBoundsChanged by rememberUpdatedState(onBoundsChanged)
    val latestBearingChanged by rememberUpdatedState(onBearingChanged)
    val latestSelectAltRoute by rememberUpdatedState(onSelectAlternativeRoute)

    val mapView = rememberMapViewWithLifecycle(lifecycleOwner)

    AndroidView(
        modifier = modifier,
        factory = {
            mapView.apply {
                getMapAsync { map ->
                    mapLibreMap = map
                    map.uiSettings.apply {
                        isRotateGesturesEnabled = true
                        isTiltGesturesEnabled = true
                        isZoomGesturesEnabled = true
                        isScrollGesturesEnabled = true
                        isCompassEnabled = false
                        compassGravity = Gravity.BOTTOM or Gravity.END
                        isAttributionEnabled = false
                        isLogoEnabled = false
                    }
                    map.cameraPosition = CameraPosition.Builder()
                        .target(LatLng(25.0, 45.0))
                        .zoom(2.6)
                        .tilt(if (is3DMode) 35.0 else 0.0)
                        .build()
                    map.addOnCameraMoveStartedListener { reason ->
                        if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) latestUserPan()
                    }
                    map.addOnCameraMoveListener {
                        latestBearingChanged(map.cameraPosition.bearing)
                    }
                    map.addOnCameraIdleListener {
                        latestBearingChanged(map.cameraPosition.bearing)
                        val visible = map.projection.visibleRegion.latLngBounds
                        val target = map.cameraPosition.target ?: return@addOnCameraIdleListener
                        latestBoundsChanged(
                            MapCameraBounds(visible.latitudeNorth, visible.latitudeSouth, visible.longitudeEast, visible.longitudeWest, GeoPoint(target.latitude, target.longitude), map.cameraPosition.zoom)
                        )
                    }
                    map.addOnMapClickListener { latLng ->
                        val screenPt = map.projection.toScreenLocation(latLng)
                        val features = map.queryRenderedFeatures(screenPt, LYR_ROUTE_ALT)
                        val hit = features.firstOrNull { it.hasProperty("routeIndex") }
                        if (hit != null) {
                            latestSelectAltRoute(hit.getNumberProperty("routeIndex").toInt())
                            true
                        } else false
                    }
                    map.addOnMapLongClickListener { latLng ->
                        latestLongPress(GeoPoint(latLng.latitude, latLng.longitude)); true
                    }
                }
            }
        }
    )

    LaunchedEffect(mapLibreMap, mapStyle.styleUrl) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (appliedStyleUrl == mapStyle.styleUrl && loadedStyle != null) return@LaunchedEffect
        appliedStyleUrl = mapStyle.styleUrl
        map.setStyle(Style.Builder().fromUri(mapStyle.styleUrl)) { style ->
            ensureOverlayLayers(style, mapStyle.isDarkStyle)
            loadedStyle = style
            activateLocationComponentIfPermitted(mapView.context, map, style, hasLocationPermission)
            updateRouteLayers(style, routes, selectedRouteIndex)
            updateSelectedPlaceLayer(style, selectedPlace)
            update3DBuildingsLayer(style, is3DMode, mapStyle.isDarkStyle)
            updateRoadHierarchyLayer(style, roadLayerHighlight)
        }
    }

    LaunchedEffect(mapLibreMap, loadedStyle, hasLocationPermission) {
        val map = mapLibreMap ?: return@LaunchedEffect
        val style = loadedStyle ?: return@LaunchedEffect
        if (hasLocationPermission) activateLocationComponentIfPermitted(mapView.context, map, style, true)
    }

    LaunchedEffect(loadedStyle, routes, selectedRouteIndex) {
        loadedStyle?.let { updateRouteLayers(it, routes, selectedRouteIndex) }
    }

    LaunchedEffect(loadedStyle, selectedPlace) {
        loadedStyle?.let { updateSelectedPlaceLayer(it, selectedPlace) }
    }

    LaunchedEffect(mapLibreMap, loadedStyle, is3DMode, mapStyle.isDarkStyle) {
        loadedStyle?.let { update3DBuildingsLayer(it, is3DMode, mapStyle.isDarkStyle) }
        val map = mapLibreMap ?: return@LaunchedEffect
        val targetTilt = if (is3DMode) (if (isNavigating) 52.0 else 42.0) else 0.0
        map.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(map.cameraPosition).tilt(targetTilt).build()), 450)
    }

    LaunchedEffect(loadedStyle, roadLayerHighlight) {
        loadedStyle?.let { updateRoadHierarchyLayer(it, roadLayerHighlight) }
    }

    LaunchedEffect(mapLibreMap, locationState, followLocation, isNavigating, is3DMode) {
        val map = mapLibreMap ?: return@LaunchedEffect
        val active = locationState as? LocationState.Active ?: return@LaunchedEffect
        if (!followLocation) return@LaunchedEffect
        val camPos = CameraPosition.Builder()
            .target(LatLng(active.point.latitude, active.point.longitude))
            .zoom(if (isNavigating) 17.0 else maxOf(map.cameraPosition.zoom, 14.8))
            .tilt(if (is3DMode) (if (isNavigating) 52.0 else 38.0) else 0.0)
            .bearing(if (isNavigating && active.speedMps > 1.0f) active.bearingDegrees.toDouble() else map.cameraPosition.bearing)
            .build()
        map.animateCamera(CameraUpdateFactory.newCameraPosition(camPos), 700)
    }

    LaunchedEffect(mapLibreMap, cameraCommand) {
        val map = mapLibreMap ?: return@LaunchedEffect
        val cmd = cameraCommand ?: return@LaunchedEffect
        when (cmd) {
            is MapCameraCommand.FlyTo -> map.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder().target(LatLng(cmd.point.latitude, cmd.point.longitude)).zoom(cmd.zoom).tilt(if (is3DMode) 38.0 else 0.0).build()
                ), 800
            )
            is MapCameraCommand.FitBounds -> if (cmd.points.size >= 2) {
                val builder = LatLngBounds.Builder()
                cmd.points.forEach { builder.include(LatLng(it.latitude, it.longitude)) }
                runCatching { map.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 120, 260, 120, 420), 800) }
            }
            MapCameraCommand.ZoomIn -> map.animateCamera(CameraUpdateFactory.zoomIn(), 250)
            MapCameraCommand.ZoomOut -> map.animateCamera(CameraUpdateFactory.zoomOut(), 250)
            MapCameraCommand.ResetNorth -> map.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(map.cameraPosition).bearing(0.0).build()), 300)
        }
        onCameraCommandConsumed()
    }
}

sealed interface MapCameraCommand {
    data class FlyTo(val point: GeoPoint, val zoom: Double = 15.0) : MapCameraCommand
    data class FitBounds(val points: List<GeoPoint>) : MapCameraCommand
    data object ZoomIn : MapCameraCommand
    data object ZoomOut : MapCameraCommand
    data object ResetNorth : MapCameraCommand
}

@Composable
private fun rememberMapViewWithLifecycle(lifecycleOwner: androidx.lifecycle.LifecycleOwner): MapView {
    val context = androidx.compose.ui.platform.LocalContext.current
    val mapView = remember { MapView(context).apply { onCreate(null) } }
    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer); runCatching { mapView.onDestroy() } }
    }
    return mapView
}

@SuppressLint("MissingPermission")
private fun activateLocationComponentIfPermitted(context: Context, map: MapLibreMap, style: Style, hasPermission: Boolean) {
    if (!hasPermission) return
    runCatching {
        val options = LocationComponentOptions.builder(context)
            .pulseEnabled(true)
            .pulseColor(Color.parseColor("#2DD4BF"))
            .foregroundTintColor(Color.parseColor("#2563EB"))
            .bearingTintColor(Color.parseColor("#2DD4BF"))
            .accuracyColor(Color.parseColor("#332563EB"))
            .build()
        val activation = LocationComponentActivationOptions.builder(context, style)
            .locationComponentOptions(options)
            .useDefaultLocationEngine(true)
            .build()
        map.locationComponent.apply {
            activateLocationComponent(activation)
            isLocationComponentEnabled = true
            cameraMode = CameraMode.NONE
            renderMode = RenderMode.COMPASS
        }
    }
}

private fun ensureOverlayLayers(style: Style, isDarkStyle: Boolean) {
    if (style.getSource(SRC_ROUTE_ALT) == null) style.addSource(GeoJsonSource(SRC_ROUTE_ALT, FeatureCollection.fromFeatures(emptyArray())))
    if (style.getSource(SRC_ROUTE_PRIMARY) == null) style.addSource(GeoJsonSource(SRC_ROUTE_PRIMARY, FeatureCollection.fromFeatures(emptyArray())))
    if (style.getSource(SRC_SELECTED_PLACE) == null) style.addSource(GeoJsonSource(SRC_SELECTED_PLACE, FeatureCollection.fromFeatures(emptyArray())))
    if (style.getLayer(LYR_ROUTE_ALT) == null) {
        style.addLayer(LineLayer(LYR_ROUTE_ALT, SRC_ROUTE_ALT).withProperties(PropertyFactory.lineColor(if (isDarkStyle) "#64748B" else "#94A3B8"), PropertyFactory.lineWidth(5.5f), PropertyFactory.lineCap(Property.LINE_CAP_ROUND), PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND), PropertyFactory.lineOpacity(0.75f)))
    }
    if (style.getLayer(LYR_ROUTE_CASING) == null) {
        style.addLayer(LineLayer(LYR_ROUTE_CASING, SRC_ROUTE_PRIMARY).withProperties(PropertyFactory.lineColor(if (isDarkStyle) "#0B1220" else "#FFFFFF"), PropertyFactory.lineWidth(10.5f), PropertyFactory.lineCap(Property.LINE_CAP_ROUND), PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND), PropertyFactory.lineOpacity(0.9f)))
    }
    if (style.getLayer(LYR_ROUTE_PRIMARY) == null) {
        style.addLayer(LineLayer(LYR_ROUTE_PRIMARY, SRC_ROUTE_PRIMARY).withProperties(PropertyFactory.lineColor("#2563EB"), PropertyFactory.lineWidth(6.5f), PropertyFactory.lineCap(Property.LINE_CAP_ROUND), PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)))
    }
    if (style.getLayer(LYR_SELECTED_HALO) == null) {
        style.addLayer(CircleLayer(LYR_SELECTED_HALO, SRC_SELECTED_PLACE).withProperties(PropertyFactory.circleRadius(18f), PropertyFactory.circleColor("#2DD4BF"), PropertyFactory.circleOpacity(0.32f)))
    }
    if (style.getLayer(LYR_SELECTED_PIN) == null) {
        style.addLayer(CircleLayer(LYR_SELECTED_PIN, SRC_SELECTED_PLACE).withProperties(PropertyFactory.circleRadius(8.5f), PropertyFactory.circleColor("#2563EB"), PropertyFactory.circleStrokeWidth(3f), PropertyFactory.circleStrokeColor("#FFFFFF")))
    }
}

private fun updateRouteLayers(style: Style, routes: List<RouteOption>, selectedIndex: Int) {
    val primarySrc = style.getSourceAs<GeoJsonSource>(SRC_ROUTE_PRIMARY) ?: return
    val altSrc = style.getSourceAs<GeoJsonSource>(SRC_ROUTE_ALT) ?: return
    val primary = routes.getOrNull(selectedIndex)
    val primaryFeatures = if (primary != null && primary.geometry.size >= 2) {
        listOf(Feature.fromGeometry(LineString.fromLngLats(primary.geometry.map { Point.fromLngLat(it.longitude, it.latitude) })))
    } else emptyList()
    val altFeatures = routes.mapIndexedNotNull { i, opt ->
        if (i == selectedIndex || opt.geometry.size < 2) null
        else Feature.fromGeometry(LineString.fromLngLats(opt.geometry.map { Point.fromLngLat(it.longitude, it.latitude) })).apply {
            addNumberProperty("routeIndex", i)
        }
    }
    primarySrc.setGeoJson(FeatureCollection.fromFeatures(primaryFeatures))
    altSrc.setGeoJson(FeatureCollection.fromFeatures(altFeatures))
}

private fun updateSelectedPlaceLayer(style: Style, place: Place?) {
    val src = style.getSourceAs<GeoJsonSource>(SRC_SELECTED_PLACE) ?: return
    if (place == null) src.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
    else src.setGeoJson(Feature.fromGeometry(Point.fromLngLat(place.location.longitude, place.location.latitude)))
}

private fun update3DBuildingsLayer(style: Style, enabled: Boolean, isDarkStyle: Boolean) {
    val existing = style.getLayer(LYR_3D_BUILDINGS)
    if (!enabled) { existing?.setProperties(PropertyFactory.visibility(Property.NONE)); return }
    if (existing != null) { existing.setProperties(PropertyFactory.visibility(Property.VISIBLE)); return }
    val sourceId = style.sources.firstOrNull { it.id.contains("openmaptiles", true) || it.id.contains("planet", true) }?.id ?: return
    runCatching {
        val extrusion = FillExtrusionLayer(LYR_3D_BUILDINGS, sourceId).apply {
            setSourceLayer("building")
            setMinZoom(14f)
            setProperties(
                PropertyFactory.fillExtrusionColor(if (isDarkStyle) "#1E293B" else "#CBD5E1"),
                PropertyFactory.fillExtrusionOpacity(0.72f),
                PropertyFactory.fillExtrusionHeight(Expression.coalesce(Expression.get("render_height"), Expression.literal(8))),
                PropertyFactory.fillExtrusionBase(Expression.coalesce(Expression.get("render_min_height"), Expression.literal(0)))
            )
        }
        if (style.getLayer(LYR_ROUTE_ALT) != null) style.addLayerBelow(extrusion, LYR_ROUTE_ALT) else style.addLayer(extrusion)
    }
}

private fun updateRoadHierarchyLayer(style: Style, enabled: Boolean) {
    val existing = style.getLayer(LYR_ROAD_HIGHLIGHT)
    if (!enabled) { existing?.setProperties(PropertyFactory.visibility(Property.NONE)); return }
    if (existing != null) { existing.setProperties(PropertyFactory.visibility(Property.VISIBLE)); return }
    val sourceId = style.sources.firstOrNull { it.id.contains("openmaptiles", true) || it.id.contains("planet", true) }?.id ?: return
    runCatching {
        val roadLayer = LineLayer(LYR_ROAD_HIGHLIGHT, sourceId).apply {
            setSourceLayer("transportation")
            setFilter(
                Expression.any(
                    Expression.eq(Expression.get("class"), Expression.literal("motorway")),
                    Expression.eq(Expression.get("class"), Expression.literal("trunk")),
                    Expression.eq(Expression.get("class"), Expression.literal("primary")),
                    Expression.eq(Expression.get("class"), Expression.literal("secondary"))
                )
            )
            setProperties(
                PropertyFactory.lineColor(
                    Expression.match(
                        Expression.get("class"),
                        Expression.literal("motorway"), Expression.color(Color.parseColor("#10B981")),
                        Expression.literal("trunk"), Expression.color(Color.parseColor("#2DD4BF")),
                        Expression.literal("primary"), Expression.color(Color.parseColor("#F59E0B")),
                        Expression.color(Color.parseColor("#60A5FA"))
                    )
                ),
                PropertyFactory.lineWidth(2.6f),
                PropertyFactory.lineOpacity(0.55f)
            )
        }
        if (style.getLayer(LYR_ROUTE_ALT) != null) style.addLayerBelow(roadLayer, LYR_ROUTE_ALT) else style.addLayer(roadLayer)
    }
}
