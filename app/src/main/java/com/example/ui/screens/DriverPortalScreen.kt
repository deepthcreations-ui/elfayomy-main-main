package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.content.ClipData
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LocalTaxi
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DriverApplication
import com.example.data.model.DriverVehicle
import com.example.data.model.DreamlandCatalog
import com.example.data.model.DreamlandLocation
import com.example.data.model.RideBooking
import com.example.data.model.RideChatMessage
import com.example.data.model.RideMode
import com.example.data.model.RideStatus
import com.example.data.model.ShuttleDriver
import com.example.data.model.ShuttleFleetCar
import com.example.data.repository.ShuttleRepository
import com.example.ui.components.DreamlandGoogleMap
import com.example.ui.components.FourBoxBluePinInput
import com.example.ui.components.RideChatButtonWithBadge
import com.example.ui.components.RideChatModalSheet
import com.example.ui.components.ShuttleCard
import com.example.ui.components.ShuttlePrimaryButton
import com.example.ui.components.ShuttleSecondaryButton
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShuttleTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import kotlin.math.max
import kotlin.math.roundToInt

private enum class DriverPortalTab(val label: String, val icon: ImageVector) {
    HOME("الرئيسية", Icons.Outlined.LocalTaxi),
    RIDES("الرحلات", Icons.Outlined.History),
    VEHICLES("عربياتي", Icons.Outlined.DirectionsCar),
    EARNINGS("الأرباح", Icons.Outlined.AccountBalanceWallet),
    ACCOUNT("الحساب", Icons.Outlined.Person)
}

private data class DriverRouteStep(
    val instruction: String,
    val latitude: Double,
    val longitude: Double
)

private suspend fun fetchDriverRouteSteps(
    originLat: Double,
    originLng: Double,
    destinationLat: Double,
    destinationLng: Double,
    accessToken: String
): List<DriverRouteStep> = runCatching {
    if (accessToken.isBlank()) return@runCatching emptyList()
    val url = URL(
        "https://api.mapbox.com/directions/v5/mapbox/driving/" +
            "$originLng,$originLat;$destinationLng,$destinationLat" +
            "?steps=true&language=ar&overview=simplified&geometries=polyline&access_token=$accessToken"
    )
    val connection = (url.openConnection() as java.net.HttpURLConnection).apply {
        connectTimeout = 8_000
        readTimeout = 8_000
    }
    val body = connection.inputStream.bufferedReader().use { it.readText() }
    val route = JSONObject(body).getJSONArray("routes").optJSONObject(0) ?: return@runCatching emptyList()
    val legs = route.getJSONArray("legs")
    buildList {
        for (legIndex in 0 until legs.length()) {
            val steps = legs.getJSONObject(legIndex).getJSONArray("steps")
            for (stepIndex in 0 until steps.length()) {
                val step = steps.getJSONObject(stepIndex)
                val maneuver = step.getJSONObject("maneuver")
                val location = maneuver.getJSONArray("location")
                val instruction = maneuver.optString("instruction").ifBlank { "تابع السير على المسار" }
                add(DriverRouteStep(instruction, location.getDouble(1), location.getDouble(0)))
            }
        }
    }
}.getOrElse { emptyList() }

private fun formatLocalDistance(distanceKm: Double): String =
    if (distanceKm >= 1.0) String.format(java.util.Locale.US, "%.1f كم", distanceKm)
    else "${(distanceKm * 1000).roundToInt()} م"

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun DriverPortalScreen(
    application: DriverApplication,
    driverProfile: ShuttleDriver?,
    fleetDrivers: List<ShuttleDriver>,
    fleetCars: List<ShuttleFleetCar>,
    driverRides: List<RideBooking>,
    driverVehicles: List<DriverVehicle>,
    searchingRides: List<RideBooking>,
    searchingRidesError: String?,
    declinedRideIds: Set<String>,
    isDriverOnline: Boolean,
    canToggleDriverOnline: Boolean,
    isMutating: Boolean,
    currentLat: Double,
    currentLng: Double,
    hasLiveGpsFix: Boolean,
    hasLocationPermission: Boolean,
    currentUserId: String,
    repository: ShuttleRepository,
    scope: CoroutineScope,
    onToggleDriverOnline: (Boolean) -> Unit,
    onSelectGateQueue: (String?) -> Unit,
    onUpdateOnboardPassengers: (Int) -> Unit,
    onAcceptRide: (RideBooking) -> Unit,
    onDeclineRide: (String) -> Unit,
    onMarkArrived: (RideBooking) -> Unit,
    onStartTrip: (RideBooking, String) -> Unit,
    onCollectFare: (RideBooking) -> Unit,
    onCancelRide: (RideBooking) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSafety: () -> Unit,
    onSwitchToRider: () -> Unit,
    onRetrySearchingRides: () -> Unit,
    onCallRider: (RideBooking) -> Unit = {},
    onSubmitDriverVehicle: (String, String, String, String, Map<String, Uri>) -> Unit,
    onRequestDriverVehicleRemoval: (String) -> Unit,
    onSetActiveDriverVehicle: (String) -> Unit,
    externalRecenterTrigger: Int = 0,
    chatMessages: List<RideChatMessage> = emptyList(),
    unreadChatCount: Int = 0,
    onSendChatMessage: (RideBooking, String) -> Unit = { _, _ -> },
    onChatSheetOpenChange: (Boolean) -> Unit = {},
    chatError: String? = null,
    isSendingChat: Boolean = false,
    onRetryChat: () -> Unit = {},
    onDismissChatError: () -> Unit = {}
) {
    val colors = ShuttleTheme.colors
    var activeTab by remember { mutableStateOf(DriverPortalTab.HOME) }
    var showDriverMenu by rememberSaveable { mutableStateOf(false) }
    var recenterTrigger by remember { mutableIntStateOf(0) }
    LaunchedEffect(externalRecenterTrigger) {
        if (externalRecenterTrigger > 0) recenterTrigger += 1
    }
    val context = LocalContext.current

    val activeRide = remember(driverRides) {
        driverRides.firstOrNull {
            it.statusEnum in setOf(RideStatus.ASSIGNED, RideStatus.ARRIVED, RideStatus.IN_PROGRESS)
        }
    }

    val driverLat = driverProfile?.lat ?: currentLat
    val driverLng = driverProfile?.lng ?: currentLng

    val incomingRequest = remember(isDriverOnline, activeRide, searchingRides, declinedRideIds, driverLat, driverLng) {
        if (!isDriverOnline || activeRide != null) null
        else searchingRides
            .filter { it.id !in declinedRideIds }
            .minByOrNull { DreamlandCatalog.haversineKm(driverLat, driverLng, it.pickupLat, it.pickupLng) }
    }

    val completedRides = remember(driverRides) {
        driverRides.filter { it.statusEnum == RideStatus.COMPLETED }
    }
    val totalEarningsEgp = remember(completedRides) {
        completedRides.sumOf { it.fareEgp }
    }
    val onlineDriversCount = remember(fleetDrivers) {
        fleetDrivers.count { it.status == "available" || it.status == "busy" }
    }

    Scaffold(
        containerColor = colors.appBackground,
        topBar = {
            if (activeTab != DriverPortalTab.HOME) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().background(colors.cardSurface).statusBarsPadding().padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    IconButton(onClick = { showDriverMenu = true }) {
                        Icon(Icons.Outlined.Menu, contentDescription = "قائمة الكابتن", tint = colors.headingInk)
                    }
                    Text(activeTab.label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (activeTab) {
                DriverPortalTab.HOME -> DriverHomeMapTab(
                    context = context,
                    driverProfile = driverProfile,
                    fleetDrivers = fleetDrivers,
                    fleetCars = fleetCars,
                    activeRide = activeRide,
                    incomingRequest = incomingRequest,
                    searchingRidesError = searchingRidesError,
                    onRetrySearchingRides = onRetrySearchingRides,
                    onOpenDriverMenu = { showDriverMenu = true },
                    isDriverOnline = isDriverOnline,
                    canToggleDriverOnline = canToggleDriverOnline,
                    isMutating = isMutating,
                    onlineDriversCount = onlineDriversCount,
                    totalEarningsEgp = totalEarningsEgp,
                    driverLat = driverLat,
                    driverLng = driverLng,
                    hasLiveGpsFix = hasLiveGpsFix,
                    hasLocationPermission = hasLocationPermission,
                    recenterTrigger = recenterTrigger,
                    onRecenter = { recenterTrigger += 1 },
                    onToggleDriverOnline = onToggleDriverOnline,
                    onSelectGateQueue = onSelectGateQueue,
                    onUpdateOnboardPassengers = onUpdateOnboardPassengers,
                    onAcceptRide = onAcceptRide,
                    onDeclineRide = onDeclineRide,
                    onMarkArrived = onMarkArrived,
                    onStartTrip = onStartTrip,
                    onCollectFare = onCollectFare,
                    onCancelRide = onCancelRide,
                    onCallRider = onCallRider,
                    currentUserId = currentUserId,
                    chatMessages = chatMessages,
                    unreadChatCount = unreadChatCount,
                    onSendChatMessage = onSendChatMessage,
                    onChatSheetOpenChange = onChatSheetOpenChange,
                    chatError = chatError,
                    isSendingChat = isSendingChat,
                    onRetryChat = onRetryChat,
                    onDismissChatError = onDismissChatError
                )

                DriverPortalTab.RIDES -> DriverRidesTab(
                    activeRide = activeRide,
                    allRides = driverRides
                )

                DriverPortalTab.VEHICLES -> DriverVehiclesScreen(
                    vehicles = driverVehicles,
                    activeVehicleId = driverProfile?.activeVehicleId,
                    isDriverOnline = isDriverOnline,
                    isMutating = isMutating,
                    onSubmit = onSubmitDriverVehicle,
                    onRequestRemoval = onRequestDriverVehicleRemoval,
                    onSetActive = onSetActiveDriverVehicle
                )

                DriverPortalTab.EARNINGS -> DriverEarningsTab(
                    completedRides = completedRides,
                    totalEarningsEgp = totalEarningsEgp,
                    currentUserId = currentUserId,
                    driverProfile = driverProfile,
                    repository = repository,
                    scope = scope,
                    context = context
                )

                DriverPortalTab.ACCOUNT -> DriverAccountTab(
                    application = application,
                    driverProfile = driverProfile,
                    completedTripsCount = completedRides.size,
                    onOpenSafety = onOpenSafety,
                    onSwitchToRider = onSwitchToRider
                )
            }
        }
    }

    if (showDriverMenu) {
        ModalBottomSheet(
            onDismissRequest = { showDriverMenu = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.cardSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Text("قائمة الكابتن", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                Spacer(Modifier.height(10.dp))
                DriverPortalTab.entries.forEach { tab ->
                    DriverMenuRow(
                        icon = tab.icon,
                        title = tab.label,
                        selected = activeTab == tab,
                        onClick = { activeTab = tab; showDriverMenu = false }
                    )
                }
                DriverMenuRow(
                    icon = Icons.Outlined.Notifications,
                    title = "الإشعارات",
                    onClick = { showDriverMenu = false; onOpenNotifications() }
                )
                DriverMenuRow(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    title = "العودة لوضع الساكن",
                    onClick = { showDriverMenu = false; onSwitchToRider() }
                )
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun DriverMenuRow(
    icon: ImageVector,
    title: String,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    val colors = ShuttleTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) colors.blueTint else colors.cardSurface,
        border = if (selected) BorderStroke(1.dp, colors.blueBorder) else null,
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) colors.accentBlue else colors.headingInk)
            Spacer(Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium), color = colors.headingInk)
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun DriverHomeMapTab(
    context: Context,
    driverProfile: ShuttleDriver?,
    fleetDrivers: List<ShuttleDriver>,
    fleetCars: List<ShuttleFleetCar>,
    activeRide: RideBooking?,
    incomingRequest: RideBooking?,
    searchingRidesError: String?,
    onRetrySearchingRides: () -> Unit,
    onOpenDriverMenu: () -> Unit,
    isDriverOnline: Boolean,
    canToggleDriverOnline: Boolean,
    isMutating: Boolean,
    onlineDriversCount: Int,
    totalEarningsEgp: Double,
    driverLat: Double,
    driverLng: Double,
    hasLiveGpsFix: Boolean,
    hasLocationPermission: Boolean,
    recenterTrigger: Int,
    onRecenter: () -> Unit,
    onToggleDriverOnline: (Boolean) -> Unit,
    onSelectGateQueue: (String?) -> Unit,
    onUpdateOnboardPassengers: (Int) -> Unit,
    onAcceptRide: (RideBooking) -> Unit,
    onDeclineRide: (String) -> Unit,
    onMarkArrived: (RideBooking) -> Unit,
    onStartTrip: (RideBooking, String) -> Unit,
    onCollectFare: (RideBooking) -> Unit,
    onCancelRide: (RideBooking) -> Unit,
    onCallRider: (RideBooking) -> Unit = {},
    currentUserId: String = "",
    chatMessages: List<RideChatMessage> = emptyList(),
    unreadChatCount: Int = 0,
    onSendChatMessage: (RideBooking, String) -> Unit = { _, _ -> },
    onChatSheetOpenChange: (Boolean) -> Unit = {},
    chatError: String? = null,
    isSendingChat: Boolean = false,
    onRetryChat: () -> Unit = {},
    onDismissChatError: () -> Unit = {}
) {
    val colors = ShuttleTheme.colors
    val floatingSurface = colors.cardSurface.copy(alpha = if (colors.isDark) 0.94f else 0.98f)
    val floatingBorder = if (colors.isDark) colors.blueBorder else colors.borderLight

    var showRidePanel by rememberSaveable(activeRide?.id, incomingRequest?.id) { mutableStateOf(false) }
    var is3DMode by rememberSaveable { mutableStateOf(false) }
    var mapControlsExpanded by rememberSaveable { mutableStateOf(false) }
    var showDriverChatSheet by rememberSaveable(activeRide?.id) { mutableStateOf(false) }
    var routeSteps by remember(activeRide?.id, activeRide?.status) { mutableStateOf(emptyList<DriverRouteStep>()) }
    var routeStepIndex by remember(activeRide?.id, activeRide?.status) { mutableIntStateOf(0) }

    LaunchedEffect(showDriverChatSheet) {
        onChatSheetOpenChange(showDriverChatSheet)
    }
    DisposableEffect(Unit) {
        onDispose { onChatSheetOpenChange(false) }
    }

    LaunchedEffect(incomingRequest?.id) {
        if (incomingRequest != null) showRidePanel = true
    }

    val navTarget = when (activeRide?.statusEnum) {
        RideStatus.ASSIGNED -> activeRide.pickupLat to activeRide.pickupLng
        RideStatus.IN_PROGRESS -> activeRide.destinationLat to activeRide.destinationLng
        else -> null
    }
    LaunchedEffect(activeRide?.id, activeRide?.status, navTarget) {
        routeStepIndex = 0
        routeSteps = emptyList()
        if (navTarget != null) {
            val token = context.getString(com.example.R.string.mapbox_access_token)
            routeSteps = withContext(Dispatchers.IO) {
                fetchDriverRouteSteps(driverLat, driverLng, navTarget.first, navTarget.second, token)
            }
        }
    }

    LaunchedEffect(driverLat, driverLng, routeSteps, routeStepIndex) {
        val step = routeSteps.getOrNull(routeStepIndex) ?: return@LaunchedEffect
        val distanceToManeuver = DreamlandCatalog.haversineKm(driverLat, driverLng, step.latitude, step.longitude) * 1000.0
        if (distanceToManeuver <= 35.0 && routeStepIndex < routeSteps.lastIndex) {
            routeStepIndex += 1
        }
    }

    val focusRide = activeRide ?: incomingRequest
    val mapPickup = remember(focusRide) {
        focusRide?.let {
            DreamlandLocation(
                id = "ride_pickup",
                name = it.pickupName,
                area = it.buildingDetails.ifBlank { "نقطة الالتقاط" },
                latitude = it.pickupLat,
                longitude = it.pickupLng
            )
        } ?: DreamlandCatalog.places.first()
    }
    val mapDestination = remember(focusRide) {
        focusRide?.let {
            DreamlandLocation(
                id = "ride_dest",
                name = it.destinationName,
                area = "الوجهة",
                latitude = it.destinationLat,
                longitude = it.destinationLng
            )
        } ?: DreamlandCatalog.places.last()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        DreamlandGoogleMap(
            pickup = mapPickup,
            destination = mapDestination,
            currentLat = driverLat,
            currentLng = driverLng,
            hasLiveGpsFix = hasLiveGpsFix,
            hasLocationPermission = hasLocationPermission,
            fleetCars = fleetCars,
            selectedCarNumber = driverProfile?.carNumber,
            assignedDriverId = driverProfile?.id,
            activeRideStatus = activeRide?.statusEnum,
            recenterTrigger = recenterTrigger,
            is3DMode = is3DMode,
            showTurnGuidance = false,
            topOverlayPadding = 92.dp,
            onLandmarkTapped = {},
            onFleetCarTapped = {},
            modifier = Modifier.fillMaxSize()
        )

        // Top Floating Captain HUD (Slimmer pills so the map stays unobstructed)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(end = 60.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = floatingSurface,
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.dp, floatingBorder)
                    ) {
                        IconButton(
                            onClick = onOpenDriverMenu,
                            modifier = Modifier.testTag("driver_menu_button")
                        ) {
                            Icon(Icons.Outlined.Menu, contentDescription = "قائمة الكابتن", tint = colors.headingInk)
                        }
                    }

                    val statusLabel = when {
                        activeRide != null -> "في رحلة"
                        isDriverOnline -> "متاح للطلبات"
                        else -> "خارج الخدمة"
                    }
                    val statusColor = when {
                        activeRide != null -> colors.accentBlue
                        isDriverOnline -> colors.successAccent
                        else -> colors.textSecondary
                    }
                    Surface(
                        onClick = { showRidePanel = true },
                        shape = RoundedCornerShape(999.dp),
                        color = floatingSurface,
                        shadowElevation = 4.dp,
                        border = BorderStroke(
                            1.dp,
                            if (isDriverOnline || activeRide != null) statusColor.copy(alpha = 0.5f) else floatingBorder
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(statusColor.copy(alpha = 0.22f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(statusColor)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.headingInk,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(shape = RoundedCornerShape(999.dp), color = colors.successSoft) {
                                Text(
                                    text = "${totalEarningsEgp.toInt()} ج.م",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = colors.successAccent,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                // Compact live status / turn-by-turn hint pill
                if (activeRide != null) {
                    val activeStep = routeSteps.getOrNull(routeStepIndex)
                    val navPillText = when (activeRide.statusEnum) {
                        RideStatus.ARRIVED -> "وصلت لنقطة الالتقاء • اطلب كود التأكيد"
                        else -> activeStep?.instruction?.takeIf { it.isNotBlank() }
                            ?: if (activeRide.statusEnum == RideStatus.IN_PROGRESS) {
                                "إلى ${activeRide.destinationName}"
                            } else {
                                "إلى ${activeRide.pickupName}"
                            }
                    }
                    Surface(
                        onClick = { showRidePanel = true },
                        shape = RoundedCornerShape(999.dp),
                        color = colors.cardSurface.copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, colors.blueBorder),
                        shadowElevation = 2.dp
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Navigation,
                                contentDescription = null,
                                tint = colors.accentBlue,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = navPillText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.headingInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    val gateLabel = when (driverProfile?.currentGateId) {
                        "gate_2" -> "بوابة 2"
                        "gate_3" -> "بوابة 3"
                        else -> if (isDriverOnline) "تجوال حر" else "غير متاح"
                    }
                    Surface(
                        onClick = { showRidePanel = true },
                        shape = RoundedCornerShape(999.dp),
                        color = floatingSurface.copy(alpha = 0.88f),
                        shadowElevation = 2.dp,
                        border = BorderStroke(1.dp, floatingBorder)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "$onlineDriversCount كابتن نشط • $gateLabel",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Expandable Single Map Control Button (2D/3D, MyLocation, Google Maps)
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = floatingSurface.copy(alpha = 0.94f),
                shadowElevation = 5.dp,
                border = BorderStroke(1.dp, floatingBorder),
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                AnimatedContent(
                    targetState = mapControlsExpanded,
                    label = "driver_map_controls_capsule"
                ) { expanded ->
                    if (!expanded) {
                        IconButton(
                            onClick = { mapControlsExpanded = true },
                            modifier = Modifier.testTag("driver_map_controls_expand_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = "فتح أدوات الخريطة",
                                tint = colors.accentBlue,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    } else {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(4.dp)
                        ) {
                            Surface(
                                onClick = { mapControlsExpanded = false },
                                shape = CircleShape,
                                color = colors.blueTint,
                                border = BorderStroke(1.dp, colors.blueBorder),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("driver_map_controls_collapse_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.KeyboardArrowUp,
                                        contentDescription = "طي أدوات الخريطة",
                                        tint = colors.accentBlue,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = { is3DMode = !is3DMode },
                                shape = CircleShape,
                                color = if (is3DMode) PrimaryBlue else colors.subtleSurface,
                                border = BorderStroke(1.dp, if (is3DMode) PrimaryBlue else floatingBorder),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("driver_map_3d_toggle_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (is3DMode) "3D" else "2D",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                        color = if (is3DMode) PureWhite else colors.headingInk
                                    )
                                }
                            }

                            Surface(
                                onClick = onRecenter,
                                shape = CircleShape,
                                color = colors.subtleSurface,
                                border = BorderStroke(1.dp, floatingBorder),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("driver_map_recenter_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Outlined.MyLocation,
                                        contentDescription = "موقعي",
                                        tint = colors.accentBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            if (activeRide != null) {
                                val navLat = if (activeRide.statusEnum == RideStatus.IN_PROGRESS) activeRide.destinationLat else activeRide.pickupLat
                                val navLng = if (activeRide.statusEnum == RideStatus.IN_PROGRESS) activeRide.destinationLng else activeRide.pickupLng
                                Surface(
                                    onClick = { launchTurnByTurnNavigation(context, navLat, navLng) },
                                    shape = CircleShape,
                                    color = PrimaryBlue,
                                    shadowElevation = 3.dp,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("driver_map_google_nav_button")
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            Icons.Outlined.Navigation,
                                            contentDescription = "فتح خرائط Google",
                                            tint = PureWhite,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Maps",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = PureWhite,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Upgraded Compact Bottom Driver Card
        val bottomAccent = when {
            searchingRidesError != null -> colors.errorAccent
            incomingRequest != null -> colors.accentBlue
            activeRide != null -> colors.accentBlue
            isDriverOnline -> colors.successAccent
            else -> colors.textSecondary
        }
        val activeStandLabel = when {
            activeRide != null -> "${activeRide.pickupName} ← ${activeRide.destinationName}"
            !isDriverOnline -> "اضغط لتفعيل التوفر واستقبال طلبات السكان"
            driverProfile?.currentGateId == "gate_2" -> "مثبّت على بوابة 2 • اضغط للتغيير أو الإيقاف"
            driverProfile?.currentGateId == "gate_3" -> "مثبّت على بوابة 3 • اضغط للتغيير أو الإيقاف"
            else -> "تجوال حر (GPS) • ${driverProfile?.onboardPassengerCount ?: 0}/4 ركاب معك"
        }
        Surface(
            onClick = { showRidePanel = true },
            shape = RoundedCornerShape(24.dp),
            color = colors.cardSurface.copy(alpha = 0.97f),
            shadowElevation = 10.dp,
            border = BorderStroke(
                1.dp,
                if (isDriverOnline || incomingRequest != null) bottomAccent.copy(alpha = 0.45f) else floatingBorder
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("driver_bottom_status_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.borderLight)
                        .align(Alignment.CenterHorizontally)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(bottomAccent.copy(alpha = 0.14f))
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(bottomAccent)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                searchingRidesError != null -> "تعذر تحميل الطلبات"
                                incomingRequest != null -> "طلب جديد • ${incomingRequest.fareEgp.toInt()} ج.م"
                                activeRide != null -> "${activeRide.statusEnum.arabicLabel} • ${activeRide.destinationName}"
                                isDriverOnline -> "متاح لاستقبال الطلبات"
                                else -> "أنت خارج الخدمة حالياً"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (searchingRidesError != null) colors.errorAccent else colors.headingInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (incomingRequest != null) "اضغط الآن لمراجعة تفاصيل الطلب والقبول" else activeStandLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    if (activeRide == null && incomingRequest == null) {
                        Surface(
                            onClick = { onToggleDriverOnline(!isDriverOnline) },
                            enabled = canToggleDriverOnline,
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDriverOnline) colors.errorSoft else PrimaryBlue,
                            border = if (isDriverOnline) BorderStroke(1.dp, colors.errorAccent.copy(alpha = 0.35f)) else null,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("driver_quick_availability_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = if (isDriverOnline) "إيقاف" else "تفعيل",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isDriverOnline) colors.errorAccent else PureWhite
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.blueTint,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.KeyboardArrowUp,
                                    contentDescription = "فتح تفاصيل الرحلة",
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showRidePanel) {
            ModalBottomSheet(
                onDismissRequest = { showRidePanel = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = colors.cardSurface
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp)
                ) {
                    if (searchingRidesError != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.errorSoft,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.errorAccent.copy(alpha = 0.25f))
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp)) {
                                Text(searchingRidesError, modifier = Modifier.weight(1f).padding(vertical = 10.dp), color = colors.errorAccent, style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = onRetrySearchingRides) { Text("إعادة المحاولة", color = colors.accentBlue, maxLines = 1) }
                            }
                        }
                    }
                    when {
                        activeRide != null -> ActiveCaptainRideSheet(
                            ride = activeRide,
                            driverLat = driverLat,
                            driverLng = driverLng,
                            isMutating = isMutating,
                            unreadChatCount = unreadChatCount,
                            onMarkArrived = { onMarkArrived(activeRide) },
                            onStartTrip = { pin -> onStartTrip(activeRide, pin) },
                            onCollectFare = { onCollectFare(activeRide) },
                            onCancelRide = { onCancelRide(activeRide) },
                            onCallRider = { onCallRider(activeRide) },
                            onOpenChat = {
                                showRidePanel = false
                                showDriverChatSheet = true
                            }
                        )
                        incomingRequest != null -> IncomingRideRequestSheet(
                            ride = incomingRequest,
                            driverLat = driverLat,
                            driverLng = driverLng,
                            isMutating = isMutating,
                            onAccept = { onAcceptRide(incomingRequest) },
                            onDecline = { onDeclineRide(incomingRequest.id) }
                        )
                        !isDriverOnline -> {
                            Text("أنت خارج الخدمة حالياً", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                            Text(
                                "عند تفعيل التوفر، يُحدّث التطبيق موقعك لاستقبال الطلبات ومتابعة الرحلة، حتى عند تشغيل التطبيق في الخلفية. يظهر إشعار مستمر، ويتوقف التتبع عند إيقاف التوفر.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                            ShuttlePrimaryButton(text = "ابدأ استقبال الرحلات", onClick = { onToggleDriverOnline(true) }, enabled = canToggleDriverOnline)
                        }
                        else -> OnlineIdleControlsSheet(
                            driverProfile = driverProfile,
                            fleetDrivers = fleetDrivers,
                            onboardCount = driverProfile?.onboardPassengerCount ?: 0,
                            onSelectGateQueue = onSelectGateQueue,
                            onUpdateOnboardPassengers = onUpdateOnboardPassengers,
                            onGoOffline = {
                                onToggleDriverOnline(false)
                                showRidePanel = false
                            },
                            canGoOffline = canToggleDriverOnline
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }

        if (showDriverChatSheet && activeRide != null) {
            RideChatModalSheet(
                ride = activeRide,
                messages = chatMessages,
                currentUserId = currentUserId,
                isDriver = true,
                peerName = "راكب الفيومي",
                onSendMessage = { text -> onSendChatMessage(activeRide, text) },
                onDismiss = { showDriverChatSheet = false },
                chatError = chatError,
                isSending = isSendingChat,
                onRetry = onRetryChat,
                onDismissError = onDismissChatError
            )
        }
    }
}

@Composable
private fun OnlineIdleControlsSheet(
    driverProfile: ShuttleDriver?,
    fleetDrivers: List<ShuttleDriver>,
    onboardCount: Int,
    onSelectGateQueue: (String?) -> Unit,
    onUpdateOnboardPassengers: (Int) -> Unit,
    onGoOffline: () -> Unit,
    canGoOffline: Boolean
) {
    val colors = ShuttleTheme.colors
    val currentGate = driverProfile?.currentGateId
    val gate2Queue = fleetDrivers.filter { it.currentGateId == "gate_2" && it.status == "available" }.sortedBy { it.updatedAt }
    val gate3Queue = fleetDrivers.filter { it.currentGateId == "gate_3" && it.status == "available" }.sortedBy { it.updatedAt }
    val queuePosition = when (currentGate) {
        "gate_2" -> gate2Queue.indexOfFirst { it.userId == driverProfile.userId }.takeIf { it >= 0 }?.plus(1)
        "gate_3" -> gate3Queue.indexOfFirst { it.userId == driverProfile.userId }.takeIf { it >= 0 }?.plus(1)
        else -> null
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Text(
                    text = "متاح لاستقبال الطلبات",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.successAccent
                )
                Text(
                    text = if (queuePosition != null) "دورك في الطابور: #$queuePosition" else "في انتظار طلبات السكان القريبين...",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            TextButton(onClick = onGoOffline, enabled = canGoOffline) {
                Icon(Icons.Outlined.PowerSettingsNew, contentDescription = null, tint = colors.errorAccent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("إيقاف", color = colors.errorAccent, fontWeight = FontWeight.Bold)
            }
        }

        // 2x2 Operational Mode & Stand Selector (إيقاف، بوابة 2، بوابة 3، تجوال حر)
        Text(
            text = "وضع التواجد وطابور البوابات",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = colors.headingInk
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GateChip(
                    title = "إيقاف الخدمة",
                    selected = false,
                    isDestructive = true,
                    enabled = canGoOffline,
                    onClick = onGoOffline,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("driver_stand_offline_chip")
                )
                GateChip(
                    title = "تجوال حر (GPS)",
                    selected = currentGate == null,
                    onClick = { onSelectGateQueue(null) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("driver_stand_free_roam_chip")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GateChip(
                    title = "بوابة 2 (${gate2Queue.size})",
                    selected = currentGate == "gate_2",
                    onClick = { onSelectGateQueue("gate_2") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("driver_stand_gate_2_chip")
                )
                GateChip(
                    title = "بوابة 3 (${gate3Queue.size})",
                    selected = currentGate == "gate_3",
                    onClick = { onSelectGateQueue("gate_3") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("driver_stand_gate_3_chip")
                )
            }
        }

        // Shared Ride Onboard Passenger Counter ("تحميل للفرد")
        ShuttleCard(
            containerColor = colors.blueTintSoft,
            borderColor = colors.blueBorder,
            cornerRadius = 16.dp,
            padding = 12.dp
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ركاب التحميل معك الآن",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk
                    )
                    Text(
                        text = "متاح ${4 - onboardCount} مقاعد فاضية للسكان",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onUpdateOnboardPassengers(-1) },
                        enabled = onboardCount > 0
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = colors.cardSurface,
                            border = BorderStroke(1.dp, colors.borderLight),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Remove, contentDescription = "نقص راكب", tint = colors.headingInk, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Text(
                        text = "$onboardCount / 4",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    IconButton(
                        onClick = { onUpdateOnboardPassengers(1) },
                        enabled = onboardCount < 4
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = PrimaryBlue,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Add, contentDescription = "إضافة راكب", tint = PureWhite, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GateChip(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDestructive: Boolean = false,
    enabled: Boolean = true
) {
    val colors = ShuttleTheme.colors
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = when {
            isDestructive -> colors.errorSoft
            selected -> colors.blueTint
            else -> colors.subtleSurface
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = when {
                isDestructive -> colors.errorAccent.copy(alpha = 0.45f)
                selected -> colors.accentBlue
                else -> colors.borderLight
            }
        ),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = when {
                    isDestructive -> colors.errorAccent
                    selected -> colors.headingInk
                    else -> colors.textSecondary
                },
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun IncomingRideRequestSheet(
    ride: RideBooking,
    driverLat: Double,
    driverLng: Double,
    isMutating: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val colors = ShuttleTheme.colors
    val pickupDistKm = DreamlandCatalog.haversineKm(driverLat, driverLng, ride.pickupLat, ride.pickupLng)
    val isWithinCorridor = pickupDistKm <= 50.0
    val pickupDistText = formatLocalDistance(pickupDistKm)
    val etaMin = max(1, (pickupDistKm * 2.5).roundToInt())

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.blueTint,
                border = BorderStroke(1.dp, colors.blueBorder)
            ) {
                Text(
                    text = "طلب رحلة جديد • ${ride.rideModeEnum.arabicLabel}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.headingInk,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Text(
                text = "${ride.fareEgp.toInt()} ج.م",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.successAccent
            )
        }

        ShuttleCard(
            containerColor = colors.subtleSurface,
            borderColor = colors.borderLight,
            cornerRadius = 16.dp,
            padding = 12.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "الالتقاط: ${ride.pickupName}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.headingInk
                )
                if (ride.buildingDetails.isNotBlank()) {
                    Text(
                        text = "التفاصيل: ${ride.buildingDetails}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                Text(
                    text = "الوجهة: ${ride.destinationName}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary
                )
                Text(
                    text = if (isWithinCorridor) {
                        "يبعد عنك $pickupDistText • الوصول خلال $etaMin د • مسافة الرحلة ${ride.distanceKm} كم"
                    } else {
                        "مسافة الرحلة: ${ride.distanceKm} كم • المدة المتوقعة ~${ride.durationMinutes} د"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.accentBlue
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ShuttleSecondaryButton(
                text = "رفض",
                onClick = onDecline,
                enabled = !isMutating,
                modifier = Modifier.weight(0.8f)
            )
            ShuttlePrimaryButton(
                text = "قبول الرحلة",
                onClick = onAccept,
                enabled = !isMutating,
                isLoading = isMutating,
                modifier = Modifier.weight(1.4f)
            )
        }
    }
}

@Composable
private fun ActiveCaptainRideSheet(
    ride: RideBooking,
    driverLat: Double,
    driverLng: Double,
    isMutating: Boolean,
    unreadChatCount: Int = 0,
    onMarkArrived: () -> Unit,
    onStartTrip: (String) -> Unit,
    onCollectFare: () -> Unit,
    onCancelRide: () -> Unit,
    onCallRider: () -> Unit = {},
    onOpenChat: () -> Unit = {}
) {
    val colors = ShuttleTheme.colors
    val context = LocalContext.current
    val status = ride.statusEnum
    var pinInput by remember(ride.id) { mutableStateOf("") }
    var confirmEndEarlyDialog by remember { mutableStateOf(false) }

    val distToPickupKm = DreamlandCatalog.haversineKm(driverLat, driverLng, ride.pickupLat, ride.pickupLng)
    val distToDestKm = DreamlandCatalog.haversineKm(driverLat, driverLng, ride.destinationLat, ride.destinationLng)
    val isNearDestination = distToDestKm <= 0.15

    if (confirmEndEarlyDialog) {
        AlertDialog(
            onDismissRequest = { confirmEndEarlyDialog = false },
            containerColor = colors.cardSurface,
            title = { Text("تأكيد إلغاء الرحلة", color = colors.headingInk) },
            text = { Text("هل تريد إلغاء هذه الرحلة وإتاحة حسابك لاستقبال طلبات جديدة؟", color = colors.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    confirmEndEarlyDialog = false
                    onCancelRide()
                }) {
                    Text("نعم، إلغاء", color = colors.errorAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmEndEarlyDialog = false }) {
                    Text("تراجع", color = colors.textSecondary)
                }
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (status == RideStatus.ARRIVED) colors.successSoft else colors.blueTint,
                border = BorderStroke(1.dp, if (status == RideStatus.ARRIVED) colors.successAccent.copy(alpha = 0.4f) else colors.blueBorder)
            ) {
                Text(
                    text = when (status) {
                        RideStatus.ASSIGNED -> "في الطريق إلى الساكن"
                        RideStatus.ARRIVED -> "وصلت لنقطة الالتقاء"
                        RideStatus.IN_PROGRESS -> "الرحلة جارية"
                        else -> status.arabicLabel
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (status == RideStatus.ARRIVED) colors.successAccent else colors.headingInk,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            Text(
                text = "${ride.fareEgp.toInt()} ج.م • ${ride.rideModeEnum.arabicLabel}",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.headingInk
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            ShuttleSecondaryButton(
                text = "اتصال بالراكب",
                onClick = onCallRider,
                leadingIcon = Icons.Outlined.Call,
                modifier = Modifier.weight(1f),
                testTag = "driver_voice_call_button"
            )
            RideChatButtonWithBadge(
                label = "مراسلة الراكب",
                unreadCount = unreadChatCount,
                onClick = onOpenChat,
                modifier = Modifier.weight(1f),
                testTag = "driver_ride_chat_button"
            )
        }

        ShuttleCard(
            containerColor = colors.subtleSurface,
            borderColor = colors.borderLight,
            cornerRadius = 16.dp,
            padding = 12.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "من: ${ride.pickupName}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.headingInk
                )
                if (ride.buildingDetails.isNotBlank()) {
                    Text("العنوان: ${ride.buildingDetails}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
                Text(
                    text = "إلى: ${ride.destinationName}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary
                )
                if (status == RideStatus.ASSIGNED) {
                    val arrivalText = if (distToPickupKm <= 50.0) {
                        val etaMin = max(1, (distToPickupKm * 2.5).roundToInt())
                        "المتبقي للوصول للساكن: ${formatLocalDistance(distToPickupKm)} • ~$etaMin د (تأكيد تلقائي عند 50م)"
                    } else {
                        "توجه لنقطة الالتقاء • مسافة الرحلة ${ride.distanceKm} كم"
                    }
                    Text(
                        text = arrivalText,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.accentBlue
                    )
                } else if (status == RideStatus.IN_PROGRESS) {
                    val destText = when {
                        isNearDestination -> "وصلت إلى الوجهة • جاهز لتحصيل التعريفة"
                        distToDestKm <= 50.0 -> "المتبقي للوجهة: ${formatLocalDistance(distToDestKm)}"
                        else -> "في الطريق إلى ${ride.destinationName} • ${ride.distanceKm} كم"
                    }
                    Text(
                        text = destText,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isNearDestination) colors.successAccent else colors.accentBlue
                    )
                }
            }
        }

        when (status) {
            RideStatus.ASSIGNED -> {
                ShuttlePrimaryButton(
                    text = "أنا وصلت لنقطة الالتقاء",
                    onClick = onMarkArrived,
                    enabled = !isMutating,
                    isLoading = isMutating
                )
            }

            RideStatus.ARRIVED -> {
                FourBoxBluePinInput(
                    pin = pinInput,
                    onPinChange = { pinInput = it }
                )
                ShuttlePrimaryButton(
                    text = "ابدأ الرحلة",
                    onClick = { onStartTrip(pinInput) },
                    enabled = !isMutating && pinInput.length == 4,
                    isLoading = isMutating
                )
            }

            RideStatus.IN_PROGRESS -> {
                if (!ride.safetyAudioDisabledByRider) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.blueTintSoft,
                        border = BorderStroke(1.dp, colors.blueBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = colors.accentBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "تسجيل الأمان الصوتي نشط تلقائياً (إيقافه متاح للراكب فقط)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.headingInk
                            )
                        }
                    }
                }
                // Navigation button to destination
                ShuttlePrimaryButton(
                    text = "افتح الاتجاهات في Google Maps",
                    onClick = {
                        launchTurnByTurnNavigation(
                            context = context,
                            lat = ride.destinationLat,
                            lng = ride.destinationLng
                        )
                    },
                    enabled = !isMutating,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (isNearDestination) {
                    ShuttlePrimaryButton(
                        text = "تحصيل التعريفة (${ride.fareEgp.toInt()} ج.م) وإنهاء الرحلة",
                        onClick = onCollectFare,
                        enabled = !isMutating,
                        isLoading = isMutating,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    ShuttleCard(
                        containerColor = colors.blueTintSoft,
                        borderColor = colors.blueBorder,
                        cornerRadius = 14.dp,
                        padding = 12.dp
                    ) {
                        Text(
                            text = "تحصيل التعريفة (${ride.fareEgp.toInt()} ج.م) يظهر تلقائياً عند الوصول للوجهة",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.headingInk
                        )
                    }
                    // Allow explicit collection if GPS is inaccurate indoors/near gates
                    ShuttleSecondaryButton(
                        text = "وصلت للوجهة • تحصيل ${ride.fareEgp.toInt()} ج.م",
                        onClick = onCollectFare,
                        enabled = !isMutating
                    )
                }
            }

            else -> Unit
        }

        TextButton(
            onClick = { confirmEndEarlyDialog = true },
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text("إلغاء الرحلة", style = MaterialTheme.typography.labelMedium, color = colors.errorAccent)
        }
    }
}

@Composable
private fun DriverRidesTab(
    activeRide: RideBooking?,
    allRides: List<RideBooking>
) {
    val colors = ShuttleTheme.colors
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        if (activeRide != null) {
            Text("الرحلة الحالية", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.accentBlue)
            RideSummaryCard(activeRide)
        }
        Text("السجل", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
        val pastRides = allRides.filter { it.id != activeRide?.id }
        if (pastRides.isEmpty()) {
            ShuttleCard(containerColor = colors.subtleSurface, borderColor = colors.borderLight, cornerRadius = 16.dp, padding = 16.dp) {
                Text("لا توجد رحلات مكتملة حتى الآن.", color = colors.textSecondary)
            }
        } else {
            pastRides.forEach { RideSummaryCard(it) }
        }
    }
}

@Composable
private fun RideSummaryCard(ride: RideBooking) {
    val colors = ShuttleTheme.colors
    ShuttleCard(containerColor = colors.cardSurface, borderColor = colors.borderLight, cornerRadius = 16.dp, padding = 14.dp) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(ride.statusEnum.arabicLabel, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = colors.accentBlue)
            Text("${ride.fareEgp.toInt()} ج.م • ${ride.rideModeEnum.arabicLabel}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text("${ride.pickupName} ← ${ride.destinationName}", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
        Text("${ride.distanceKm} كم", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
    }
}

@Composable
private fun DriverEarningsTab(
    completedRides: List<RideBooking>,
    totalEarningsEgp: Double,
    currentUserId: String,
    driverProfile: ShuttleDriver?,
    repository: ShuttleRepository,
    scope: CoroutineScope,
    context: Context
) {
    val colors = ShuttleTheme.colors
    var pendingReportFormat by rememberSaveable { mutableStateOf<ShuttleRepository.ReportFormat?>(null) }
    var showStoragePermissionHelp by remember { mutableStateOf(false) }

    val exportReport: (ShuttleRepository.ReportFormat) -> Unit = { format ->
        scope.launch {
            repository.generateShiftReport(
                driverId = currentUserId,
                shiftId = driverProfile?.shiftId ?: driverProfile?.id ?: currentUserId,
                format = format,
                context = context
            ).fold(
                onSuccess = { uri ->
                    val mimeType = if (format == ShuttleRepository.ReportFormat.PDF) "application/pdf"
                    else "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = mimeType
                        putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = ClipData.newUri(context.contentResolver, "تقرير الوردية", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "مشاركة تقرير الوردية"))
                    }.onFailure {
                        Toast.makeText(context, "تم حفظ التقرير في مجلد التنزيلات", Toast.LENGTH_LONG).show()
                    }
                },
                onFailure = { error ->
                    Toast.makeText(context, error.message ?: "تعذر إنشاء التقرير", Toast.LENGTH_LONG).show()
                }
            )
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val format = pendingReportFormat
        pendingReportFormat = null
        if (granted && format != null) exportReport(format)
        else if (!granted) showStoragePermissionHelp = true
    }

    val requestReportExport: (ShuttleRepository.ReportFormat) -> Unit = { format ->
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingReportFormat = format
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else exportReport(format)
    }
    val privateEarnings = completedRides.filter { it.rideModeEnum == RideMode.PRIVATE }.sumOf { it.fareEgp }
    val sharedEarnings = completedRides.filter { it.rideModeEnum == RideMode.SHARED }.sumOf { it.fareEgp }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        if (showStoragePermissionHelp) {
            AlertDialog(
                onDismissRequest = { showStoragePermissionHelp = false },
                containerColor = colors.cardSurface,
                title = { Text("صلاحية حفظ التقرير", color = colors.headingInk) },
                text = { Text("على هذا الإصدار من أندرويد، يحتاج حفظ التقرير في التنزيلات إلى صلاحية الملفات. فعّلها من إعدادات التطبيق ثم أعد التصدير.", color = colors.textSecondary) },
                confirmButton = {
                    TextButton(onClick = {
                        showStoragePermissionHelp = false
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        })
                    }) { Text("فتح الإعدادات", color = colors.accentBlue) }
                },
                dismissButton = {
                    TextButton(onClick = { showStoragePermissionHelp = false }) { Text("إغلاق", color = colors.textSecondary) }
                }
            )
        }

        ShuttleCard(containerColor = colors.blueTint, borderColor = colors.blueBorder, cornerRadius = 20.dp, padding = 18.dp) {
            Text("إجمالي التحصيل النقدي", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            Spacer(modifier = Modifier.height(4.dp))
            Text("${totalEarningsEgp.toInt()} ج.م", style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
            Spacer(modifier = Modifier.height(6.dp))
            Text("عدد الرحلات المكتملة: ${completedRides.size} رحلة", style = MaterialTheme.typography.bodySmall, color = colors.accentBlue)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ShuttleCard(containerColor = colors.cardSurface, borderColor = colors.borderLight, cornerRadius = 16.dp, padding = 14.dp, modifier = Modifier.weight(1f)) {
                Text("مخصوص", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                Text("${privateEarnings.toInt()} ج.م", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
            }
            ShuttleCard(containerColor = colors.cardSurface, borderColor = colors.borderLight, cornerRadius = 16.dp, padding = 14.dp, modifier = Modifier.weight(1f)) {
                Text("تحميل للفرد", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                Text("${sharedEarnings.toInt()} ج.م", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
            }
        }

        ShuttleCard(containerColor = colors.cardSurface, borderColor = colors.borderLight, cornerRadius = 16.dp, padding = 14.dp) {
            Text("طرق الدفع المعتمدة", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
            Spacer(modifier = Modifier.height(4.dp))
            Text("التحصيل حالياً نقداً (كاش) مباشرة عند الوصول وفق تعريفة اتحاد ملاك دريم لاند.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }

        // Export Report Buttons
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "تصدير تقرير الوردية",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.headingInk
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ShuttlePrimaryButton(
                    text = "PDF",
                    onClick = { requestReportExport(ShuttleRepository.ReportFormat.PDF) },
                    enabled = completedRides.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                )
                ShuttleSecondaryButton(
                    text = "Excel",
                    onClick = { requestReportExport(ShuttleRepository.ReportFormat.EXCEL) },
                    enabled = completedRides.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
@Composable
private fun DriverAccountTab(
    application: DriverApplication,
    driverProfile: ShuttleDriver?,
    completedTripsCount: Int,
    onOpenSafety: () -> Unit,
    onSwitchToRider: () -> Unit
) {
    val colors = ShuttleTheme.colors
    val fullName = listOf(application.firstName, application.fatherName, application.familyName)
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .ifBlank { driverProfile?.fullName ?: "كابتن دريم لاند" }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .verticalScroll(rememberScrollState())
    ) {

        ShuttleCard(containerColor = colors.blueTint, borderColor = colors.blueBorder, cornerRadius = 20.dp, padding = 16.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(colors.cardSurface)
                ) {
                    Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(28.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(fullName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Star, contentDescription = null, tint = colors.warningAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${driverProfile?.rating ?: 4.9} • $completedTripsCount رحلة مكتملة",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        ShuttleCard(containerColor = colors.cardSurface, borderColor = colors.borderLight, cornerRadius = 16.dp, padding = 14.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.DirectionsCar, contentDescription = null, tint = colors.accentBlue)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text("بيانات السيارة", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                    Text(
                        text = "${application.vehicleModel.ifBlank { "سوزوكي إسبريسو" }} • اللون: ${application.vehicleColor.ifBlank { "—" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Text(
                        text = "رقم اللوحة: ${application.plateNumber} • رقم الشاتل: ${application.fleetNumber.ifBlank { driverProfile?.carNumber ?: "—" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        }

        ShuttleSecondaryButton(text = "مركز الأمان والمساعدة", onClick = onOpenSafety)
        Spacer(modifier = Modifier.height(6.dp))
        ShuttlePrimaryButton(text = "العودة لوضع الساكن", onClick = onSwitchToRider)
    }
}

private fun launchTurnByTurnNavigation(context: Context, lat: Double, lng: Double) {
    val navUri = Uri.parse("google.navigation:q=$lat,$lng&mode=d")
    val mapIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
        setPackage("com.google.android.apps.maps")
    }
    if (mapIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(mapIntent)
    } else {
        val webUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lng")
        context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
    }
}
