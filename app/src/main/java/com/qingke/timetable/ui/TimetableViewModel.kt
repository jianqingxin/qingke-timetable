package com.qingke.timetable.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.qingke.timetable.QingKeApplication
import com.qingke.timetable.data.BackdropStyle
import com.qingke.timetable.data.CourseEntity
import com.qingke.timetable.data.CourseSessionEntity
import com.qingke.timetable.data.CourseTaskEntity
import com.qingke.timetable.data.FriendScheduleEntity
import com.qingke.timetable.data.OverrideType
import com.qingke.timetable.data.ScheduleOverrideEntity
import com.qingke.timetable.data.SemesterEntity
import com.qingke.timetable.data.SessionDraft
import com.qingke.timetable.data.ThemeMode
import com.qingke.timetable.data.TimeSlotEntity
import com.qingke.timetable.data.UserSettings
import com.qingke.timetable.data.VenueTimeRuleEntity
import com.qingke.timetable.domain.TimetableEngine
import com.qingke.timetable.importer.IcsExporter
import com.qingke.timetable.importer.ImportedCourseDraft
import com.qingke.timetable.importer.ImportedSemesterMeta
import com.qingke.timetable.importer.ImportedTimeSlotDraft
import com.qingke.timetable.importer.ImportedVenueRuleDraft
import com.qingke.timetable.importer.PhotoCropTransform
import com.qingke.timetable.importer.PhotoTimetableImporter
import com.qingke.timetable.importer.ShareCodeCodec
import com.qingke.timetable.notification.ReminderScheduler
import com.qingke.timetable.widget.TimetableWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

enum class MainTab(val label: String) {
    WEEK("课表"),
    TODAY("今日"),
    TASKS("伴学"),
    SETTINGS("设置")
}

data class TimetableUiState(
    val isLoading: Boolean = true,
    val semesters: List<SemesterEntity> = emptyList(),
    val activeSemester: SemesterEntity? = null,
    val timeSlots: List<TimeSlotEntity> = emptyList(),
    val venueTimeRules: List<VenueTimeRuleEntity> = emptyList(),
    val courses: List<CourseEntity> = emptyList(),
    val sessions: List<CourseSessionEntity> = emptyList(),
    val overrides: List<ScheduleOverrideEntity> = emptyList(),
    val tasks: List<CourseTaskEntity> = emptyList(),
    val friends: List<FriendScheduleEntity> = emptyList(),
    val settings: UserSettings = UserSettings(),
    val currentWeek: Int = 1,
    val selectedWeek: Int = 1,
    val today: LocalDate = LocalDate.now()
)

data class ImportWorkflowState(
    // Entry 1: Course timetable photo
    val isRecognizing: Boolean = false,
    val selectedPhotoUri: Uri? = null,
    val photoTransform: PhotoCropTransform = PhotoCropTransform(),
    val drafts: List<ImportedCourseDraft> = emptyList(),
    val detectedSemesterMeta: ImportedSemesterMeta = ImportedSemesterMeta(),
    val bundledTimeSlots: List<ImportedTimeSlotDraft> = emptyList(),
    val bundledVenueRules: List<ImportedVenueRuleDraft> = emptyList(),
    val errorMessage: String? = null,
    val statusMessage: String? = null,

    // Entry 2: Bell schedule / class times photo (with multi-building venue rules)
    val isRecognizingBell: Boolean = false,
    val bellPhotoUri: Uri? = null,
    val bellPhotoTransform: PhotoCropTransform = PhotoCropTransform(),
    val bellTimeSlots: List<ImportedTimeSlotDraft> = emptyList(),
    val bellVenueRules: List<ImportedVenueRuleDraft> = emptyList(),
    val bellErrorMessage: String? = null,
    val bellStatusMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class TimetableViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as QingKeApplication
    private val repo = app.repository
    private val prefs = app.preferences

    private val _selectedWeek = MutableStateFlow<Int?>(null)
    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _importState = MutableStateFlow(ImportWorkflowState())
    val importState: StateFlow<ImportWorkflowState> = _importState.asStateFlow()

    private val activeSemesterFlow = repo.observeActiveSemester()

    val uiState: StateFlow<TimetableUiState> = activeSemesterFlow
        .flatMapLatest { semester ->
            if (semester == null) {
                flowOf(TimetableUiState(isLoading = true))
            } else {
                combine(
                    repo.observeSemesters(),
                    repo.observeTimeSlots(semester.id),
                    repo.observeVenueTimeRules(semester.id),
                    repo.observeCourses(semester.id),
                    repo.observeSessions(semester.id),
                    repo.observeOverrides(semester.id),
                    repo.observeTasks(semester.id),
                    repo.observeFriends(),
                    prefs.settings,
                    _selectedWeek
                ) { values ->
                    @Suppress("UNCHECKED_CAST")
                    val semesters = values[0] as List<SemesterEntity>
                    @Suppress("UNCHECKED_CAST")
                    val slots = values[1] as List<TimeSlotEntity>
                    @Suppress("UNCHECKED_CAST")
                    val venueRules = values[2] as List<VenueTimeRuleEntity>
                    @Suppress("UNCHECKED_CAST")
                    val courses = values[3] as List<CourseEntity>
                    @Suppress("UNCHECKED_CAST")
                    val sessions = values[4] as List<CourseSessionEntity>
                    @Suppress("UNCHECKED_CAST")
                    val overrides = values[5] as List<ScheduleOverrideEntity>
                    @Suppress("UNCHECKED_CAST")
                    val tasks = values[6] as List<CourseTaskEntity>
                    @Suppress("UNCHECKED_CAST")
                    val friends = values[7] as List<FriendScheduleEntity>
                    val settings = values[8] as UserSettings
                    val userPickedWeek = values[9] as Int?

                    val today = LocalDate.now()
                    val startMonday = TimetableEngine.parseStartMonday(semester)
                    val computedCurrentWeek = TimetableEngine.weekNumberForDate(startMonday, today)
                        .coerceIn(1, semester.totalWeeks)
                    val shownWeek = (userPickedWeek ?: computedCurrentWeek)
                        .coerceIn(1, semester.totalWeeks)

                    TimetableUiState(
                        isLoading = false,
                        semesters = semesters,
                        activeSemester = semester,
                        timeSlots = slots,
                        venueTimeRules = venueRules,
                        courses = courses,
                        sessions = sessions,
                        overrides = overrides,
                        tasks = tasks,
                        friends = friends,
                        settings = settings,
                        currentWeek = computedCurrentWeek,
                        selectedWeek = shownWeek,
                        today = today
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = TimetableUiState(isLoading = true)
        )

    init {
        viewModelScope.launch {
            repo.ensureSeeded()
            refreshWidgetAndReminders()
        }
    }

    fun selectWeek(week: Int) {
        val maxW = uiState.value.activeSemester?.totalWeeks ?: 20
        _selectedWeek.value = week.coerceIn(1, maxW)
    }

    fun jumpToCurrentWeek() {
        _selectedWeek.value = uiState.value.currentWeek
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    private fun postToast(msg: String) {
        _toastMessage.value = msg
    }

    private fun refreshWidgetAndReminders() {
        viewModelScope.launch {
            runCatching { TimetableWidgetProvider.requestUpdate(app) }
            runCatching { ReminderScheduler.scheduleUpcomingReminders(app) }
        }
    }

    // Course CRUD
    fun saveCourse(
        existingCourse: CourseEntity?,
        name: String,
        teacher: String,
        credits: Float,
        colorIndex: Int,
        note: String,
        sessions: List<SessionDraft>
    ) {
        val semesterId = uiState.value.activeSemester?.id ?: return
        if (name.isBlank()) {
            postToast("请输入课程名称")
            return
        }
        viewModelScope.launch {
            repo.saveCourseWithSessions(
                semesterId = semesterId,
                existingCourse = existingCourse,
                name = name,
                teacher = teacher,
                credits = credits,
                colorIndex = colorIndex,
                note = note,
                sessions = sessions
            )
            postToast(if (existingCourse == null) "已添加「$name」" else "已更新「$name」")
            refreshWidgetAndReminders()
        }
    }

    fun deleteCourse(course: CourseEntity) {
        viewModelScope.launch {
            repo.deleteCourse(course)
            postToast("已删除「${course.name}」")
            refreshWidgetAndReminders()
        }
    }

    fun clearCurrentSemesterCourses() {
        val semesterId = uiState.value.activeSemester?.id ?: return
        viewModelScope.launch {
            repo.clearSemesterCourses(semesterId)
            postToast("已清空当前学期所有课程")
            refreshWidgetAndReminders()
        }
    }

    fun recordAttendance(course: CourseEntity, present: Boolean) {
        viewModelScope.launch {
            repo.recordAttendance(course, present)
            postToast(if (present) "已记录一次签到" else "已记录一次缺勤")
        }
    }

    fun moveSessionPermanently(
        session: CourseSessionEntity,
        newDayOfWeek: Int,
        newStartPeriod: Int,
        newEndPeriod: Int
    ) {
        viewModelScope.launch {
            repo.moveSessionPermanently(session, newDayOfWeek, newStartPeriod, newEndPeriod)
            postToast("已更新为${TimetableEngine.dayOfWeekShortLabel(newDayOfWeek)} 第$newStartPeriod-${newEndPeriod}节")
            refreshWidgetAndReminders()
        }
    }

    // Overrides
    fun addDaySwapOverride(dateIso: String, mappedDayOfWeek: Int, note: String) {
        val semesterId = uiState.value.activeSemester?.id ?: return
        viewModelScope.launch {
            repo.addOverride(
                ScheduleOverrideEntity(
                    semesterId = semesterId,
                    dateIso = dateIso,
                    type = OverrideType.DAY_SWAP.name,
                    mappedDayOfWeek = mappedDayOfWeek,
                    note = note.trim()
                )
            )
            postToast("已设置 $dateIso 按${TimetableEngine.dayOfWeekShortLabel(mappedDayOfWeek)}课表上课")
            refreshWidgetAndReminders()
        }
    }

    fun addDayOffOverride(dateIso: String, note: String) {
        val semesterId = uiState.value.activeSemester?.id ?: return
        viewModelScope.launch {
            repo.addOverride(
                ScheduleOverrideEntity(
                    semesterId = semesterId,
                    dateIso = dateIso,
                    type = OverrideType.DAY_OFF.name,
                    note = note.trim().ifBlank { "放假无课" }
                )
            )
            postToast("已设置 $dateIso 放假停课")
            refreshWidgetAndReminders()
        }
    }

    fun cancelSingleSession(dateIso: String, sessionId: Long, note: String = "单次停课") {
        val semesterId = uiState.value.activeSemester?.id ?: return
        viewModelScope.launch {
            repo.addOverride(
                ScheduleOverrideEntity(
                    semesterId = semesterId,
                    dateIso = dateIso,
                    type = OverrideType.SESSION_CANCEL.name,
                    targetSessionId = sessionId,
                    note = note
                )
            )
            postToast("已将该节课在 $dateIso 标记为停课")
            refreshWidgetAndReminders()
        }
    }

    fun moveSingleSession(
        dateIso: String,
        sessionId: Long,
        newLocation: String,
        newStartPeriod: Int,
        newEndPeriod: Int,
        note: String = "临时调课"
    ) {
        val semesterId = uiState.value.activeSemester?.id ?: return
        viewModelScope.launch {
            repo.addOverride(
                ScheduleOverrideEntity(
                    semesterId = semesterId,
                    dateIso = dateIso,
                    type = OverrideType.SESSION_MOVE.name,
                    targetSessionId = sessionId,
                    newLocation = newLocation.trim(),
                    newStartPeriod = newStartPeriod,
                    newEndPeriod = newEndPeriod,
                    note = note
                )
            )
            postToast("已为 $dateIso 应用临时教室/节次调整")
            refreshWidgetAndReminders()
        }
    }

    fun deleteOverride(override: ScheduleOverrideEntity) {
        viewModelScope.launch {
            repo.deleteOverride(override)
            postToast("已撤销该条调休/变动记录")
            refreshWidgetAndReminders()
        }
    }

    // Venue-specific bell schedule rules
    fun addVenueTimeRule(
        venueLabel: String,
        locationKeywords: String,
        periodIndex: Int,
        startTime: String,
        endTime: String,
        note: String
    ) {
        val semesterId = uiState.value.activeSemester?.id ?: return
        if (venueLabel.isBlank() || locationKeywords.isBlank()) {
            postToast("请填写场地名称与匹配关键词")
            return
        }
        viewModelScope.launch {
            repo.addVenueTimeRule(
                VenueTimeRuleEntity(
                    semesterId = semesterId,
                    venueLabel = venueLabel.trim(),
                    locationKeywords = locationKeywords.trim(),
                    periodIndex = periodIndex.coerceIn(1, 12),
                    startTime = startTime.trim(),
                    endTime = endTime.trim(),
                    note = note.trim()
                )
            )
            postToast("已添加「$venueLabel」第${periodIndex}节特殊作息")
            refreshWidgetAndReminders()
        }
    }

    fun deleteVenueTimeRule(rule: VenueTimeRuleEntity) {
        viewModelScope.launch {
            repo.deleteVenueTimeRule(rule)
            postToast("已删除该场地作息规则")
            refreshWidgetAndReminders()
        }
    }

    // Tasks
    fun saveTask(task: CourseTaskEntity) {
        viewModelScope.launch {
            repo.saveTask(task)
            postToast("已保存「${task.title}」")
        }
    }

    fun toggleTaskDone(task: CourseTaskEntity) {
        viewModelScope.launch {
            repo.toggleTaskDone(task)
        }
    }

    fun deleteTask(task: CourseTaskEntity) {
        viewModelScope.launch {
            repo.deleteTask(task)
            postToast("已删除任务")
        }
    }

    // Semester & TimeSlot Management
    fun updateActiveSemester(name: String, startMondayIso: String, totalWeeks: Int) {
        val current = uiState.value.activeSemester ?: return
        viewModelScope.launch {
            repo.updateSemester(
                current.copy(
                    name = name.ifBlank { current.name },
                    startMondayIso = startMondayIso,
                    totalWeeks = totalWeeks.coerceIn(1, 30)
                )
            )
            _selectedWeek.value = null
            postToast("学期信息已更新")
            refreshWidgetAndReminders()
        }
    }

    fun createSemester(name: String, startMondayIso: String, totalWeeks: Int) {
        viewModelScope.launch {
            repo.createSemester(name, startMondayIso, totalWeeks)
            _selectedWeek.value = 1
            postToast("已新建并切换到「$name」")
            refreshWidgetAndReminders()
        }
    }

    fun switchSemester(semesterId: Long) {
        viewModelScope.launch {
            repo.switchSemester(semesterId)
            _selectedWeek.value = null
            refreshWidgetAndReminders()
        }
    }

    fun updateTimeSlot(slot: TimeSlotEntity, start: String, end: String) {
        viewModelScope.launch {
            repo.updateTimeSlot(slot.copy(startTime = start.trim(), endTime = end.trim()))
            postToast("第${slot.periodIndex}节时间已保存")
            refreshWidgetAndReminders()
        }
    }

    // Preferences & Liquid Glass Appearance
    fun setThemeMode(mode: ThemeMode) = prefs.update { it.copy(themeMode = mode) }
    fun setBackdropStyle(style: BackdropStyle) = prefs.update { it.copy(backdropStyle = style) }
    fun setWallpaperBlur(blurDp: Float) = prefs.update { it.copy(wallpaperBlurDp = blurDp.coerceIn(0f, 32f)) }
    fun setGlassIntensity(intensity: Float) = prefs.update { it.copy(glassIntensity = intensity.coerceIn(0.35f, 1.0f)) }
    fun setGyroSpecularEnabled(enabled: Boolean) = prefs.update { it.copy(gyroSpecularEnabled = enabled) }
    fun setShowWeekends(show: Boolean) = prefs.update { it.copy(showWeekends = show) }
    fun setShowNonCurrentWeek(show: Boolean) = prefs.update { it.copy(showNonCurrentWeekCourses = show) }

    fun saveCustomWallpaper(uri: Uri) {
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(app.filesDir, "backdrop").apply { mkdirs() }
                    val dest = File(dir, "wallpaper_${System.currentTimeMillis()}.jpg")
                    dir.listFiles()?.forEach { old -> if (old != dest) old.delete() }
                    app.contentResolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("无法读取所选图片")
                    dest.absolutePath
                }.getOrNull()
            }
            if (savedPath != null) {
                prefs.update {
                    it.copy(
                        customWallpaperPath = savedPath,
                        backdropStyle = BackdropStyle.CUSTOM_PHOTO
                    )
                }
                postToast("已应用自定义课表壁纸")
            } else {
                postToast("壁纸读取失败，请重试")
            }
        }
    }

    fun setReminderConfig(enabled: Boolean, minutesBefore: Int) {
        prefs.update { it.copy(reminderEnabled = enabled, reminderMinutesBefore = minutesBefore) }
        refreshWidgetAndReminders()
    }

    fun setEveningPreviewConfig(enabled: Boolean, hour: Int, minute: Int) {
        prefs.update {
            it.copy(
                eveningPreviewEnabled = enabled,
                eveningPreviewHour = hour.coerceIn(19, 23),
                eveningPreviewMinute = minute.coerceIn(0, 59)
            )
        }
        refreshWidgetAndReminders()
    }

    fun setOngoingCapsuleEnabled(enabled: Boolean) {
        prefs.update { it.copy(ongoingCapsuleEnabled = enabled) }
        refreshWidgetAndReminders()
        postToast(if (enabled) "已开启通知栏常驻「下节课胶囊」" else "已关闭通知栏常驻胶囊")
    }

    fun updateCourseNextMemo(course: CourseEntity, memo: String) {
        viewModelScope.launch {
            repo.updateCourseNextMemo(course.id, memo)
            postToast(if (memo.isBlank()) "已清除「${course.name}」随堂便签" else "已保存下节课提醒便签")
            refreshWidgetAndReminders()
        }
    }

    fun addFriendByShareCode(name: String, rawCode: String): Boolean {
        val decoded = ShareCodeCodec.decodeBundle(rawCode)
        return decoded.fold(
            onSuccess = { bundle ->
                if (bundle.drafts.isEmpty()) {
                    postToast("该口令中没有课程数据")
                    return false
                }
                val displayName = name.trim().ifBlank { bundle.semesterName.take(10) }
                val colorIdx = uiState.value.friends.size % 10
                viewModelScope.launch {
                    repo.saveFriend(displayName, rawCode.trim(), colorIdx)
                    postToast("已添加好友「$displayName」的课表（${bundle.drafts.size} 节）")
                }
                true
            },
            onFailure = {
                postToast("好友口令解析失败，请确认完整复制了口令")
                false
            }
        )
    }

    fun deleteFriend(friend: FriendScheduleEntity) {
        viewModelScope.launch {
            repo.deleteFriend(friend)
            postToast("已移除好友「${friend.name}」")
        }
    }

    fun updateAiConfig(baseUrl: String, apiKey: String, model: String) {
        prefs.update {
            it.copy(
                aiBaseUrl = baseUrl.trim(),
                aiApiKey = apiKey.trim(),
                aiModel = model.trim()
            )
        }
        postToast("AI 识图配置已保存")
    }

    fun updateSavedPortalUrl(url: String) {
        prefs.update { it.copy(savedPortalUrl = url.trim()) }
    }

    // === Import Entry 1: Course Timetable Photo ===
    fun selectImportPhoto(uri: Uri?) {
        _importState.value = _importState.value.copy(
            selectedPhotoUri = uri,
            photoTransform = PhotoCropTransform(),
            errorMessage = null,
            statusMessage = if (uri != null) "已选择课表照片，可旋转/裁剪后点击「AI 一键识别」" else null
        )
    }

    fun updatePhotoTransform(transform: PhotoCropTransform) {
        _importState.value = _importState.value.copy(photoTransform = transform.normalized())
    }

    fun recognizeSelectedPhoto() {
        val uri = _importState.value.selectedPhotoUri
        if (uri == null) {
            _importState.value = _importState.value.copy(errorMessage = "请先从相册选择或拍摄一张课表照片")
            return
        }
        val settings = uiState.value.settings
        val transform = _importState.value.photoTransform
        _importState.value = _importState.value.copy(
            isRecognizing = true,
            errorMessage = null,
            statusMessage = "正在识别课表照片中的课程、教室、周次与学期开学信息..."
        )
        viewModelScope.launch {
            val result = PhotoTimetableImporter.recognizeTimetableFromUri(
                context = app,
                imageUri = uri,
                baseUrl = settings.aiBaseUrl,
                apiKey = settings.aiApiKey,
                model = settings.aiModel,
                transform = transform
            )
            result.onSuccess { bundle ->
                val metaNote = buildString {
                    bundle.semesterMeta.startMondayIso?.let { append(" · 识别开学日期 $it") }
                    bundle.semesterMeta.totalWeeks?.let { append(" · 共${it}周") }
                }
                _importState.value = _importState.value.copy(
                    isRecognizing = false,
                    drafts = bundle.courses,
                    detectedSemesterMeta = bundle.semesterMeta,
                    errorMessage = null,
                    statusMessage = "识别完成！共 ${bundle.courses.size} 条课程$metaNote，核对后点击确认导入"
                )
            }.onFailure { err ->
                _importState.value = _importState.value.copy(
                    isRecognizing = false,
                    errorMessage = err.message ?: "识别失败，请检查网络或 API 配置",
                    statusMessage = null
                )
            }
        }
    }

    fun loadDemoRecognizedDrafts() {
        val sample = PhotoTimetableImporter.sampleRecognizedDrafts()
        _importState.value = _importState.value.copy(
            isRecognizing = false,
            drafts = sample,
            errorMessage = null,
            statusMessage = "已载入示例课表识别结果（${sample.size} 节课），可逐条编辑后导入"
        )
    }

    fun loadDraftsFromExternal(drafts: List<ImportedCourseDraft>, sourceLabel: String) {
        _importState.value = _importState.value.copy(
            isRecognizing = false,
            drafts = drafts,
            errorMessage = if (drafts.isEmpty()) "未从「$sourceLabel」提取到有效课程" else null,
            statusMessage = if (drafts.isNotEmpty()) "已从「$sourceLabel」提取 ${drafts.size} 条课程，请核对后导入" else null
        )
    }

    fun addEmptyDraft() {
        val newDraft = ImportedCourseDraft(
            name = "",
            teacher = "",
            location = "",
            dayOfWeek = 1,
            startPeriod = 1,
            endPeriod = 2,
            weeksSpec = "1-16"
        )
        _importState.value = _importState.value.copy(
            drafts = listOf(newDraft) + _importState.value.drafts,
            errorMessage = null
        )
    }

    fun updateDraft(updated: ImportedCourseDraft) {
        _importState.value = _importState.value.copy(
            drafts = _importState.value.drafts.map { if (it.id == updated.id) updated else it }
        )
    }

    fun removeDraft(draftId: String) {
        _importState.value = _importState.value.copy(
            drafts = _importState.value.drafts.filterNot { it.id == draftId }
        )
    }

    fun commitImportedDrafts(replaceExisting: Boolean, applySemesterMeta: Boolean = true, onDone: () -> Unit) {
        val activeSem = uiState.value.activeSemester ?: return
        val stateSnapshot = _importState.value
        val validDrafts = stateSnapshot.drafts.filter { it.name.isNotBlank() }
        if (validDrafts.isEmpty()) {
            postToast("没有可导入的有效课程（请至少填写课程名）")
            return
        }
        val meta = stateSnapshot.detectedSemesterMeta
        val bundledSlots = stateSnapshot.bundledTimeSlots
        val bundledRules = stateSnapshot.bundledVenueRules
        viewModelScope.launch {
            if (applySemesterMeta && (meta.startMondayIso != null || meta.totalWeeks != null || meta.semesterName != null)) {
                val parsedMonday = meta.startMondayIso?.let {
                    runCatching { TimetableEngine.mondayOfWeek(LocalDate.parse(it, TimetableEngine.ISO_DATE)) }.getOrNull()
                        ?.format(TimetableEngine.ISO_DATE)
                } ?: activeSem.startMondayIso
                repo.updateSemester(
                    activeSem.copy(
                        name = meta.semesterName ?: activeSem.name,
                        startMondayIso = parsedMonday,
                        totalWeeks = meta.totalWeeks ?: activeSem.totalWeeks
                    )
                )
            }
            if (applySemesterMeta && (bundledSlots.isNotEmpty() || bundledRules.isNotEmpty())) {
                repo.applyBellSchedule(activeSem.id, bundledSlots, bundledRules, replaceVenueRules = true)
            }
            val count = repo.importCourseDrafts(activeSem.id, validDrafts, replaceExisting)
            _importState.value = _importState.value.copy(
                drafts = emptyList(),
                detectedSemesterMeta = ImportedSemesterMeta(),
                bundledTimeSlots = emptyList(),
                bundledVenueRules = emptyList(),
                statusMessage = null
            )
            val bellNote = if (applySemesterMeta && (bundledSlots.isNotEmpty() || bundledRules.isNotEmpty())) {
                "，并同步套用了作息与分场地时间"
            } else ""
            postToast("成功导入 $count 条课程时段$bellNote！")
            refreshWidgetAndReminders()
            onDone()
        }
    }

    // === Import Entry 2: Bell Schedule / Class Times Photo ===
    fun selectBellPhoto(uri: Uri?) {
        _importState.value = _importState.value.copy(
            bellPhotoUri = uri,
            bellPhotoTransform = PhotoCropTransform(),
            bellErrorMessage = null,
            bellStatusMessage = if (uri != null) "已选择作息时间表照片，点击「AI 识别作息与分场地时间」" else null
        )
    }

    fun updateBellPhotoTransform(transform: PhotoCropTransform) {
        _importState.value = _importState.value.copy(bellPhotoTransform = transform.normalized())
    }

    fun recognizeBellSchedulePhoto() {
        val uri = _importState.value.bellPhotoUri
        if (uri == null) {
            _importState.value = _importState.value.copy(bellErrorMessage = "请先从相册选择或拍摄学校作息时间表照片")
            return
        }
        val settings = uiState.value.settings
        val transform = _importState.value.bellPhotoTransform
        _importState.value = _importState.value.copy(
            isRecognizingBell = true,
            bellErrorMessage = null,
            bellStatusMessage = "正在识别每节上下课时间及不同教学楼/场地的差异作息..."
        )
        viewModelScope.launch {
            val result = PhotoTimetableImporter.recognizeBellScheduleFromUri(
                context = app,
                imageUri = uri,
                baseUrl = settings.aiBaseUrl,
                apiKey = settings.aiApiKey,
                model = settings.aiModel,
                transform = transform
            )
            result.onSuccess { bell ->
                _importState.value = _importState.value.copy(
                    isRecognizingBell = false,
                    bellTimeSlots = bell.timeSlots,
                    bellVenueRules = bell.venueRules,
                    bellErrorMessage = null,
                    bellStatusMessage = "识别完成！共 ${bell.timeSlots.size} 个基础节次、${bell.venueRules.size} 条分场地作息规则"
                )
            }.onFailure { err ->
                _importState.value = _importState.value.copy(
                    isRecognizingBell = false,
                    bellErrorMessage = err.message ?: "作息时间识别失败",
                    bellStatusMessage = null
                )
            }
        }
    }

    fun loadSampleMultiVenueBellSchedule() {
        val sample = PhotoTimetableImporter.sampleMultiVenueBellSchedule()
        _importState.value = _importState.value.copy(
            isRecognizingBell = false,
            bellTimeSlots = sample.timeSlots,
            bellVenueRules = sample.venueRules,
            bellErrorMessage = null,
            bellStatusMessage = "已载入分教学楼作息模板（含 1教 / 2教 / 操场 / 实验楼规则），可按需微调后应用"
        )
    }

    fun updateBellSlotDraft(updated: ImportedTimeSlotDraft) {
        _importState.value = _importState.value.copy(
            bellTimeSlots = _importState.value.bellTimeSlots.map { if (it.id == updated.id) updated else it }
        )
    }

    fun addBellVenueRuleDraft() {
        val next = ImportedVenueRuleDraft(
            venueLabel = "2教",
            locationKeywords = "2教,2号教学楼",
            periodIndex = 3,
            startTime = "10:30",
            endTime = "11:15"
        )
        _importState.value = _importState.value.copy(
            bellVenueRules = listOf(next) + _importState.value.bellVenueRules
        )
    }

    fun updateBellVenueRuleDraft(updated: ImportedVenueRuleDraft) {
        _importState.value = _importState.value.copy(
            bellVenueRules = _importState.value.bellVenueRules.map { if (it.id == updated.id) updated else it }
        )
    }

    fun removeBellVenueRuleDraft(ruleId: String) {
        _importState.value = _importState.value.copy(
            bellVenueRules = _importState.value.bellVenueRules.filterNot { it.id == ruleId }
        )
    }

    fun commitImportedBellSchedule(onDone: () -> Unit) {
        val semesterId = uiState.value.activeSemester?.id ?: return
        val slots = _importState.value.bellTimeSlots
        val rules = _importState.value.bellVenueRules.filter { it.venueLabel.isNotBlank() && it.locationKeywords.isNotBlank() }
        if (slots.isEmpty() && rules.isEmpty()) {
            postToast("暂无可应用的作息时间配置")
            return
        }
        viewModelScope.launch {
            repo.applyBellSchedule(semesterId, slots, rules, replaceVenueRules = true)
            _importState.value = _importState.value.copy(
                bellTimeSlots = emptyList(),
                bellVenueRules = emptyList(),
                bellStatusMessage = null
            )
            postToast("已应用 ${slots.size} 节作息时间与 ${rules.size} 条场地规则！")
            refreshWidgetAndReminders()
            onDone()
        }
    }

    // Share code 2.0 (packs courses + semester start + total weeks + bell slots + venue rules) & ICS export
    fun buildShareCode(): String? {
        val state = uiState.value
        val sem = state.activeSemester ?: return null
        return ShareCodeCodec.encodeFull(sem, state.courses, state.sessions, state.timeSlots, state.venueTimeRules)
    }

    fun importFromShareCode(code: String): Boolean {
        val decoded = ShareCodeCodec.decodeBundle(code)
        return decoded.fold(
            onSuccess = { bundle ->
                val hasExtras = bundle.startMondayIso != null ||
                    bundle.totalWeeks != null ||
                    bundle.timeSlots.isNotEmpty() ||
                    bundle.venueRules.isNotEmpty()
                val extraDesc = buildList {
                    bundle.startMondayIso?.let { add("开学 $it") }
                    bundle.totalWeeks?.let { add("共 ${it} 周") }
                    if (bundle.timeSlots.isNotEmpty()) add("${bundle.timeSlots.size} 节作息")
                    if (bundle.venueRules.isNotEmpty()) add("${bundle.venueRules.size} 条场地时间")
                }.joinToString(" · ")
                _importState.value = _importState.value.copy(
                    isRecognizing = false,
                    drafts = bundle.drafts,
                    detectedSemesterMeta = ImportedSemesterMeta(
                        semesterName = bundle.semesterName,
                        startMondayIso = bundle.startMondayIso,
                        totalWeeks = bundle.totalWeeks
                    ),
                    bundledTimeSlots = bundle.timeSlots,
                    bundledVenueRules = bundle.venueRules,
                    errorMessage = if (bundle.drafts.isEmpty()) "口令中未包含有效课程" else null,
                    statusMessage = if (bundle.drafts.isNotEmpty()) {
                        if (hasExtras) {
                            "已解析口令 2.0：${bundle.drafts.size} 条课程（含 $extraDesc），一键即可全套导入"
                        } else {
                            "已从口令「${bundle.semesterName}」提取 ${bundle.drafts.size} 条课程，请核对后导入"
                        }
                    } else null
                )
                true
            },
            onFailure = {
                postToast("分享口令解析失败，请确认粘贴完整")
                false
            }
        )
    }

    fun exportIcsCalendar() {
        val state = uiState.value
        val sem = state.activeSemester ?: return
        val res = IcsExporter.exportAndShare(
            context = app,
            semester = sem,
            courses = state.courses,
            sessions = state.sessions,
            overrides = state.overrides,
            timeSlots = state.timeSlots,
            reminderMinutes = state.settings.reminderMinutesBefore,
            venueTimeRules = state.venueTimeRules
        )
        res.onSuccess {
            postToast("已生成标准 .ics 日历文件")
        }.onFailure { err ->
            postToast("导出失败：${err.message}")
        }
    }
}
