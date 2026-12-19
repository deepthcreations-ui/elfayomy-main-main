package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RideBooking
import com.example.ui.theme.ShuttleTheme
import com.example.ui.theme.WarningAmber

@Composable
fun PostRideRatingDialog(
    ride: RideBooking,
    isSubmitting: Boolean,
    onSubmitRating: (stars: Int, comment: String, lowRatingReason: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ShuttleTheme.colors
    var selectedStars by remember(ride.id) { mutableIntStateOf(5) }
    var comment by remember(ride.id) { mutableStateOf("") }
    var lowRatingReason by remember(ride.id) { mutableStateOf("") }

    val carNumber = remember(ride.vehicleModel) {
        ride.vehicleModel?.let { Regex("\\d+").find(it)?.value }.orEmpty()
    }
    val requiresLowReason = selectedStars in 1..2
    val cleanLowReason = lowRatingReason.trim()
    val canSubmit = !isSubmitting && selectedStars in 1..5 && (!requiresLowReason || cleanLowReason.length >= 3)

    val ratingCaption = when (selectedStars) {
        5 -> "ممتاز جداً!"
        4 -> "تجربة جيدة"
        3 -> "مقبول"
        2 -> "يحتاج تحسين"
        else -> "تجربة سيئة"
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = colors.cardSurface,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "قيّم رحلتك مع الكابتن",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.headingInk
                )
                Text(
                    text = "${ride.driverName ?: "كابتن الفيومي"}${if (carNumber.isNotBlank()) " • شاتل $carNumber" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.subtleSurface,
                    border = BorderStroke(1.dp, colors.borderLight),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${ride.pickupName} ← ${ride.destinationName}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.headingInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        for (star in 1..5) {
                            IconButton(
                                onClick = { selectedStars = star },
                                modifier = Modifier.testTag("rating_star_$star")
                            ) {
                                Icon(
                                    imageVector = if (star <= selectedStars) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                    contentDescription = "تقييم $star نجوم",
                                    tint = if (star <= selectedStars) WarningAmber else colors.textSecondary,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "$selectedStars / 5 • $ratingCaption",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (requiresLowReason) colors.errorAccent else colors.accentBlue
                    )
                }

                AnimatedVisibility(visible = requiresLowReason) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.errorSoft,
                            border = BorderStroke(1.dp, colors.errorAccent.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "سبب التقييم المنخفض (إلزامي عند التقييم 1 أو 2 نجوم)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.errorAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                        OutlinedTextField(
                            value = lowRatingReason,
                            onValueChange = { lowRatingReason = it },
                            label = { Text("اذكر سبب الشكوى أو المشكلة") },
                            placeholder = { Text("مثال: تأخر في الوصول، تعامل غير لائق، خطأ في المسار...") },
                            isError = cleanLowReason.length < 3,
                            supportingText = {
                                if (cleanLowReason.length < 3) {
                                    Text(
                                        text = "اكتب 3 أحرف على الأقل لإرسال التقييم للإدارة",
                                        color = colors.errorAccent
                                    )
                                }
                            },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("low_rating_reason_input")
                        )
                    }
                }

                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("ملاحظات إضافية (اختياري)") },
                    placeholder = { Text("شاركنا رأيك أو كلمة شكر للكابتن...") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rating_comment_input")
                )

                Spacer(modifier = Modifier.height(2.dp))
            }
        },
        confirmButton = {
            ShuttlePrimaryButton(
                text = "إرسال التقييم",
                onClick = { onSubmitRating(selectedStars, comment, lowRatingReason) },
                enabled = canSubmit,
                isLoading = isSubmitting,
                testTag = "submit_ride_rating_button"
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier.testTag("dismiss_ride_rating_button")
            ) {
                Text("لاحقاً", color = colors.textSecondary)
            }
        }
    )
}
