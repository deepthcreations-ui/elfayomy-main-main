package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

enum class AppThemeMode(val wireValue: String, val arabicLabel: String) {
    SYSTEM("system", "تلقائي"),
    LIGHT("light", "نهاري"),
    DARK("dark", "ليلي");

    companion object {
        fun fromWire(value: String?): AppThemeMode =
            entries.firstOrNull { it.wireValue == value } ?: SYSTEM
    }
}

@Immutable
data class ShuttleColors(
    val isDark: Boolean,
    val appBackground: Color,
    val cardSurface: Color,
    val subtleSurface: Color,
    val elevatedSurface: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val headingInk: Color,
    val accentBlue: Color,
    val blueTint: Color,
    val blueTintSoft: Color,
    val blueBorder: Color,
    val borderLight: Color,
    val divider: Color,
    val mapLand: Color,
    val successAccent: Color,
    val successSoft: Color,
    val warningAccent: Color,
    val warningSoft: Color,
    val errorAccent: Color,
    val errorSoft: Color,
    val offlineSoft: Color,
    val onAccent: Color
)

private val LightShuttleColors = ShuttleColors(
    isDark = false,
    appBackground = AppBackground,
    cardSurface = CardSurface,
    subtleSurface = SubtleSurface,
    elevatedSurface = CardSurface,
    textPrimary = TextPrimary,
    textSecondary = TextSecondary,
    textMuted = TextMuted,
    headingInk = BrandNavy,
    accentBlue = BrandBlue,
    blueTint = BrandBlueTint,
    blueTintSoft = BlueBackgroundSoft,
    blueBorder = BrandBlueSoft,
    borderLight = BorderLight,
    divider = BorderLight,
    mapLand = MapLand,
    successAccent = SuccessGreen,
    successSoft = SuccessGreenSoft,
    warningAccent = WarningAmber,
    warningSoft = WarningAmberSoft,
    errorAccent = EmergencyRed,
    errorSoft = EmergencyRedSoft,
    offlineSoft = DriverOfflineSoft,
    onAccent = CardSurface
)

private val DarkShuttleColors = ShuttleColors(
    isDark = true,
    appBackground = DarkBackground,
    cardSurface = DarkSurface,
    subtleSurface = DarkSurfaceElevated,
    elevatedSurface = DarkSurfaceHigh,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    textMuted = DarkTextMuted,
    headingInk = DarkTextPrimary,
    accentBlue = BrandBlueBright,
    blueTint = DarkBlueTint,
    blueTintSoft = DarkBlueTintSoft,
    blueBorder = DarkBlueBorder,
    borderLight = DarkBorder,
    divider = DarkBorder,
    mapLand = DarkMapLand,
    successAccent = DarkSuccessText,
    successSoft = DarkSuccessSoft,
    warningAccent = DarkWarningText,
    warningSoft = DarkWarningSoft,
    errorAccent = DarkErrorText,
    errorSoft = DarkErrorSoft,
    offlineSoft = DarkSurfaceElevated,
    onAccent = CardSurface
)

val LocalShuttleColors = staticCompositionLocalOf { LightShuttleColors }

object ShuttleTheme {
    val colors: ShuttleColors
        @Composable
        @ReadOnlyComposable
        get() = LocalShuttleColors.current
}

private val FayoumiLightColorScheme = lightColorScheme(
    primary = BrandBlue,
    onPrimary = CardSurface,
    primaryContainer = BrandBlueTint,
    onPrimaryContainer = BrandNavy,
    secondary = BrandBlueBright,
    onSecondary = CardSurface,
    secondaryContainer = BrandBlueSoft,
    onSecondaryContainer = BrandNavy,
    tertiary = SoftLavender,
    onTertiary = BrandNavy,
    background = AppBackground,
    onBackground = TextPrimary,
    surface = CardSurface,
    onSurface = TextPrimary,
    surfaceVariant = SubtleSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = CardSurface,
    surfaceContainer = SubtleSurface,
    surfaceContainerHigh = BrandBlueTint,
    outline = BorderLight,
    outlineVariant = BorderLight,
    error = EmergencyRed,
    onError = CardSurface,
    errorContainer = EmergencyRedSoft,
    onErrorContainer = EmergencyRedDark
)

private val FayoumiDarkColorScheme = darkColorScheme(
    primary = Color(0xFF3B7BFF),
    onPrimary = CardSurface,
    primaryContainer = DarkBlueTint,
    onPrimaryContainer = DarkTextPrimary,
    secondary = BrandBlueBright,
    onSecondary = BrandNavyDeep,
    secondaryContainer = DarkBlueTintSoft,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = SoftLavender,
    onTertiary = BrandNavyDeep,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceElevated,
    surfaceContainerHigh = DarkSurfaceHigh,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
    error = DarkErrorText,
    onError = DarkBackground,
    errorContainer = DarkErrorSoft,
    onErrorContainer = DarkErrorText
)

val AlFayoumiShapes = Shapes(
    small = RoundedCornerShape(16.dp),   // Inputs
    medium = RoundedCornerShape(20.dp),  // Compact cards
    large = RoundedCornerShape(24.dp),   // Main cards
    extraLarge = RoundedCornerShape(28.dp) // Bottom sheets
)

val PillShape = RoundedCornerShape(999.dp)

fun Brush.executiveGradient() = Brush.linearGradient(
    colors = listOf(GradientStart, GradientEnd),
    start = Offset.Zero,
    end = Offset.Infinite,
    tileMode = TileMode.Clamp
)

fun Brush.executiveGradientSoft() = Brush.linearGradient(
    colors = listOf(GradientStartSoft, GradientEndSoft),
    start = Offset.Zero,
    end = Offset.Infinite,
    tileMode = TileMode.Clamp
)

fun Brush.driverStatusGradient(isOnline: Boolean) = Brush.linearGradient(
    colors = if (isOnline) listOf(SuccessGreen, SuccessGreen.copy(alpha = 0.85f))
    else listOf(DriverOfflineGray, DriverOfflineGray.copy(alpha = 0.85f)),
    start = Offset.Zero,
    end = Offset.Infinite,
    tileMode = TileMode.Clamp
)

@Composable
fun AlFayoumiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isRtl: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) FayoumiDarkColorScheme else FayoumiLightColorScheme
    val shuttleColors = if (darkTheme) DarkShuttleColors else LightShuttleColors
    val layoutDirection = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalShuttleColors provides shuttleColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AlFayoumiShapes,
            content = content
        )
    }
}
