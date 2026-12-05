package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Brand Core
val FlashYellow = Color(0xFFFFE600)
val FlashYellowDeep = Color(0xFFD9C300)
val OnFlashYellow = Color(0xFF0D1015)

val SnapCyan = Color(0xFF00D4FF)
val SnapCoral = Color(0xFFFF3B6B)
val SnapViolet = Color(0xFF9B5CFF)
val SnapEmerald = Color(0xFF2EE59D)

// Dark Surfaces
val ObsidianBg = Color(0xFF0D1015)
val ObsidianSurface = Color(0xFF141821)
val ObsidianSurfaceHigh = Color(0xFF1D2330)
val ObsidianOutline = Color(0xFF2B3345)
val InkWhite = Color(0xFFF6F7FB)
val InkMuted = Color(0xFF9BA4B8)

// Light Surfaces
val CloudBg = Color(0xFFF8F9FC)
val CloudSurface = Color(0xFFFFFFFF)
val CloudSurfaceLow = Color(0xFFF0F2F7)
val CloudOutline = Color(0xFFDCE1EC)
val InkDark = Color(0xFF11151F)
val InkDarkMuted = Color(0xFF5A647A)

// Avatar Palette
val AvatarPalette = listOf(
    Color(0xFFFFE600),
    Color(0xFF00D4FF),
    Color(0xFFFF3B6B),
    Color(0xFF9B5CFF),
    Color(0xFF2EE59D),
    Color(0xFFFF8A3D)
)

fun avatarColorFor(index: Long): Color {
    val safeIdx = ((index % AvatarPalette.size) + AvatarPalette.size) % AvatarPalette.size
    return AvatarPalette[safeIdx.toInt()]
}
