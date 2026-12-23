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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingke.timetable.data.CourseEntity
import com.qingke.timetable.data.CourseTaskEntity
import com.qingke.timetable.data.TaskCategory
import com.qingke.timetable.domain.TimetableEngine
import com.qingke.timetable.ui.TimetableUiState
import com.qingke.timetable.ui.theme.CoursePalette
import com.qingke.timetable.ui.theme.LocalQingKeColors
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Things 3 inspired course companion screen: homework DDL & exam countdowns linked to courses.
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
    var filterCategory by remember { mutableStateOf<TaskCategory?>(null) }

    val filtered = remember(uiState.tasks, filterCategory) {
        if (filterCategory == null) uiState.tasks
        else uiState.tasks.filter { it.category == filterCategory!!.name }
    }
    val pending = filtered.filter { !it.isDone }
    val completed = filtered.filter { it.isDone }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 114.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "伴学清单",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "待完成 ${pending.size} 项",
                        fontSize = 13.sp,
                        color = colors.textSecondary
                    )
                }
                Surface(
                    onClick = { showEditor = true },
                    shape = RoundedCornerShape(16.dp),
                    color = colors.accentBlue
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("新建", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    }
                }
            }
        }

        // Category filter row
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filterCategory == null,
                    onClick = { filterCategory = null },
                    label = { Text("全部") }
                )
                TaskCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = filterCategory == cat,
                        onClick = { filterCategory = cat },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        // Pinned Exam Countdown spotlight strip
        val upcomingExams = uiState.tasks.filter { !it.isDone && it.category == TaskCategory.EXAM.name }
        if (upcomingExams.isNotEmpty() && (filterCategory == null || filterCategory == TaskCategory.EXAM)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "考试倒计时",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textMuted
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
                                shape = RoundedCornerShape(18.dp),
                                color = if (colors.isDark) Color(0xFF261E16) else Color(0xFFFFFBEB),
                                modifier = Modifier
                                    .width(172.dp)
                                    .border(
                                        0.8.dp,
                                        Color(0xFFF59E0B).copy(alpha = if (colors.isDark) 0.35f else 0.45f),
                                        RoundedCornerShape(18.dp)
                                    )
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        Text(
                                            text = if (daysLeft <= 0) "今天" else "$daysLeft",
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (daysLeft <= 3) Color(0xFFE11D48) else Color(0xFFD97706)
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
                                            color = colors.textMuted
                                        )
                                    }
                                    Text(
                                        text = exam.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            courseName,
                                            exam.note.takeIf { it.isNotBlank() }
                                        ).joinToString(" · ").ifBlank { "考场/时间：${exam.dueTime}" },
                                        fontSize = 11.sp,
                                        color = colors.textSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (pending.isEmpty() && completed.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.cardSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, colors.subtleBorder, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("还没有作业或考试记录", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("点击右上角「新建」添加截止日期与倒计时", fontSize = 12.sp, color = colors.textMuted)
                    }
                }
            }
        }

        if (pending.isNotEmpty()) {
            item {
                Text("进行中", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textMuted)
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
                Text("已完成 (${completed.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textMuted)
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
        else -> colors.accentBlue
    }

    val checkBg by animateColorAsState(
        targetValue = if (task.isDone) colors.accentBlue else Color.Transparent,
        label = "checkBg"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.cardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.subtleBorder, RoundedCornerShape(18.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Things 3 crisp rounded checkbox
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(checkBg)
                    .border(
                        width = 1.8.dp,
                        color = if (task.isDone) colors.accentBlue else colors.textMuted.copy(alpha = 0.55f),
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
                    val catBg = if (category == TaskCategory.EXAM) Color(0xFFFEF3C7) else colors.canvas
                    val catFg = if (category == TaskCategory.EXAM) Color(0xFFB45309) else colors.textSecondary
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
                            Text(c.name, fontSize = 11.sp, color = colors.textSecondary)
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
                    color = badgeColor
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
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (CourseTaskEntity) -> Unit
) {
    val colors = LocalQingKeColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(TaskCategory.HOMEWORK) }
    var selectedCourseId by remember { mutableStateOf(initialCourseId) }
    var dueDate by remember { mutableStateOf(today.plusDays(3).format(TimetableEngine.ISO_DATE)) }
    var dueTime by remember { mutableStateOf("23:59") }
    var note by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.cardSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("新建作业 / 考试倒计时", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("标题 *") },
                placeholder = { Text("例如：高数第三章习题 / 操作系统期末考试") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TaskCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) }
                    )
                }
            }

            if (courses.isNotEmpty()) {
                Text("关联课程（可选）", fontSize = 12.sp, color = colors.textSecondary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedCourseId == null,
                        onClick = { selectedCourseId = null },
                        label = { Text("不关联") }
                    )
                    courses.forEach { c ->
                        FilterChip(
                            selected = selectedCourseId == c.id,
                            onClick = { selectedCourseId = c.id },
                            label = { Text(c.name, fontSize = 12.sp) }
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = { Text("日期 (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f),
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedTextField(
                    value = dueTime,
                    onValueChange = { dueTime = it },
                    label = { Text("时间") },
                    singleLine = true,
                    modifier = Modifier.weight(0.8f),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("备注（提交入口 / 考场教室等）") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            Button(
                onClick = {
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
                },
                enabled = title.isNotBlank(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accentBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("保存", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}
