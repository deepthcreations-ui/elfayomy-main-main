package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.ShuttlePrimaryButton
import com.example.ui.theme.ShuttleTheme
import kotlinx.coroutines.launch

private data class IntroPage(
    val title: String,
    val description: String,
    val badge: String,
    val illustration: Int,
    val tintVariant: Int
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WelcomeIntroScreen(onComplete: () -> Unit) {
    val colors = ShuttleTheme.colors
    val pages = listOf(
        IntroPage(
            title = "مشوار أريح مع سائقين موثوقين",
            description = "شاتل الفيومي يوصّلك داخل دريم لاند والمناطق القريبة براحة واطمئنان.",
            badge = "رحلتك تبدأ بأمان",
            illustration = R.drawable.img_gemini_blue_shuttle,
            tintVariant = 0
        ),
        IntroPage(
            title = "تابع الطريق لحظة بلحظة",
            description = "شوف نقطة الالتقاء، مسار الرحلة، ومكان الشاتل على الخريطة مباشرة.",
            badge = "خريطة مباشرة",
            illustration = R.drawable.ill_blue_car_route,
            tintVariant = 1
        ),
        IntroPage(
            title = "تعريفة واضحة ومركز سلامة قريب",
            description = "راجع أجرة مشوارك قبل التأكيد، وشارك الرحلة أو افتح مركز السلامة وقت ما تحتاج.",
            badge = "سعر واضح • دعم متاح",
            illustration = R.drawable.img_safety_shield_1797178426835,
            tintVariant = 2
        )
    )
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == pages.lastIndex

    Surface(color = colors.appBackground, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.cardSurface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.borderLight),
                        shadowElevation = 2.dp,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_brand_logo_art),
                            contentDescription = "شعار الفيومي ترانسبورت",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.padding(5.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            "الفيومي ترانسبورت",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.headingInk
                        )
                        Text("مشوارك يبدأ معانا", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    }
                }
                TextButton(onClick = onComplete, modifier = Modifier.testTag("welcome_intro_skip_button")) {
                    Text("تخطي", color = colors.textSecondary, style = MaterialTheme.typography.labelLarge)
                }
            }

            HorizontalPager(
                state = pagerState,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) { pageIndex ->
                val page = pages[pageIndex]
                val illustrationBg = when (page.tintVariant) {
                    0 -> colors.blueTint
                    1 -> colors.blueTintSoft
                    else -> if (colors.isDark) colors.elevatedSurface else colors.blueTintSoft
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(30.dp),
                        color = colors.cardSurface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.borderLight),
                        shadowElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(268.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(illustrationBg)
                            ) {
                                Image(
                                    painter = painterResource(page.illustration),
                                    contentDescription = page.title,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp)
                                        .height(244.dp)
                                )
                                Surface(
                                    shape = RoundedCornerShape(50.dp),
                                    color = colors.cardSurface.copy(alpha = 0.94f),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, colors.blueBorder),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        page.badge,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.accentBlue,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(20.dp))
                            Text(
                                page.title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.textPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                page.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                pages.indices.forEach { index ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(width = if (pagerState.currentPage == index) 22.dp else 7.dp, height = 7.dp)
                            .clip(CircleShape)
                            .background(if (pagerState.currentPage == index) colors.accentBlue else colors.borderLight)
                    )
                }
            }

            ShuttlePrimaryButton(
                text = if (isLastPage) "ابدأ رحلتك" else "التالي",
                onClick = {
                    if (isLastPage) onComplete()
                    else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                },
                testTag = "welcome_intro_continue_button"
            )
            Text(
                "تنقّل بثقة داخل دريم لاند والمناطق القريبة",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
            )
        }
    }
}
