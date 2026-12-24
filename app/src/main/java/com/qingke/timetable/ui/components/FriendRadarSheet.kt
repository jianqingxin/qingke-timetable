package com.qingke.timetable.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingke.timetable.data.FriendScheduleEntity
import com.qingke.timetable.domain.TimetableEngine
import com.qingke.timetable.importer.DecodedShareBundle
import com.qingke.timetable.importer.ImportedCourseDraft
import com.qingke.timetable.importer.ShareCodeCodec
import com.qingke.timetable.ui.TimetableUiState
import com.qingke.timetable.ui.theme.CoursePalette
import com.qingke.timetable.ui.theme.LocalQingKeColors
import java.time.LocalTime

private enum class FriendMode(val label: String) {
    LIVE_AND_TIMETABLE("好友课表"),
    FREE_RADAR("共同空课雷达")
}

private data class FriendLiveSummary(
    val friend: FriendScheduleEntity,
    val bundle: DecodedShareBundle?,
    val isBusyNow: Boolean,
    val statusText: String,
    val detailText: String
)

/**
 * Friend Timetable Viewer & Common Free-Slot Radar Bottom Sheet:
 * - Import friends via QINGKE1 / QINGKE2 share codes
 * - See live status ("TA 现在在上什么课 / 还有多久下课 / 当前空课")
 * - Browse any friend's full weekly schedule by day
 * - Common Free-Slot Radar: highlights every 2-period block this week where BOTH you & your friend are free
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendRadarSheet(
    uiState: TimetableUiState,
    onAddFriend: (name: String, shareCode: String) -> Boolean,
    onDeleteFriend: (FriendScheduleEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQingKeColors.current
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val now = remember { LocalTime.now() }
    val todayDow = uiState.today.dayOfWeek.value

    var mode by remember { mutableStateOf(FriendMode.LIVE_AND_TIMETABLE) }
    var showAddForm by remember { mutableStateOf(uiState.friends.isEmpty()) }
    var friendNameInput by remember { mutableStateOf("") }
    var friendCodeInput by remember { mutableStateOf("") }

    var selectedFriendId by remember(uiState.friends) {
        mutableStateOf(uiState.friends.firstOrNull()?.id)
    }
    var inspectWeek by remember(uiState.currentWeek) { mutableIntStateOf(uiState.currentWeek) }
    var inspectDay by remember(todayDow) { mutableIntStateOf(todayDow.coerceIn(1, 5)) }

    val myTimeSlots = remember(uiState.timeSlots) {
        uiState.timeSlots.ifEmpty { TimetableEngine.defaultTimeSlots(0) }.associateBy { it.periodIndex }
    }

    val parsedFriends = remember(uiState.friends, uiState.currentWeek, todayDow, myTimeSlots) {
        uiState.friends.map { friend ->
            val bundle = ShareCodeCodec.decodeBundle(friend.shareCode).getOrNull()
            val friendSlots = bundle?.timeSlots.orEmpty().associateBy { it.periodIndex }

            fun slotStart(p: Int): String =
                friendSlots[p]?.startTime ?: myTimeSlots[p]?.startTime ?: "08:20"
            fun slotEnd(p: Int): String =
                friendSlots[p]?.endTime ?: myTimeSlots[p]?.endTime ?: "10:00"

            val todayCourses = bundle?.drafts.orEmpty().filter { draft ->
                draft.dayOfWeek == todayDow &&
                    TimetableEngine.parseWeeksSpec(draft.weeksSpec).contains(uiState.currentWeek)
            }.sortedBy { it.startPeriod }

            val ongoing = todayCourses.firstOrNull { d ->
                val s = TimetableEngine.parseLocalTime(slotStart(d.startPeriod))
                val e = TimetableEngine.parseLocalTime(slotEnd(d.endPeriod))
                s != null && e != null && !now.isBefore(s) && now.isBefore(e)
            }
            val upcoming = todayCourses.firstOrNull { d ->
                val s = TimetableEngine.parseLocalTime(slotStart(d.startPeriod))
                s != null && now.isBefore(s)
            }

            when {
                bundle == null -> FriendLiveSummary(friend, null, false, "口令格式异常", "请删除后重新导入")
                ongoing != null -> FriendLiveSummary(
                    friend = friend,
                    bundle = bundle,
                    isBusyNow = true,
                    statusText = "正在上课",
                    detailText = "《${ongoing.name}》· ${ongoing.location.ifBlank { "教室待定" }} · ${slotEnd(ongoing.endPeriod)} 下课"
                )
                upcoming != null -> FriendLiveSummary(
                    friend = friend,
                    bundle = bundle,
                    isBusyNow = false,
                    statusText = "当前空课",
                    detailText = "下节 ${slotStart(upcoming.startPeriod)}《${upcoming.name}》· ${upcoming.location.ifBlank { "待定" }}"
                )
                todayCourses.isNotEmpty() -> FriendLiveSummary(
                    friend = friend,
                    bundle = bundle,
                    isBusyNow = false,
                    statusText = "今日已结课",
                    detailText = "TA 今天 ${todayCourses.size} 节课都已上完，现在有空！"
                )
                else -> FriendLiveSummary(
                    friend = friend,
                    bundle = bundle,
                    isBusyNow = false,
                    statusText = "今日全天空闲",
                    detailText = "TA 今天没有排课，随时可以约饭/自习"
                )
            }
        }
    }

    val activeFriend = parsedFriends.firstOrNull { it.friend.id == selectedFriendId } ?: parsedFriends.firstOrNull()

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(colors.accentCoral.copy(alpha = if (colors.isDark) 0.20f else 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Group,
                        contentDescription = null,
                        tint = colors.accentCoral,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "朋友课表 & 空课雷达",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        "看 TA 现在有没课 · 一键找共同空闲约饭自习",
                        fontSize = 11.5.sp,
                        color = colors.textMuted
                    )
                }
                Surface(
                    onClick = { showAddForm = !showAddForm },
                    shape = CircleShape,
                    color = colors.cardSurface,
                    modifier = Modifier
                        .size(34.dp)
                        .border(0.8.dp, colors.subtleBorder, CircleShape)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (showAddForm) Icons.Rounded.Close else Icons.Rounded.Add,
                            contentDescription = "添加好友",
                            tint = colors.accentCoral,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Collapsible Borderless Grouped Add Friend Card
            AnimatedVisibility(
                visible = showAddForm,
                enter = expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy)) + fadeIn(),
                exit = shrinkVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy)) + fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.cardSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.8.dp, colors.subtleBorder, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("备注", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.textMuted, modifier = Modifier.width(34.dp))
                            androidx.compose.foundation.text.BasicTextField(
                                value = friendNameInput,
                                onValueChange = { friendNameInput = it },
                                singleLine = true,
                                textStyle = androidx.compose.ui.text.TextStyle(
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                ),
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.accentCoral),
                                modifier = Modifier.weight(1f),
                                decorationBox = { inner ->
                                    Box(contentAlignment = Alignment.CenterStart) {
                                        if (friendNameInput.isEmpty()) {
                                            Text("室友小明 / 对象", fontSize = 13.5.sp, color = colors.textMuted.copy(alpha = 0.72f))
                                        }
                                        inner()
                                    }
                                }
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 16.dp),
                            thickness = 0.6.dp,
                            color = colors.subtleBorder.copy(alpha = 0.75f)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("口令", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.textMuted, modifier = Modifier.width(34.dp))
                            androidx.compose.foundation.text.BasicTextField(
                                value = friendCodeInput,
                                onValueChange = { friendCodeInput = it },
                                maxLines = 3,
                                textStyle = androidx.compose.ui.text.TextStyle(
                                    fontSize = 13.sp,
                                    color = colors.textPrimary
                                ),
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.accentCoral),
                                modifier = Modifier.weight(1f),
                                decorationBox = { inner ->
                                    Box(contentAlignment = Alignment.TopStart) {
                                        if (friendCodeInput.isEmpty()) {
                                            Text("粘贴好友的 QINGKE1 / QINGKE2 分享口令", fontSize = 13.sp, color = colors.textMuted.copy(alpha = 0.72f))
                                        }
                                        inner()
                                    }
                                }
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp, top = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = {
                                    val pasted = clipboard.getText()?.text.orEmpty()
                                    if (pasted.isNotBlank()) friendCodeInput = pasted
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = colors.canvas,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .border(0.8.dp, colors.subtleBorder, RoundedCornerShape(12.dp))
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("粘贴口令", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                }
                            }
                            Button(
                                onClick = {
                                    if (onAddFriend(friendNameInput, friendCodeInput)) {
                                        friendNameInput = ""
                                        friendCodeInput = ""
                                        showAddForm = false
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accentCoral),
                                modifier = Modifier
                                    .weight(1.25f)
                                    .height(40.dp)
                            ) {
                                Text("保存好友课表", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }

            if (parsedFriends.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.canvas,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 24.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("还没有添加好友课表", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "让朋友在「导入 → 口令」里点一下「生成分享口令」发给你，粘贴进来就能随时看 TA 有没有课！",
                            fontSize = 12.sp,
                            color = colors.textMuted
                        )
                    }
                }
            } else {
                // Friend live status cards strip
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    parsedFriends.forEach { summary ->
                        val isSelected = summary.friend.id == activeFriend?.friend?.id
                        val swatch = CoursePalette.swatchAt(summary.friend.colorIndex)
                        val accent = if (colors.isDark) swatch.darkAccent else swatch.lightAccent
                        val statusColor = if (summary.isBusyNow) Color(0xFFF59E0B) else Color(0xFF22C55E)

                        Surface(
                            onClick = { selectedFriendId = summary.friend.id },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) colors.todayHighlight else colors.canvas,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (isSelected) 1.2.dp else 0.7.dp,
                                    color = if (isSelected) colors.accentCoral.copy(alpha = 0.55f) else colors.subtleBorder,
                                    shape = RoundedCornerShape(16.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = summary.friend.name.take(1),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = accent
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = summary.friend.name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(statusColor.copy(alpha = 0.16f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = summary.statusText,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = statusColor
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = summary.detailText,
                                        fontSize = 11.5.sp,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteFriend(summary.friend) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "删除好友",
                                        tint = colors.textMuted,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Segmented mode toggle: Friend Schedule vs Common Free Radar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.canvas)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FriendMode.entries.forEach { tab ->
                        val active = tab == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (active) colors.cardSurface else Color.Transparent)
                                .clickable { mode = tab },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.label,
                                fontSize = 12.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) colors.textPrimary else colors.textSecondary
                            )
                        }
                    }
                }

                // Week selector row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "查看第 $inspectWeek 周",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(-1 to "上周", 0 to "本周", 1 to "下周").forEach { (delta, label) ->
                            val targetW = (uiState.currentWeek + delta).coerceIn(1, uiState.activeSemester?.totalWeeks ?: 20)
                            FilterChip(
                                selected = inspectWeek == targetW,
                                onClick = { inspectWeek = targetW },
                                label = { Text(label, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                if (activeFriend != null && activeFriend.bundle != null) {
                    AnimatedContent(
                        targetState = mode,
                        transitionSpec = {
                            val sign = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                            (slideInHorizontally { sign * it } + fadeIn(tween(150))) togetherWith
                                (slideOutHorizontally { -sign * it } + fadeOut(tween(110)))
                        },
                        label = "friendModeSwitch"
                    ) { currentMode ->
                        when (currentMode) {
                            FriendMode.LIVE_AND_TIMETABLE -> {
                                FriendDaySchedulePanel(
                                    friendName = activeFriend.friend.name,
                                    bundle = activeFriend.bundle,
                                    week = inspectWeek,
                                    selectedDay = inspectDay,
                                    onSelectDay = { inspectDay = it },
                                    fallbackSlots = myTimeSlots
                                )
                            }

                            FriendMode.FREE_RADAR -> {
                                CommonFreeRadarPanel(
                                    uiState = uiState,
                                    friendName = activeFriend.friend.name,
                                    friendDrafts = activeFriend.bundle.drafts,
                                    week = inspectWeek,
                                    myTimeSlots = myTimeSlots
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendDaySchedulePanel(
    friendName: String,
    bundle: DecodedShareBundle,
    week: Int,
    selectedDay: Int,
    onSelectDay: (Int) -> Unit,
    fallbackSlots: Map<Int, com.qingke.timetable.data.TimeSlotEntity>
) {
    val colors = LocalQingKeColors.current
    val friendSlots = remember(bundle) { bundle.timeSlots.associateBy { it.periodIndex } }
    val dayCourses = remember(bundle, week, selectedDay) {
        bundle.drafts.filter { d ->
            d.dayOfWeek == selectedDay && TimetableEngine.parseWeeksSpec(d.weeksSpec).contains(week)
        }.sortedBy { it.startPeriod }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            (1..7).forEach { dow ->
                FilterChip(
                    selected = dow == selectedDay,
                    onClick = { onSelectDay(dow) },
                    label = { Text(TimetableEngine.dayOfWeekShortLabel(dow), fontSize = 12.sp) }
                )
            }
        }

        if (dayCourses.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.canvas,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.EventAvailable, contentDescription = null, tint = Color(0xFF22C55E), modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "${friendName} 第${week}周${TimetableEngine.dayOfWeekShortLabel(selectedDay)} 全天无课",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary
                    )
                }
            }
        } else {
            dayCourses.forEachIndexed { idx, draft ->
                val startStr = friendSlots[draft.startPeriod]?.startTime ?: fallbackSlots[draft.startPeriod]?.startTime ?: ""
                val endStr = friendSlots[draft.endPeriod]?.endTime ?: fallbackSlots[draft.endPeriod]?.endTime ?: ""
                val swatch = CoursePalette.swatchAt(idx)
                val accent = if (colors.isDark) swatch.darkAccent else swatch.lightAccent

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.canvas,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = draft.name,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                            Text(
                                text = listOfNotNull(
                                    draft.location.takeIf { it.isNotBlank() },
                                    draft.teacher.takeIf { it.isNotBlank() }
                                ).joinToString(" · ").ifBlank { "地点待定" },
                                fontSize = 11.5.sp,
                                color = colors.textSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "第${draft.startPeriod}-${draft.endPeriod}节",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                            if (startStr.isNotBlank()) {
                                Text("$startStr–$endStr", fontSize = 10.5.sp, color = colors.textMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommonFreeRadarPanel(
    uiState: TimetableUiState,
    friendName: String,
    friendDrafts: List<ImportedCourseDraft>,
    week: Int,
    myTimeSlots: Map<Int, com.qingke.timetable.data.TimeSlotEntity>
) {
    val colors = LocalQingKeColors.current
    val blockPairs = remember {
        listOf(
            (1 to 2) to "早八 1-2节",
            (3 to 4) to "上午 3-4节",
            (5 to 6) to "下午 5-6节",
            (7 to 8) to "傍晚 7-8节",
            (9 to 10) to "晚间 9-10节"
        )
    }

    val freeByDay = remember(uiState.sessions, friendDrafts, week) {
        (1..5).map { dow ->
            val myBusy = uiState.sessions
                .filter { it.dayOfWeek == dow && TimetableEngine.parseWeeksCsv(it.weeksCsv).contains(week) }
                .flatMap { it.startPeriod..it.endPeriod }
                .toSet()
            val friendBusy = friendDrafts
                .filter { it.dayOfWeek == dow && TimetableEngine.parseWeeksSpec(it.weeksSpec).contains(week) }
                .flatMap { it.startPeriod..it.endPeriod }
                .toSet()

            val commonFreeBlocks = blockPairs.filter { (range, _) ->
                val (s, e) = range
                (s..e).none { it in myBusy || it in friendBusy }
            }
            dow to commonFreeBlocks
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "第 $week 周「你 & $friendName」共同空闲时段（周一至周五）",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textSecondary
        )
        freeByDay.forEach { (dow, freeBlocks) ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.canvas,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = TimetableEngine.dayOfWeekShortLabel(dow),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (freeBlocks.size == blockPairs.size) "全天共空 ✨" else "共空 ${freeBlocks.size} 个大节",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (freeBlocks.isNotEmpty()) Color(0xFF22C55E) else colors.textMuted
                        )
                    }
                    if (freeBlocks.isEmpty()) {
                        Text("这天双方都有课错开，暂无共同大节空档", fontSize = 11.5.sp, color = colors.textMuted)
                    } else {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            freeBlocks.forEach { (range, label) ->
                                val timeHint = myTimeSlots[range.first]?.startTime?.let { " $it" }.orEmpty()
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF22C55E).copy(alpha = if (colors.isDark) 0.22f else 0.12f))
                                        .padding(horizontal = 9.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "$label$timeHint",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (colors.isDark) Color(0xFF86EFAC) else Color(0xFF15803D)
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
