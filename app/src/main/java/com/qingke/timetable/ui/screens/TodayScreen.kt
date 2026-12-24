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
import androidx.compose.material.icons.rounded.EventNote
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
import com.qingke.timetable.ui.components.GlassFolderCard
import com.qingke.timetable.ui.components.LiquidGlassSurface
import com.qingke.timetable.ui.components.LuminousOrbProgressLine
import com.qingke.timetable.ui.components.PrecisionMilestoneRuler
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
    val elapsedDays = remember(startMonday, today, totalDays) {
        ChronoUnit.DAYS.between(startMonday, today).toInt().coerceIn(0, totalDays)
    }
    val remainingDays = remember(semesterEndDate, today) {
        ChronoUnit.DAYS.between(today, semesterEndDate).toInt().coerceAtLeast(0)
    }
    val semesterProgress = (elapsedDays.toFloat() / totalDays.toFloat()).coerceIn(0f, 1f)

    // Milestone dots for the RonDesignLab precision ruler (semester start, exams, today, end)
    val rulerMilestones = remember(startMonday, totalDays, semesterProgress, uiState.tasks) {
        buildList {
            add(0.03f to Color(0xFFF59E0B)) // Start
            uiState.tasks.filter { !it.isDone && it.category == TaskCategory.EXAM.name }.take(3).forEach { exam ->
                val due = runCatching { LocalDate.parse(exam.dueDateIso, TimetableEngine.ISO_DATE) }.getOrNull()
                if (due != null) {
                    val d = ChronoUnit.DAYS.between(startMonday, due).toFloat() / totalDays.toFloat()
                    if (d in 0.05f..0.96f) add(d to Color(0xFFEF4444))
                }
            }
            add(semesterProgress.coerceIn(0.05f, 0.95f) to Color(0xFF34D399)) // Current
            add(0.97f to Color(0xFF38BDF8)) // Finish
        }
    }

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

        // 2. Signature RonDesignLab Frosted Glass Folder #1: Semester Key-Date Milestone Ruler
        item {
            GlassFolderCard(
                tabTitle = "关键进度",
                tabSubtitle = if (remainingDays > 0) "距结课放假还有 $remainingDays 天" else "本学期已圆满结课",
                accentGlow = Color(0xFF34D399),
                richTintedStyle = false
            ) {
                PrecisionMilestoneRuler(
                    progress = semesterProgress,
                    currentLabel = "第${uiState.currentWeek}周",
                    leftAnchor = "${startMonday.format(FULL_DATE_CN)} 开学",
                    centerAnchor = "${today.format(FULL_DATE_CN)} 今日",
                    rightAnchor = "${semesterEndDate.format(FULL_DATE_CN)} 结课",
                    milestones = rulerMilestones
                )
            }
        }

        // 3. Signature RonDesignLab Frosted Emerald Glass Folder #2: Stacked Peeking Tabs + Live Course Hero
        item {
            val peekingLabels = remember(activeBlocks, nextOrOngoing) {
                val upcomingNames = activeBlocks
                    .map { it.course.name.take(4) }
                    .distinct()
                    .take(3)
                if (upcomingNames.isNotEmpty()) upcomingNames else listOf("课表", "便签", "伴学")
            }

            TodayEmeraldFolderHero(
                nextOrOngoing = nextOrOngoing,
                now = now,
                isDayOff = todaySchedule.isDayOff,
                totalToday = activeBlocks.size,
                peekingTabs = peekingLabels
            )
        }

        // 4. Compact 2-Column Bento Metric Strip (Tomorrow Early Alert + Study Tasks/Exam Countdown)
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
                                            .background(Color(0xFF10B981).copy(alpha = 0.16f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "进行中",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF10B981)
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
 * Emerald Frosted Acrylic Folder Card with stacked peeking glass tabs and
 * luminous orb solid-to-dotted progress hairline.
 */
@Composable
private fun TodayEmeraldFolderHero(
    nextOrOngoing: Pair<ResolvedCourseBlock, Boolean>?,
    now: LocalTime,
    isDayOff: Boolean,
    totalToday: Int,
    peekingTabs: List<String>
) {
    val ongoing = nextOrOngoing?.second == true
    val tabTitle = when {
        ongoing -> "正在上课"
        nextOrOngoing != null -> "下一节课"
        isDayOff -> "假期日程"
        else -> "今日动态"
    }
    val tabSub = when {
        ongoing -> "实时课堂进度"
        nextOrOngoing != null -> "即将开始"
        totalToday == 0 -> "自由时光"
        else -> "今日 $totalToday 节课已完成"
    }

    GlassFolderCard(
        tabTitle = tabTitle,
        tabSubtitle = tabSub,
        peekingTabs = peekingTabs,
        accentGlow = Color(0xFF34D399),
        richTintedStyle = true
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (nextOrOngoing != null) {
                val block = nextOrOngoing.first
                val startTime = TimetableEngine.parseLocalTime(block.startTime)
                val endTime = TimetableEngine.parseLocalTime(block.endTime)

                val statusBadge = when {
                    ongoing && endTime != null -> {
                        val left = Duration.between(now, endTime).toMinutes().coerceAtLeast(1)
                        "还剩 ${left} 分钟"
                    }
                    !ongoing && startTime != null -> {
                        val mins = Duration.between(now, startTime).toMinutes().coerceAtLeast(1)
                        if (mins >= 60) "${mins / 60}h ${mins % 60}m 后" else "${mins} 分钟后"
                    }
                    else -> "进行中"
                }

                // Course title + right-aligned live status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = block.course.name,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = statusBadge,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.88f),
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }

                // Luminous orb solid-to-dotted progress hairline
                val progress = if (ongoing && startTime != null && endTime != null) {
                    val total = Duration.between(startTime, endTime).toMinutes().coerceAtLeast(1)
                    val elapsed = Duration.between(startTime, now).toMinutes().coerceIn(0, total)
                    elapsed.toFloat() / total.toFloat()
                } else {
                    0.18f
                }
                LuminousOrbProgressLine(progress = progress)

                // Translucent inner glass detail pill (matching the bottom sub-card in reference)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(15.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(0.7.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(15.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color.White.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = block.location.ifBlank { "待定教室" },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (block.course.nextClassMemo.isNotBlank()) {
                                "便签 · ${block.course.nextClassMemo}"
                            } else {
                                block.course.teacher.ifBlank { "第 ${block.startPeriod}-${block.endPeriod} 节" }
                            },
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.20f))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = block.startTime,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            isDayOff -> "假期愉快 · 安心放松"
                            totalToday == 0 -> "今日无排课 · 自由充电"
                            else -> "今日 $totalToday 节课已全部圆满结束"
                        },
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "100%",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.85f),
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }

                LuminousOrbProgressLine(progress = 0.96f)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(0.7.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = when {
                            isDayOff -> "难得的休息日，去做点让自己开心的事吧。"
                            totalToday == 0 -> "慢下来充充电，或者约好友去自习吃顿好的。"
                            else -> "今天辛苦啦，好好放松一下，记得早点休息。"
                        },
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
        tintColor = accent,
        shadowElevation = 5.dp,
        modifier = modifier.height(106.dp)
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
                        if (colors.isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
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
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.8).sp,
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
        shadowElevation = 5.dp,
        modifier = modifier.height(106.dp)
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
                    imageVector = Icons.Rounded.EventNote,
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
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp,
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
                text = if (pendingCount == 0) "目前全部清空 ✨" else "共 $pendingCount 项作业/考试",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
