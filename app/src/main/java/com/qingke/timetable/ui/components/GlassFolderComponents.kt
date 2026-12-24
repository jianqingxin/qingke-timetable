package com.qingke.timetable.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingke.timetable.ui.theme.LocalQingKeColors
import kotlin.math.roundToInt

/**
 * Restrained DawnUI-inspired Precision Vertical Tick Ruler for semester progress:
 * Integrates seamlessly into our standard LiquidGlassSurface without heavy cutouts or clashing blocks.
 */
@Composable
fun PrecisionSemesterRuler(
    progress: Float,
    accentColor: Color,
    leftAnchor: String,
    centerAnchor: String,
    rightAnchor: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalQingKeColors.current
    val clamped = progress.coerceIn(0.02f, 0.98f)
    val inactiveTick = colors.textMuted.copy(alpha = if (colors.isDark) 0.28f else 0.24f)
    val activeTick = accentColor.copy(alpha = if (colors.isDark) 0.85f else 0.72f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
        ) {
            val totalTicks = 44
            val spacing = size.width / totalTicks
            val baseY = size.height

            for (i in 0..totalTicks) {
                val frac = i.toFloat() / totalTicks.toFloat()
                val x = i * spacing
                val isCurrent = kotlin.math.abs(frac - clamped) < (0.55f / totalTicks)
                val isMajor = i == 0 || i == totalTicks || i % 11 == 0
                val isPast = frac <= clamped

                val tickH = when {
                    isCurrent -> 17.dp.toPx()
                    isMajor -> 11.dp.toPx()
                    i % 2 == 0 -> 7.dp.toPx()
                    else -> 4.5.dp.toPx()
                }
                drawLine(
                    color = when {
                        isCurrent -> accentColor
                        isPast -> activeTick
                        else -> inactiveTick
                    },
                    start = Offset(x, baseY),
                    end = Offset(x, baseY - tickH),
                    strokeWidth = if (isCurrent) 2.4.dp.toPx() else if (isMajor) 1.3.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
                if (isCurrent) {
                    drawCircle(
                        color = accentColor.copy(alpha = 0.22f),
                        radius = 5.5.dp.toPx(),
                        center = Offset(x, baseY - tickH - 2.dp.toPx())
                    )
                    drawCircle(
                        color = accentColor,
                        radius = 2.4.dp.toPx(),
                        center = Offset(x, baseY - tickH - 2.dp.toPx())
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = leftAnchor,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textMuted,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Text(
                text = centerAnchor,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textMuted,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Text(
                text = rightAnchor,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textMuted,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
    }
}

/**
 * Refined Solid-to-Dotted Progress Line with Soft Luminous Orb:
 * Automatically adopts the current course's own Morandi accent for seamless light/dark harmony.
 */
@Composable
fun LuminousOrbProgressLine(
    progress: Float,
    solidColor: Color,
    dottedColor: Color,
    modifier: Modifier = Modifier
) {
    val clamped = progress.coerceIn(0.03f, 0.97f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
    ) {
        val cy = size.height / 2f
        val orbX = size.width * clamped

        // Solid elapsed hairline
        drawLine(
            color = solidColor,
            start = Offset(0f, cy),
            end = Offset(orbX, cy),
            strokeWidth = 2.2.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Fine dotted remaining track
        val dotGap = 6.dp.toPx()
        var x = orbX + 7.dp.toPx()
        while (x < size.width) {
            drawCircle(
                color = dottedColor,
                radius = 1.1.dp.toPx(),
                center = Offset(x, cy)
            )
            x += dotGap
        }

        // Soft luminous orb halo + crisp core
        drawCircle(
            color = solidColor.copy(alpha = 0.24f),
            radius = 6.5.dp.toPx(),
            center = Offset(orbX, cy)
        )
        drawCircle(
            color = solidColor,
            radius = 3.2.dp.toPx(),
            center = Offset(orbX, cy)
        )
    }
}

/**
 * Interactive Tactile Week Scrubber Ruler for WeekTimetableScreen:
 * Glide thumb across precision ticks with haptic feedback to scrub smoothly across weeks 1..totalWeeks.
 */
@Composable
fun TactileWeekScrubberBar(
    selectedWeek: Int,
    currentWeek: Int,
    totalWeeks: Int,
    onSelectWeek: (Int) -> Unit,
    onOpenFullGrid: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalQingKeColors.current
    val haptic = LocalHapticFeedback.current
    val safeTotal = totalWeeks.coerceAtLeast(1)
    var lastHapticWeek by remember(selectedWeek) { mutableIntStateOf(selectedWeek) }

    val fractionTarget = if (safeTotal <= 1) 0f else (selectedWeek - 1).toFloat() / (safeTotal - 1).toFloat()
    val animatedFraction by animateFloatAsState(
        targetValue = fractionTarget,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
        label = "weekScrubberFraction"
    )

    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 6.dp,
        enableRealBlur = false,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "滑动刻度快选",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textMuted
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.accentCoral.copy(alpha = if (colors.isDark) 0.22f else 0.12f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "第 $selectedWeek / $safeTotal 周" + if (selectedWeek == currentWeek) " · 本周" else "",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.accentCoral,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "网格选周",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accentCoral,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenFullGrid)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            // Draggable & tappable precision tick ruler
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .pointerInput(safeTotal) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val w = (1 + (frac * (safeTotal - 1)).roundToInt()).coerceIn(1, safeTotal)
                            if (w != selectedWeek) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectWeek(w)
                            }
                        }
                    }
                    .pointerInput(safeTotal) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val w = (1 + (frac * (safeTotal - 1)).roundToInt()).coerceIn(1, safeTotal)
                            if (w != lastHapticWeek) {
                                lastHapticWeek = w
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectWeek(w)
                            }
                        }
                    }
            ) {
                val trackWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
                val tickBaseColor = colors.textMuted.copy(alpha = 0.35f)
                val currentMarkerColor = colors.accentCoral

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val pad = 14.dp.toPx()
                    val usable = (size.width - pad * 2).coerceAtLeast(1f)
                    val cy = size.height * 0.56f

                    for (w in 1..safeTotal) {
                        val f = if (safeTotal <= 1) 0.5f else (w - 1).toFloat() / (safeTotal - 1).toFloat()
                        val x = pad + f * usable
                        val isCur = w == currentWeek
                        val isMajor = w == 1 || w == safeTotal || w % 5 == 0
                        val h = when {
                            isCur -> 14.dp.toPx()
                            isMajor -> 10.dp.toPx()
                            else -> 6.dp.toPx()
                        }
                        drawLine(
                            color = if (isCur) currentMarkerColor else tickBaseColor,
                            start = Offset(x, cy - h / 2f),
                            end = Offset(x, cy + h / 2f),
                            strokeWidth = if (isCur) 2.2.dp.toPx() else if (isMajor) 1.4.dp.toPx() else 1.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        if (isCur) {
                            drawCircle(
                                color = currentMarkerColor,
                                radius = 2.4.dp.toPx(),
                                center = Offset(x, 3.dp.toPx())
                            )
                        }
                    }
                }

                // Glowing spring pill thumb showing the active week number
                val padPx = with(LocalDensity.current) { 14.dp.toPx() }
                val thumbW = 28.dp
                val thumbWPx = with(LocalDensity.current) { thumbW.toPx() }
                val thumbX = (padPx + animatedFraction * (trackWidthPx - padPx * 2).coerceAtLeast(1f) - thumbWPx / 2f)
                    .roundToInt()

                Box(
                    modifier = Modifier
                        .offset { IntOffset(thumbX, 0) }
                        .align(Alignment.CenterStart)
                        .size(width = thumbW, height = 24.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.accentCoral)
                        .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$selectedWeek",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }
        }
    }
}
