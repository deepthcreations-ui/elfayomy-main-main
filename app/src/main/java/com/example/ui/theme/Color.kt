package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// ============================================================
// Fayoumi Transport — Unified All-Blue Design System Tokens
// ============================================================

// Primary Blue Palette (Ref 1 "Cary" direction)
val BrandBlue = Color(0xFF2563FF)
val BrandBluePressed = Color(0xFF1E4FD8)
val BrandBlueBright = Color(0xFF4D8BFF)
val BrandBlueTint = Color(0xFFEAF1FF)
val BrandBlueSoft = Color(0xFFD6E4FF)
val BrandBlueBorder = Color(0xFFC5D8FF)

// Deep Navy & Neutrals (Light Mode)
val BrandNavy = Color(0xFF0B1B4D)
val BrandNavyDeep = Color(0xFF071238)
val AppBackground = Color(0xFFF4F7FD)
val CardSurface = Color(0xFFFFFFFF)
val SubtleSurface = Color(0xFFF0F4FC)
val TextPrimary = Color(0xFF0B1B4D)
val TextSecondary = Color(0xFF5A6B8A)
val TextMuted = Color(0xFF8E9DB8)
val BorderLight = Color(0xFFE2E8F5)

// Dark Mode Tokens (Midnight Indigo Palette)
val DarkBackground = Color(0xFF080E21)
val DarkSurface = Color(0xFF101833)
val DarkSurfaceElevated = Color(0xFF182449)
val DarkSurfaceHigh = Color(0xFF213161)
val DarkTextPrimary = Color(0xFFF3F6FF)
val DarkTextSecondary = Color(0xFFA7B7DB)
val DarkTextMuted = Color(0xFF7B8DB8)
val DarkBorder = Color(0xFF273970)
val DarkBlueTint = Color(0xFF172756)
val DarkBlueTintSoft = Color(0xFF132047)
val DarkBlueBorder = Color(0xFF2E468A)
val DarkMapLand = Color(0xFF0B1226)
val DarkSuccessSoft = Color(0xFF0E2B22)
val DarkSuccessText = Color(0xFF4ADE80)
val DarkWarningSoft = Color(0xFF2E220D)
val DarkWarningText = Color(0xFFFBBF24)
val DarkErrorSoft = Color(0xFF36141B)
val DarkErrorText = Color(0xFFF87171)

// Semantic Colors
val EmergencyRed = Color(0xFFEF4444)
val EmergencyRedDark = Color(0xFFDC2626)
val EmergencyRedSoft = Color(0xFFFEE2E2)
val SuccessGreen = Color(0xFF16A34A)
val SuccessGreenSoft = Color(0xFFDCFCE7)
val WarningAmber = Color(0xFFF59E0B)
val WarningAmberSoft = Color(0xFFFEF3C7)

// Backward-compatible aliases (all mapped to the unified Blue palette)
val PrimaryGreen = BrandBlue
val PrimaryGreenBright = BrandBlueBright
val PrimaryGreenDeep = BrandNavy
val PrimaryGreenDark = BrandNavyDeep
val NavigationBlue = BrandBlue
val SoftLavender = Color(0xFFCFD9FF)
val LightSkyBlue = BrandBlueTint

val PrimaryNavy = BrandNavy
val PrimaryNavyDeep = BrandNavyDeep
val PrimaryBlue = BrandBlue
val ActionBlue = BrandBlue
val LightBlue = BrandBlueBright
val ActionGreen = BrandBlue
val ActionGreenPressed = BrandBluePressed
val ActionGreenSoft = BrandBlueTint
val SoftBlue = BrandBlueSoft
val BlueBackground = BrandBlueTint
val BlueBackgroundSoft = Color(0xFFF0F5FF)

val SurfaceBackground = AppBackground
val SurfaceSubtle = SubtleSurface
val PureWhite = CardSurface
val PrimaryText = TextPrimary
val SecondaryText = TextSecondary
val MutedText = TextMuted
val DividerColor = BorderLight
val BorderSubtle = BorderLight

// Map styling (light blue theme — Ref 1)
val MapLand = Color(0xFFF4F7FD)
val MapPark = Color(0xFFE4F0EA)
val MapParkBorder = Color(0xFFCEE3D8)
val MapWater = Color(0xFFD6E9FF)
val MapWaterEdge = Color(0xFFBBD7FA)
val MapRoadMajor = CardSurface
val MapRoadMinor = Color(0xFFE6ECF5)
val MapBorder = Color(0xFFD5DFEE)

// Driver status colors
val DriverOnlineGreen = SuccessGreen
val DriverOnlineSoft = SuccessGreenSoft
val DriverOfflineGray = Color(0xFF94A3B8)
val DriverOfflineSoft = Color(0xFFF1F5F9)
val DriverBusyBlue = BrandBlue
val DriverBusySoft = BrandBlueTint

// Shared card gradients
val GradientStart = BrandNavy
val GradientEnd = BrandBlue
val GradientStartSoft = BrandBlueTint
val GradientEndSoft = Color(0xFFF4F7FD)

// Button feedback
val ButtonPrimaryPressed = BrandBluePressed
val ButtonSecondaryHover = BrandBlueTint

// Status badges
val StatusArrivedGreen = SuccessGreen
val StatusArrivedSoft = SuccessGreenSoft
val StatusProgressBlue = BrandBlue
val StatusProgressSoft = BrandBlueTint
val StatusCompletedPurple = Color(0xFF4F46E5)
val StatusCompletedSoft = Color(0xFFEEF2FF)

// Motion accents and elevation (blue-tinted)
val PulseGreen = BrandBlueBright
val PulseBlue = BrandBlueBright
val ShadowLight = Color(0x142563FF)
val ShadowMedium = Color(0x262563FF)
val ShadowHeavy = Color(0x380B1B4D)
