package com.qingke.timetable.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.qingke.timetable.data.BackdropStyle
import com.qingke.timetable.ui.theme.LocalQingKeColors
import java.io.File

/**
 * High-FPS atmospheric backdrop:
 * Uses `drawWithCache` to build Aurora Mesh radial gradients ONCE per layout size,
 * eliminating continuous 60fps full-screen GPU overdraw while keeping rich depth
 * beneath Liquid Glass surfaces.
 */
@Composable
fun AuroraWallpaperBackdrop(
    style: BackdropStyle,
    customWallpaperPath: String,
    wallpaperBlurDp: Float,
    modifier: Modifier = Modifier
) {
    val colors = LocalQingKeColors.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        when (style) {
            BackdropStyle.PURE -> Unit

            BackdropStyle.CUSTOM_PHOTO -> {
                val file = if (customWallpaperPath.isNotBlank()) File(customWallpaperPath) else null
                if (file != null && file.exists()) {
                    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && wallpaperBlurDp > 0.5f) {
                        Modifier.blur(wallpaperBlurDp.dp)
                    } else {
                        Modifier
                    }
                    AsyncImage(
                        model = file,
                        contentDescription = "自定义课表壁纸",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(blurModifier)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                if (colors.isDark) Color(0x9E141218) else Color(0x88F8F8FC)
                            )
                    )
                } else {
                    CachedAuroraMesh(style = BackdropStyle.AURORA_MORNING, isDark = colors.isDark)
                }
            }

            BackdropStyle.AURORA_MORNING,
            BackdropStyle.AURORA_TWILIGHT,
            BackdropStyle.AURORA_MINT -> {
                CachedAuroraMesh(style = style, isDark = colors.isDark)
            }
        }
    }
}

@Composable
private fun CachedAuroraMesh(
    style: BackdropStyle,
    isDark: Boolean
) {
    val (c1, c2, c3) = when (style) {
        BackdropStyle.AURORA_MORNING -> if (isDark) {
            Triple(Color(0x42FF6B6F), Color(0x386366F1), Color(0x30F59E0B))
        } else {
            Triple(Color(0x3EFF9A9E), Color(0x388EC5FC), Color(0x34FFD3A5))
        }

        BackdropStyle.AURORA_TWILIGHT -> if (isDark) {
            Triple(Color(0x487C3AED), Color(0x3CEC4899), Color(0x343B82F6))
        } else {
            Triple(Color(0x3AC4B5FD), Color(0x34F9A8D4), Color(0x3493C5FD))
        }

        else -> if (isDark) {
            Triple(Color(0x3E10B981), Color(0x3806B6D4), Color(0x3060A5FA))
        } else {
            Triple(Color(0x3AA7F3D0), Color(0x3699F6E4), Color(0x34BFDBFE))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val p1 = Offset(w * 0.22f, h * 0.14f)
                val p2 = Offset(w * 0.85f, h * 0.34f)
                val p3 = Offset(w * 0.48f, h * 0.88f)
                val r1 = (w * 0.72f).coerceAtLeast(1f)
                val r2 = (w * 0.68f).coerceAtLeast(1f)
                val r3 = (w * 0.78f).coerceAtLeast(1f)
                val b1 = Brush.radialGradient(listOf(c1, Color.Transparent), center = p1, radius = r1)
                val b2 = Brush.radialGradient(listOf(c2, Color.Transparent), center = p2, radius = r2)
                val b3 = Brush.radialGradient(listOf(c3, Color.Transparent), center = p3, radius = r3)
                onDrawBehind {
                    if (size.width > 1f && size.height > 1f) {
                        drawCircle(brush = b1, radius = r1, center = p1)
                        drawCircle(brush = b2, radius = r2, center = p2)
                        drawCircle(brush = b3, radius = r3, center = p3)
                    }
                }
            }
    )
}
