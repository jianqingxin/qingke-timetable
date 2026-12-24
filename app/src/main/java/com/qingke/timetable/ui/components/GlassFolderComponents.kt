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
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingke.timetable.ui.theme.LocalQingKeColors
import kotlin.math.roundToInt

/**
 * Creates the signature RonDesignLab frosted glass folder silhouette:
 * a smooth S-curve shoulder on the upper edge mimicking a luxury acrylic file folder.
 */
fun glassFolderPath(
    size: Size,
    cornerRadiusPx: Float,
    stepPx: Float,
    tabFraction: Float = 0.38f,
    curveWidthPx: Float
): Path {
    val w = size.width
    val h = size.height
    val r = cornerRadiusPx.coerceAtMost(minOf(w, h) * 0.25f)
    val step = stepPx.coerceAtMost(h * 0.25f)
    val tabEnd = (w * tabFraction).coerceIn(r + 12f, w - r - curveWidthPx - 12f)
    val curveEnd = (tabEnd + curveWidthPx).coerceAtMost(w - r - 4f)

    return Path().apply {
        moveTo(0f, r)
        arcTo(
            rect = Rect(0f, 0f, r * 2f, r * 2f),
            startAngleDegrees = 180f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )
        lineTo(tabEnd, 0f)
        cubicTo(
            tabEnd + (curveEnd - tabEnd) * 0.48f, 0f,
            tabEnd + (curveEnd - tabEnd) * 0.52f, step,
            curveEnd, step
        )
        lineTo(w - r, step)
        arcTo(
            rect = Rect(w - r * 2f, step, w, step + r * 2f),
            startAngleDegrees = 270f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )
        lineTo(w, h - r)
        arcTo(
            rect = Rect(w - r * 2f, h - r * 2f, w, h),
            startAngleDegrees = 0f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )
        lineTo(r, h)
        arcTo(
            rect = Rect(0f, h - r * 2f, r * 2f, h),
            startAngleDegrees = 90f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )
        close()
    }
}

/**
 * Luxury Frosted Glass Folder Card (inspired by RonDesignLab dark/light acrylic folder tabs):
 * - Optional peeking stacked glass tabs behind the curved shoulder
 * - Smooth S-curve top profile with luminous beveled top-rim highlight
 * - Diagonal glass sheen + rich emerald/obsidian or frosted ivory backdrop
 */
@Composable
fun GlassFolderCard(
    modifier: Modifier = Modifier,
    tabTitle: String,
    tabSubtitle: String? = null,
    peekingTabs: List<String> = emptyList(),
    accentGlow: Color = Color(0xFF10B981),
    richTintedStyle: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalQingKeColors.current
    val density = LocalDensity.current
    val cornerRadiusPx = with(density) { 24.dp.toPx() }
    val stepPx = with(density) { 20.dp.toPx() }
    val curveWidthPx = with(density) { 46.dp.toPx() }

    val folderShape = remember(cornerRadiusPx, stepPx, curveWidthPx) {
        GenericShape { size, _ ->
            addPath(
                glassFolderPath(
                    size = size,
                    cornerRadiusPx = cornerRadiusPx,
                    stepPx = stepPx,
                    tabFraction = 0.36f,
                    curveWidthPx = curveWidthPx
                )
            )
        }
    }

    val topOffset = if (peekingTabs.isNotEmpty()) 26.dp else 0.dp

    val containerBgBrush = when {
        richTintedStyle && colors.isDark -> Brush.linearGradient(
            colors = listOf(
                Color(0xFF0E3424),
                Color(0xFF124D33),
                Color(0xFF176B45)
            ),
            start = Offset(0f, 0f),
            end = Offset(900f, 700f)
        )
        richTintedStyle && !colors.isDark -> Brush.linearGradient(
            colors = listOf(
                Color(0xFF0E6E46),
                Color(0xFF138656),
                Color(0xFF1BA36A)
            ),
            start = Offset(0f, 0f),
            end = Offset(900f, 700f)
        )
        colors.isDark -> Brush.linearGradient(
            colors = listOf(
                Color(0xFF17181E),
                Color(0xFF121318)
            )
        )
        else -> Brush.linearGradient(
            colors = listOf(
                Color(0xF8FFFFFF),
                Color(0xF2F5F7FC)
            )
        )
    }

    val outerShellBg = when {
        richTintedStyle -> Color(0xFF0A2A1C)
        colors.isDark -> Color(0xFF0E0F14)
        else -> Color(0xFFEAEFF8)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (peekingTabs.isNotEmpty()) {
                    Modifier
                        .clip(RoundedCornerShape(26.dp))
                        .background(outerShellBg)
                        .border(
                            0.8.dp,
                            if (richTintedStyle) Color.White.copy(alpha = 0.14f) else colors.subtleBorder,
                            RoundedCornerShape(26.dp)
                        )
                        .padding(top = 6.dp, start = 4.dp, end = 4.dp, bottom = 4.dp)
                } else {
                    Modifier
                }
            )
    ) {
        // Stacked translucent acrylic folder tabs peeking out behind the top shoulder
        if (peekingTabs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                peekingTabs.take(3).forEachIndexed { idx, label ->
                    val alpha = when (idx) {
                        0 -> 0.16f
                        1 -> 0.22f
                        else -> 0.28f
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
                            .background(
                                if (richTintedStyle || colors.isDark) Color.White.copy(alpha = alpha)
                                else Color.White.copy(alpha = 0.78f + idx * 0.06f)
                            )
                            .border(
                                0.7.dp,
                                if (richTintedStyle || colors.isDark) Color.White.copy(alpha = 0.24f) else colors.subtleBorder,
                                RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = label,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (richTintedStyle || colors.isDark) Color.White.copy(alpha = 0.85f) else colors.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Main curved S-shoulder frosted acrylic folder body
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = topOffset)
                .clip(folderShape)
                .background(containerBgBrush)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .drawWithContent {
                    // Subtle diagonal optical refraction streak
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = if (richTintedStyle) 0.10f else if (colors.isDark) 0.045f else 0.35f),
                                Color.Transparent
                            ),
                            start = Offset(size.width * 0.15f, 0f),
                            end = Offset(size.width * 0.85f, size.height * 0.7f)
                        )
                    )
                    // Ambient corner glow
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentGlow.copy(alpha = if (richTintedStyle) 0.28f else if (colors.isDark) 0.14f else 0.09f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.85f, size.height * 0.15f),
                            radius = size.width * 0.65f
                        )
                    )
                    drawContent()
                    // Crisp beveled luminous rim along the folder silhouette
                    val rimPath = glassFolderPath(
                        size = size,
                        cornerRadiusPx = cornerRadiusPx,
                        stepPx = stepPx,
                        tabFraction = 0.36f,
                        curveWidthPx = curveWidthPx
                    )
                    drawPath(
                        path = rimPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                if (richTintedStyle) Color.White.copy(alpha = 0.45f)
                                else if (colors.isDark) Color.White.copy(alpha = 0.22f)
                                else Color.White.copy(alpha = 0.95f),
                                if (richTintedStyle) Color.White.copy(alpha = 0.12f)
                                else colors.subtleBorder.copy(alpha = 0.55f)
                            )
                        ),
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 16.dp)
            ) {
                // Folder tab title tucked naturally into the raised left shoulder
                Column(modifier = Modifier.padding(bottom = 10.dp)) {
                    Text(
                        text = tabTitle,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                        color = if (richTintedStyle) Color.White else colors.textPrimary
                    )
                    if (!tabSubtitle.isNullOrBlank()) {
                        Text(
                            text = tabSubtitle,
                            fontSize = 11.sp,
                            color = if (richTintedStyle) Color.White.copy(alpha = 0.72f) else colors.textMuted
                        )
                    }
                }
                Box(modifier = Modifier.fillMaxWidth(), content = content)
            }
        }
    }
}

/**
 * Precision Vertical Tick Timeline Ruler (inspired by RonDesignLab dark milestone timeline):
 * Fine vertical tick marks, colored milestone dots, and a luminous emerald "当前进度" pill.
 */
@Composable
fun PrecisionMilestoneRuler(
    progress: Float,
    currentLabel: String,
    leftAnchor: String,
    centerAnchor: String,
    rightAnchor: String,
    milestones: List<Pair<Float, Color>> = emptyList(),
    modifier: Modifier = Modifier
) {
    val colors = LocalQingKeColors.current
    val clamped = progress.coerceIn(0.02f, 0.98f)
    val emerald = Color(0xFF34D399)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Floating emerald current-status pill positioned cleanly over the timeline
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val maxW = maxWidth
            val pillHalfWidth = 38.dp
            val rawX = (maxW * clamped) - pillHalfWidth
            val clampedX = rawX.coerceIn(0.dp, (maxW - pillHalfWidth * 2).coerceAtLeast(0.dp))

            Box(
                modifier = Modifier
                    .offset(x = clampedX)
                    .clip(RoundedCornerShape(50))
                    .background(emerald)
                    .padding(horizontal = 11.dp, vertical = 4.dp)
            ) {
                Text(
                    text = currentLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF06281B),
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1
                )
            }
        }

        // Precision tick ruler + glowing milestone dots
        val tickColor = if (colors.isDark) Color.White.copy(alpha = 0.22f) else colors.textMuted.copy(alpha = 0.35f)
        val majorTickColor = if (colors.isDark) Color.White.copy(alpha = 0.65f) else colors.textPrimary.copy(alpha = 0.55f)

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
        ) {
            val totalTicks = 48
            val spacing = size.width / totalTicks
            val baseY = size.height

            // Draw fine precision ruler ticks
            for (i in 0..totalTicks) {
                val x = i * spacing
                val isMajor = i % 8 == 0
                val isCurrentNearest = kotlin.math.abs((i.toFloat() / totalTicks) - clamped) < (0.6f / totalTicks)
                val tickH = when {
                    isCurrentNearest -> 16.dp.toPx()
                    isMajor -> 11.dp.toPx()
                    i % 4 == 0 -> 7.dp.toPx()
                    else -> 4.dp.toPx()
                }
                drawLine(
                    color = when {
                        isCurrentNearest -> emerald
                        isMajor -> majorTickColor
                        else -> tickColor
                    },
                    start = Offset(x, baseY),
                    end = Offset(x, baseY - tickH),
                    strokeWidth = if (isCurrentNearest) 2.2.dp.toPx() else if (isMajor) 1.3.dp.toPx() else 0.9.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Draw glowing colored milestone dots floating above the ticks
            milestones.forEach { (fraction, dotColor) ->
                val cx = (fraction.coerceIn(0.02f, 0.98f)) * size.width
                val cy = 5.dp.toPx()
                drawCircle(
                    color = dotColor.copy(alpha = 0.28f),
                    radius = 6.dp.toPx(),
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = dotColor,
                    radius = 3.dp.toPx(),
                    center = Offset(cx, cy)
                )
            }
        }

        // Crisp tabular left / center / right date anchors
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
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary,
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
 * Luminous Solid-to-Dotted Progress Line with Glowing Orb (straight from RonDesignLab's emerald training card).
 */
@Composable
fun LuminousOrbProgressLine(
    progress: Float,
    solidColor: Color = Color.White,
    dottedColor: Color = Color.White.copy(alpha = 0.32f),
    modifier: Modifier = Modifier
) {
    val clamped = progress.coerceIn(0.03f, 0.97f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(16.dp)
    ) {
        val cy = size.height / 2f
        val orbX = size.width * clamped

        // Solid elapsed line
        drawLine(
            color = solidColor,
            start = Offset(0f, cy),
            end = Offset(orbX, cy),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Dotted remaining track
        val dotGap = 6.dp.toPx()
        var x = orbX + 8.dp.toPx()
        while (x < size.width) {
            drawCircle(
                color = dottedColor,
                radius = 1.1.dp.toPx(),
                center = Offset(x, cy)
            )
            x += dotGap
        }

        // Luminous orb halo + core
        drawCircle(
            color = solidColor.copy(alpha = 0.30f),
            radius = 7.dp.toPx(),
            center = Offset(orbX, cy)
        )
        drawCircle(
            color = solidColor,
            radius = 3.5.dp.toPx(),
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
                        .background(Color(0xFF10B981).copy(alpha = if (colors.isDark) 0.22f else 0.14f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "第 $selectedWeek / $safeTotal 周" + if (selectedWeek == currentWeek) " · 本周" else "",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (colors.isDark) Color(0xFF34D399) else Color(0xFF047857),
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
                val currentMarkerColor = Color(0xFF10B981)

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
                                radius = 2.5.dp.toPx(),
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
