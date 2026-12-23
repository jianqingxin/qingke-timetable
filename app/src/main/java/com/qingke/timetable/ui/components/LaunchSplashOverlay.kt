package com.qingke.timetable.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingke.timetable.R
import com.qingke.timetable.ui.theme.LocalQingKeColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Seamless Icon-to-Timetable Cold-Start Launch Choreography (~920ms, pure GPU 120fps):
 * 1. Starts immediately aligned with Android's system splash icon (scale=1f, alpha=1f — zero flash!)
 * 2. Soft Morandi-indigo halo blooms behind the #1 Google×QingKe calendar icon while a diagonal
 *    Liquid Glass sheen sweeps across it
 * 3. Brand title + 4 cascading Morandi color pills (mirroring the 4 cards inside icon #1) glide in
 * 4. Icon zooms gently forward (1.0f -> 1.18f) and dissolves directly into the live timetable!
 */
@Composable
fun LaunchSplashOverlay(
    onProgressChange: (Float) -> Unit = {},
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalQingKeColors.current

    // Start seamlessly visible at 1f to match Android 12+ system splash icon handoff!
    val iconScale = remember { Animatable(1.0f) }
    val haloAlpha = remember { Animatable(0f) }
    val sheenProgress = remember { Animatable(-0.45f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffsetY = remember { Animatable(20f) }
    val dot1 = remember { Animatable(0f) }
    val dot2 = remember { Animatable(0f) }
    val dot3 = remember { Animatable(0f) }
    val dot4 = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }
    val exitIconZoom = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        // Phase 1: Gentle tactile breath + aurora halo bloom + diagonal glass sheen
        launch { haloAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing)) }
        launch {
            iconScale.animateTo(1.06f, tween(220, easing = FastOutSlowInEasing))
            iconScale.animateTo(
                1.0f,
                spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
            )
        }
        launch {
            delay(80)
            sheenProgress.animateTo(1.55f, tween(520, easing = FastOutSlowInEasing))
        }

        // Phase 2: Brand wordmark + 4 cascading Morandi dots matching the 4 cards inside icon #1
        launch {
            delay(110)
            launch { titleAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing)) }
            launch { titleOffsetY.animateTo(0f, tween(280, easing = FastOutSlowInEasing)) }
        }
        launch { delay(180); dot1.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
        launch { delay(230); dot2.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
        launch { delay(280); dot3.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
        launch { delay(330); dot4.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }

        // Hold briefly so Room DB finishes first-frame load underneath
        delay(620)

        // Phase 3: Continuous dive-in zoom dissolve directly into the live Morandi week grid
        launch {
            exitIconZoom.animateTo(1.18f, tween(280, easing = FastOutSlowInEasing))
        }
        exitAlpha.animateTo(0f, tween(260, easing = FastOutSlowInEasing)) {
            onProgressChange(1f - value)
        }
        onFinished()
    }

    val isDark = colors.isDark
    val baseBg = if (isDark) Color(0xFF0C0C0F) else Color(0xFFF6F7FA)
    val haloPrimary = if (isDark) Color(0xFF7B86EA) else Color(0xFF5E6AD2)
    val haloRose = if (isDark) Color(0xFFEC4899) else Color(0xFFFFB5C0)
    val haloMint = if (isDark) Color(0xFF14B8A6) else Color(0xFF8CE0EA)

    val morandiDots = listOf(
        Color(0xFFFF5A5F) to dot1.value,
        Color(0xFF0E9AA7) to dot2.value,
        Color(0xFF25A85C) to dot3.value,
        Color(0xFFF28B24) to dot4.value
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exitAlpha.value }
            .background(baseBg)
            .drawWithCache {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val r1 = (minOf(w, h) * 0.64f).coerceAtLeast(1f)
                val r2 = (minOf(w, h) * 0.52f).coerceAtLeast(1f)
                val indigoGlow = Brush.radialGradient(
                    colors = listOf(
                        haloPrimary.copy(alpha = if (isDark) 0.22f else 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.45f),
                    radius = r1
                )
                val roseGlow = Brush.radialGradient(
                    colors = listOf(
                        haloRose.copy(alpha = if (isDark) 0.10f else 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.24f, h * 0.28f),
                    radius = r2
                )
                val mintGlow = Brush.radialGradient(
                    colors = listOf(
                        haloMint.copy(alpha = if (isDark) 0.10f else 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.78f, h * 0.62f),
                    radius = r2
                )
                onDrawBehind {
                    val a = haloAlpha.value
                    if (a > 0.01f) {
                        drawRect(brush = indigoGlow, alpha = a)
                        drawRect(brush = roseGlow, alpha = a)
                        drawRect(brush = mintGlow, alpha = a)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Exact #1 Google×QingKe icon inside a crisp elevated squircle (continuous with launcher!)
            Box(
                modifier = Modifier
                    .size(98.dp)
                    .graphicsLayer {
                        val s = iconScale.value * exitIconZoom.value
                        scaleX = s
                        scaleY = s
                    }
                    .shadow(
                        elevation = if (isDark) 18.dp else 14.dp,
                        shape = RoundedCornerShape(26.dp),
                        ambientColor = haloPrimary.copy(alpha = 0.28f),
                        spotColor = haloPrimary.copy(alpha = 0.22f)
                    )
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color.White)
                    .border(
                        width = 1.dp,
                        color = if (isDark) Color.White.copy(alpha = 0.22f) else Color(0xFFE5E8F4),
                        shape = RoundedCornerShape(26.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_splash_logo),
                    contentDescription = "轻刻课表",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Silky diagonal Liquid Glass light sweep across the icon
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            onDrawBehind {
                                val p = sheenProgress.value
                                val w = size.width.coerceAtLeast(1f)
                                val h = size.height.coerceAtLeast(1f)
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.42f),
                                            Color.Transparent
                                        ),
                                        start = Offset((p - 0.32f) * w, 0f),
                                        end = Offset((p + 0.32f) * w, h)
                                    )
                                )
                            }
                        }
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "轻刻课表",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = colors.textPrimary,
                modifier = Modifier.graphicsLayer {
                    alpha = titleAlpha.value
                    translationY = titleOffsetY.value
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 4 cascading Morandi color pills directly echoing the 4 schedule cards inside icon #1
            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                morandiDots.forEach { (dotColor, progress) ->
                    Box(
                        modifier = Modifier
                            .size(width = 14.dp, height = 5.dp)
                            .graphicsLayer {
                                scaleX = 0.4f + 0.6f * progress
                                scaleY = 0.4f + 0.6f * progress
                                alpha = progress
                            }
                            .clip(CircleShape)
                            .background(dotColor.copy(alpha = 0.88f))
                    )
                }
            }
        }
    }
}
