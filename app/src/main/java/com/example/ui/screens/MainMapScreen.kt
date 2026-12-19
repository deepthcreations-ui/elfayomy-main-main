package com.example.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.location.GoogleMapsSearchService
import com.example.data.model.DreamlandCatalog
import com.example.data.model.DreamlandLocation
import com.example.data.model.DreamlandZoneTier
import com.example.data.model.ResidentProfile
import com.example.data.model.RideBooking
import com.example.data.model.RideChatMessage
import com.example.data.model.RideMode
import com.example.data.model.RideStatus
import com.example.data.model.SavedAddress
import com.example.data.model.ShuttleFleetCar
import kotlin.math.roundToInt
import com.example.ui.components.DreamlandGoogleMap
import com.example.ui.components.FourBoxBluePinDisplay
import com.example.ui.components.RideChatButtonWithBadge
import com.example.ui.components.RideChatModalSheet
import com.example.ui.components.ShuttleCard
import com.example.ui.components.rememberReduceMotion
import com.example.ui.components.ShuttlePrimaryButton
import com.example.ui.components.ShuttleSecondaryButton
import com.example.ui.components.ShuttleTextField
import com.example.ui.components.ShuttleTokens
import com.example.ui.theme.ActionGreen
import com.example.ui.theme.BrandNavyDeep
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShuttleTheme
import com.example.ui.viewmodel.BookingDraftState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder

private enum class SearchFieldTarget {
    PICKUP,
    DESTINATION
}

private const val DRIVER_LOCATION_MAX_AGE_MS = 45_000L

private fun shortPlaceLabel(name: String): String =
    name.substringBefore(" - ").substringBefore(" (").trim().ifBlank { name }

private fun isValidDriverCoordinate(latitude: Double?, longitude: Double?): Boolean =
    latitude != null && longitude != null &&
        latitude.isFinite() && longitude.isFinite() &&
        latitude in -90.0..90.0 && longitude in -180.0..180.0 &&
        (latitude != 0.0 || longitude != 0.0)

private fun isFreshDriverLocation(updatedAtMillis: Long, nowMillis: Long): Boolean =
    updatedAtMillis > 0L && nowMillis - updatedAtMillis in 0..DRIVER_LOCATION_MAX_AGE_MS

private fun formatLocationAge(ageMillis: Long): String = when {
    ageMillis < 10_000L -> "الآن"
    else -> "قبل ${(ageMillis + 999L) / 1_000L} ث"
}

private fun normalizeArabicForSearch(input: String): String {
    return input.lowercase(java.util.Locale.ROOT)
        .replace(Regex("[\u064B-\u065F\u0670]"), "")
        .replace('أ', 'ا')
        .replace('إ', 'ا')
        .replace('آ', 'ا')
        .replace('ة', 'ه')
        .replace('ى', 'ي')
        .replace(Regex("\\s+"), " ")
        .trim()
}

private suspend fun fetchDrivingEtaSeconds(
    originLat: Double,
    originLng: Double,
    destLat: Double,
    destLng: Double,
    googleMapsApiKey: String
): Long? = withContext(Dispatchers.IO) {
    if (googleMapsApiKey.isBlank() || googleMapsApiKey == "MY_MAPS_API_KEY") return@withContext null
    runCatching {
        val url = java.net.URL(
            "https://maps.googleapis.com/maps/api/directions/json" +
                "?origin=$originLat,$originLng&destination=$destLat,$destLng" +
                "&mode=driving&departure_time=now&traffic_model=best_guess&language=ar&key=$googleMapsApiKey"
        )
        val connection = (url.openConnection() as java.net.HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
        }
        try {
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val root = JSONObject(response)
            if (root.optString("status") != "OK") return@runCatching null
            val leg = root.optJSONArray("routes")?.optJSONObject(0)
                ?.optJSONArray("legs")?.optJSONObject(0) ?: return@runCatching null
            val trafficSec = leg.optJSONObject("duration_in_traffic")?.optDouble("value")
            val normalSec = leg.optJSONObject("duration")?.optDouble("value")
            (trafficSec ?: normalSec)
                ?.takeIf { it.isFinite() && it > 0.0 }
                ?.toLong()
        } finally {
            connection.disconnect()
        }
    }.getOrNull()
}

private enum class PlaceZoneFilter(val label: String) {
    ALL("الكل"),
    INSIDE("داخل دريم لاند"),
    EXTERNAL("مول مصر والفردوس")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainMapScreen(
    bookingState: BookingDraftState,
    fleetCars: List<ShuttleFleetCar>,
    profile: ResidentProfile?,
    activeRide: RideBooking?,
    savedAddresses: List<SavedAddress>,
    unreadNotificationsCount: Int,
    hasLocationPermission: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSafety: () -> Unit,
    onRecenterGps: () -> Unit,
    onUseCurrentGpsAsPickup: () -> Unit,
    onSelectPickup: (DreamlandLocation) -> Unit,
    onSelectDestination: (DreamlandLocation) -> Unit,
    onSwapLocations: () -> Unit,
    onSelectRideMode: (RideMode) -> Unit,
    onSelectShuttleCar: (String?) -> Unit,
    onConfirmBooking: () -> Unit,
    onAdvanceRideStatus: (String, RideStatus) -> Unit,
    onToggleDriverMode: () -> Unit,
    onUpdateBuildingDetails: (String) -> Unit = {},
    isAudioRecording: Boolean = false,
    recordingSeconds: Long = 0L,
    onToggleAudioRecording: () -> Unit = {},
    onShareRide: (RideBooking) -> Unit = {},
    onCallDriver: (RideBooking) -> Unit = {},
    onOpenDriverPortal: () -> Unit = onToggleDriverMode,
    onRetryRideSearch: (RideBooking) -> Unit = {},
    currentUserId: String = "",
    chatMessages: List<RideChatMessage> = emptyList(),
    unreadChatCount: Int = 0,
    onSendChatMessage: (RideBooking, String) -> Unit = { _, _ -> },
    onChatSheetOpenChange: (Boolean) -> Unit = {}
) {
    val colors = ShuttleTheme.colors
    val floatingSurfaceColor = colors.cardSurface.copy(alpha = if (colors.isDark) 0.94f else 0.96f)
    val floatingBorderColor = if (colors.isDark) colors.blueBorder else colors.borderLight
    var recenterTrigger by remember { mutableIntStateOf(0) }
    var is3DMode by remember { mutableStateOf(false) }
    var searchTarget by remember { mutableStateOf<SearchFieldTarget?>(null) }
    var isRouteExpanded by remember { mutableStateOf(false) }
    var isBookingExpanded by remember { mutableStateOf(false) }
    var isActiveRideSheetCollapsed by remember { mutableStateOf(false) }
    var showPricingSheet by remember { mutableStateOf(false) }
    var showQuickToolsPopup by remember { mutableStateOf(false) }
    var showRideReview by remember { mutableStateOf(false) }
    var tappedLandmark by remember { mutableStateOf<DreamlandLocation?>(null) }
    val shownRide = activeRide
    var showRiderChatSheet by remember(shownRide?.id) { mutableStateOf(false) }
    LaunchedEffect(showRiderChatSheet) {
        onChatSheetOpenChange(showRiderChatSheet)
    }
    LaunchedEffect(shownRide?.id, shownRide?.statusEnum) {
        if (shownRide?.statusEnum in setOf(RideStatus.ASSIGNED, RideStatus.ARRIVED, RideStatus.IN_PROGRESS)) {
            isActiveRideSheetCollapsed = false
        } else {
            showRiderChatSheet = false
        }
    }
    val assignedDriverId = shownRide?.driverId
    val pickup = bookingState.pickup
    val dest = bookingState.destination
    var locationFreshnessNow by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000L)
            locationFreshnessNow = System.currentTimeMillis()
        }
    }
    val liveFleetCars = fleetCars.filter { car ->
        isValidDriverCoordinate(car.latitude, car.longitude) &&
            isFreshDriverLocation(car.locationUpdatedAtMillis, locationFreshnessNow)
    }
    val rawAssignedCar = fleetCars.firstOrNull { it.driverId == assignedDriverId }
    val rideLocationUpdatedAt = shownRide?.driverLocationUpdatedAt?.toDate()?.time ?: 0L
    val latestAssignedLocationUpdatedAt = maxOf(rideLocationUpdatedAt, rawAssignedCar?.locationUpdatedAtMillis ?: 0L)
    val rideHasFreshPosition = shownRide != null &&
        isValidDriverCoordinate(shownRide.driverLat, shownRide.driverLng) &&
        isFreshDriverLocation(rideLocationUpdatedAt, locationFreshnessNow)
    val freshAssignedFleetCar = liveFleetCars.firstOrNull { it.driverId == assignedDriverId }
    val rideTrackingCar = remember(
        shownRide?.id,
        shownRide?.driverId,
        shownRide?.driverLat,
        shownRide?.driverLng,
        shownRide?.driverName,
        shownRide?.vehicleModel,
        shownRide?.vehiclePlate,
        rideLocationUpdatedAt,
        rideHasFreshPosition,
        freshAssignedFleetCar
    ) {
        if (!rideHasFreshPosition || shownRide == null) {
            freshAssignedFleetCar
        } else if (freshAssignedFleetCar != null &&
            freshAssignedFleetCar.locationUpdatedAtMillis > rideLocationUpdatedAt
        ) {
            freshAssignedFleetCar
        } else {
            val carNumber = shownRide.vehicleModel?.let { Regex("\\d+").find(it)?.value } ?: "السائق"
            (freshAssignedFleetCar ?: ShuttleFleetCar(
                driverId = shownRide.driverId,
                vehicleId = shownRide.vehicleId,
                carNumber = carNumber,
                driverName = shownRide.driverName ?: "السائق",
                plateNumber = shownRide.vehiclePlate.orEmpty(),
                vehicleModel = shownRide.vehicleModel?.substringBefore(" •") ?: "شاتل",
                latitude = shownRide.driverLat!!,
                longitude = shownRide.driverLng!!,
                locationUpdatedAtMillis = rideLocationUpdatedAt,
                currentZoneName = "في رحلة",
                etaMinutes = 0,
                isAvailable = false,
                isOnline = true
            )).copy(
                latitude = shownRide.driverLat!!,
                longitude = shownRide.driverLng!!,
                locationUpdatedAtMillis = rideLocationUpdatedAt
            )
        }
    }
    val activeTrackingStatus = shownRide?.statusEnum in setOf(
        RideStatus.ASSIGNED, RideStatus.ARRIVED, RideStatus.IN_PROGRESS
    )
    val mapFleetCars = if (activeTrackingStatus) listOfNotNull(rideTrackingCar) else liveFleetCars
    val lastDriverLocationUpdatedAt = maxOf(
        rideLocationUpdatedAt,
        rawAssignedCar?.locationUpdatedAtMillis ?: 0L
    ).takeIf { it > 0L }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Real Google Maps centered on Dreamland / Mall of Egypt / Al-Firdous
        DreamlandGoogleMap(
            pickup = bookingState.pickup,
            destination = bookingState.destination,
            currentLat = bookingState.currentLocationLat,
            currentLng = bookingState.currentLocationLng,
            hasLiveGpsFix = bookingState.hasLiveGpsFix,
            hasLocationPermission = hasLocationPermission,
            fleetCars = mapFleetCars,
            selectedCarNumber = bookingState.selectedCarNumber,
            assignedDriverId = assignedDriverId,
            activeRideStatus = shownRide?.statusEnum,
            recenterTrigger = recenterTrigger,
            is3DMode = is3DMode,
            topOverlayPadding = 68.dp,
            onLandmarkTapped = { tapped ->
                if (shownRide == null) {
                    tappedLandmark = tapped
                }
            },
            onFleetCarTapped = { car ->
                if (shownRide == null) {
                    onSelectShuttleCar(car.carNumber)
                }
            }
        )

        // 2. Top Minimal Floating Nav Row (Circular Menu + Sleek Search Pill + Circular Notifications)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = ShuttleTokens.MaxContentWidth)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = floatingSurfaceColor,
                    border = BorderStroke(1.dp, floatingBorderColor),
                    shadowElevation = if (colors.isDark) 10.dp else 6.dp,
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("map_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Menu,
                            contentDescription = "القائمة الجانبية",
                            tint = colors.headingInk,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Surface(
                    onClick = { isRouteExpanded = !isRouteExpanded },
                    shape = RoundedCornerShape(24.dp),
                    color = floatingSurfaceColor,
                    border = BorderStroke(
                        1.2.dp,
                        if (isRouteExpanded) colors.accentBlue else floatingBorderColor
                    ),
                    shadowElevation = if (colors.isDark) 10.dp else 7.dp,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("map_route_toggle")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.blueTint)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = colors.accentBlue,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${shortPlaceLabel(bookingState.pickup.name)} ← ${shortPlaceLabel(bookingState.destination.name)}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp
                                ),
                                color = colors.headingInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${bookingState.estimatedDistanceKm} كم • ${bookingState.estimatedFareEgp.toInt()} ج.م",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = colors.textSecondary,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = if (isRouteExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.accentBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = floatingSurfaceColor,
                    border = BorderStroke(1.dp, floatingBorderColor),
                    shadowElevation = if (colors.isDark) 10.dp else 6.dp,
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("map_notifications_button")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "الإشعارات",
                                tint = colors.headingInk,
                                modifier = Modifier.size(21.dp)
                            )
                            if (unreadNotificationsCount > 0) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                                        .clip(CircleShape)
                                        .background(PrimaryBlue)
                                        .padding(horizontal = 3.dp)
                                        .align(Alignment.TopEnd)
                                        .testTag("unread_notifications_badge")
                                ) {
                                    Text(
                                        text = if (unreadNotificationsCount > 9) "9+" else "$unreadNotificationsCount",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            lineHeight = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = PureWhite,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (profile?.driverModeActive == true) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    onClick = onToggleDriverMode,
                    shape = CircleShape,
                    color = BrandNavyDeep,
                    border = BorderStroke(1.dp, colors.blueBorder),
                    shadowElevation = 4.dp,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(
                        text = "وضع السائق",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            AnimatedVisibility(visible = isAudioRecording) {
                val mins = recordingSeconds / 60
                val secs = recordingSeconds % 60
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.errorSoft,
                    border = BorderStroke(1.2.dp, colors.errorAccent.copy(alpha = 0.5f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .testTag("live_recording_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(colors.errorAccent)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Mic,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "يتم الآن تسجيل الرحلة",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = colors.errorAccent
                            )
                            Text(
                                text = "التسجيل الصوتي الآمن نشط ومؤمّن للإدارة فقط",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.cardSurface,
                            border = BorderStroke(1.dp, colors.errorAccent.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "%02d:%02d".format(mins, secs),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = colors.errorAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = isRouteExpanded) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = floatingSurfaceColor,
                    border = BorderStroke(1.dp, colors.blueBorder.copy(alpha = 0.8f)),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(PrimaryBlue)
                            )
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(30.dp)
                                    .background(colors.blueBorder)
                            )
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(colors.headingInk)
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.subtleSurface,
                                border = BorderStroke(1.dp, colors.borderLight),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SearchFieldRow(
                                    labelHint = "نقطة الانطلاق",
                                    value = bookingState.pickup.name,
                                    enabled = shownRide == null,
                                    testTag = "search_pickup_field",
                                    onClick = { searchTarget = SearchFieldTarget.PICKUP }
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.subtleSurface,
                                border = BorderStroke(1.dp, colors.borderLight),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SearchFieldRow(
                                    labelHint = "الوجهة (عمارة، قطاع NC، بوابة، أو مول مصر)",
                                    value = bookingState.destination.name,
                                    enabled = shownRide == null,
                                    testTag = "search_destination_field",
                                    onClick = { searchTarget = SearchFieldTarget.DESTINATION }
                                )
                            }
                        }

                        if (shownRide == null) {
                            var swapCount by remember { mutableIntStateOf(0) }
                            val swapRotation by animateFloatAsState(
                                targetValue = swapCount * 180f,
                                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                                label = "swap_icon_rotation"
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.blueTint,
                                border = BorderStroke(1.dp, colors.blueBorder),
                                modifier = Modifier.size(48.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        swapCount++
                                        onSwapLocations()
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("swap_locations_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.SwapVert,
                                        contentDescription = "تبديل نقطتي الانطلاق والوصول",
                                        tint = colors.accentBlue,
                                        modifier = Modifier
                                            .size(21.dp)
                                            .rotate(swapRotation)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Bottom Booking Panel + Floating GPS / Safety Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = ShuttleTokens.MaxContentWidth)
                .fillMaxWidth()
        ) {
            AnimatedVisibility(visible = tappedLandmark != null && shownRide == null) {
                tappedLandmark?.let { landmark ->
                    ShuttleCard(
                        containerColor = floatingSurfaceColor,
                        borderColor = colors.blueBorder,
                        cornerRadius = 18.dp,
                        padding = 12.dp,
                        elevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = landmark.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.headingInk
                                )
                                Text(
                                    text = landmark.area,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { tappedLandmark = null }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "إغلاق",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = {
                                    onSelectPickup(landmark)
                                    tappedLandmark = null
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = colors.blueTintSoft,
                                border = BorderStroke(1.dp, colors.blueBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "تعيين كنقطة انطلاق",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.headingInk,
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp)
                                )
                            }
                            Surface(
                                onClick = {
                                    onSelectDestination(landmark)
                                    tappedLandmark = null
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = PrimaryBlue,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "تعيين كوجهة",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = PureWhite,
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                // Single curved action pill that opens the curved Tariffs & Safety popup
                Surface(
                    onClick = { showQuickToolsPopup = true },
                    shape = RoundedCornerShape(24.dp),
                    color = floatingSurfaceColor,
                    border = BorderStroke(1.2.dp, colors.blueBorder.copy(alpha = 0.9f)),
                    shadowElevation = if (colors.isDark) 10.dp else 7.dp,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("map_quick_tools_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.blueTint)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = "الأسعار والأمان",
                                tint = colors.accentBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "الأسعار والأمان",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.headingInk
                            )
                            Text(
                                text = "التعريفة • السلامة",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                // Map View (2D/3D) + GPS Location controls only
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        onClick = { is3DMode = !is3DMode },
                        shape = RoundedCornerShape(18.dp),
                        color = if (is3DMode) PrimaryBlue else floatingSurfaceColor,
                        border = BorderStroke(1.2.dp, if (is3DMode) PrimaryBlue else floatingBorderColor),
                        shadowElevation = if (colors.isDark) 10.dp else 6.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("map_3d_toggle")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (is3DMode) "3D" else "2D",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp
                                ),
                                color = if (is3DMode) PureWhite else colors.headingInk
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            recenterTrigger += 1
                            onRecenterGps()
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = floatingSurfaceColor,
                        border = BorderStroke(
                            1.2.dp,
                            if (bookingState.hasLiveGpsFix) colors.accentBlue.copy(alpha = 0.75f) else floatingBorderColor
                        ),
                        shadowElevation = if (colors.isDark) 10.dp else 6.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("map_gps_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.MyLocation,
                                contentDescription = "تحديد موقعي الحالي",
                                tint = colors.accentBlue,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(
                    topStart = 28.dp,
                    topEnd = 28.dp
                ),
                color = colors.cardSurface,
                border = BorderStroke(1.dp, if (colors.isDark) colors.blueBorder.copy(alpha = 0.6f) else colors.borderLight),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Surface(
                        onClick = {
                            if (shownRide != null) {
                                isActiveRideSheetCollapsed = !isActiveRideSheetCollapsed
                            } else {
                                isBookingExpanded = !isBookingExpanded
                            }
                        },
                        color = colors.cardSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(shownRide != null) {
                                var dragTotal = 0f
                                detectVerticalDragGestures(
                                    onDragStart = { dragTotal = 0f },
                                    onVerticalDrag = { _, dragAmount ->
                                        dragTotal += dragAmount
                                    },
                                    onDragEnd = {
                                        if (dragTotal > 22f) {
                                            if (shownRide != null) isActiveRideSheetCollapsed = true
                                            else isBookingExpanded = false
                                        } else if (dragTotal < -22f) {
                                            if (shownRide != null) isActiveRideSheetCollapsed = false
                                            else isBookingExpanded = true
                                        }
                                    }
                                )
                            }
                            .testTag("booking_sheet_expand_toggle")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(44.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (colors.isDark) colors.blueBorder else colors.divider)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))

                    AnimatedContent(
                        targetState = Triple(shownRide != null, profile?.driverModeActive == true, shownRide?.statusEnum),
                        label = "bottom_sheet_state"
                    ) { (hasActiveRide, isDriverMode, _) ->
                        if (hasActiveRide && shownRide != null) {
                            ActiveRideBottomContent(
                                ride = shownRide,
                                trackedDriverCar = rideTrackingCar,
                                lastDriverLocationUpdatedAt = lastDriverLocationUpdatedAt,
                                locationFreshnessNow = locationFreshnessNow,
                                isMutating = bookingState.isMutating || bookingState.isBookingSubmitting,
                                isAudioRecording = isAudioRecording,
                                recordingSeconds = recordingSeconds,
                                isCollapsed = isActiveRideSheetCollapsed,
                                onToggleCollapse = { isActiveRideSheetCollapsed = !isActiveRideSheetCollapsed },
                                onToggleAudioRecording = onToggleAudioRecording,
                                onShareRide = { onShareRide(shownRide) },
                                onCallDriver = { onCallDriver(shownRide) },
                                onAdvanceStatus = onAdvanceRideStatus,
                                onOpenSafety = onOpenSafety,
                                onRetryRideSearch = onRetryRideSearch,
                                unreadChatCount = unreadChatCount,
                                onOpenChat = { showRiderChatSheet = true }
                            )
                        } else if (isDriverMode) {
                            DriverModePanel(
                                onOpenDriverPortal = onOpenDriverPortal,
                                onSwitchToRider = onToggleDriverMode
                            )
                        } else {
                            BookingSheetContent(
                                bookingState = bookingState,
                                fleetCars = liveFleetCars,
                                isExpanded = isBookingExpanded,
                                onToggleExpand = { isBookingExpanded = !isBookingExpanded },
                                onSelectRideMode = onSelectRideMode,
                                onSelectShuttleCar = onSelectShuttleCar,
                                onReviewBooking = { showRideReview = true }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRiderChatSheet && shownRide != null) {
        RideChatModalSheet(
            ride = shownRide,
            messages = chatMessages,
            currentUserId = currentUserId,
            isDriver = false,
            peerName = shownRide.driverName ?: "كابتن الفيومي",
            onSendMessage = { text -> onSendChatMessage(shownRide, text) },
            onDismiss = { showRiderChatSheet = false }
        )
    }

    if (showRideReview) {
        val availableCars = mapFleetCars.filter { it.isAvailable }
        val routeIsValid = bookingState.pickup.name != bookingState.destination.name
        val reviewSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showRideReview = false },
            sheetState = reviewSheetState,
            containerColor = colors.cardSurface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column {
                    Text(
                        text = "راجع تفاصيل مشوارك",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk
                    )
                    Text(
                        text = "كل التفاصيل والتعريفة قبل إرسال الطلب",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }

                ShuttleCard(
                    containerColor = colors.subtleSurface,
                    borderColor = colors.borderLight,
                    cornerRadius = 18.dp,
                    padding = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(11.dp).clip(CircleShape).background(colors.accentBlue))
                            Box(Modifier.width(2.dp).height(26.dp).background(colors.blueBorder))
                            Box(Modifier.size(11.dp).clip(RoundedCornerShape(3.dp)).background(colors.headingInk))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column {
                                Text("نقطة الانطلاق", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                Text(bookingState.pickup.name, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            }
                            Column {
                                Text("الوجهة", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                Text(bookingState.destination.name, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ReviewDetailCard(
                        title = "نوع الرحلة",
                        value = bookingState.rideMode.arabicLabel,
                        modifier = Modifier.weight(1f)
                    )
                    ReviewDetailCard(
                        title = "المسافة والمدة",
                        value = "${bookingState.estimatedDistanceKm} كم • ${bookingState.estimatedDurationMinutes} د",
                        modifier = Modifier.weight(1f)
                    )
                }

                ShuttleCard(
                    containerColor = colors.successSoft,
                    borderColor = colors.successAccent.copy(alpha = 0.30f),
                    cornerRadius = 18.dp,
                    padding = 14.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("التعريفة المعتمدة", style = MaterialTheme.typography.labelMedium, color = colors.headingInk)
                            Text(
                                bookingState.fareRuleLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Text(
                            "${bookingState.estimatedFareEgp.toInt()} ج.م",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = colors.successAccent
                        )
                    }
                    HorizontalDivider(color = colors.successAccent.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Payments, contentDescription = null, tint = colors.successAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("الدفع نقدًا عند الوصول", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.headingInk)
                    }
                }

                if (availableCars.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.DirectionsCar, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "موقع الشاتل مباشر • سيظهر وقت الوصول بعد قبول السائق للرحلة",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }

                ShuttlePrimaryButton(
                    text = "تأكيد طلب الرحلة",
                    onClick = {
                        showRideReview = false
                        onConfirmBooking()
                    },
                    isLoading = bookingState.isBookingSubmitting,
                    enabled = availableCars.isNotEmpty() && routeIsValid,
                    testTag = "confirm_ride_review_button"
                )
                Surface(
                    onClick = {
                        showRideReview = false
                        isBookingExpanded = true
                    },
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "تعديل تفاصيل الرحلة",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.accentBlue,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                }
                if (!routeIsValid || availableCars.isEmpty()) {
                    Text(
                        if (!routeIsValid) "اختر وجهة مختلفة عن نقطة الانطلاق." else "لا توجد عربيات متاحة الآن. جرّب مرة تانية بعد قليل.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    )
                }
            }
        }
    }

    // Dreamland / Mall of Egypt / Al-Firdous Location Picker Sheet + Google Maps Live Search
    if (searchTarget != null) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var query by remember { mutableStateOf("") }
        var zoneFilter by remember { mutableStateOf(PlaceZoneFilter.ALL) }
        var googleResults by remember { mutableStateOf<List<DreamlandLocation>>(emptyList()) }
        var isSearchingPlaces by remember { mutableStateOf(false) }

        LaunchedEffect(query) {
            val trimmed = query.trim()
            if (trimmed.length < 2) {
                googleResults = emptyList()
                isSearchingPlaces = false
                return@LaunchedEffect
            }
            isSearchingPlaces = true
            delay(320L)
            val fetched = runCatching {
                GoogleMapsSearchService.searchPlaces(context, trimmed)
            }.getOrDefault(emptyList())
            googleResults = fetched
            isSearchingPlaces = false
        }

        val filteredPlaces = remember(query, zoneFilter) {
            val normalizedQuery = normalizeArabicForSearch(query.trim())
            DreamlandCatalog.places.filter { place ->
                val matchesZone = when (zoneFilter) {
                    PlaceZoneFilter.ALL -> true
                    PlaceZoneFilter.INSIDE -> place.isInsideDreamland
                    PlaceZoneFilter.EXTERNAL -> !place.isInsideDreamland
                }
                val matchesQuery = normalizedQuery.isBlank() ||
                    normalizeArabicForSearch(place.name).contains(normalizedQuery) ||
                    normalizeArabicForSearch(place.area).contains(normalizedQuery) ||
                    place.aliases.any { normalizeArabicForSearch(it).contains(normalizedQuery) }
                matchesZone && matchesQuery
            }
        }

        ModalBottomSheet(
            onDismissRequest = { searchTarget = null },
            sheetState = sheetState,
            containerColor = colors.cardSurface,
            shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.blueTint
                        ) {
                            Text(
                                text = if (searchTarget == SearchFieldTarget.PICKUP) "تحديد نقطة الانطلاق" else "تحديد الوجهة",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.accentBlue,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (searchTarget == SearchFieldTarget.PICKUP) "من أين نبدأ المشوار؟" else "إلى أين تذهب؟",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = colors.headingInk
                        )
                        Text(
                            text = "بحث مباشر عبر Google Maps داخل دريم لاند والفردوس ومول مصر",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    IconButton(onClick = { searchTarget = null }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "إغلاق البحث",
                            tint = colors.textSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                if (searchTarget == SearchFieldTarget.PICKUP) {
                    Surface(
                        onClick = {
                            recenterTrigger += 1
                            onUseCurrentGpsAsPickup()
                            searchTarget = null
                        },
                        shape = RoundedCornerShape(22.dp),
                        color = colors.blueTint,
                        border = BorderStroke(1.2.dp, PrimaryBlue.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("use_gps_pickup_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(PrimaryBlue)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MyLocation,
                                    contentDescription = null,
                                    tint = PureWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "استخدام موقعي الحالي (GPS)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.headingInk
                                )
                                Text(
                                    text = if (bookingState.hasLiveGpsFix) {
                                        "التقاط المبنى أو القطاع (مثل NC 5B) تلقائياً عبر Google Maps"
                                    } else {
                                        "التقاط عنوانك وموقعك الدقيق عبر خرائط Google"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                ShuttleTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "ابحث عن عمارة أو منطقة (مثل NC 5B) أو بوابة أو مول مصر",
                    leadingIcon = Icons.Outlined.Search,
                    testTag = "location_search_input"
                )
                if (searchTarget == SearchFieldTarget.PICKUP) {
                    Spacer(modifier = Modifier.height(8.dp))
                    ShuttleTextField(
                        value = bookingState.buildingDetails,
                        onValueChange = onUpdateBuildingDetails,
                        placeholder = "رقم العمارة / الفيلا / قطاع NC (اختياري)",
                        leadingIcon = Icons.Outlined.Home,
                        testTag = "building_details_input"
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PlaceZoneFilter.entries) { filter ->
                        val selected = zoneFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { zoneFilter = filter },
                            shape = RoundedCornerShape(16.dp),
                            label = {
                                Text(
                                    text = filter.label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = colors.subtleSurface,
                                labelColor = colors.textSecondary,
                                selectedContainerColor = PrimaryBlue,
                                selectedLabelColor = PureWhite
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = colors.borderLight,
                                selectedBorderColor = PrimaryBlue
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                if (savedAddresses.isNotEmpty()) {
                    Text(
                        text = "عناويني المحفوظة",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(savedAddresses, key = { it.id }) { addr ->
                            Surface(
                                onClick = {
                                    val loc = DreamlandLocation(
                                        id = addr.id,
                                        name = addr.label,
                                        area = addr.addressText,
                                        latitude = addr.latitude,
                                        longitude = addr.longitude
                                    )
                                    if (searchTarget == SearchFieldTarget.PICKUP) onSelectPickup(loc)
                                    else onSelectDestination(loc)
                                    searchTarget = null
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = colors.blueTintSoft,
                                border = BorderStroke(1.dp, colors.blueBorder)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(colors.blueTint)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.LocationOn,
                                            contentDescription = null,
                                            tint = colors.accentBlue,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = addr.label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = colors.headingInk
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(275.dp)
                ) {
                    if (isSearchingPlaces) {
                        item(key = "google_search_loading") {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = colors.blueTintSoft,
                                border = BorderStroke(1.dp, colors.blueBorder.copy(alpha = 0.7f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = colors.accentBlue,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "جاري البحث المباشر في خرائط Google...",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.headingInk
                                    )
                                }
                            }
                        }
                    }

                    if (googleResults.isNotEmpty()) {
                        item(key = "google_header") {
                            Text(
                                text = "نتائج خرائط Google المباشرة",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.accentBlue,
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                            )
                        }
                        items(googleResults, key = { it.id }) { place ->
                            val isAvailableInZone = place.isInsideDreamland ||
                                DreamlandCatalog.isInsideDreamlandCorridor(place.latitude, place.longitude)
                            ShuttleCard(
                                onClick = {
                                    if (isAvailableInZone) {
                                        if (searchTarget == SearchFieldTarget.PICKUP) onSelectPickup(place)
                                        else onSelectDestination(place)
                                        searchTarget = null
                                    }
                                },
                                containerColor = if (isAvailableInZone) colors.subtleSurface else colors.appBackground,
                                borderColor = if (isAvailableInZone) colors.blueBorder.copy(alpha = 0.7f) else colors.borderLight,
                                cornerRadius = 20.dp,
                                padding = 12.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (isAvailableInZone) colors.blueTint else colors.divider)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.LocationOn,
                                            contentDescription = null,
                                            tint = if (isAvailableInZone) colors.accentBlue else colors.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = place.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (isAvailableInZone) colors.textPrimary else colors.textSecondary
                                        )
                                        Text(
                                            text = place.area,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isAvailableInZone) colors.successSoft else colors.appBackground,
                                        border = BorderStroke(1.dp, if (isAvailableInZone) colors.successAccent.copy(alpha = 0.4f) else colors.divider)
                                    ) {
                                        Text(
                                            text = if (isAvailableInZone) "متاح" else "خارج النطاق",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (isAvailableInZone) colors.successAccent else colors.textSecondary,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredPlaces.isNotEmpty()) {
                        item(key = "catalog_header") {
                            Text(
                                text = "معالم وبوابات دريم لاند",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.textSecondary,
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                            )
                        }
                    }

                    items(filteredPlaces, key = { it.id }) { place ->
                        ShuttleCard(
                            onClick = {
                                if (searchTarget == SearchFieldTarget.PICKUP) onSelectPickup(place)
                                else onSelectDestination(place)
                                searchTarget = null
                            },
                            containerColor = colors.subtleSurface,
                            borderColor = colors.borderLight,
                            cornerRadius = 20.dp,
                            padding = 12.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.blueTint)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LocationOn,
                                        contentDescription = null,
                                        tint = colors.accentBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = place.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = place.area,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = colors.blueTintSoft,
                                    border = BorderStroke(1.dp, colors.blueBorder.copy(alpha = 0.7f))
                                ) {
                                    Text(
                                        text = "${place.zoneTier.officialPrivateFareEgp.toInt()} ج",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.headingInk,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQuickToolsPopup) {
        Dialog(onDismissRequest = { showQuickToolsPopup = false }) {
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = colors.cardSurface,
                border = BorderStroke(1.dp, colors.blueBorder.copy(alpha = 0.85f)),
                shadowElevation = 20.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("map_quick_tools_popup")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(colors.blueTint)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "الأسعار والأمان",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = colors.headingInk
                                )
                                Text(
                                    text = "تعريفة الرحلات ومركز السلامة الفوري",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        IconButton(onClick = { showQuickToolsPopup = false }) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.subtleSurface)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "إغلاق",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Curved Prices Action Button Card
                    Surface(
                        onClick = {
                            showQuickToolsPopup = false
                            showPricingSheet = true
                        },
                        shape = RoundedCornerShape(24.dp),
                        color = colors.blueTintSoft,
                        border = BorderStroke(1.2.dp, colors.blueBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("map_pricing_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(17.dp))
                                    .background(PrimaryBlue)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                                    contentDescription = "قائمة الأسعار",
                                    tint = PureWhite,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "قائمة الأسعار الرسمية",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.headingInk
                                )
                                Text(
                                    text = "تعريفة اتحاد شاغلي دريم لاند المعتمدة",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = PrimaryBlue
                            ) {
                                Text(
                                    text = "عرض",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // Curved Safety Center Action Button Card
                    Surface(
                        onClick = {
                            showQuickToolsPopup = false
                            onOpenSafety()
                        },
                        shape = RoundedCornerShape(24.dp),
                        color = colors.errorSoft.copy(alpha = 0.72f),
                        border = BorderStroke(1.2.dp, colors.errorAccent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("map_safety_fab")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(17.dp))
                                    .background(colors.errorAccent)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Shield,
                                    contentDescription = "مركز السلامة",
                                    tint = PureWhite,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "مركز السلامة والأمان",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.headingInk
                                )
                                Text(
                                    text = "التسجيل الصوتي، أرقام الطوارئ، وبلاغات الرحلات",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.errorAccent
                            ) {
                                Text(
                                    text = "فتح",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPricingSheet) {
        val pricingSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPricingSheet = false },
            sheetState = pricingSheetState,
            containerColor = colors.cardSurface,
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.warningSoft
                        ) {
                            Text(
                                text = "اتحاد شاغلي دريم لاند",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.warningAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "قائمة أسعار السيارات الداخلية",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.headingInk
                        )
                        Text(
                            text = "شركة النقل باص — الفيومي ترانسبورت (محمد لطفي عبد المنعم)",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    IconButton(onClick = { showPricingSheet = false }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "إغلاق",
                            tint = colors.headingInk
                        )
                    }
                }

                // Table Header
                Surface(
                    shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
                    color = BrandNavyDeep,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "#",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite,
                            modifier = Modifier.width(24.dp)
                        )
                        Text(
                            text = "المسار المعتمد",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "النوع",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite,
                            modifier = Modifier.width(74.dp)
                        )
                        Text(
                            text = "الأجرة",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite,
                            modifier = Modifier.width(56.dp)
                        )
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                ) {
                    items(DreamlandCatalog.officialTariffList, key = { it.number }) { item ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (item.number % 2 == 0) colors.subtleSurface else colors.cardSurface,
                            border = BorderStroke(1.dp, colors.borderLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "${item.number}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textSecondary,
                                    modifier = Modifier.width(24.dp)
                                )
                                Text(
                                    text = item.route,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = colors.textPrimary,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 6.dp)
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (item.isShared) colors.blueTint else colors.warningSoft,
                                    modifier = Modifier.width(70.dp)
                                ) {
                                    Text(
                                        text = item.rideType,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (item.isShared) colors.accentBlue else colors.warningAccent,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${item.fareEgp} جنيه",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.headingInk,
                                    modifier = Modifier.width(52.dp)
                                )
                            }
                        }
                    }
                }

                ShuttlePrimaryButton(
                    text = "إغلاق",
                    onClick = { showPricingSheet = false }
                )
            }
        }
    }
}

@Composable
private fun ReviewDetailCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = ShuttleTheme.colors
    ShuttleCard(
        containerColor = colors.subtleSurface,
        borderColor = colors.borderLight,
        cornerRadius = 16.dp,
        padding = 12.dp,
        modifier = modifier
    ) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
        Text(
            value,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = colors.headingInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PricingRow(label: String, price: String) {
    val colors = ShuttleTheme.colors
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, modifier = Modifier.weight(1f))
        Text(text = price, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.accentBlue)
    }
}

@Composable
private fun SearchFieldRow(
    labelHint: String,
    value: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = ShuttleTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Text(
            text = labelHint,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BookingSheetContent(
    bookingState: BookingDraftState,
    fleetCars: List<ShuttleFleetCar>,
    isExpanded: Boolean = true,
    onToggleExpand: () -> Unit = {},
    onSelectRideMode: (RideMode) -> Unit,
    onSelectShuttleCar: (String?) -> Unit,
    onReviewBooking: () -> Unit
) {
    val colors = ShuttleTheme.colors
    val reduceMotion = rememberReduceMotion()
    val availableCount = fleetCars.count { it.isAvailable }
    val livePulse = if (reduceMotion || availableCount == 0) {
        1f
    } else {
        val inf = rememberInfiniteTransition(label = "fleet_live_pulse")
        val p by inf.animateFloat(
            initialValue = 0.78f,
            targetValue = 1.18f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "fleet_pulse"
        )
        p
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Sleek balanced summary header row (tap to customize vehicle & ride mode)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onToggleExpand)
                .padding(vertical = 2.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(13.dp),
                color = colors.blueTintSoft,
                border = BorderStroke(1.dp, colors.blueBorder.copy(alpha = 0.8f)),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Outlined.DirectionsCar,
                        contentDescription = null,
                        tint = colors.accentBlue,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "شاتل الفيومي",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (availableCount > 0) colors.successSoft else colors.subtleSurface,
                        border = BorderStroke(
                            1.dp,
                            if (availableCount > 0) colors.successAccent.copy(alpha = 0.30f) else colors.borderLight
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .scale(livePulse)
                                    .clip(CircleShape)
                                    .background(if (availableCount > 0) colors.successAccent else colors.textSecondary)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "$availableCount متاحة",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (availableCount > 0) colors.successAccent else colors.textSecondary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${bookingState.rideMode.arabicLabel} • ${bookingState.estimatedDistanceKm} كم • ${bookingState.estimatedDurationMinutes} د",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.blueTintSoft,
                border = BorderStroke(1.dp, colors.blueBorder.copy(alpha = 0.85f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (isExpanded) "إخفاء" else "خيارات",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.accentBlue
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = if (isExpanded) Icons.Outlined.KeyboardArrowDown else Icons.Outlined.KeyboardArrowUp,
                        contentDescription = null,
                        tint = colors.accentBlue,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        AnimatedVisibility(visible = isExpanded) {
            Column {
                Spacer(modifier = Modifier.height(10.dp))

                // Animated Ride mode selector (مخصوص vs تحميل للفرد)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RideMode.entries.forEach { mode ->
                        val selected = bookingState.rideMode == mode
                        val bg by animateColorAsState(
                            targetValue = if (selected) colors.blueTint else colors.subtleSurface,
                            label = "mode_bg_${mode.wireValue}"
                        )
                        val borderCol by animateColorAsState(
                            targetValue = if (selected) colors.accentBlue else colors.borderLight,
                            label = "mode_border_${mode.wireValue}"
                        )
                        Surface(
                            onClick = { onSelectRideMode(mode) },
                            shape = RoundedCornerShape(14.dp),
                            color = bg,
                            border = BorderStroke(width = if (selected) 1.5.dp else 1.dp, color = borderCol),
                            shadowElevation = if (selected && !colors.isDark) 2.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ride_mode_${mode.wireValue}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                            ) {
                                Icon(
                                    imageVector = if (mode == RideMode.PRIVATE) Icons.Outlined.DirectionsCar else Icons.Outlined.Group,
                                    contentDescription = null,
                                    tint = if (selected) colors.accentBlue else colors.textSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (mode == RideMode.PRIVATE) "مخصوص" else "تحميل للفرد",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    color = if (selected) colors.headingInk else colors.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Editorial Car Selection Cards (أقرب عربية + 12, 13, 14, ...)
                val availableCars = fleetCars.filter { it.isAvailable }.sortedBy { car ->
                    DreamlandCatalog.haversineKm(
                        bookingState.pickup.latitude,
                        bookingState.pickup.longitude,
                        car.latitude,
                        car.longitude
                    )
                }
                val nearestAvailableCar = availableCars.firstOrNull()
                if (bookingState.selectedCarNumber == null && nearestAvailableCar != null) {
                    val nearestDistanceKm = DreamlandCatalog.haversineKm(
                        bookingState.pickup.latitude,
                        bookingState.pickup.longitude,
                        nearestAvailableCar.latitude,
                        nearestAvailableCar.longitude
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.blueTintSoft,
                        border = BorderStroke(1.dp, colors.blueBorder.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(colors.successAccent)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "أقرب موقع حي: شاتل ${nearestAvailableCar.carNumber} • ${"%.1f".format(nearestDistanceKm)} كم",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.headingInk
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item(key = "auto") {
                        val selected = bookingState.selectedCarNumber == null
                        val selectedAutoBg = if (colors.isDark) PrimaryBlue else BrandNavyDeep
                        val cardBg by animateColorAsState(
                            targetValue = if (selected) selectedAutoBg else colors.subtleSurface,
                            label = "auto_car_bg"
                        )
                        val cardScale by animateFloatAsState(
                            targetValue = if (selected && !reduceMotion) 1.02f else 1f,
                            label = "auto_car_scale"
                        )
                        Surface(
                            onClick = { onSelectShuttleCar(null) },
                            shape = RoundedCornerShape(22.dp),
                            color = cardBg,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) selectedAutoBg else colors.blueBorder.copy(alpha = 0.75f)
                            ),
                            shadowElevation = if (selected && !colors.isDark) 6.dp else 1.dp,
                            modifier = Modifier
                                .width(142.dp)
                                .scale(cardScale)
                                .testTag("car_chip_auto")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) PureWhite.copy(alpha = 0.18f) else colors.blueTint
                                    ) {
                                        Text(
                                            text = "تلقائي",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (selected) PureWhite else colors.accentBlue,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Outlined.CheckCircle,
                                            contentDescription = null,
                                            tint = PureWhite,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) PureWhite.copy(alpha = 0.14f) else colors.cardSurface)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_gemini_shuttle_vehicle),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(width = 76.dp, height = 42.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "أقرب عربية",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (selected) PureWhite else colors.headingInk
                                )
                                Text(
                                    text = "أسرع استجابة متاحة",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = if (selected) PureWhite.copy(alpha = 0.8f) else colors.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (availableCars.isEmpty()) {
                        item(key = "no_available_cars") {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = colors.blueTintSoft,
                                border = BorderStroke(1.dp, colors.blueBorder)
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 22.dp)
                                ) {
                                    Text(
                                        text = "لا توجد عربيات متاحة الآن",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = colors.headingInk
                                    )
                                    Text(
                                        text = "سيتم عرض أقرب كابتن فور اتصاله",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    items(availableCars, key = { it.carNumber }) { car ->
                        val selected = bookingState.selectedCarNumber == car.carNumber
                        val distKm = DreamlandCatalog.haversineKm(
                            bookingState.pickup.latitude,
                            bookingState.pickup.longitude,
                            car.latitude,
                            car.longitude
                        )
                        val cardBg by animateColorAsState(
                            targetValue = if (selected) PrimaryBlue else colors.subtleSurface,
                            label = "car_bg_${car.carNumber}"
                        )
                        val cardScale by animateFloatAsState(
                            targetValue = if (selected && !reduceMotion) 1.02f else 1f,
                            label = "car_scale_${car.carNumber}"
                        )
                        Surface(
                            onClick = { onSelectShuttleCar(car.carNumber) },
                            shape = RoundedCornerShape(22.dp),
                            color = cardBg,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) PrimaryBlue else colors.blueBorder.copy(alpha = 0.75f)
                            ),
                            shadowElevation = if (selected && !colors.isDark) 6.dp else 1.dp,
                            modifier = Modifier
                                .width(152.dp)
                                .scale(cardScale)
                                .testTag("car_chip_${car.carNumber}")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) PureWhite.copy(alpha = 0.2f) else colors.successSoft
                                    ) {
                                        Text(
                                            text = "حي • ${"%.1f".format(distKm)} كم",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp
                                            ),
                                            color = if (selected) PureWhite else colors.successAccent,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Outlined.CheckCircle,
                                            contentDescription = null,
                                            tint = PureWhite,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) PureWhite.copy(alpha = 0.16f) else colors.cardSurface)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_gemini_shuttle_vehicle),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(width = 76.dp, height = 42.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "شاتل ${car.carNumber}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (selected) PureWhite else colors.headingInk
                                )
                                Text(
                                    text = car.plateNumber.ifBlank { car.vehicleModel },
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                    color = if (selected) PureWhite.copy(alpha = 0.85f) else colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Route & Official Union Fare Summary
                ShuttleCard(
                    containerColor = colors.blueTintSoft,
                    borderColor = colors.blueBorder.copy(alpha = 0.8f),
                    cornerRadius = 16.dp,
                    padding = 10.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        EstimateMetric(
                            icon = Icons.Outlined.Route,
                            label = "المسافة",
                            value = "${bookingState.estimatedDistanceKm} كم",
                            modifier = Modifier.weight(1f)
                        )
                        VerticalDivider(
                            color = colors.blueBorder,
                            modifier = Modifier.height(30.dp)
                        )
                        EstimateMetric(
                            icon = Icons.Outlined.AccessTime,
                            label = "الوصول",
                            value = "${bookingState.estimatedDurationMinutes} د",
                            modifier = Modifier.weight(1f)
                        )
                        VerticalDivider(
                            color = colors.blueBorder,
                            modifier = Modifier.height(30.dp)
                        )
                        EstimateMetric(
                            icon = Icons.Outlined.Payments,
                            label = "التعريفة",
                            value = "${bookingState.estimatedFareEgp.toInt()} ج.م",
                            highlight = true,
                            modifier = Modifier.weight(1.1f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        ShuttlePrimaryButton(
            text = "مراجعة الرحلة • ${bookingState.estimatedFareEgp.toInt()} ج.م",
            onClick = onReviewBooking,
            isLoading = bookingState.isBookingSubmitting,
            enabled = fleetCars.any { it.isAvailable },
            testTag = "confirm_booking_button"
        )
    }
}

@Composable
private fun EstimateMetric(
    icon: ImageVector,
    label: String,
    value: String,
    highlight: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = ShuttleTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlight) colors.accentBlue else colors.textSecondary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = if (highlight) colors.headingInk else colors.textPrimary
        )
    }
}

@Composable
private fun ActiveRideBottomContent(
    ride: RideBooking,
    trackedDriverCar: ShuttleFleetCar?,
    lastDriverLocationUpdatedAt: Long?,
    locationFreshnessNow: Long,
    isMutating: Boolean,
    isAudioRecording: Boolean,
    recordingSeconds: Long,
    onToggleAudioRecording: () -> Unit,
    onShareRide: () -> Unit,
    onCallDriver: () -> Unit,
    onAdvanceStatus: (String, RideStatus) -> Unit,
    onOpenSafety: () -> Unit,
    onRetryRideSearch: (RideBooking) -> Unit,
    isCollapsed: Boolean = false,
    onToggleCollapse: () -> Unit = {},
    unreadChatCount: Int = 0,
    onOpenChat: () -> Unit = {}
) {
    val colors = ShuttleTheme.colors
    val status = ride.statusEnum
    val carNumber = remember(ride.vehicleModel) {
        ride.vehicleModel?.let { Regex("\\d+").find(it)?.value }
    }
    var liveClockMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var routeEtaSeconds by remember(ride.id, status) { mutableStateOf<Long?>(null) }
    var routeEtaMeasuredAtMs by remember(ride.id, status) { mutableStateOf(0L) }
    LaunchedEffect(status, ride.arrivedAt) {
        if (status in setOf(RideStatus.ASSIGNED, RideStatus.ARRIVED, RideStatus.IN_PROGRESS)) {
            while (true) {
                liveClockMs = System.currentTimeMillis()
                kotlinx.coroutines.delay(1_000L)
            }
        }
    }
    val liveDriverLat = trackedDriverCar?.latitude
    val liveDriverLng = trackedDriverCar?.longitude
    val distanceToPickupKm = if (liveDriverLat != null && liveDriverLng != null) {
        DreamlandCatalog.haversineKm(liveDriverLat, liveDriverLng, ride.pickupLat, ride.pickupLng)
    } else null
    val distanceToDestKm = if (liveDriverLat != null && liveDriverLng != null) {
        DreamlandCatalog.haversineKm(liveDriverLat, liveDriverLng, ride.destinationLat, ride.destinationLng)
    } else null
    val etaIsFresh = routeEtaSeconds != null &&
        liveClockMs - routeEtaMeasuredAtMs in 0..60_000L
    val displayedEtaMinutes = routeEtaSeconds?.takeIf { etaIsFresh }?.let { seconds ->
        val elapsedSeconds = ((liveClockMs - routeEtaMeasuredAtMs) / 1_000L).coerceAtLeast(0L)
        ((seconds - elapsedSeconds).coerceAtLeast(0L) + 59L).div(60L).toInt().coerceAtLeast(1)
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    val googleMapsApiKey = remember { com.example.BuildConfig.MAPS_API_KEY }
    val latestDriverPosition by rememberUpdatedState(liveDriverLat to liveDriverLng)
    LaunchedEffect(
        ride.id, status, ride.pickupLat, ride.pickupLng,
        ride.destinationLat, ride.destinationLng, googleMapsApiKey, trackedDriverCar != null
    ) {
        routeEtaSeconds = null
        routeEtaMeasuredAtMs = 0L
        if (status in setOf(RideStatus.ASSIGNED, RideStatus.IN_PROGRESS) &&
            trackedDriverCar != null && googleMapsApiKey.isNotBlank() && googleMapsApiKey != "MY_MAPS_API_KEY"
        ) {
            while (true) {
                val (driverLat, driverLng) = latestDriverPosition
                if (isValidDriverCoordinate(driverLat, driverLng)) {
                    val destinationLat = if (status == RideStatus.ASSIGNED) ride.pickupLat else ride.destinationLat
                    val destinationLng = if (status == RideStatus.ASSIGNED) ride.pickupLng else ride.destinationLng
                    val seconds = fetchDrivingEtaSeconds(
                        originLat = driverLat!!,
                        originLng = driverLng!!,
                        destLat = destinationLat,
                        destLng = destinationLng,
                        googleMapsApiKey = googleMapsApiKey
                    )
                    if (seconds != null) {
                        routeEtaSeconds = seconds
                        routeEtaMeasuredAtMs = System.currentTimeMillis()
                    }
                }
                kotlinx.coroutines.delay(30_000L)
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onToggleCollapse)
                .padding(vertical = 2.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (status == RideStatus.IN_PROGRESS) colors.successSoft else colors.blueTint,
                border = BorderStroke(
                    1.dp,
                    if (status == RideStatus.IN_PROGRESS) colors.successAccent.copy(alpha = 0.35f) else colors.blueBorder
                )
            ) {
                Text(
                    text = status.arabicLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (status == RideStatus.IN_PROGRESS) colors.successAccent else colors.headingInk,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${ride.fareEgp.toInt()} ج.م • ${ride.distanceKm} كم",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = if (isCollapsed) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                    contentDescription = if (isCollapsed) "توسيع البطاقة" else "تصغير البطاقة",
                    tint = colors.accentBlue,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        AnimatedVisibility(visible = !isCollapsed) {
            Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.height(10.dp))

        if (status in setOf(RideStatus.ASSIGNED, RideStatus.ARRIVED, RideStatus.IN_PROGRESS)) {
            ShuttleCard(
                containerColor = if (status == RideStatus.ARRIVED) colors.successSoft else colors.blueTintSoft,
                borderColor = if (status == RideStatus.ARRIVED) colors.successAccent.copy(alpha = 0.35f) else colors.blueBorder,
                cornerRadius = 14.dp,
                padding = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = when (status) {
                        RideStatus.ARRIVED -> "السائق وصل إلى نقطة الالتقاء"
                        RideStatus.IN_PROGRESS -> "الرحلة جارية إلى ${ride.destinationName}"
                        else -> "السائق يقترب منك"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (status == RideStatus.ARRIVED) colors.successAccent else colors.headingInk
                )
                if (trackedDriverCar != null) {
                    Text(
                        text = "الموقع المباشر: ${String.format(java.util.Locale.US, "%.5f", trackedDriverCar.latitude)}، ${String.format(java.util.Locale.US, "%.5f", trackedDriverCar.longitude)} • تحديث ${formatLocationAge((locationFreshnessNow - trackedDriverCar.locationUpdatedAtMillis).coerceAtLeast(0L))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                } else {
                    val lastLocationAge = lastDriverLocationUpdatedAt?.let {
                        (locationFreshnessNow - it).coerceAtLeast(0L)
                    }
                    Text(
                        text = lastLocationAge?.let { "آخر تحديث للموقع ${formatLocationAge(it)} • جاري استعادة الإشارة" }
                            ?: "في انتظار أول تحديث لموقع السائق",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                if (status == RideStatus.ASSIGNED) {
                    val distanceMeters = distanceToPickupKm?.let { (it * 1000.0).roundToInt() }
                    val trackingLine = when {
                        displayedEtaMinutes != null && distanceMeters != null ->
                            "يبعد $distanceMeters متر • الوصول خلال $displayedEtaMinutes د"
                        trackedDriverCar != null && distanceMeters != null ->
                            "يبعد $distanceMeters متر • جاري حساب وقت الوصول"
                        else -> "سيظهر وقت الوصول بعد تحديث موقع السائق"
                    }
                    Text(trackingLine, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                } else if (status == RideStatus.ARRIVED) {
                    val arrivedAtMs = ride.arrivedAt?.toDate()?.time
                        ?: ride.updatedAt?.toDate()?.time
                        ?: liveClockMs
                    val waitingSeconds = ((liveClockMs - arrivedAtMs) / 1_000L).coerceAtLeast(0L)
                    val minutes = waitingSeconds / 60L
                    val seconds = waitingSeconds % 60L
                    Text(
                        text = "بدأ وقت الانتظار • ${minutes}:${seconds.toString().padStart(2, '0')}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                } else if (status == RideStatus.IN_PROGRESS) {
                    val distanceMeters = distanceToDestKm?.let { (it * 1000.0).roundToInt() }
                    val arrivalLine = when {
                        distanceMeters != null && distanceMeters <= 100 -> "وصلت للوجهة - جاهز للتحصيل"
                        displayedEtaMinutes != null && distanceMeters != null ->
                            "متبقي $distanceMeters متر • الوصول خلال $displayedEtaMinutes د"
                        trackedDriverCar != null -> "جاري تحديث تقدير الوصول"
                        else -> "وقت الوصول غير متاح حتى عودة إشارة الموقع"
                    }
                    Text(arrivalLine, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (status == RideStatus.NO_DRIVERS_AVAILABLE) {
            ShuttleCard(
                containerColor = colors.blueTintSoft,
                borderColor = colors.blueBorder,
                cornerRadius = 16.dp,
                padding = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "مش لقينا عربية متاحة حالياً.",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.headingInk
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "تقدر تعيد البحث بنفس نقطة الانطلاق والوجهة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                ShuttlePrimaryButton(
                    text = "إعادة البحث عن عربية",
                    onClick = { onRetryRideSearch(ride) },
                    isLoading = isMutating,
                    enabled = !isMutating,
                    testTag = "retry_ride_search_button"
                )
                Spacer(modifier = Modifier.height(8.dp))
                ShuttleSecondaryButton(
                    text = "إلغاء وإغلاق الطلب",
                    onClick = { onAdvanceStatus(ride.id, RideStatus.CANCELLED) },
                    enabled = !isMutating,
                    testTag = "dismiss_no_drivers_ride_button"
                )
            }
        } else if (status == RideStatus.SEARCHING) {
            val wasDeclinedByDriver = ride.declinedDriverIds.isNotEmpty()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                CircularProgressIndicator(
                    color = if (wasDeclinedByDriver) colors.errorAccent else colors.accentBlue,
                    trackColor = colors.blueTint,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (wasDeclinedByDriver) "تم رفض الطلب، وجاري البحث عن عربية أخرى..."
                        else "جاري البحث عن أقرب شاتل...",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk
                    )
                    Text(
                        text = "من ${ride.pickupName} إلى ${ride.destinationName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            ShuttleCard(
                containerColor = if (wasDeclinedByDriver) colors.warningSoft else colors.blueTintSoft,
                borderColor = colors.blueBorder.copy(alpha = 0.7f),
                cornerRadius = 16.dp,
                padding = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (wasDeclinedByDriver) {
                        "اعتذر ${ride.declinedDriverIds.size} سائق عن الطلب — طلبك ما زال نشطاً ونبحث لك الآن عن عربية أخرى."
                    } else {
                        "جاري تأكيد أقرب شاتل في دريم لاند..."
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.headingInk
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "من ${ride.pickupName} إلى ${ride.destinationName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            ShuttleSecondaryButton(
                text = "إلغاء الطلب",
                onClick = { onAdvanceStatus(ride.id, RideStatus.CANCELLED) },
                enabled = !isMutating,
                testTag = "cancel_active_ride_button"
            )
        } else {
            ShuttleCard(
                containerColor = colors.subtleSurface,
                borderColor = colors.blueBorder.copy(alpha = 0.85f),
                cornerRadius = 22.dp,
                padding = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.blueTint)
                            .border(1.dp, colors.blueBorder, RoundedCornerShape(16.dp))
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_gemini_shuttle_vehicle),
                            contentDescription = "صورة العربية المخصصة",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 50.dp, height = 34.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = ride.driverName ?: "كابتن الفيومي",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = colors.headingInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!carNumber.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = PrimaryBlue
                                ) {
                                    Text(
                                        text = "شاتل $carNumber",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = PureWhite,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = ride.vehicleModel ?: "سوزوكي إسبريسو",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (!ride.vehiclePlate.isNullOrBlank()) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = colors.cardSurface,
                                    border = BorderStroke(1.dp, colors.blueBorder)
                                ) {
                                    Text(
                                        text = ride.vehiclePlate,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.headingInk,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        onClick = onOpenSafety,
                        shape = RoundedCornerShape(16.dp),
                        color = colors.errorSoft,
                        border = BorderStroke(1.dp, colors.errorAccent.copy(alpha = 0.35f)),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = "السلامة",
                                tint = colors.errorAccent,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "السلامة",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.errorAccent
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            if ((status == RideStatus.ASSIGNED || status == RideStatus.ARRIVED) && ride.pickupPin.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.blueTintSoft,
                    border = BorderStroke(1.dp, colors.accentBlue.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "كود تأكيد الركوب للسائق",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.headingInk
                            )
                            Text(
                                text = "أعطِ هذا الكود للكابتن عند الصعود لبدء الرحلة",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        FourBoxBluePinDisplay(
                            pin = ride.pickupPin,
                            boxSize = 36.dp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        onClick = onCallDriver,
                        shape = RoundedCornerShape(12.dp),
                        color = PrimaryBlue,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("passenger_voice_call_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Call,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "اتصال بالكابتن",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    RideChatButtonWithBadge(
                        label = "مراسلة الكابتن",
                        unreadCount = unreadChatCount,
                        onClick = onOpenChat,
                        modifier = Modifier.weight(1f),
                        testTag = "passenger_ride_chat_button"
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        onClick = onToggleAudioRecording,
                        enabled = true,
                        shape = RoundedCornerShape(12.dp),
                        color = if (isAudioRecording) colors.errorSoft else colors.blueTint,
                        border = BorderStroke(
                            1.dp,
                            if (isAudioRecording) colors.errorAccent.copy(alpha = 0.45f) else colors.blueBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("passenger_safety_audio_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = if (isAudioRecording) Icons.Outlined.StopCircle else Icons.Outlined.Mic,
                                contentDescription = if (isAudioRecording) "إيقاف تسجيل الأمان" else "بدء تسجيل الأمان",
                                tint = if (isAudioRecording) colors.errorAccent else colors.accentBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            val mins = recordingSeconds / 60
                            val secs = recordingSeconds % 60
                            Text(
                                text = if (isAudioRecording) {
                                    "إيقاف ${"%02d:%02d".format(mins, secs)}"
                                } else {
                                    "تسجيل صوتي آمن"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isAudioRecording) colors.errorAccent else colors.headingInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        onClick = onShareRide,
                        shape = RoundedCornerShape(12.dp),
                        color = colors.blueTintSoft,
                        border = BorderStroke(1.dp, colors.blueBorder),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = null,
                                tint = colors.accentBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "مشاركة الرحلة",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.headingInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (status == RideStatus.ASSIGNED || status == RideStatus.ARRIVED) {
                    ShuttleSecondaryButton(
                        text = "إلغاء",
                        onClick = { onAdvanceStatus(ride.id, RideStatus.CANCELLED) },
                        enabled = !isMutating,
                        modifier = Modifier.weight(1f),
                        testTag = "cancel_assigned_ride_button"
                    )
                    if (status == RideStatus.ARRIVED) {
                        Column(
                            modifier = Modifier
                                .weight(1.4f)
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = "سيبدأ السائق الرحلة من جهازه بعد إدخال كود الركوب",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                } else if (status == RideStatus.IN_PROGRESS) {
                    Text(
                        text = "الرحلة جارية • التعريفة ${ride.fareEgp.toInt()} ج.م تُحصّل عند الوصول",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.headingInk
                    )
                }
            }
        }
            }
        }
    }
}

@Composable
private fun DriverModePanel(
    onOpenDriverPortal: () -> Unit,
    onSwitchToRider: () -> Unit
) {
    val colors = ShuttleTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        ShuttleCard(
            containerColor = colors.blueTint,
            borderColor = colors.blueBorder,
            cornerRadius = 18.dp,
            padding = 14.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "وضع الشريك السائق",
                style = MaterialTheme.typography.titleMedium,
                color = colors.headingInk
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "سجّل بياناتك ومستنداتك ككابتن في الفيومي ترانسبورت أو تابع حالة طلبك.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        ShuttlePrimaryButton(
            text = "فتح بوابة السائق والتسجيل",
            onClick = onOpenDriverPortal,
            testTag = "open_driver_portal_button"
        )
        Spacer(modifier = Modifier.height(8.dp))
        ShuttleSecondaryButton(
            text = "العودة لوضع الراكب",
            onClick = onSwitchToRider,
            testTag = "switch_to_rider_button"
        )
    }
}
