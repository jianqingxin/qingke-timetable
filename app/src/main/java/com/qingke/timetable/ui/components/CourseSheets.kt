package com.qingke.timetable.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingke.timetable.data.CourseEntity
import com.qingke.timetable.data.CourseSessionEntity
import com.qingke.timetable.data.CourseTaskEntity
import com.qingke.timetable.data.SessionDraft
import com.qingke.timetable.domain.PeriodCluster
import com.qingke.timetable.domain.ResolvedCourseBlock
import com.qingke.timetable.domain.TimetableEngine
import com.qingke.timetable.ui.theme.CoursePalette
import com.qingke.timetable.ui.theme.LocalQingKeColors
import java.time.LocalDate

/**
 * Course Detail BottomSheet inspired by Apple Calendar shots/1589 & Amie bottom sheets.
 * Supports conflict-slot switching, one-tap single-session cancel/move, attendance tracking,
 * and linked course tasks.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailSheet(
    cluster: PeriodCluster,
    allCourseTasks: List<CourseTaskEntity>,
    onDismiss: () -> Unit,
    onEditCourse: (CourseEntity) -> Unit,
    onDeleteCourse: (CourseEntity) -> Unit,
    onRecordAttendance: (CourseEntity, Boolean) -> Unit,
    onCancelSingleSession: (dateIso: String, sessionId: Long) -> Unit,
    onMoveSingleSession: (dateIso: String, sessionId: Long, newLocation: String, newStart: Int, newEnd: Int) -> Unit,
    onSaveNextClassMemo: (CourseEntity, String) -> Unit,
    onAddTaskForCourse: (CourseEntity) -> Unit
) {
    val colors = LocalQingKeColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedIdx by remember { mutableIntStateOf(0) }
    val block: ResolvedCourseBlock = cluster.blocks.getOrElse(selectedIdx) { cluster.primaryBlock }
    val swatch = CoursePalette.swatchAt(block.course.colorIndex)
    val accentColor = if (colors.isDark) swatch.darkAccent else swatch.lightAccent
    val bgTint = if (colors.isDark) swatch.darkBg else swatch.lightBg

    var showTempMovePanel by remember { mutableStateOf(false) }
    var tempLocation by remember(block) { mutableStateOf(block.location) }
    var tempStart by remember(block) { mutableIntStateOf(block.startPeriod) }
    var tempEnd by remember(block) { mutableIntStateOf(block.endPeriod) }
    var memoInput by remember(block.course.id, block.course.nextClassMemo) {
        mutableStateOf(block.course.nextClassMemo)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.cardSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            // If overlapping courses exist in this slot, display sleek pill switcher
            if (cluster.blocks.size > 1) {
                Text(
                    text = "该时段有 ${cluster.blocks.size} 门课程重叠",
                    fontSize = 12.sp,
                    color = colors.accentCoral,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    cluster.blocks.forEachIndexed { idx, item ->
                        FilterChip(
                            selected = idx == selectedIdx,
                            onClick = {
                                selectedIdx = idx
                                showTempMovePanel = false
                            },
                            label = {
                                val suffix = if (!item.isActiveThisWeek) "（非本周）" else ""
                                Text("${item.course.name}$suffix", fontSize = 12.sp)
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Header badge + Course title
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = block.course.name,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    onDismiss()
                    onEditCourse(block.course)
                }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "编辑课程", tint = colors.textSecondary)
                }
                IconButton(onClick = {
                    onDeleteCourse(block.course)
                    onDismiss()
                }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除课程", tint = colors.accentCoral)
                }
            }

            // Status badges
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                InfoTagPill(
                    text = "${TimetableEngine.dayOfWeekShortLabel(block.date.dayOfWeek.value)} · ${block.date.format(TimetableEngine.ISO_DATE)}",
                    bg = bgTint,
                    fg = accentColor
                )
                if (block.course.credits > 0f) {
                    InfoTagPill(
                        text = "${block.course.credits} 学分",
                        bg = colors.canvas,
                        fg = colors.textSecondary
                    )
                }
                if (block.isCanceled) {
                    InfoTagPill(text = "本日已停课", bg = Color(0xFFFFE4E6), fg = Color(0xFFE11D48))
                } else if (block.isTemporarilyMoved) {
                    InfoTagPill(text = "临时调课生效", bg = Color(0xFFFEF3C7), fg = Color(0xFFD97706))
                } else if (!block.isActiveThisWeek) {
                    InfoTagPill(text = "非本周课程", bg = colors.canvas, fg = colors.textMuted)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Core info card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.canvas,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DetailRow(
                        icon = Icons.Rounded.Schedule,
                        label = "时间",
                        value = buildString {
                            append("第 ${block.startPeriod}-${block.endPeriod} 节（${block.startTime} – ${block.endTime}）")
                            block.matchedVenueLabel?.let { append(" · ${it}作息") }
                        }
                    )
                    DetailRow(
                        icon = Icons.Rounded.LocationOn,
                        label = "教室",
                        value = block.location.ifBlank { "未填写教室" }
                    )
                    DetailRow(
                        icon = Icons.Rounded.Person,
                        label = "教师",
                        value = block.course.teacher.ifBlank { "未填写教师" }
                    )
                    DetailRow(
                        icon = Icons.Rounded.SwapHoriz,
                        label = "周次",
                        value = TimetableEngine.formatWeeksCompact(
                            TimetableEngine.parseWeeksCsv(block.session.weeksCsv)
                        )
                    )
                    if (block.course.note.isNotBlank()) {
                        HorizontalDivider(color = colors.subtleBorder)
                        Text(
                            text = "备注：${block.course.note}",
                            fontSize = 13.sp,
                            color = colors.textSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Next-class sticky memo (automatically surfaces on Live Pill, Today card & Pre-class notification)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (colors.isDark) Color(0xFF231F16) else Color(0xFFFFFBEB),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        0.8.dp,
                        Color(0xFFF59E0B).copy(alpha = if (colors.isDark) 0.35f else 0.40f),
                        RoundedCornerShape(18.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "随堂小便签（下节课自动冒出来提醒）",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (colors.isDark) Color(0xFFFCD34D) else Color(0xFFB45309),
                            modifier = Modifier.weight(1f)
                        )
                        if (block.course.nextClassMemo.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    memoInput = ""
                                    onSaveNextClassMemo(block.course, "")
                                }
                            ) {
                                Text("清除", fontSize = 11.sp, color = Color(0xFFD97706))
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("带实验报告", "随堂小测", "老师点名", "带笔记本电脑", "交纸质作业").forEach { preset ->
                            Surface(
                                onClick = {
                                    memoInput = preset
                                    onSaveNextClassMemo(block.course, preset)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = colors.cardSurface
                            ) {
                                Text(
                                    text = preset,
                                    fontSize = 11.sp,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = memoInput,
                            onValueChange = { memoInput = it },
                            placeholder = { Text("例如：下周带游标卡尺 / 复习第三章", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Button(
                            onClick = { onSaveNextClassMemo(block.course, memoInput) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706))
                        ) {
                            Text("保存", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Attendance & Single-date override quick controls
            Text(
                text = "单次调课与考勤（不影响其他周次）",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textMuted
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showTempMovePanel = !showTempMovePanel },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("临时换教室", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        onCancelSingleSession(block.date.format(TimetableEngine.ISO_DATE), block.session.id)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.EventBusy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("仅本日停课", fontSize = 12.sp)
                }
            }

            if (showTempMovePanel) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.canvas,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = tempLocation,
                            onValueChange = { tempLocation = it },
                            label = { Text("本日临时教室") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = tempStart.toString(),
                                onValueChange = { v -> v.toIntOrNull()?.let { tempStart = it.coerceIn(1, 12) } },
                                label = { Text("开始节次") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = tempEnd.toString(),
                                onValueChange = { v -> v.toIntOrNull()?.let { tempEnd = it.coerceIn(tempStart, 12) } },
                                label = { Text("结束节次") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Button(
                            onClick = {
                                onMoveSingleSession(
                                    block.date.format(TimetableEngine.ISO_DATE),
                                    block.session.id,
                                    tempLocation,
                                    tempStart,
                                    tempEnd.coerceAtLeast(tempStart)
                                )
                                onDismiss()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("应用本日临时调整")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Attendance bar
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.canvas,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("出勤记录", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                        Text(
                            "已签到 ${block.course.attendedCount} 次 · 缺勤 ${block.course.absentCount} 次",
                            fontSize = 12.sp,
                            color = colors.textSecondary
                        )
                    }
                    TextButton(onClick = { onRecordAttendance(block.course, true) }) {
                        Text("+1 签到", color = Color(0xFF25A85C), fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = { onRecordAttendance(block.course, false) }) {
                        Text("+1 缺勤", color = colors.accentCoral, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Linked tasks for this course
            val linkedTasks = allCourseTasks.filter { it.courseId == block.course.id }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "课程伴学任务 (${linkedTasks.size})",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    onDismiss()
                    onAddTaskForCourse(block.course)
                }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text("添加作业/考试")
                }
            }
            if (linkedTasks.isEmpty()) {
                Text(
                    text = "暂无关联的作业或考试倒计时",
                    fontSize = 12.sp,
                    color = colors.textMuted
                )
            } else {
                linkedTasks.take(3).forEach { task ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (task.isDone) "✓ ${task.title}" else "• ${task.title}",
                            fontSize = 13.sp,
                            color = if (task.isDone) colors.textMuted else colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = task.dueDateIso,
                            fontSize = 11.sp,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoTagPill(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(text = text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = fg)
    }
}

@Composable
private fun DetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    val colors = LocalQingKeColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(17.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(label, fontSize = 13.sp, color = colors.textMuted, modifier = Modifier.width(42.dp))
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
    }
}

/**
 * Full Course + Multi-Session Editor Sheet with interactive week-chip selector
 * and Amie-style tactile color swatch picker (21ar/open-ui shots/0324).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseEditorSheet(
    existingCourse: CourseEntity?,
    existingSessions: List<CourseSessionEntity>,
    totalWeeks: Int,
    defaultDayOfWeek: Int = 1,
    defaultStartPeriod: Int = 1,
    onDismiss: () -> Unit,
    onSave: (
        existing: CourseEntity?,
        name: String,
        teacher: String,
        credits: Float,
        colorIndex: Int,
        note: String,
        sessions: List<SessionDraft>
    ) -> Unit
) {
    val colors = LocalQingKeColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf(existingCourse?.name ?: "") }
    var teacher by remember { mutableStateOf(existingCourse?.teacher ?: "") }
    var creditsText by remember { mutableStateOf((existingCourse?.credits ?: 2.0f).toString()) }
    var colorIndex by remember { mutableIntStateOf(existingCourse?.colorIndex ?: 0) }
    var note by remember { mutableStateOf(existingCourse?.note ?: "") }

    val sessionDrafts = remember {
        mutableStateListOf<SessionDraft>().apply {
            if (existingSessions.isNotEmpty()) {
                existingSessions.forEach { s ->
                    add(
                        SessionDraft(
                            dayOfWeek = s.dayOfWeek,
                            startPeriod = s.startPeriod,
                            endPeriod = s.endPeriod,
                            location = s.location,
                            weeks = TimetableEngine.parseWeeksCsv(s.weeksCsv)
                        )
                    )
                }
            } else {
                add(
                    SessionDraft(
                        dayOfWeek = defaultDayOfWeek,
                        startPeriod = defaultStartPeriod,
                        endPeriod = (defaultStartPeriod + 1).coerceAtMost(12),
                        location = "",
                        weeks = (1..minOf(16, totalWeeks)).toList()
                    )
                )
            }
        }
    }

    val activeSwatch = CoursePalette.swatchAt(colorIndex)
    val activeAccent by animateColorAsState(
        targetValue = if (colors.isDark) activeSwatch.darkAccent else activeSwatch.lightAccent,
        label = "editorAccent"
    )
    val activeBg by animateColorAsState(
        targetValue = if (colors.isDark) activeSwatch.darkBg else activeSwatch.lightBg,
        label = "editorBg"
    )
    val activeText by animateColorAsState(
        targetValue = if (colors.isDark) activeSwatch.darkText else activeSwatch.lightText,
        label = "editorText"
    )
    val canSave = name.isNotBlank()

    fun commitSave() {
        if (!canSave) return
        val credits = creditsText.toFloatOrNull() ?: 2.0f
        onSave(existingCourse, name.trim(), teacher.trim(), credits, colorIndex, note.trim(), sessionDrafts.toList())
        onDismiss()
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
            // Pinned iOS Calendar × Linear top bar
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
                    Text(
                        text = "取消",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textSecondary
                    )
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (existingCourse == null) "添加课程" else "编辑课程",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        letterSpacing = (-0.2).sp
                    )
                }

                Surface(
                    onClick = { commitSave() },
                    enabled = canSave,
                    shape = RoundedCornerShape(50),
                    color = if (canSave) activeAccent else colors.subtleBorder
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

            // Scrollable grouped inset form body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Live Morandi course card preview
                val firstDraft = sessionDrafts.firstOrNull()
                val previewSubtitle = buildString {
                    if (firstDraft != null) {
                        append(TimetableEngine.dayOfWeekShortLabel(firstDraft.dayOfWeek))
                        append(" · 第${firstDraft.startPeriod}-${firstDraft.endPeriod}节")
                        if (firstDraft.location.isNotBlank()) {
                            append(" · ${firstDraft.location.trim()}")
                        }
                    }
                    if (teacher.isNotBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append(teacher.trim())
                    }
                    if (isEmpty()) append("设置时段与教室后实时预览")
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(activeBg)
                        .border(
                            width = 1.dp,
                            color = activeAccent.copy(alpha = if (colors.isDark) 0.30f else 0.18f),
                            shape = RoundedCornerShape(18.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(36.dp)
                            .clip(CircleShape)
                            .background(activeAccent)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = name.ifBlank { "课程名称预览" },
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (name.isBlank()) activeText.copy(alpha = 0.5f) else activeText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(activeAccent.copy(alpha = if (colors.isDark) 0.24f else 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = activeSwatch.name,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = activeText
                                )
                            }
                        }
                        Text(
                            text = previewSubtitle,
                            fontSize = 12.sp,
                            color = activeText.copy(alpha = 0.76f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 2. Grouped inset basic-info card (borderless BasicTextField rows)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.cardSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.8.dp, colors.subtleBorder, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        EditorInlineRow(
                            label = "课程",
                            value = name,
                            onValueChange = { name = it },
                            placeholder = "输入课程名称（必填）",
                            accentColor = activeAccent,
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
                                EditorInlineRow(
                                    label = "教师",
                                    value = teacher,
                                    onValueChange = { teacher = it },
                                    placeholder = "选填",
                                    accentColor = activeAccent
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(0.6.dp)
                                    .height(22.dp)
                                    .background(colors.subtleBorder.copy(alpha = 0.85f))
                            )
                            Box(modifier = Modifier.weight(0.85f)) {
                                EditorInlineRow(
                                    label = "学分",
                                    value = creditsText,
                                    onValueChange = { creditsText = it },
                                    placeholder = "2.0",
                                    accentColor = activeAccent,
                                    keyboardType = KeyboardType.Decimal,
                                    tabularDigits = true
                                )
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(start = 16.dp),
                            thickness = 0.6.dp,
                            color = colors.subtleBorder.copy(alpha = 0.75f)
                        )

                        EditorInlineRow(
                            label = "备注",
                            value = note,
                            onValueChange = { note = it },
                            placeholder = "考核方式 / 课本 / 微信群（选填）",
                            accentColor = activeAccent,
                            singleLine = false,
                            maxLines = 2
                        )
                    }
                }

                // 3. Tactile 2×5 Morandi color palette card (zero clipping, soft halo)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.cardSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.8.dp, colors.subtleBorder, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "卡片配色",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.textMuted,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = activeSwatch.name,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = activeAccent
                            )
                        }

                        CoursePalette.swatches.chunked(5).forEachIndexed { rowIdx, rowSwatches ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                rowSwatches.forEachIndexed { colIdx, swatch ->
                                    val idx = rowIdx * 5 + colIdx
                                    val selected = idx == colorIndex
                                    val swatchColor = if (colors.isDark) swatch.darkAccent else swatch.lightAccent
                                    val scale by animateFloatAsState(
                                        targetValue = if (selected) 1.08f else 1f,
                                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                        label = "swatchScale"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) swatchColor.copy(alpha = 0.20f) else Color.Transparent
                                            )
                                            .clickable { colorIndex = idx },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .scale(scale)
                                                .clip(CircleShape)
                                                .background(swatchColor)
                                                .then(
                                                    if (selected) {
                                                        Modifier.border(2.dp, Color.White, CircleShape)
                                                    } else {
                                                        Modifier
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = swatch.name,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Sessions section header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "上课时段",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.cardSurface)
                            .border(0.8.dp, colors.subtleBorder, RoundedCornerShape(50))
                            .padding(horizontal = 7.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "${sessionDrafts.size}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textMuted
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Surface(
                        onClick = {
                            sessionDrafts.add(
                                SessionDraft(
                                    dayOfWeek = ((sessionDrafts.lastOrNull()?.dayOfWeek ?: 1) % 7) + 1,
                                    startPeriod = 1,
                                    endPeriod = 2,
                                    location = sessionDrafts.firstOrNull()?.location ?: "",
                                    weeks = (1..minOf(16, totalWeeks)).toList()
                                )
                            )
                        },
                        shape = RoundedCornerShape(50),
                        color = activeAccent.copy(alpha = 0.12f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = activeAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "添加时段",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = activeAccent
                            )
                        }
                    }
                }

                // 5. Session editor cards
                val dayLabels = remember { listOf("一", "二", "三", "四", "五", "六", "日") }
                val fullWeeks = remember(totalWeeks) { (1..totalWeeks).toList() }
                val std16Weeks = remember(totalWeeks) { (1..minOf(16, totalWeeks)).toList() }
                val oddWeeks = remember(totalWeeks) { (1..totalWeeks step 2).toList() }
                val evenWeeks = remember(totalWeeks) { (2..totalWeeks step 2).toList() }

                sessionDrafts.forEachIndexed { index, draft ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = colors.cardSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.8.dp, colors.subtleBorder, RoundedCornerShape(20.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(15.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Card header
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(activeAccent)
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = "时段 ${index + 1}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${TimetableEngine.dayOfWeekShortLabel(draft.dayOfWeek)} · ${draft.startPeriod}-${draft.endPeriod}节 · ${draft.weeks.size}周",
                                    fontSize = 11.sp,
                                    color = colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (sessionDrafts.size > 1) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { sessionDrafts.removeAt(index) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "移除时段",
                                            tint = colors.textMuted,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }

                            // 7-column symmetrical weekday segmented bar (zero horizontal cutoff)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.canvas)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                dayLabels.forEachIndexed { dowIdx, dayChar ->
                                    val dow = dowIdx + 1
                                    val selected = draft.dayOfWeek == dow
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(34.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(if (selected) activeAccent else Color.Transparent)
                                            .clickable {
                                                sessionDrafts[index] = draft.copy(dayOfWeek = dow)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = dayChar,
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) Color.White else colors.textSecondary
                                        )
                                    }
                                }
                            }

                            // Tactile period range steppers (no cramped number OutlinedTextField)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PeriodStepperCapsule(
                                    label = "开始",
                                    period = draft.startPeriod,
                                    canDecrement = draft.startPeriod > 1,
                                    canIncrement = draft.startPeriod < 12,
                                    onDecrement = {
                                        val next = (draft.startPeriod - 1).coerceAtLeast(1)
                                        sessionDrafts[index] = draft.copy(startPeriod = next)
                                    },
                                    onIncrement = {
                                        val next = (draft.startPeriod + 1).coerceAtMost(12)
                                        sessionDrafts[index] = draft.copy(
                                            startPeriod = next,
                                            endPeriod = maxOf(next, draft.endPeriod)
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                PeriodStepperCapsule(
                                    label = "结束",
                                    period = draft.endPeriod,
                                    canDecrement = draft.endPeriod > draft.startPeriod,
                                    canIncrement = draft.endPeriod < 12,
                                    onDecrement = {
                                        val next = (draft.endPeriod - 1).coerceAtLeast(draft.startPeriod)
                                        sessionDrafts[index] = draft.copy(endPeriod = next)
                                    },
                                    onIncrement = {
                                        val next = (draft.endPeriod + 1).coerceAtMost(12)
                                        sessionDrafts[index] = draft.copy(endPeriod = next)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Clean borderless classroom bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.canvas)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = activeAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                BasicTextField(
                                    value = draft.location,
                                    onValueChange = { loc ->
                                        sessionDrafts[index] = draft.copy(location = loc)
                                    },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.textPrimary
                                    ),
                                    cursorBrush = SolidColor(activeAccent),
                                    modifier = Modifier.weight(1f),
                                    decorationBox = { innerTextField ->
                                        Box(contentAlignment = Alignment.CenterStart) {
                                            if (draft.location.isEmpty()) {
                                                Text(
                                                    text = "上课教室（如：实训楼302）",
                                                    fontSize = 13.sp,
                                                    color = colors.textMuted
                                                )
                                            }
                                            innerTextField()
                                        }
                                    }
                                )
                            }

                            // Symmetrical 5-pill quick week presets (zero horizontal cutoff)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                WeekPresetPill(
                                    label = "全周",
                                    selected = draft.weeks == fullWeeks,
                                    activeBg = activeBg,
                                    activeText = activeText,
                                    activeAccent = activeAccent,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    sessionDrafts[index] = draft.copy(weeks = fullWeeks)
                                }
                                WeekPresetPill(
                                    label = "1-16",
                                    selected = draft.weeks == std16Weeks && totalWeeks != 16,
                                    activeBg = activeBg,
                                    activeText = activeText,
                                    activeAccent = activeAccent,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    sessionDrafts[index] = draft.copy(weeks = std16Weeks)
                                }
                                WeekPresetPill(
                                    label = "单周",
                                    selected = draft.weeks == oddWeeks,
                                    activeBg = activeBg,
                                    activeText = activeText,
                                    activeAccent = activeAccent,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    sessionDrafts[index] = draft.copy(weeks = oddWeeks)
                                }
                                WeekPresetPill(
                                    label = "双周",
                                    selected = draft.weeks == evenWeeks,
                                    activeBg = activeBg,
                                    activeText = activeText,
                                    activeAccent = activeAccent,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    sessionDrafts[index] = draft.copy(weeks = evenWeeks)
                                }
                                WeekPresetPill(
                                    label = "清空",
                                    selected = false,
                                    activeBg = activeBg,
                                    activeText = activeText,
                                    activeAccent = activeAccent,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    sessionDrafts[index] = draft.copy(weeks = emptyList())
                                }
                            }

                            // Symmetrical 5-column week number grid (soft Morandi tint, zero harsh black)
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                (1..totalWeeks).chunked(5).forEach { weekRow ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        weekRow.forEach { w ->
                                            val selected = w in draft.weeks
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(34.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (selected) activeBg else colors.canvas)
                                                    .border(
                                                        width = if (selected) 1.2.dp else 0.8.dp,
                                                        color = if (selected) {
                                                            activeAccent.copy(alpha = if (colors.isDark) 0.72f else 0.55f)
                                                        } else {
                                                            colors.subtleBorder
                                                        },
                                                        shape = RoundedCornerShape(10.dp)
                                                    )
                                                    .clickable {
                                                        val updated = if (selected) {
                                                            draft.weeks - w
                                                        } else {
                                                            (draft.weeks + w).sorted()
                                                        }
                                                        sessionDrafts[index] = draft.copy(weeks = updated)
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "$w",
                                                    fontSize = 12.sp,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (selected) activeText else colors.textMuted,
                                                    style = TextStyle(fontFeatureSettings = "tnum")
                                                )
                                            }
                                        }
                                        repeat(5 - weekRow.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 6. Primary bottom CTA synced to selected course swatch
                Button(
                    onClick = { commitSave() },
                    enabled = canSave,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = activeAccent,
                        disabledContainerColor = colors.subtleBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = if (existingCourse == null) "保存并加入课表" else "保存修改",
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
private fun EditorInlineRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    accentColor: Color,
    boldValue: Boolean = false,
    singleLine: Boolean = true,
    maxLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    tabularDigits: Boolean = false
) {
    val colors = LocalQingKeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = colors.textMuted,
            modifier = Modifier
                .width(34.dp)
                .padding(top = if (singleLine) 0.dp else 1.dp)
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            maxLines = maxLines,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = TextStyle(
                fontSize = if (boldValue) 15.sp else 14.sp,
                fontWeight = if (boldValue) FontWeight.SemiBold else FontWeight.Medium,
                color = colors.textPrimary,
                fontFeatureSettings = if (tabularDigits) "tnum" else null
            ),
            cursorBrush = SolidColor(accentColor),
            modifier = Modifier.weight(1f),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontSize = if (boldValue) 14.sp else 13.sp,
                            color = colors.textMuted.copy(alpha = 0.72f),
                            maxLines = maxLines,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    innerTextField()
                }
            }
        )
    }
}

@Composable
private fun PeriodStepperCapsule(
    label: String,
    period: Int,
    canDecrement: Boolean,
    canIncrement: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalQingKeColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.canvas)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(colors.cardSurface)
                .border(0.8.dp, colors.subtleBorder, CircleShape)
                .clickable(enabled = canDecrement, onClick = onDecrement),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Remove,
                contentDescription = "减少",
                tint = if (canDecrement) colors.textPrimary else colors.textMuted.copy(alpha = 0.35f),
                modifier = Modifier.size(14.dp)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textMuted
            )
            Text(
                text = "第 $period 节",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(colors.cardSurface)
                .border(0.8.dp, colors.subtleBorder, CircleShape)
                .clickable(enabled = canIncrement, onClick = onIncrement),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "增加",
                tint = if (canIncrement) colors.textPrimary else colors.textMuted.copy(alpha = 0.35f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun WeekPresetPill(
    label: String,
    selected: Boolean,
    activeBg: Color,
    activeText: Color,
    activeAccent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalQingKeColors.current
    Box(
        modifier = modifier
            .height(30.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) activeBg else colors.canvas)
            .border(
                width = 0.8.dp,
                color = if (selected) activeAccent.copy(alpha = 0.45f) else colors.subtleBorder,
                shape = RoundedCornerShape(9.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) activeText else colors.textSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Holiday Day-Swap & Day-Off BottomSheet:
 * Solves the #1 domestic university pain point ("国庆调休：本周日按周三课表上课").
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverrideEditorSheet(
    defaultDate: LocalDate,
    onDismiss: () -> Unit,
    onAddDaySwap: (dateIso: String, mappedDayOfWeek: Int, note: String) -> Unit,
    onAddDayOff: (dateIso: String, note: String) -> Unit
) {
    val colors = LocalQingKeColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var modeIsSwap by remember { mutableStateOf(true) }
    var dateText by remember { mutableStateOf(defaultDate.format(TimetableEngine.ISO_DATE)) }
    var mappedDow by remember { mutableIntStateOf(3) }
    var note by remember { mutableStateOf("") }
    val dayLabels = remember { listOf("一", "二", "三", "四", "五", "六", "日") }

    fun commitOverride() {
        val parsedDate = runCatching { LocalDate.parse(dateText.trim(), TimetableEngine.ISO_DATE) }
            .getOrDefault(defaultDate)
        val normalizedIso = parsedDate.format(TimetableEngine.ISO_DATE)
        if (modeIsSwap) {
            onAddDaySwap(normalizedIso, mappedDow, note.trim())
        } else {
            onAddDayOff(normalizedIso, note.trim())
        }
        onDismiss()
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
                    Text("法定调休与放假", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                }
                Surface(
                    onClick = { commitOverride() },
                    shape = RoundedCornerShape(50),
                    color = colors.accentCoral
                ) {
                    Text(
                        text = "生效",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "仅对指定日期生效，绝不破坏每周规律，桌面小组件与 .ics 自动同步。",
                    fontSize = 12.sp,
                    color = colors.textMuted,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                // Symmetrical 2-segment mode toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.cardSurface)
                        .border(0.8.dp, colors.subtleBorder, RoundedCornerShape(14.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    listOf(true to "整日调休（按周X上课）", false to "整日放假停课").forEach { (isSwap, label) ->
                        val active = modeIsSwap == isSwap
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (active) colors.accentCoral else Color.Transparent)
                                .clickable { modeIsSwap = isSwap },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color.White else colors.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Grouped borderless date & note card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.cardSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.8.dp, colors.subtleBorder, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        EditorInlineRow(
                            label = "日期",
                            value = dateText,
                            onValueChange = { dateText = it },
                            placeholder = "YYYY-MM-DD",
                            accentColor = colors.accentCoral,
                            boldValue = true,
                            tabularDigits = true
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 16.dp),
                            thickness = 0.6.dp,
                            color = colors.subtleBorder.copy(alpha = 0.75f)
                        )
                        EditorInlineRow(
                            label = "说明",
                            value = note,
                            onValueChange = { note = it },
                            placeholder = if (modeIsSwap) "如：国庆补课（选填）" else "如：清明节放假（选填）",
                            accentColor = colors.accentCoral
                        )
                    }
                }

                // Quick date shortcut pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val nextSat = defaultDate.plusDays(((6 - defaultDate.dayOfWeek.value + 7) % 7).toLong())
                    val nextSun = defaultDate.plusDays(((7 - defaultDate.dayOfWeek.value + 7) % 7).toLong())
                    listOf(
                        "今天" to defaultDate,
                        "明天" to defaultDate.plusDays(1),
                        "本周六" to nextSat,
                        "本周日" to nextSun
                    ).forEach { (label, d) ->
                        val iso = d.format(TimetableEngine.ISO_DATE)
                        val selected = dateText == iso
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
                                .clickable { dateText = iso },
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

                if (modeIsSwap) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = colors.cardSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.8.dp, colors.subtleBorder, RoundedCornerShape(20.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "当天按星期几的课表执行？",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textSecondary
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.canvas)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                dayLabels.forEachIndexed { idx, ch ->
                                    val dow = idx + 1
                                    val selected = mappedDow == dow
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(34.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(if (selected) colors.accentCoral else Color.Transparent)
                                            .clickable { mappedDow = dow },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = ch,
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) Color.White else colors.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = { commitOverride() },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentCoral),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("确认生效", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Symmetrical 5-column Week Picker Sheet (Amie shots/0326 style) with clean borderless
 * glass pills and a subtle coral indicator dot for the current week.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeekPickerSheet(
    totalWeeks: Int,
    currentWeek: Int,
    selectedWeek: Int,
    onSelectWeek: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQingKeColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val rows = remember(totalWeeks) { (1..totalWeeks).chunked(5) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.cardSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .navigationBarsPadding()
                .padding(bottom = 26.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "切换周次",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (selectedWeek != currentWeek) {
                    Surface(
                        onClick = {
                            onSelectWeek(currentWeek)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = colors.todayHighlight
                    ) {
                        Text(
                            text = "回到本周 · 第${currentWeek}周",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.accentCoral,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                } else {
                    Text(
                        text = "当前第 $currentWeek 周",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textMuted
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { rowWeeks ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowWeeks.forEach { w ->
                            val isSelected = w == selectedWeek
                            val isCurrent = w == currentWeek
                            val bg = when {
                                isSelected -> colors.textPrimary
                                isCurrent -> colors.todayHighlight
                                else -> if (colors.isDark) Color(0xFF2B2732) else Color(0xFFF3F4F8)
                            }
                            val borderMod = if (isCurrent && !isSelected) {
                                Modifier.border(
                                    1.2.dp,
                                    colors.accentCoral.copy(alpha = 0.45f),
                                    RoundedCornerShape(14.dp)
                                )
                            } else Modifier

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(bg)
                                    .then(borderMod)
                                    .clickable {
                                        onSelectWeek(w)
                                        onDismiss()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "第${w}周",
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected || isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        color = when {
                                            isSelected -> colors.canvas
                                            isCurrent -> colors.accentCoral
                                            else -> colors.textPrimary
                                        }
                                    )
                                    if (isCurrent) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) colors.accentCoral else colors.accentCoral)
                                        )
                                    }
                                }
                            }
                        }
                        // Pad trailing row evenly so widths stay aligned
                        repeat(5 - rowWeeks.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
