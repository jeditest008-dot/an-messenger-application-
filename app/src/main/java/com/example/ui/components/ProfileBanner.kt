package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import com.example.ui.theme.FlashYellow
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SnapCoral
import com.example.ui.theme.SnapCyan
import com.example.ui.theme.SnapEmerald
import com.example.ui.theme.SnapViolet
import com.example.util.ImageCodec

enum class ProfileBannerPreset(
    val key: String,
    val label: String,
    val colors: List<Color>,
    val accent: Color,
) {
    MIDNIGHT_FLASH(
        key = "midnight_flash",
        label = "Midnight Flash",
        colors = listOf(Color(0xFF0E1629), Color(0xFF1E293B), Color(0xFF332D0A)),
        accent = FlashYellow
    ),
    NEON_SUNSET(
        key = "neon_sunset",
        label = "Neon Sunset",
        colors = listOf(Color(0xFF3A0C2E), Color(0xFF7C1D42), Color(0xFFFF6B35)),
        accent = SnapCoral
    ),
    CYBER_AURORA(
        key = "cyber_aurora",
        label = "Cyber Aurora",
        colors = listOf(Color(0xFF091B2C), Color(0xFF15385A), Color(0xFF3A1D6B)),
        accent = SnapCyan
    ),
    EMERALD_WAVE(
        key = "emerald_wave",
        label = "Emerald Wave",
        colors = listOf(Color(0xFF09231E), Color(0xFF0E4B3E), Color(0xFF0D2B38)),
        accent = SnapEmerald
    ),
    GOLDEN_GRID(
        key = "golden_grid",
        label = "Golden Grid",
        colors = listOf(Color(0xFF1D1708), Color(0xFF3D2E08), Color(0xFF141821)),
        accent = FlashYellow
    ),
    OBSIDIAN_CARBON(
        key = "obsidian_carbon",
        label = "Carbon Pulse",
        colors = listOf(Color(0xFF111318), Color(0xFF1E232E), Color(0xFF281B3D)),
        accent = SnapViolet
    );

    companion object {
        fun fromKey(key: String?): ProfileBannerPreset {
            return entries.firstOrNull { it.key == key } ?: MIDNIGHT_FLASH
        }
    }
}

@Composable
fun ProfileBannerArt(
    bannerKey: String?,
    bannerBase64: String?,
    modifier: Modifier = Modifier,
    showBottomScrim: Boolean = true,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val customBitmap = remember(bannerKey, bannerBase64) {
        if (bannerKey == "custom" && !bannerBase64.isNullOrBlank()) {
            ImageCodec.decodeBase64ToImageBitmap(bannerBase64)
        } else {
            null
        }
    }
    val preset = remember(bannerKey) { ProfileBannerPreset.fromKey(bannerKey) }

    Box(modifier = modifier) {
        if (customBitmap != null) {
            Image(
                bitmap = customBitmap,
                contentDescription = "Profile banner image",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(preset.colors))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Glowing accent orbs
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(preset.accent.copy(alpha = 0.34f), Color.Transparent),
                            center = Offset(w * 0.82f, h * 0.28f),
                            radius = w * 0.45f
                        ),
                        radius = w * 0.45f,
                        center = Offset(w * 0.82f, h * 0.28f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(preset.accent.copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(w * 0.16f, h * 0.78f),
                            radius = w * 0.36f
                        ),
                        radius = w * 0.36f,
                        center = Offset(w * 0.16f, h * 0.78f)
                    )

                    // Geometric wave / grid pattern based on preset
                    when (preset) {
                        ProfileBannerPreset.GOLDEN_GRID,
                        ProfileBannerPreset.OBSIDIAN_CARBON -> {
                            val step = (w / 10f).coerceAtLeast(24f)
                            var x = step
                            while (x < w) {
                                drawLine(
                                    color = preset.accent.copy(alpha = 0.14f),
                                    start = Offset(x, 0f),
                                    end = Offset(x, h),
                                    strokeWidth = 1.2f
                                )
                                x += step
                            }
                            var y = step
                            while (y < h) {
                                drawLine(
                                    color = preset.accent.copy(alpha = 0.12f),
                                    start = Offset(0f, y),
                                    end = Offset(w, y),
                                    strokeWidth = 1.2f
                                )
                                y += step
                            }
                        }
                        ProfileBannerPreset.EMERALD_WAVE,
                        ProfileBannerPreset.CYBER_AURORA -> {
                            for (i in 0..2) {
                                val offsetY = h * (0.35f + i * 0.18f)
                                val wave = Path().apply {
                                    moveTo(0f, offsetY)
                                    cubicTo(
                                        w * 0.3f, offsetY - h * 0.22f,
                                        w * 0.65f, offsetY + h * 0.24f,
                                        w, offsetY - h * 0.08f
                                    )
                                }
                                drawPath(
                                    path = wave,
                                    color = preset.accent.copy(alpha = 0.28f - i * 0.06f),
                                    style = Stroke(width = 3f)
                                )
                            }
                        }
                        ProfileBannerPreset.MIDNIGHT_FLASH,
                        ProfileBannerPreset.NEON_SUNSET -> {
                            val bolt = Path().apply {
                                moveTo(w * 0.62f, 0f)
                                lineTo(w * 0.48f, h * 0.52f)
                                lineTo(w * 0.64f, h * 0.52f)
                                lineTo(w * 0.44f, h)
                            }
                            drawPath(
                                path = bolt,
                                color = preset.accent.copy(alpha = 0.24f),
                                style = Stroke(width = 5f)
                            )
                            drawCircle(
                                color = preset.accent.copy(alpha = 0.18f),
                                radius = h * 0.42f,
                                center = Offset(w * 0.85f, h * 0.22f),
                                style = Stroke(width = 2f)
                            )
                        }
                    }
                }
            }
        }

        if (showBottomScrim) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.18f),
                                Color.Transparent,
                                ObsidianBg.copy(alpha = 0.88f)
                            )
                        )
                    )
            )
        }

        content()
    }
}
