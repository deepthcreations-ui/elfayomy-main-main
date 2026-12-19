package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.ResidentProfile
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.BrandNavy
import com.example.ui.theme.BrandNavyDeep
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShuttleTheme
import com.example.ui.theme.SoftBlue
import com.example.ui.theme.WarningAmber

enum class DrawerRoute {
    MAP,
    CITY,
    RIDE_HISTORY,
    SAVED_ADDRESSES,
    NOTIFICATIONS,
    SAFETY,
    SETTINGS,
    ADMIN_DASHBOARD
}

@Composable
fun ShuttleSideDrawerOverlay(
    visible: Boolean,
    activeRoute: DrawerRoute,
    profile: ResidentProfile?,
    photoUrl: String?,
    unreadNotificationsCount: Int,
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    onSelectThemeMode: (AppThemeMode) -> Unit = {},
    onDismiss: () -> Unit,
    onNavigate: (DrawerRoute) -> Unit,
    onToggleDriverMode: () -> Unit,
    onSignOut: () -> Unit = {}
) {
    val colors = ShuttleTheme.colors
    var dragAccumulated by remember { mutableFloatStateOf(0f) }

    Box(modifier = Modifier.fillMaxSize()) {
        // Translucent backdrop scrim
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (colors.isDark) 0.66f else 0.44f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        // Elevated floating popup sidebar card
        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 10.dp)
                .padding(end = 12.dp)
        ) {
            Surface(
                color = colors.cardSurface,
                shadowElevation = 24.dp,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (colors.isDark) colors.blueBorder.copy(alpha = 0.7f) else colors.borderLight
                ),
                shape = RoundedCornerShape(
                    topStart = 0.dp,
                    bottomStart = 0.dp,
                    topEnd = 32.dp,
                    bottomEnd = 32.dp
                ),
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.86f)
                    .widthIn(max = 368.dp)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (dragAccumulated > 70f) {
                                    onDismiss()
                                }
                                dragAccumulated = 0f
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                dragAccumulated += dragAmount
                            }
                        )
                    }
                    .testTag("side_navigation_drawer")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                    ) {
                        // Premium Navy Gradient Profile Header Popup Card
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            shadowElevation = 6.dp,
                            border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(BrandNavyDeep, BrandNavy, PrimaryBlue.copy(alpha = 0.92f))
                                        )
                                    )
                                    .padding(14.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (!photoUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = photoUrl,
                                            contentDescription = "صورة المقيم",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(58.dp)
                                                .clip(CircleShape)
                                                .border(2.5.dp, PureWhite.copy(alpha = 0.85f), CircleShape)
                                                .background(PureWhite.copy(alpha = 0.2f))
                                        )
                                    } else {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(58.dp)
                                                .clip(CircleShape)
                                                .border(2.dp, PureWhite.copy(alpha = 0.7f), CircleShape)
                                                .background(PureWhite.copy(alpha = 0.16f))
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Person,
                                                contentDescription = "صورة المقيم",
                                                tint = PureWhite,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = profile?.displayName?.ifBlank { "مقيم الفيومي" } ?: "مقيم الفيومي",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            color = PureWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = profile?.city?.takeIf { it.isNotBlank() }?.let { "نطاق الخدمة: $it" }
                                                ?: "دريم لاند • الفيومي ترانسبورت",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SoftBlue,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (profile?.phoneVerified == true) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = PureWhite.copy(alpha = 0.18f)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Verified,
                                                            contentDescription = null,
                                                            tint = PureWhite,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = "حساب موثق",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = PureWhite
                                                        )
                                                    }
                                                }
                                            }
                                            profile?.rating?.let { realRating ->
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = PureWhite.copy(alpha = 0.16f)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Star,
                                                            contentDescription = "التقييم",
                                                            tint = WarningAmber,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(3.dp))
                                                        Text(
                                                            text = String.format(java.util.Locale.US, "%.1f", realRating),
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = PureWhite
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    IconButton(
                                        onClick = onDismiss,
                                        modifier = Modifier.testTag("drawer_close_button")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(PureWhite.copy(alpha = 0.18f))
                                                .border(1.dp, PureWhite.copy(alpha = 0.25f), CircleShape)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = "إغلاق القائمة",
                                                tint = PureWhite,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Main Trip & Location Group
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = colors.subtleSurface,
                            border = BorderStroke(1.dp, colors.borderLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                                DrawerNavItem(
                                    icon = Icons.Outlined.LocationCity,
                                    label = "المنطقة النشطة",
                                    supportingBadge = profile?.city?.takeIf { it.isNotBlank() },
                                    selected = activeRoute == DrawerRoute.CITY || activeRoute == DrawerRoute.MAP,
                                    testTag = "drawer_item_city",
                                    onClick = { onNavigate(DrawerRoute.CITY) }
                                )
                                DrawerNavItem(
                                    icon = Icons.Outlined.History,
                                    label = "سجل الطلبات",
                                    selected = activeRoute == DrawerRoute.RIDE_HISTORY,
                                    testTag = "drawer_item_history",
                                    onClick = { onNavigate(DrawerRoute.RIDE_HISTORY) }
                                )
                                DrawerNavItem(
                                    icon = Icons.Outlined.BookmarkBorder,
                                    label = "عناويني",
                                    selected = activeRoute == DrawerRoute.SAVED_ADDRESSES,
                                    testTag = "drawer_item_addresses",
                                    onClick = { onNavigate(DrawerRoute.SAVED_ADDRESSES) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Safety, Account & Admin Group
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = colors.subtleSurface,
                            border = BorderStroke(1.dp, colors.borderLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                                DrawerNavItem(
                                    icon = Icons.Outlined.Notifications,
                                    label = "الإشعارات",
                                    supportingBadge = unreadNotificationsCount.takeIf { it > 0 }?.toString(),
                                    highlightBadge = unreadNotificationsCount > 0,
                                    selected = activeRoute == DrawerRoute.NOTIFICATIONS,
                                    testTag = "drawer_item_notifications",
                                    onClick = { onNavigate(DrawerRoute.NOTIFICATIONS) }
                                )
                                DrawerNavItem(
                                    icon = Icons.Outlined.Shield,
                                    label = "مركز السلامة",
                                    selected = activeRoute == DrawerRoute.SAFETY,
                                    testTag = "drawer_item_safety",
                                    onClick = { onNavigate(DrawerRoute.SAFETY) }
                                )
                                DrawerNavItem(
                                    icon = Icons.Outlined.Settings,
                                    label = "الإعدادات",
                                    selected = activeRoute == DrawerRoute.SETTINGS,
                                    testTag = "drawer_item_settings",
                                    onClick = { onNavigate(DrawerRoute.SETTINGS) }
                                )
                                DrawerNavItem(
                                    icon = Icons.Outlined.AdminPanelSettings,
                                    label = "لوحة الإدارة",
                                    selected = activeRoute == DrawerRoute.ADMIN_DASHBOARD,
                                    testTag = "drawer_item_admin",
                                    onClick = { onNavigate(DrawerRoute.ADMIN_DASHBOARD) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "مظهر الخريطة والتطبيق",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = colors.subtleSurface,
                            border = BorderStroke(1.dp, colors.borderLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp)
                            ) {
                                AppThemeMode.entries.forEach { mode ->
                                    val selected = themeMode == mode
                                    val modeIcon = when (mode) {
                                        AppThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
                                        AppThemeMode.LIGHT -> Icons.Outlined.LightMode
                                        AppThemeMode.DARK -> Icons.Outlined.DarkMode
                                    }
                                    Surface(
                                        onClick = { onSelectThemeMode(mode) },
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (selected) PrimaryBlue else Color.Transparent,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("drawer_theme_${mode.wireValue}")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = modeIcon,
                                                contentDescription = null,
                                                tint = if (selected) PureWhite else colors.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = mode.arabicLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (selected) PureWhite else colors.textPrimary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    // Bottom Driver Mode & Sign Out Curved Actions
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = colors.divider)
                        Spacer(modifier = Modifier.height(10.dp))
                        val driverActive = profile?.driverModeActive == true
                        ShuttlePrimaryButton(
                            text = if (driverActive) "العودة لوضع الراكب" else "انتقل إلى وضع السائق",
                            onClick = onToggleDriverMode,
                            leadingIcon = Icons.Outlined.DirectionsCar,
                            testTag = "drawer_driver_mode_button"
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(20.dp),
                            color = colors.errorSoft,
                            border = BorderStroke(1.dp, colors.errorAccent.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("drawer_sign_out_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Logout,
                                    contentDescription = null,
                                    tint = colors.errorAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "تسجيل الخروج",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.errorAccent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    testTag: String,
    supportingBadge: String? = null,
    highlightBadge: Boolean = false,
    onClick: () -> Unit
) {
    val colors = ShuttleTheme.colors
    // Curved blue highlight pill when selected
    val containerColor by animateColorAsState(
        targetValue = if (selected) colors.blueTint else Color.Transparent,
        label = "drawer_item_bg"
    )
    val iconContainerColor by animateColorAsState(
        targetValue = if (selected) PrimaryBlue else colors.cardSurface,
        label = "drawer_item_icon_bg"
    )
    val iconTint = if (selected) PureWhite else colors.accentBlue
    val textColor = if (selected) colors.headingInk else colors.textPrimary

    Surface(
        onClick = onClick,
        color = containerColor,
        shape = RoundedCornerShape(24.dp),
        border = if (selected) BorderStroke(1.5.dp, PrimaryBlue.copy(alpha = 0.55f)) else null,
        shadowElevation = if (selected && !colors.isDark) 3.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (selected) {
                        Modifier.background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    PrimaryBlue.copy(alpha = if (colors.isDark) 0.24f else 0.14f),
                                    colors.blueTintSoft
                                )
                            )
                        )
                    } else Modifier
                )
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(iconContainerColor)
                    .border(
                        width = 1.dp,
                        color = if (selected) PrimaryBlue else colors.borderLight,
                        shape = RoundedCornerShape(14.dp)
                    )
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = textColor,
                modifier = Modifier.weight(1f)
            )
            if (!supportingBadge.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = when {
                        highlightBadge -> PrimaryBlue
                        selected -> PrimaryBlue
                        else -> colors.cardSurface
                    },
                    border = if (!highlightBadge && !selected) BorderStroke(1.dp, colors.borderLight) else null
                ) {
                    Text(
                        text = supportingBadge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (highlightBadge || selected) PureWhite else colors.accentBlue,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            }
            if (selected) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                    contentDescription = null,
                    tint = PrimaryBlue,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
