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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingke.timetable.domain.PeriodCluster
import com.qingke.timetable.domain.ResolvedCourseBlock
import com.qingke.timetable.domain.TimetableEngine
import com.qingke.timetable.ui.TimetableUiState
import com.qingke.timetable.ui.components.LiquidGlassSurface
import com.qingke.timetable.ui.theme.CoursePalette
import com.qingke.timetable.ui.theme.LocalQingKeColors
import java.time.Duration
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

    // Semester progress & holiday countdown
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 114.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header with Friend Radar & Override quick buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${today.format(FULL_DATE_CN)} · ${TimetableEngine.dayOfWeekShortLabel(today.dayOfWeek.value)}",
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "${semester.name} · 第 ${uiState.currentWeek} 周 · 共 ${activeBlocks.size} 节课",
                        fontSize = 12.5.sp,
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

        // Sleek Semester Progress & Holiday Countdown bar
        item {
            LiquidGlassSurface(
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "学期进度 · 第 ${uiState.currentWeek}/${semester.totalWeeks} 周",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (remainingDays > 0) "距结课放假还有 $remainingDays 天" else "本学期已结课 🎉",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.accentCoral,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(colors.subtleBorder.copy(alpha = 0.6f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(semesterProgress.coerceAtLeast(0.02f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(colors.accentCoral, colors.accentBlue)
                                    )
                                )
                        )
                    }
                }
            }
        }

        todaySchedule.bannerMessage?.let { msg ->
            item {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    tintColor = Color(0xFFF59E0B),
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = msg,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (colors.isDark) Color(0xFFFCD34D) else Color(0xFF92400E)
                        )
                    }
                }
            }
        }

        // Hero Next/Ongoing Class OR Warm Finished / Day-Off Ritual Card
        item {
            TodayHeroGlassCard(
                nextOrOngoing = nextOrOngoing,
                now = now,
                isDayOff = todaySchedule.isDayOff,
                totalToday = activeBlocks.size
            )
        }

        // Warm Tomorrow Preview Card (shown in the evening or whenever today's classes are finished / free day)
        if (nextOrOngoing == null || now.hour >= 19) {
            item {
                TomorrowEarlyPreviewCard(
                    tomorrowActive = tomorrowActive,
                    isTomorrowDayOff = tomorrowSchedule.isDayOff
                )
            }
        }

        if (todaySchedule.blocks.isEmpty()) {
            item {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.WbSunny,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (todaySchedule.isDayOff) "今天放假停课 · 好好放松" else "今天是无课日 · 慢下来享受自由时光",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "可以点右上角「好友」看看谁也没课，约个饭或去图书馆自习",
                            fontSize = 12.5.sp,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        } else {
            item {
                Text(
                    text = "今日时间线",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textMuted
                )
            }

            items(todaySchedule.clusters, key = { "${it.startPeriod}_${it.primaryBlock.session.id}" }) { cluster ->
                val block = cluster.primaryBlock
                val swatch = CoursePalette.swatchAt(block.course.colorIndex)
                val accent = if (colors.isDark) swatch.darkAccent else swatch.lightAccent
                val tint = if (colors.isDark) swatch.darkBg else swatch.lightBg

                LiquidGlassSurface(
                    onClick = { onClickCluster(cluster) },
                    shape = RoundedCornerShape(22.dp),
                    tintColor = accent,
                    shadowElevation = 5.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.width(56.dp),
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
                            Spacer(modifier = Modifier.height(4.dp))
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
                                    color = accent
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .height(54.dp)
                                .clip(CircleShape)
                                .background(if (block.isCanceled) colors.textMuted else accent)
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = block.course.name,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (block.isCanceled) colors.textMuted else colors.textPrimary,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (cluster.hasConflict) {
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
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                                        Text(block.location, fontSize = 12.sp, color = colors.textSecondary)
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
                                        Text(block.course.teacher, fontSize = 12.sp, color = colors.textSecondary)
                                    }
                                }
                            }
                            if (block.course.nextClassMemo.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFFF59E0B).copy(alpha = if (colors.isDark) 0.22f else 0.14f))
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
                            Surface(
                                onClick = { onQuickCheckIn(block) },
                                shape = CircleShape,
                                color = tint,
                                modifier = Modifier.size(36.dp)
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

@Composable
private fun TomorrowEarlyPreviewCard(
    tomorrowActive: List<ResolvedCourseBlock>,
    isTomorrowDayOff: Boolean
) {
    val colors = LocalQingKeColors.current
    val first = tomorrowActive.minByOrNull { it.startPeriod }
    val hasEarly = !isTomorrowDayOff && first != null && first.startPeriod <= 2
    val tint = if (hasEarly) Color(0xFFF59E0B) else Color(0xFF22C55E)

    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        tintColor = tint,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = if (colors.isDark) 0.24f else 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Bedtime,
                    contentDescription = null,
                    tint = if (hasEarly) Color(0xFFD97706) else Color(0xFF16A34A),
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        isTomorrowDayOff || first == null -> "明早无课 · 安心多睡一会儿"
                        hasEarly -> "明早有早八 · ${first.startTime}《${first.course.name}》"
                        else -> "明早无早八 · 首节 ${first.startTime}"
                    },
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = when {
                        isTomorrowDayOff || first == null -> "明天全天无排课，今晚可以安心早点休息"
                        hasEarly -> "${first.location.ifBlank { "教室待定" }} · 明天共 ${tomorrowActive.size} 节课，记得定好闹钟哦"
                        else -> "《${first.course.name}》· ${first.location.ifBlank { "教室待定" }}，明天共 ${tomorrowActive.size} 节课"
                    },
                    fontSize = 11.5.sp,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun TodayHeroGlassCard(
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
        Column(modifier = Modifier.padding(18.dp)) {
            if (nextOrOngoing != null) {
                val (block, ongoing) = nextOrOngoing
                val startTime = TimetableEngine.parseLocalTime(block.startTime)
                val endTime = TimetableEngine.parseLocalTime(block.endTime)

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (ongoing) Color(0xFF10B981) else colors.accentCoral)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (ongoing) "正在上课" else "下一节课",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (!ongoing && startTime != null) {
                        val mins = Duration.between(now, startTime).toMinutes().coerceAtLeast(1)
                        val countdown = if (mins >= 60) "${mins / 60}小时${mins % 60}分钟后" else "${mins}分钟后"
                        Text(
                            text = countdown,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.accentCoral
                        )
                    } else if (ongoing && endTime != null) {
                        val leftMins = Duration.between(now, endTime).toMinutes().coerceAtLeast(1)
                        Text(
                            text = "还有 ${leftMins} 分钟下课",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF10B981)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = block.course.name,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${block.startTime}–${block.endTime}  ·  ${block.location.ifBlank { "待定教室" }}",
                    fontSize = 13.sp,
                    color = colors.textSecondary
                )

                if (block.course.nextClassMemo.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFF59E0B).copy(alpha = if (colors.isDark) 0.22f else 0.14f))
                            .border(0.6.dp, Color(0xFFF59E0B).copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "随堂便签：${block.course.nextClassMemo}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (colors.isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                        )
                    }
                }

                if (ongoing && startTime != null && endTime != null) {
                    val totalMins = Duration.between(startTime, endTime).toMinutes().coerceAtLeast(1)
                    val elapsed = Duration.between(startTime, now).toMinutes().coerceIn(0, totalMins)
                    val progress = (elapsed.toFloat() / totalMins.toFloat()).coerceIn(0f, 1f)
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(colors.subtleBorder.copy(alpha = 0.6f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(Color(0xFF10B981))
                        )
                    }
                }
            } else {
                Text(
                    text = when {
                        isDayOff -> "假期愉快 ✨"
                        totalToday == 0 -> "今日无课 · 自由安排"
                        else -> "今日 $totalToday 节课已全部圆满结束"
                    },
                    fontSize = 18.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = when {
                        isDayOff -> "难得的休息日，去做点让自己开心的事吧。"
                        totalToday == 0 -> "慢下来充充电，或者约上朋友吃顿好吃的。"
                        else -> "今天辛苦啦，好好放松一下，记得早点休息。"
                    },
                    fontSize = 13.sp,
                    color = colors.textSecondary
                )
            }
        }
    }
}
