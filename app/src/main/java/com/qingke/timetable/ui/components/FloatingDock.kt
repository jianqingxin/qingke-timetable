package com.qingke.timetable.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingke.timetable.ui.MainTab
import com.qingke.timetable.ui.theme.LocalQingKeColors
import kotlin.math.abs
import kotlinx.coroutines.launch

private val DOCK_ITEM_WIDTH = 64.dp
private val DOCK_ITEM_HEIGHT = 44.dp

/**
 * v2.2.3 Flagship Liquid Glass Floating Dock:
 * - Real Haze Backdrop Blur on the floating dock and floating vertical glass menu
 * - Interactive iOS 26 style drag-to-slide / scrubbable Liquid Glass lens indicator + instant taps
 * - Crisp iOS-style vertical Liquid Glass popover menu emerging from the "+" button
 *   (never wraps or collides on narrow screens!)
 */
@Composable
fun FloatingActionDockOverlay(
    selectedTab: MainTab,
    isQuickActionsOpen: Boolean,
    onSelectTab: (MainTab) -> Unit,
    onToggleQuickActions: () -> Unit,
    onDismissQuickActions: () -> Unit,
    onActionPhotoImport: () -> Unit,
    onActionAddCourse: () -> Unit,
    onActionOverrideOrTask: () -> Unit,
    onActionFriendRadar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalQingKeColors.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val tabs = remember {
        listOf(
            MainTab.WEEK to Icons.Rounded.CalendarMonth,
            MainTab.TODAY to Icons.Rounded.Today,
            MainTab.TASKS to Icons.Rounded.CheckCircleOutline,
            MainTab.SETTINGS to Icons.Rounded.Settings
        )
    }
    val selectedIndex = tabs.indexOfFirst { it.first == selectedTab }.coerceAtLeast(0)
    val itemWidthPx = with(density) { DOCK_ITEM_WIDTH.toPx() }
    val maxOffsetPx = itemWidthPx * (tabs.size - 1)

    var isDraggingDock by remember { mutableStateOf(false) }
    val pillOffsetPx = remember { Animatable(selectedIndex * itemWidthPx) }

    // Keep latest callbacks/state accessible inside long-lived pointerInput without restarting gesture
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentQuickActionsOpen by rememberUpdatedState(isQuickActionsOpen)
    val currentOnSelectTab by rememberUpdatedState(onSelectTab)
    val currentOnDismissQuickActions by rememberUpdatedState(onDismissQuickActions)

    LaunchedEffect(selectedIndex, isDraggingDock, itemWidthPx) {
        if (!isDraggingDock) {
            pillOffsetPx.animateTo(
                targetValue = selectedIndex * itemWidthPx,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    val pillScaleX by animateFloatAsState(
        targetValue = if (isDraggingDock) 1.08f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "dockPillScaleX"
    )
    val pillScaleY by animateFloatAsState(
        targetValue = if (isDraggingDock) 1.11f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "dockPillScaleY"
    )

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = isQuickActionsOpen,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.18f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissQuickActions
                    )
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.End
        ) {
            // Sleek iOS 26 style Liquid Glass vertical popover menu anchored above "+"
            AnimatedVisibility(
                visible = isQuickActionsOpen,
                enter = scaleIn(
                    initialScale = 0.78f,
                    transformOrigin = TransformOrigin(0.90f, 1.0f),
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                ) + slideInVertically(
                    initialOffsetY = { it / 4 },
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                ) + fadeIn(tween(160)),
                exit = scaleOut(
                    targetScale = 0.85f,
                    transformOrigin = TransformOrigin(0.90f, 1.0f),
                    animationSpec = tween(130)
                ) + fadeOut(tween(120))
            ) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 14.dp,
                    enableRealBlur = true,
                    modifier = Modifier
                        .padding(bottom = 12.dp)
                        .width(236.dp)
                ) {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        GlassMenuActionRow(
                            title = "双图 / 口令导入",
                            subtitle = "课表照片、作息照片与口令 2.0",
                            icon = Icons.Rounded.CameraAlt,
                            accent = Color(0xFFFF5A5F),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDismissQuickActions()
                                onActionPhotoImport()
                            }
                        )
                        HorizontalDivider(
                            color = colors.subtleBorder.copy(alpha = 0.5f),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        GlassMenuActionRow(
                            title = "朋友课表 & 空课雷达",
                            subtitle = "看 TA 有没课 · 查共同空档约饭",
                            icon = androidx.compose.material.icons.Icons.Rounded.Group,
                            accent = Color(0xFFEC4899),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDismissQuickActions()
                                onActionFriendRadar()
                            }
                        )
                        HorizontalDivider(
                            color = colors.subtleBorder.copy(alpha = 0.5f),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        GlassMenuActionRow(
                            title = "手动添加课程",
                            subtitle = "自定义不规则周次与多时段",
                            icon = Icons.Rounded.EditCalendar,
                            accent = Color(0xFF2B76F6),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDismissQuickActions()
                                onActionAddCourse()
                            }
                        )
                        HorizontalDivider(
                            color = colors.subtleBorder.copy(alpha = 0.5f),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        GlassMenuActionRow(
                            title = "法定调休 / 放假",
                            subtitle = "整日按周 X 上课或标记停课",
                            icon = Icons.Rounded.SwapHoriz,
                            accent = Color(0xFF25A85C),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDismissQuickActions()
                                onActionOverrideOrTask()
                            }
                        )
                    }
                }
            }

            // Bottom Real-Blur Liquid Glass Dock + Morphing "+" Button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(30.dp),
                    shadowElevation = 10.dp,
                    enableRealBlur = true
                ) {
                    Box(
                        modifier = Modifier
                            .pointerInput(itemWidthPx, maxOffsetPx) {
                                val touchSlop = viewConfiguration.touchSlop
                                val quickSwipeThreshold = 18.dp.toPx()
                                val horizontalPadPx = 6.dp.toPx()
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val downX = down.position.x - horizontalPadPx
                                    val initialIdx = currentSelectedIndex
                                    var dragging = false
                                    var totalDx = 0f
                                    var lastActiveIdx = initialIdx

                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            if (dragging) {
                                                // Short brisk flick nudge when user didn't cross a tab midpoint yet
                                                if (lastActiveIdx == initialIdx && abs(totalDx) >= quickSwipeThreshold) {
                                                    val nudgedIdx = (initialIdx + if (totalDx > 0f) 1 else -1)
                                                        .coerceIn(0, tabs.lastIndex)
                                                    if (nudgedIdx != lastActiveIdx) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        currentOnSelectTab(tabs[nudgedIdx].first)
                                                    }
                                                }
                                                isDraggingDock = false
                                            } else {
                                                // Instant tap selection
                                                val tappedIdx = (downX / itemWidthPx)
                                                    .toInt()
                                                    .coerceIn(0, tabs.lastIndex)
                                                if (tappedIdx != currentSelectedIndex) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                if (currentQuickActionsOpen) currentOnDismissQuickActions()
                                                currentOnSelectTab(tabs[tappedIdx].first)
                                            }
                                            break
                                        }

                                        val delta = change.positionChange()
                                        totalDx += delta.x

                                        if (!dragging && abs(totalDx) > touchSlop) {
                                            dragging = true
                                            isDraggingDock = true
                                            if (currentQuickActionsOpen) currentOnDismissQuickActions()
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }

                                        if (dragging) {
                                            change.consume()
                                            // Center the sliding glass pill directly beneath the user's thumb
                                            // with subtle rubber-band elasticity past the left/right edges
                                            val rawTargetX = (change.position.x - horizontalPadPx) - itemWidthPx / 2f
                                            val elasticX = when {
                                                rawTargetX < 0f -> rawTargetX * 0.22f
                                                rawTargetX > maxOffsetPx -> maxOffsetPx + (rawTargetX - maxOffsetPx) * 0.22f
                                                else -> rawTargetX
                                            }
                                            scope.launch { pillOffsetPx.snapTo(elasticX) }

                                            val hoveredIdx = ((elasticX + itemWidthPx / 2f) / itemWidthPx)
                                                .toInt()
                                                .coerceIn(0, tabs.lastIndex)
                                            if (hoveredIdx != lastActiveIdx) {
                                                lastActiveIdx = hoveredIdx
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                currentOnSelectTab(tabs[hoveredIdx].first)
                                            }
                                        }
                                    }
                                    if (isDraggingDock) {
                                        isDraggingDock = false
                                    }
                                }
                            }
                            .padding(horizontal = 6.dp, vertical = 5.dp)
                    ) {
                        val activePillColor = if (colors.isDark) {
                            Color(0xFF3E384A).copy(alpha = if (isDraggingDock) 0.84f else 0.92f)
                        } else {
                            Color(0xFF18181D).copy(alpha = if (isDraggingDock) 0.84f else 0.90f)
                        }
                        val dragRimModifier = if (isDraggingDock) {
                            Modifier.border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = if (colors.isDark) 0.34f else 0.28f),
                                shape = RoundedCornerShape(22.dp)
                            )
                        } else Modifier

                        // GPU-layer sliding Liquid Glass pill (zero layout pass during 120fps drag!)
                        Box(
                            modifier = Modifier
                                .graphicsLayer {
                                    translationX = pillOffsetPx.value
                                    scaleX = pillScaleX
                                    scaleY = pillScaleY
                                }
                                .width(DOCK_ITEM_WIDTH)
                                .height(DOCK_ITEM_HEIGHT)
                                .clip(RoundedCornerShape(22.dp))
                                .background(activePillColor)
                                .then(dragRimModifier)
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            tabs.forEach { (tab, icon) ->
                                val isSelected = tab == selectedTab
                                val iconScale by animateFloatAsState(
                                    targetValue = if (isSelected) (if (isDraggingDock) 1.14f else 1.08f) else 0.96f,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                    label = "tabScale_${tab.name}"
                                )
                                Column(
                                    modifier = Modifier
                                        .width(DOCK_ITEM_WIDTH)
                                        .height(DOCK_ITEM_HEIGHT)
                                        .clip(RoundedCornerShape(22.dp)),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = tab.label,
                                        tint = if (isSelected) Color.White else colors.textSecondary,
                                        modifier = Modifier
                                            .size(19.dp)
                                            .graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            }
                                    )
                                    Text(
                                        text = tab.label,
                                        fontSize = 9.5.sp,
                                        lineHeight = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) Color.White else colors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                val plusRotation by animateFloatAsState(
                    targetValue = if (isQuickActionsOpen) 45f else 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "plusRotation"
                )
                val plusScale by animateFloatAsState(
                    targetValue = if (isQuickActionsOpen) 0.92f else 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "plusScale"
                )

                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleQuickActions()
                    },
                    shape = CircleShape,
                    color = if (isQuickActionsOpen) colors.textPrimary else colors.accentCoral,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .size(54.dp)
                        .graphicsLayer {
                            scaleX = plusScale
                            scaleY = plusScale
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "快捷操作",
                            tint = if (isQuickActionsOpen) colors.canvas else Color.White,
                            modifier = Modifier
                                .size(26.dp)
                                .graphicsLayer { rotationZ = plusRotation }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassMenuActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalQingKeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(accent.copy(alpha = if (colors.isDark) 0.24f else 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 1
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = colors.textMuted,
                maxLines = 1
            )
        }
    }
}
