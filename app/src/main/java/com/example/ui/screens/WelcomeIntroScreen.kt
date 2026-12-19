package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.ShuttlePrimaryButton
import com.example.ui.theme.ShuttleTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class IntroPage(
    val title: String,
    val description: String,
    val badge: String,
    val illustration: Int
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WelcomeIntroScreen(onComplete: () -> Unit) {
    val colors = ShuttleTheme.colors
    val pages = listOf(
        IntroPage(
            title = "مشوارك يبدأ بابتسامة",
            description = "اركب شاتل الفيومي المريح وتنقل داخل دريم لاند والمناطق المحيطة بكل سهولة وأمان.",
            badge = "مرحباً بك في دريم لاند",
            illustration = R.drawable.ill_onboarding_01
        ),
        IntroPage(
            title = "سائقون موثوقون بخدمتك",
            description = "جميع كباتن الأسطول معتمدون ومراجعون من الإدارة لضمان أعلى معايير الرفاهية والأمان.",
            badge = "كباتن معتمدون",
            illustration = R.drawable.ill_onboarding_02
        ),
        IntroPage(
            title = "مشوارك بضغطة واحدة",
            description = "اختار وجهتك ونقطة الانطلاق، واحجز رحلتك الفورية أو الجماعية في ثوانٍ معدودة.",
            badge = "حجز فوري وسريع",
            illustration = R.drawable.ill_onboarding_03
        ),
        IntroPage(
            title = "أمانك يبدأ بالتحقق",
            description = "تحقق من تفاصيل الرحلة ورمز الأمان قبل ركوب السيارة لتكون مطمئناً طوال الطريق.",
            badge = "رحلة آمنة ومحمية",
            illustration = R.drawable.ill_onboarding_04
        ),
        IntroPage(
            title = "تنبيهات أمان فورية",
            description = "نظام ذكي يراقب مسار رحلتك وينبهك فوراً بأي ملاحظات لضمان أعلى مستويات الحماية.",
            badge = "حماية تنبيه ذكية",
            illustration = R.drawable.ill_onboarding_05
        ),
        IntroPage(
            title = "مقارنة الأمان والراحة",
            description = "قارن بين التجربة الرسمية المعتمدة والخيارات الأخرى، واختر دائماً الأمان والراحة.",
            badge = "الفرق الواضح",
            illustration = R.drawable.ill_onboarding_06
        )
    )
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == pages.lastIndex

    var textVisible by remember { mutableStateOf(false) }
    LaunchedEffect(pagerState.currentPage) {
        textVisible = false
        delay(60L)
        textVisible = true
    }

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
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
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
                                    .height(230.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(colors.blueTintSoft)
                            ) {
                                Image(
                                    painter = painterResource(page.illustration),
                                    contentDescription = page.title,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(6.dp)
                                        .height(216.dp)
                                )
                                Surface(
                                    shape = RoundedCornerShape(50.dp),
                                    color = colors.cardSurface.copy(alpha = 0.95f),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, colors.blueBorder),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        page.badge,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.accentBlue,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            AnimatedVisibility(
                                visible = textVisible,
                                enter = fadeIn(tween(350)) + slideInVertically(tween(350, easing = FastOutSlowInEasing)) { it / 3 }
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        page.title,
                                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                        color = colors.textPrimary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        page.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                pages.indices.forEach { index ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(width = if (pagerState.currentPage == index) 24.dp else 7.dp, height = 7.dp)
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
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )
        }
    }
}
