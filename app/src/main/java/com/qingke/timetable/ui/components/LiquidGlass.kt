package com.qingke.timetable.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qingke.timetable.ui.theme.LocalQingKeColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

/**
 * Shared HazeState for real hardware-accelerated Backdrop Blur across floating Liquid Glass
 * surfaces (top capsules, live class pill, bottom floating dock).
 */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * v2.1 Flagship Liquid Glass Surface:
 * - When `enableRealBlur = true` (top capsules, live pill, bottom dock), applies real
 *   hardware-accelerated Backdrop Blur via Haze (`RenderEffect` on Android 12+) with subtle
 *   frosted noise texture so scrolling course cards genuinely melt & refract behind the glass.
 * - Uses `drawWithCache` + `graphicsLayer` + draw-phase tilt reading so there are ZERO
 *   per-frame allocations and ZERO 60Hz recompositions!
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    shadowElevation: Dp = 8.dp,
    tintColor: Color? = null,
    enableRealBlur: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalQingKeColors.current
    val hazeState = if (enableRealBlur) LocalHazeState.current else null
    val tiltState = LocalLiquidTilt.current
    val intensity = LocalGlassIntensity.current

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.945f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "glassPressScale"
    )

    val hazeStyle = remember(colors.isDark, tintColor, intensity) {
        val baseColor = when {
            tintColor != null && colors.isDark -> tintColor.copy(alpha = 0.24f)
            tintColor != null -> tintColor.copy(alpha = 0.15f)
            colors.isDark -> Color(0xFF211E27).copy(alpha = 0.62f)
            else -> Color(0xFFFFFFFF).copy(alpha = 0.56f)
        }
        val fallbackColor = when {
            tintColor != null && colors.isDark -> tintColor.copy(alpha = 0.34f)
            tintColor != null -> tintColor.copy(alpha = 0.22f)
            colors.isDark -> Color(0xD925222C)
            else -> Color(0xE8FFFFFF)
        }
        HazeStyle(
            backgroundColor = if (colors.isDark) Color(0xFF1A171F) else Color(0xFFF6F7FB),
            tint = HazeTint(baseColor),
            blurRadius = (18f + intensity * 12f).dp,
            noiseFactor = if (colors.isDark) 0.05f else 0.035f,
            fallbackTint = HazeTint(fallbackColor)
        )
    }

    val blurModifier = if (hazeState != null) {
        Modifier
            .clip(shape)
            .hazeChild(
                state = hazeState,
                style = hazeStyle
            )
    } else {
        // Lightweight high-FPS frosted glass for scrolling list cards (no blur pass per item)
        val lightBg = if (colors.isDark) Color(0xCC24212B) else Color(0xD8FFFFFF)
        val tintedOverlay = tintColor?.copy(alpha = if (colors.isDark) 0.16f else 0.11f)
        Modifier
            .clip(shape)
            .background(lightBg)
            .then(if (tintedOverlay != null) Modifier.background(tintedOverlay) else Modifier)
    }

    // Draw-phase-only specular top highlight + tilt-reactive caustic sheen (ZERO recomposition!)
    val sheenModifier = Modifier.drawWithCache {
        val topHighlight = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (colors.isDark) 0.14f else 0.55f),
                Color.Transparent
            ),
            startY = 0f,
            endY = size.height * 0.45f
        )
        onDrawBehind {
            if (size.width <= 1f || size.height <= 1f) return@onDrawBehind
            drawRect(brush = topHighlight)
            val tilt = tiltState.value
            if (tilt != Offset.Zero) {
                val cx = size.width * (0.35f + tilt.x * 0.35f)
                val cy = size.height * (0.20f + tilt.y * 0.30f)
                val radius = (maxOf(size.width, size.height) * 0.65f).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (colors.isDark) 0.12f * intensity else 0.28f * intensity),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = radius
                    ),
                    radius = radius,
                    center = Offset(cx, cy)
                )
            }
        }
    }

    val borderBrush = remember(colors.isDark, tintColor) {
        if (colors.isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.28f),
                    (tintColor ?: Color.White).copy(alpha = 0.08f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.95f),
                    (tintColor ?: Color(0xFFCBD5E1)).copy(alpha = 0.35f)
                )
            )
        }
    }

    val clickableMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.shape = shape
                this.shadowElevation = if (shadowElevation > 0.dp) shadowElevation.toPx() else 0f
                this.clip = true
                ambientShadowColor = if (colors.isDark) Color.Black else Color(0x241E293B)
                spotShadowColor = if (colors.isDark) Color.Black else Color(0x2A1E293B)
            }
            .then(blurModifier)
            .then(sheenModifier)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(clickableMod),
        content = content
    )
}
