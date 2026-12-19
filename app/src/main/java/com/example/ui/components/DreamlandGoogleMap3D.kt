package com.example.ui.components

import android.graphics.Color as AndroidColor
import android.util.Log
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.data.model.DreamlandCatalog
import com.example.data.model.DreamlandLocation
import com.example.data.model.RideStatus
import com.example.data.model.ShuttleFleetCar
import com.example.ui.components.vehicle.VehicleColor
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps3d.GoogleMap3D
import com.google.android.gms.maps3d.Map3DView
import com.google.android.gms.maps3d.OnMap3DViewReadyCallback
import com.google.android.gms.maps3d.model.AltitudeMode
import com.google.android.gms.maps3d.model.CollisionBehavior
import com.google.android.gms.maps3d.model.Map3DMode
import com.google.android.gms.maps3d.model.Marker
import com.google.android.gms.maps3d.model.PinConfiguration
import com.google.android.gms.maps3d.model.Polyline
import com.google.android.gms.maps3d.model.camera
import com.google.android.gms.maps3d.model.flyToOptions
import com.google.android.gms.maps3d.model.latLngAltitude
import com.google.android.gms.maps3d.model.markerOptions
import com.google.android.gms.maps3d.model.polylineOptions
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max

private const val TAG_MAPS3D = "DreamlandMap3D"

internal fun isMaps3DApiKeyConfigured(context: android.content.Context? = null): Boolean {
    val metaKey = context?.let { ctx ->
        runCatching {
            val appInfo = ctx.packageManager.getApplicationInfo(
                ctx.packageName,
                android.content.pm.PackageManager.GET_META_DATA
            )
            appInfo.metaData?.getString("com.google.android.geo.maps3d.API_KEY")
        }.getOrNull()
    }
    val candidates = listOf(metaKey.orEmpty(), BuildConfig.MAPS3D_API_KEY, BuildConfig.MAPS_API_KEY)
    return candidates.any { key ->
        key.isNotBlank() &&
            key != "MY_MAPS3D_API_KEY" &&
            key != "MY_MAPS_API_KEY" &&
            !key.startsWith("your_")
    }
}

@Composable
internal fun DreamlandGoogleMap3D(
    pickup: DreamlandLocation,
    destination: DreamlandLocation,
    currentLat: Double,
    currentLng: Double,
    hasLiveGpsFix: Boolean,
    showUserLocation: Boolean,
    routeOptions: List<RouteOption>,
    selectedRouteIndex: Int,
    renderedCars: List<RenderedFleetCar>,
    assignedDriverId: String?,
    activeRideStatus: RideStatus?,
    recenterTrigger: Int,
    onFleetCarTapped: (ShuttleFleetCar) -> Unit,
    onFallbackTo2D: (String) -> Unit,
    modifier: Modifier = Modifier,
    vehicleColor: VehicleColor = VehicleColor.BLUE
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnCarTapped by rememberUpdatedState(onFleetCarTapped)
    val latestOnFallback by rememberUpdatedState(onFallbackTo2D)

    var map3D by remember { mutableStateOf<GoogleMap3D?>(null) }
    var isDestroyed by remember { mutableStateOf(false) }
    var isCreated by remember { mutableStateOf(false) }
    var isInitializing by remember { mutableStateOf(false) }

    val staticMarkers = remember { mutableListOf<Marker>() }
    val carMarkers = remember { mutableMapOf<String, Marker>() }
    val routePolylines = remember { mutableListOf<Polyline>() }

    // Create a single active Map3DView instance with HYBRID mode and keep lifecycle strictly paired
    val map3DView = remember(context) {
        Map3DView(context, Map3DMode.HYBRID)
    }

    DisposableEffect(map3DView, lifecycleOwner) {
        if (!isCreated && !isDestroyed) {
            isCreated = true
            runCatching {
                map3DView.onCreate(null)
            }.onFailure { err ->
                Log.e(TAG_MAPS3D, "Map3DView onCreate failed", err)
                latestOnFallback("تعذر تهيئة Maps 3D (${err.javaClass.simpleName}) — تم التبديل للخريطة ثنائية الأبعاد المائلة.")
                return@DisposableEffect onDispose { isDestroyed = true }
            }
        }

        val callback = object : OnMap3DViewReadyCallback {
            override fun onMap3DViewReady(googleMap3D: GoogleMap3D) {
                isInitializing = false
                if (isDestroyed) return
                runCatching {
                    googleMap3D.setMapMode(Map3DMode.HYBRID)
                    val initialCenter = latLngAltitude {
                        latitude = if (hasLiveGpsFix) currentLat else pickup.latitude.takeIf { it != 0.0 } ?: DreamlandCatalog.DREAMLAND_CENTER_LAT
                        longitude = if (hasLiveGpsFix) currentLng else pickup.longitude.takeIf { it != 0.0 } ?: DreamlandCatalog.DREAMLAND_CENTER_LNG
                        altitude = 0.0
                    }
                    googleMap3D.setCamera(
                        camera {
                            center = initialCenter
                            heading = 0.0
                            tilt = 58.0
                            range = 1250.0
                        }
                    )
                    map3D = googleMap3D
                }.onFailure { err ->
                    Log.e(TAG_MAPS3D, "Failed configuring GoogleMap3D", err)
                    latestOnFallback("فشل ضبط كاميرا Maps 3D (${err.localizedMessage ?: err.javaClass.simpleName}) — تم التبديل للخريطة 2D المائلة.")
                }
            }

            override fun onError(error: Exception) {
                isInitializing = false
                if (isDestroyed) return
                Log.e(TAG_MAPS3D, "Maps 3D SDK error (${error.javaClass.simpleName}): ${error.message}", error)
                val msg = error.message.orEmpty()
                val shortMsg = when {
                    !isMaps3DApiKeyConfigured(context) ->
                        "مفتاح MAPS3D_API_KEY غير مضبوط في Secrets — تم التبديل للخريطة 2D المائلة."
                    msg.contains("key", ignoreCase = true) ||
                        msg.contains("auth", ignoreCase = true) ||
                        msg.contains("denied", ignoreCase = true) ||
                        msg.contains("not enabled", ignoreCase = true) ->
                        "رفض Maps 3D SDK المفتاح أو الخدمة غير مفعّلة في Google Cloud — تم التبديل للخريطة 2D المائلة."
                    else ->
                        "تعذر تحميل Google Maps 3D (${error.javaClass.simpleName}) — تم التبديل للخريطة 2D المائلة."
                }
                latestOnFallback(shortMsg)
            }
        }

        // Request async init once after view attachment to prevent premature Surface or duplicate init errors
        map3DView.post {
            if (isDestroyed || isInitializing || map3D != null) return@post
            if (!isMaps3DApiKeyConfigured(context)) {
                latestOnFallback("مفتاح MAPS3D_API_KEY غير مضبوط في Secrets — تم التبديل للخريطة 2D المائلة.")
                return@post
            }
            isInitializing = true
            runCatching {
                map3DView.getMap3DViewAsync(callback)
            }.onFailure { err ->
                isInitializing = false
                Log.e(TAG_MAPS3D, "getMap3DViewAsync failed", err)
                latestOnFallback("تعذر تشغيل Google Maps 3D (${err.javaClass.simpleName}) — تم التبديل للخريطة 2D المائلة.")
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            if (isDestroyed) return@LifecycleEventObserver
            runCatching {
                when (event) {
                    Lifecycle.Event.ON_START -> map3DView.onStart()
                    Lifecycle.Event.ON_RESUME -> map3DView.onResume()
                    Lifecycle.Event.ON_PAUSE -> map3DView.onPause()
                    Lifecycle.Event.ON_STOP -> map3DView.onStop()
                    Lifecycle.Event.ON_DESTROY -> {
                        if (!isDestroyed) {
                            isDestroyed = true
                            map3DView.onDestroy()
                        }
                    }
                    else -> Unit
                }
            }.onFailure { err ->
                Log.w(TAG_MAPS3D, "Lifecycle event $event error", err)
            }
        }

        val currentState = lifecycleOwner.lifecycle.currentState
        runCatching {
            if (currentState.isAtLeast(Lifecycle.State.STARTED)) map3DView.onStart()
            if (currentState.isAtLeast(Lifecycle.State.RESUMED)) map3DView.onResume()
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            staticMarkers.forEach { runCatching { it.remove() } }
            staticMarkers.clear()
            carMarkers.values.forEach { runCatching { it.remove() } }
            carMarkers.clear()
            routePolylines.forEach { runCatching { it.remove() } }
            routePolylines.clear()
            map3D = null
            if (!isDestroyed) {
                isDestroyed = true
                runCatching {
                    map3DView.onPause()
                    map3DView.onStop()
                    map3DView.onDestroy()
                }
            }
        }
    }

    // Update pickup, destination, and live user markers
    LaunchedEffect(
        map3D,
        pickup.id,
        pickup.latitude,
        pickup.longitude,
        destination.id,
        destination.latitude,
        destination.longitude,
        showUserLocation,
        hasLiveGpsFix,
        currentLat,
        currentLng
    ) {
        val map = map3D ?: return@LaunchedEffect
        staticMarkers.forEach { runCatching { it.remove() } }
        staticMarkers.clear()

        runCatching {
            val pickupPin = PinConfiguration.builder()
                .setBackgroundColor(AndroidColor.parseColor("#2563FF"))
                .setBorderColor(AndroidColor.WHITE)
                .setScale(1.0f)
                .build()

            map.addMarker(
                markerOptions {
                    position = latLngAltitude {
                        latitude = pickup.latitude
                        longitude = pickup.longitude
                        altitude = 0.0
                    }
                    label = "الركوب: ${pickup.name}"
                    altitudeMode = AltitudeMode.CLAMP_TO_GROUND
                    isDrawnWhenOccluded = true
                    collisionBehavior = CollisionBehavior.REQUIRED_AND_HIDES_OPTIONAL
                    setStyle(pickupPin)
                }
            )?.let(staticMarkers::add)

            val destPin = PinConfiguration.builder()
                .setBackgroundColor(AndroidColor.parseColor("#0B1B4D"))
                .setBorderColor(AndroidColor.WHITE)
                .setScale(1.0f)
                .build()

            map.addMarker(
                markerOptions {
                    position = latLngAltitude {
                        latitude = destination.latitude
                        longitude = destination.longitude
                        altitude = 0.0
                    }
                    label = "الوجهة: ${destination.name}"
                    altitudeMode = AltitudeMode.CLAMP_TO_GROUND
                    isDrawnWhenOccluded = true
                    collisionBehavior = CollisionBehavior.REQUIRED_AND_HIDES_OPTIONAL
                    setStyle(destPin)
                }
            )?.let(staticMarkers::add)

            if (showUserLocation && hasLiveGpsFix) {
                val userPin = PinConfiguration.builder()
                    .setBackgroundColor(AndroidColor.parseColor("#16A34A"))
                    .setBorderColor(AndroidColor.WHITE)
                    .setScale(0.9f)
                    .build()

                map.addMarker(
                    markerOptions {
                        position = latLngAltitude {
                            latitude = currentLat
                            longitude = currentLng
                            altitude = 0.0
                        }
                        label = "موقعي"
                        altitudeMode = AltitudeMode.CLAMP_TO_GROUND
                        isDrawnWhenOccluded = true
                        setStyle(userPin)
                    }
                )?.let(staticMarkers::add)
            }
        }
    }

    // Update route polylines in 3D space
    LaunchedEffect(map3D, routeOptions, selectedRouteIndex) {
        val map = map3D ?: return@LaunchedEffect
        routePolylines.forEach { runCatching { it.remove() } }
        routePolylines.clear()

        routeOptions.forEachIndexed { index, option ->
            if (option.points.size < 2) return@forEachIndexed
            val isSelected = index == selectedRouteIndex
            val coords = option.points.map { p ->
                latLngAltitude {
                    latitude = p.latitude
                    longitude = p.longitude
                    altitude = 0.0
                }
            }
            runCatching {
                map.addPolyline(
                    polylineOptions {
                        path = coords
                        strokeColor = if (isSelected) {
                            AndroidColor.parseColor("#2563FF")
                        } else {
                            AndroidColor.parseColor("#94A3B8")
                        }
                        strokeWidth = if (isSelected) 12.0 else 7.0
                        if (isSelected) {
                            outerColor = AndroidColor.WHITE
                            outerWidth = 18.0
                        }
                        altitudeMode = AltitudeMode.CLAMP_TO_GROUND
                        zIndex = if (isSelected) 5 else 2
                        drawsOccludedSegments = true
                    }
                )?.let(routePolylines::add)
            }
        }
    }

    // Update animated fleet car markers smoothly in 3D view
    LaunchedEffect(map3D, renderedCars, vehicleColor) {
        val map = map3D ?: return@LaunchedEffect
        val activeKeys = renderedCars.map { it.key }.toSet()

        val staleKeys = carMarkers.keys.filter { it !in activeKeys }
        staleKeys.forEach { key ->
            runCatching { carMarkers.remove(key)?.remove() }
        }

        renderedCars.forEach { item ->
            val targetPos = latLngAltitude {
                latitude = item.position.latitude
                longitude = item.position.longitude
                altitude = 0.0
            }
            val existing = carMarkers[item.key]
            val carPin = PinConfiguration.builder()
                .setBackgroundColor(vehicleColor.argbInt)
                .setBorderColor(if (item.isAssigned) AndroidColor.WHITE else AndroidColor.parseColor("#E2E8F0"))
                .setScale(if (item.isAssigned) 1.25f else 1.05f)
                .build()
            if (existing != null) {
                runCatching {
                    existing.setPosition(targetPos)
                    existing.setStylePinConfiguration(carPin)
                }
            } else {
                runCatching {
                    map.addMarker(
                        markerOptions {
                            position = targetPos
                            label = if (item.isAssigned) {
                                "شاتل ${item.car.carNumber} (رحلتك)"
                            } else {
                                "شاتل ${item.car.carNumber}"
                            }
                            altitudeMode = AltitudeMode.CLAMP_TO_GROUND
                            isDrawnWhenOccluded = true
                            collisionBehavior = CollisionBehavior.REQUIRED_AND_HIDES_OPTIONAL
                            setStyle(carPin)
                        }
                    )?.let { marker ->
                        marker.setClickListener {
                            latestOnCarTapped(item.car)
                        }
                        carMarkers[item.key] = marker
                    }
                }
            }
        }
    }

    var last3DTrackCenter by remember(assignedDriverId, activeRideStatus) { mutableStateOf<LatLng?>(null) }

    // Smooth camera framing for pickup/destination or active assigned shuttle
    LaunchedEffect(map3D, pickup.id, destination.id, assignedDriverId, activeRideStatus, renderedCars) {
        val map = map3D ?: return@LaunchedEffect
        val assignedCar = renderedCars.firstOrNull { it.key == assignedDriverId || it.isAssigned }
        val activeTracking = activeRideStatus in setOf(RideStatus.ASSIGNED, RideStatus.IN_PROGRESS)
        if (activeTracking && assignedCar != null) {
            val prev = last3DTrackCenter
            if (prev != null && approxDistanceMeters(prev, assignedCar.position) < 20.0) {
                return@LaunchedEffect
            }
            last3DTrackCenter = assignedCar.position
            runCatching {
                map.flyCameraTo(
                    flyToOptions {
                        endCamera = camera {
                            center = latLngAltitude {
                                latitude = assignedCar.position.latitude
                                longitude = assignedCar.position.longitude
                                altitude = 0.0
                            }
                            heading = assignedCar.heading.toDouble()
                            tilt = 60.0
                            range = 950.0
                        }
                        durationInMillis = 900L
                    }
                )
            }
            return@LaunchedEffect
        }

        val p1 = if (activeRideStatus == RideStatus.ASSIGNED && assignedCar != null) {
            assignedCar.position
        } else {
            LatLng(pickup.latitude, pickup.longitude)
        }
        val p2 = if (activeRideStatus == RideStatus.ASSIGNED && assignedCar != null) {
            LatLng(pickup.latitude, pickup.longitude)
        } else {
            LatLng(destination.latitude, destination.longitude)
        }

        val midLat = (p1.latitude + p2.latitude) / 2.0
        val midLng = (p1.longitude + p2.longitude) / 2.0
        val spanMeters = approxDistanceMeters(p1, p2)
        val desiredRange = max(800.0, spanMeters * 1.9).coerceAtMost(4_500.0)

        runCatching {
            map.flyCameraTo(
                flyToOptions {
                    endCamera = camera {
                        center = latLngAltitude {
                            latitude = midLat
                            longitude = midLng
                            altitude = 0.0
                        }
                        heading = assignedCar?.heading?.toDouble() ?: 0.0
                        tilt = 60.0
                        range = desiredRange
                    }
                    durationInMillis = 1_100L
                }
            )
        }
    }

    // Recenter on GPS button trigger
    LaunchedEffect(map3D, recenterTrigger) {
        if (recenterTrigger <= 0) return@LaunchedEffect
        val map = map3D ?: return@LaunchedEffect
        val targetLat = if (hasLiveGpsFix) currentLat else DreamlandCatalog.DREAMLAND_CENTER_LAT
        val targetLng = if (hasLiveGpsFix) currentLng else DreamlandCatalog.DREAMLAND_CENTER_LNG

        runCatching {
            map.flyCameraTo(
                flyToOptions {
                    endCamera = camera {
                        center = latLngAltitude {
                            latitude = targetLat
                            longitude = targetLng
                            altitude = 0.0
                        }
                        heading = 0.0
                        tilt = 60.0
                        range = if (hasLiveGpsFix) 750.0 else 1_300.0
                    }
                    durationInMillis = 850L
                }
            )
        }
    }

    AndroidView(
        factory = { map3DView },
        modifier = modifier
            .fillMaxSize()
            .testTag("interactive_map_3d_canvas")
    )
}

private fun approxDistanceMeters(a: LatLng, b: LatLng): Double {
    val metersPerDegLat = 111_320.0
    val metersPerDegLng = metersPerDegLat * cos(Math.toRadians((a.latitude + b.latitude) / 2.0))
    val dy = (b.latitude - a.latitude) * metersPerDegLat
    val dx = (b.longitude - a.longitude) * metersPerDegLng
    return hypot(dx, dy)
}
