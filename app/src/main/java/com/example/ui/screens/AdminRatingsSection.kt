package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.StarRate
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RideRating
import com.example.data.model.ShuttleDriver
import com.example.ui.components.ShuttleCard
import com.example.ui.components.ShuttleTopBar
import com.example.ui.theme.ShuttleTheme
import com.example.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class DriverRatingsSummary(
    val driverId: String,
    val driverName: String,
    val carNumber: String,
    val avgStars: Double,
    val totalCount: Int,
    val fiveStarCount: Int,
    val praiseCount: Int,
    val lowRatingCount: Int,
    val ratings: List<RideRating>
) {
    val latestTimestampMs: Long?
        get() = ratings.firstOrNull()?.createdAt?.toDate()?.time
}

private val ratingsCairoTz: TimeZone = TimeZone.getTimeZone("Africa/Cairo")

private fun ratingsDateLabel(timeMillis: Long): String =
    SimpleDateFormat("dd/MM/yyyy - hh:mm a", Locale.forLanguageTag("ar-EG")).apply {
        timeZone = ratingsCairoTz
    }.format(Date(timeMillis))

private fun buildDriverRatingSummaries(
    ratings: List<RideRating>,
    fleetDrivers: List<ShuttleDriver>
): List<DriverRatingsSummary> {
    val driversById = fleetDrivers.associateBy { it.id }
    return ratings
        .filter { it.driverId.isNotBlank() }
        .groupBy { it.driverId }
        .map { (driverId, items) ->
            val sorted = items.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            val driver = driversById[driverId]
            val sample = sorted.first()
            val avg = if (sorted.isNotEmpty()) sorted.sumOf { it.stars }.toDouble() / sorted.size else 5.0
            DriverRatingsSummary(
                driverId = driverId,
                driverName = driver?.fullName?.ifBlank { null }
                    ?: sample.driverName.ifBlank { "سائق غير مسمى" },
                carNumber = driver?.carNumber?.ifBlank { null } ?: sample.carNumber,
                avgStars = avg,
                totalCount = sorted.size,
                fiveStarCount = sorted.count { it.stars == 5 },
                praiseCount = sorted.count { it.stars >= 4 },
                lowRatingCount = sorted.count { it.stars <= 2 },
                ratings = sorted
            )
        }
        .sortedWith(
            compareByDescending<DriverRatingsSummary> { it.lowRatingCount > 0 }
                .thenByDescending { it.latestTimestampMs ?: 0L }
        )
}

@Composable
fun AdminRatingsDriversTab(
    ratings: List<RideRating>,
    fleetDrivers: List<ShuttleDriver>,
    error: String?,
    searchQuery: String,
    ratingFilter: String,
    headerContent: @Composable () -> Unit,
    onSelectDriver: (DriverRatingsSummary) -> Unit,
    onRetry: () -> Unit = {}
) {
    val colors = ShuttleTheme.colors
    val filteredRatings = remember(ratings, ratingFilter) {
        ratings.filter { r ->
            when (ratingFilter) {
                "praise" -> r.stars >= 4
                "complaints" -> r.stars <= 2
                else -> true
            }
        }
    }

    val allSummaries = remember(filteredRatings, fleetDrivers) {
        buildDriverRatingSummaries(filteredRatings, fleetDrivers)
    }

    val query = searchQuery.trim()
    val visibleSummaries = remember(allSummaries, query) {
        if (query.isBlank()) allSummaries
        else allSummaries.filter { s ->
            s.driverName.contains(query, ignoreCase = true) ||
                s.carNumber.contains(query, ignoreCase = true) ||
                s.ratings.any { r ->
                    r.residentName.contains(query, ignoreCase = true) ||
                        r.comment.contains(query, ignoreCase = true) ||
                        r.lowRatingReason.contains(query, ignoreCase = true)
                }
        }
    }

    val avgAll = remember(ratings) {
        if (ratings.isEmpty()) 5.0 else ratings.sumOf { it.stars }.toDouble() / ratings.size
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        headerContent()

        if (error != null) {
            ShuttleCard(
                containerColor = colors.errorSoft,
                borderColor = colors.errorAccent.copy(alpha = 0.25f),
                cornerRadius = 16.dp,
                padding = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(error, color = colors.errorAccent, style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(
                        onClick = onRetry,
                        border = BorderStroke(1.dp, colors.errorAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("retry_ratings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            tint = colors.errorAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "إعادة المحاولة",
                            color = colors.errorAccent,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }

        ShuttleCard(
            containerColor = colors.blueTintSoft,
            borderColor = colors.blueBorder,
            cornerRadius = 18.dp,
            padding = 14.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.cardSurface)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.StarRate,
                        contentDescription = null,
                        tint = WarningAmber,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "تقييمات وشكاوى السواقين",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk
                    )
                    Text(
                        text = "اضغط على كارت الكابتن لعرض التقييمات الإيجابية وأسباب التقييمات المنخفضة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                RatingsMiniStatPill(
                    label = "متوسط الأسطول",
                    value = String.format(Locale.US, "%.1f ★", avgAll),
                    modifier = Modifier.weight(1f)
                )
                RatingsMiniStatPill(
                    label = "إشادة (4-5★)",
                    value = "${ratings.count { it.stars >= 4 }}",
                    modifier = Modifier.weight(1f)
                )
                RatingsMiniStatPill(
                    label = "شكاوى (1-2★)",
                    value = "${ratings.count { it.stars <= 2 }}",
                    isAlert = ratings.any { it.stars <= 2 },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (visibleSummaries.isEmpty()) {
            ShuttleCard(
                containerColor = colors.cardSurface,
                borderColor = colors.borderLight,
                cornerRadius = 18.dp,
                padding = 22.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (error == null) "لا توجد تقييمات مطابقة للبحث أو الفلتر الحالي."
                    else "تحقق من صلاحية حساب الإدارة ثم أعد المحاولة.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        } else {
            visibleSummaries.forEach { summary ->
                val initials = summary.driverName.trim().split(Regex("\\s+"))
                    .take(2)
                    .mapNotNull { it.firstOrNull()?.toString() }
                    .joinToString("")
                    .ifBlank { "ك" }

                ShuttleCard(
                    onClick = { onSelectDriver(summary) },
                    containerColor = colors.cardSurface,
                    borderColor = if (summary.lowRatingCount > 0) colors.errorAccent.copy(alpha = 0.4f) else colors.blueBorder,
                    cornerRadius = 20.dp,
                    padding = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rating_driver_card_${summary.driverId}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(colors.blueTint)
                            ) {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = colors.headingInk
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = summary.driverName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.headingInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        if (summary.carNumber.isNotBlank()) append("عربية ${summary.carNumber} • ")
                                        append("${summary.totalCount} تقييم")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.warningSoft,
                                border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = null,
                                        tint = WarningAmber,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = String.format(Locale.US, "%.1f", summary.avgStars),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                        color = colors.headingInk
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = "فتح تفاصيل تقييمات السائق",
                                tint = colors.accentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(shape = RoundedCornerShape(10.dp), color = colors.successSoft) {
                                Text(
                                    text = "${summary.praiseCount} إيجابي",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.successAccent,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                            if (summary.lowRatingCount > 0) {
                                Surface(shape = RoundedCornerShape(10.dp), color = colors.errorSoft) {
                                    Text(
                                        text = "${summary.lowRatingCount} شكوى (1-2★)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.errorAccent,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            summary.latestTimestampMs?.let { ts ->
                                Text(
                                    text = ratingsDateLabel(ts),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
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

@Composable
private fun RatingsMiniStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    isAlert: Boolean = false
) {
    val colors = ShuttleTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isAlert) colors.errorSoft else colors.cardSurface,
        border = BorderStroke(
            1.dp,
            if (isAlert) colors.errorAccent.copy(alpha = 0.35f) else colors.blueBorder.copy(alpha = 0.7f)
        ),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = if (isAlert) colors.errorAccent else colors.accentBlue
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
fun DriverRatingsDetailWindow(
    summary: DriverRatingsSummary,
    onBack: () -> Unit
) {
    val colors = ShuttleTheme.colors
    BackHandler { onBack() }

    val lowRatings = remember(summary.ratings) { summary.ratings.filter { it.stars <= 2 } }
    val positiveRatings = remember(summary.ratings) { summary.ratings.filter { it.stars >= 4 } }
    val neutralRatings = remember(summary.ratings) { summary.ratings.filter { it.stars == 3 } }

    Scaffold(
        containerColor = colors.appBackground,
        topBar = {
            ShuttleTopBar(
                title = summary.driverName,
                subtitle = if (summary.carNumber.isNotBlank()) {
                    "عربية ${summary.carNumber} • متوسط ${String.format(Locale.US, "%.1f ★", summary.avgStars)}"
                } else {
                    "متوسط التقييم ${String.format(Locale.US, "%.1f ★", summary.avgStars)}"
                },
                onBackClick = onBack
            )
        }
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            ShuttleCard(
                containerColor = colors.blueTintSoft,
                borderColor = colors.blueBorder,
                cornerRadius = 18.dp,
                padding = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RatingsMiniStatPill(
                        label = "متوسط النجوم",
                        value = String.format(Locale.US, "%.1f ★", summary.avgStars),
                        modifier = Modifier.weight(1f)
                    )
                    RatingsMiniStatPill(
                        label = "إشادة (4-5★)",
                        value = "${summary.praiseCount}",
                        modifier = Modifier.weight(1f)
                    )
                    RatingsMiniStatPill(
                        label = "شكاوى (1-2★)",
                        value = "${summary.lowRatingCount}",
                        isAlert = summary.lowRatingCount > 0,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (lowRatings.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.ReportProblem, contentDescription = null, tint = colors.errorAccent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "شكاوى وتقييمات منخفضة (1–2 نجوم)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.errorAccent
                    )
                }
                lowRatings.forEach { item ->
                    RatingDetailItemCard(rating = item, highlightLowReason = true)
                }
                HorizontalDivider(color = colors.borderLight, modifier = Modifier.padding(vertical = 4.dp))
            }

            if (positiveRatings.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.ThumbUp, contentDescription = null, tint = colors.successAccent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "تقييمات إيجابية وشكر (4–5 نجوم)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.successAccent
                    )
                }
                positiveRatings.forEach { item ->
                    RatingDetailItemCard(rating = item, highlightLowReason = false)
                }
            }

            if (neutralRatings.isNotEmpty()) {
                Text(
                    text = "تقييمات متوسطة (3 نجوم)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.headingInk
                )
                neutralRatings.forEach { item ->
                    RatingDetailItemCard(rating = item, highlightLowReason = false)
                }
            }

            Spacer(modifier = Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun RatingDetailItemCard(
    rating: RideRating,
    highlightLowReason: Boolean
) {
    val colors = ShuttleTheme.colors
    val createdMs = rating.createdAt?.toDate()?.time
    ShuttleCard(
        containerColor = colors.cardSurface,
        borderColor = if (highlightLowReason) colors.errorAccent.copy(alpha = 0.35f) else colors.borderLight,
        cornerRadius = 18.dp,
        padding = 14.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.Person, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(16.dp))
                    Text(
                        text = rating.residentName.ifBlank { "ساكن دريم لاند" },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(5) { idx ->
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = if (idx < rating.stars) WarningAmber else colors.borderLight,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (rating.pickupName.isNotBlank() || rating.destinationName.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.Route, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(15.dp))
                    Text(
                        text = "${rating.pickupName} ← ${rating.destinationName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (rating.lowRatingReason.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.errorSoft,
                    border = BorderStroke(1.dp, colors.errorAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = "سبب التقييم المنخفض:",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.errorAccent
                        )
                        Text(
                            text = rating.lowRatingReason,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.headingInk
                        )
                    }
                }
            }

            if (rating.comment.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.subtleSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = rating.comment,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            if (createdMs != null) {
                Text(
                    text = ratingsDateLabel(createdMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}
