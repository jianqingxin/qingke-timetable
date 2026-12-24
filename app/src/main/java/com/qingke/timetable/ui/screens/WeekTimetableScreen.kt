package com.qingke.timetable.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.qingke.timetable.data.CourseSessionEntity
import com.qingke.timetable.domain.PeriodCluster
import com.qingke.timetable.domain.ResolvedCourseBlock
import com.qingke.timetable.domain.ResolvedDaySchedule
import com.qingke.timetable.domain.TimetableEngine
import com.qingke.timetable.ui.TimetableUiState
import com.qingke.timetable.ui.components.LiquidGlassSurface
import com.qingke.timetable.ui.components.LocalGlassIntensity
import com.qingke.timetable.ui.theme.CoursePalette
import com.qingke.timetable.ui.theme.LocalQingKeColors
import java.time.Duration
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val PERIOD_ROW_HEIGHT = 64.dp
private val TIME_AXIS_WIDTH = 38.dp
private val SHORT_DATE_FMT = DateTimeFormatter.ofPattern("M/d")

private data class PendingDragMove(
    val block: ResolvedCourseBlock,
    val targetDayOfWeek: Int,
    val targetStartPeriod: Int,
    val targetEndPeriod: Int
)

@Composable
fun WeekTimetableScreen(
    uiState: TimetableUiState,
    onSelectWeek: (Int) -> Unit,
    onJumpCurrentWeek: () -> Unit,
    onOpenWeekPicker: () -> Unit,
    onOpenImportHub: () -> Unit,
    onOpenOverrideSheet: () -> Unit,
    onClickCluster: (PeriodCluster) -> Unit,
    onClickEmptySlot: (dayOfWeek: Int, period: Int) -> Unit,
    onOpenTodayTab: () -> Unit,
    onMoveSessionPermanently: (CourseSessionEntity, Int, Int, Int) -> Unit,
    onMoveSessionTemporarily: (dateIso: String, sessionId: Long, location: String, start: Int, end: Int) -> Unit
) {
    val colors = LocalQingKeColors.current
    val semester = uiState.activeSemester ?: return
    val totalWeeks = semester.totalWeeks.coerceAtLeast(1)

    val pagerState = rememberPagerState(
        initialPage = (uiState.selectedWeek - 1).coerceIn(0, totalWeeks - 1),
        pageCount = { totalWeeks }
    )

    val latestSelectedWeek by androidx.compose.runtime.rememberUpdatedState(uiState.selectedWeek)
    val latestOnSelectWeek by androidx.compose.runtime.rememberUpdatedState(onSelectWeek)

    // Sync ViewModel selectedWeek -> Pager cleanly without mid-flight feedback cancellation
    LaunchedEffect(uiState.selectedWeek, totalWeeks) {
        val target = (uiState.selectedWeek - 1).coerceIn(0, totalWeeks - 1)
        if (pagerState.currentPage != target || pagerState.currentPageOffsetFraction != 0f) {
            if (kotlin.math.abs(pagerState.currentPage - target) > 2) {
                pagerState.scrollToPage(target)
            } else {
                pagerState.animateScrollToPage(target)
            }
        }
    }
    // Sync Pager -> ViewModel ONLY after scrolling settles (never during intermediate frames!)
    LaunchedEffect(pagerState) {
        androidx.compose.runtime.snapshotFlow { pagerState.settledPage }
            .collect { settled ->
                val weekFromPager = settled + 1
                if (weekFromPager != latestSelectedWeek) {
                    latestOnSelectWeek(weekFromPager)
                }
            }
    }

    val todayLive = remember(
        uiState.today,
        semester,
        uiState.courses,
        uiState.sessions,
        uiState.overrides,
        uiState.timeSlots,
        uiState.venueTimeRules
    ) {
        val todaySchedule = TimetableEngine.resolveDaySchedule(
            date = uiState.today,
            semester = semester,
            courses = uiState.courses,
            sessions = uiState.sessions,
            overrides = uiState.overrides,
            timeSlots = uiState.timeSlots,
            includeNonCurrentWeek = false,
            venueTimeRules = uiState.venueTimeRules
        )
        TimetableEngine.findNextOrOngoingBlock(todaySchedule, LocalTime.now())
    }

    var pendingDragMove by remember { mutableStateOf<PendingDragMove?>(null) }
    var showWeekScrubber by remember { mutableStateOf(false) }

    val daysCount = if (uiState.settings.showWeekends) 7 else 5

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Uniform-height 38dp Liquid Glass floating capsule top bar (never wraps on narrow screens)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val isCurrentWeek = uiState.selectedWeek == uiState.currentWeek
            val arrowRotation by animateFloatAsState(
                targetValue = if (showWeekScrubber) 180f else 0f,
                animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
                label = "scrubberArrow"
            )
            LiquidGlassSurface(
                onClick = { showWeekScrubber = !showWeekScrubber },
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 6.dp,
                enableRealBlur = false,
                modifier = Modifier.height(38.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "第${uiState.selectedWeek}周",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                        style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                    )
                    if (isCurrentWeek) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "本周",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.accentCoral,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "展开刻度选周",
                        tint = colors.textSecondary,
                        modifier = Modifier
                            .size(17.dp)
                            .graphicsLayer { rotationZ = arrowRotation }
                    )
                }
            }

            AnimatedVisibility(
                visible = !isCurrentWeek,
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally()
            ) {
                LiquidGlassSurface(
                    onClick = onJumpCurrentWeek,
                    shape = RoundedCornerShape(20.dp),
                    tintColor = colors.accentCoral,
                    shadowElevation = 4.dp,
                    enableRealBlur = false,
                    modifier = Modifier.height(38.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(horizontal = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "回本周",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.accentCoral,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            LiquidGlassSurface(
                onClick = onOpenOverrideSheet,
                shape = CircleShape,
                shadowElevation = 6.dp,
                enableRealBlur = false,
                modifier = Modifier.size(38.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.SwapHoriz,
                        contentDescription = "法定调休",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            LiquidGlassSurface(
                onClick = onOpenImportHub,
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 6.dp,
                enableRealBlur = false,
                modifier = Modifier.height(38.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.CameraAlt,
                        contentDescription = "导入课表",
                        tint = colors.accentCoral,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "导入",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // RonDesignLab Tactile Precision Tick Week Scrubber (glides across weeks 1..totalWeeks)
        AnimatedVisibility(
            visible = showWeekScrubber,
            enter = expandVertically(spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)) + fadeOut()
        ) {
            com.qingke.timetable.ui.components.TactileWeekScrubberBar(
                selectedWeek = uiState.selectedWeek,
                currentWeek = uiState.currentWeek,
                totalWeeks = totalWeeks,
                onSelectWeek = onSelectWeek,
                onOpenFullGrid = {
                    showWeekScrubber = false
                    onOpenWeekPicker()
                },
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
            )
        }

        // Interactive Real-Blur Live Class Dynamic Pill
        if (todayLive != null) {
            LiveClassDynamicPill(
                block = todayLive.first,
                isOngoing = todayLive.second,
                onClick = onOpenTodayTab,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
            )
        }

        // Smooth HorizontalPager across weeks (keeps at most 1 neighbor page for fast memory/FPS)
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize()
        ) { pageIndex ->
            val weekNum = pageIndex + 1
            val startMonday = remember(semester.startMondayIso) {
                TimetableEngine.parseStartMonday(semester)
            }
            val daySchedules = remember(
                weekNum,
                daysCount,
                uiState.courses,
                uiState.sessions,
                uiState.overrides,
                uiState.timeSlots,
                uiState.venueTimeRules,
                uiState.settings.showNonCurrentWeekCourses
            ) {
                (1..daysCount).map { dow ->
                    val date = TimetableEngine.dateForWeekAndDay(startMonday, weekNum, dow)
                    TimetableEngine.resolveDaySchedule(
                        date = date,
                        semester = semester,
                        courses = uiState.courses,
                        sessions = uiState.sessions,
                        overrides = uiState.overrides,
                        timeSlots = uiState.timeSlots,
                        includeNonCurrentWeek = uiState.settings.showNonCurrentWeekCourses,
                        venueTimeRules = uiState.venueTimeRules
                    )
                }
            }

            WeekGridContent(
                daySchedules = daySchedules,
                uiState = uiState,
                onClickCluster = onClickCluster,
                onClickEmptySlot = onClickEmptySlot,
                onDragDropCourse = { block, targetDow, targetStart, targetEnd ->
                    if (targetDow != block.session.dayOfWeek || targetStart != block.startPeriod) {
                        pendingDragMove = PendingDragMove(block, targetDow, targetStart, targetEnd)
                    }
                }
            )
        }
    }

    pendingDragMove?.let { move ->
        val dayChanged = move.targetDayOfWeek != move.block.session.dayOfWeek
        AlertDialog(
            onDismissRequest = { pendingDragMove = null },
            title = { Text("调整「${move.block.course.name}」时间", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "目标时段：${TimetableEngine.dayOfWeekShortLabel(move.targetDayOfWeek)} " +
                        "第 ${move.targetStartPeriod}-${move.targetEndPeriod} 节。\n" +
                        if (dayChanged) "跨天移动将永久更新该课程的常规排课时段。" else "你可以选择仅对本周当日临时生效，或永久更新常规排课。"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onMoveSessionPermanently(
                            move.block.session,
                            move.targetDayOfWeek,
                            move.targetStartPeriod,
                            move.targetEndPeriod
                        )
                        pendingDragMove = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentCoral)
                ) {
                    Text("永久修改", color = Color.White)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!dayChanged) {
                        OutlinedButton(
                            onClick = {
                                onMoveSessionTemporarily(
                                    move.block.date.format(TimetableEngine.ISO_DATE),
                                    move.block.session.id,
                                    move.block.location,
                                    move.targetStartPeriod,
                                    move.targetEndPeriod
                                )
                                pendingDragMove = null
                            }
                        ) {
                            Text("仅本日调课")
                        }
                    }
                    TextButton(onClick = { pendingDragMove = null }) {
                        Text("取消")
                    }
                }
            }
        )
    }
}

@Composable
private fun LiveClassDynamicPill(
    block: ResolvedCourseBlock,
    isOngoing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalQingKeColors.current
    val now = LocalTime.now()
    val startTime = TimetableEngine.parseLocalTime(block.startTime)
    val endTime = TimetableEngine.parseLocalTime(block.endTime)

    val pulseTransition = rememberInfiniteTransition(label = "liveDotPulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "dotAlpha"
    )

    val statusLabel = if (isOngoing) {
        "上课中"
    } else if (startTime != null) {
        val mins = Duration.between(now, startTime).toMinutes().coerceAtLeast(1)
        if (mins >= 60) "${mins / 60}h${mins % 60}m后" else "${mins}分钟后"
    } else {
        "下一节"
    }

    val remainText = if (isOngoing && endTime != null) {
        val left = Duration.between(now, endTime).toMinutes().coerceAtLeast(1)
        "剩${left}分"
    } else {
        block.startTime
    }

    // Restrained neutral Linear Liquid Glass pill (no garish neon green halo!)
    val dotColor = if (isOngoing) Color(0xFF10B981) else colors.accentCoral

    LiquidGlassSurface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        tintColor = null,
        shadowElevation = 4.dp,
        enableRealBlur = false,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.5.dp)
                        .graphicsLayer { alpha = dotAlpha }
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = statusLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = block.course.name,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${block.location.ifBlank { "待定" }} · $remainText",
                    fontSize = 11.sp,
                    color = colors.textMuted,
                    maxLines = 1,
                    softWrap = false,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                )
            }
            if (block.course.nextClassMemo.isNotBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "备忘：${block.course.nextClassMemo}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (colors.isDark) Color(0xFFFCD34D) else Color(0xFFB45309),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isOngoing && startTime != null && endTime != null) {
                val total = Duration.between(startTime, endTime).toMinutes().coerceAtLeast(1)
                val elapsed = Duration.between(startTime, now).toMinutes().coerceIn(0, total)
                val progress = (elapsed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .clip(CircleShape)
                        .background(colors.subtleBorder.copy(alpha = 0.55f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(colors.accentCoral.copy(alpha = 0.85f))
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekGridContent(
    daySchedules: List<ResolvedDaySchedule>,
    uiState: TimetableUiState,
    onClickCluster: (PeriodCluster) -> Unit,
    onClickEmptySlot: (Int, Int) -> Unit,
    onDragDropCourse: (ResolvedCourseBlock, targetDow: Int, targetStart: Int, targetEnd: Int) -> Unit
) {
    val colors = LocalQingKeColors.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val timeSlots = uiState.timeSlots.ifEmpty { TimetableEngine.defaultTimeSlots(0) }
    val periodCount = timeSlots.size.coerceAtLeast(10)

    var draggingBlock by remember { mutableStateOf<ResolvedCourseBlock?>(null) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Day-of-week header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.width(TIME_AXIS_WIDTH),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${daySchedules.firstOrNull()?.date?.monthValue ?: ""}月",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textMuted
                )
            }
            daySchedules.forEach { day ->
                val isToday = day.date == uiState.today
                val hasOverride = day.bannerMessage != null
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isToday) colors.accentCoral.copy(alpha = if (colors.isDark) 0.22f else 0.12f)
                            else Color.Transparent
                        )
                        .padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = TimetableEngine.dayOfWeekShortLabel(day.actualDayOfWeek),
                        fontSize = 11.sp,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                        color = if (isToday) colors.accentCoral else colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = day.date.format(SHORT_DATE_FMT),
                            fontSize = 10.sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                            color = if (isToday) colors.accentCoral else colors.textMuted
                        )
                        if (hasOverride) {
                            Spacer(modifier = Modifier.width(2.dp))
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFF59E0B))
                            )
                        }
                    }
                }
            }
        }

        val weekBanners = daySchedules.mapNotNull { day ->
            day.bannerMessage?.let { "${day.date.format(SHORT_DATE_FMT)} $it" }
        }
        if (weekBanners.isNotEmpty()) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(12.dp),
                tintColor = Color(0xFFF59E0B),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = weekBanners.joinToString("  ·  "),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (colors.isDark) Color(0xFFFBBF24) else Color(0xFFB45309),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        HorizontalDivider(color = colors.gridLine.copy(alpha = 0.45f), thickness = 0.7.dp)

        // Scrollable 12-period timetable grid
        val gridTotalHeight: Dp = PERIOD_ROW_HEIGHT * periodCount
        val scrollState = rememberScrollState()

        Row(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 116.dp)
        ) {
            // Crisp unclipped left period + time axis
            Column(modifier = Modifier.width(TIME_AXIS_WIDTH)) {
                timeSlots.take(periodCount).forEach { slot ->
                    Column(
                        modifier = Modifier
                            .height(PERIOD_ROW_HEIGHT)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "${slot.periodIndex}",
                            fontSize = 12.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = slot.startTime,
                            fontSize = 9.sp,
                            lineHeight = 10.sp,
                            color = colors.textSecondary.copy(alpha = 0.85f)
                        )
                        Text(
                            text = slot.endTime,
                            fontSize = 8.5.sp,
                            lineHeight = 10.sp,
                            color = colors.textMuted.copy(alpha = 0.72f)
                        )
                    }
                }
            }

            // Day columns: ONE single pointerInput tap detector replaces 84 empty clickable Boxes!
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .height(gridTotalHeight)
            ) {
                val colWidth = maxWidth / daySchedules.size
                val colWidthPx = with(density) { colWidth.toPx() }
                val rowHeightPx = with(density) { PERIOD_ROW_HEIGHT.toPx() }

                // Lightweight single-layer empty-cell tap + grid lines
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(daySchedules, colWidthPx, rowHeightPx, periodCount) {
                            detectTapGestures { offset ->
                                val colIdx = (offset.x / colWidthPx).toInt().coerceIn(0, daySchedules.lastIndex)
                                val period = (offset.y / rowHeightPx).toInt().coerceIn(0, periodCount - 1) + 1
                                onClickEmptySlot(daySchedules[colIdx].actualDayOfWeek, period)
                            }
                        }
                ) {
                    // Subtle period dividers
                    Column(modifier = Modifier.fillMaxSize()) {
                        repeat(periodCount) { idx ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(PERIOD_ROW_HEIGHT)
                            ) {
                                if (idx > 0) {
                                    HorizontalDivider(
                                        color = colors.gridLine.copy(alpha = 0.42f),
                                        thickness = 0.5.dp
                                    )
                                }
                            }
                        }
                    }
                }

                // Target slot ghost highlight when dragging a course card
                draggingBlock?.let { drag ->
                    val span = (drag.endPeriod - drag.startPeriod + 1).coerceAtLeast(1)
                    val deltaCols = (dragOffsetX / colWidthPx).roundToInt()
                    val deltaRows = (dragOffsetY / rowHeightPx).roundToInt()
                    val originColIdx = daySchedules.indexOfFirst { it.actualDayOfWeek == drag.date.dayOfWeek.value }
                        .coerceAtLeast(0)
                    val targetColIdx = (originColIdx + deltaCols).coerceIn(0, daySchedules.lastIndex)
                    val targetStart = (drag.startPeriod + deltaRows).coerceIn(1, periodCount - span + 1)

                    Box(
                        modifier = Modifier
                            .offset(
                                x = colWidth * targetColIdx,
                                y = PERIOD_ROW_HEIGHT * (targetStart - 1)
                            )
                            .width(colWidth)
                            .height(PERIOD_ROW_HEIGHT * span)
                            .padding(2.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.accentCoral.copy(alpha = 0.16f))
                            .border(
                                width = 1.5.dp,
                                color = colors.accentCoral.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .zIndex(2f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${TimetableEngine.dayOfWeekShortLabel(daySchedules[targetColIdx].actualDayOfWeek)}\n${targetStart}-${targetStart + span - 1}节",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.accentCoral,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Columns with today tint + unified frosted glass course cards
                Row(modifier = Modifier.fillMaxSize()) {
                    daySchedules.forEachIndexed { colIndex, day ->
                        val isToday = day.date == uiState.today
                        Box(
                            modifier = Modifier
                                .width(colWidth)
                                .fillMaxHeight()
                                .background(
                                    if (isToday) colors.accentCoral.copy(alpha = if (colors.isDark) 0.06f else 0.045f)
                                    else Color.Transparent
                                )
                        ) {
                            day.clusters.forEach { cluster ->
                                val primary = cluster.primaryBlock
                                val isBeingDragged = draggingBlock?.session?.id == primary.session.id &&
                                    draggingBlock?.date == primary.date
                                val topOffset = PERIOD_ROW_HEIGHT * (cluster.startPeriod - 1)
                                val span = (cluster.endPeriod - cluster.startPeriod + 1).coerceAtLeast(1)
                                val blockHeight = PERIOD_ROW_HEIGHT * span

                                CourseGridCard(
                                    cluster = cluster,
                                    isDragging = isBeingDragged,
                                    modifier = Modifier
                                        .zIndex(if (isBeingDragged) 10f else 1f)
                                        .offset(y = topOffset)
                                        .offset {
                                            if (isBeingDragged) {
                                                IntOffset(dragOffsetX.roundToInt(), dragOffsetY.roundToInt())
                                            } else {
                                                IntOffset.Zero
                                            }
                                        }
                                        .fillMaxWidth()
                                        .height(blockHeight)
                                        .padding(horizontal = 2.dp, vertical = 2.5.dp)
                                        .pointerInput(primary.session.id, day.date, colWidthPx, rowHeightPx) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    draggingBlock = primary
                                                    dragOffsetX = 0f
                                                    dragOffsetY = 0f
                                                },
                                                onDragCancel = {
                                                    draggingBlock = null
                                                    dragOffsetX = 0f
                                                    dragOffsetY = 0f
                                                },
                                                onDragEnd = {
                                                    val current = draggingBlock
                                                    if (current != null) {
                                                        val dCols = (dragOffsetX / colWidthPx).roundToInt()
                                                        val dRows = (dragOffsetY / rowHeightPx).roundToInt()
                                                        val targetCol = (colIndex + dCols).coerceIn(0, daySchedules.lastIndex)
                                                        val targetDow = daySchedules[targetCol].actualDayOfWeek
                                                        val targetStart = (current.startPeriod + dRows)
                                                            .coerceIn(1, periodCount - span + 1)
                                                        val targetEnd = (targetStart + span - 1).coerceAtMost(periodCount)
                                                        onDragDropCourse(current, targetDow, targetStart, targetEnd)
                                                    }
                                                    draggingBlock = null
                                                    dragOffsetX = 0f
                                                    dragOffsetY = 0f
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragOffsetX += dragAmount.x
                                                    dragOffsetY += dragAmount.y
                                                }
                                            )
                                        },
                                    onClick = { onClickCluster(cluster) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * v2.1 Harmonious Frosted Glass Course Card:
 * - Removes the jarring heavy vertical color stripe from v2.0.
 * - Uses a unified soft frosted acrylic gradient that blends naturally into the Aurora backdrop.
 * - Maximizes inner text width so Chinese course names & classrooms read cleanly.
 * - Tactile spring press-down scale via hardware `graphicsLayer` (zero saveLayer alpha overhead).
 */
@Composable
private fun CourseGridCard(
    cluster: PeriodCluster,
    isDragging: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalQingKeColors.current
    val glassIntensity = LocalGlassIntensity.current
    val primary = cluster.primaryBlock
    val swatch = CoursePalette.swatchAt(primary.course.colorIndex)
    val isActive = primary.isActiveThisWeek && !primary.isCanceled

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val cardScale by animateFloatAsState(
        targetValue = when {
            isDragging -> 1.07f
            pressed -> 0.94f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "courseCardScale"
    )

    val accent = if (colors.isDark) swatch.darkAccent else swatch.lightAccent
    val titleColor = when {
        !isActive -> colors.textMuted.copy(alpha = 0.72f)
        colors.isDark -> swatch.darkText
        else -> swatch.lightText
    }
    val subColor = titleColor.copy(alpha = if (isActive) 0.76f else 0.58f)

    // Unified soft frosted glass tint (no harsh left bar, blends harmoniously with aurora!)
    val cardBrush = remember(colors.isDark, isActive, primary.course.colorIndex, glassIntensity) {
        if (!isActive) {
            val muted = if (colors.isDark) Color(0x5527242D) else Color(0x66ECEEF5)
            Brush.verticalGradient(listOf(muted, muted))
        } else if (colors.isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    swatch.darkBg.copy(alpha = 0.84f),
                    swatch.darkBg.copy(alpha = 0.66f)
                )
            )
        } else {
            val topTint = swatch.lightAccent.copy(alpha = 0.17f)
            val botTint = swatch.lightAccent.copy(alpha = 0.09f)
            Brush.verticalGradient(listOf(topTint, botTint))
        }
    }

    val baseFrost = if (!isActive) {
        Color.Transparent
    } else if (colors.isDark) {
        Color(0x331E1B24)
    } else {
        Color.White.copy(alpha = (0.58f + (1f - glassIntensity) * 0.28f).coerceIn(0.54f, 0.86f))
    }

    val borderBrush = remember(colors.isDark, isActive, isDragging, primary.course.colorIndex) {
        when {
            isDragging -> Brush.verticalGradient(listOf(colors.accentCoral, colors.accentCoral))
            !isActive -> Brush.verticalGradient(
                listOf(
                    colors.subtleBorder.copy(alpha = 0.5f),
                    colors.subtleBorder.copy(alpha = 0.25f)
                )
            )
            colors.isDark -> Brush.verticalGradient(
                listOf(
                    swatch.darkAccent.copy(alpha = 0.42f),
                    Color.White.copy(alpha = 0.08f)
                )
            )
            else -> Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.92f),
                    swatch.lightAccent.copy(alpha = 0.24f)
                )
            )
        }
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
                shape = RoundedCornerShape(13.dp)
                clip = true
            }
            .background(baseFrost)
            .background(cardBrush)
            .border(
                width = if (isDragging) 1.5.dp else 0.9.dp,
                brush = borderBrush,
                shape = RoundedCornerShape(13.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 5.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                // Subtle organic color dot pill instead of harsh full-height side bar
                if (isActive) {
                    Box(
                        modifier = Modifier
                            .width(14.dp)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.85f))
                    )
                }
                Text(
                    text = primary.course.name,
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
                    textDecoration = if (primary.isCanceled) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                if (primary.location.isNotBlank()) {
                    Text(
                        text = primary.location,
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = subColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    when {
                        primary.isCanceled -> MiniCardTag("停课", Color(0xFFE11D48))
                        primary.isTemporarilyMoved -> MiniCardTag("调课", Color(0xFFD97706))
                        !primary.isActiveThisWeek -> MiniCardTag("非本周", colors.textMuted)
                        else -> Spacer(modifier = Modifier.width(1.dp))
                    }

                    // Soft glass conflict pill at bottom-right (never covers title!)
                    if (cluster.blocks.size > 1) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (cluster.hasConflict) colors.accentCoral.copy(alpha = 0.88f)
                                    else colors.textMuted.copy(alpha = 0.65f)
                                )
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "+${cluster.blocks.size - 1}",
                                fontSize = 8.sp,
                                lineHeight = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniCardTag(text: String, color: Color) {
    Text(
        text = text,
        fontSize = 8.sp,
        lineHeight = 10.sp,
        fontWeight = FontWeight.SemiBold,
        color = color
    )
}
