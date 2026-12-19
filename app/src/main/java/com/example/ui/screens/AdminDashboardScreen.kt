package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarRate
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.DriverApplication
import com.example.data.model.DriverVehicle
import com.example.data.model.DriverGoalSettings
import com.example.data.model.DreamlandCatalog
import com.example.data.model.OfficialTariffItem
import com.example.data.model.ResidentProfile
import com.example.data.model.RideBooking
import com.example.data.model.RideRating
import com.example.data.model.SafetyAudioRecording
import com.example.data.model.ShuttleDriver
import com.example.ui.viewmodel.UiState
import com.example.ui.components.ShuttleCard
import com.example.ui.components.ShuttlePrimaryButton
import com.example.ui.components.ShuttleSecondaryButton
import com.example.ui.components.ShuttleTopBar
import com.example.ui.components.rememberReduceMotion
import com.example.ui.theme.ActionBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShuttleTheme
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private enum class AdminTab(val label: String, val icon: ImageVector) {
    KYC("السائقون", Icons.Outlined.Badge),
    VEHICLES("العربيات", Icons.Outlined.DirectionsCar),
    FLEET("الأسطول", Icons.Outlined.DirectionsCar),
    DEVICES("الأجهزة", Icons.Outlined.Devices),
    GOALS("الأهداف", Icons.Outlined.TrendingUp),
    AUDIO("الأمان", Icons.Outlined.GraphicEq),
    RATINGS("تقييمات السواقين", Icons.Outlined.StarRate),
    TARIFFS("الأسعار", Icons.Outlined.AttachMoney)
}

@Composable
fun AdminDashboardScreen(
    applications: List<DriverApplication>,
    vehicleRequests: List<DriverVehicle>,
    applicationsError: String?,
    fleetDrivers: List<ShuttleDriver>,
    users: List<ResidentProfile> = emptyList(),
    safetyRecordings: List<SafetyAudioRecording>,
    safetyRecordingsError: String? = null,
    rideRatings: List<RideRating> = emptyList(),
    rideRatingsError: String? = null,
    completedRidesState: UiState<List<RideBooking>> = UiState.Success(emptyList()),
    driverGoalSettings: DriverGoalSettings = DriverGoalSettings(),
    tariffOverrides: Map<Int, Int>,
    isMutating: Boolean,
    opsState: AdminPlatformOpsState = AdminPlatformOpsState(),
    opsCallbacks: AdminPlatformOpsCallbacks = AdminPlatformOpsCallbacks(),
    onApproveDriver: (DriverApplication, String, String) -> Unit,
    onRejectDriver: (DriverApplication, String) -> Unit,
    onReviewDriverVehicle: (DriverVehicle, Boolean, String) -> Unit,
    onUpdateTariff: (OfficialTariffItem, Int) -> Unit,
    onUpdateDriverGoals: (DriverGoalSettings) -> Unit = {},
    onUnlockUserDevice: (ResidentProfile) -> Unit = {},
    onDeleteAllSafetyRecordings: () -> Unit = {},
    onRetryRatings: () -> Unit = {},
    onBack: () -> Unit
) {
    var activeTab by remember { mutableStateOf(AdminTab.KYC) }
    var searchQuery by remember { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(true) }
    var showFilters by remember { mutableStateOf(true) }
    var showOpsHub by remember { mutableStateOf(false) }
    var selectedAudioDriver by remember { mutableStateOf<DriverAudioGroup?>(null) }
    var selectedRatingDriver by remember { mutableStateOf<DriverRatingsSummary?>(null) }
    var kycFilter by remember { mutableStateOf("all") }
    var fleetFilter by remember { mutableStateOf("all") }
    var devicesFilter by remember { mutableStateOf("locked") }
    var goalsDateRange by remember { mutableStateOf("today") }
    var audioStatusFilter by remember { mutableStateOf("all") }
    var audioDateFilter by remember { mutableStateOf("all") }
    var ratingsFilter by remember { mutableStateOf("all") }
    var tariffTypeFilter by remember { mutableStateOf("all") }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000L)
            nowMillis = System.currentTimeMillis()
        }
    }
    LaunchedEffect(activeTab) {
        searchQuery = ""
        if (activeTab != AdminTab.AUDIO) selectedAudioDriver = null
        if (activeTab != AdminTab.RATINGS) selectedRatingDriver = null
    }

    val pendingCount = applications.count { it.status == "pending_review" } + vehicleRequests.size
    val activatedCount = applications.count { it.status == "approved" }
    val onlineCount = fleetDrivers.count { isDriverOnlineNow(it, nowMillis) }
    val lockedDevicesCount = users.count { !it.boundDeviceId.isNullOrBlank() }
    val supportsSearch = activeTab in setOf(AdminTab.KYC, AdminTab.FLEET, AdminTab.DEVICES, AdminTab.AUDIO, AdminTab.RATINGS, AdminTab.TARIFFS)
    val supportsFilters = activeTab in setOf(AdminTab.KYC, AdminTab.FLEET, AdminTab.DEVICES, AdminTab.GOALS, AdminTab.AUDIO, AdminTab.RATINGS, AdminTab.TARIFFS)

    val colors = ShuttleTheme.colors

    val lowRatingsCount = rideRatings.count { it.stars <= 2 }
    val pendingKycCount = applications.count { it.status == "pending_review" }
    val reduceMotion = rememberReduceMotion()

    val overviewHeader: @Composable () -> Unit = {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (applicationsError != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.errorSoft,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, colors.errorAccent.copy(alpha = 0.25f))
                ) {
                    Text(
                        text = applicationsError,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        color = colors.errorAccent,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            AdminEditorialBanner(
                pendingCount = pendingCount,
                onlineCount = onlineCount,
                approvedCount = activatedCount
            )

            // Modern 2x2 Bento KPI Card Grid with animated counters & quick-jump navigation
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AdminBentoKpiCard(
                        label = "طلبات معلقة",
                        subtitle = if (vehicleRequests.isNotEmpty()) "${vehicleRequests.size} عربية • $pendingKycCount سائق" else "جاهزة للمراجعة",
                        value = pendingCount,
                        accent = colors.warningAccent,
                        icon = Icons.Outlined.Badge,
                        showLiveDot = pendingCount > 0,
                        isSelected = activeTab == AdminTab.KYC,
                        index = 0,
                        onClick = { activeTab = if (pendingKycCount == 0 && vehicleRequests.isNotEmpty()) AdminTab.VEHICLES else AdminTab.KYC },
                        modifier = Modifier.weight(1f)
                    )
                    AdminBentoKpiCard(
                        label = "سائقون معتمدون",
                        subtitle = "إجمالي النشطين",
                        value = activatedCount,
                        accent = colors.accentBlue,
                        icon = Icons.Outlined.AdminPanelSettings,
                        showLiveDot = false,
                        isSelected = activeTab == AdminTab.KYC && kycFilter == "approved",
                        index = 1,
                        onClick = {
                            kycFilter = "approved"
                            activeTab = AdminTab.KYC
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AdminBentoKpiCard(
                        label = "متصلون الآن",
                        subtitle = if (onlineCount > 0) "في الخدمة المباشرة" else "لا يوجد كابتن متصل",
                        value = onlineCount,
                        accent = colors.successAccent,
                        icon = Icons.Outlined.DirectionsCar,
                        showLiveDot = onlineCount > 0,
                        isSelected = activeTab == AdminTab.FLEET,
                        index = 2,
                        onClick = { activeTab = AdminTab.FLEET },
                        modifier = Modifier.weight(1f)
                    )
                    AdminBentoKpiCard(
                        label = "تسجيلات الأمان",
                        subtitle = if (lowRatingsCount > 0) "$lowRatingsCount تقييم منخفض" else "مراقبة الجودة",
                        value = safetyRecordings.size,
                        accent = ActionBlue,
                        icon = Icons.Outlined.GraphicEq,
                        showLiveDot = false,
                        isSelected = activeTab == AdminTab.AUDIO,
                        index = 3,
                        onClick = { activeTab = AdminTab.AUDIO },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Quick Section Card Strip for one-tap tab switching
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                AdminTab.entries.forEach { tab ->
                    val badgeCount = when (tab) {
                        AdminTab.KYC -> pendingKycCount
                        AdminTab.VEHICLES -> vehicleRequests.size
                        AdminTab.FLEET -> onlineCount
                        AdminTab.DEVICES -> lockedDevicesCount
                        AdminTab.AUDIO -> safetyRecordings.size
                        AdminTab.RATINGS -> if (lowRatingsCount > 0) lowRatingsCount else rideRatings.size
                        else -> 0
                    }
                    AdminQuickTabCard(
                        tab = tab,
                        selected = activeTab == tab,
                        badgeCount = badgeCount,
                        isAlertBadge = tab == AdminTab.RATINGS && lowRatingsCount > 0,
                        onClick = { activeTab = tab }
                    )
                }
            }
        }
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()

    Box(modifier = Modifier.fillMaxSize()) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = colors.cardSurface,
                    modifier = Modifier.width(296.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 18.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = colors.blueTintSoft,
                            border = BorderStroke(1.dp, colors.blueBorder.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(colors.accentBlue.copy(alpha = 0.14f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = colors.accentBlue,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "لوحة تحكم الإدارة",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.headingInk
                                    )
                                    Text(
                                        text = "$pendingCount معلق • $onlineCount متصل الآن",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "الأقسام الرئيسية",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )

                        AdminTab.entries.forEach { tab ->
                            val lowRatingsCount = rideRatings.count { it.stars <= 2 }
                            val badgeCount = when (tab) {
                                AdminTab.KYC -> applications.count { it.status == "pending_review" }
                                AdminTab.VEHICLES -> vehicleRequests.size
                                AdminTab.FLEET -> onlineCount
                                AdminTab.DEVICES -> lockedDevicesCount
                                AdminTab.AUDIO -> safetyRecordings.size
                                AdminTab.RATINGS -> if (lowRatingsCount > 0) lowRatingsCount else rideRatings.size
                                else -> 0
                            }
                            NavigationDrawerItem(
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (activeTab == tab) FontWeight.Bold else FontWeight.Medium
                                        )
                                    )
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                badge = if (badgeCount > 0) {
                                    {
                                        Surface(
                                            shape = CircleShape,
                                            color = when {
                                                tab == AdminTab.RATINGS && lowRatingsCount > 0 -> colors.errorSoft
                                                tab == AdminTab.KYC || tab == AdminTab.VEHICLES -> colors.warningSoft
                                                else -> colors.blueTint
                                            }
                                        ) {
                                            Text(
                                                text = badgeCount.toString(),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = when {
                                                    tab == AdminTab.RATINGS && lowRatingsCount > 0 -> colors.errorAccent
                                                    tab == AdminTab.KYC || tab == AdminTab.VEHICLES -> colors.warningAccent
                                                    else -> colors.accentBlue
                                                },
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                } else null,
                                selected = activeTab == tab,
                                onClick = {
                                    activeTab = tab
                                    drawerScope.launch { drawerState.close() }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = colors.blueTint,
                                    selectedIconColor = colors.accentBlue,
                                    selectedTextColor = colors.headingInk,
                                    unselectedIconColor = colors.textSecondary,
                                    unselectedTextColor = colors.textPrimary
                                )
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = colors.borderLight)

                        Text(
                            text = "إعدادات المنصة",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )

                        NavigationDrawerItem(
                            label = {
                                Text(
                                    text = "مركز العمليات والإعدادات",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            },
                            icon = { Icon(Icons.Outlined.Settings, contentDescription = "مركز العمليات والإعدادات") },
                            selected = showOpsHub,
                            onClick = {
                                drawerScope.launch { drawerState.close() }
                                showOpsHub = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = colors.blueTint,
                                selectedIconColor = colors.accentBlue,
                                selectedTextColor = colors.headingInk,
                                unselectedIconColor = colors.accentBlue,
                                unselectedTextColor = colors.headingInk
                            ),
                            modifier = Modifier.testTag("admin_drawer_ops_hub_item")
                        )

                        Spacer(modifier = Modifier.weight(1f))
                        HorizontalDivider(color = colors.borderLight, modifier = Modifier.padding(vertical = 8.dp))
                        NavigationDrawerItem(
                            label = { Text("العودة للتطبيق الرئيسي", style = MaterialTheme.typography.bodyMedium) },
                            icon = { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "رجوع") },
                            selected = false,
                            onClick = {
                                drawerScope.launch { drawerState.close() }
                                onBack()
                            },
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                }
            }
        ) {
        Scaffold(
            containerColor = colors.appBackground,
            topBar = {
                Surface(
                    color = colors.cardSurface,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = colors.subtleSurface,
                            border = BorderStroke(1.dp, colors.borderLight)
                        ) {
                            IconButton(
                                onClick = { drawerScope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("admin_menu_drawer_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Menu,
                                    contentDescription = "فتح أقسام لوحة الإدارة",
                                    tint = colors.headingInk,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeTab.label,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.headingInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "لوحة الإدارة • $pendingCount معلق • $onlineCount متصل",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (supportsFilters) {
                            Surface(
                                shape = CircleShape,
                                color = if (showFilters) colors.blueTint else colors.subtleSurface,
                                border = BorderStroke(1.dp, if (showFilters) colors.accentBlue else colors.borderLight)
                            ) {
                                IconButton(
                                    onClick = { showFilters = !showFilters },
                                    modifier = Modifier.testTag("admin_filter_toggle_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Tune,
                                        contentDescription = "تصفية",
                                        tint = if (showFilters) colors.accentBlue else colors.headingInk,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        if (supportsSearch) {
                            Surface(
                                shape = CircleShape,
                                color = if (showSearchBar || searchQuery.isNotBlank()) colors.blueTint else colors.subtleSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (showSearchBar || searchQuery.isNotBlank()) colors.accentBlue else colors.borderLight
                                )
                            ) {
                                IconButton(
                                    onClick = {
                                        if (showSearchBar && searchQuery.isNotBlank()) {
                                            searchQuery = ""
                                        }
                                        showSearchBar = !showSearchBar
                                    },
                                    modifier = Modifier.testTag("admin_search_toggle_button")
                                ) {
                                    Icon(
                                        imageVector = if (showSearchBar) Icons.Outlined.Close else Icons.Outlined.Search,
                                        contentDescription = "بحث",
                                        tint = if (showSearchBar || searchQuery.isNotBlank()) colors.accentBlue else colors.headingInk,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = colors.subtleSurface,
                            border = BorderStroke(1.dp, colors.borderLight)
                        ) {
                            IconButton(
                                onClick = { showOpsHub = true },
                                modifier = Modifier.testTag("admin_ops_hub_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = "مركز العمليات والإعدادات",
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Pinned sticky Search & Filter toolbar — always visible while scrolling
                if (supportsSearch || supportsFilters) {
                    Surface(
                        color = colors.cardSurface,
                        shadowElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            AnimatedVisibility(visible = showSearchBar && supportsSearch) {
                                val placeholderText = when (activeTab) {
                                    AdminTab.KYC -> "ابحث بالاسم أو الهاتف أو الرقم القومي"
                                    AdminTab.FLEET -> "ابحث باسم السائق أو رقم السيارة أو اللوحة"
                                    AdminTab.DEVICES -> "ابحث بالاسم، البريد الإلكتروني، الهاتف، أو اسم الجهاز"
                                    AdminTab.AUDIO -> "ابحث بالسائق، الراكب، العمارة (NC 5B)، أو المسار"
                                    AdminTab.RATINGS -> "ابحث باسم السائق، الراكب، أو سبب التقييم"
                                    AdminTab.TARIFFS -> "ابحث عن بوابة أو منطقة"
                                    else -> "بحث..."
                                }
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_global_search_input"),
                                    singleLine = true,
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.Search,
                                            contentDescription = null,
                                            tint = colors.accentBlue
                                        )
                                    },
                                    trailingIcon = if (searchQuery.isNotBlank()) {
                                        {
                                            IconButton(onClick = { searchQuery = "" }) {
                                                Icon(Icons.Outlined.Close, contentDescription = "مسح البحث")
                                            }
                                        }
                                    } else null,
                                    placeholder = {
                                        Text(
                                            placeholderText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    shape = RoundedCornerShape(16.dp)
                                )
                            }

                            AnimatedVisibility(visible = showFilters && supportsFilters) {
                                when (activeTab) {
                                    AdminTab.KYC -> {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                        ) {
                                            listOf(
                                                "all" to "الكل (${applications.size})",
                                                "pending_review" to "معلقة (${applications.count { it.status == "pending_review" }})",
                                                "approved" to "معتمدة (${applications.count { it.status == "approved" }})",
                                                "rejected" to "مرفوضة (${applications.count { it.status == "rejected" }})"
                                            ).forEach { (key, label) ->
                                                AdminStickyFilterChip(
                                                    label = label,
                                                    selected = kycFilter == key,
                                                    onClick = { kycFilter = key }
                                                )
                                            }
                                        }
                                    }

                                    AdminTab.FLEET -> {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                        ) {
                                            listOf("all" to "الكل", "online" to "متصل", "busy" to "في رحلة", "offline" to "غير متصل")
                                                .forEach { (key, label) ->
                                                    val count = fleetDrivers.count { driver ->
                                                        val online = isDriverOnlineNow(driver, nowMillis)
                                                        when (key) {
                                                            "online" -> online
                                                            "busy" -> online && driver.status == "busy"
                                                            "offline" -> !online
                                                            else -> true
                                                        }
                                                    }
                                                    AdminStickyFilterChip(
                                                        label = "$label ($count)",
                                                        selected = fleetFilter == key,
                                                        onClick = { fleetFilter = key }
                                                    )
                                                }
                                        }
                                    }

                                    AdminTab.DEVICES -> {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                        ) {
                                            listOf(
                                                "locked" to "مربوطة بجهاز ($lockedDevicesCount)",
                                                "email" to "بريد إلكتروني (${users.count { !it.email.isNullOrBlank() }})",
                                                "all" to "الكل (${users.size})"
                                            ).forEach { (key, label) ->
                                                AdminStickyFilterChip(
                                                    label = label,
                                                    selected = devicesFilter == key,
                                                    onClick = { devicesFilter = key }
                                                )
                                            }
                                        }
                                    }

                                    AdminTab.GOALS -> {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                        ) {
                                            listOf("today" to "اليوم (القاهرة)", "week" to "آخر 7 أيام", "all" to "كل السجل")
                                                .forEach { (key, label) ->
                                                    AdminStickyFilterChip(
                                                        label = label,
                                                        selected = goalsDateRange == key,
                                                        onClick = { goalsDateRange = key },
                                                        solidSelected = true
                                                    )
                                                }
                                        }
                                    }

                                    AdminTab.AUDIO -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState())
                                            ) {
                                                listOf(
                                                    "all" to "الكل (${safetyRecordings.size})",
                                                    "uploaded" to "جاهز (${safetyRecordings.count { it.hasPlayableRemoteFile }})",
                                                    "uploading" to "جارٍ الرفع (${safetyRecordings.count { it.status == "uploading" }})",
                                                    "failed" to "فشل (${safetyRecordings.count { !it.hasPlayableRemoteFile && it.status != "uploading" }})"
                                                ).forEach { (key, label) ->
                                                    AdminStickyFilterChip(
                                                        label = label,
                                                        selected = audioStatusFilter == key,
                                                        onClick = { audioStatusFilter = key }
                                                    )
                                                }
                                            }
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState())
                                            ) {
                                                listOf("all" to "كل التواريخ", "today" to "اليوم", "week" to "آخر 7 أيام")
                                                    .forEach { (key, label) ->
                                                        AdminStickyFilterChip(
                                                            label = label,
                                                            selected = audioDateFilter == key,
                                                            onClick = { audioDateFilter = key },
                                                            solidSelected = true
                                                        )
                                                    }
                                            }
                                        }
                                    }

                                    AdminTab.RATINGS -> {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                        ) {
                                            listOf(
                                                "all" to "الكل (${rideRatings.size})",
                                                "praise" to "إشادة (${rideRatings.count { it.stars >= 4 }})",
                                                "complaints" to "شكاوى 1-2★ (${rideRatings.count { it.stars <= 2 }})"
                                            ).forEach { (key, label) ->
                                                AdminStickyFilterChip(
                                                    label = label,
                                                    selected = ratingsFilter == key,
                                                    onClick = { ratingsFilter = key }
                                                )
                                            }
                                        }
                                    }

                                    AdminTab.TARIFFS -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            listOf("all" to "الكل", "shared" to "تحميل للفرد", "private" to "مخصوص")
                                                .forEach { (key, label) ->
                                                    AdminStickyFilterChip(
                                                        label = label,
                                                        selected = tariffTypeFilter == key,
                                                        onClick = { tariffTypeFilter = key },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                        }
                                    }

                                    else -> Unit
                                }
                            }
                        }
                    }
                    androidx.compose.material3.HorizontalDivider(color = colors.borderLight.copy(alpha = 0.7f))
                }

                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            val forward = targetState.ordinal >= initialState.ordinal
                            val slideOffset = if (forward) 36 else -36
                            (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                ) { slideOffset }) togetherWith
                                (fadeOut(tween(180)) +
                                    slideOutHorizontally(tween(180)) { -slideOffset / 2 })
                        }
                    },
                    label = "admin_tab_content",
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 16.dp)
                ) { currentTab ->
                    when (currentTab) {
                        AdminTab.KYC -> AdminKycTab(
                            applications = applications,
                            isMutating = isMutating,
                            searchQuery = searchQuery,
                            filterStatus = kycFilter,
                            headerContent = overviewHeader,
                            onApproveDriver = onApproveDriver,
                            onRejectDriver = onRejectDriver
                        )

                        AdminTab.VEHICLES -> AdminVehicleReviewScreen(
                            requests = vehicleRequests,
                            isMutating = isMutating,
                            headerContent = overviewHeader,
                            onReview = onReviewDriverVehicle
                        )

                        AdminTab.FLEET -> AdminFleetTab(
                            fleetDrivers = fleetDrivers,
                            applications = applications,
                            users = users,
                            isMutating = isMutating,
                            nowMillis = nowMillis,
                            searchQuery = searchQuery,
                            fleetFilter = fleetFilter,
                            headerContent = overviewHeader,
                            onUnlockUserDevice = onUnlockUserDevice
                        )

                        AdminTab.DEVICES -> AdminDevicesTab(
                            users = users,
                            isMutating = isMutating,
                            searchQuery = searchQuery,
                            filterMode = devicesFilter,
                            headerContent = overviewHeader,
                            onUnlockUserDevice = onUnlockUserDevice
                        )

                        AdminTab.GOALS -> AdminDriverGoalsTab(
                            fleetDrivers = fleetDrivers,
                            completedRidesState = completedRidesState,
                            safetyRecordings = safetyRecordings,
                            goalSettings = driverGoalSettings,
                            isMutating = isMutating,
                            dateRange = goalsDateRange,
                            headerContent = overviewHeader,
                            onUpdateGoals = onUpdateDriverGoals
                        )

                        AdminTab.AUDIO -> AdminSafetyAudioDriversTab(
                            recordings = safetyRecordings,
                            completedRides = (completedRidesState as? UiState.Success)?.data.orEmpty(),
                            fleetDrivers = fleetDrivers,
                            nowMillis = nowMillis,
                            error = safetyRecordingsError,
                            searchQuery = searchQuery,
                            statusFilter = audioStatusFilter,
                            dateFilter = audioDateFilter,
                            isMutating = isMutating,
                            onDeleteAllRecordings = onDeleteAllSafetyRecordings,
                            headerContent = overviewHeader,
                            onSelectDriver = { selectedAudioDriver = it }
                        )

                        AdminTab.RATINGS -> AdminRatingsDriversTab(
                            ratings = rideRatings,
                            fleetDrivers = fleetDrivers,
                            error = rideRatingsError,
                            searchQuery = searchQuery,
                            ratingFilter = ratingsFilter,
                            headerContent = overviewHeader,
                            onSelectDriver = { selectedRatingDriver = it },
                            onRetry = onRetryRatings
                        )

                        AdminTab.TARIFFS -> AdminTariffsTab(
                            tariffOverrides = tariffOverrides,
                            isMutating = isMutating,
                            searchQuery = searchQuery,
                            rideTypeFilter = tariffTypeFilter,
                            headerContent = overviewHeader,
                            onUpdateTariff = onUpdateTariff
                        )
                    }
                }
            }
        }
        }

        selectedAudioDriver?.let { group ->
            DriverSafetyRecordingsDetailWindow(
                group = group,
                onBack = { selectedAudioDriver = null }
            )
        }

        selectedRatingDriver?.let { summary ->
            DriverRatingsDetailWindow(
                summary = summary,
                onBack = { selectedRatingDriver = null }
            )
        }

        if (showOpsHub) {
            AdminPlatformOpsScreen(
                state = opsState,
                completedRides = (completedRidesState as? UiState.Success)?.data.orEmpty(),
                callbacks = opsCallbacks,
                onBack = { showOpsHub = false }
            )
        }
    }
}

@Composable
private fun AdminEditorialBanner(
    pendingCount: Int,
    onlineCount: Int,
    approvedCount: Int
) {
    val reduceMotion = rememberReduceMotion()
    val alphaAnim = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val scaleAnim = remember { Animatable(if (reduceMotion) 1f else 0.96f) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            alphaAnim.snapTo(1f)
            scaleAnim.snapTo(1f)
        } else {
            alphaAnim.animateTo(1f, animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing))
            scaleAnim.animateTo(1f, animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow))
        }
    }
    val livePulse = if (reduceMotion || onlineCount == 0) {
        1f
    } else {
        val inf = rememberInfiniteTransition(label = "admin_live_pulse")
        val p by inf.animateFloat(
            initialValue = 0.8f,
            targetValue = 1.28f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "admin_pulse"
        )
        p
    }

    val colors = ShuttleTheme.colors
    val bannerStart = if (colors.isDark) Color(0xFF102A6E) else Color(0xFF2563FF)
    val bannerEnd = if (colors.isDark) Color(0xFF0A163D) else Color(0xFF0B1B4D)
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = bannerStart,
        border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.16f)),
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .scale(scaleAnim.value)
            .alpha(alphaAnim.value)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(bannerStart, bannerEnd)))
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset(size.width * 0.12f, size.height * 0.15f),
                            radius = size.maxDimension * 0.55f
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.15f),
                        radius = size.maxDimension * 0.55f
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF60A5FA).copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(size.width * 0.9f, size.height * 0.85f),
                            radius = size.maxDimension * 0.5f
                        ),
                        center = Offset(size.width * 0.9f, size.height * 0.85f),
                        radius = size.maxDimension * 0.5f
                    )
                }
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = PureWhite.copy(alpha = 0.16f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .scale(livePulse)
                                    .clip(CircleShape)
                                    .background(if (onlineCount > 0) Color(0xFF4ADE80) else Color(0xFF93C5FD))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (onlineCount > 0) "مباشر • $onlineCount كابتن متصل" else "مركز العمليات نشط",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite
                            )
                        }
                    }
                    Text(
                        text = "مركز عمليات الفيومي ترانسبورت",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = PureWhite
                    )
                    Text(
                        text = if (pendingCount > 0) {
                            "$pendingCount طلب بانتظار المراجعة • $approvedCount سائق معتمد"
                        } else {
                            "كل الطلبات مراجعة • $approvedCount سائق معتمد على الشبكة"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite.copy(alpha = 0.86f)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = PureWhite.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.18f))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ill_driver_welcome),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(width = 88.dp, height = 66.dp)
                            .padding(6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminStaggeredCard(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val reduceMotion = rememberReduceMotion()
    var visible by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(reduceMotion, index) {
        if (reduceMotion) {
            visible = true
        } else {
            delay((index.coerceAtMost(8) * 35L))
            visible = true
        }
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(240, easing = FastOutSlowInEasing)) +
            slideInVertically(
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
            ) { 20 },
        modifier = modifier
    ) {
        content()
    }
}

@Composable
private fun AdminBentoKpiCard(
    label: String,
    subtitle: String,
    value: Int,
    accent: Color,
    icon: ImageVector,
    showLiveDot: Boolean,
    isSelected: Boolean,
    index: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShuttleTheme.colors
    val reduceMotion = rememberReduceMotion()
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) accent else accent.copy(alpha = 0.22f),
        animationSpec = tween(220),
        label = "kpi_border"
    )
    val pulse = if (reduceMotion || !showLiveDot) 1f else {
        val inf = rememberInfiniteTransition(label = "kpi_dot_$index")
        val p by inf.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.25f,
            animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
            label = "kpi_pulse_$index"
        )
        p
    }
    AdminStaggeredCard(index = index, modifier = modifier) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(20.dp),
            color = colors.cardSurface,
            border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
            shadowElevation = if (isSelected) 4.dp else 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                accent.copy(alpha = if (colors.isDark) 0.14f else 0.08f),
                                colors.cardSurface
                            )
                        )
                    )
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent.copy(alpha = 0.15f))
                        ) {
                            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(19.dp))
                        }
                        if (showLiveDot) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .scale(pulse)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                        }
                    }
                    AnimatedContent(
                        targetState = value,
                        transitionSpec = {
                            if (reduceMotion) {
                                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            } else {
                                (fadeIn(tween(220)) + slideInVertically { it / 2 }) togetherWith
                                    fadeOut(tween(150))
                            }
                        },
                        label = "kpi_count_$index"
                    ) { count ->
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = colors.headingInk
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.headingInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminQuickTabCard(
    tab: AdminTab,
    selected: Boolean,
    badgeCount: Int,
    isAlertBadge: Boolean,
    onClick: () -> Unit
) {
    val colors = ShuttleTheme.colors
    val containerColor by animateColorAsState(
        targetValue = if (selected) colors.accentBlue else colors.cardSurface,
        animationSpec = tween(220),
        label = "quick_tab_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) PureWhite else colors.headingInk,
        animationSpec = tween(220),
        label = "quick_tab_fg"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.03f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "quick_tab_scale"
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, if (selected) colors.accentBlue else colors.borderLight),
        shadowElevation = if (selected) 3.dp else 0.dp,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .scale(scale)
            .testTag("admin_quick_tab_${tab.name.lowercase(Locale.ROOT)}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = if (selected) PureWhite else colors.accentBlue,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = tab.label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
                maxLines = 1
            )
            if (badgeCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = when {
                        selected -> PureWhite.copy(alpha = 0.24f)
                        isAlertBadge -> colors.errorSoft
                        else -> colors.blueTint
                    }
                ) {
                    Text(
                        text = badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = when {
                            selected -> PureWhite
                            isAlertBadge -> colors.errorAccent
                            else -> colors.accentBlue
                        },
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminEmptyStateCard(message: String) {
    val colors = ShuttleTheme.colors
    ShuttleCard(
        containerColor = colors.blueTintSoft,
        borderColor = colors.blueBorder.copy(alpha = 0.7f),
        cornerRadius = 18.dp,
        padding = 18.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Image(
                painter = painterResource(id = R.drawable.ill_loading_empty),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(width = 110.dp, height = 74.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.headingInk,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun AdminStickyFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    solidSelected: Boolean = false
) {
    val colors = ShuttleTheme.colors
    val containerColor = when {
        selected && solidSelected -> colors.accentBlue
        selected -> colors.blueTint
        else -> colors.subtleSurface
    }
    val contentColor = when {
        selected && solidSelected -> PureWhite
        selected -> colors.headingInk
        else -> colors.textSecondary
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, if (selected) colors.accentBlue else colors.borderLight),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun AdminKycTab(
    applications: List<DriverApplication>,
    isMutating: Boolean,
    searchQuery: String,
    filterStatus: String,
    headerContent: @Composable () -> Unit,
    onApproveDriver: (DriverApplication, String, String) -> Unit,
    onRejectDriver: (DriverApplication, String) -> Unit
) {
    val colors = ShuttleTheme.colors
    var previewImageUrl by remember { mutableStateOf<Pair<String, String>?>(null) }
    var rejectTarget by remember { mutableStateOf<DriverApplication?>(null) }
    var rejectReason by remember { mutableStateOf("") }

    if (previewImageUrl != null) {
        val (title, url) = previewImageUrl!!
        AlertDialog(
            containerColor = colors.cardSurface,
            onDismissRequest = { previewImageUrl = null },
            title = { Text(title, color = colors.headingInk) },
            text = {
                AsyncImage(
                    model = url,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            },
            confirmButton = {
                TextButton(onClick = { previewImageUrl = null }) { Text("إغلاق") }
            }
        )
    }

    if (rejectTarget != null) {
        AlertDialog(
            containerColor = colors.cardSurface,
            onDismissRequest = { rejectTarget = null },
            title = { Text("سبب رفض الطلب", color = colors.headingInk) },
            text = {
                OutlinedTextField(
                    value = rejectReason,
                    onValueChange = { rejectReason = it },
                    label = { Text("اكتب سبب الرفض ليظهر للسائق") },
                    placeholder = { Text("مثال: صورة البطاقة غير واضحة") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = rejectTarget!!
                        rejectTarget = null
                        onRejectDriver(target, rejectReason)
                        rejectReason = ""
                    }
                ) {
                    Text("تأكيد الرفض", color = colors.errorAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectTarget = null }) { Text("إلغاء") }
            }
        )
    }

    val query = searchQuery.trim()
    val filtered = applications.filter { app ->
        val matchesStatus = filterStatus == "all" || app.status == filterStatus
        val searchable = listOf(app.firstName, app.fatherName, app.grandfatherName, app.familyName, app.phoneNumber, app.nationalId)
            .joinToString(" ")
        matchesStatus && (query.isBlank() || searchable.contains(query, ignoreCase = true))
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp)
    ) {
        headerContent()

        if (filtered.isEmpty()) {
            AdminEmptyStateCard("لا توجد طلبات في هذا التصنيف حالياً.")
        } else {
            filtered.forEach { app ->
                AdminDriverApplicationCard(
                    app = app,
                    isMutating = isMutating,
                    onPreviewDoc = { label, url -> previewImageUrl = label to url },
                    onApprove = { color, fleet -> onApproveDriver(app, color, fleet) },
                    onReject = { rejectTarget = app }
                )
            }
        }
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}

@Composable
private fun AdminDriverApplicationCard(
    app: DriverApplication,
    isMutating: Boolean,
    onPreviewDoc: (String, String) -> Unit,
    onApprove: (String, String) -> Unit,
    onReject: () -> Unit
) {
    val colors = ShuttleTheme.colors
    var colorInput by remember(app.userId, app.vehicleColor) { mutableStateOf(app.vehicleColor) }
    var fleetInput by remember(app.userId, app.fleetNumber) { mutableStateOf(app.fleetNumber) }
    var expanded by remember(app.userId, app.status) { mutableStateOf(app.status == "pending_review") }

    val fullName = listOf(app.firstName, app.fatherName, app.grandfatherName, app.familyName)
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .ifBlank { "متقدم بدون اسم" }

    val initials = fullName.trim().split(Regex("\\s+"))
        .take(2)
        .mapNotNull { it.firstOrNull()?.toString() }
        .joinToString("")
        .ifBlank { "س" }

    val (badgeText, badgeBg, badgeFg) = when (app.status) {
        "approved" -> Triple("معتمد", colors.successSoft, colors.successAccent)
        "rejected" -> Triple("مرفوض", colors.errorSoft, colors.errorAccent)
        else -> Triple("قيد المراجعة", colors.blueTint, colors.accentBlue)
    }

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "kyc_chevron"
    )
    val activationMillis = remember(app.status, app.approvedAt, app.updatedAt, app.createdAt) {
        if (app.status == "approved") {
            app.approvedAt.takeIf { it > 0L }
                ?: app.updatedAt?.toDate()?.time
                ?: app.createdAt?.toDate()?.time
        } else null
    }

    ShuttleCard(
        containerColor = colors.cardSurface,
        borderColor = when (app.status) {
            "pending_review" -> colors.blueBorder
            "rejected" -> colors.errorAccent.copy(alpha = 0.28f)
            else -> colors.borderLight
        },
        cornerRadius = 22.dp,
        padding = 16.dp,
        modifier = Modifier.animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Top Identity Row: Photo/Avatar + Full Name + Car Pill + Status Badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.blueTintSoft,
                    border = BorderStroke(1.5.dp, badgeFg.copy(alpha = 0.35f)),
                    modifier = Modifier.size(52.dp)
                ) {
                    if (!app.profilePhotoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = app.profilePhotoUrl,
                            contentDescription = "صورة السائق $fullName",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .clickable { onPreviewDoc("صورة السائق", app.profilePhotoUrl) }
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = colors.headingInk
                            )
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = fullName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.headingInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val carQuickSummary = listOfNotNull(
                        app.vehicleModel.takeIf { it.isNotBlank() },
                        app.plateNumber.takeIf { it.isNotBlank() }?.let { "لوحة $it" },
                        app.fleetNumber.takeIf { it.isNotBlank() }?.let { "شاتل $it" }
                    ).joinToString(" • ")
                    if (carQuickSummary.isNotBlank()) {
                        Text(
                            text = carQuickSummary,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeBg,
                    border = BorderStroke(1.dp, badgeFg.copy(alpha = 0.25f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(badgeFg)
                        )
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = badgeFg
                        )
                    }
                }
            }

            // Structured Quick Info Tiles: Phone & National ID
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                DriverKycInfoTile(
                    icon = Icons.Outlined.Phone,
                    label = "رقم الهاتف",
                    value = app.phoneNumber.ifBlank { "غير مسجل" },
                    modifier = Modifier.weight(1f)
                )
                DriverKycInfoTile(
                    icon = Icons.Outlined.Badge,
                    label = "الرقم القومي",
                    value = app.nationalId.ifBlank { "—" },
                    modifier = Modifier.weight(1.15f)
                )
            }

            if (activationMillis != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.successSoft,
                    border = BorderStroke(1.dp, colors.successAccent.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = colors.successAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "تاريخ التفعيل: ${formatAdminDate(activationMillis)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.successAccent
                        )
                    }
                }
            }

            // Accessible Toggle Strip for Full Specs & Documents
            Surface(
                onClick = { expanded = !expanded },
                shape = RoundedCornerShape(14.dp),
                color = if (expanded) colors.blueTintSoft else colors.subtleSurface,
                border = BorderStroke(1.dp, if (expanded) colors.blueBorder else colors.borderLight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = if (expanded) "إخفاء التفاصيل والمستندات" else "عرض التفاصيل والمستندات",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.accentBlue
                    )
                    Icon(
                        imageVector = Icons.Outlined.ExpandMore,
                        contentDescription = if (expanded) "إغلاق التفاصيل" else "فتح التفاصيل",
                        tint = colors.accentBlue,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(200)),
                exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut(tween(150))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.subtleSurface,
                        border = BorderStroke(1.dp, colors.borderLight),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                DriverKycDetailPair(
                                    label = "تاريخ الميلاد",
                                    value = app.birthDate.ifBlank { "—" },
                                    modifier = Modifier.weight(1f)
                                )
                                DriverKycDetailPair(
                                    label = "نوع السيارة",
                                    value = app.vehicleType.ifBlank { "—" },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            HorizontalDivider(color = colors.borderLight.copy(alpha = 0.7f))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                DriverKycDetailPair(
                                    label = "الموديل واللون",
                                    value = listOfNotNull(
                                        app.vehicleModel.takeIf { it.isNotBlank() },
                                        app.vehicleColor.takeIf { it.isNotBlank() }
                                    ).joinToString(" • ").ifBlank { "—" },
                                    modifier = Modifier.weight(1f)
                                )
                                DriverKycDetailPair(
                                    label = "اللوحة والشاتل",
                                    value = "${app.plateNumber.ifBlank { "—" }} • ${app.fleetNumber.ifBlank { "—" }}",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (!app.rejectionReason.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.errorSoft,
                            border = BorderStroke(1.dp, colors.errorAccent.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "سبب الرفض: ${app.rejectionReason}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.errorAccent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }

                    // Document Thumbnails
                    val docs = listOfNotNull(
                        app.profilePhotoUrl?.let { "صورة السائق" to it },
                        app.idFrontUrl?.let { "البطاقة أمام" to it },
                        app.idBackUrl?.let { "البطاقة خلف" to it },
                        app.licenseUrl?.let { "الرخصة" to it },
                        app.criminalRecordUrl?.let { "الفيش" to it }
                    )
                    if (docs.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "المستندات المرفقة (اضغط للتكبير)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.headingInk
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                docs.forEach { (label, url) ->
                                    Surface(
                                        onClick = { onPreviewDoc(label, url) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = colors.subtleSurface,
                                        border = BorderStroke(1.dp, colors.blueBorder.copy(alpha = 0.7f))
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(6.dp)
                                        ) {
                                            AsyncImage(
                                                model = url,
                                                contentDescription = label,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(62.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(colors.cardSurface)
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = colors.headingInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = colorInput,
                            onValueChange = { colorInput = it },
                            label = { Text("لون العربية") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = fleetInput,
                            onValueChange = { fleetInput = it },
                            label = { Text("رقم الشاتل") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                if (app.status != "approved") {
                    ShuttleSecondaryButton(
                        text = "رفض الطلب",
                        onClick = onReject,
                        enabled = !isMutating,
                        modifier = Modifier.weight(0.85f)
                    )
                }
                ShuttlePrimaryButton(
                    text = if (app.status == "approved") "تحديث البيانات" else "موافقة وتفعيل",
                    onClick = { onApprove(colorInput, fleetInput) },
                    enabled = !isMutating,
                    modifier = Modifier.weight(if (app.status == "approved") 1f else 1.35f)
                )
            }
        }
    }
}

@Composable
private fun DriverKycInfoTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = ShuttleTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.subtleSurface,
        border = BorderStroke(1.dp, colors.borderLight),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.blueTintSoft)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.accentBlue,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.headingInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DriverKycDetailPair(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = ShuttleTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = colors.headingInk,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AdminFleetTab(
    fleetDrivers: List<ShuttleDriver>,
    applications: List<DriverApplication>,
    users: List<ResidentProfile>,
    isMutating: Boolean,
    nowMillis: Long,
    searchQuery: String,
    fleetFilter: String,
    headerContent: @Composable () -> Unit,
    onUnlockUserDevice: (ResidentProfile) -> Unit
) {
    val colors = ShuttleTheme.colors
    val applicationsByUid = applications.associateBy { it.userId.ifBlank { it.id } }
    val usersByUid = users.associateBy { it.userId.ifBlank { it.id } }
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp)
    ) {
        headerContent()
        if (fleetDrivers.isEmpty()) {
            AdminEmptyStateCard("لا يوجد سائقون مسجلون في الأسطول بعد.")
        } else {
            val query = searchQuery.trim()
            val visibleDrivers = fleetDrivers.filter { driver ->
                val online = isDriverOnlineNow(driver, nowMillis)
                val matchesFilter = when (fleetFilter) {
                    "online" -> online
                    "busy" -> online && driver.status == "busy"
                    "offline" -> !online
                    else -> true
                }
                val driverUid = driver.userId.ifBlank { driver.id }
                val linkedEmail = driver.email.orEmpty().ifBlank { usersByUid[driverUid]?.email.orEmpty() }
                val searchable = "${driver.fullName} ${driver.carNumber} ${driver.plateNumber} ${driver.phoneNumber} $linkedEmail"
                matchesFilter && (query.isBlank() || searchable.contains(query, ignoreCase = true))
            }
            if (visibleDrivers.isEmpty()) {
                AdminEmptyStateCard("لا توجد نتائج مطابقة للبحث أو التصنيف المحدد.")
            }
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columns = if (maxWidth >= 560.dp) 2 else 1
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    visibleDrivers.chunked(columns).forEachIndexed { rowIdx, rowDrivers ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowDrivers.forEachIndexed { colIdx, driver ->
                                val itemIdx = rowIdx * columns + colIdx
                                val driverUid = driver.userId.ifBlank { driver.id }
                                val application = applicationsByUid[driverUid]
                                val linkedUser = usersByUid[driverUid]
                                val driverEmail = driver.email?.takeIf { it.isNotBlank() }
                                    ?: linkedUser?.email?.takeIf { it.isNotBlank() }
                                    ?: application?.email?.takeIf { it.isNotBlank() }
                                val activationMillis = driver.approvedAt.takeIf { it > 0L }
                                    ?: application?.approvedAt?.takeIf { it > 0L }
                                    ?: application?.updatedAt?.toDate()?.time
                                val freshOnline = isDriverOnlineNow(driver, nowMillis)
                                val (statusLabel, statusColor) = when {
                                    !freshOnline -> "غير متصل" to colors.textSecondary
                                    driver.status == "busy" -> "في رحلة" to colors.accentBlue
                                    else -> "متاح" to colors.successAccent
                                }
                                val gateLabel = when (driver.currentGateId) {
                                    "gate_2" -> "طابور بوابة 2"
                                    "gate_3" -> "طابور بوابة 3"
                                    else -> "تجوال حر"
                                }
                                AdminStaggeredCard(
                                    index = itemIdx,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    ShuttleCard(
                                        containerColor = colors.cardSurface,
                                        borderColor = if (freshOnline) statusColor.copy(alpha = 0.35f) else colors.borderLight,
                                        cornerRadius = 18.dp,
                                        padding = 14.dp
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    Text(
                                                        "${driver.fullName} • عربية ${driver.carNumber}",
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = colors.headingInk
                                                    )
                                                    Text(
                                                        "لوحة: ${driver.plateNumber} • ${driver.vehicleColor.ifBlank { driver.vehicleModel }}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = colors.textSecondary
                                                    )
                                                    if (!driverEmail.isNullOrBlank()) {
                                                        Text(
                                                            "البريد: $driverEmail",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = colors.accentBlue
                                                        )
                                                    }
                                                    if (driver.phoneNumber.isNotBlank()) {
                                                        Text(
                                                            "الهاتف: ${driver.phoneNumber}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = colors.textSecondary
                                                        )
                                                    }
                                                    Text(
                                                        "$gateLabel • الركاب: ${driver.onboardPassengerCount}/4",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = colors.accentBlue
                                                    )
                                                    if (activationMillis != null) {
                                                        Text(
                                                            "تاريخ التفعيل: ${formatAdminDate(activationMillis)}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = colors.successAccent
                                                        )
                                                    }
                                                    val latestLoc = maxOf(driver.updatedAt, driver.locationUpdatedAt)
                                                    if (latestLoc > 0L) {
                                                        Text(
                                                            "آخر تحديث للموقع: ${formatAdminDate(latestLoc)}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = colors.textSecondary
                                                        )
                                                    }
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = statusColor.copy(alpha = 0.12f)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                    ) {
                                                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(statusColor))
                                                        Spacer(modifier = Modifier.width(5.dp))
                                                        Text(
                                                            statusLabel,
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = statusColor
                                                        )
                                                    }
                                                }
                                            }
                                            if (linkedUser != null && !linkedUser.boundDeviceId.isNullOrBlank()) {
                                                OutlinedButton(
                                                    onClick = { onUnlockUserDevice(linkedUser) },
                                                    enabled = !isMutating,
                                                    shape = RoundedCornerShape(12.dp),
                                                    border = BorderStroke(1.dp, colors.warningAccent.copy(alpha = 0.45f)),
                                                    colors = ButtonDefaults.outlinedButtonColors(
                                                        containerColor = colors.warningSoft,
                                                        contentColor = colors.warningAccent
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("unlock_driver_device_${driverUid}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.LockOpen,
                                                        contentDescription = "فك ارتباط الجهاز",
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "فك ارتباط الجهاز (${linkedUser.boundDeviceLabel ?: "جهاز مسجل"})",
                                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (rowDrivers.size < columns) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}

@Composable
private fun AdminDevicesTab(
    users: List<ResidentProfile>,
    isMutating: Boolean,
    searchQuery: String,
    filterMode: String,
    headerContent: @Composable () -> Unit,
    onUnlockUserDevice: (ResidentProfile) -> Unit
) {
    val colors = ShuttleTheme.colors
    val query = searchQuery.trim()
    val filteredUsers = users.filter { user ->
        val matchesMode = when (filterMode) {
            "locked" -> !user.boundDeviceId.isNullOrBlank()
            "email" -> !user.email.isNullOrBlank()
            else -> true
        }
        val searchable = listOfNotNull(
            user.displayName,
            user.email,
            user.boundDeviceEmail,
            user.phoneNumber,
            user.boundDeviceLabel
        ).joinToString(" ")
        matchesMode && (query.isBlank() || searchable.contains(query, ignoreCase = true))
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp)
    ) {
        headerContent()
        ShuttleCard(
            containerColor = colors.blueTintSoft,
            borderColor = colors.blueBorder,
            cornerRadius = 18.dp,
            padding = 14.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "حماية الحسابات وقفل الأجهزة",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.headingInk
                )
                Text(
                    text = "كل بريد إلكتروني أو حساب يرتبط بأول جهاز يسجل الدخول منه، ولا يمكن فتحه من جهاز آخر إلا بعد فك الارتباط من هنا.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
        if (filteredUsers.isEmpty()) {
            AdminEmptyStateCard("لا توجد حسابات مطابقة للبحث أو التصنيف الحالي.")
        } else {
            filteredUsers.forEachIndexed { idx, user ->
                val isBound = !user.boundDeviceId.isNullOrBlank()
                AdminStaggeredCard(index = idx) {
                    ShuttleCard(
                        containerColor = colors.cardSurface,
                        borderColor = if (isBound) colors.blueBorder else colors.borderLight,
                        cornerRadius = 18.dp,
                        padding = 14.dp
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = user.displayName.ifBlank { "مستخدم بدون اسم" },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.headingInk
                                    )
                                    val emailLabel = user.email?.takeIf { it.isNotBlank() }
                                        ?: user.boundDeviceEmail?.takeIf { it.isNotBlank() }
                                    if (!emailLabel.isNullOrBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Icon(Icons.Outlined.Email, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(14.dp))
                                            Text(emailLabel, style = MaterialTheme.typography.bodySmall, color = colors.accentBlue)
                                        }
                                    }
                                    if (!user.phoneNumber.isNullOrBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Icon(Icons.Outlined.Phone, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(14.dp))
                                            Text(user.phoneNumber, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                        }
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isBound) colors.blueTint else colors.subtleSurface
                                ) {
                                    Text(
                                        text = if (isBound) "مربوط بجهاز" else "غير مقفل",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isBound) colors.accentBlue else colors.textSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                            if (isBound) {
                                Text(
                                    text = "الجهاز: ${user.boundDeviceLabel.orEmpty().ifBlank { "جهاز غير مسمى" }}${user.boundAt?.let { " • " + formatAdminDate(it) } ?: ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                                ShuttleSecondaryButton(
                                    text = "فك ارتباط الجهاز والسماح بجهاز جديد",
                                    onClick = { onUnlockUserDevice(user) },
                                    enabled = !isMutating,
                                    leadingIcon = Icons.Outlined.LockOpen,
                                    testTag = "admin_unlock_device_${user.userId}"
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}

private fun isDriverOnlineNow(driver: ShuttleDriver, nowMillis: Long): Boolean {
    val latestTs = maxOf(driver.updatedAt, driver.locationUpdatedAt)
    return driver.status in setOf("available", "busy") &&
        latestTs > 0L &&
        nowMillis - latestTs <= 180_000L
}

private val cairoTimeZone: TimeZone = TimeZone.getTimeZone("Africa/Cairo")

private fun formatAdminDate(timeMillis: Long): String =
    SimpleDateFormat("dd/MM/yyyy - HH:mm", Locale.forLanguageTag("ar-EG")).apply {
        timeZone = cairoTimeZone
    }.format(Date(timeMillis))

private fun formatCairoDayKey(timeMillis: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = cairoTimeZone
    }.format(Date(timeMillis))

private fun formatCairoDayLabel(dayKey: String): String {
    val parsed = runCatching {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = cairoTimeZone }.parse(dayKey)
    }.getOrNull() ?: return dayKey
    return SimpleDateFormat("EEEE dd/MM/yyyy", Locale.forLanguageTag("ar-EG")).apply {
        timeZone = cairoTimeZone
    }.format(parsed)
}

private fun formatDurationMmSs(seconds: Long): String {
    val s = seconds.coerceAtLeast(0L)
    return "%02d:%02d".format(s / 60L, s % 60L)
}

@Composable
private fun AdminDriverGoalsTab(
    fleetDrivers: List<ShuttleDriver>,
    completedRidesState: UiState<List<RideBooking>>,
    safetyRecordings: List<SafetyAudioRecording>,
    goalSettings: DriverGoalSettings,
    isMutating: Boolean,
    dateRange: String,
    headerContent: @Composable () -> Unit,
    onUpdateGoals: (DriverGoalSettings) -> Unit
) {
    val colors = ShuttleTheme.colors
    var showEditGoalDialog by remember { mutableStateOf(false) }
    var targetEgpDraft by remember(goalSettings.targetEarningsEgp) { mutableStateOf(goalSettings.targetEarningsEgp.toString()) }
    var targetRidesDraft by remember(goalSettings.targetCompletedRides) { mutableStateOf(goalSettings.targetCompletedRides.toString()) }
    var selectedDriver by remember { mutableStateOf<ShuttleDriver?>(null) }

    val todayKey = remember { formatCairoDayKey(System.currentTimeMillis()) }
    val sevenDaysAgoMillis = remember {
        Calendar.getInstance(cairoTimeZone).apply { add(Calendar.DAY_OF_YEAR, -7) }.timeInMillis
    }

    if (showEditGoalDialog) {
        AlertDialog(
            containerColor = colors.cardSurface,
            onDismissRequest = { showEditGoalDialog = false },
            title = { Text("تعديل الهدف اليومي للسائقين", color = colors.headingInk) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = targetEgpDraft,
                        onValueChange = { targetEgpDraft = it.filter(Char::isDigit).take(5) },
                        label = { Text("المبلغ المستهدف يومياً (ج.م)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = targetRidesDraft,
                        onValueChange = { targetRidesDraft = it.filter(Char::isDigit).take(3) },
                        label = { Text("عدد الرحلات المستهدف يومياً") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isMutating,
                    onClick = {
                        val egp = targetEgpDraft.toIntOrNull()?.coerceIn(50, 50_000) ?: goalSettings.targetEarningsEgp
                        val rides = targetRidesDraft.toIntOrNull()?.coerceIn(1, 200) ?: goalSettings.targetCompletedRides
                        showEditGoalDialog = false
                        onUpdateGoals(DriverGoalSettings(targetEarningsEgp = egp, targetCompletedRides = rides))
                    }
                ) {
                    Text("حفظ الهدف", color = colors.accentBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditGoalDialog = false }) { Text("إلغاء") }
            }
        )
    }

    selectedDriver?.let { driver ->
        val allRides = (completedRidesState as? UiState.Success)?.data.orEmpty()
        val driverRides = allRides.filter { it.driverId == driver.id }
        val groupedByDay = driverRides.groupBy { ride ->
            val ts = ride.updatedAt?.toDate()?.time ?: ride.createdAt?.toDate()?.time ?: System.currentTimeMillis()
            formatCairoDayKey(ts)
        }.toSortedMap(compareByDescending { it })
        val driverRecordings = safetyRecordings.filter { rec ->
            rec.driverId == driver.id || driverRides.any { it.id == rec.rideId }
        }

        AlertDialog(
            containerColor = colors.cardSurface,
            onDismissRequest = { selectedDriver = null },
            title = { Text("${driver.fullName} • عربية ${driver.carNumber}", color = colors.headingInk) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (groupedByDay.isEmpty()) {
                        Text("لا توجد رحلات مكتملة مسجلة لهذا السائق بعد.", color = colors.textSecondary)
                    } else {
                        groupedByDay.forEach { (dayKey, ridesInDay) ->
                            val dayTotal = ridesInDay.sumOf { it.fareEgp }.toInt()
                            ShuttleCard(containerColor = colors.blueTintSoft, borderColor = colors.blueBorder, cornerRadius = 14.dp, padding = 10.dp) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(formatCairoDayLabel(dayKey), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                                    Text("$dayTotal ج.م (${ridesInDay.size})", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = colors.accentBlue)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                ridesInDay.forEach { r ->
                                    val ts = r.updatedAt?.toDate()?.time ?: r.createdAt?.toDate()?.time
                                    Text(
                                        text = "• ${r.pickupName} ← ${r.destinationName} (${r.fareEgp.toInt()} ج.م${ts?.let { " • " + formatAdminDate(it).substringAfter(" - ") } ?: ""})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                    if (driverRecordings.isNotEmpty()) {
                        Text("تسجيلات الأمان المرتبطة (${driverRecordings.size}):", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                        driverRecordings.forEach { rec ->
                            val ts = rec.createdAt?.toDate()?.time
                            Text(
                                text = "• ${rec.pickupName.ifBlank { "رحلة" }} (${formatDurationMmSs(rec.durationSeconds)}) • ${if (rec.hasPlayableRemoteFile) "تم الرفع" else "غير مرفوع"}${ts?.let { " • " + formatAdminDate(it) } ?: ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedDriver = null }) { Text("إغلاق") }
            }
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp)
    ) {
        headerContent()
        // Admin Daily Goal Config Card
        ShuttleCard(containerColor = colors.cardSurface, borderColor = colors.blueBorder, cornerRadius = 16.dp, padding = 14.dp) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("الهدف اليومي المعتمد (توقيت القاهرة)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${goalSettings.targetEarningsEgp} ج.م يومياً • أو ${goalSettings.targetCompletedRides} رحلة مكتملة",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.accentBlue
                    )
                }
                Surface(
                    onClick = { showEditGoalDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    color = colors.blueTint
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تعديل", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = colors.accentBlue)
                    }
                }
            }
        }

        when (completedRidesState) {
            is UiState.Loading -> {
                ShuttleCard(containerColor = colors.cardSurface, borderColor = colors.borderLight, cornerRadius = 16.dp, padding = 20.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = colors.accentBlue, strokeWidth = 2.5.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("جاري حساب أرباح وأهداف السائقين...", color = colors.textSecondary)
                    }
                }
            }
            is UiState.Error -> {
                ShuttleCard(containerColor = colors.errorSoft, borderColor = colors.errorAccent.copy(alpha = 0.25f), cornerRadius = 16.dp, padding = 14.dp) {
                    Text(completedRidesState.message, color = colors.errorAccent, style = MaterialTheme.typography.bodyMedium)
                }
            }
            is UiState.Success -> {
                val filteredRides = completedRidesState.data.filter { ride ->
                    val ts = ride.updatedAt?.toDate()?.time ?: ride.createdAt?.toDate()?.time ?: 0L
                    when (dateRange) {
                        "today" -> ts > 0L && formatCairoDayKey(ts) == todayKey
                        "week" -> ts >= sevenDaysAgoMillis
                        else -> true
                    }
                }
                if (fleetDrivers.isEmpty()) {
                    AdminEmptyStateCard("لا يوجد سائقون مسجلون لعرض تقارير الأهداف.")
                } else {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val columns = if (maxWidth >= 560.dp) 2 else 1
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            fleetDrivers.chunked(columns).forEachIndexed { rowIdx, rowDrivers ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    rowDrivers.forEachIndexed { colIdx, driver ->
                                        val itemIdx = rowIdx * columns + colIdx
                                        val ridesForDriver = filteredRides.filter { it.driverId == driver.id }
                                        val earnings = ridesForDriver.sumOf { it.fareEgp }.toInt()
                                        val ridesCount = ridesForDriver.size
                                        val target = goalSettings.targetEarningsEgp.coerceAtLeast(1)
                                        val progressTarget = (earnings.toFloat() / target.toFloat()).coerceIn(0f, 1f)
                                        val animatedProgress by animateFloatAsState(
                                            targetValue = progressTarget,
                                            animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
                                            label = "goal_progress_${driver.id}"
                                        )
                                        val pct = ((earnings * 100f) / target).toInt().coerceAtMost(999)

                                        AdminStaggeredCard(index = itemIdx, modifier = Modifier.weight(1f)) {
                                            ShuttleCard(
                                                containerColor = colors.cardSurface,
                                                borderColor = if (pct >= 100) colors.successAccent.copy(alpha = 0.4f) else colors.blueBorder.copy(alpha = 0.6f),
                                                cornerRadius = 18.dp,
                                                padding = 14.dp,
                                                modifier = Modifier.clickable { selectedDriver = driver }
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text("${driver.fullName} • عربية ${driver.carNumber}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                                                        Text("$ridesCount رحلة مكتملة • $earnings / $target ج.م", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                                    }
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = if (pct >= 100) colors.successSoft else colors.blueTint
                                                    ) {
                                                        Text(
                                                            text = "$pct%",
                                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                            color = if (pct >= 100) colors.successAccent else colors.accentBlue,
                                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(8.dp))
                                                LinearProgressIndicator(
                                                    progress = { animatedProgress },
                                                    color = if (pct >= 100) colors.successAccent else colors.accentBlue,
                                                    trackColor = colors.blueBorder.copy(alpha = 0.35f),
                                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text("اضغط لعرض التفاصيل حسب اليوم والرحلات", style = MaterialTheme.typography.labelSmall, color = colors.accentBlue)
                                            }
                                        }
                                    }
                                    if (rowDrivers.size < columns) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}

@Composable
private fun AdminTariffsTab(
    tariffOverrides: Map<Int, Int>,
    isMutating: Boolean,
    searchQuery: String,
    rideTypeFilter: String,
    headerContent: @Composable () -> Unit,
    onUpdateTariff: (OfficialTariffItem, Int) -> Unit
) {
    val colors = ShuttleTheme.colors
    var editingItem by remember { mutableStateOf<OfficialTariffItem?>(null) }
    var fareInput by remember { mutableStateOf("") }

    if (editingItem != null) {
        val target = editingItem!!
        AlertDialog(
            containerColor = colors.cardSurface,
            onDismissRequest = { editingItem = null },
            title = { Text("تعديل التعريفة", color = colors.headingInk) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(target.route, style = MaterialTheme.typography.bodyMedium, color = colors.headingInk)
                    Text("السعر الحالي: ${tariffOverrides[target.number] ?: target.fareEgp} ج.م", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    OutlinedTextField(
                        value = fareInput,
                        onValueChange = { if (it.all(Char::isDigit)) fareInput = it },
                        label = { Text("السعر الجديد (ج.م)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("أدخل سعراً من 5 إلى 500 جنيه. سيُحفظ التغيير مباشرة ويظهر للمستخدمين.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isMutating && (fareInput.toIntOrNull()?.let { it in 5..500 } == true),
                    onClick = {
                        val newFare = fareInput.toIntOrNull() ?: target.fareEgp
                        editingItem = null
                        onUpdateTariff(target, newFare)
                    }
                ) {
                    Text("حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) { Text("إلغاء") }
            }
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp)
    ) {
        headerContent()
        val modifiedCount = DreamlandCatalog.officialTariffList.count { item ->
            tariffOverrides[item.number]?.let { it != item.fareEgp } == true
        }
        ShuttleCard(containerColor = colors.blueTint, borderColor = colors.blueBorder, cornerRadius = 18.dp, padding = 16.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("التعريفة الرسمية لدريم لاند", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                Text("${DreamlandCatalog.officialTariffList.size} مساراً • $modifiedCount تعريفة معدلة • التغييرات محفوظة ومزامنة", style = MaterialTheme.typography.bodySmall, color = colors.accentBlue)
            }
        }
        val filteredItems = DreamlandCatalog.officialTariffList.filter { item ->
            val matchesType = rideTypeFilter == "all" ||
                (rideTypeFilter == "shared" && item.isShared) ||
                (rideTypeFilter == "private" && !item.isShared)
            matchesType && item.route.contains(searchQuery.trim(), ignoreCase = true)
        }
        if (filteredItems.isEmpty()) {
            AdminEmptyStateCard("لا توجد مسارات تطابق البحث.")
        }
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columns = if (maxWidth >= 560.dp) 2 else 1
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                filteredItems.chunked(columns).forEachIndexed { rowIdx, rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEachIndexed { colIdx, item ->
                            val itemIdx = rowIdx * columns + colIdx
                            val effectiveFare = tariffOverrides[item.number] ?: item.fareEgp
                            AdminStaggeredCard(index = itemIdx, modifier = Modifier.weight(1f)) {
                                ShuttleCard(containerColor = colors.cardSurface, borderColor = colors.borderLight, cornerRadius = 18.dp, padding = 14.dp) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${item.number}. ${item.route}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Surface(shape = RoundedCornerShape(8.dp), color = if (item.isShared) colors.successSoft else colors.blueTint) {
                                                    Text(item.rideType, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (item.isShared) colors.successAccent else colors.accentBlue, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                                }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = colors.blueTintSoft
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                ) {
                                                    Text("$effectiveFare", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = colors.accentBlue)
                                                    Text("ج.م", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                                }
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            Surface(
                                                onClick = {
                                                    editingItem = item
                                                    fareInput = effectiveFare.toString()
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                color = colors.blueTintSoft,
                                                border = BorderStroke(1.dp, colors.blueBorder),
                                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                                                    Icon(Icons.Outlined.Edit, contentDescription = "تعديل", tint = colors.accentBlue, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("تعديل السعر", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                                                }
                                            }
                                            if (tariffOverrides[item.number]?.let { it != item.fareEgp } == true) {
                                                Surface(
                                                    onClick = { onUpdateTariff(item, item.fareEgp) },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = colors.subtleSurface,
                                                    border = BorderStroke(1.dp, colors.borderLight),
                                                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                                                ) {
                                                    Text("إرجاع الرسمي", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = colors.textSecondary, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (rowItems.size < columns) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}
