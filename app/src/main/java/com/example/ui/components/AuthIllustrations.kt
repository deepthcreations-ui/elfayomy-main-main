package com.example.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LightBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShuttleTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Checks whether the device has "Remove animations" / reduced motion enabled.
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) { isReduceMotionEnabled(context) }
}

private fun isReduceMotionEnabled(context: Context): Boolean {
    return runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }.getOrDefault(false)
}

private data class HeroFleetShowcaseItem(
    val title: String,
    val subtitle: String,
    val drawableRes: Int,
    val swatch: Color
)

private val HERO_FLEET_CARS = listOf(
    HeroFleetShowcaseItem("إسبريسو أزرق الفيومي", "أسطول دريم لاند الرسمي", R.drawable.car_blue, Color(0xFF1D4ED8)),
    HeroFleetShowcaseItem("إسبريسو أبيض ناصع", "وصول سريع للبوابات", R.drawable.car_white, Color(0xFFE2E8F0)),
    HeroFleetShowcaseItem("إسبريسو أورانج حيوي", "خدمة خاصة ومريحة", R.drawable.car_orange, Color(0xFFEA580C)),
    HeroFleetShowcaseItem("إسبريسو أحمر مميز", "تتبع فوري على الخريطة", R.drawable.car_red, Color(0xFFDC2626)),
    HeroFleetShowcaseItem("إسبريسو أسود كلاسيك", "كباتن معتمدون على مدار اليوم", R.drawable.car_black, Color(0xFF1E293B))
)

/**
 * Hero editorial illustration for the main login screen:
 * animated showcase cycling smoothly through the real Suzuki S-Presso fleet colors
 * cruising toward a pulsing Dreamland pickup marker.
 */
@Composable
fun LoginHeroEditorialScene(
    modifier: Modifier = Modifier
) {
    val colors = ShuttleTheme.colors
    val reduceMotion = rememberReduceMotion()
    val heroAlpha = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val routeProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    var activeCarIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            heroAlpha.snapTo(1f)
            routeProgress.snapTo(1f)
            activeCarIndex = 0
        } else {
            launch {
                heroAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                )
            }
            launch {
                routeProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing)
                )
            }
            while (true) {
                delay(2800L)
                activeCarIndex = (activeCarIndex + 1) % HERO_FLEET_CARS.size
            }
        }
    }

    val pinPulseScale: Float
    val carBobDp: Float
    val roadDashPhase: Float
    if (reduceMotion) {
        pinPulseScale = 1f
        carBobDp = 0f
        roadDashPhase = 0f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "hero_showcase_motion")
        pinPulseScale = infiniteTransition.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.28f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pin_pulse_scale"
        ).value
        carBobDp = infiniteTransition.animateFloat(
            initialValue = -3f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "car_suspension_bob"
        ).value
        roadDashPhase = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 52f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "road_dash_phase"
        ).value
    }

    val currentCar = HERO_FLEET_CARS[activeCarIndex]
    val heroBackdrop = Brush.verticalGradient(
        colors = listOf(
            colors.appBackground,
            colors.blueTintSoft,
            colors.blueTint.copy(alpha = 0.86f)
        )
    )

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.blueBorder.copy(alpha = 0.78f)),
        shadowElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(216.dp)
            .alpha(heroAlpha.value)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(heroBackdrop)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                drawCircle(
                    color = colors.blueBorder.copy(alpha = 0.28f),
                    radius = h * 0.44f,
                    center = Offset(w * 0.24f, h * 0.56f)
                )
                drawCircle(
                    color = LightBlue.copy(alpha = if (colors.isDark) 0.14f else 0.16f),
                    radius = h * 0.34f,
                    center = Offset(w * 0.80f, h * 0.38f)
                )

                val fullPath = Path().apply {
                    moveTo(w * 0.12f, h * 0.80f)
                    cubicTo(
                        w * 0.38f, h * 0.90f,
                        w * 0.62f, h * 0.66f,
                        w * 0.86f, h * 0.76f
                    )
                }

                val measure = PathMeasure()
                measure.setPath(fullPath, false)
                val drawnPath = Path()
                measure.getSegment(0f, measure.length * routeProgress.value, drawnPath, true)

                drawPath(
                    path = drawnPath,
                    color = colors.accentBlue.copy(alpha = 0.78f),
                    style = Stroke(
                        width = 4.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f), roadDashPhase)
                    )
                )

                val pinCenter = Offset(w * 0.86f, h * 0.76f)
                drawCircle(
                    color = colors.accentBlue.copy(alpha = 0.24f),
                    radius = 15.dp.toPx() * pinPulseScale,
                    center = pinCenter
                )
                drawCircle(
                    color = colors.accentBlue,
                    radius = 6.dp.toPx(),
                    center = pinCenter
                )
                drawCircle(
                    color = PureWhite,
                    radius = 2.6.dp.toPx(),
                    center = pinCenter
                )
            }

            // Top Row: Active car fleet badge + interactive fleet color dots
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.cardSurface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, colors.blueBorder.copy(alpha = 0.85f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(colors.successAccent)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${currentCar.title} • ${currentCar.subtitle}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.headingInk,
                            maxLines = 1
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HERO_FLEET_CARS.forEachIndexed { index, item ->
                        val selected = index == activeCarIndex
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(22.dp)
                                .clip(CircleShape)
                                .clickable { activeCarIndex = index }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 11.dp else 7.dp)
                                    .clip(CircleShape)
                                    .background(item.swatch)
                            )
                        }
                    }
                }
            }

            // Animated Fleet Car Showcase + Pickup Illustration
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 34.dp, bottom = 6.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1.35f)
                        .height(142.dp)
                        .graphicsLayer { translationY = carBobDp }
                ) {
                    AnimatedContent(
                        targetState = activeCarIndex,
                        transitionSpec = {
                            if (reduceMotion) {
                                fadeIn(tween(150)) togetherWith fadeOut(tween(150))
                            } else {
                                (slideInHorizontally(tween(420, easing = FastOutSlowInEasing)) { -it / 3 } +
                                    fadeIn(tween(340))) togetherWith
                                    (slideOutHorizontally(tween(320)) { it / 3 } + fadeOut(tween(260)))
                            }
                        },
                        label = "welcome_car_cycle"
                    ) { idx ->
                        val item = HERO_FLEET_CARS[idx]
                        Image(
                            painter = painterResource(id = item.drawableRes),
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(138.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                Image(
                    painter = painterResource(id = R.drawable.ill_passenger_request),
                    contentDescription = "راكب يطلب سيارة من هاتفه",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .weight(0.75f)
                        .height(138.dp)
                )
            }
        }
    }
}

/**
 * Compact editorial illustration card for phone/OTP screens showing the friendly driver
 * welcoming the passenger beside the blue car.
 */
@Composable
fun DriverWelcomeSpotCard(
    badgeText: String,
    modifier: Modifier = Modifier
) {
    val colors = ShuttleTheme.colors
    val reduceMotion = rememberReduceMotion()
    val alphaAnim = remember { Animatable(if (reduceMotion) 1f else 0f) }

    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            alphaAnim.snapTo(1f)
        } else {
            alphaAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
            )
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.blueTintSoft,
        border = BorderStroke(1.dp, colors.blueBorder.copy(alpha = 0.75f)),
        modifier = modifier
            .fillMaxWidth()
            .alpha(alphaAnim.value)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(colors.appBackground, colors.blueTintSoft)
                    )
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ill_driver_welcome),
                contentDescription = "كابتن الفيومي ترانسبورت يرحب بك",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .align(Alignment.Center)
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.cardSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, colors.blueBorder),
                modifier = Modifier.align(Alignment.TopStart)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.headingInk,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/**
 * Clear, calm loading banner with the minimal spot car illustration when sending or verifying OTP.
 */
@Composable
fun AuthLoadingStateBanner(
    message: String,
    modifier: Modifier = Modifier
) {
    val colors = ShuttleTheme.colors
    val reduceMotion = rememberReduceMotion()
    val bobOffset = if (reduceMotion) {
        0f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "loading_car_bob")
        val value by infiniteTransition.animateFloat(
            initialValue = -3f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "loading_bob"
        )
        value
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.blueTintSoft,
        border = BorderStroke(1.dp, colors.blueBorder),
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.ill_loading_empty),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(width = 56.dp, height = 40.dp)
                        .offset { IntOffset(bobOffset.roundToInt(), 0) }
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.headingInk
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "اتصال آمن ومشفّر",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                color = colors.accentBlue,
                trackColor = colors.blueBorder.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
        }
    }
}
