package com.qingke.timetable.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingke.timetable.data.TaskCategory
import com.qingke.timetable.domain.PeriodCluster
import com.qingke.timetable.domain.ResolvedCourseBlock
import com.qingke.timetable.domain.TimetableEngine
import com.qingke.timetable.ui.TimetableUiState
import com.qingke.timetable.ui.components.LiquidGlassSurface
import com.qingke.timetable.ui.components.LuminousOrbProgressLine
import com.qingke.timetable.ui.components.PrecisionSemesterRuler
import com.qingke.timetable.ui.theme.CoursePalette
import com.qingke.timetable.ui.theme.LocalQingKeColors
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val FULL_DATE_CN = DateTimeFormatter.ofPattern("M月d日")

@Composable
fun TodayScreen(
    uiState: TimetableUiState,
    onClickCluster: (PeriodCluster) -> Unit,
    onOpenOverrideSheet: () -> Unit,
    onOpenFriendRadar: () -> Unit,
    onQuickCheckIn: (ResolvedCourseBlock) -> Unit
) {
    val colors = LocalQingKeColors.current
    val semester = uiState.activeSemester ?: return
    val today = uiState.today
    val now = remember { LocalTime.now() }

    val todaySchedule = remember(
        today,
        semester,
        uiState.courses,
        uiState.sessions,
        uiState.overrides,
        uiState.timeSlots,
        uiState.venueTimeRules
    ) {
        TimetableEngine.resolveDaySchedule(
            date = today,
            semester = semester,
            courses = uiState.courses,
            sessions = uiState.sessions,
            overrides = uiState.overrides,
            timeSlots = uiState.timeSlots,
            includeNonCurrentWeek = false,
            venueTimeRules = uiState.venueTimeRules
        )
    }

    val tomorrowSchedule = remember(
        today,
        semester,
        uiState.courses,
        uiState.sessions,
        uiState.overrides,
        uiState.timeSlots,
        uiState.venueTimeRules
    ) {
        TimetableEngine.resolveDaySchedule(
            date = today.plusDays(1),
            semester = semester,
            courses = uiState.courses,
            sessions = uiState.sessions,
            overrides = uiState.overrides,
            timeSlots = uiState.timeSlots,
            includeNonCurrentWeek = false,
            venueTimeRules = uiState.venueTimeRules
        )
    }

    val activeBlocks = remember(todaySchedule) {
        todaySchedule.blocks.filter { it.isActiveThisWeek && !it.isCanceled }
    }
    val nextOrOngoing = remember(todaySchedule, now) {
        TimetableEngine.findNextOrOngoingBlock(todaySchedule, now)
    }
    val tomorrowActive = remember(tomorrowSchedule) {
        tomorrowSchedule.blocks.filter { it.isActiveThisWeek && !it.isCanceled }
    }

    val startMonday = remember(semester.startMondayIso) { TimetableEngine.parseStartMonday(semester) }
    val semesterEndDate = remember(startMonday, semester.totalWeeks) {
        startMonday.plusWeeks(semester.totalWeeks.toLong()).minusDays(1)
    }
    val totalDays = remember(semester.totalWeeks) { (semester.totalWeeks * 7).coerceAtLeast(1) }
    val midDate = remember(startMonday, totalDays) { startMonday.plusDays((totalDays / 2).toLong()) }
    val elapsedDays = remember(startMonday, today, totalDays) {
        ChronoUnit.DAYS.between(startMonday, today).toInt().coerceIn(0, totalDays)
    }
    val remainingDays = remember(semesterEndDate, today) {
        ChronoUnit.DAYS.between(today, semesterEndDate).toInt().coerceAtLeast(0)
    }
    val semesterProgress = (elapsedDays.toFloat() / totalDays.toFloat()).coerceIn(0f, 1f)

    val pendingTaskCount = remember(uiState.tasks) { uiState.tasks.count { !it.isDone } }
    val nearestExamDays = remember(uiState.tasks, today) {
        uiState.tasks
            .filter { !it.isDone && it.category == TaskCategory.EXAM.name }
            .mapNotNull { exam ->
                runCatching { LocalDate.parse(exam.dueDateIso, TimetableEngine.ISO_DATE) }.getOrNull()
                    ?.let { ChronoUnit.DAYS.between(today, it).toInt() }
            }
            .minOrNull()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 114.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Clean Editorial Header with Friend Radar & Override capsules
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${today.format(FULL_DATE_CN)} · ${TimetableEngine.dayOfWeekShortLabel(today.dayOfWeek.value)}",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = colors.textPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "${semester.name} · 共 ${activeBlocks.size} 节课",
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                LiquidGlassSurface(
                    onClick = onOpenFriendRadar,
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 5.dp,
                    modifier = Modifier.height(36.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Group,
                            contentDescription = "好友课表",
                            tint = colors.accentCoral,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (uiState.friends.isEmpty()) "好友" else "好友 ${uiState.friends.size}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                LiquidGlassSurface(
                    onClick = onOpenOverrideSheet,
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 5.dp,
                    modifier = Modifier.height(36.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.SwapHoriz,
                            contentDescription = "今日调休",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "调休",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Optional Holiday/Swap Alert Banner
        todaySchedule.bannerMessage?.let { msg ->
            item {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    tintColor = Color(0xFFF59E0B),
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(9.dp))
                        Text(
                            text = msg,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (colors.isDark) Color(0xFFFCD34D) else Color(0xFF92400E)
                        )
                    }
                }
            }
        }

        // 2. Unified Frosted Glass Live Hero Card (Course's own Morandi accent + solid-to-dotted orb line)
        item {
            TodayUnifiedHeroCard(
                nextOrOngoing = nextOrOngoing,
                now = now,
                isDayOff = todaySchedule.isDayOff,
                totalToday = activeBlocks.size
            )
        }

        // 3. Restrained Precision Micro-Tick Semester Ruler Card (standard rounded Liquid Glass)
        item {
            LiquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                shadowElevation = 5.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "学期进度",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(colors.accentCoral.copy(alpha = if (colors.isDark) 0.22f else 0.11f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "第 ${uiState.currentWeek}/${semester.totalWeeks} 周",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.accentCoral,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = if (remainingDays > 0) "距结课 $remainingDays 天" else "已结课",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }

                    PrecisionSemesterRuler(
                        progress = semesterProgress,
                        accentColor = colors.accentCoral,
                        leftAnchor = "${startMonday.format(FULL_DATE_CN)} 开学",
                        centerAnchor = "${midDate.format(FULL_DATE_CN)} 期中",
                        rightAnchor = "${semesterEndDate.format(FULL_DATE_CN)} 结课"
                    )
                }
            }
        }

        // 4. Compact 2-Column Bento Metric Row (Tomorrow Morning + Tasks/Exam)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TomorrowBentoTile(
                    tomorrowActive = tomorrowActive,
                    isTomorrowDayOff = tomorrowSchedule.isDayOff,
                    modifier = Modifier.weight(1f)
                )
                StudyPulseBentoTile(
                    pendingCount = pendingTaskCount,
                    nearestExamDays = nearestExamDays,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 5. Today Timeline Section
        if (todaySchedule.blocks.isEmpty()) {
            item {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 5.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 26.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF59E0B).copy(alpha = if (colors.isDark) 0.18f else 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.WbSunny,
                                contentDescription = null,
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(23.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (todaySchedule.isDayOff) "今日放假停课 · 好好放松" else "今日无课 · 自由安排节奏",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "点右上角「好友」看看谁也空课，约个饭或去图书馆",
                            fontSize = 12.sp,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "今日时间线",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textMuted,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "共 ${todaySchedule.clusters.size} 节",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textMuted,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }

            items(todaySchedule.clusters, key = { "${it.startPeriod}_${it.primaryBlock.session.id}" }) { cluster ->
                val block = cluster.primaryBlock
                val swatch = CoursePalette.swatchAt(block.course.colorIndex)
                val accent = if (colors.isDark) swatch.darkAccent else swatch.lightAccent
                val tint = if (colors.isDark) swatch.darkBg else swatch.lightBg
                val isCurrentBlock = nextOrOngoing?.first?.session?.id == block.session.id && nextOrOngoing.second

                LiquidGlassSurface(
                    onClick = { onClickCluster(cluster) },
                    shape = RoundedCornerShape(22.dp),
                    tintColor = if (isCurrentBlock) accent else null,
                    shadowElevation = if (isCurrentBlock) 7.dp else 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.width(54.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = block.startTime,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                            Text(
                                text = block.endTime,
                                fontSize = 11.sp,
                                color = colors.textMuted,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(tint)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "${block.startPeriod}-${block.endPeriod}节",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accent,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(11.dp))

                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .height(50.dp)
                                .clip(CircleShape)
                                .background(if (block.isCanceled) colors.textMuted else accent)
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = block.course.name,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (block.isCanceled) colors.textMuted else colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isCurrentBlock) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(accent.copy(alpha = if (colors.isDark) 0.22f else 0.14f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "进行中",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accent
                                        )
                                    }
                                } else if (cluster.hasConflict) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "冲突 +${cluster.blocks.size - 1}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.accentCoral
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (block.location.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.LocationOn,
                                            contentDescription = null,
                                            tint = colors.textMuted,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(
                                            text = block.location,
                                            fontSize = 12.sp,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (block.course.teacher.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = colors.textMuted,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(
                                            text = block.course.teacher,
                                            fontSize = 12.sp,
                                            color = colors.textSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            if (block.course.nextClassMemo.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFFF59E0B).copy(alpha = if (colors.isDark) 0.22f else 0.13f))
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "便签：${block.course.nextClassMemo}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (colors.isDark) Color(0xFFFCD34D) else Color(0xFFB45309),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (block.isCanceled) {
                                Text("本日已标记停课", fontSize = 11.sp, color = Color(0xFFE11D48), fontWeight = FontWeight.SemiBold)
                            } else if (block.isTemporarilyMoved) {
                                Text("本日已临时调课", fontSize = 11.sp, color = Color(0xFFD97706), fontWeight = FontWeight.SemiBold)
                            }
                        }

                        if (!block.isCanceled) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                onClick = { onQuickCheckIn(block) },
                                shape = CircleShape,
                                color = tint,
                                modifier = Modifier
                                    .size(36.dp)
                                    .border(0.8.dp, accent.copy(alpha = 0.25f), CircleShape)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "快速签到",
                                        tint = accent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean, unified Frosted Liquid Glass Hero Card:
 * Matches the app's own light/dark Morandi aesthetic while integrating the delicate
 * solid-to-dotted orb progress line in the active course's own color.
 */
@Composable
private fun TodayUnifiedHeroCard(
    nextOrOngoing: Pair<ResolvedCourseBlock, Boolean>?,
    now: LocalTime,
    isDayOff: Boolean,
    totalToday: Int
) {
    val colors = LocalQingKeColors.current

    LiquidGlassSurface(
        shape = RoundedCornerShape(24.dp),
        tintColor = null,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (nextOrOngoing != null) {
                val (block, ongoing) = nextOrOngoing
                val swatch = CoursePalette.swatchAt(block.course.colorIndex)
                val accent = if (colors.isDark) swatch.darkAccent else swatch.lightAccent
                val startTime = TimetableEngine.parseLocalTime(block.startTime)
                val endTime = TimetableEngine.parseLocalTime(block.endTime)

                val countdownText = when {
                    ongoing && endTime != null -> {
                        val left = Duration.between(now, endTime).toMinutes().coerceAtLeast(1)
                        "还剩 ${left} 分钟下课"
                    }
                    !ongoing && startTime != null -> {
                        val mins = Duration.between(now, startTime).toMinutes().coerceAtLeast(1)
                        if (mins >= 60) "${mins / 60}小时${mins % 60}分钟后" else "${mins} 分钟后开始"
                    }
                    else -> ""
                }

                // Status header row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(accent.copy(alpha = if (colors.isDark) 0.20f else 0.11f))
                            .padding(horizontal = 9.dp, vertical = 3.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.5.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Text(
                            text = if (ongoing) "正在上课" else "下一节课",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (countdownText.isNotEmpty()) {
                        Text(
                            text = countdownText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accent,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }

                // Course name & clean single-line metadata
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = block.course.name,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("${block.startTime}–${block.endTime}")
                            if (block.location.isNotBlank()) append("  ·  ${block.location}")
                            if (block.course.teacher.isNotBlank()) append("  ·  ${block.course.teacher}")
                        },
                        fontSize = 12.5.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }

                // Delicate solid-to-dotted orb progress line when in class
                if (ongoing && startTime != null && endTime != null) {
                    val total = Duration.between(startTime, endTime).toMinutes().coerceAtLeast(1)
                    val elapsed = Duration.between(startTime, now).toMinutes().coerceIn(0, total)
                    val progress = (elapsed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    LuminousOrbProgressLine(
                        progress = progress,
                        solidColor = accent,
                        dottedColor = colors.textMuted.copy(alpha = 0.28f)
                    )
                }

                if (block.course.nextClassMemo.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFF59E0B).copy(alpha = if (colors.isDark) 0.22f else 0.12f))
                            .border(0.6.dp, Color(0xFFF59E0B).copy(alpha = 0.30f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "随堂便签：${block.course.nextClassMemo}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (colors.isDark) Color(0xFFFCD34D) else Color(0xFFB45309),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = when {
                            isDayOff -> "假期愉快 · 安心放松"
                            totalToday == 0 -> "今日无课 · 自由安排"
                            else -> "今日 $totalToday 节课已全部圆满结束"
                        },
                        fontSize = 17.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = when {
                            isDayOff -> "难得的休息日，去做点让自己开心的事吧。"
                            totalToday == 0 -> "慢下来充充电，或者约上朋友去自习吃顿好的。"
                            else -> "今天辛苦啦，好好放松一下，记得早点休息。"
                        },
                        fontSize = 12.5.sp,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun TomorrowBentoTile(
    tomorrowActive: List<ResolvedCourseBlock>,
    isTomorrowDayOff: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalQingKeColors.current
    val first = tomorrowActive.minByOrNull { it.startPeriod }
    val hasEarly = !isTomorrowDayOff && first != null && first.startPeriod <= 2
    val accent = if (hasEarly) Color(0xFFF59E0B) else Color(0xFF10B981)

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        tintColor = if (hasEarly) accent else null,
        shadowElevation = 4.dp,
        modifier = modifier.height(104.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        isTomorrowDayOff || first == null -> "明日无课"
                        hasEarly -> "明早有早八"
                        else -> "明日首节"
                    },
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (hasEarly) {
                        if (colors.isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                    } else {
                        colors.textMuted
                    },
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Rounded.Bedtime,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
            }

            Text(
                text = when {
                    isTomorrowDayOff || first == null -> "安心睡"
                    else -> first.startTime
                },
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
                color = colors.textPrimary,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1
            )

            Text(
                text = when {
                    isTomorrowDayOff || first == null -> "全天无排课"
                    else -> "${first.course.name} · 共${tomorrowActive.size}节"
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StudyPulseBentoTile(
    pendingCount: Int,
    nearestExamDays: Int?,
    modifier: Modifier = Modifier
) {
    val colors = LocalQingKeColors.current
    val hasExam = nearestExamDays != null
    val accent = if (hasExam) Color(0xFFF59E0B) else colors.accentCoral

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 4.dp,
        modifier = modifier.height(104.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (hasExam) "最近考试" else "伴学待办",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textMuted,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
            }

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = when {
                        hasExam && nearestExamDays!! <= 0 -> "今天"
                        hasExam -> "$nearestExamDays"
                        else -> "$pendingCount"
                    },
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    color = colors.textPrimary,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = when {
                        hasExam && nearestExamDays!! > 0 -> "天后"
                        hasExam -> ""
                        else -> "项待办"
                    },
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }

            Text(
                text = if (pendingCount == 0) "目前全部清空" else "共 $pendingCount 项作业/考试",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
