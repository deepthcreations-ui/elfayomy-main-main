package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BrandingWatermark
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.location.GeoBoundaryConfig
import com.example.data.location.GeographicService
import com.example.data.model.CompanyBrandingConfig
import com.example.data.model.DispatchSettings
import com.example.data.model.FinancialConfig
import com.example.data.model.GpsAlertEvent
import com.example.data.model.GpsDeviceRecord
import com.example.data.model.PricingRuleVersion
import com.example.data.model.PromotionRule
import com.example.data.model.RideBooking
import com.example.ui.components.ShuttleCard
import com.example.ui.components.ShuttlePrimaryButton
import com.example.ui.components.ShuttleSecondaryButton
import com.example.ui.theme.ShuttleTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun OpsSectionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color = ShuttleTheme.colors.accentBlue
) {
    val colors = ShuttleTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.13f))
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.headingInk
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun FinanceKpiCard(
    label: String,
    revenue: Double,
    commission: Double,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = ShuttleTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        shadowElevation = 1.dp,
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textSecondary,
                maxLines = 1
            )
            Text(
                text = "${"%.0f".format(revenue)} ج.م",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "عمولة ${"%.0f".format(commission)} ج",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun GeoBoundaryOpsSection(
    config: GeoBoundaryConfig,
    onSave: (GeoBoundaryConfig) -> Unit
) {
    val colors = ShuttleTheme.colors
    val clipboard = LocalClipboardManager.current
    var zoneName by remember(config.updatedAtMillis) { mutableStateOf(config.zoneName) }
    var maxSpeed by remember(config.updatedAtMillis) { mutableStateOf(config.maxSpeedKmh.toInt().toString()) }
    var showOnMap by remember(config.updatedAtMillis) { mutableStateOf(config.showOnMap) }
    var outOfZonePolicy by remember(config.updatedAtMillis) { mutableStateOf(config.outOfZonePolicy) }
    var polygonText by remember(config.updatedAtMillis) { mutableStateOf(GeographicService.exportToGeoJson(config)) }
    var markVerified by remember(config.updatedAtMillis) { mutableStateOf(config.isVerifiedSurveyPolygon) }
    var parseError by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ShuttleCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, padding = 16.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OpsSectionHeader(
                    icon = Icons.Outlined.Map,
                    title = "النطاق الجغرافي لدريم لاند",
                    subtitle = "فحص فعلي بخوارزمية Ray-Casting Polygon"
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (config.isVerifiedSurveyPolygon) colors.successSoft else colors.warningSoft,
                    border = BorderStroke(
                        1.dp,
                        if (config.isVerifiedSurveyPolygon) colors.successAccent.copy(alpha = 0.35f)
                        else colors.warningAccent.copy(alpha = 0.35f)
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            imageVector = if (config.isVerifiedSurveyPolygon) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = if (config.isVerifiedSurveyPolygon) colors.successAccent else colors.warningAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (config.isVerifiedSurveyPolygon) {
                                "مضلع جغرافي معتمد (${config.points.size} نقطة)."
                            } else {
                                "نطاق تشغيلي ابتدائي (${config.points.size} نقطة). استورد GeoJSON المساحي لاعتماد الحدود الرسمية."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary
                        )
                    }
                }

                OutlinedTextField(
                    value = zoneName,
                    onValueChange = { zoneName = it },
                    label = { Text("اسم النطاق") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = maxSpeed,
                    onValueChange = { maxSpeed = it.filter(Char::isDigit) },
                    label = { Text("الحد الأقصى للسرعة (كم/س)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.subtleSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("إظهار الحدود على الخريطة", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                            Switch(
                                checked = showOnMap,
                                onCheckedChange = { showOnMap = it },
                                modifier = Modifier.testTag("ops_show_boundary_switch")
                            )
                        }
                        HorizontalDivider(color = colors.borderLight.copy(alpha = 0.6f))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("اعتماد المضلع كحد مساحي رسمي", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                            Switch(checked = markVerified, onCheckedChange = { markVerified = it })
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = outOfZonePolicy == "warn_and_block",
                        onClick = { outOfZonePolicy = "warn_and_block" },
                        label = { Text("تحذير ومنع الخروج") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.blueTint)
                    )
                    FilterChip(
                        selected = outOfZonePolicy == "warn_only",
                        onClick = { outOfZonePolicy = "warn_only" },
                        label = { Text("تحذير فقط") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.blueTint)
                    )
                }

                OutlinedTextField(
                    value = polygonText,
                    onValueChange = {
                        polygonText = it
                        parseError = null
                    },
                    label = { Text("GeoJSON (Polygon / Feature) أو سطور lat, lng") },
                    minLines = 5,
                    maxLines = 9,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("ops_geojson_input")
                )

                parseError?.let {
                    Text(it, color = colors.errorAccent, style = MaterialTheme.typography.bodySmall)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ShuttleSecondaryButton(
                        text = "نسخ GeoJSON",
                        onClick = { clipboard.setText(AnnotatedString(polygonText)) },
                        modifier = Modifier.weight(1f)
                    )
                    ShuttlePrimaryButton(
                        text = "حفظ وتطبيق",
                        onClick = {
                            val parsed = GeographicService.parsePolygonInput(polygonText)
                            parsed.onSuccess { pts ->
                                parseError = null
                                onSave(
                                    config.copy(
                                        zoneName = zoneName,
                                        points = pts,
                                        maxSpeedKmh = (maxSpeed.toDoubleOrNull() ?: 60.0).coerceIn(10.0, 160.0),
                                        showOnMap = showOnMap,
                                        outOfZonePolicy = outOfZonePolicy,
                                        isVerifiedSurveyPolygon = markVerified
                                    )
                                )
                            }.onFailure { err ->
                                parseError = err.localizedMessage ?: "صيغة GeoJSON غير صالحة."
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("ops_save_boundary_button")
                    )
                }
            }
        }
    }
}

@Composable
internal fun DispatchAndGpsOpsSection(
    dispatchSettings: DispatchSettings,
    devices: List<GpsDeviceRecord>,
    alerts: List<GpsAlertEvent>,
    onSaveDispatch: (DispatchSettings) -> Unit,
    onRegisterDevice: (GpsDeviceRecord) -> Unit,
    onResolveAlert: (String) -> Unit
) {
    val colors = ShuttleTheme.colors
    var mode by remember(dispatchSettings.updatedAtMillis) { mutableStateOf(dispatchSettings.mode) }
    var radius by remember(dispatchSettings.updatedAtMillis) { mutableStateOf(dispatchSettings.maxSearchRadiusKm.toString()) }
    var timeout by remember(dispatchSettings.updatedAtMillis) { mutableStateOf(dispatchSettings.driverResponseTimeoutSec.toString()) }

    var devId by remember { mutableStateOf("") }
    var vehicleCode by remember { mutableStateOf("") }
    var simNumber by remember { mutableStateOf("") }
    var providerName by remember { mutableStateOf("generic_webhook") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ShuttleCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, padding = 16.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OpsSectionHeader(
                    icon = Icons.Outlined.GpsFixed,
                    title = "إعدادات التوزيع (Dispatch)",
                    subtitle = "التحكم في توجيه الطلبات للسائقين"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == "auto",
                        onClick = { mode = "auto" },
                        label = { Text("توزيع تلقائي") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.blueTint)
                    )
                    FilterChip(
                        selected = mode == "manual",
                        onClick = { mode = "manual" },
                        label = { Text("توزيع يدوي") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.blueTint)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = radius,
                        onValueChange = { radius = it },
                        label = { Text("نطاق البحث (كم)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = timeout,
                        onValueChange = { timeout = it.filter(Char::isDigit) },
                        label = { Text("مهلة الرد (ث)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                ShuttlePrimaryButton(
                    text = "حفظ إعدادات التوزيع",
                    onClick = {
                        onSaveDispatch(
                            dispatchSettings.copy(
                                mode = mode,
                                maxSearchRadiusKm = radius.toDoubleOrNull() ?: 8.0,
                                driverResponseTimeoutSec = timeout.toIntOrNull() ?: 45
                            )
                        )
                    },
                    modifier = Modifier.testTag("ops_save_dispatch_button")
                )
            }
        }

        ShuttleCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, padding = 16.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OpsSectionHeader(
                    icon = Icons.Outlined.GpsFixed,
                    title = "سجل أجهزة التتبع (Hardware GPS)",
                    subtitle = "ربط بيانات جهاز التتبع المستقل بالسيارة",
                    accent = colors.warningAccent
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.warningSoft,
                    border = BorderStroke(1.dp, colors.warningAccent.copy(alpha = 0.3f))
                ) {
                    Text(
                        text = "تنبيه صريح: الضغط على «تسجيل جهاز تتبع» يحفظ بيانات الشريحة وكود العربية في قاعدة البيانات (Firestore) فقط بحالة awaiting_hardware. لاستقبال موقع حي فعلياً عند إغلاق هاتف السائق، يجب تركيب جهاز GPS خارجي مستقل وربطه بـ Webhook خادمي يحدّث الإحداثيات.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                OutlinedTextField(value = devId, onValueChange = { devId = it }, label = { Text("معرّف الجهاز / IMEI") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = vehicleCode, onValueChange = { vehicleCode = it }, label = { Text("رقم / كود السيارة") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = simNumber, onValueChange = { simNumber = it }, label = { Text("رقم الشريحة SIM") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = providerName, onValueChange = { providerName = it }, label = { Text("المزود") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                }
                ShuttleSecondaryButton(
                    text = "تسجيل جهاز تتبع في السجل",
                    onClick = {
                        onRegisterDevice(
                            GpsDeviceRecord(
                                deviceId = devId,
                                vehicleCode = vehicleCode,
                                simNumber = simNumber,
                                providerName = providerName
                            )
                        )
                        devId = ""
                        vehicleCode = ""
                        simNumber = ""
                    }
                )
                if (devices.isNotEmpty()) {
                    HorizontalDivider(color = colors.borderLight)
                    Text("الأجهزة المسجلة (${devices.size})", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                    devices.forEach { d ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.subtleSurface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("سيارة ${d.vehicleCode} • ${d.deviceId}", style = MaterialTheme.typography.labelLarge, color = colors.headingInk)
                                    if (d.simNumber.isNotBlank()) {
                                        Text("SIM: ${d.simNumber} • ${d.providerName}", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                    }
                                }
                                Surface(shape = RoundedCornerShape(8.dp), color = colors.warningSoft) {
                                    Text(
                                        text = if (d.connectivityStatus == "online") "متصل" else "بانتظار جهاز",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (d.connectivityStatus == "online") colors.successAccent else colors.warningAccent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        ShuttleCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, padding = 16.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("سجل التنبيهات (${alerts.count { !it.resolved }} نشط)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                if (alerts.isEmpty()) {
                    Text("لا توجد تنبيهات GPS حالياً.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                } else {
                    alerts.take(15).forEach { alert ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${alert.vehicleCode} • ${alert.alertType}", style = MaterialTheme.typography.labelLarge, color = colors.headingInk)
                                Text(alert.message, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                            if (!alert.resolved) {
                                TextButton(onClick = { onResolveAlert(alert.id) }) { Text("إغلاق") }
                            } else {
                                Text("مغلق", style = MaterialTheme.typography.labelSmall, color = colors.successAccent)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun FinanceOpsSection(
    config: FinancialConfig,
    versions: List<PricingRuleVersion>,
    completedRides: List<RideBooking>,
    onSave: (FinancialConfig, String) -> Unit
) {
    val colors = ShuttleTheme.colors
    var commission by remember(config.updatedAtMillis) { mutableStateOf(config.commissionPercent.toString()) }
    var baseFare by remember(config.updatedAtMillis) { mutableStateOf(config.baseFareEgp.toString()) }
    var perKm by remember(config.updatedAtMillis) { mutableStateOf(config.perKmRateEgp.toString()) }
    var perMin by remember(config.updatedAtMillis) { mutableStateOf(config.perMinuteRateEgp.toString()) }
    var minFare by remember(config.updatedAtMillis) { mutableStateOf(config.minimumFareEgp.toString()) }
    var serviceFee by remember(config.updatedAtMillis) { mutableStateOf(config.fixedServiceFeeEgp.toString()) }
    var note by remember { mutableStateOf("") }

    val now = System.currentTimeMillis()
    val dayAgo = now - 86_400_000L
    val weekAgo = now - 7L * 86_400_000L
    val monthAgo = now - 30L * 86_400_000L

    val dayRevenue = completedRides.filter { (it.updatedAt?.toDate()?.time ?: 0L) >= dayAgo }.sumOf { it.fareEgp }
    val weekRevenue = completedRides.filter { (it.updatedAt?.toDate()?.time ?: 0L) >= weekAgo }.sumOf { it.fareEgp }
    val monthRevenue = completedRides.filter { (it.updatedAt?.toDate()?.time ?: 0L) >= monthAgo }.sumOf { it.fareEgp }
    val commRate = config.commissionPercent / 100.0

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OpsSectionHeader(
            icon = Icons.Outlined.AccountBalanceWallet,
            title = "الملخص المالي الفعلي",
            subtitle = "محسوب تلقائياً من ${completedRides.size} رحلة مكتملة",
            accent = colors.successAccent
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FinanceKpiCard("اليوم", dayRevenue, dayRevenue * commRate, colors.successAccent, Modifier.weight(1f))
            FinanceKpiCard("آخر 7 أيام", weekRevenue, weekRevenue * commRate, colors.accentBlue, Modifier.weight(1f))
            FinanceKpiCard("آخر 30 يوم", monthRevenue, monthRevenue * commRate, colors.headingInk, Modifier.weight(1f))
        }

        ShuttleCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, padding = 16.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("قواعد التسعير والعمولة", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                    Surface(shape = RoundedCornerShape(10.dp), color = colors.blueTint) {
                        Text(
                            text = "v${config.pricingVersion}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.accentBlue,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = commission, onValueChange = { commission = it }, label = { Text("العمولة %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = baseFare, onValueChange = { baseFare = it }, label = { Text("الفتح (ج.م)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = perKm, onValueChange = { perKm = it }, label = { Text("سعر الكم") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = perMin, onValueChange = { perMin = it }, label = { Text("سعر الدقيقة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = minFare, onValueChange = { minFare = it }, label = { Text("الحد الأدنى") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = serviceFee, onValueChange = { serviceFee = it }, label = { Text("رسوم ثابتة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("سبب التحديث (يُحفظ في سجل الإصدارات)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                ShuttlePrimaryButton(
                    text = "حفظ كإصدار تسعير جديد",
                    onClick = {
                        onSave(
                            config.copy(
                                commissionPercent = commission.toDoubleOrNull() ?: config.commissionPercent,
                                baseFareEgp = baseFare.toDoubleOrNull() ?: config.baseFareEgp,
                                perKmRateEgp = perKm.toDoubleOrNull() ?: config.perKmRateEgp,
                                perMinuteRateEgp = perMin.toDoubleOrNull() ?: config.perMinuteRateEgp,
                                minimumFareEgp = minFare.toDoubleOrNull() ?: config.minimumFareEgp,
                                fixedServiceFeeEgp = serviceFee.toDoubleOrNull() ?: config.fixedServiceFeeEgp
                            ),
                            note
                        )
                        note = ""
                    },
                    modifier = Modifier.testTag("ops_save_finance_button")
                )
            }
        }

        if (versions.isNotEmpty()) {
            val fmt = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("ar-EG")) }
            ShuttleCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, padding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("سجل إصدارات التسعير", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                    versions.take(10).forEach { v ->
                        Surface(shape = RoundedCornerShape(12.dp), color = colors.subtleSurface, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("v${v.versionNumber} • عمولة ${v.commissionPercent}% • أدنى ${v.minimumFareEgp} ج.م", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                                Text("${fmt.format(Date(v.createdAtMillis))} — ${v.note}", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PromotionsOpsSection(
    promotions: List<PromotionRule>,
    onSave: (PromotionRule) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit
) {
    val colors = ShuttleTheme.colors
    var code by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var valueText by remember { mutableStateOf("") }
    var maxUses by remember { mutableStateOf("100") }
    var targetType by remember { mutableStateOf("customer") }
    var discountType by remember { mutableStateOf("fixed_egp") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ShuttleCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, padding = 16.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OpsSectionHeader(
                    icon = Icons.Outlined.LocalOffer,
                    title = "إنشاء عرض أو مكافأة ولاء",
                    subtitle = "أكواد خصم للعملاء أو حوافز للسائقين"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = targetType == "customer", onClick = { targetType = "customer" }, label = { Text("عميل") })
                    FilterChip(selected = targetType == "driver", onClick = { targetType = "driver" }, label = { Text("سائق") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = discountType == "fixed_egp", onClick = { discountType = "fixed_egp" }, label = { Text("ج.م") })
                    FilterChip(selected = discountType == "percent", onClick = { discountType = "percent" }, label = { Text("%") })
                    FilterChip(selected = discountType == "bonus_egp", onClick = { discountType = "bonus_egp" }, label = { Text("مكافأة") })
                }
                OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("كود العرض (مثل DREAM10)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان العرض") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = valueText, onValueChange = { valueText = it }, label = { Text("القيمة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = maxUses, onValueChange = { maxUses = it.filter(Char::isDigit) }, label = { Text("أقصى استخدام") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                }
                ShuttlePrimaryButton(
                    text = "إضافة العرض",
                    onClick = {
                        onSave(
                            PromotionRule(
                                code = code,
                                title = title,
                                targetType = targetType,
                                discountType = discountType,
                                value = valueText.toDoubleOrNull() ?: 0.0,
                                maxUses = maxUses.toIntOrNull() ?: 100
                            )
                        )
                        code = ""
                        title = ""
                        valueText = ""
                    }
                )
            }
        }

        promotions.forEach { promo ->
            ShuttleCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, padding = 14.dp) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${promo.code} — ${promo.title}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                        Text(
                            "${if (promo.targetType == "driver") "سائق" else "عميل"} • ${promo.value} (${promo.discountType}) • ${promo.usedCount}/${promo.maxUses}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    Switch(checked = promo.active, onCheckedChange = { onToggle(promo.id, it) })
                    Spacer(modifier = Modifier.width(4.dp))
                    TextButton(onClick = { onDelete(promo.id) }) {
                        Text("حذف", color = colors.errorAccent)
                    }
                }
            }
        }
    }
}

@Composable
internal fun BrandingOpsSection(
    config: CompanyBrandingConfig,
    onSave: (CompanyBrandingConfig) -> Unit
) {
    val colors = ShuttleTheme.colors
    var companyName by remember(config.updatedAtMillis) { mutableStateOf(config.companyName) }
    var supportPhone by remember(config.updatedAtMillis) { mutableStateOf(config.supportPhone) }
    var whatsapp by remember(config.updatedAtMillis) { mutableStateOf(config.whatsappSupportNumber) }
    var emergency by remember(config.updatedAtMillis) { mutableStateOf(config.emergencyPhone) }
    var website by remember(config.updatedAtMillis) { mutableStateOf(config.websiteUrl) }
    var facebook by remember(config.updatedAtMillis) { mutableStateOf(config.facebookUrl) }
    var instagram by remember(config.updatedAtMillis) { mutableStateOf(config.instagramUrl) }
    var qrUrl by remember(config.updatedAtMillis) { mutableStateOf(config.qrBookingUrl) }

    ShuttleCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, padding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OpsSectionHeader(
                icon = Icons.Outlined.BrandingWatermark,
                title = "هوية الشركة وقنوات الدعم وQR",
                subtitle = "الأرقام والروابط الرسمية المعروضة للعملاء"
            )
            Surface(shape = RoundedCornerShape(12.dp), color = colors.blueTintSoft) {
                Text(
                    "اترك الحقول فارغة حتى تُدخل الأرقام الرسمية المعتمدة؛ لا يتم افتراض أو اختلاق أي رقم هاتف أو واتساب.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(10.dp)
                )
            }
            OutlinedTextField(value = companyName, onValueChange = { companyName = it }, label = { Text("اسم الشركة") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = whatsapp, onValueChange = { whatsapp = it }, label = { Text("رقم دعم واتساب (مثال: 2010...)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = supportPhone, onValueChange = { supportPhone = it }, label = { Text("هاتف الدعم") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = emergency, onValueChange = { emergency = it }, label = { Text("هاتف الطوارئ") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = website, onValueChange = { website = it }, label = { Text("الموقع الإلكتروني") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = facebook, onValueChange = { facebook = it }, label = { Text("رابط فيسبوك") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = instagram, onValueChange = { instagram = it }, label = { Text("رابط إنستجرام") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = qrUrl, onValueChange = { qrUrl = it }, label = { Text("رابط الحجز المباشر (QR URL)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(4.dp))
            ShuttlePrimaryButton(
                text = "حفظ بيانات الهوية والتواصل",
                onClick = {
                    onSave(
                        config.copy(
                            companyName = companyName,
                            whatsappSupportNumber = whatsapp,
                            supportPhone = supportPhone,
                            emergencyPhone = emergency,
                            websiteUrl = website,
                            facebookUrl = facebook,
                            instagramUrl = instagram,
                            qrBookingUrl = qrUrl
                        )
                    )
                },
                modifier = Modifier.testTag("ops_save_branding_button")
            )
        }
    }
}
