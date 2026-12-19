package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.DriverVehicle
import com.example.ui.components.ShuttleCard
import com.example.ui.theme.ShuttleTheme

@Composable
fun AdminVehicleReviewScreen(
    requests: List<DriverVehicle>,
    isMutating: Boolean,
    headerContent: @Composable () -> Unit = {},
    onReview: (DriverVehicle, Boolean, String) -> Unit
) {
    val colors = ShuttleTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        headerContent()
        ShuttleCard(
            containerColor = colors.blueTintSoft,
            borderColor = colors.blueBorder,
            cornerRadius = 20.dp,
            padding = 16.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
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
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "مراجعة العربيات",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "لا تظهر العربية ضمن الأسطول قبل اعتماد الإدارة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.blueBorder)
                ) {
                    Text(
                        text = "${requests.size}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (requests.isNotEmpty()) colors.accentBlue else colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (requests.isEmpty()) {
            ShuttleCard(
                containerColor = colors.cardSurface,
                borderColor = colors.borderLight,
                cornerRadius = 20.dp,
                padding = 24.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(colors.blueTintSoft)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DirectionsCar,
                            contentDescription = null,
                            tint = colors.accentBlue,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Text(
                        text = "لا توجد طلبات عربيات معلقة حالياً",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "ستظهر هنا أي عربيات جديدة يرسلها السائقون أو طلبات الإزالة للمراجعة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        requests.forEach { vehicle ->
            val removal = vehicle.status == "removal_requested"
            ShuttleCard(
                containerColor = colors.cardSurface,
                borderColor = if (removal) colors.warningAccent.copy(alpha = 0.45f) else colors.blueBorder.copy(alpha = 0.8f),
                cornerRadius = 20.dp,
                padding = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (removal) "طلب إزالة عربية ${vehicle.carNumber}" else "${vehicle.vehicleModel} • ${vehicle.vehicleColor}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.headingInk
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "كود ${vehicle.carNumber} • لوحة ${vehicle.plateNumber}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (removal) colors.warningAccent.copy(alpha = 0.14f) else colors.blueTintSoft,
                            border = BorderStroke(
                                1.dp,
                                if (removal) colors.warningAccent.copy(alpha = 0.4f) else colors.blueBorder
                            )
                        ) {
                            Text(
                                text = if (removal) "إزالة" else "اعتماد جديد",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (removal) colors.warningAccent else colors.accentBlue,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = "السائق: ${vehicle.driverName.ifBlank { vehicle.driverId }} • ${vehicle.driverPhone}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = colors.textPrimary
                    )

                    if (!removal) {
                        val photos = listOf(
                            vehicle.frontPhotoUrl,
                            vehicle.rearPhotoUrl,
                            vehicle.leftPhotoUrl,
                            vehicle.rightPhotoUrl,
                            vehicle.interiorPhotoUrl
                        ).filter(String::isNotBlank)
                        if (photos.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                photos.forEach { url ->
                                    AsyncImage(
                                        model = url,
                                        contentDescription = "صورة السيارة",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(84.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(colors.subtleSurface)
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "سيتم إخفاء هذه العربية من الأسطول بعد الموافقة على الطلب.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.warningAccent
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { onReview(vehicle, true, "") },
                            enabled = !isMutating,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.successAccent.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = colors.successAccent.copy(alpha = 0.1f),
                                contentColor = colors.successAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("approve_vehicle_${vehicle.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (removal) "موافقة الإزالة" else "اعتماد العربية",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        OutlinedButton(
                            onClick = { onReview(vehicle, false, "يرجى مراجعة بيانات العربية وصورها.") },
                            enabled = !isMutating,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.errorAccent.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.Transparent,
                                contentColor = colors.errorAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("reject_vehicle_${vehicle.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (removal) "رفض الإزالة" else "رفض الطلب",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }
    }
}
