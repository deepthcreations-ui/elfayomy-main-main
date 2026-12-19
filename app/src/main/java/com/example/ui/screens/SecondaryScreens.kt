package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import coil.compose.AsyncImage
import com.example.R
import com.example.data.auth.BiometricAuthHelper
import com.example.data.model.AddressCategory
import com.example.data.model.DreamlandCatalog
import com.example.data.model.DreamlandLocation
import com.example.data.model.ResidentNotification
import com.example.data.model.ResidentProfile
import com.example.data.model.RideBooking
import com.example.data.model.RideStatus
import com.example.data.model.SavedAddress
import com.example.ui.components.ShuttleCard
import com.example.ui.components.ShuttleEmptyState
import com.example.ui.components.ShuttlePrimaryButton
import com.example.ui.components.ShuttleSecondaryButton
import com.example.ui.components.ShuttleTextField
import com.example.ui.components.ShuttleTokens
import com.example.ui.components.ShuttleTopBar
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.PrimaryNavyDeep
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShuttleTheme
import com.example.ui.theme.SoftBlue
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Locale

private enum class RideHistoryFilter(val label: String) {
    ALL("جميع الرحلات"),
    COMPLETED("مكتملة"),
    CANCELLED("ملغاة")
}

@Composable
fun RideHistoryScreen(
    ridesState: UiState<List<RideBooking>>,
    onBack: () -> Unit,
    onBookFirstRide: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = ShuttleTheme.colors
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.forLanguageTag("ar")) }
    var activeFilter by remember { mutableStateOf(RideHistoryFilter.ALL) }

    Scaffold(
        containerColor = colors.appBackground,
        topBar = {
            ShuttleTopBar(title = "سجل الطلبات", onBackClick = onBack)
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (ridesState) {
                is UiState.Loading -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        CircularProgressIndicator(color = colors.accentBlue)
                    }
                }

                is UiState.Error -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize().padding(24.dp)
                    ) {
                        Text(ridesState.message, color = colors.errorAccent, style = MaterialTheme.typography.bodyLarge)
                    }
                }

                is UiState.Success -> {
                    val allRides = ridesState.data
                    if (allRides.isEmpty()) {
                        ShuttleEmptyState(
                            illustrationResId = R.drawable.img_empty_rides_1797178427626,
                            title = "لا توجد رحلات سابقة بعد",
                            description = "ستظهر جميع رحلاتك المكتملة والملغاة وتفاصيل الأجرة هنا.",
                            actionLabel = "اطلب رحلتك الأولى",
                            onActionClick = onBookFirstRide,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val filteredRides = remember(allRides, activeFilter) {
                            when (activeFilter) {
                                RideHistoryFilter.ALL -> allRides
                                RideHistoryFilter.COMPLETED -> allRides.filter { it.statusEnum == RideStatus.COMPLETED }
                                RideHistoryFilter.CANCELLED -> allRides.filter { it.statusEnum == RideStatus.CANCELLED }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .widthIn(max = ShuttleTokens.MaxContentWidth)
                                .fillMaxSize()
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                RideHistoryFilter.entries.forEach { filter ->
                                    val selected = activeFilter == filter
                                    FilterChip(
                                        selected = selected,
                                        onClick = { activeFilter = filter },
                                        modifier = Modifier.testTag("history_filter_${filter.name.lowercase()}"),
                                        label = {
                                            Text(
                                                text = filter.label,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = colors.subtleSurface,
                                            labelColor = colors.textSecondary,
                                            selectedContainerColor = colors.blueTint,
                                            selectedLabelColor = colors.headingInk
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = selected,
                                            borderColor = colors.borderLight,
                                            selectedBorderColor = colors.accentBlue
                                        )
                                    )
                                }
                            }

                            if (filteredRides.isEmpty()) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize().padding(24.dp)
                                ) {
                                    Text(
                                        text = "لا توجد رحلات ضمن هذا التصنيف",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = colors.textSecondary
                                    )
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .navigationBarsPadding()
                                ) {
                                    items(filteredRides, key = { it.id }) { ride ->
                                        val status = ride.statusEnum
                                        val (statusBg, statusFg) = when (status) {
                                            RideStatus.COMPLETED -> colors.successSoft to colors.successAccent
                                            RideStatus.CANCELLED -> colors.errorSoft to colors.errorAccent
                                            else -> colors.blueTint to colors.headingInk
                                        }

                                        ShuttleCard(
                                            containerColor = colors.cardSurface,
                                            borderColor = colors.borderLight,
                                            cornerRadius = 20.dp,
                                            padding = 16.dp,
                                            elevation = if (colors.isDark) 0.dp else 1.dp,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = ride.createdAt?.toDate()?.let { dateFormatter.format(it) } ?: "الآن",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.textSecondary
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = statusBg
                                                ) {
                                                    Text(
                                                        text = status.arabicLabel,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = statusFg,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(14.dp))

                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    modifier = Modifier.padding(horizontal = 4.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(colors.accentBlue)
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .width(2.dp)
                                                            .height(22.dp)
                                                            .background(colors.blueBorder)
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(RoundedCornerShape(3.dp))
                                                            .background(colors.headingInk)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = ride.pickupName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = colors.textPrimary
                                                    )
                                                    Spacer(modifier = Modifier.height(10.dp))
                                                    Text(
                                                        text = ride.destinationName,
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = colors.headingInk
                                                    )
                                                }
                                            }

                                            HorizontalDivider(
                                                color = colors.divider,
                                                modifier = Modifier.padding(vertical = 12.dp)
                                            )

                                            Row(
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = colors.subtleSurface,
                                                    border = BorderStroke(1.dp, colors.borderLight)
                                                ) {
                                                    Text(
                                                        text = "${ride.vehicleTierEnum.arabicName} • ${ride.distanceKm} كم",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.textSecondary,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                                Text(
                                                    text = "${ride.fareEgp.toInt()} ج.م",
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = colors.accentBlue
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedAddressesScreen(
    addressesState: UiState<List<SavedAddress>>,
    onBack: () -> Unit,
    onAddAddress: (String, String, AddressCategory, Double, Double) -> Unit,
    onDeleteAddress: (String) -> Unit,
    onUseAddressAsDestination: (DreamlandLocation) -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = ShuttleTheme.colors
    var showAddSheet by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = colors.appBackground,
        topBar = {
            ShuttleTopBar(title = "عناويني", onBackClick = onBack)
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = PrimaryBlue,
                contentColor = PureWhite,
                shape = RoundedCornerShape(22.dp),
                icon = {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "إضافة عنوان"
                    )
                },
                text = {
                    Text(
                        text = "إضافة عنوان",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                },
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("add_address_fab")
            )
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (addressesState) {
                is UiState.Loading -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        CircularProgressIndicator(color = colors.accentBlue)
                    }
                }

                is UiState.Error -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize().padding(24.dp)
                    ) {
                        Text(addressesState.message, color = colors.errorAccent)
                    }
                }

                is UiState.Success -> {
                    val addresses = addressesState.data
                    if (addresses.isEmpty()) {
                        ShuttleEmptyState(
                            illustrationResId = R.drawable.img_empty_rides_1797178427626,
                            title = "لا توجد عناوين محفوظة",
                            description = "احفظ عنوان منزلك أو عملك أو أماكنك المفضلة لطلب الرحلة بنقرة واحدة.",
                            actionLabel = "إضافة عنوان جديد",
                            onActionClick = { showAddSheet = true },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .widthIn(max = ShuttleTokens.MaxContentWidth)
                                .fillMaxSize()
                                .navigationBarsPadding()
                        ) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    shadowElevation = if (colors.isDark) 0.dp else 3.dp,
                                    border = BorderStroke(
                                        1.dp,
                                        if (colors.isDark) colors.blueBorder.copy(alpha = 0.6f) else PrimaryBlue.copy(alpha = 0.16f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(ShuttleTokens.NavyHeaderGradient)
                                            .padding(16.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(PureWhite.copy(alpha = 0.16f))
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.BookmarkBorder,
                                                contentDescription = null,
                                                tint = PureWhite,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "أماكنك السريعة",
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = PureWhite
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = PrimaryBlue
                                                ) {
                                                    Text(
                                                        text = "${addresses.size} محفوظة",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = PureWhite,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "اضغط على أي عنوان لتعيينه مباشرةً كوجهة على الخريطة.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SoftBlue
                                            )
                                        }
                                    }
                                }
                            }

                            items(addresses, key = { it.id }) { addr ->
                                val (icon, badgeBg, badgeFg) = when (addr.categoryEnum) {
                                    AddressCategory.HOME -> Triple(Icons.Outlined.Home, colors.blueTint, colors.accentBlue)
                                    AddressCategory.WORK -> Triple(Icons.Outlined.WorkOutline, colors.subtleSurface, colors.headingInk)
                                    AddressCategory.FAVORITE -> Triple(Icons.Outlined.FavoriteBorder, colors.errorSoft, colors.errorAccent)
                                    AddressCategory.CUSTOM -> Triple(Icons.Outlined.LocationOn, colors.successSoft, colors.successAccent)
                                }
                                val destinationPayload = DreamlandLocation(
                                    id = addr.id,
                                    name = addr.label,
                                    area = addr.addressText,
                                    latitude = addr.latitude,
                                    longitude = addr.longitude
                                )

                                ShuttleCard(
                                    onClick = { onUseAddressAsDestination(destinationPayload) },
                                    containerColor = colors.cardSurface,
                                    borderColor = colors.borderLight,
                                    cornerRadius = 22.dp,
                                    padding = 14.dp,
                                    elevation = if (colors.isDark) 0.dp else 2.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(badgeBg)
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = badgeFg,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = addr.label,
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = colors.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = badgeBg
                                                ) {
                                                    Text(
                                                        text = addr.categoryEnum.arabicLabel,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = badgeFg,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = addr.addressText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.textSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteAddress(addr.id) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = "حذف العنوان",
                                                tint = colors.errorAccent,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))
                                    HorizontalDivider(color = colors.divider)
                                    Spacer(modifier = Modifier.height(10.dp))

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "انقر لتطبيق العنوان كوجهة",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary
                                        )
                                        Surface(
                                            onClick = { onUseAddressAsDestination(destinationPayload) },
                                            shape = RoundedCornerShape(14.dp),
                                            color = colors.blueTint,
                                            border = BorderStroke(1.dp, colors.blueBorder),
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.NearMe,
                                                    contentDescription = null,
                                                    tint = colors.accentBlue,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "تعيين كوجهة",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = colors.headingInk
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        var selectedCategory by remember { mutableStateOf(AddressCategory.HOME) }
        var label by remember { mutableStateOf(AddressCategory.HOME.arabicLabel) }
        var selectedPlace by remember { mutableStateOf(DreamlandCatalog.places.first()) }
        var addressDetails by remember { mutableStateOf(DreamlandCatalog.places.first().area) }

        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.cardSurface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "إضافة عنوان جديد",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.headingInk
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "احفظ موقعك المعتاد لسهولة الحجز السريع",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    IconButton(
                        onClick = { showAddSheet = false },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "إغلاق",
                            tint = colors.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "تصنيف العنوان",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(AddressCategory.entries) { cat ->
                        val catSelected = selectedCategory == cat
                        FilterChip(
                            selected = catSelected,
                            onClick = {
                                selectedCategory = cat
                                if (cat != AddressCategory.CUSTOM) {
                                    label = cat.arabicLabel
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            label = {
                                Text(
                                    text = cat.arabicLabel,
                                    fontWeight = if (catSelected) FontWeight.Bold else FontWeight.Medium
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
                                selected = catSelected,
                                borderColor = colors.borderLight,
                                selectedBorderColor = PrimaryBlue
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                ShuttleTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = "اسم العنوان",
                    placeholder = "المنزل / العمل / الجامعة",
                    testTag = "address_label_input"
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "اختر المنطقة",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(DreamlandCatalog.places.take(8), key = { it.id }) { place ->
                        val placeSelected = selectedPlace.id == place.id
                        FilterChip(
                            selected = placeSelected,
                            onClick = {
                                selectedPlace = place
                                addressDetails = "${place.name} - ${place.area}"
                            },
                            shape = RoundedCornerShape(16.dp),
                            label = {
                                Text(
                                    text = place.name,
                                    fontWeight = if (placeSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = colors.subtleSurface,
                                labelColor = colors.textSecondary,
                                selectedContainerColor = colors.blueTint,
                                selectedLabelColor = colors.headingInk
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = placeSelected,
                                borderColor = colors.borderLight,
                                selectedBorderColor = PrimaryBlue
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                ShuttleTextField(
                    value = addressDetails,
                    onValueChange = { addressDetails = it },
                    label = "تفاصيل العنوان",
                    placeholder = "رقم العمارة مثل NC 5B أو العلامة المميزة",
                    testTag = "address_details_input"
                )
                Spacer(modifier = Modifier.height(18.dp))
                ShuttlePrimaryButton(
                    text = "حفظ العنوان",
                    enabled = label.isNotBlank() && addressDetails.isNotBlank(),
                    onClick = {
                        onAddAddress(
                            label,
                            addressDetails,
                            selectedCategory,
                            selectedPlace.latitude,
                            selectedPlace.longitude
                        )
                        showAddSheet = false
                    },
                    testTag = "save_address_button"
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun NotificationsScreen(
    notificationsState: UiState<List<ResidentNotification>>,
    onBack: () -> Unit,
    onMarkRead: (String) -> Unit,
    onDeleteAll: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = ShuttleTheme.colors
    val dateFormatter = remember { SimpleDateFormat("dd MMM • hh:mm a", Locale.forLanguageTag("ar")) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            containerColor = colors.cardSurface,
            titleContentColor = colors.headingInk,
            textContentColor = colors.textSecondary,
            shape = RoundedCornerShape(24.dp),
            title = { Text("حذف كل الإشعارات؟", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف سجل الإشعارات بالكامل من حسابك.") },
            confirmButton = {
                TextButton(onClick = { confirmDeleteAll = false; onDeleteAll() }) {
                    Text("حذف الجميع", color = colors.errorAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAll = false }) { Text("إلغاء") }
            }
        )
    }

    Scaffold(
        containerColor = colors.appBackground,
        topBar = {
            ShuttleTopBar(title = "الإشعارات", onBackClick = onBack)
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (notificationsState) {
                is UiState.Loading -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        CircularProgressIndicator(color = colors.accentBlue)
                    }
                }

                is UiState.Error -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize().padding(24.dp)
                    ) {
                        Text(notificationsState.message, color = colors.errorAccent)
                    }
                }

                is UiState.Success -> {
                    val items = notificationsState.data
                    val unreadCount = items.count { !it.read }
                    if (items.isEmpty()) {
                        ShuttleEmptyState(
                            illustrationResId = R.drawable.img_empty_rides_1797178427626,
                            title = "لا توجد إشعارات جديدة",
                            description = "ستصلك هنا تنبيهات الرحلات وتحديثات السلامة فور حدوثها.",
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .widthIn(max = ShuttleTokens.MaxContentWidth)
                                .fillMaxSize()
                                .navigationBarsPadding()
                        ) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = colors.cardSurface,
                                    border = BorderStroke(1.dp, colors.borderLight),
                                    shadowElevation = if (colors.isDark) 0.dp else 1.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(colors.blueTint)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.NotificationsActive,
                                                    contentDescription = null,
                                                    tint = colors.accentBlue,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Column {
                                                Text(
                                                    text = "${items.size} إشعار",
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = colors.headingInk
                                                )
                                                Text(
                                                    text = if (unreadCount > 0) "$unreadCount إشعار غير مقروء" else "تمت قراءة جميع الإشعارات",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (unreadCount > 0) colors.accentBlue else colors.textSecondary
                                                )
                                            }
                                        }
                                        Surface(
                                            onClick = { confirmDeleteAll = true },
                                            shape = RoundedCornerShape(16.dp),
                                            color = colors.errorSoft,
                                            border = BorderStroke(1.dp, colors.errorAccent.copy(alpha = 0.25f)),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("notifications_delete_all_button")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = null,
                                                    tint = colors.errorAccent,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "حذف الجميع",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = colors.errorAccent
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            items(items, key = { it.id }) { notif ->
                                val (catIcon, catBg, catTint, catLabel) = when (notif.category.lowercase()) {
                                    "safety" -> Quadruple(
                                        Icons.Outlined.Shield,
                                        colors.errorSoft,
                                        colors.errorAccent,
                                        "السلامة والأمان"
                                    )
                                    "ride" -> Quadruple(
                                        Icons.Outlined.DirectionsCar,
                                        colors.blueTint,
                                        colors.accentBlue,
                                        "الرحلات"
                                    )
                                    else -> Quadruple(
                                        Icons.Outlined.Notifications,
                                        colors.subtleSurface,
                                        colors.headingInk,
                                        "النظام"
                                    )
                                }
                                val timeLabel = notif.createdAt?.toDate()?.let { dateFormatter.format(it) } ?: "الآن"

                                ShuttleCard(
                                    onClick = { if (!notif.read) onMarkRead(notif.id) },
                                    containerColor = if (notif.read) colors.cardSurface else colors.blueTintSoft,
                                    borderColor = if (notif.read) colors.borderLight else colors.accentBlue.copy(alpha = 0.5f),
                                    cornerRadius = 22.dp,
                                    padding = 14.dp,
                                    elevation = if (notif.read || colors.isDark) 0.dp else 2.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(verticalAlignment = Alignment.Top) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(15.dp))
                                                .background(catBg)
                                        ) {
                                            Icon(
                                                imageVector = catIcon,
                                                contentDescription = null,
                                                tint = catTint,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = notif.title,
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontWeight = if (notif.read) FontWeight.SemiBold else FontWeight.Bold
                                                    ),
                                                    color = colors.textPrimary,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                if (!notif.read) {
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = PrimaryBlue
                                                    ) {
                                                        Text(
                                                            text = "جديد",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = PureWhite,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                } else {
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = catBg
                                                    ) {
                                                        Text(
                                                            text = catLabel,
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                            color = catTint,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(5.dp))
                                            Text(
                                                text = notif.body,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.textSecondary
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = timeLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.textSecondary.copy(alpha = 0.85f)
                                                )
                                                if (!notif.read) {
                                                    Text(
                                                        text = "اضغط لتحديد كمقروء",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = colors.accentBlue
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

@Composable
fun SettingsScreen(
    profile: ResidentProfile?,
    authPhotoUrl: String? = null,
    isUploadingPhoto: Boolean = false,
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    onSelectThemeMode: (AppThemeMode) -> Unit = {},
    onBack: () -> Unit,
    onUpdateCity: (String) -> Unit,
    onUpdateSettings: (displayName: String?, passkeyEnabled: Boolean?, notificationsEnabled: Boolean?) -> Unit,
    onUploadProfilePhoto: (Uri) -> Unit = {},
    onSaveEmergencyContact: (String, String) -> Unit = { _, _ -> },
    onToggleSafetyAudio: (Boolean) -> Unit = {},
    onSignOut: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = ShuttleTheme.colors
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    var nameDraft by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
    var emergencyNameDraft by remember(profile?.emergencyContactName) {
        mutableStateOf(profile?.emergencyContactName.orEmpty())
    }
    var emergencyPhoneDraft by remember(profile?.emergencyContactPhone) {
        mutableStateOf(profile?.emergencyContactPhone.orEmpty())
    }
    var passkeyChecked by remember(profile?.passkeyEnabled) {
        mutableStateOf(profile?.passkeyEnabled == true || BiometricAuthHelper.isQuickUnlockEnabled(context))
    }
    var notificationsChecked by remember(profile?.notificationsEnabled) { mutableStateOf(profile?.notificationsEnabled != false) }
    var safetyAudioChecked by remember(profile?.safetyAudioEnabled) { mutableStateOf(profile?.safetyAudioEnabled == true) }

    val resolvedPhotoUrl = profile?.photoUrl?.takeIf { it.isNotBlank() }
        ?: authPhotoUrl?.takeIf { it.isNotBlank() }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUploadProfilePhoto(uri)
        }
    }
    val openPhotoPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    Scaffold(
        containerColor = colors.appBackground,
        topBar = {
            ShuttleTopBar(title = "الإعدادات", onBackClick = onBack)
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = ShuttleTokens.MaxContentWidth)
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Executive Navy Gradient Profile Hero Card with Photo Upload
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    shadowElevation = if (colors.isDark) 0.dp else 5.dp,
                    border = BorderStroke(
                        1.dp,
                        if (colors.isDark) colors.blueBorder.copy(alpha = 0.7f) else PrimaryBlue.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(PrimaryNavyDeep, PrimaryNavy, PrimaryBlue)
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(if (resolvedPhotoUrl == null) PureWhite.copy(alpha = 0.94f) else PureWhite.copy(alpha = 0.18f))
                                    .border(2.dp, PureWhite.copy(alpha = 0.85f), CircleShape)
                                    .clickable(enabled = !isUploadingPhoto) { openPhotoPicker() }
                            ) {
                                if (resolvedPhotoUrl != null) {
                                    AsyncImage(
                                        model = resolvedPhotoUrl,
                                        contentDescription = "الصورة الشخصية للمقيم",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_brand_logo_art),
                                        contentDescription = "الصورة الافتراضية للحساب",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(44.dp)
                                    )
                                }

                                if (isUploadingPhoto) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(PrimaryNavyDeep.copy(alpha = 0.65f))
                                    ) {
                                        CircularProgressIndicator(
                                            color = PureWhite,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                } else {
                                    Surface(
                                        shape = CircleShape,
                                        color = PrimaryBlue,
                                        border = BorderStroke(1.5.dp, PureWhite),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(26.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.CameraAlt,
                                                contentDescription = null,
                                                tint = PureWhite,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = profile?.displayName?.ifBlank { "مقيم الفيومي" } ?: "مقيم الفيومي",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = PureWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (profile?.phoneVerified == true) {
                                        Icon(
                                            imageVector = Icons.Outlined.Verified,
                                            contentDescription = "حساب موثق",
                                            tint = SoftBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = profile?.phoneNumber?.takeIf { it.isNotBlank() }
                                        ?: profile?.email?.takeIf { it.isNotBlank() }
                                        ?: "حساب الفيومي ترانسبورت",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoftBlue,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    onClick = { if (!isUploadingPhoto) openPhotoPicker() },
                                    shape = RoundedCornerShape(16.dp),
                                    color = PureWhite.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.3f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("settings_upload_photo_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AddAPhoto,
                                            contentDescription = null,
                                            tint = PureWhite,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (isUploadingPhoto) {
                                                "جاري رفع الصورة..."
                                            } else if (resolvedPhotoUrl != null) {
                                                "تغيير الصورة"
                                            } else {
                                                "رفع صورة"
                                            },
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = PureWhite
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PureWhite.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "المنطقة: ${profile?.city?.ifBlank { "دريم لاند" } ?: "دريم لاند"}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PureWhite.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DirectionsCar,
                                        contentDescription = null,
                                        tint = PureWhite,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "${profile?.totalTrips ?: 0} رحلة",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = PureWhite
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PureWhite.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Star,
                                        contentDescription = null,
                                        tint = WarningAmber,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.1f", profile?.rating ?: 5.0),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = PureWhite
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "الملف الشخصي والظهور للسائق",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.headingInk
                )

                ShuttleCard(
                    containerColor = colors.cardSurface,
                    borderColor = colors.borderLight,
                    cornerRadius = 22.dp,
                    padding = 16.dp
                ) {
                    Text(
                        text = "بيانات الحساب",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "يظهر اسمك وصورتك للكابتن فور قبول الرحلة لتسهيل التعرف عليك عند البوابة أو العمارة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Account summary info pills
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingsAccountDetailRow(
                            icon = Icons.Outlined.Phone,
                            label = "رقم الهاتف",
                            value = profile?.phoneNumber?.takeIf { it.isNotBlank() } ?: "غير مضاف"
                        )
                        SettingsAccountDetailRow(
                            icon = Icons.Outlined.Email,
                            label = "البريد الإلكتروني",
                            value = profile?.email?.takeIf { it.isNotBlank() } ?: "غير مرتبط"
                        )
                    }

                    HorizontalDivider(color = colors.divider, modifier = Modifier.padding(vertical = 14.dp))

                    ShuttleTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        label = "اسمك الظاهر للسائق",
                        placeholder = "مثال: أحمد محمد - NC 5B",
                        leadingIcon = Icons.Outlined.Person,
                        testTag = "settings_name_input"
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    ShuttlePrimaryButton(
                        text = "حفظ الاسم الظاهر",
                        enabled = nameDraft.isNotBlank() && nameDraft.trim() != profile?.displayName.orEmpty(),
                        onClick = { onUpdateSettings(nameDraft.trim(), null, null) },
                        testTag = "settings_save_name_button"
                    )
                }

                ShuttleCard(
                    containerColor = colors.cardSurface,
                    borderColor = colors.borderLight,
                    cornerRadius = 22.dp,
                    padding = 16.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.errorSoft)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = colors.errorAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "جهة اتصال الطوارئ",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = "تُستخدم للتواصل السريع في حالات الطوارئ أثناء الرحلة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    ShuttleTextField(
                        value = emergencyNameDraft,
                        onValueChange = { emergencyNameDraft = it },
                        label = "اسم جهة الطوارئ",
                        placeholder = "مثال: محمد علي",
                        leadingIcon = Icons.Outlined.Person,
                        testTag = "settings_emergency_name_input"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ShuttleTextField(
                        value = emergencyPhoneDraft,
                        onValueChange = { emergencyPhoneDraft = it },
                        label = "رقم هاتف الطوارئ",
                        placeholder = "01XXXXXXXXX",
                        leadingIcon = Icons.Outlined.Phone,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        testTag = "settings_emergency_phone_input"
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    val emergencyChanged = emergencyNameDraft.trim() != profile?.emergencyContactName.orEmpty() ||
                        emergencyPhoneDraft.trim() != profile?.emergencyContactPhone.orEmpty()
                    ShuttleSecondaryButton(
                        text = "حفظ جهة الطوارئ",
                        enabled = emergencyNameDraft.isNotBlank() && emergencyPhoneDraft.isNotBlank() && emergencyChanged,
                        onClick = {
                            onSaveEmergencyContact(emergencyNameDraft.trim(), emergencyPhoneDraft.trim())
                        },
                        testTag = "settings_save_emergency_button"
                    )
                }

                ShuttleCard(
                    containerColor = colors.cardSurface,
                    borderColor = colors.borderLight,
                    cornerRadius = 22.dp,
                    padding = 16.dp
                ) {
                    Text(
                        text = "المنطقة النشطة",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(DreamlandCatalog.operatingAreas) { area ->
                            val selected = area == (profile?.city?.ifBlank { "دريم لاند" } ?: "دريم لاند")
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateCity(area) },
                                shape = RoundedCornerShape(16.dp),
                                label = {
                                    Text(
                                        text = area,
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
                }

                Text(
                    text = "المظهر والوضع الليلي",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.headingInk
                )

                ShuttleCard(
                    containerColor = colors.cardSurface,
                    borderColor = colors.borderLight,
                    cornerRadius = 22.dp,
                    padding = 16.dp
                ) {
                    Text(
                        text = "مظهر التطبيق والخرائط",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "تخصيص الوضع الليلي للخرائط، المسارات المضيئة، وكافة الواجهات الرئيسية.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            val selected = themeMode == mode
                            val icon = when (mode) {
                                AppThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
                                AppThemeMode.LIGHT -> Icons.Outlined.LightMode
                                AppThemeMode.DARK -> Icons.Outlined.DarkMode
                            }
                            Surface(
                                onClick = { onSelectThemeMode(mode) },
                                shape = RoundedCornerShape(18.dp),
                                color = if (selected) colors.blueTint else colors.subtleSurface,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) PrimaryBlue else colors.borderLight
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_theme_${mode.wireValue}")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (selected) PrimaryBlue else colors.cardSurface)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (selected) PureWhite else colors.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = mode.arabicLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) colors.headingInk else colors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "الأمان والخصوصية والإشعارات",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.headingInk
                )

                ShuttleCard(
                    containerColor = colors.cardSurface,
                    borderColor = colors.borderLight,
                    cornerRadius = 22.dp,
                    padding = 16.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.blueTint)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Fingerprint,
                                contentDescription = null,
                                tint = colors.accentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "الدخول السريع بالبصمة / الوجه",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = if (BiometricAuthHelper.isBiometricAvailable(context)) {
                                    "قفل وفتح التطبيق ببصمة الإصبع أو التعرف على الوجه"
                                } else {
                                    "تفعيل تسجيل الدخول السريع المرتبط بالجهاز"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Switch(
                            checked = passkeyChecked,
                            onCheckedChange = { enable ->
                                if (enable && activity != null && BiometricAuthHelper.isBiometricAvailable(context)) {
                                    BiometricAuthHelper.authenticate(
                                        activity = activity,
                                        title = "تفعيل الدخول السريع",
                                        subtitle = "أكد بصمتك أو وجهك لتفعيل القفل السريع للتطبيق",
                                        onSuccess = {
                                            passkeyChecked = true
                                            BiometricAuthHelper.setQuickUnlockEnabled(context, true)
                                            onUpdateSettings(null, true, null)
                                        },
                                        onError = {
                                            passkeyChecked = false
                                        }
                                    )
                                } else {
                                    passkeyChecked = enable
                                    BiometricAuthHelper.setQuickUnlockEnabled(context, enable)
                                    onUpdateSettings(null, enable, null)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PureWhite,
                                checkedTrackColor = PrimaryBlue
                            )
                        )
                    }

                    HorizontalDivider(color = colors.divider, modifier = Modifier.padding(vertical = 12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.blueTint)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Mic,
                                contentDescription = null,
                                tint = colors.accentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "التسجيل الصوتي التلقائي (الوضع الآمن)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = "يشتغل تلقائياً مع كل رحلة ويُحفظ للإدارة فقط",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Switch(
                            checked = safetyAudioChecked,
                            onCheckedChange = {
                                safetyAudioChecked = it
                                onToggleSafetyAudio(it)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PureWhite,
                                checkedTrackColor = PrimaryBlue
                            )
                        )
                    }

                    HorizontalDivider(color = colors.divider, modifier = Modifier.padding(vertical = 12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.blueTint)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = null,
                                tint = colors.accentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "إشعارات الرحلات والسلامة",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = "استلام تنبيهات وصول الكابتن وتحديثات الأمان",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Switch(
                            checked = notificationsChecked,
                            onCheckedChange = {
                                notificationsChecked = it
                                onUpdateSettings(null, null, it)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PureWhite,
                                checkedTrackColor = PrimaryBlue
                            )
                        )
                    }
                }

                ShuttleSecondaryButton(
                    text = "تسجيل الخروج",
                    leadingIcon = Icons.AutoMirrored.Outlined.Logout,
                    onClick = onSignOut,
                    testTag = "settings_sign_out_button"
                )
            }
        }
    }
}

@Composable
private fun SettingsAccountDetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    val colors = ShuttleTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.subtleSurface,
        border = BorderStroke(1.dp, colors.borderLight),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.blueTint)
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
                    color = colors.textSecondary
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CityPickerSheet(
    currentCity: String,
    onSelectCity: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ShuttleTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.cardSurface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text(
                text = "اختر المنطقة",
                style = MaterialTheme.typography.titleLarge,
                color = colors.headingInk
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "تعمل سيارات شاتل الفيومي في كمبوند دريم لاند والمناطق المجاورة:",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DreamlandCatalog.operatingAreas.chunked(2).forEach { rowAreas ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowAreas.forEach { area ->
                            val selected = area == currentCity
                            Surface(
                                onClick = {
                                    onSelectCity(area)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) colors.blueTint else colors.subtleSurface,
                                border = BorderStroke(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) colors.accentBlue else colors.borderLight
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (selected) Icons.Outlined.CheckCircle else Icons.Outlined.DirectionsBus,
                                        contentDescription = null,
                                        tint = if (selected) colors.accentBlue else colors.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = area,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) colors.headingInk else colors.textPrimary
                                    )
                                }
                            }
                        }
                        if (rowAreas.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
