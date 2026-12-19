package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DreamlandCatalog
import com.example.data.model.RideStatus
import com.example.data.model.ShuttleFleetCar
import com.example.ui.components.DreamlandGoogleMap
import com.example.ui.components.ShuttleCard
import com.example.ui.components.ShuttlePrimaryButton
import com.example.ui.components.ShuttleSecondaryButton
import com.example.ui.theme.ShuttleTheme

private enum class DemoRideStage { NONE, OFFER, ASSIGNED, ARRIVED, IN_PROGRESS, COMPLETED }
private enum class DriverDemoTab(val title: String) { MAP("الخريطة"), RIDES("الرحلات"), EARNINGS("الأرباح"), ACCOUNT("الحساب") }

@Composable
fun LocalDriverDemoScreen(onBack: () -> Unit) {
    val colors = ShuttleTheme.colors
    var online by remember { mutableStateOf(false) }
    var stage by remember { mutableStateOf(DemoRideStage.NONE) }
    var selectedTab by remember { mutableStateOf(DriverDemoTab.MAP) }
    var notificationsEnabled by remember { mutableStateOf(true) }
    val pickup = DreamlandCatalog.places.first()
    val destination = DreamlandCatalog.places.last()
    val demoCar = remember {
        ShuttleFleetCar(
            driverId = "demo-driver",
            carNumber = "12",
            driverName = "كابتن التجربة",
            plateNumber = "تجريبي ١٢",
            latitude = DreamlandCatalog.DREAMLAND_CENTER_LAT,
            longitude = DreamlandCatalog.DREAMLAND_CENTER_LNG,
            heading = 35f,
            currentZoneName = "دريم لاند",
            etaMinutes = 2,
            isAvailable = online
        )
    }.let { it.copy(isAvailable = online, currentZoneName = if (online) "متاح الآن" else "غير متاح") }

    Surface(color = colors.appBackground, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("بوابة السائق", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                    Text("تجربة محلية • لا تسجيل دخول ولا حفظ بيانات", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
                TextButton(onClick = onBack) { Text("رجوع", color = colors.accentBlue) }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                DriverDemoTab.entries.forEach { tab ->
                    val selected = selectedTab == tab
                    Surface(
                        onClick = { selectedTab = tab },
                        color = if (selected) colors.blueTint else colors.subtleSurface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) colors.accentBlue else colors.borderLight),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(tab.title, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = if (selected) colors.headingInk else colors.textSecondary, modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            when (selectedTab) {
                DriverDemoTab.MAP -> Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    ShuttleCard(containerColor = colors.blueTint, borderColor = colors.blueBorder, cornerRadius = 16.dp, padding = 12.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("حالة السائق", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                                Text(if (online) "متاح لاستقبال الرحلات" else "غير متاح", style = MaterialTheme.typography.bodyMedium, color = if (online) colors.successAccent else colors.textSecondary)
                            }
                            TextButton(onClick = { online = !online }) { Text(if (online) "إيقاف" else "اتصال", color = colors.accentBlue) }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    ShuttleCard(containerColor = colors.subtleSurface, borderColor = colors.borderLight, cornerRadius = 18.dp, padding = 0.dp) {
                        Box(modifier = Modifier.fillMaxWidth().height(310.dp)) {
                            DreamlandGoogleMap(
                                pickup = pickup,
                                destination = destination,
                                currentLat = DreamlandCatalog.DREAMLAND_CENTER_LAT,
                                currentLng = DreamlandCatalog.DREAMLAND_CENTER_LNG,
                                hasLiveGpsFix = false,
                                hasLocationPermission = false,
                                fleetCars = listOf(demoCar),
                                selectedCarNumber = null,
                                assignedDriverId = if (stage in setOf(DemoRideStage.ASSIGNED, DemoRideStage.ARRIVED, DemoRideStage.IN_PROGRESS)) "demo-driver" else null,
                                activeRideStatus = when (stage) {
                                    DemoRideStage.ASSIGNED -> RideStatus.ASSIGNED
                                    DemoRideStage.ARRIVED -> RideStatus.ARRIVED
                                    DemoRideStage.IN_PROGRESS -> RideStatus.IN_PROGRESS
                                    else -> null
                                },
                                recenterTrigger = 0,
                                onLandmarkTapped = {},
                                onFleetCarTapped = {}
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    when (stage) {
                        DemoRideStage.NONE -> ShuttleSecondaryButton(
                            text = if (online) "محاكاة طلب رحلة وارد" else "اتصل لتبدأ استقبال الطلبات",
                            enabled = online,
                            onClick = { stage = DemoRideStage.OFFER }
                        )
                        DemoRideStage.OFFER -> ShuttleCard(containerColor = colors.subtleSurface, borderColor = colors.borderLight, cornerRadius = 16.dp, padding = 14.dp) {
                            Text("طلب رحلة جديد", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                            Text("من ${pickup.name} إلى ${destination.name}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            Text("2.5 كم • 10 دقائق • 75 ج.م", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.headingInk)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ShuttlePrimaryButton(text = "قبول", onClick = { stage = DemoRideStage.ASSIGNED }, modifier = Modifier.weight(1f))
                                ShuttleSecondaryButton(text = "رفض", onClick = { stage = DemoRideStage.NONE }, modifier = Modifier.weight(1f))
                            }
                        }
                        DemoRideStage.ASSIGNED -> ShuttleCard(containerColor = colors.subtleSurface, borderColor = colors.borderLight, cornerRadius = 16.dp, padding = 14.dp) {
                            Text("رحلة مقبولة • في الطريق للراكب", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                            Text("الالتقاط: ${pickup.name} • يبعد ٨٠٠ متر • الوصول خلال دقيقتين", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            Spacer(Modifier.height(8.dp))
                            ShuttlePrimaryButton(text = "محاكاة الوصول لنقطة الالتقاء", onClick = { stage = DemoRideStage.ARRIVED })
                        }
                        DemoRideStage.ARRIVED -> ShuttleCard(containerColor = colors.subtleSurface, borderColor = colors.borderLight, cornerRadius = 16.dp, padding = 14.dp) {
                            Text("وصلت لنقطة الالتقاء", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.successAccent)
                            Spacer(Modifier.height(8.dp))
                            ShuttlePrimaryButton(text = "ابدأ الرحلة", onClick = { stage = DemoRideStage.IN_PROGRESS })
                        }
                        DemoRideStage.IN_PROGRESS -> ShuttleCard(containerColor = colors.subtleSurface, borderColor = colors.borderLight, cornerRadius = 16.dp, padding = 14.dp) {
                            Text("الرحلة جارية إلى ${destination.name}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                            Text("التعريفة المحددة: 75 ج.م", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            Spacer(Modifier.height(8.dp))
                            ShuttlePrimaryButton(text = "تحصيل 75 ج.م نقداً وإنهاء الرحلة", onClick = { stage = DemoRideStage.COMPLETED })
                        }
                        DemoRideStage.COMPLETED -> ShuttleCard(containerColor = colors.subtleSurface, borderColor = colors.borderLight, cornerRadius = 16.dp, padding = 14.dp) {
                            Text("اكتملت الرحلة • تم التحصيل نقداً", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.successAccent)
                            Spacer(Modifier.height(8.dp))
                            ShuttleSecondaryButton(text = "إظهار طلب تجريبي آخر", onClick = { stage = if (online) DemoRideStage.OFFER else DemoRideStage.NONE })
                        }
                    }
                }
                DriverDemoTab.RIDES -> Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    Text("الرحلة الحالية", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                    Spacer(Modifier.height(8.dp))
                    if (stage == DemoRideStage.NONE || stage == DemoRideStage.OFFER) {
                        Text("لا توجد رحلة مقبولة حالياً. الطلبات تظهر في تبويب الخريطة.", color = colors.textSecondary)
                    } else {
                        ShuttleCard(containerColor = colors.subtleSurface, borderColor = colors.borderLight, cornerRadius = 16.dp, padding = 14.dp) {
                            Text("${pickup.name} ← ${destination.name}", color = colors.headingInk)
                            Text("75 ج.م • ${stage.name}", color = colors.textSecondary)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("سجل الرحلات التجريبي", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                    Text(if (stage == DemoRideStage.COMPLETED) "رحلة دريم لاند إلى مول مصر • 75 ج.م نقداً" else "لا توجد رحلات مكتملة في الجلسة.", color = colors.textSecondary)
                }
                DriverDemoTab.EARNINGS -> Column(modifier = Modifier.weight(1f)) {
                    Text("الأرباح", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                    Spacer(Modifier.height(10.dp))
                    ShuttleCard(containerColor = colors.blueTint, borderColor = colors.blueBorder, cornerRadius = 18.dp, padding = 18.dp) {
                        Text("إجمالي اليوم", color = colors.textSecondary)
                        Text(if (stage == DemoRideStage.COMPLETED) "75 ج.م" else "0 ج.م", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                        Text("نقدي • تقدير محلي للتجربة", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    }
                }
                DriverDemoTab.ACCOUNT -> Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    Text("الحساب والسيارة", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                    Spacer(Modifier.height(8.dp))
                    ShuttleCard(containerColor = colors.subtleSurface, borderColor = colors.borderLight, cornerRadius = 16.dp, padding = 14.dp) {
                        Text("كابتن التجربة", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                        Text("سيارة شاتل • رقم 12 • لوحة تجريبية", color = colors.textSecondary)
                    }
                    Spacer(Modifier.height(8.dp))
                    ShuttleCard(containerColor = colors.subtleSurface, borderColor = colors.borderLight, cornerRadius = 16.dp, padding = 14.dp) {
                        Text("الإعدادات", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.headingInk)
                        TextButton(onClick = { notificationsEnabled = !notificationsEnabled }) {
                            Text(if (notificationsEnabled) "الإشعارات: مفعّلة" else "الإشعارات: متوقفة", color = colors.accentBlue)
                        }
                        Text("المساعدة • دعم السائق • بيانات المركبة", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    }
                }
            }
            Text("نموذج واجهة محلي فقط؛ الطلبات والموقع والأرباح هنا تجريبية ولا تتصل بالخادم.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, modifier = Modifier.padding(top = 8.dp))
        }
    }
}
