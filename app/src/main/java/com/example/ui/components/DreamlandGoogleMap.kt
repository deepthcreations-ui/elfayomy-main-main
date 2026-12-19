package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AltRoute
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.TurnRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.R
import com.example.data.model.DreamlandCatalog
import com.example.data.model.DreamlandLocation
import com.example.data.model.RideStatus
import com.example.data.model.ShuttleFleetCar
import com.example.ui.theme.BrandBlueBright
import com.example.ui.theme.DarkMapLand
import com.example.ui.theme.DriverOfflineGray
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShuttleTheme
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.components.vehicle.VehicleAssetManager
import com.example.ui.components.vehicle.VehicleAvatarManager
import com.example.ui.components.vehicle.VehicleColor
import com.example.ui.components.vehicle.VehicleMovementController
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.MapsInitializer
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.Dash
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.model.JointType
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.android.gms.maps.model.RoundCap
import com.google.maps.android.compose.CameraMoveStartedReason
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.example.data.location.GeographicService
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polygon
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.math.roundToInt

private val mapsSdkInitialized = AtomicBoolean(false)

private data class MapMarkerBitmaps(
    val car: android.graphics.Bitmap,
    val userAvatar: android.graphics.Bitmap,
    val pickupDot: android.graphics.Bitmap,
    val destDot: android.graphics.Bitmap,
    val landmarkDot: android.graphics.Bitmap,
    val corridorLandmark: android.graphics.Bitmap,
    val chevron: android.graphics.Bitmap,
    val waypoint: android.graphics.Bitmap
)

internal data class RenderedFleetCar(
    val key: String,
    val car: ShuttleFleetCar,
    val position: LatLng,
    val heading: Float,
    val isAssigned: Boolean
)

private fun hasRuntimeLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

private fun isLocationServiceEnabled(context: Context): Boolean {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
    return runCatching {
        lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }.getOrDefault(false)
}

@Composable
fun DreamlandGoogleMap(
    pickup: DreamlandLocation,
    destination: DreamlandLocation,
    currentLat: Double,
    currentLng: Double,
    hasLiveGpsFix: Boolean,
    hasLocationPermission: Boolean,
    fleetCars: List<ShuttleFleetCar>,
    selectedCarNumber: String?,
    assignedDriverId: String?,
    activeRideStatus: RideStatus?,
    recenterTrigger: Int,
    onLandmarkTapped: (DreamlandLocation) -> Unit,
    onFleetCarTapped: (ShuttleFleetCar) -> Unit,
    modifier: Modifier = Modifier,
    is3DMode: Boolean = false,
    showTurnGuidance: Boolean = activeRideStatus in setOf(RideStatus.ASSIGNED, RideStatus.IN_PROGRESS),
    topOverlayPadding: Dp = 64.dp
) {
    val colors = ShuttleTheme.colors
    val isDark = colors.isDark
    val isRobolectric = remember { Build.FINGERPRINT.equals("robolectric", ignoreCase = true) }
    if (isRobolectric) {
        RobolectricMapPreviewFallback(
            pickup = pickup,
            destination = destination,
            fleetCars = fleetCars,
            modifier = modifier
        )
        return
    }

    val context = LocalContext.current
    val darkMapStyleOptions = remember(context) {
        runCatching {
            MapStyleOptions.loadRawResourceStyle(context, R.raw.map_style_dreamland_dark)
        }.getOrNull()
    }
    val mapboxToken = remember(context) { context.getString(R.string.mapbox_access_token) }
    val mapsApiKey = remember { BuildConfig.MAPS_API_KEY }
    val maps3DKeyReady = remember(context) { isMaps3DApiKeyConfigured(context) }
    var maps3DFallbackReason by remember { mutableStateOf<String?>(null) }
    val useRealMaps3D = is3DMode && maps3DKeyReady && maps3DFallbackReason == null
    LaunchedEffect(is3DMode, maps3DKeyReady) {
        if (!is3DMode) {
            maps3DFallbackReason = null
        } else if (!maps3DKeyReady && maps3DFallbackReason == null) {
            maps3DFallbackReason = "مفتاح MAPS3D_API_KEY غير مضبوط في Secrets — يعرض الآن الوضع ثلاثي الأبعاد المائل (2D)."
        }
    }
    var isMapLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(useRealMaps3D) {
        if (useRealMaps3D) {
            isMapLoaded = false
        }
    }

    // 24-direction 3D blue hatchback avatar manager with 96-slot LruCache
    val selectedVehicleColor = VehicleColor.BLUE
    var avatarPrewarmedToken by remember { mutableIntStateOf(0) }
    val vehicleAvatarManager = remember(context) {
        VehicleAvatarManager(
            context = context,
            assetManager = VehicleAssetManager(context, spriteSizePx = 156),
            initialColor = VehicleColor.BLUE
        )
    }
    DisposableEffect(vehicleAvatarManager) {
        onDispose { vehicleAvatarManager.release() }
    }
    LaunchedEffect(vehicleAvatarManager) {
        vehicleAvatarManager.setColor(VehicleColor.BLUE)
        vehicleAvatarManager.prewarmColor(VehicleColor.BLUE)
        avatarPrewarmedToken++
    }

    // Auto-dismissing concise 3D fallback banner (never blocks map permanently)
    var show3DFallbackToast by remember { mutableStateOf(false) }
    LaunchedEffect(maps3DFallbackReason, is3DMode) {
        if (is3DMode && maps3DFallbackReason != null) {
            show3DFallbackToast = true
            delay(4_000L)
            show3DFallbackToast = false
        } else {
            show3DFallbackToast = false
        }
    }

    // Track 10s stale GPS watchdog for active assigned driver
    var isTrackedDriverStale by remember { mutableStateOf(false) }
    var lastDriverUpdateElapsedMs by remember { mutableStateOf(SystemClock.elapsedRealtime()) }

    // Double-check live runtime permission & GPS service state to prevent SecurityExceptions
    var verifiedPermission by remember { mutableStateOf(hasRuntimeLocationPermission(context)) }
    var gpsEnabled by remember { mutableStateOf(isLocationServiceEnabled(context)) }
    LaunchedEffect(hasLocationPermission, recenterTrigger) {
        verifiedPermission = hasRuntimeLocationPermission(context)
        gpsEnabled = isLocationServiceEnabled(context)
    }
    LaunchedEffect(context) {
        while (true) {
            verifiedPermission = hasRuntimeLocationPermission(context)
            gpsEnabled = isLocationServiceEnabled(context)
            delay(5_000L)
        }
    }

    // Yield first frame before attaching MapView SurfaceView so SurfaceSyncGroup finishes promptly
    var isSurfaceReady by remember { mutableStateOf(false) }
    LaunchedEffect(context) {
        withFrameNanos { }
        if (!mapsSdkInitialized.get()) {
            withTimeoutOrNull(450L) {
                suspendCancellableCoroutine { cont ->
                    val started = runCatching {
                        MapsInitializer.initialize(
                            context.applicationContext,
                            MapsInitializer.Renderer.LATEST
                        ) {
                            mapsSdkInitialized.set(true)
                            if (cont.isActive) cont.resume(Unit)
                        }
                    }.isSuccess
                    if (!started && cont.isActive) {
                        cont.resume(Unit)
                    }
                }
            }
            mapsSdkInitialized.set(true)
        }
        isSurfaceReady = true
    }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(
            LatLng(DreamlandCatalog.DREAMLAND_CENTER_LAT, DreamlandCatalog.DREAMLAND_CENTER_LNG),
            14.5f
        )
    }

    val latestFleetCars by rememberUpdatedState(fleetCars)
    var routeOptions by remember { mutableStateOf<List<RouteOption>>(emptyList()) }
    var selectedRouteIndex by remember { mutableIntStateOf(0) }
    var renderedCars by remember { mutableStateOf<List<RenderedFleetCar>>(emptyList()) }
    val renderedPositions = remember { mutableMapOf<String, LatLng>() }
    val renderedHeadings = remember { mutableMapOf<String, Double>() }
    var followDriverCamera by remember(assignedDriverId, activeRideStatus) { mutableStateOf(true) }
    var lastFollowedCamPos by remember(assignedDriverId, activeRideStatus) { mutableStateOf<LatLng?>(null) }

    LaunchedEffect(cameraPositionState.isMoving, cameraPositionState.cameraMoveStartedReason) {
        if (cameraPositionState.isMoving &&
            cameraPositionState.cameraMoveStartedReason == CameraMoveStartedReason.GESTURE
        ) {
            followDriverCamera = false
        }
    }

    // Fetch real road routes with detailed step polylines, traffic segments & turn references
    LaunchedEffect(
        pickup.latitude,
        pickup.longitude,
        destination.latitude,
        destination.longitude,
        selectedCarNumber,
        assignedDriverId,
        activeRideStatus
    ) {
        val activeTracking = activeRideStatus in setOf(RideStatus.ASSIGNED, RideStatus.IN_PROGRESS)
        var lastFetchedOrigin: LatLng? = null
        var lastFetchElapsedMs = 0L
        while (true) {
            val routeCar = latestFleetCars.firstOrNull { it.driverId == assignedDriverId }
            val noLiveDriverRoute = activeTracking && routeCar == null
            val arrived = activeRideStatus == RideStatus.ARRIVED
            if (noLiveDriverRoute || arrived) {
                routeOptions = emptyList()
                selectedRouteIndex = 0
                lastFetchedOrigin = null
            } else {
                val routeToPickup = activeRideStatus == RideStatus.ASSIGNED
                val originLat = if (activeTracking) routeCar!!.latitude else pickup.latitude
                val originLng = if (activeTracking) routeCar!!.longitude else pickup.longitude
                val currentOrigin = LatLng(originLat, originLng)
                val movedSinceLastFetchMeters = lastFetchedOrigin?.let {
                    VehicleMovementController.haversineMeters(it, currentOrigin)
                } ?: Double.MAX_VALUE
                val nowElapsed = SystemClock.elapsedRealtime()
                val shouldFetch = !activeTracking ||
                    routeOptions.isEmpty() ||
                    lastFetchedOrigin == null ||
                    movedSinceLastFetchMeters >= 80.0 ||
                    (nowElapsed - lastFetchElapsedMs) >= 20_000L

                if (shouldFetch) {
                    val destLat = if (routeToPickup) pickup.latitude else destination.latitude
                    val destLng = if (routeToPickup) pickup.longitude else destination.longitude
                    val fetched = withContext(Dispatchers.IO) {
                        fetchAlternativeRoadRoutes(
                            originLat = originLat,
                            originLng = originLng,
                            destLat = destLat,
                            destLng = destLng,
                            googleMapsApiKey = mapsApiKey,
                            mapboxToken = mapboxToken
                        )
                    }
                    routeOptions = fetched
                    lastFetchedOrigin = currentOrigin
                    lastFetchElapsedMs = nowElapsed
                    if (selectedRouteIndex !in fetched.indices) {
                        selectedRouteIndex = 0
                    }
                }
            }
            if (!activeTracking) return@LaunchedEffect
            delay(2_000L)
        }
    }

    val selectedRoute = routeOptions.getOrNull(selectedRouteIndex)
    val fastestRoute = routeOptions.firstOrNull()
    val directionArrows = remember(selectedRoute) {
        selectedRoute?.let { sampleDirectionArrows(it.points, spacingMeters = 320.0, maxArrows = 6) }
            ?: emptyList()
    }
    val corridorLandmarks = remember(selectedRoute, pickup.id, destination.id) {
        selectedRoute?.let {
            findCorridorLandmarks(
                points = it.points,
                excludeIds = setOf(pickup.id, destination.id),
                maxDistanceMeters = 200.0,
                maxCount = 2
            )
        } ?: emptyList()
    }
    val corridorLandmarkIds = remember(corridorLandmarks) {
        corridorLandmarks.map { it.id }.toSet()
    }
    val showAllCatalogPins by remember {
        derivedStateOf { cameraPositionState.position.zoom >= 15.8f }
    }

    // Smoothly animate live shuttle cars using spherical bearing, 0.6m stationary stop & 1.8° flicker deadband
    LaunchedEffect(fleetCars, assignedDriverId, activeRideStatus) {
        val followAssignedDriver = assignedDriverId != null && activeRideStatus in setOf(
            RideStatus.ASSIGNED, RideStatus.ARRIVED, RideStatus.IN_PROGRESS
        )
        val visibleCars = if (followAssignedDriver) {
            fleetCars.filter { it.driverId == assignedDriverId }
        } else {
            fleetCars.filter { it.isAvailable }
        }
        if (visibleCars.isEmpty()) {
            renderedCars = emptyList()
            renderedPositions.clear()
            renderedHeadings.clear()
            isTrackedDriverStale = false
            return@LaunchedEffect
        }

        lastDriverUpdateElapsedMs = SystemClock.elapsedRealtime()
        isTrackedDriverStale = false

        val hadPrevious = visibleCars.any { renderedPositions.containsKey(it.driverId ?: it.carNumber) }
        val starts = visibleCars.associate { car ->
            val key = car.driverId ?: car.carNumber
            key to (renderedPositions[key] ?: LatLng(car.latitude, car.longitude))
        }
        val targets = visibleCars.associate { car ->
            val key = car.driverId ?: car.carNumber
            val prevPos = starts.getValue(key)
            val nextPos = LatLng(car.latitude, car.longitude)
            val movedMeters = VehicleMovementController.haversineMeters(prevPos, nextPos)
            val prevHeading = renderedHeadings[key] ?: VehicleMovementController.normalizeHeading(car.heading.toDouble())
            val candidateBearing = if (movedMeters >= VehicleMovementController.STATIONARY_THRESHOLD_METERS) {
                if (car.heading != 0f) {
                    VehicleMovementController.normalizeHeading(car.heading.toDouble())
                } else {
                    VehicleMovementController.sphericalBearingDeg(prevPos, nextPos)
                }
            } else {
                prevHeading
            }
            val delta = VehicleMovementController.shortestAngleDelta(prevHeading, candidateBearing)
            val dampedTarget = if (kotlin.math.abs(delta) < VehicleMovementController.HEADING_DEADBAND_DEG) {
                prevHeading
            } else {
                VehicleMovementController.normalizeHeading(candidateBearing)
            }
            key to (if (movedMeters < VehicleMovementController.STATIONARY_THRESHOLD_METERS) prevPos else nextPos)
                .let { Pair(it, dampedTarget) }
        }
        val startHeadings = visibleCars.associate { car ->
            val key = car.driverId ?: car.carNumber
            key to (renderedHeadings[key] ?: targets.getValue(key).second)
        }

        val startedAt = SystemClock.elapsedRealtime()
        val durationMs = if (hadPrevious) 1_200L else 0L
        do {
            val progress = if (durationMs == 0L) 1f else {
                ((SystemClock.elapsedRealtime() - startedAt).toFloat() / durationMs).coerceIn(0f, 1f)
            }
            val eased = progress * progress * (3f - 2f * progress)
            renderedCars = visibleCars.map { car ->
                val key = car.driverId ?: car.carNumber
                val start = starts.getValue(key)
                val (targetPos, targetH) = targets.getValue(key)
                val lat = start.latitude + (targetPos.latitude - start.latitude) * eased
                val lng = start.longitude + (targetPos.longitude - start.longitude) * eased
                val pos = LatLng(lat, lng)
                renderedPositions[key] = pos

                val startH = startHeadings.getValue(key)
                val deltaH = VehicleMovementController.shortestAngleDelta(startH, targetH)
                val heading = VehicleMovementController.normalizeHeading(startH + deltaH * eased)
                renderedHeadings[key] = heading

                RenderedFleetCar(
                    key = key,
                    car = car,
                    position = pos,
                    heading = heading.toFloat(),
                    isAssigned = car.driverId == assignedDriverId
                )
            }
            if (progress < 1f) delay(32L)
        } while (progress < 1f)
    }

    // 10s stale GPS watchdog for active ride tracking
    LaunchedEffect(assignedDriverId, activeRideStatus, lastDriverUpdateElapsedMs) {
        val tracking = assignedDriverId != null && activeRideStatus in setOf(
            RideStatus.ASSIGNED, RideStatus.IN_PROGRESS
        )
        if (!tracking) {
            isTrackedDriverStale = false
            return@LaunchedEffect
        }
        delay(VehicleMovementController.STALE_SIGNAL_TIMEOUT_MS)
        if (SystemClock.elapsedRealtime() - lastDriverUpdateElapsedMs >= VehicleMovementController.STALE_SIGNAL_TIMEOUT_MS) {
            isTrackedDriverStale = true
        }
    }

    // Fit assigned shuttle + next stop when active ride starts
    LaunchedEffect(isMapLoaded, assignedDriverId, activeRideStatus) {
        if (!isMapLoaded) return@LaunchedEffect
        if (activeRideStatus !in setOf(RideStatus.ASSIGNED, RideStatus.IN_PROGRESS)) return@LaunchedEffect
        repeat(8) {
            val car = latestFleetCars.firstOrNull { it.driverId == assignedDriverId }
            if (car != null) {
                val target = if (activeRideStatus == RideStatus.ASSIGNED) {
                    LatLng(pickup.latitude, pickup.longitude)
                } else {
                    LatLng(destination.latitude, destination.longitude)
                }
                val bounds = LatLngBounds.builder()
                    .include(LatLng(car.latitude, car.longitude))
                    .include(target)
                    .build()
                runCatching {
                    cameraPositionState.animate(CameraUpdateFactory.newLatLngBounds(bounds, 140), 600)
                }
                return@LaunchedEffect
            }
            delay(1_500L)
        }
    }

    // Fit pickup & destination whenever selection changes
    LaunchedEffect(isMapLoaded, pickup.id, destination.id) {
        if (!isMapLoaded) return@LaunchedEffect
        if (pickup.latitude != destination.latitude || pickup.longitude != destination.longitude) {
            val bounds = LatLngBounds.builder()
                .include(LatLng(pickup.latitude, pickup.longitude))
                .include(LatLng(destination.latitude, destination.longitude))
                .build()
            runCatching {
                cameraPositionState.animate(CameraUpdateFactory.newLatLngBounds(bounds, 140), 600)
            }
        }
    }

    // Fit selected alternative route when user taps another route option
    LaunchedEffect(isMapLoaded, selectedRouteIndex, routeOptions) {
        if (!isMapLoaded) return@LaunchedEffect
        val active = routeOptions.getOrNull(selectedRouteIndex) ?: return@LaunchedEffect
        if (active.points.size >= 2 && routeOptions.size > 1) {
            val builder = LatLngBounds.builder()
            active.points.forEach(builder::include)
            runCatching {
                cameraPositionState.animate(CameraUpdateFactory.newLatLngBounds(builder.build(), 155), 500)
            }
        }
    }

    // Toggle smooth 2D / 3D perspective camera tilt
    var appliedInitial3D by remember { mutableStateOf(false) }
    LaunchedEffect(isMapLoaded, is3DMode) {
        if (!isMapLoaded) return@LaunchedEffect
        if (!appliedInitial3D && !is3DMode) {
            appliedInitial3D = true
            return@LaunchedEffect
        }
        appliedInitial3D = true
        val current = cameraPositionState.position
        val updated = if (is3DMode) {
            CameraPosition.Builder(current)
                .tilt(52f)
                .zoom(maxOf(current.zoom, 16.2f))
                .build()
        } else {
            CameraPosition.Builder(current)
                .tilt(0f)
                .bearing(0f)
                .zoom(minOf(current.zoom, 15.2f))
                .build()
        }
        runCatching {
            cameraPositionState.animate(CameraUpdateFactory.newCameraPosition(updated), 550)
        }
    }

    // Smoothly follow assigned shuttle during active trip while yielding to user gestures
    LaunchedEffect(isMapLoaded, fleetCars, followDriverCamera, activeRideStatus, assignedDriverId) {
        if (!isMapLoaded || !followDriverCamera) return@LaunchedEffect
        if (activeRideStatus !in setOf(RideStatus.ASSIGNED, RideStatus.IN_PROGRESS)) return@LaunchedEffect
        val driverCar = fleetCars.firstOrNull { it.driverId == assignedDriverId } ?: return@LaunchedEffect
        val targetLatLng = LatLng(driverCar.latitude, driverCar.longitude)
        val prevCam = lastFollowedCamPos
        val movedMeters = prevCam?.let { VehicleMovementController.haversineMeters(it, targetLatLng) } ?: Double.MAX_VALUE
        if (prevCam != null && movedMeters < 15.0) return@LaunchedEffect
        lastFollowedCamPos = targetLatLng
        val currentCam = cameraPositionState.position
        val desiredPos = CameraPosition.Builder(currentCam)
            .target(targetLatLng)
            .zoom(maxOf(currentCam.zoom, 15.8f))
            .tilt(if (is3DMode) 52f else currentCam.tilt)
            .build()
        runCatching {
            cameraPositionState.animate(CameraUpdateFactory.newCameraPosition(desiredPos), 750)
        }
    }

    // Recenter on GPS button trigger
    LaunchedEffect(isMapLoaded, recenterTrigger, hasLiveGpsFix) {
        if (!isMapLoaded || recenterTrigger <= 0) return@LaunchedEffect
        followDriverCamera = true
        val assignedCar = if (activeRideStatus in setOf(RideStatus.ASSIGNED, RideStatus.ARRIVED, RideStatus.IN_PROGRESS)) {
            latestFleetCars.firstOrNull { it.driverId == assignedDriverId }
        } else null
        val target = when {
            assignedCar != null -> LatLng(assignedCar.latitude, assignedCar.longitude)
            hasLiveGpsFix -> LatLng(currentLat, currentLng)
            else -> LatLng(DreamlandCatalog.DREAMLAND_CENTER_LAT, DreamlandCatalog.DREAMLAND_CENTER_LNG)
        }
        val zoom = when {
            is3DMode -> 16.6f
            assignedCar != null -> 16.0f
            hasLiveGpsFix -> 16.0f
            else -> 14.5f
        }
        val pos = CameraPosition.Builder()
            .target(target)
            .zoom(zoom)
            .tilt(if (is3DMode) 52f else 0f)
            .build()
        runCatching {
            cameraPositionState.animate(CameraUpdateFactory.newCameraPosition(pos), 550)
        }
    }

    val safeMyLocationEnabled = verifiedPermission && hasLocationPermission
    val mapProperties = remember(safeMyLocationEnabled, is3DMode, isDark, darkMapStyleOptions) {
        MapProperties(
            mapType = MapType.NORMAL,
            mapStyleOptions = if (isDark) darkMapStyleOptions else null,
            isBuildingEnabled = is3DMode,
            isMyLocationEnabled = safeMyLocationEnabled,
            isTrafficEnabled = true,
            minZoomPreference = 11.5f,
            maxZoomPreference = 20f
        )
    }
    val mapUiSettings = remember {
        MapUiSettings(
            compassEnabled = false,
            zoomControlsEnabled = false,
            myLocationButtonEnabled = false,
            mapToolbarEnabled = false,
            rotationGesturesEnabled = true,
            tiltGesturesEnabled = true
        )
    }

    var markerBitmaps by remember { mutableStateOf<MapMarkerBitmaps?>(null) }
    LaunchedEffect(isDark, context) {
        markerBitmaps = withContext(Dispatchers.Default) {
            MapMarkerBitmaps(
                car = load3DCarBitmap(context),
                userAvatar = createUserAvatarBitmap(),
                pickupDot = createDotPinBitmap(if (isDark) "#4D8BFF" else "#2563FF", 44),
                destDot = createDotPinBitmap("#0B1B4D", 44),
                landmarkDot = createDotPinBitmap(if (isDark) "#4D8BFF" else "#2563FF", 22),
                corridorLandmark = createDotPinBitmap("#16A34A", 30),
                chevron = createRouteChevronBitmap(),
                waypoint = createWaypointPinBitmap()
            )
        }
    }
    val dashedPattern = remember { listOf(Dash(22f), Gap(14f)) }
    val mapOptionsFactory = remember(isDark) {
        { GoogleMapOptions().backgroundColor(if (isDark) 0xFF0B1226.toInt() else 0xFFF4F7FD.toInt()) }
    }

    Box(modifier = modifier.fillMaxSize().background(colors.mapLand)) {
        androidx.compose.animation.Crossfade(
            targetState = useRealMaps3D,
            animationSpec = androidx.compose.animation.core.tween(320),
            label = "map_2d_3d_transition"
        ) { showReal3D ->
        if (showReal3D) {
            DreamlandGoogleMap3D(
                pickup = pickup,
                destination = destination,
                currentLat = currentLat,
                currentLng = currentLng,
                hasLiveGpsFix = hasLiveGpsFix,
                showUserLocation = safeMyLocationEnabled,
                routeOptions = routeOptions,
                selectedRouteIndex = selectedRouteIndex,
                renderedCars = renderedCars,
                assignedDriverId = assignedDriverId,
                activeRideStatus = activeRideStatus,
                recenterTrigger = recenterTrigger,
                onFleetCarTapped = onFleetCarTapped,
                onFallbackTo2D = { reason -> maps3DFallbackReason = reason },
                modifier = Modifier.fillMaxSize(),
                vehicleColor = selectedVehicleColor
            )
        } else if (isSurfaceReady) {
        GoogleMap(
            modifier = Modifier
                .fillMaxSize()
                .testTag("interactive_map_canvas"),
            cameraPositionState = cameraPositionState,
            properties = mapProperties,
            uiSettings = mapUiSettings,
            googleMapOptionsFactory = mapOptionsFactory,
            onMapLoaded = { isMapLoaded = true }
        ) {
            val carIcon = remember(isMapLoaded, markerBitmaps) {
                if (!isMapLoaded) null else markerBitmaps?.car?.let {
                    runCatching { BitmapDescriptorFactory.fromBitmap(it) }.getOrNull()
                }
            }
            val userAvatarIcon = remember(isMapLoaded, markerBitmaps) {
                if (!isMapLoaded) null else markerBitmaps?.userAvatar?.let {
                    runCatching { BitmapDescriptorFactory.fromBitmap(it) }.getOrNull()
                }
            }
            val pickupIcon = remember(isMapLoaded, markerBitmaps) {
                if (!isMapLoaded) null else markerBitmaps?.pickupDot?.let {
                    runCatching { BitmapDescriptorFactory.fromBitmap(it) }.getOrNull()
                }
            }
            val destIcon = remember(isMapLoaded, markerBitmaps) {
                if (!isMapLoaded) null else markerBitmaps?.destDot?.let {
                    runCatching { BitmapDescriptorFactory.fromBitmap(it) }.getOrNull()
                }
            }
            val landmarkIcon = remember(isMapLoaded, markerBitmaps) {
                if (!isMapLoaded) null else markerBitmaps?.landmarkDot?.let {
                    runCatching { BitmapDescriptorFactory.fromBitmap(it) }.getOrNull()
                }
            }
            val corridorIcon = remember(isMapLoaded, markerBitmaps) {
                if (!isMapLoaded) null else markerBitmaps?.corridorLandmark?.let {
                    runCatching { BitmapDescriptorFactory.fromBitmap(it) }.getOrNull()
                }
            }
            val chevronIcon = remember(isMapLoaded, markerBitmaps) {
                if (!isMapLoaded) null else markerBitmaps?.chevron?.let {
                    runCatching { BitmapDescriptorFactory.fromBitmap(it) }.getOrNull()
                }
            }
            val waypointIcon = remember(isMapLoaded, markerBitmaps) {
                if (!isMapLoaded) null else markerBitmaps?.waypoint?.let {
                    runCatching { BitmapDescriptorFactory.fromBitmap(it) }.getOrNull()
                }
            }

            // Optional operational boundary & restricted zones overlay from GeographicService
            val activeBoundary = GeographicService.getActiveConfig()
            if (activeBoundary.showOnMap && activeBoundary.points.size >= 3) {
                val boundaryLatLngs = remember(activeBoundary.points, activeBoundary.updatedAtMillis) {
                    activeBoundary.points.map { LatLng(it.latitude, it.longitude) }
                }
                Polygon(
                    points = boundaryLatLngs,
                    fillColor = PrimaryBlue.copy(alpha = if (isDark) 0.14f else 0.08f),
                    strokeColor = if (isDark) BrandBlueBright else PrimaryBlue,
                    strokeWidth = 5f,
                    zIndex = 0.2f
                )
                activeBoundary.restrictedZones.forEach { restricted ->
                    if (restricted.points.size >= 3) {
                        Polygon(
                            points = restricted.points.map { LatLng(it.latitude, it.longitude) },
                            fillColor = EmergencyRed.copy(alpha = 0.18f),
                            strokeColor = EmergencyRed,
                            strokeWidth = 4f,
                            zIndex = 0.3f
                        )
                    }
                }
            }

            // Alternative routes underneath as clickable dashed paths
            routeOptions.forEachIndexed { index, option ->
                if (index != selectedRouteIndex && option.points.size >= 2) {
                    Polyline(
                        points = option.points,
                        color = if (isDark) Color(0xFF64748B).copy(alpha = 0.85f) else DriverOfflineGray.copy(alpha = 0.85f),
                        width = 11f,
                        pattern = dashedPattern,
                        startCap = RoundCap(),
                        endCap = RoundCap(),
                        jointType = JointType.ROUND,
                        clickable = true,
                        zIndex = 0.8f,
                        onClick = { selectedRouteIndex = index }
                    )
                }
            }

            // Active route: outer glow + contrast casing + traffic-colored step segments
            if (selectedRoute != null && selectedRoute.points.size >= 2) {
                Polyline(
                    points = selectedRoute.points,
                    color = if (isDark) BrandBlueBright.copy(alpha = 0.34f) else PrimaryBlue.copy(alpha = 0.24f),
                    width = 28f,
                    startCap = RoundCap(),
                    endCap = RoundCap(),
                    jointType = JointType.ROUND,
                    zIndex = 1.2f
                )
                Polyline(
                    points = selectedRoute.points,
                    color = if (isDark) DarkMapLand else PureWhite,
                    width = 18f,
                    startCap = RoundCap(),
                    endCap = RoundCap(),
                    jointType = JointType.ROUND,
                    zIndex = 1.5f
                )

                val smoothRouteColor = if (isDark) BrandBlueBright else PrimaryBlue
                val moderateTrafficColor = if (isDark) colors.warningAccent else WarningAmber
                val heavyTrafficColor = if (isDark) colors.errorAccent else EmergencyRed

                if (selectedRoute.segments.isNotEmpty()) {
                    selectedRoute.segments.forEach { segment ->
                        if (segment.points.size >= 2) {
                            val segmentColor = when (segment.trafficLevel) {
                                TrafficLevel.SMOOTH -> smoothRouteColor
                                TrafficLevel.MODERATE -> moderateTrafficColor
                                TrafficLevel.HEAVY -> heavyTrafficColor
                            }
                            Polyline(
                                points = segment.points,
                                color = segmentColor,
                                width = 11f,
                                startCap = RoundCap(),
                                endCap = RoundCap(),
                                jointType = JointType.ROUND,
                                zIndex = when (segment.trafficLevel) {
                                    TrafficLevel.HEAVY -> 2.2f
                                    TrafficLevel.MODERATE -> 2.1f
                                    TrafficLevel.SMOOTH -> 2.0f
                                }
                            )
                        }
                    }
                } else {
                    Polyline(
                        points = selectedRoute.points,
                        color = smoothRouteColor,
                        width = 11f,
                        startCap = RoundCap(),
                        endCap = RoundCap(),
                        jointType = JointType.ROUND,
                        zIndex = 2.0f
                    )
                }

                // Directional chevrons along the polyline heading
                if (chevronIcon != null) {
                    directionArrows.forEachIndexed { idx, arrow ->
                        val arrowState = remember(selectedRouteIndex, idx, arrow.position) {
                            MarkerState(position = arrow.position)
                        }
                        Marker(
                            state = arrowState,
                            icon = chevronIcon,
                            rotation = arrow.bearing,
                            flat = true,
                            anchor = Offset(0.5f, 0.5f),
                            zIndex = 2.4f
                        )
                    }
                }

                // Major turn/junction reference checkpoints along the route (active navigation only)
                if (showTurnGuidance && waypointIcon != null) {
                    selectedRoute.majorWaypoints.forEachIndexed { idx, wp ->
                        val wpState = remember(selectedRouteIndex, idx, wp.position) {
                            MarkerState(position = wp.position)
                        }
                        Marker(
                            state = wpState,
                            title = wp.instruction,
                            snippet = if (wp.distanceMeters >= 20.0) {
                                "تابع لمسافة ${formatDistanceArabic(wp.distanceMeters)}"
                            } else null,
                            icon = waypointIcon,
                            anchor = Offset(0.5f, 0.5f),
                            zIndex = 2.6f
                        )
                    }
                }
            }

            // Show corridor landmarks + neighborhood pins only when zoomed in and custom icon is ready
            DreamlandCatalog.places.forEach { place ->
                if (place.id == pickup.id || place.id == destination.id) return@forEach
                val isOnRouteCorridor = place.id in corridorLandmarkIds
                if (!isOnRouteCorridor && !showAllCatalogPins) return@forEach
                val placeIcon = if (isOnRouteCorridor) corridorIcon else landmarkIcon
                if (placeIcon != null) {
                    Marker(
                        state = remember(place.id) {
                            MarkerState(position = LatLng(place.latitude, place.longitude))
                        },
                        title = if (isOnRouteCorridor) "معلم على المسار: ${place.name}" else place.name,
                        icon = placeIcon,
                        anchor = Offset(0.5f, 0.5f),
                        zIndex = if (isOnRouteCorridor) 2.5f else 0.5f,
                        onClick = {
                            onLandmarkTapped(place)
                            false
                        }
                    )
                }
            }

            // Pickup & Destination markers (skip while icon is null to prevent default red Google pins)
            if (pickupIcon != null) {
                Marker(
                    state = remember(pickup.id, pickup.latitude, pickup.longitude) {
                        MarkerState(position = LatLng(pickup.latitude, pickup.longitude))
                    },
                    title = "نقطة الركوب: ${pickup.name}",
                    icon = pickupIcon,
                    anchor = Offset(0.5f, 0.5f),
                    zIndex = 3f
                )
            }
            if (destIcon != null) {
                Marker(
                    state = remember(destination.id, destination.latitude, destination.longitude) {
                        MarkerState(position = LatLng(destination.latitude, destination.longitude))
                    },
                    title = "الوجهة: ${destination.name}",
                    icon = destIcon,
                    anchor = Offset(0.5f, 0.5f),
                    zIndex = 3f
                )
            }

            // Custom user avatar pin when live GPS is available
            if (safeMyLocationEnabled && hasLiveGpsFix && userAvatarIcon != null) {
                Marker(
                    state = remember(currentLat, currentLng) {
                        MarkerState(position = LatLng(currentLat, currentLng))
                    },
                    title = "موقعي الحالي",
                    icon = userAvatarIcon,
                    anchor = Offset(0.5f, 1.0f),
                    zIndex = 4f
                )
            }

            // Animated live fleet cars with 24-direction 3D orthographic sprite avatars
            renderedCars.forEach { item ->
                if (item.isAssigned) {
                    Circle(
                        center = item.position,
                        radius = 45.0,
                        fillColor = selectedVehicleColor.composeColor.copy(alpha = if (isDark) 0.24f else 0.16f),
                        strokeColor = if (isDark) selectedVehicleColor.composeColor else PureWhite,
                        strokeWidth = 4f,
                        zIndex = 2.5f
                    )
                }
                val markerState = remember(item.key) { MarkerState(position = item.position) }
                LaunchedEffect(item.position) {
                    markerState.position = item.position
                }
                val dirIndex = VehicleAvatarManager.directionIndexForHeading(item.heading.toDouble())
                val directionalIcon = remember(isMapLoaded, selectedVehicleColor, dirIndex, avatarPrewarmedToken) {
                    if (!isMapLoaded) {
                        carIcon
                    } else {
                        vehicleAvatarManager.getDescriptor(selectedVehicleColor, item.heading.toDouble())
                            ?: carIcon
                    }
                }
                if (directionalIcon != null) {
                    Marker(
                        state = markerState,
                        title = "شاتل ${item.car.carNumber}",
                        snippet = if (isTrackedDriverStale && item.isAssigned) "إشارة GPS متوقفة مؤقتاً" else null,
                        icon = directionalIcon,
                        rotation = 0f,
                        flat = false,
                        anchor = Offset(0.5f, 0.5f),
                        zIndex = if (item.isAssigned) 5f else 4f,
                        onClick = {
                            onFleetCarTapped(item.car)
                            true
                        }
                    )
                }
            }
        }
        }
        }

        // Top floating overlay: permission/GPS banner & concise route alternatives (turn guidance only during active ride)
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = topOverlayPadding, start = 16.dp, end = 16.dp)
        ) {
            if (!verifiedPermission || !gpsEnabled) {
                LocationGuidanceBanner(
                    permissionDenied = !verifiedPermission,
                    onActionClick = {
                        val intent = if (!verifiedPermission) {
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                        } else {
                            Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                        }
                        runCatching { context.startActivity(intent) }
                    }
                )
            }

            if (show3DFallbackToast && maps3DFallbackReason != null) {
                Maps3DFallbackNoticeBanner(
                    text = maps3DFallbackReason.orEmpty(),
                    onDismiss = { show3DFallbackToast = false }
                )
            }

            if (isTrackedDriverStale) {
                Maps3DFallbackNoticeBanner(
                    text = "توقفت إشارة موقع السائق مؤقتاً — آخر موقع معروف معروض.",
                    onDismiss = { isTrackedDriverStale = false }
                )
            }

            if (routeOptions.size > 1) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    itemsIndexed(routeOptions) { index, option ->
                        val isSelected = index == selectedRouteIndex
                        RouteOptionChip(
                            option = option,
                            isSelected = isSelected,
                            index = index,
                            onClick = { selectedRouteIndex = index }
                        )
                    }
                }
            } else if (showTurnGuidance && selectedRoute != null) {
                SingleRouteChip(option = selectedRoute)
            }

            // Smart traffic-avoidance switch banner if user is viewing a slower route
            if (
                selectedRouteIndex > 0 &&
                fastestRoute != null &&
                selectedRoute != null &&
                (selectedRoute.effectiveDurationSeconds - fastestRoute.effectiveDurationSeconds) >= 60.0
            ) {
                val savedMin = ((selectedRoute.effectiveDurationSeconds - fastestRoute.effectiveDurationSeconds) / 60.0)
                    .roundToInt()
                    .coerceAtLeast(1)
                SmartAvoidanceBanner(
                    text = "يوجد مسار أسرع يوفر $savedMin د ويتجنب الزحام",
                    onSwitchClick = { selectedRouteIndex = 0 }
                )
            }

            // Detailed turn maneuver & landmarks only during active navigation (keeps idle map clean)
            if (showTurnGuidance) {
                val nextWaypoint = selectedRoute?.nextGuidanceWaypoint
                if (nextWaypoint != null || corridorLandmarks.isNotEmpty()) {
                    RouteReferenceCard(
                        nextWaypoint = nextWaypoint,
                        corridorLandmarks = corridorLandmarks,
                        hasTrafficSegments = selectedRoute?.hasHeavySegments == true || selectedRoute?.hasModerateSegments == true
                    )
                }
            }
        }
    }
}

@Composable
private fun LocationGuidanceBanner(
    permissionDenied: Boolean,
    onActionClick: () -> Unit
) {
    val colors = ShuttleTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (permissionDenied) colors.errorSoft else colors.warningSoft,
        border = BorderStroke(
            1.dp,
            if (permissionDenied) colors.errorAccent.copy(alpha = 0.45f) else colors.warningAccent.copy(alpha = 0.45f)
        ),
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.LocationOff,
                contentDescription = "حالة الموقع",
                tint = if (permissionDenied) colors.errorAccent else colors.warningAccent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (permissionDenied) {
                    "إذن الموقع مرفوض — فعّله لتظهر موقعك ومسارك بدقة."
                } else {
                    "خدمة GPS مغلقة — شغّل الموقع لتحديد مكانك مباشرةً."
                },
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = PrimaryBlue,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onActionClick)
                    .testTag("location_settings_button")
            ) {
                Text(
                    text = if (permissionDenied) "الإعدادات" else "تشغيل GPS",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = PureWhite,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun Maps3DFallbackNoticeBanner(
    text: String,
    onDismiss: (() -> Unit)? = null
) {
    val colors = ShuttleTheme.colors
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = colors.cardSurface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, colors.blueBorder),
        shadowElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("maps_3d_fallback_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Place,
                contentDescription = "حالة الخريطة ثلاثية الأبعاد",
                tint = colors.accentBlue,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = colors.headingInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (onDismiss != null) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "إغلاق التنبيه",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RouteOptionChip(
    option: RouteOption,
    isSelected: Boolean,
    index: Int,
    onClick: () -> Unit
) {
    val colors = ShuttleTheme.colors
    val badgeDotColor = when (option.trafficBadge) {
        "مزدحم" -> colors.errorAccent
        "زحمة خفيفة" -> colors.warningAccent
        "سلس" -> colors.successAccent
        else -> if (isSelected) PureWhite else colors.accentBlue
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("route_option_chip_$index")
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (isSelected) PrimaryBlue else colors.cardSurface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, if (isSelected) PrimaryBlue else colors.blueBorder),
            shadowElevation = if (isSelected) 3.dp else 1.dp
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = if (option.isSmartAvoidance) Icons.AutoMirrored.Outlined.AltRoute else Icons.Outlined.Route,
                    contentDescription = null,
                    tint = if (isSelected) PureWhite else colors.accentBlue,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${option.label} • ${option.durationMinText}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isSelected) PureWhite else colors.headingInk
                )
                option.trafficBadge?.let { badge ->
                    Spacer(modifier = Modifier.width(4.dp))
                    Surface(
                        shape = CircleShape,
                        color = badgeDotColor,
                        modifier = Modifier.size(6.dp)
                    ) {}
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) PureWhite.copy(alpha = 0.92f) else colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun SingleRouteChip(option: RouteOption) {
    val colors = ShuttleTheme.colors
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = colors.blueTintSoft.copy(alpha = 0.95f),
        border = BorderStroke(1.dp, colors.blueBorder),
        shadowElevation = 2.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Route,
                contentDescription = null,
                tint = colors.accentBlue,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = buildString {
                    append("${option.durationMinText} (")
                    append(option.distanceKmText)
                    append(")")
                    option.trafficBadge?.let {
                        append(" • ")
                        append(it)
                    }
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.headingInk
            )
        }
    }
}

@Composable
private fun SmartAvoidanceBanner(
    text: String,
    onSwitchClick: () -> Unit
) {
    val colors = ShuttleTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.successSoft,
        border = BorderStroke(1.dp, colors.successAccent.copy(alpha = 0.38f)),
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.AltRoute,
                contentDescription = "توجيه ذكي",
                tint = colors.successAccent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = SuccessGreen,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onSwitchClick)
                    .testTag("switch_fastest_route_button")
            ) {
                Text(
                    text = "تحويل",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = PureWhite,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun RouteReferenceCard(
    nextWaypoint: RouteWaypoint?,
    corridorLandmarks: List<DreamlandLocation>,
    hasTrafficSegments: Boolean
) {
    val colors = ShuttleTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.cardSurface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, colors.blueBorder),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (nextWaypoint != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.TurnRight,
                        contentDescription = "التوجيه التالي",
                        tint = colors.accentBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = buildString {
                            append(nextWaypoint.instruction)
                            if (nextWaypoint.distanceMeters >= 20.0) {
                                append(" • ")
                                append(formatDistanceArabic(nextWaypoint.distanceMeters))
                            }
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (corridorLandmarks.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Place,
                        contentDescription = "نقاط مرجعية",
                        tint = colors.successAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "يمر بجانب: " + corridorLandmarks.joinToString(" ← ") { shortLandmarkName(it.name) },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (hasTrafficSegments) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrafficLegendDot(color = colors.accentBlue, label = "سلس")
                    TrafficLegendDot(color = colors.warningAccent, label = "متوسط")
                    TrafficLegendDot(color = colors.errorAccent, label = "مزدحم")
                }
            }
        }
    }
}

@Composable
private fun TrafficLegendDot(color: Color, label: String) {
    val colors = ShuttleTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = CircleShape,
            color = color,
            modifier = Modifier.size(7.dp)
        ) {}
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textPrimary
        )
    }
}

@Composable
private fun RobolectricMapPreviewFallback(
    pickup: DreamlandLocation,
    destination: DreamlandLocation,
    fleetCars: List<ShuttleFleetCar>,
    modifier: Modifier = Modifier
) {
    val colors = ShuttleTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("interactive_map_canvas")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(color = colors.mapLand)
            drawRoundRect(
                color = colors.blueTint,
                topLeft = Offset(size.width * 0.1f, size.height * 0.25f),
                size = Size(size.width * 0.8f, size.height * 0.5f),
                cornerRadius = CornerRadius(32f, 32f)
            )
            drawLine(
                color = colors.accentBlue,
                start = Offset(size.width * 0.25f, size.height * 0.45f),
                end = Offset(size.width * 0.72f, size.height * 0.6f),
                strokeWidth = 10f
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 20.dp)
        ) {
            ShuttlePinChip(
                label = "من: ${pickup.name}",
                dotColor = colors.successAccent,
                isPrimary = true
            )
            ShuttlePinChip(
                label = "إلى: ${destination.name}",
                dotColor = colors.headingInk,
                isPrimary = true
            )
        }
        fleetCars.take(2).forEachIndexed { index, car ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = PrimaryBlue,
                border = BorderStroke(1.5.dp, PureWhite),
                modifier = Modifier
                    .align(if (index == 0) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 24.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DirectionsCar,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = car.carNumber,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun ShuttlePinChip(
    label: String,
    dotColor: Color,
    isPrimary: Boolean
) {
    val colors = ShuttleTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isPrimary) colors.cardSurface else colors.cardSurface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, colors.blueBorder),
        shadowElevation = 2.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = dotColor,
                modifier = Modifier.size(8.dp)
            ) {}
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary
            )
        }
    }
}
