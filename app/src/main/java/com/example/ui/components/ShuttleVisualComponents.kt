package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShuttleTheme

data class VehicleColorOption(
    val wireValue: String,
    val displayLabel: String,
    val swatchColor: Color,
    @DrawableRes val carImageRes: Int,
    val applyGrayscaleTint: Boolean = false
)

object VehicleColorCatalog {
    val options: List<VehicleColorOption> = listOf(
        VehicleColorOption(
            wireValue = "أزرق",
            displayLabel = "زرقاء (أزرق)",
            swatchColor = Color(0xFF1D6FD8),
            carImageRes = R.drawable.car_blue
        ),
        VehicleColorOption(
            wireValue = "أبيض",
            displayLabel = "بيضاء (أبيض)",
            swatchColor = Color(0xFFF3F6FA),
            carImageRes = R.drawable.car_white
        ),
        VehicleColorOption(
            wireValue = "رمادي",
            displayLabel = "رمادي",
            swatchColor = Color(0xFF7D8896),
            carImageRes = R.drawable.car_white,
            applyGrayscaleTint = true
        ),
        VehicleColorOption(
            wireValue = "أسود",
            displayLabel = "سوداء (أسود)",
            swatchColor = Color(0xFF1D2430),
            carImageRes = R.drawable.car_black
        ),
        VehicleColorOption(
            wireValue = "برتقالي",
            displayLabel = "أورانج (برتقالي)",
            swatchColor = Color(0xFFE67912),
            carImageRes = R.drawable.car_orange
        ),
        VehicleColorOption(
            wireValue = "أحمر",
            displayLabel = "حمراء (أحمر)",
            swatchColor = Color(0xFFD61D17),
            carImageRes = R.drawable.car_red
        )
    )

    fun resolve(rawColor: String?): VehicleColorOption {
        val cleaned = rawColor.orEmpty().trim()
        return options.firstOrNull { option ->
            cleaned.equals(option.wireValue, ignoreCase = true) ||
                cleaned.contains(option.wireValue) ||
                (option.wireValue == "برتقالي" && cleaned.contains("أورانج")) ||
                (option.wireValue == "أزرق" && cleaned.contains("زرق")) ||
                (option.wireValue == "أبيض" && cleaned.contains("بيض")) ||
                (option.wireValue == "أسود" && cleaned.contains("سود")) ||
                (option.wireValue == "أحمر" && cleaned.contains("حمر"))
        } ?: options.first()
    }
}

@Composable
fun VehicleColorPreviewImage(
    colorName: String?,
    modifier: Modifier = Modifier,
    contentDescription: String = "صورة لون العربية"
) {
    val spec = VehicleColorCatalog.resolve(colorName)
    val grayscaleFilter = if (spec.applyGrayscaleTint) {
        ColorFilter.colorMatrix(
            ColorMatrix().apply {
                setToSaturation(0.12f)
            }
        )
    } else null

    Image(
        painter = painterResource(id = spec.carImageRes),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        colorFilter = grayscaleFilter,
        modifier = modifier
    )
}

/**
 * Animated 4-square blue PIN input for Captain ride confirmation ("كود التأكيد").
 * Uses a single invisible BasicTextField so OS numeric keyboard typing and backspace
 * advance seamlessly across all 4 rounded digit tiles left-to-right.
 */
@Composable
fun FourBoxBluePinInput(
    pin: String,
    onPinChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "كود تأكيد الركوب من الراكب (4 أرقام)",
    testTag: String = "captain_pin_input"
) {
    val colors = ShuttleTheme.colors
    val normalized = pin.filter(Char::isDigit).take(4)

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = colors.headingInk
        )
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            BasicTextField(
                value = normalized,
                onValueChange = { raw ->
                    onPinChange(raw.filter(Char::isDigit).take(4))
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag),
                decorationBox = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        repeat(4) { index ->
                            val char = normalized.getOrNull(index)
                            val isFilled = char != null
                            val isFocusedSlot = normalized.length == index
                            val scale by animateFloatAsState(
                                targetValue = when {
                                    isFilled -> 1.04f
                                    isFocusedSlot -> 1.02f
                                    else -> 1f
                                },
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "pin_box_scale_$index"
                            )
                            val bgColor by animateColorAsState(
                                targetValue = when {
                                    isFilled -> PrimaryBlue
                                    isFocusedSlot -> colors.blueTint
                                    else -> colors.blueTintSoft
                                },
                                label = "pin_box_bg_$index"
                            )
                            val borderColor by animateColorAsState(
                                targetValue = when {
                                    isFilled -> PrimaryBlue
                                    isFocusedSlot -> PrimaryBlue
                                    else -> colors.blueBorder
                                },
                                label = "pin_box_border_$index"
                            )
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = bgColor,
                                border = BorderStroke(if (isFocusedSlot || isFilled) 2.dp else 1.2.dp, borderColor),
                                shadowElevation = if (isFilled) 4.dp else 1.dp,
                                modifier = Modifier
                                    .size(width = 56.dp, height = 60.dp)
                                    .scale(scale)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = char?.toString() ?: "•",
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            textAlign = TextAlign.Center
                                        ),
                                        color = if (isFilled) PureWhite else colors.accentBlue.copy(alpha = 0.45f)
                                    )
                                }
                            }
                        }
                    }
                }
            )
        }
    }
}

/**
 * Animated 4-square blue PIN display for Rider ("كود تأكيد الركوب").
 */
@Composable
fun FourBoxBluePinDisplay(
    pin: String,
    modifier: Modifier = Modifier,
    boxSize: Dp = 40.dp
) {
    val normalized = pin.filter(Char::isDigit).take(4).padEnd(4, '•')
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier
        ) {
            normalized.forEachIndexed { index, digit ->
                val scale by animateFloatAsState(
                    targetValue = if (digit != '•') 1f else 0.94f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "pin_display_scale_$index"
                )
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = PrimaryBlue,
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .size(boxSize)
                        .scale(scale)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = digit.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = PureWhite
                        )
                    }
                }
            }
        }
    }
}
