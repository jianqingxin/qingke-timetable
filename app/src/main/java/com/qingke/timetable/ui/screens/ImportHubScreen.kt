package com.qingke.timetable.ui.screens

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.qingke.timetable.data.UserSettings
import com.qingke.timetable.domain.TimetableEngine
import com.qingke.timetable.importer.AiProviderPresets
import com.qingke.timetable.importer.ImportedCourseDraft
import com.qingke.timetable.importer.ImportedTimeSlotDraft
import com.qingke.timetable.importer.ImportedVenueRuleDraft
import com.qingke.timetable.importer.PhotoCropTransform
import com.qingke.timetable.importer.PhotoTimetableImporter
import com.qingke.timetable.importer.PortalScriptRegistry
import com.qingke.timetable.ui.ImportWorkflowState
import com.qingke.timetable.ui.components.LiquidGlassSurface
import com.qingke.timetable.ui.theme.LocalQingKeColors
import java.io.File

private enum class ImportTab(val label: String) {
    COURSE_PHOTO("课表照片"),
    BELL_PHOTO("作息照片"),
    PORTAL("教务网页"),
    SHARE_CODE("口令")
}

@Composable
fun ImportHubScreen(
    importState: ImportWorkflowState,
    settings: UserSettings,
    onClose: () -> Unit,
    // Entry 1: Course timetable photo
    onSelectPhoto: (Uri?) -> Unit,
    onUpdatePhotoTransform: (PhotoCropTransform) -> Unit,
    onRecognizePhoto: () -> Unit,
    onLoadDemoDrafts: () -> Unit,
    onAddEmptyDraft: () -> Unit,
    onUpdateDraft: (ImportedCourseDraft) -> Unit,
    onRemoveDraft: (String) -> Unit,
    onCommitDrafts: (replaceExisting: Boolean, applySemesterMeta: Boolean) -> Unit,
    // Entry 2: Bell schedule / class times photo
    onSelectBellPhoto: (Uri?) -> Unit,
    onUpdateBellPhotoTransform: (PhotoCropTransform) -> Unit,
    onRecognizeBellPhoto: () -> Unit,
    onLoadSampleBellSchedule: () -> Unit,
    onUpdateBellSlotDraft: (ImportedTimeSlotDraft) -> Unit,
    onAddBellVenueRuleDraft: () -> Unit,
    onUpdateBellVenueRuleDraft: (ImportedVenueRuleDraft) -> Unit,
    onRemoveBellVenueRuleDraft: (String) -> Unit,
    onCommitBellSchedule: () -> Unit,
    // Shared config / Portal / Share code
    onSaveAiConfig: (baseUrl: String, apiKey: String, model: String) -> Unit,
    onUpdatePortalUrl: (String) -> Unit,
    onPortalExtracted: (List<ImportedCourseDraft>, String) -> Unit,
    onBuildShareCode: () -> String?,
    onImportShareCode: (String) -> Boolean
) {
    val colors = LocalQingKeColors.current
    var activeTab by remember { mutableStateOf(ImportTab.COURSE_PHOTO) }
    // Default TRUE so importing a new timetable cleanly wipes old demo courses & tasks!
    var replaceExisting by remember { mutableStateOf(true) }
    var applySemesterMeta by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Linear-inspired crisp top header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = colors.textPrimary)
            }
            Text(
                text = "导入课表与作息",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        // 4-way clean segmented pill switcher (Course Photo | Bell Schedule Photo | Portal | Share Code)
        LiquidGlassSurface(
            shape = RoundedCornerShape(16.dp),
            shadowElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
        ) {
            Row(modifier = Modifier.padding(4.dp)) {
                ImportTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) colors.textPrimary else Color.Transparent)
                            .clickable { activeTab = tab }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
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

        Spacer(modifier = Modifier.height(10.dp))

        androidx.compose.animation.AnimatedContent(
            targetState = activeTab,
            transitionSpec = {
                val sign = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                (androidx.compose.animation.slideInHorizontally(
                    initialOffsetX = { sign * it },
                    animationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                        stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
                    )
                ) + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(140))) togetherWith
                    (androidx.compose.animation.slideOutHorizontally(
                        targetOffsetX = { -sign * it },
                        animationSpec = androidx.compose.animation.core.spring(
                            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                            stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
                        )
                    ) + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(100)))
            },
            label = "importTabSlide"
        ) { tab ->
            when (tab) {
                ImportTab.COURSE_PHOTO -> CoursePhotoImportContent(
                    importState = importState,
                    settings = settings,
                    replaceExisting = replaceExisting,
                    applySemesterMeta = applySemesterMeta,
                    onReplaceExistingChange = { replaceExisting = it },
                    onApplySemesterMetaChange = { applySemesterMeta = it },
                    onSelectPhoto = onSelectPhoto,
                    onUpdatePhotoTransform = onUpdatePhotoTransform,
                    onRecognizePhoto = onRecognizePhoto,
                    onLoadDemoDrafts = onLoadDemoDrafts,
                    onAddEmptyDraft = onAddEmptyDraft,
                    onUpdateDraft = onUpdateDraft,
                    onRemoveDraft = onRemoveDraft,
                    onCommitDrafts = { onCommitDrafts(replaceExisting, applySemesterMeta) },
                    onSaveAiConfig = onSaveAiConfig
                )

                ImportTab.BELL_PHOTO -> BellPhotoImportContent(
                    importState = importState,
                    settings = settings,
                    onSelectBellPhoto = onSelectBellPhoto,
                    onUpdateBellPhotoTransform = onUpdateBellPhotoTransform,
                    onRecognizeBellPhoto = onRecognizeBellPhoto,
                    onLoadSampleBellSchedule = onLoadSampleBellSchedule,
                    onUpdateBellSlotDraft = onUpdateBellSlotDraft,
                    onAddBellVenueRuleDraft = onAddBellVenueRuleDraft,
                    onUpdateBellVenueRuleDraft = onUpdateBellVenueRuleDraft,
                    onRemoveBellVenueRuleDraft = onRemoveBellVenueRuleDraft,
                    onCommitBellSchedule = onCommitBellSchedule,
                    onSaveAiConfig = onSaveAiConfig
                )

                ImportTab.PORTAL -> PortalWebViewImportContent(
                    savedUrl = settings.savedPortalUrl,
                    onSaveUrl = onUpdatePortalUrl,
                    onExtracted = { drafts, source ->
                        onPortalExtracted(drafts, source)
                        if (drafts.isNotEmpty()) activeTab = ImportTab.COURSE_PHOTO
                    }
                )

                ImportTab.SHARE_CODE -> ShareCodeImportContent(
                    onBuildShareCode = onBuildShareCode,
                    onImportShareCode = { code ->
                        if (onImportShareCode(code)) {
                            activeTab = ImportTab.COURSE_PHOTO
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun CoursePhotoImportContent(
    importState: ImportWorkflowState,
    settings: UserSettings,
    replaceExisting: Boolean,
    applySemesterMeta: Boolean,
    onReplaceExistingChange: (Boolean) -> Unit,
    onApplySemesterMetaChange: (Boolean) -> Unit,
    onSelectPhoto: (Uri?) -> Unit,
    onUpdatePhotoTransform: (PhotoCropTransform) -> Unit,
    onRecognizePhoto: () -> Unit,
    onLoadDemoDrafts: () -> Unit,
    onAddEmptyDraft: () -> Unit,
    onUpdateDraft: (ImportedCourseDraft) -> Unit,
    onRemoveDraft: (String) -> Unit,
    onCommitDrafts: () -> Unit,
    onSaveAiConfig: (String, String, String) -> Unit
) {
    val colors = LocalQingKeColors.current
    val hasDetectedMeta = importState.detectedSemesterMeta.startMondayIso != null ||
        importState.detectedSemesterMeta.totalWeeks != null ||
        importState.detectedSemesterMeta.semesterName != null

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PhotoCaptureAndCropCard(
                    title = "入口 1 · 课程表照片识别",
                    description = "上传班级课表照片或教务截图，AI 自动识别所有课程、不规则周次、教室与老师，并顺带读取底部开学日期与总周数。",
                    photoUri = importState.selectedPhotoUri,
                    transform = importState.photoTransform,
                    isRecognizing = importState.isRecognizing,
                    primaryActionLabel = "AI 识别课程表",
                    secondaryActionLabel = "对照手动加课",
                    demoActionLabel = "试试示例课表识别 →",
                    onSelectPhoto = onSelectPhoto,
                    onUpdateTransform = onUpdatePhotoTransform,
                    onPrimaryAction = onRecognizePhoto,
                    onSecondaryAction = onAddEmptyDraft,
                    onDemoAction = onLoadDemoDrafts
                )
            }

            item {
                AiModelConfigCard(settings = settings, onSaveAiConfig = onSaveAiConfig)
            }

            importState.errorMessage?.let { err ->
                item { FeedbackBanner(text = err, isError = true) }
            }
            importState.statusMessage?.let { msg ->
                item { FeedbackBanner(text = msg, isError = false) }
            }

            // Detected semester metadata & ShareCode 2.0 bell bundle confirmation card
            if (hasDetectedMeta || importState.bundledTimeSlots.isNotEmpty() || importState.bundledVenueRules.isNotEmpty()) {
                item {
                    val meta = importState.detectedSemesterMeta
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        tintColor = colors.accentCoral,
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (importState.bundledTimeSlots.isNotEmpty() || importState.bundledVenueRules.isNotEmpty()) {
                                        "已同步解析学期与全套作息"
                                    } else "已自动识别学期信息",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                val detail = listOfNotNull(
                                    meta.semesterName,
                                    meta.startMondayIso?.let { "开学 $it" },
                                    meta.totalWeeks?.let { "共 ${it} 周" },
                                    importState.bundledTimeSlots.takeIf { it.isNotEmpty() }?.let { "${it.size} 节作息" },
                                    importState.bundledVenueRules.takeIf { it.isNotEmpty() }?.let { "${it.size} 条场地时间" }
                                ).joinToString(" · ")
                                Text(detail, fontSize = 12.sp, color = colors.textSecondary)
                            }
                            Switch(checked = applySemesterMeta, onCheckedChange = onApplySemesterMetaChange)
                        }
                    }
                }
            }

            if (importState.drafts.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "核对课程 (${importState.drafts.size} 条)",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("覆盖旧课表", fontSize = 12.sp, color = colors.textSecondary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Switch(checked = replaceExisting, onCheckedChange = onReplaceExistingChange)
                        }
                    }
                }

                items(importState.drafts, key = { it.id }) { draft ->
                    DraftReviewCard(
                        draft = draft,
                        onUpdate = onUpdateDraft,
                        onRemove = { onRemoveDraft(draft.id) }
                    )
                }
            }
        }

        if (importState.drafts.isNotEmpty()) {
            Surface(
                shadowElevation = 10.dp,
                color = colors.cardSurface,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .border(0.8.dp, colors.subtleBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onAddEmptyDraft, shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("补录", fontSize = 12.sp)
                    }
                    Button(
                        onClick = onCommitDrafts,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentCoral),
                        modifier = Modifier.weight(1f)
                    ) {
                        val modeLabel = if (replaceExisting) "覆盖导入" else "追加导入"
                        Text(
                            text = "$modeLabel ${importState.drafts.count { it.name.isNotBlank() }} 节课",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Entry 2: Dedicated Bell Schedule / Class Times Photo Importer supporting multi-building
 * venue-specific time rules (e.g., 1教 vs 2教 vs 操场/田径场 vs 实验楼).
 */
@Composable
private fun BellPhotoImportContent(
    importState: ImportWorkflowState,
    settings: UserSettings,
    onSelectBellPhoto: (Uri?) -> Unit,
    onUpdateBellPhotoTransform: (PhotoCropTransform) -> Unit,
    onRecognizeBellPhoto: () -> Unit,
    onLoadSampleBellSchedule: () -> Unit,
    onUpdateBellSlotDraft: (ImportedTimeSlotDraft) -> Unit,
    onAddBellVenueRuleDraft: () -> Unit,
    onUpdateBellVenueRuleDraft: (ImportedVenueRuleDraft) -> Unit,
    onRemoveBellVenueRuleDraft: (String) -> Unit,
    onCommitBellSchedule: () -> Unit,
    onSaveAiConfig: (String, String, String) -> Unit
) {
    val colors = LocalQingKeColors.current
    val hasBellDrafts = importState.bellTimeSlots.isNotEmpty() || importState.bellVenueRules.isNotEmpty()

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PhotoCaptureAndCropCard(
                    title = "入口 2 · 作息时间表照片识别",
                    description = "上传学校上课时间表照片，AI 自动识别第 1–12 节基础时间，以及不同教学楼/场地（如 1教、2教、操场、实验楼）的差异上下课时间。",
                    photoUri = importState.bellPhotoUri,
                    transform = importState.bellPhotoTransform,
                    isRecognizing = importState.isRecognizingBell,
                    primaryActionLabel = "AI 识别作息时间",
                    secondaryActionLabel = "手动加场地规则",
                    demoActionLabel = "一键载入「分教学楼作息模板」→",
                    onSelectPhoto = onSelectBellPhoto,
                    onUpdateTransform = onUpdateBellPhotoTransform,
                    onPrimaryAction = onRecognizeBellPhoto,
                    onSecondaryAction = onAddBellVenueRuleDraft,
                    onDemoAction = onLoadSampleBellSchedule
                )
            }

            item {
                AiModelConfigCard(settings = settings, onSaveAiConfig = onSaveAiConfig)
            }

            importState.bellErrorMessage?.let { err ->
                item { FeedbackBanner(text = err, isError = true) }
            }
            importState.bellStatusMessage?.let { msg ->
                item { FeedbackBanner(text = msg, isError = false) }
            }

            // Base Time Slots Review
            if (importState.bellTimeSlots.isNotEmpty()) {
                item {
                    Text(
                        text = "基础节次时间 (${importState.bellTimeSlots.size} 节)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                }
                item {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            importState.bellTimeSlots.forEach { slot ->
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
                                        value = slot.startTime,
                                        onValueChange = { onUpdateBellSlotDraft(slot.copy(startTime = it)) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    Text("–", color = colors.textMuted)
                                    OutlinedTextField(
                                        value = slot.endTime,
                                        onValueChange = { onUpdateBellSlotDraft(slot.copy(endTime = it)) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Multi-building / Venue-Specific Rules Review
            if (importState.bellVenueRules.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "分教学楼 / 场地特殊作息 (${importState.bellVenueRules.size} 条)",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onAddBellVenueRuleDraft) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("新增", fontSize = 12.sp)
                        }
                    }
                }

                items(importState.bellVenueRules, key = { it.id }) { rule ->
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = rule.venueLabel,
                                    onValueChange = { onUpdateBellVenueRuleDraft(rule.copy(venueLabel = it)) },
                                    label = { Text("场地名") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                OutlinedTextField(
                                    value = rule.locationKeywords,
                                    onValueChange = { onUpdateBellVenueRuleDraft(rule.copy(locationKeywords = it)) },
                                    label = { Text("教室匹配词(逗号隔开)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.4f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                IconButton(onClick = { onRemoveBellVenueRuleDraft(rule.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除", tint = colors.accentCoral)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = rule.periodIndex.toString(),
                                    onValueChange = { v ->
                                        v.toIntOrNull()?.let { p ->
                                            onUpdateBellVenueRuleDraft(rule.copy(periodIndex = p.coerceIn(1, 12)))
                                        }
                                    },
                                    label = { Text("节次") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.65f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                OutlinedTextField(
                                    value = rule.startTime,
                                    onValueChange = { onUpdateBellVenueRuleDraft(rule.copy(startTime = it)) },
                                    label = { Text("开始") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                OutlinedTextField(
                                    value = rule.endTime,
                                    onValueChange = { onUpdateBellVenueRuleDraft(rule.copy(endTime = it)) },
                                    label = { Text("结束") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (hasBellDrafts) {
            Surface(
                shadowElevation = 10.dp,
                color = colors.cardSurface,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .border(0.8.dp, colors.subtleBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onCommitBellSchedule,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentCoral),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "确认应用作息时间（${importState.bellTimeSlots.size} 节 + ${importState.bellVenueRules.size} 条场地规则）",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoCaptureAndCropCard(
    title: String,
    description: String,
    photoUri: Uri?,
    transform: PhotoCropTransform,
    isRecognizing: Boolean,
    primaryActionLabel: String,
    secondaryActionLabel: String,
    demoActionLabel: String,
    onSelectPhoto: (Uri?) -> Unit,
    onUpdateTransform: (PhotoCropTransform) -> Unit,
    onPrimaryAction: () -> Unit,
    onSecondaryAction: () -> Unit,
    onDemoAction: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalQingKeColors.current
    var expandPreview by remember { mutableStateOf(false) }
    var showCropControls by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onSelectPhoto(uri) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success -> if (success && pendingCameraUri != null) onSelectPhoto(pendingCameraUri) }

    fun launchCamera() {
        val dir = File(context.cacheDir, "photos").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            Text(text = description, fontSize = 12.sp, color = colors.textSecondary)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentCoral),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("从相册选图", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                OutlinedButton(
                    onClick = { launchCamera() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("直接拍照", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }

            if (photoUri != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (expandPreview || showCropControls) 310.dp else 185.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.08f))
                        .clickable { expandPreview = !expandPreview }
                ) {
                    AsyncImage(
                        model = photoUri,
                        contentDescription = "照片预览",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .rotate(transform.rotationDegrees.toFloat())
                    )
                    if (!transform.isIdentity() || showCropControls) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val left = size.width * transform.leftInsetFraction
                            val top = size.height * transform.topInsetFraction
                            val right = size.width * (1f - transform.rightInsetFraction)
                            val bottom = size.height * (1f - transform.bottomInsetFraction)
                            val mask = Color.Black.copy(alpha = 0.45f)
                            drawRect(mask, size = Size(size.width, top))
                            drawRect(mask, topLeft = Offset(0f, bottom), size = Size(size.width, size.height - bottom))
                            drawRect(mask, topLeft = Offset(0f, top), size = Size(left, (bottom - top).coerceAtLeast(0f)))
                            drawRect(mask, topLeft = Offset(right, top), size = Size(size.width - right, (bottom - top).coerceAtLeast(0f)))
                            drawRect(
                                color = colors.accentCoral,
                                topLeft = Offset(left, top),
                                size = Size((right - left).coerceAtLeast(1f), (bottom - top).coerceAtLeast(1f)),
                                style = Stroke(width = 3f)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.62f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (expandPreview) "点击收起 · ${transform.rotationDegrees}°" else "点击放大对照",
                            fontSize = 11.sp,
                            color = Color.White
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            onUpdateTransform(transform.copy(rotationDegrees = transform.rotationDegrees - 90).normalized())
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text("左旋 90°", fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = {
                            onUpdateTransform(transform.copy(rotationDegrees = transform.rotationDegrees + 90).normalized())
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text("右旋 90°", fontSize = 11.sp) }
                    FilterChip(
                        selected = showCropControls,
                        onClick = { showCropControls = !showCropControls },
                        label = { Text("画框裁剪", fontSize = 11.sp) }
                    )
                    if (!transform.isIdentity()) {
                        TextButton(onClick = { onUpdateTransform(PhotoCropTransform()) }) {
                            Text("重置", fontSize = 11.sp)
                        }
                    }
                }

                AnimatedVisibility(visible = showCropControls) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        CropSliderRow("上边裁切", transform.topInsetFraction) {
                            onUpdateTransform(transform.copy(topInsetFraction = it))
                        }
                        CropSliderRow("下边裁切", transform.bottomInsetFraction) {
                            onUpdateTransform(transform.copy(bottomInsetFraction = it))
                        }
                        CropSliderRow("左边裁切", transform.leftInsetFraction) {
                            onUpdateTransform(transform.copy(leftInsetFraction = it))
                        }
                        CropSliderRow("右边裁切", transform.rightInsetFraction) {
                            onUpdateTransform(transform.copy(rightInsetFraction = it))
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onPrimaryAction,
                    enabled = !isRecognizing && photoUri != null,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.textPrimary),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isRecognizing) {
                        CircularProgressIndicator(
                            color = colors.canvas,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("AI 识别中...", color = colors.canvas, fontSize = 13.sp)
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.canvas, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(primaryActionLabel, color = colors.canvas, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
                OutlinedButton(onClick = onSecondaryAction, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(secondaryActionLabel, fontSize = 12.sp)
                }
            }

            TextButton(onClick = onDemoAction, modifier = Modifier.align(Alignment.End)) {
                Text(demoActionLabel, fontSize = 12.sp, color = colors.accentCoral)
            }
        }
    }
}

@Composable
private fun AiModelConfigCard(
    settings: UserSettings,
    onSaveAiConfig: (String, String, String) -> Unit
) {
    val colors = LocalQingKeColors.current
    var showAiConfig by remember { mutableStateOf(settings.aiApiKey.isBlank()) }
    var baseUrl by remember(settings.aiBaseUrl) { mutableStateOf(settings.aiBaseUrl) }
    var apiKey by remember(settings.aiApiKey) { mutableStateOf(settings.aiApiKey) }
    var model by remember(settings.aiModel) { mutableStateOf(settings.aiModel) }

    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAiConfig = !showAiConfig },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AI 视觉模型配置（两张照片共用）",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (settings.aiApiKey.isNotBlank()) "已配置" else "未配置",
                    fontSize = 11.sp,
                    color = if (settings.aiApiKey.isNotBlank()) Color(0xFF25A85C) else colors.textMuted
                )
                Icon(
                    if (showAiConfig) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = colors.textSecondary
                )
            }

            AnimatedVisibility(visible = showAiConfig) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AiProviderPresets.list.forEach { preset ->
                            FilterChip(
                                selected = baseUrl == preset.baseUrl,
                                onClick = {
                                    baseUrl = preset.baseUrl
                                    model = preset.defaultModel
                                },
                                label = { Text(preset.label, fontSize = 11.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("接口地址 (Chat Completions URL)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text("视觉模型名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text("API Key（仅保存在本机）") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Button(
                        onClick = {
                            onSaveAiConfig(baseUrl, apiKey, model)
                            showAiConfig = false
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.align(Alignment.End)
                    ) { Text("保存配置") }
                }
            }
        }
    }
}

@Composable
private fun FeedbackBanner(text: String, isError: Boolean) {
    val colors = LocalQingKeColors.current
    val bg = when {
        isError -> Color(0xFFFFE4E6)
        colors.isDark -> Color(0xFF1E3228)
        else -> Color(0xFFEAF8EF)
    }
    val fg = when {
        isError -> Color(0xFFBE123C)
        colors.isDark -> Color(0xFF6EE7B7)
        else -> Color(0xFF166534)
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(text = text, color = fg, fontSize = 12.sp, modifier = Modifier.padding(12.dp))
    }
}

@Composable
private fun DraftReviewCard(
    draft: ImportedCourseDraft,
    onUpdate: (ImportedCourseDraft) -> Unit,
    onRemove: () -> Unit
) {
    val colors = LocalQingKeColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { onUpdate(draft.copy(name = it)) },
                    label = { Text("课程名称 *") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
                IconButton(onClick = onRemove) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除此条", tint = colors.accentCoral)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = draft.location,
                    onValueChange = { onUpdate(draft.copy(location = it)) },
                    label = { Text("教室/场地") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = draft.teacher,
                    onValueChange = { onUpdate(draft.copy(teacher = it)) },
                    label = { Text("教师") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = draft.dayOfWeek.toString(),
                    onValueChange = { v ->
                        v.toIntOrNull()?.let { onUpdate(draft.copy(dayOfWeek = it.coerceIn(1, 7))) }
                    },
                    label = { Text("周几") },
                    singleLine = true,
                    modifier = Modifier.weight(0.75f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = draft.startPeriod.toString(),
                    onValueChange = { v ->
                        v.toIntOrNull()?.let { s ->
                            val clamped = s.coerceIn(1, 12)
                            onUpdate(draft.copy(startPeriod = clamped, endPeriod = maxOf(clamped, draft.endPeriod)))
                        }
                    },
                    label = { Text("起节") },
                    singleLine = true,
                    modifier = Modifier.weight(0.7f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = draft.endPeriod.toString(),
                    onValueChange = { v ->
                        v.toIntOrNull()?.let { e ->
                            onUpdate(draft.copy(endPeriod = e.coerceIn(draft.startPeriod, 12)))
                        }
                    },
                    label = { Text("止节") },
                    singleLine = true,
                    modifier = Modifier.weight(0.7f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = draft.weeksSpec,
                    onValueChange = { onUpdate(draft.copy(weeksSpec = it)) },
                    label = { Text("周次") },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f),
                    shape = RoundedCornerShape(12.dp)
                )
            }
            val parsedCount = TimetableEngine.parseWeeksSpec(draft.weeksSpec).size
            Text(
                text = "${TimetableEngine.dayOfWeekShortLabel(draft.dayOfWeek)} 第${draft.startPeriod}-${draft.endPeriod}节 · 共解析 $parsedCount 周",
                fontSize = 11.sp,
                color = colors.textMuted
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PortalWebViewImportContent(
    savedUrl: String,
    onSaveUrl: (String) -> Unit,
    onExtracted: (List<ImportedCourseDraft>, String) -> Unit
) {
    val colors = LocalQingKeColors.current
    var urlInput by remember(savedUrl) { mutableStateOf(savedUrl) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var statusTip by remember { mutableStateOf("输入本校教务系统网址并登录，打开课表页后点击下方「提取网页课表」") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                placeholder = { Text("https://jwxt.你的学校.edu.cn") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            )
            Surface(
                onClick = {
                    val normalized = if (urlInput.startsWith("http://") || urlInput.startsWith("https://")) {
                        urlInput.trim()
                    } else {
                        "https://${urlInput.trim()}"
                    }
                    urlInput = normalized
                    onSaveUrl(normalized)
                    webViewRef?.loadUrl(normalized)
                },
                shape = CircleShape,
                color = colors.textPrimary,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Language, contentDescription = "前往", tint = colors.canvas, modifier = Modifier.size(20.dp))
                }
            }
            IconButton(onClick = { webViewRef?.reload() }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = colors.textPrimary)
            }
        }

        Text(
            text = statusTip,
            fontSize = 11.sp,
            color = colors.textSecondary,
            modifier = Modifier.padding(vertical = 6.dp)
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, colors.subtleBorder, RoundedCornerShape(18.dp))
        ) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        webViewClient = WebViewClient()
                        webChromeClient = WebChromeClient()
                        loadUrl(urlInput.ifBlank { "about:blank" })
                        webViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = {
                val wv = webViewRef
                if (wv == null) {
                    statusTip = "网页尚未加载完成"
                    return@Button
                }
                statusTip = "正在扫描当前教务网页课表..."
                wv.evaluateJavascript(PortalScriptRegistry.GENERIC_TABLE_EXTRACTOR_JS) { rawJsonString ->
                    val unquoted = rawJsonString
                        ?.removeSurrounding("\"")
                        ?.replace("\\\"", "\"")
                        ?.replace("\\\\", "\\")
                        .orEmpty()
                    val drafts = PhotoTimetableImporter.parseCoursesFromAiText(unquoted)
                    if (drafts.isEmpty()) {
                        statusTip = "未检测到标准课表表格。如学校课表为图片，可截屏后切至「课表照片」识别。"
                    } else {
                        statusTip = "已提取 ${drafts.size} 条课程，正在进入校对界面..."
                        onExtracted(drafts, "教务系统网页")
                    }
                }
            },
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.accentCoral),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .height(48.dp)
        ) {
            Text("一键提取当前页面课表", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ShareCodeImportContent(
    onBuildShareCode: () -> String?,
    onImportShareCode: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalQingKeColors.current
    var pastedCode by remember { mutableStateOf("") }
    var generatedCode by remember { mutableStateOf<String?>(null) }
    var copiedNotice by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(20.dp),
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "粘贴同学分享的课表口令",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        if (clip.isNotBlank()) pastedCode = clip
                    }) {
                        Text("一键粘贴", fontSize = 12.sp, color = colors.accentCoral, fontWeight = FontWeight.SemiBold)
                    }
                }
                Text(
                    "同班同学只需一人导入，生成口令发到群里，全班一键粘贴即可复用整套课表。",
                    fontSize = 12.sp,
                    color = colors.textSecondary
                )
                OutlinedTextField(
                    value = pastedCode,
                    onValueChange = { pastedCode = it },
                    placeholder = { Text("粘贴以 QINGKE1: 开头的分享口令...") },
                    minLines = 3,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (pastedCode.isNotBlank()) {
                        OutlinedButton(onClick = { pastedCode = "" }, shape = RoundedCornerShape(14.dp)) {
                            Text("清空")
                        }
                    }
                    Button(
                        onClick = { onImportShareCode(pastedCode) },
                        enabled = pastedCode.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentCoral),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("解析口令并校对导入", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        LiquidGlassSurface(
            shape = RoundedCornerShape(20.dp),
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("分享我的当前课表", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                OutlinedButton(
                    onClick = {
                        val code = onBuildShareCode()
                        generatedCode = code
                        if (code != null) {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("轻刻课表口令", code))
                            copiedNotice = true
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("生成并复制课表分享口令")
                }
                if (generatedCode != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.canvas.copy(alpha = 0.7f))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = generatedCode!!.take(48) + "...",
                            fontSize = 11.sp,
                            color = colors.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = colors.accentCoral, modifier = Modifier.size(16.dp))
                    }
                    if (copiedNotice) {
                        Text("已复制到剪贴板，可直接发送给同学或室友！", fontSize = 11.sp, color = Color(0xFF25A85C))
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun CropSliderRow(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit
) {
    val colors = LocalQingKeColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, fontSize = 11.sp, color = colors.textSecondary, modifier = Modifier.width(56.dp))
        Slider(value = value, onValueChange = onValueChange, valueRange = 0f..0.40f, modifier = Modifier.weight(1f))
        Text(text = "${(value * 100).toInt()}%", fontSize = 11.sp, color = colors.textMuted, modifier = Modifier.width(34.dp))
    }
}
