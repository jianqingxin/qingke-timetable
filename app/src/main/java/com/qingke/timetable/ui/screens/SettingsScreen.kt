package com.qingke.timetable.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingke.timetable.data.BackdropStyle
import com.qingke.timetable.data.OverrideType
import com.qingke.timetable.data.ScheduleOverrideEntity
import com.qingke.timetable.data.ThemeMode
import com.qingke.timetable.data.TimeSlotEntity
import com.qingke.timetable.data.VenueTimeRuleEntity
import com.qingke.timetable.domain.TimetableEngine
import com.qingke.timetable.ui.TimetableUiState
import com.qingke.timetable.ui.components.LiquidGlassSurface
import com.qingke.timetable.ui.theme.LocalQingKeColors
import java.time.LocalDate

@Composable
fun SettingsScreen(
    uiState: TimetableUiState,
    onOpenImportHub: () -> Unit,
    onOpenFriendRadar: () -> Unit,
    onOpenOverrideSheet: () -> Unit,
    onDeleteOverride: (ScheduleOverrideEntity) -> Unit,
    onAddVenueTimeRule: (label: String, keywords: String, period: Int, start: String, end: String, note: String) -> Unit,
    onDeleteVenueTimeRule: (VenueTimeRuleEntity) -> Unit,
    onClearAllCourses: () -> Unit,
    onUpdateSemester: (name: String, startMondayIso: String, totalWeeks: Int) -> Unit,
    onCreateSemester: (name: String, startMondayIso: String, totalWeeks: Int) -> Unit,
    onSwitchSemester: (Long) -> Unit,
    onUpdateTimeSlot: (TimeSlotEntity, String, String) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetBackdropStyle: (BackdropStyle) -> Unit,
    onPickCustomWallpaper: (Uri) -> Unit,
    onSetWallpaperBlur: (Float) -> Unit,
    onSetGlassIntensity: (Float) -> Unit,
    onSetGyroSpecularEnabled: (Boolean) -> Unit,
    onSetShowWeekends: (Boolean) -> Unit,
    onSetShowNonCurrentWeek: (Boolean) -> Unit,
    onSetReminderConfig: (Boolean, Int) -> Unit,
    onSetEveningPreviewConfig: (Boolean, Int, Int) -> Unit,
    onSetOngoingCapsuleEnabled: (Boolean) -> Unit,
    onExportIcs: () -> Unit
) {
    val colors = LocalQingKeColors.current
    val semester = uiState.activeSemester ?: return

    var semName by remember(semester) { mutableStateOf(semester.name) }
    var semStart by remember(semester) { mutableStateOf(semester.startMondayIso) }
    var semWeeks by remember(semester) { mutableStateOf(semester.totalWeeks.toString()) }

    // Collapsible sections keep the Linear settings hierarchy calm and scannable
    var expandSemester by remember { mutableStateOf(false) }
    var showNewSemesterForm by remember { mutableStateOf(false) }
    var newSemName by remember { mutableStateOf("") }
    var expandTimeSlots by remember { mutableStateOf(false) }
    var expandVenueRules by remember { mutableStateOf(false) }
    var expandOverrides by remember { mutableStateOf(false) }
    var showAddVenueForm by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    var venueLabel by remember { mutableStateOf("2教") }
    var venueKeywords by remember { mutableStateOf("2教,2号教学楼") }
    var venuePeriod by remember { mutableStateOf("3") }
    var venueStart by remember { mutableStateOf("10:30") }
    var venueEnd by remember { mutableStateOf("11:15") }

    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickCustomWallpaper(uri)
    }

    val totalCredits = remember(uiState.courses) { uiState.courses.sumOf { it.credits.toDouble() } }
    val expandAnim = expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)) + fadeIn()
    val collapseAnim = shrinkVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)) + fadeOut()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 114.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Minimal Linear Page Header + Active Semester Badge
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "设置",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.todayHighlight)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "${semester.name} · 第${uiState.currentWeek}周",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accentCoral,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Linear Tabular Overview Strip with vertical hairlines
        item {
            LiquidGlassSurface(
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatCell(label = "课程数", value = "${uiState.courses.size}", modifier = Modifier.weight(1f))
                    VerticalHairline()
                    StatCell(label = "周时段", value = "${uiState.sessions.size}", modifier = Modifier.weight(1f))
                    VerticalHairline()
                    StatCell(label = "总学分", value = "%.1f".format(totalCredits), modifier = Modifier.weight(1f))
                    VerticalHairline()
                    StatCell(label = "好友", value = "${uiState.friends.size}", modifier = Modifier.weight(1f))
                }
            }
        }

        // Section 1: Appearance & Liquid Glass
        item {
            SettingsGroupSection(eyebrow = "外观与液态玻璃") {
                // Full-width symmetrical 3-segment Theme Mode selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(if (colors.isDark) Color(0xFF1F2028) else Color(0xFFECEEF4))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val active = uiState.settings.themeMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) colors.cardSurface else Color.Transparent)
                                .clickable { onSetThemeMode(mode) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) colors.textPrimary else colors.textSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                InsetDivider()

                // Backdrop swatches
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "背景材质",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "更换壁纸",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.accentCoral,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    wallpaperPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        BackdropStyle.entries.forEach { style ->
                            val selected = uiState.settings.backdropStyle == style
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(
                                        if (selected) colors.textPrimary
                                        else if (colors.isDark) Color(0xFF23242C) else Color(0xFFF0F2F7)
                                    )
                                    .clickable {
                                        if (style == BackdropStyle.CUSTOM_PHOTO && uiState.settings.customWallpaperPath.isBlank()) {
                                            wallpaperPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        } else {
                                            onSetBackdropStyle(style)
                                        }
                                    }
                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = style.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) colors.canvas else colors.textSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    // Sliders
                    AnimatedVisibility(visible = uiState.settings.backdropStyle == BackdropStyle.CUSTOM_PHOTO, enter = expandAnim, exit = collapseAnim) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("壁纸模糊", fontSize = 12.sp, color = colors.textSecondary, modifier = Modifier.width(64.dp))
                            Slider(
                                value = uiState.settings.wallpaperBlurDp,
                                onValueChange = onSetWallpaperBlur,
                                valueRange = 0f..32f,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${uiState.settings.wallpaperBlurDp.toInt()}dp",
                                fontSize = 11.5.sp,
                                color = colors.textMuted,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                modifier = Modifier.width(34.dp)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("玻璃质感", fontSize = 12.sp, color = colors.textSecondary, modifier = Modifier.width(64.dp))
                        Slider(
                            value = uiState.settings.glassIntensity,
                            onValueChange = onSetGlassIntensity,
                            valueRange = 0.35f..1.0f,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${(uiState.settings.glassIntensity * 100).toInt()}%",
                            fontSize = 11.5.sp,
                            color = colors.textMuted,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            modifier = Modifier.width(34.dp)
                        )
                    }
                }

                InsetDivider()
                SettingsToggleRow(
                    title = "陀螺仪微倾流光",
                    subtitle = "晃动手机时微幅折射玻璃高光",
                    checked = uiState.settings.gyroSpecularEnabled,
                    onCheckedChange = onSetGyroSpecularEnabled
                )
                InsetDivider()
                SettingsToggleRow(
                    title = "显示周六与周日",
                    subtitle = "关闭后仅展示周一至周五，列宽更舒展",
                    checked = uiState.settings.showWeekends,
                    onCheckedChange = onSetShowWeekends
                )
                InsetDivider()
                SettingsToggleRow(
                    title = "淡显非本周课程",
                    subtitle = "半透明占位提示其他周次的课程",
                    checked = uiState.settings.showNonCurrentWeekCourses,
                    onCheckedChange = onSetShowNonCurrentWeek
                )
            }
        }

        // Section 2: Warm Reminders & Notification Capsule
        item {
            SettingsGroupSection(eyebrow = "暖心提醒与胶囊") {
                Column {
                    SettingsToggleRow(
                        title = "课前通知提醒",
                        subtitle = "按当日实际课表与分场地时间提前推送，附带随堂便签",
                        checked = uiState.settings.reminderEnabled,
                        onCheckedChange = { onSetReminderConfig(it, uiState.settings.reminderMinutesBefore) },
                        leadingIcon = Icons.Rounded.NotificationsActive,
                        leadingTint = colors.accentCoral
                    )
                    AnimatedVisibility(visible = uiState.settings.reminderEnabled, enter = expandAnim, exit = collapseAnim) {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(5, 10, 15, 20, 30).forEach { mins ->
                                FilterChip(
                                    selected = uiState.settings.reminderMinutesBefore == mins,
                                    onClick = { onSetReminderConfig(true, mins) },
                                    label = { Text("提前 ${mins} 分钟", fontSize = 11.5.sp) }
                                )
                            }
                        }
                    }
                }

                InsetDivider()

                Column {
                    SettingsToggleRow(
                        title = "睡前早八预警 / 安心赖床",
                        subtitle = "每晚轻柔提醒明天早八教室，或告知明早无早八可安心多睡",
                        checked = uiState.settings.eveningPreviewEnabled,
                        onCheckedChange = {
                            onSetEveningPreviewConfig(
                                it,
                                uiState.settings.eveningPreviewHour,
                                uiState.settings.eveningPreviewMinute
                            )
                        },
                        leadingIcon = Icons.Rounded.Bedtime,
                        leadingTint = Color(0xFFF59E0B)
                    )
                    AnimatedVisibility(visible = uiState.settings.eveningPreviewEnabled, enter = expandAnim, exit = collapseAnim) {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(21 to 30, 22 to 0, 22 to 30, 23 to 0).forEach { (h, m) ->
                                val selected = uiState.settings.eveningPreviewHour == h &&
                                    uiState.settings.eveningPreviewMinute == m
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSetEveningPreviewConfig(true, h, m) },
                                    label = { Text("%02d:%02d".format(h, m), fontSize = 11.5.sp) }
                                )
                            }
                        }
                    }
                }

                InsetDivider()

                SettingsToggleRow(
                    title = "灵动岛 / 流体云实时胶囊",
                    subtitle = "适配安卓 16 / 17 Live Updates 与 ColorOS 16 / 17 流体云，顶部胶囊+锁屏实时显示上课进度与教室",
                    checked = uiState.settings.ongoingCapsuleEnabled,
                    onCheckedChange = onSetOngoingCapsuleEnabled,
                    leadingIcon = Icons.Rounded.PushPin,
                    leadingTint = Color(0xFF10B981)
                )
                AnimatedVisibility(visible = uiState.settings.ongoingCapsuleEnabled, enter = expandAnim, exit = collapseAnim) {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                com.qingke.timetable.notification.ReminderScheduler.openLiveIslandPermissionSettings(context)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("去系统开启「流体云 / 实时更新」显示权限", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Section 2.5: 1-Tap Desktop Widgets (Solves ColorOS Widget Picker discovery!)
        item {
            val context = androidx.compose.ui.platform.LocalContext.current
            SettingsGroupSection(eyebrow = "桌面小卡片（一键添加到桌面）") {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val ok = com.qingke.timetable.widget.TimetableWidgetProvider.requestPinWidget(context, compact2x2 = false)
                                android.widget.Toast.makeText(
                                    context,
                                    if (ok) "请在系统弹窗中点击「添加」" else "请在桌面「卡片中心」最底部「插件」中添加",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accentCoral),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("添加 4×2 今日卡片", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = {
                                val ok = com.qingke.timetable.widget.TimetableWidgetProvider.requestPinWidget(context, compact2x2 = true)
                                android.widget.Toast.makeText(
                                    context,
                                    if (ok) "请在系统弹窗中点击「添加」" else "请在桌面「卡片中心」最底部「插件」中添加",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("添加 2×2 下节课", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                    }
                    Text(
                        text = "OPPO / 一加 ColorOS 提示：除了一键添加，也可以在桌面「卡片中心」滑到最底部的「插件」里找到「轻刻课表」。",
                        fontSize = 11.sp,
                        color = colors.textMuted
                    )
                }
            }
        }

        // Section 3: Semester, Bell Schedule, Venue Rules & Overrides (all crisp collapsible rows!)
        item {
            SettingsGroupSection(eyebrow = "课表与作息配置") {
                // 3.1 Semester & Start Date
                CollapsibleSettingsRow(
                    icon = Icons.Rounded.CalendarMonth,
                    iconTint = colors.accentBlue,
                    title = "学期与开学日期",
                    summary = "${semester.startMondayIso} · ${semester.totalWeeks}周",
                    expanded = expandSemester,
                    onToggle = { expandSemester = !expandSemester }
                )
                AnimatedVisibility(visible = expandSemester, enter = expandAnim, exit = collapseAnim) {
                    Column(
                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (uiState.semesters.size > 1) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                uiState.semesters.forEach { sem ->
                                    FilterChip(
                                        selected = sem.id == semester.id,
                                        onClick = { onSwitchSemester(sem.id) },
                                        label = { Text(sem.name, fontSize = 12.sp) }
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = semName,
                            onValueChange = { semName = it },
                            label = { Text("当前学期名称") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = semStart,
                                onValueChange = { semStart = it },
                                label = { Text("第一周周一") },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = semWeeks,
                                onValueChange = { semWeeks = it },
                                label = { Text("总周数") },
                                singleLine = true,
                                modifier = Modifier.weight(0.7f),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { showNewSemesterForm = !showNewSemesterForm }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("新建学期", fontSize = 12.sp)
                            }
                            Button(
                                onClick = {
                                    val parsed = runCatching { LocalDate.parse(semStart.trim(), TimetableEngine.ISO_DATE) }
                                        .getOrElse { TimetableEngine.parseStartMonday(semester) }
                                    val monday = TimetableEngine.mondayOfWeek(parsed)
                                    onUpdateSemester(
                                        semName,
                                        monday.format(TimetableEngine.ISO_DATE),
                                        semWeeks.toIntOrNull() ?: semester.totalWeeks
                                    )
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) { Text("保存学期", fontSize = 12.sp) }
                        }
                        AnimatedVisibility(visible = showNewSemesterForm, enter = expandAnim, exit = collapseAnim) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newSemName,
                                    onValueChange = { newSemName = it },
                                    placeholder = { Text("例如：2027 春季学期") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                Button(
                                    onClick = {
                                        if (newSemName.isNotBlank()) {
                                            onCreateSemester(
                                                newSemName.trim(),
                                                TimetableEngine.mondayOfWeek(LocalDate.now()).format(TimetableEngine.ISO_DATE),
                                                20
                                            )
                                            newSemName = ""
                                            showNewSemesterForm = false
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text("创建", fontSize = 12.sp) }
                            }
                        }
                    }
                }

                InsetDivider()

                // 3.2 Time Slots Editor
                CollapsibleSettingsRow(
                    icon = Icons.Rounded.Schedule,
                    iconTint = Color(0xFF0E9AA7),
                    title = "自定义作息时间表",
                    summary = "第 1–${uiState.timeSlots.size} 节",
                    expanded = expandTimeSlots,
                    onToggle = { expandTimeSlots = !expandTimeSlots }
                )
                AnimatedVisibility(visible = expandTimeSlots, enter = expandAnim, exit = collapseAnim) {
                    Column(
                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.timeSlots.forEach { slot ->
                            TimeSlotRowEditor(slot = slot, onSave = onUpdateTimeSlot)
                        }
                    }
                }

                InsetDivider()

                // 3.3 Multi-Venue Time Rules
                CollapsibleSettingsRow(
                    icon = Icons.Rounded.LocationCity,
                    iconTint = Color(0xFF7C4DFF),
                    title = "分教学楼 / 场地特殊作息",
                    summary = "${uiState.venueTimeRules.size} 条规则",
                    expanded = expandVenueRules,
                    onToggle = { expandVenueRules = !expandVenueRules }
                )
                AnimatedVisibility(visible = expandVenueRules, enter = expandAnim, exit = collapseAnim) {
                    Column(
                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "同节次不同教学楼/操场时间不同时，按教室词自动匹配",
                                fontSize = 11.5.sp,
                                color = colors.textMuted,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { showAddVenueForm = !showAddVenueForm }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                Text(if (showAddVenueForm) "收起" else "新增", fontSize = 12.sp)
                            }
                        }
                        AnimatedVisibility(visible = showAddVenueForm, enter = expandAnim, exit = collapseAnim) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = venueLabel,
                                        onValueChange = { venueLabel = it },
                                        label = { Text("场地名") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    OutlinedTextField(
                                        value = venueKeywords,
                                        onValueChange = { venueKeywords = it },
                                        label = { Text("匹配词") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.4f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = venuePeriod,
                                        onValueChange = { venuePeriod = it },
                                        label = { Text("节次") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.65f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    OutlinedTextField(
                                        value = venueStart,
                                        onValueChange = { venueStart = it },
                                        label = { Text("开始") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    OutlinedTextField(
                                        value = venueEnd,
                                        onValueChange = { venueEnd = it },
                                        label = { Text("结束") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                }
                                Button(
                                    onClick = {
                                        onAddVenueTimeRule(
                                            venueLabel,
                                            venueKeywords,
                                            venuePeriod.toIntOrNull() ?: 3,
                                            venueStart,
                                            venueEnd,
                                            ""
                                        )
                                        showAddVenueForm = false
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.align(Alignment.End)
                                ) { Text("保存场地规则", fontSize = 12.sp) }
                            }
                        }
                        if (uiState.venueTimeRules.isEmpty()) {
                            Text("可在「导入 → 作息照片」一键套用多场地作息模板", fontSize = 12.sp, color = colors.textMuted)
                        } else {
                            uiState.venueTimeRules.forEach { rule ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${rule.venueLabel} · 第${rule.periodIndex}节  ${rule.startTime}–${rule.endTime}",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            "匹配：${rule.locationKeywords}" + if (rule.note.isNotBlank()) " · ${rule.note}" else "",
                                            fontSize = 11.sp,
                                            color = colors.textMuted
                                        )
                                    }
                                    IconButton(onClick = { onDeleteVenueTimeRule(rule) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除", tint = colors.accentCoral, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                InsetDivider()

                // 3.4 Statutory Overrides
                CollapsibleSettingsRow(
                    icon = Icons.Rounded.SwapHoriz,
                    iconTint = Color(0xFFF59E0B),
                    title = "法定调休与临时变动",
                    summary = "${uiState.overrides.size} 条记录",
                    expanded = expandOverrides,
                    onToggle = { expandOverrides = !expandOverrides }
                )
                AnimatedVisibility(visible = expandOverrides, enter = expandAnim, exit = collapseAnim) {
                    Column(
                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("整日调休、放假及单次停课/换教室记录", fontSize = 11.5.sp, color = colors.textMuted, modifier = Modifier.weight(1f))
                            TextButton(onClick = onOpenOverrideSheet) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                Text("新增", fontSize = 12.sp)
                            }
                        }
                        if (uiState.overrides.isEmpty()) {
                            Text("当前学期暂无调休记录", fontSize = 12.sp, color = colors.textMuted)
                        } else {
                            uiState.overrides.forEach { ov ->
                                val desc = when (ov.type) {
                                    OverrideType.DAY_SWAP.name -> "按${TimetableEngine.dayOfWeekShortLabel(ov.mappedDayOfWeek ?: 1)}课表执行"
                                    OverrideType.DAY_OFF.name -> "整日放假停课"
                                    OverrideType.SESSION_CANCEL.name -> "单节课停课"
                                    OverrideType.SESSION_MOVE.name -> "临时换教室：${ov.newLocation.orEmpty()} (${ov.newStartPeriod}-${ov.newEndPeriod}节)"
                                    else -> ov.type
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${ov.dateIso} · $desc", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                        if (ov.note.isNotBlank()) Text(ov.note, fontSize = 11.sp, color = colors.textMuted)
                                    }
                                    IconButton(onClick = { onDeleteOverride(ov) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "撤销", tint = colors.accentCoral, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 4: Social, Import & System Ecosystem
        item {
            SettingsGroupSection(eyebrow = "好友与导入导出") {
                SettingsActionRow(
                    icon = Icons.Rounded.Group,
                    iconTint = Color(0xFFEC4899),
                    title = "朋友课表 & 共同空课雷达",
                    subtitle = if (uiState.friends.isEmpty()) "导入好友口令，随时查空档约饭自习" else "已添加 ${uiState.friends.size} 位好友",
                    onClick = onOpenFriendRadar
                )
                InsetDivider()
                SettingsActionRow(
                    icon = Icons.Rounded.CameraAlt,
                    iconTint = colors.accentCoral,
                    title = "课表 / 作息 / 口令 2.0 导入导出",
                    subtitle = "双照片识图、教务网页抓取、全套口令一码分享",
                    onClick = onOpenImportHub
                )
                InsetDivider()
                SettingsActionRow(
                    icon = Icons.Rounded.FileUpload,
                    iconTint = colors.accentBlue,
                    title = "导出标准 .ics 系统日历",
                    subtitle = "同步至手机系统日历、手表与电脑日历",
                    onClick = onExportIcs
                )
            }
        }

        // Section 5: Data Management
        item {
            SettingsGroupSection(eyebrow = "数据管理") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showClearConfirm = true }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFE11D48).copy(alpha = if (colors.isDark) 0.22f else 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = Color(0xFFE11D48),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "清空当前学期所有课程",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFE11D48)
                        )
                        Text(
                            text = "同时清理关联课程任务，保留作息时间与学期配置",
                            fontSize = 11.5.sp,
                            color = colors.textMuted
                        )
                    }
                }
            }
        }

        // Subtle footer tip
        item {
            Text(
                text = "桌面小组件：长按手机桌面添加「轻刻 · 今日课表」 · 周课表长按任意课程卡片可拖拽换时段",
                fontSize = 11.sp,
                color = colors.textMuted,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("确认清空当前学期课程？", fontWeight = FontWeight.Bold) },
            text = {
                Text("将彻底删除「${semester.name}」下的全部 ${uiState.courses.size} 门课程及关联课程任务，但保留作息时间表与学期配置。")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllCourses()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48))
                ) { Text("确认清空", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun SettingsGroupSection(
    eyebrow: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalQingKeColors.current
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            text = eyebrow,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textMuted,
            modifier = Modifier.padding(start = 6.dp)
        )
        LiquidGlassSurface(
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 5.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun InsetDivider() {
    val colors = LocalQingKeColors.current
    HorizontalDivider(
        color = colors.subtleBorder.copy(alpha = 0.65f),
        thickness = 0.6.dp,
        modifier = Modifier.padding(horizontal = 14.dp)
    )
}

@Composable
private fun VerticalHairline() {
    val colors = LocalQingKeColors.current
    Box(
        modifier = Modifier
            .width(0.8.dp)
            .height(24.dp)
            .background(colors.subtleBorder.copy(alpha = 0.7f))
    )
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = LocalQingKeColors.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = colors.textMuted
        )
    }
}

@Composable
private fun CollapsibleSettingsRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val colors = LocalQingKeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = if (colors.isDark) 0.22f else 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(17.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = summary,
            fontSize = 12.sp,
            color = colors.textMuted,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = colors.textMuted,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = LocalQingKeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = if (colors.isDark) 0.22f else 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(17.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
            Text(text = subtitle, fontSize = 11.5.sp, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun TimeSlotRowEditor(
    slot: TimeSlotEntity,
    onSave: (TimeSlotEntity, String, String) -> Unit
) {
    val colors = LocalQingKeColors.current
    var start by remember(slot.startTime) { mutableStateOf(slot.startTime) }
    var end by remember(slot.endTime) { mutableStateOf(slot.endTime) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "第${slot.periodIndex}节",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textSecondary,
            modifier = Modifier.width(44.dp)
        )
        OutlinedTextField(
            value = start,
            onValueChange = { start = it },
            singleLine = true,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(10.dp)
        )
        Text("–", color = colors.textMuted)
        OutlinedTextField(
            value = end,
            onValueChange = { end = it },
            singleLine = true,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(10.dp)
        )
        TextButton(onClick = { onSave(slot, start, end) }) {
            Text("保存", fontSize = 12.sp)
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    leadingIcon: ImageVector? = null,
    leadingTint: Color = Color.Unspecified
) {
    val colors = LocalQingKeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(leadingTint.copy(alpha = if (colors.isDark) 0.22f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(leadingIcon, contentDescription = null, tint = leadingTint, modifier = Modifier.size(17.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
            Text(subtitle, fontSize = 11.5.sp, color = colors.textMuted)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
