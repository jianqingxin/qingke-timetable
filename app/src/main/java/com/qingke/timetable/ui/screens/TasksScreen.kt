package com.qingke.timetable.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingke.timetable.data.CourseEntity
import com.qingke.timetable.data.CourseTaskEntity
import com.qingke.timetable.data.TaskCategory
import com.qingke.timetable.domain.TimetableEngine
import com.qingke.timetable.ui.TimetableUiState
import com.qingke.timetable.ui.components.LiquidGlassSurface
import com.qingke.timetable.ui.theme.CoursePalette
import com.qingke.timetable.ui.theme.LocalQingKeColors
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private data class QuickTaskPreset(
    val label: String,
    val defaultTitle: String,
    val category: TaskCategory,
    val daysOffset: Long,
    val accent: Color,
    val icon: ImageVector
)

/**
 * RonDesignLab + Things 3 inspired course companion screen:
 * Bento metric overview, contextual quick-start templates, and borderless task composer.
 */
@Composable
fun TasksScreen(
    uiState: TimetableUiState,
    preselectedCourseForNewTask: CourseEntity?,
    onClearPreselectedCourse: () -> Unit,
    onSaveTask: (CourseTaskEntity) -> Unit,
    onToggleTask: (CourseTaskEntity) -> Unit,
    onDeleteTask: (CourseTaskEntity) -> Unit
) {
    val colors = LocalQingKeColors.current
    val semesterId = uiState.activeSemester?.id ?: return
    val courseById = remember(uiState.courses) { uiState.courses.associateBy { it.id } }

    var showEditor by remember(preselectedCourseForNewTask) {
        mutableStateOf(preselectedCourseForNewTask != null)
    }
    var presetTitle by remember { mutableStateOf("") }
    var presetCategory by remember { mutableStateOf(TaskCategory.HOMEWORK) }
    var presetDaysOffset by remember { mutableStateOf(3L) }
    var filterCategory by remember { mutableStateOf<TaskCategory?>(null) }

    val filtered = remember(uiState.tasks, filterCategory) {
        if (filterCategory == null) uiState.tasks
        else uiState.tasks.filter { it.category == filterCategory!!.name }
    }
    val pending = filtered.filter { !it.isDone }
    val completed = filtered.filter { it.isDone }
    val upcomingExams = remember(uiState.tasks) {
        uiState.tasks.filter { !it.isDone && it.category == TaskCategory.EXAM.name }
    }
    val nearestExamDays = remember(upcomingExams, uiState.today) {
        upcomingExams.mapNotNull { exam ->
            runCatching { LocalDate.parse(exam.dueDateIso, TimetableEngine.ISO_DATE) }.getOrNull()
                ?.let { ChronoUnit.DAYS.between(uiState.today, it).toInt() }
        }.minOrNull()
    }

    val quickPresets = remember(colors.accentCoral) {
        listOf(
            QuickTaskPreset("期末考试倒计时", "期末考试", TaskCategory.EXAM, 14, Color(0xFFD97706), Icons.Rounded.EventNote),
            QuickTaskPreset("实验报告截止", "实验报告提交", TaskCategory.PROJECT, 3, Color(0xFF0E9AA7), Icons.Rounded.Science),
            QuickTaskPreset("课堂小测提醒", "课堂随堂测验", TaskCategory.QUIZ, 2, Color(0xFF7C4DFF), Icons.Rounded.Quiz),
            QuickTaskPreset("课后作业 DDL", "课后习题作业", TaskCategory.HOMEWORK, 3, colors.accentCoral, Icons.Rounded.Assignment)
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 114.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Clean Editorial Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "伴学清单",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = colors.textPrimary
                    )
                    Text(
                        text = if (pending.isEmpty()) "保持专注 · 轻装前行" else "待完成 ${pending.size} 项 · 已完成 ${completed.size} 项",
                        fontSize = 12.sp,
                        color = colors.textSecondary
                    )
                }
                Surface(
                    onClick = {
                        presetTitle = ""
                        presetCategory = TaskCategory.HOMEWORK
                        presetDaysOffset = 3L
                        showEditor = true
                    },
                    shape = RoundedCornerShape(50),
                    color = colors.accentCoral
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("新建", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    }
                }
            }
        }

        // 2. RonDesignLab 2-Column Bento Overview (shown when user has any tasks)
        if (uiState.tasks.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(94.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("待办事项", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textMuted)
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "${uiState.tasks.count { !it.isDone }}",
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-1.0).sp,
                                    color = colors.textPrimary,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "项进行中",
                                    fontSize = 11.5.sp,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                            }
                        }
                    }

                    val examTint = if (nearestExamDays != null) Color(0xFFF59E0B) else null
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        tintColor = examTint,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(94.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "最近考试",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (nearestExamDays != null) Color(0xFFD97706) else colors.textMuted
                            )
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = when {
                                        nearestExamDays == null -> "暂无"
                                        nearestExamDays <= 0 -> "今天"
                                        else -> "$nearestExamDays"
                                    },
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-1.0).sp,
                                    color = if (nearestExamDays != null && nearestExamDays <= 3) Color(0xFFE11D48) else colors.textPrimary,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                                if (nearestExamDays != null && nearestExamDays > 0) {
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "天后",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFD97706),
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Sleek Matte Segmented Category Filter Row (replaces raw Material FilterChips)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(15.dp))
                    .background(colors.cardSurface.copy(alpha = if (colors.isDark) 0.72f else 0.85f))
                    .border(0.8.dp, colors.subtleBorder, RoundedCornerShape(15.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val allOptions = remember { listOf<TaskCategory?>(null) + TaskCategory.entries }
                allOptions.forEach { cat ->
                    val selected = filterCategory == cat
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(32.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (selected) colors.textPrimary else Color.Transparent)
                            .clickable { filterCategory = cat },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (cat) {
                                null -> "全部"
                                TaskCategory.PROJECT -> "实验"
                                else -> cat.label
                            },
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) colors.canvas else colors.textSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // 4. Pinned Exam Countdown spotlight strip
        if (upcomingExams.isNotEmpty() && (filterCategory == null || filterCategory == TaskCategory.EXAM)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "考试倒计时",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textMuted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        upcomingExams.forEach { exam ->
                            val due = runCatching { LocalDate.parse(exam.dueDateIso, TimetableEngine.ISO_DATE) }.getOrNull()
                            val daysLeft = due?.let { ChronoUnit.DAYS.between(uiState.today, it).toInt() } ?: 0
                            val courseName = exam.courseId?.let { courseById[it]?.name }
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (colors.isDark) Color(0xFF221B14) else Color(0xFFFFFBEB),
                                modifier = Modifier
                                    .width(172.dp)
                                    .border(
                                        0.8.dp,
                                        Color(0xFFF59E0B).copy(alpha = if (colors.isDark) 0.35f else 0.42f),
                                        RoundedCornerShape(20.dp)
                                    )
                            ) {
                                Column(
                                    modifier = Modifier.padding(13.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        Text(
                                            text = if (daysLeft <= 0) "今天" else "$daysLeft",
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.8).sp,
                                            color = if (daysLeft <= 3) Color(0xFFE11D48) else Color(0xFFD97706),
                                            style = TextStyle(fontFeatureSettings = "tnum")
                                        )
                                        if (daysLeft > 0) {
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = "天",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFFD97706),
                                                modifier = Modifier.padding(bottom = 3.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.weight(1f))
                                        Text(
                                            text = exam.dueDateIso.substring(5),
                                            fontSize = 11.sp,
                                            color = colors.textMuted,
                                            style = TextStyle(fontFeatureSettings = "tnum")
                                        )
                                    }
                                    Text(
                                        text = exam.title,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            courseName,
                                            exam.note.takeIf { it.isNotBlank() }
                                        ).joinToString(" · ").ifBlank { "时间：${exam.dueTime}" },
                                        fontSize = 11.sp,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. RonDesignLab Sotto / GoodNotes Contextual Quick-Start Empty State
        if (pending.isEmpty() && completed.isEmpty()) {
            item {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 5.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentCoral.copy(alpha = if (colors.isDark) 0.20f else 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Assignment,
                                    contentDescription = null,
                                    tint = colors.accentCoral,
                                    modifier = Modifier.size(23.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "伴学清单准备就绪",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "轻点下方常用模板，1 秒建好截止日期与考试倒计时",
                                fontSize = 12.sp,
                                color = colors.textSecondary
                            )
                        }

                        // 2×2 tactile quick-start template Bento grid
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            quickPresets.chunked(2).forEach { rowPresets ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowPresets.forEach { preset ->
                                        Surface(
                                            onClick = {
                                                presetTitle = preset.defaultTitle
                                                presetCategory = preset.category
                                                presetDaysOffset = preset.daysOffset
                                                showEditor = true
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            color = colors.canvas,
                                            modifier = Modifier
                                                .weight(1f)
                                                .border(0.8.dp, colors.subtleBorder, RoundedCornerShape(16.dp))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .background(preset.accent.copy(alpha = if (colors.isDark) 0.22f else 0.12f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = preset.icon,
                                                        contentDescription = null,
                                                        tint = preset.accent,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                                Text(
                                                    text = preset.label,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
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
        }

        if (pending.isNotEmpty()) {
            item {
                Text(
                    text = "进行中",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textMuted,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            items(pending, key = { it.id }) { task ->
                TaskCardItem(
                    task = task,
                    course = task.courseId?.let { courseById[it] },
                    today = uiState.today,
                    onToggle = { onToggleTask(task) },
                    onDelete = { onDeleteTask(task) }
                )
            }
        }

        if (completed.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "已完成 (${completed.size})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textMuted,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            items(completed, key = { it.id }) { task ->
                TaskCardItem(
                    task = task,
                    course = task.courseId?.let { courseById[it] },
                    today = uiState.today,
                    onToggle = { onToggleTask(task) },
                    onDelete = { onDeleteTask(task) }
                )
            }
        }
    }

    if (showEditor) {
        TaskEditorSheet(
            semesterId = semesterId,
            courses = uiState.courses,
            initialCourseId = preselectedCourseForNewTask?.id,
            initialTitle = presetTitle,
            initialCategory = presetCategory,
            initialDaysOffset = presetDaysOffset,
            today = uiState.today,
            onDismiss = {
                showEditor = false
                onClearPreselectedCourse()
            },
            onSave = { task ->
                onSaveTask(task)
                showEditor = false
                onClearPreselectedCourse()
            }
        )
    }
}

@Composable
private fun TaskCardItem(
    task: CourseTaskEntity,
    course: CourseEntity?,
    today: LocalDate,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalQingKeColors.current
    val category = runCatching { TaskCategory.valueOf(task.category) }.getOrDefault(TaskCategory.HOMEWORK)
    val dueDate = runCatching { LocalDate.parse(task.dueDateIso, TimetableEngine.ISO_DATE) }.getOrNull()
    val daysLeft = dueDate?.let { ChronoUnit.DAYS.between(today, it).toInt() }

    val countdownText = when {
        task.isDone -> "已完成"
        daysLeft == null -> task.dueDateIso
        daysLeft < 0 -> "已逾期 ${-daysLeft} 天"
        daysLeft == 0 -> "今天 ${task.dueTime}"
        daysLeft == 1 -> "明天截止"
        else -> "$daysLeft 天后"
    }
    val badgeColor = when {
        task.isDone -> colors.textMuted
        daysLeft != null && daysLeft <= 1 -> Color(0xFFE11D48)
        category == TaskCategory.EXAM -> Color(0xFFD97706)
        else -> colors.accentCoral
    }

    val checkBg by animateColorAsState(
        targetValue = if (task.isDone) colors.accentCoral else Color.Transparent,
        label = "checkBg"
    )

    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(checkBg)
                    .border(
                        width = 1.6.dp,
                        color = if (task.isDone) colors.accentCoral else colors.textMuted.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .clickable(onClick = onToggle),
                contentAlignment = Alignment.Center
            ) {
                if (task.isDone) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = task.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (task.isDone) colors.textMuted else colors.textPrimary,
                    textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val catBg = if (category == TaskCategory.EXAM) {
                        Color(0xFFF59E0B).copy(alpha = if (colors.isDark) 0.22f else 0.14f)
                    } else {
                        colors.canvas
                    }
                    val catFg = if (category == TaskCategory.EXAM) {
                        if (colors.isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                    } else {
                        colors.textSecondary
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(catBg)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(category.label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = catFg)
                    }
                    course?.let { c ->
                        val sw = CoursePalette.swatchAt(c.colorIndex)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (colors.isDark) sw.darkAccent else sw.lightAccent)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(c.name, fontSize = 11.sp, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (task.note.isNotBlank()) {
                    Text(task.note, fontSize = 12.sp, color = colors.textMuted)
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = countdownText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "删除",
                        tint = colors.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskEditorSheet(
    semesterId: Long,
    courses: List<CourseEntity>,
    initialCourseId: Long?,
    initialTitle: String,
    initialCategory: TaskCategory,
    initialDaysOffset: Long,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (CourseTaskEntity) -> Unit
) {
    val colors = LocalQingKeColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf(initialTitle) }
    var category by remember { mutableStateOf(initialCategory) }
    var selectedCourseId by remember { mutableStateOf(initialCourseId) }
    var dueDate by remember { mutableStateOf(today.plusDays(initialDaysOffset).format(TimetableEngine.ISO_DATE)) }
    var dueTime by remember { mutableStateOf(if (initialCategory == TaskCategory.EXAM) "09:00" else "23:59") }
    var note by remember { mutableStateOf("") }

    val canSave = title.isNotBlank()

    fun commitSave() {
        if (!canSave) return
        val normalizedDate = runCatching { LocalDate.parse(dueDate.trim(), TimetableEngine.ISO_DATE) }
            .getOrDefault(today.plusDays(3))
            .format(TimetableEngine.ISO_DATE)
        onSave(
            CourseTaskEntity(
                semesterId = semesterId,
                courseId = selectedCourseId,
                title = title.trim(),
                category = category.name,
                dueDateIso = normalizedDate,
                dueTime = dueTime.trim().ifBlank { "23:59" },
                note = note.trim()
            )
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.canvas,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.subtleBorder)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            // Pinned top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("取消", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = colors.textSecondary)
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text("新建伴学待办", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                }
                Surface(
                    onClick = { commitSave() },
                    enabled = canSave,
                    shape = RoundedCornerShape(50),
                    color = if (canSave) colors.accentCoral else colors.subtleBorder
                ) {
                    Text(
                        text = "保存",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (canSave) Color.White else colors.textMuted,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Symmetrical 4-column category segmented bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.cardSurface)
                        .border(0.8.dp, colors.subtleBorder, RoundedCornerShape(14.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    TaskCategory.entries.forEach { cat ->
                        val active = category == cat
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) colors.accentCoral else Color.Transparent)
                                .clickable { category = cat },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat.label,
                                fontSize = 12.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color.White else colors.textSecondary
                            )
                        }
                    }
                }

                // Grouped borderless inset form card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.cardSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.8.dp, colors.subtleBorder, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        TaskInlineField(
                            label = "标题",
                            value = title,
                            onValueChange = { title = it },
                            placeholder = "例如：高数习题 / 操作系统期末考",
                            accentColor = colors.accentCoral,
                            boldValue = true
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 16.dp),
                            thickness = 0.6.dp,
                            color = colors.subtleBorder.copy(alpha = 0.75f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1.35f)) {
                                TaskInlineField(
                                    label = "日期",
                                    value = dueDate,
                                    onValueChange = { dueDate = it },
                                    placeholder = "YYYY-MM-DD",
                                    accentColor = colors.accentCoral,
                                    tabularDigits = true
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(0.6.dp)
                                    .height(22.dp)
                                    .background(colors.subtleBorder)
                            )
                            Box(modifier = Modifier.weight(0.85f)) {
                                TaskInlineField(
                                    label = "时间",
                                    value = dueTime,
                                    onValueChange = { dueTime = it },
                                    placeholder = "23:59",
                                    accentColor = colors.accentCoral,
                                    tabularDigits = true
                                )
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 16.dp),
                            thickness = 0.6.dp,
                            color = colors.subtleBorder.copy(alpha = 0.75f)
                        )
                        TaskInlineField(
                            label = "备注",
                            value = note,
                            onValueChange = { note = it },
                            placeholder = "提交平台 / 考场教室 / 重点范围（选填）",
                            accentColor = colors.accentCoral
                        )
                    }
                }

                // Quick date shortcut pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "明天" to 1L,
                        "3天后" to 3L,
                        "下周" to 7L,
                        "2周后" to 14L
                    ).forEach { (label, days) ->
                        val targetIso = today.plusDays(days).format(TimetableEngine.ISO_DATE)
                        val selected = dueDate == targetIso
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) colors.todayHighlight else colors.cardSurface)
                                .border(
                                    0.8.dp,
                                    if (selected) colors.accentCoral.copy(alpha = 0.55f) else colors.subtleBorder,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { dueDate = targetIso },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) colors.accentCoral else colors.textSecondary
                            )
                        }
                    }
                }

                if (courses.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "关联课程（可选）",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textMuted,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CourseTagPill(
                                label = "不关联",
                                dotColor = null,
                                selected = selectedCourseId == null,
                                onClick = { selectedCourseId = null }
                            )
                            courses.forEach { c ->
                                val sw = CoursePalette.swatchAt(c.colorIndex)
                                CourseTagPill(
                                    label = c.name,
                                    dotColor = if (colors.isDark) sw.darkAccent else sw.lightAccent,
                                    selected = selectedCourseId == c.id,
                                    onClick = { selectedCourseId = c.id }
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = { commitSave() },
                    enabled = canSave,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentCoral,
                        disabledContainerColor = colors.subtleBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = "保存待办",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (canSave) Color.White else colors.textMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskInlineField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    accentColor: Color,
    boldValue: Boolean = false,
    tabularDigits: Boolean = false
) {
    val colors = LocalQingKeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = colors.textMuted,
            modifier = Modifier.width(34.dp)
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                fontSize = if (boldValue) 15.sp else 14.sp,
                fontWeight = if (boldValue) FontWeight.SemiBold else FontWeight.Medium,
                color = colors.textPrimary,
                fontFeatureSettings = if (tabularDigits) "tnum" else null
            ),
            cursorBrush = SolidColor(accentColor),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontSize = 13.sp,
                            color = colors.textMuted.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    inner()
                }
            }
        )
    }
}

@Composable
private fun CourseTagPill(
    label: String,
    dotColor: Color?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalQingKeColors.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) colors.todayHighlight else colors.cardSurface)
            .border(
                width = if (selected) 1.dp else 0.8.dp,
                color = if (selected) colors.accentCoral.copy(alpha = 0.6f) else colors.subtleBorder,
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) colors.accentCoral else colors.textSecondary,
            maxLines = 1
        )
    }
}
