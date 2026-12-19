package com.example.ui.screens

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RideBooking
import com.example.data.model.RideStatus
import com.example.data.model.SafetyAudioRecording
import com.example.data.model.ShuttleDriver
import com.example.ui.components.ShuttleCard
import com.example.ui.components.ShuttleTopBar
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShuttleTheme
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class EnrichedAudioRecord(
    val recording: SafetyAudioRecording,
    val driverId: String,
    val driverName: String,
    val driverPhone: String,
    val carNumber: String,
    val plateNumber: String,
    val pickupName: String,
    val destinationName: String,
    val buildingDetails: String,
    val passengerName: String,
    val passengerPhone: String,
    val rideStatusLabel: String,
    val createdMs: Long?,
    val playableUrl: String?
)

data class DriverAudioGroup(
    val key: String,
    val isUnlinked: Boolean,
    val driverName: String,
    val driverPhone: String,
    val carNumber: String,
    val plateNumber: String,
    val isOnline: Boolean,
    val recordings: List<EnrichedAudioRecord>
) {
    val playableCount: Int get() = recordings.count { it.playableUrl != null }
    val totalDurationSeconds: Long get() = recordings.sumOf { it.recording.durationSeconds.coerceAtLeast(0L) }
    val latestRecord: EnrichedAudioRecord? get() = recordings.firstOrNull()
}

private val audioCairoTz: TimeZone = TimeZone.getTimeZone("Africa/Cairo")

private fun audioDayKey(timeMillis: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = audioCairoTz }.format(Date(timeMillis))

private fun audioDateLabel(timeMillis: Long): String =
    SimpleDateFormat("dd/MM/yyyy - HH:mm", Locale.forLanguageTag("ar-EG")).apply {
        timeZone = audioCairoTz
    }.format(Date(timeMillis))

private fun audioDurationLabel(seconds: Long): String {
    val s = seconds.coerceAtLeast(0L)
    return "%02d:%02d".format(s / 60L, s % 60L)
}

private fun buildDriverAudioGroups(
    recordings: List<SafetyAudioRecording>,
    completedRides: List<RideBooking>,
    fleetDrivers: List<ShuttleDriver>,
    nowMillis: Long
): List<DriverAudioGroup> {
    val ridesById = completedRides.associateBy { it.id }
    val driversById = fleetDrivers.associateBy { it.id }

    val enriched = recordings.map { rec ->
        val ride = ridesById[rec.rideId]
        val resolvedDriverId = rec.driverId.ifBlank { ride?.driverId.orEmpty() }
        val driver = driversById[resolvedDriverId]
        val driverName = rec.driverName.ifBlank {
            ride?.driverName.orEmpty().ifBlank { driver?.fullName.orEmpty() }
        }
        val driverPhone = rec.driverPhone.ifBlank { driver?.phoneNumber.orEmpty() }
        val carNumber = rec.carNumber.ifBlank {
            driver?.carNumber.orEmpty().ifBlank {
                ride?.vehicleModel?.let { Regex("\\d+").find(it)?.value }.orEmpty()
            }
        }
        val plateNumber = driver?.plateNumber.orEmpty().ifBlank { ride?.vehiclePlate.orEmpty() }
        val pickup = rec.pickupName.ifBlank { ride?.pickupName.orEmpty() }
        val dest = rec.destinationName.ifBlank { ride?.destinationName.orEmpty() }
        val building = rec.buildingDetails.ifBlank { ride?.buildingDetails.orEmpty() }
        val passengerName = rec.passengerName.ifBlank { "راكب الفيومي" }
        val passengerPhone = rec.passengerPhone
        val rawStatus = rec.rideStatus.ifBlank { ride?.status.orEmpty() }
        val rideStatusLabel = when (rawStatus) {
            RideStatus.COMPLETED.wireValue -> "رحلة مكتملة"
            RideStatus.CANCELLED.wireValue -> "ملغاة"
            RideStatus.IN_PROGRESS.wireValue -> "جارية"
            RideStatus.ARRIVED.wireValue -> "وصل السائق"
            RideStatus.ASSIGNED.wireValue -> "في الطريق للراكب"
            RideStatus.ACCEPTED.wireValue -> "تم قبول الطلب"
            RideStatus.SEARCHING.wireValue -> "بحث عن سائق"
            RideStatus.NO_DRIVERS_AVAILABLE.wireValue -> "لم تتوفر عربية"
            else -> if (rec.rideId.isNotBlank()) "مرتبطة برحلة" else "تسجيل يدوي"
        }
        val createdMs = rec.createdAt?.toDate()?.time
        val playableUrl = rec.storageUrl?.takeIf { rec.hasPlayableRemoteFile }

        EnrichedAudioRecord(
            recording = rec,
            driverId = resolvedDriverId,
            driverName = driverName,
            driverPhone = driverPhone,
            carNumber = carNumber,
            plateNumber = plateNumber,
            pickupName = pickup,
            destinationName = dest,
            buildingDetails = building,
            passengerName = passengerName,
            passengerPhone = passengerPhone,
            rideStatusLabel = rideStatusLabel,
            createdMs = createdMs,
            playableUrl = playableUrl
        )
    }

    val grouped = enriched.groupBy { item ->
        when {
            item.driverId.isNotBlank() -> "id:${item.driverId}"
            item.driverName.isNotBlank() -> "name:${item.driverName.trim().lowercase(Locale.ROOT)}"
            else -> "unlinked"
        }
    }

    return grouped.map { (key, items) ->
        val sorted = items.sortedByDescending { it.createdMs ?: 0L }
        val sample = sorted.first()
        val driverObj = driversById[sample.driverId]
        val isOnline = driverObj != null &&
            driverObj.status in setOf("available", "busy") &&
            driverObj.updatedAt > 0L &&
            nowMillis - driverObj.updatedAt in 0..60_000L
        val isUnlinked = key == "unlinked"
        DriverAudioGroup(
            key = key,
            isUnlinked = isUnlinked,
            driverName = if (isUnlinked) "تسجيلات غير مرتبطة بسائق" else sample.driverName.ifBlank { "سائق غير مسمى" },
            driverPhone = sample.driverPhone,
            carNumber = sample.carNumber,
            plateNumber = sample.plateNumber,
            isOnline = isOnline,
            recordings = sorted
        )
    }.sortedWith(
        compareBy<DriverAudioGroup> { it.isUnlinked }
            .thenByDescending { it.latestRecord?.createdMs ?: 0L }
    )
}

@Composable
fun AdminSafetyAudioDriversTab(
    recordings: List<SafetyAudioRecording>,
    completedRides: List<RideBooking>,
    fleetDrivers: List<ShuttleDriver>,
    nowMillis: Long,
    error: String?,
    searchQuery: String,
    statusFilter: String,
    dateFilter: String,
    isMutating: Boolean = false,
    onDeleteAllRecordings: () -> Unit = {},
    headerContent: @Composable () -> Unit,
    onSelectDriver: (DriverAudioGroup) -> Unit
) {
    val colors = ShuttleTheme.colors
    var showPurgeDialog by remember { mutableStateOf(false) }

    if (showPurgeDialog) {
        AlertDialog(
            containerColor = colors.cardSurface,
            onDismissRequest = { if (!isMutating) showPurgeDialog = false },
            title = { Text("تأكيد حذف وتصفير كل التسجيلات", color = colors.headingInk) },
            text = {
                Text(
                    text = "سيتم حذف جميع التسجيلات (${recordings.size} تسجيل) من قاعدة البيانات وكذلك مسح ملفاتها على Cloudinary لإخلاء المساحة بشكل نهائي. هل تريد المتابعة؟",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isMutating,
                    onClick = {
                        showPurgeDialog = false
                        onDeleteAllRecordings()
                    }
                ) {
                    Text("نعم، احذف وصفّر الكل", color = colors.errorAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isMutating,
                    onClick = { showPurgeDialog = false }
                ) {
                    Text("إلغاء", color = colors.textSecondary)
                }
            }
        )
    }

    val todayKey = remember { audioDayKey(System.currentTimeMillis()) }
    val sevenDaysAgoMillis = remember {
        Calendar.getInstance(audioCairoTz).apply { add(Calendar.DAY_OF_YEAR, -7) }.timeInMillis
    }

    val filteredRecordings = remember(recordings, statusFilter, dateFilter, todayKey, sevenDaysAgoMillis) {
        recordings.filter { rec ->
            val matchesStatus = when (statusFilter) {
                "uploaded" -> rec.hasPlayableRemoteFile
                "uploading" -> rec.status == "uploading"
                "failed" -> !rec.hasPlayableRemoteFile && rec.status != "uploading"
                else -> true
            }
            val createdMs = rec.createdAt?.toDate()?.time ?: 0L
            val matchesDate = when (dateFilter) {
                "today" -> createdMs > 0L && audioDayKey(createdMs) == todayKey
                "week" -> createdMs >= sevenDaysAgoMillis
                else -> true
            }
            matchesStatus && matchesDate
        }
    }

    val allGroups = remember(filteredRecordings, completedRides, fleetDrivers, nowMillis) {
        buildDriverAudioGroups(filteredRecordings, completedRides, fleetDrivers, nowMillis)
    }

    val query = searchQuery.trim()
    val visibleGroups = remember(allGroups, query) {
        if (query.isBlank()) allGroups
        else allGroups.filter { g ->
            g.driverName.contains(query, ignoreCase = true) ||
                g.driverPhone.contains(query, ignoreCase = true) ||
                g.carNumber.contains(query, ignoreCase = true) ||
                g.recordings.any { r ->
                    r.pickupName.contains(query, ignoreCase = true) ||
                        r.destinationName.contains(query, ignoreCase = true) ||
                        r.buildingDetails.contains(query, ignoreCase = true) ||
                        r.passengerName.contains(query, ignoreCase = true)
                }
        }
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
                Text(error, color = colors.errorAccent, style = MaterialTheme.typography.bodyMedium)
            }
        }

        // Elevated Summary Banner
        ShuttleCard(
            containerColor = colors.blueTintSoft,
            borderColor = colors.blueBorder,
            cornerRadius = 22.dp,
            padding = 16.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.blueBorder.copy(alpha = 0.7f)),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = colors.accentBlue,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "أرشيف تسجيلات الأمان",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.headingInk
                    )
                    Text(
                        text = "مرتبة حسب السائق — اضغط على أي كارت للاستماع لتفاصيل كل رحلة",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AudioMiniStatPill(
                    label = "السائقون",
                    value = "${visibleGroups.count { !it.isUnlinked }}",
                    modifier = Modifier.weight(1f)
                )
                AudioMiniStatPill(
                    label = "التسجيلات",
                    value = "${filteredRecordings.size}",
                    modifier = Modifier.weight(1f)
                )
                AudioMiniStatPill(
                    label = "جاهز للتشغيل",
                    value = "${filteredRecordings.count { it.hasPlayableRemoteFile }}",
                    modifier = Modifier.weight(1f)
                )
            }
            if (recordings.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showPurgeDialog = true },
                    enabled = !isMutating,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.errorAccent.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.errorSoft,
                        contentColor = colors.errorAccent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("admin_purge_all_recordings_button")
                ) {
                    if (isMutating) {
                        CircularProgressIndicator(
                            color = colors.errorAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.DeleteForever,
                            contentDescription = "حذف كل التسجيلات",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = "حذف وتصفير كل التسجيلات (${recordings.size})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        if (visibleGroups.isEmpty()) {
            ShuttleCard(
                containerColor = colors.cardSurface,
                borderColor = colors.borderLight,
                cornerRadius = 20.dp,
                padding = 24.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GraphicEq,
                        contentDescription = null,
                        tint = colors.textSecondary.copy(alpha = 0.6f),
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = if (error == null) "لا توجد تسجيلات أمان مطابقة للبحث أو التصفية الحالية."
                        else "تحقق من صلاحية حساب الإدارة ثم أعد فتح الصفحة.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }
        } else {
            visibleGroups.forEach { group ->
                val latest = group.latestRecord
                val initials = group.driverName.trim().split(Regex("\\s+"))
                    .take(2)
                    .mapNotNull { it.firstOrNull()?.toString() }
                    .joinToString("")
                    .ifBlank { "س" }

                ShuttleCard(
                    onClick = { onSelectDriver(group) },
                    containerColor = colors.cardSurface,
                    borderColor = if (group.playableCount > 0) colors.blueBorder else colors.borderLight,
                    cornerRadius = 22.dp,
                    padding = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audio_driver_card_${group.key}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (group.isUnlinked) colors.subtleSurface else colors.blueTintSoft,
                                    border = BorderStroke(
                                        1.5.dp,
                                        if (group.isOnline) colors.successAccent.copy(alpha = 0.6f)
                                        else colors.blueBorder.copy(alpha = 0.8f)
                                    ),
                                    modifier = Modifier.size(50.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (group.isUnlinked) {
                                            Icon(
                                                imageVector = Icons.Outlined.GraphicEq,
                                                contentDescription = null,
                                                tint = colors.textSecondary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        } else {
                                            Text(
                                                text = initials,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                color = colors.headingInk
                                            )
                                        }
                                    }
                                }
                                if (group.isOnline && !group.isUnlinked) {
                                    Box(
                                        modifier = Modifier
                                            .size(13.dp)
                                            .clip(CircleShape)
                                            .background(colors.cardSurface)
                                            .padding(2.dp)
                                            .clip(CircleShape)
                                            .background(colors.successAccent)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = group.driverName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = colors.headingInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitle = buildList {
                                    if (group.carNumber.isNotBlank()) add("شاتل ${group.carNumber}")
                                    if (group.plateNumber.isNotBlank()) add("لوحة ${group.plateNumber}")
                                    if (group.driverPhone.isNotBlank()) add(group.driverPhone)
                                }.joinToString(" • ")
                                if (subtitle.isNotBlank()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = colors.blueTintSoft,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                        contentDescription = "عرض تسجيلات السائق",
                                        tint = colors.accentBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        if (latest != null && (latest.pickupName.isNotBlank() || latest.destinationName.isNotBlank())) {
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
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colors.blueTintSoft)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Route,
                                            contentDescription = null,
                                            tint = colors.accentBlue,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "${latest.pickupName.ifBlank { "—" }} ← ${latest.destinationName.ifBlank { "—" }}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                            color = colors.headingInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val detailLine = buildList {
                                            if (latest.passengerName.isNotBlank()) add("الراكب: ${latest.passengerName}")
                                            if (latest.buildingDetails.isNotBlank()) add("مبنى: ${latest.buildingDetails}")
                                        }.joinToString(" • ")
                                        if (detailLine.isNotBlank()) {
                                            Text(
                                                text = detailLine,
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

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(shape = RoundedCornerShape(10.dp), color = colors.blueTint) {
                                Text(
                                    text = "${group.recordings.size} تسجيل",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.headingInk,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (group.playableCount > 0) colors.successSoft else colors.subtleSurface
                            ) {
                                Text(
                                    text = "${group.playableCount} جاهز",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (group.playableCount > 0) colors.successAccent else colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                            Surface(shape = RoundedCornerShape(10.dp), color = colors.subtleSurface) {
                                Text(
                                    text = audioDurationLabel(group.totalDurationSeconds),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            latest?.createdMs?.let { ts ->
                                Text(
                                    text = audioDateLabel(ts),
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
private fun AudioMiniStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = ShuttleTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.blueBorder.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = colors.accentBlue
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
fun DriverSafetyRecordingsDetailWindow(
    group: DriverAudioGroup,
    onBack: () -> Unit
) {
    val colors = ShuttleTheme.colors
    var playingId by remember { mutableStateOf<String?>(null) }
    var isPreparedPlaying by remember { mutableStateOf(false) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var currentPosMs by remember { mutableStateOf(0) }
    var totalDurationMs by remember { mutableStateOf(0) }
    var filterMode by remember { mutableStateOf("all") }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    fun releasePlayer() {
        runCatching {
            mediaPlayer?.let { mp ->
                runCatching { if (mp.isPlaying) mp.stop() }
                runCatching { mp.reset() }
                runCatching { mp.release() }
            }
        }
        mediaPlayer = null
        playingId = null
        isPreparedPlaying = false
        currentPosMs = 0
    }

    BackHandler {
        releasePlayer()
        onBack()
    }

    LaunchedEffect(playingId, isPreparedPlaying, mediaPlayer) {
        val player = mediaPlayer
        while (playingId != null && isPreparedPlaying && player != null) {
            runCatching {
                if (player.isPlaying) {
                    currentPosMs = player.currentPosition
                    totalDurationMs = player.duration.coerceAtLeast(1)
                }
            }
            delay(300L)
        }
    }

    DisposableEffect(Unit) {
        onDispose { releasePlayer() }
    }

    val visibleRecords = remember(group.recordings, filterMode) {
        when (filterMode) {
            "ready" -> group.recordings.filter { it.playableUrl != null }
            "pending" -> group.recordings.filter { it.playableUrl == null }
            else -> group.recordings
        }
    }

    Surface(
        color = colors.appBackground,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ShuttleTopBar(
                title = group.driverName,
                subtitle = buildString {
                    append("${group.recordings.size} تسجيل")
                    if (group.carNumber.isNotBlank()) append(" • عربية ${group.carNumber}")
                },
                onBackClick = {
                    releasePlayer()
                    onBack()
                }
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                // Driver summary card
                ShuttleCard(
                    containerColor = colors.blueTintSoft,
                    borderColor = colors.blueBorder,
                    cornerRadius = 20.dp,
                    padding = 16.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.cardSurface)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DirectionsCar,
                                    contentDescription = null,
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = group.driverName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.headingInk
                                )
                                val carLine = buildList {
                                    if (group.carNumber.isNotBlank()) add("عربية ${group.carNumber}")
                                    if (group.plateNumber.isNotBlank()) add("لوحة ${group.plateNumber}")
                                }.joinToString(" • ")
                                if (carLine.isNotBlank()) {
                                    Text(carLine, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                }
                            }
                        }

                        if (group.driverPhone.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.Phone, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "هاتف السائق: ${group.driverPhone}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = colors.headingInk
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            AudioMiniStatPill("التسجيلات", "${group.recordings.size}", Modifier.weight(1f))
                            AudioMiniStatPill("جاهز للتشغيل", "${group.playableCount}", Modifier.weight(1f))
                            AudioMiniStatPill("إجمالي المدة", audioDurationLabel(group.totalDurationSeconds), Modifier.weight(1f))
                        }
                    }
                }

                // Filter chips inside driver detail window (48.dp touch target compliant)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    listOf(
                        "all" to "الكل (${group.recordings.size})",
                        "ready" to "جاهز للتشغيل (${group.playableCount})",
                        "pending" to "غير متاح/قيد الرفع (${group.recordings.size - group.playableCount})"
                    ).forEach { (key, label) ->
                        val selected = filterMode == key
                        Surface(
                            onClick = { filterMode = key },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) colors.accentBlue else colors.cardSurface,
                            border = BorderStroke(1.dp, if (selected) colors.accentBlue else colors.borderLight),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) PureWhite else colors.textSecondary
                                )
                            }
                        }
                    }
                }

                if (playbackError != null) {
                    ShuttleCard(
                        containerColor = colors.errorSoft,
                        borderColor = colors.errorAccent.copy(alpha = 0.3f),
                        cornerRadius = 14.dp,
                        padding = 12.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(playbackError!!, color = colors.errorAccent, style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (visibleRecords.isEmpty()) {
                    ShuttleCard(
                        containerColor = colors.cardSurface,
                        borderColor = colors.borderLight,
                        cornerRadius = 18.dp,
                        padding = 22.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "لا توجد تسجيلات مطابقة لهذا التصنيف.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                } else {
                    visibleRecords.forEachIndexed { index, item ->
                        val rec = item.recording
                        val isPlaying = playingId == rec.id
                        val playableUrl = item.playableUrl
                        val (statusLabel, statusColor, statusBg) = when {
                            playableUrl != null -> Triple("جاهز للاستماع", colors.successAccent, colors.successSoft)
                            rec.status == "uploading" -> Triple("جارٍ الرفع...", colors.accentBlue, colors.blueTint)
                            rec.status == "upload_failed" -> Triple("فشل الرفع", colors.errorAccent, colors.errorSoft)
                            else -> Triple("غير متوفر", WarningAmber, colors.subtleSurface)
                        }

                        ShuttleCard(
                            containerColor = colors.cardSurface,
                            borderColor = if (isPlaying) colors.accentBlue else colors.blueBorder.copy(alpha = 0.65f),
                            cornerRadius = 22.dp,
                            padding = 16.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                // Header: Index + ride status + upload status
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Surface(shape = RoundedCornerShape(10.dp), color = colors.blueTintSoft) {
                                        Text(
                                            text = "تسجيل #${visibleRecords.size - index} • ${item.rideStatusLabel}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = colors.headingInk,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                    Surface(shape = RoundedCornerShape(10.dp), color = statusBg) {
                                        Text(
                                            text = statusLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = statusColor,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }

                                // Visual Route Strip (Pickup -> Destination + Building)
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = colors.subtleSurface,
                                    border = BorderStroke(1.dp, colors.borderLight),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Box(Modifier.size(8.dp).clip(CircleShape).background(colors.accentBlue))
                                                Box(Modifier.width(2.dp).height(14.dp).background(colors.blueBorder))
                                                Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(colors.headingInk))
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    text = item.pickupName.ifBlank { "نقطة غير محددة" },
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                    color = colors.headingInk,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = item.destinationName.ifBlank { "وجهة غير محددة" },
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = colors.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (item.buildingDetails.isNotBlank()) {
                                            HorizontalDivider(color = colors.borderLight.copy(alpha = 0.6f))
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Icon(Icons.Outlined.Home, contentDescription = null, tint = colors.warningAccent, modifier = Modifier.size(16.dp))
                                                Text(
                                                    text = "المبنى / العمارة: ${item.buildingDetails}",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = colors.headingInk
                                                )
                                            }
                                        }
                                    }
                                }

                                // Passenger + Car + Timestamp pills
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.Person, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = buildString {
                                                append(item.passengerName)
                                                if (item.passengerPhone.isNotBlank()) append(" • ${item.passengerPhone}")
                                            },
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    item.createdMs?.let { ts ->
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Outlined.AccessTime, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = audioDateLabel(ts),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.textSecondary
                                            )
                                        }
                                    }
                                }

                                if (!rec.uploadError.isNullOrBlank() && playableUrl == null) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = colors.errorSoft,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "السبب: ${rec.uploadError}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.errorAccent,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }

                                // Modern Audio Player Bar
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isPlaying) colors.blueTintSoft else colors.subtleSurface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isPlaying) colors.accentBlue.copy(alpha = 0.5f) else colors.borderLight
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Surface(
                                            onClick = {
                                                playbackError = null
                                                if (isPlaying) {
                                                    releasePlayer()
                                                } else if (playableUrl != null) {
                                                    val resolvedAudioUrl = playableUrl
                                                        .replace("/image/upload/", "/video/upload/")
                                                        .trim()
                                                    releasePlayer()
                                                    runCatching {
                                                        val nextPlayer = MediaPlayer().apply {
                                                            setAudioAttributes(
                                                                AudioAttributes.Builder()
                                                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                                                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                                                    .build()
                                                            )
                                                            setDataSource(resolvedAudioUrl)
                                                            setOnPreparedListener { mp ->
                                                                runCatching {
                                                                    totalDurationMs = mp.duration.coerceAtLeast(1)
                                                                    currentPosMs = 0
                                                                    mp.start()
                                                                    isPreparedPlaying = true
                                                                }.onFailure { err ->
                                                                    playbackError = "تعذر بدء تشغيل التسجيل: ${err.message ?: "خطأ غير متوقع"}"
                                                                    releasePlayer()
                                                                }
                                                            }
                                                            setOnCompletionListener { releasePlayer() }
                                                            setOnErrorListener { _, what, extra ->
                                                                playbackError = "تعذر تشغيل التسجيل الصوتي ($what/$extra)؛ تأكد من اتصال الإنترنت."
                                                                releasePlayer()
                                                                true
                                                            }
                                                            prepareAsync()
                                                        }
                                                        mediaPlayer = nextPlayer
                                                        playingId = rec.id
                                                        isPreparedPlaying = false
                                                    }.onFailure { err ->
                                                        releasePlayer()
                                                        playbackError = "تعذر فتح ملف الصوت للتشغيل: ${err.message ?: "خطأ غير متوقع"}"
                                                    }
                                                } else {
                                                    playbackError = "هذا التسجيل غير مرفوع بعد على Cloudinary."
                                                }
                                            },
                                            shape = CircleShape,
                                            color = when {
                                                isPlaying -> colors.errorSoft
                                                playableUrl != null -> colors.accentBlue
                                                else -> colors.cardSurface
                                            },
                                            modifier = Modifier.testTag("play_audio_${rec.id}")
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(48.dp)) {
                                                if (isPlaying && !isPreparedPlaying) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(20.dp),
                                                        color = colors.errorAccent,
                                                        strokeWidth = 2.dp
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = if (isPlaying) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                                                        contentDescription = if (isPlaying) "إيقاف" else "تشغيل",
                                                        tint = when {
                                                            isPlaying -> colors.errorAccent
                                                            playableUrl != null -> PureWhite
                                                            else -> colors.textSecondary.copy(alpha = 0.55f)
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            val progress = if (isPlaying && totalDurationMs > 0) {
                                                (currentPosMs.toFloat() / totalDurationMs.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            } else {
                                                0f
                                            }
                                            LinearProgressIndicator(
                                                progress = { progress },
                                                color = if (isPlaying) colors.accentBlue else colors.blueBorder,
                                                trackColor = colors.cardSurface,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(7.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Row(
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = if (isPlaying) audioDurationLabel((currentPosMs / 1000).toLong()) else if (playableUrl != null) "اضغط للاستماع" else "غير متاح للتشغيل",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                    color = if (isPlaying) colors.accentBlue else colors.textSecondary
                                                )
                                                Text(
                                                    text = audioDurationLabel(if (isPlaying && totalDurationMs > 0) (totalDurationMs / 1000).toLong() else rec.durationSeconds),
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

                Spacer(modifier = Modifier.navigationBarsPadding())
            }
        }
    }
}
