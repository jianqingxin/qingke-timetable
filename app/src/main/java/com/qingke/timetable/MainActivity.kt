package com.qingke.timetable

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qingke.timetable.data.CourseEntity
import com.qingke.timetable.data.ThemeMode
import com.qingke.timetable.domain.PeriodCluster
import com.qingke.timetable.ui.MainTab
import com.qingke.timetable.ui.TimetableViewModel
import com.qingke.timetable.ui.components.AuroraWallpaperBackdrop
import com.qingke.timetable.ui.components.CourseDetailSheet
import com.qingke.timetable.ui.components.CourseEditorSheet
import com.qingke.timetable.ui.components.FloatingActionDockOverlay
import com.qingke.timetable.ui.components.FriendRadarSheet
import com.qingke.timetable.ui.components.LocalGlassIntensity
import com.qingke.timetable.ui.components.LocalHazeState
import com.qingke.timetable.ui.components.LocalLiquidTilt
import com.qingke.timetable.ui.components.OverrideEditorSheet
import com.qingke.timetable.ui.components.WeekPickerSheet
import com.qingke.timetable.ui.components.rememberDeviceTiltState
import com.qingke.timetable.ui.screens.ImportHubScreen
import com.qingke.timetable.ui.screens.SettingsScreen
import com.qingke.timetable.ui.screens.TasksScreen
import com.qingke.timetable.ui.screens.TodayScreen
import com.qingke.timetable.ui.screens.WeekTimetableScreen
import com.qingke.timetable.ui.theme.LocalQingKeColors
import com.qingke.timetable.ui.theme.QingKeTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze

class MainActivity : ComponentActivity() {
    private val viewModel: TimetableViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Best-effort notification opt-in */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val importState by viewModel.importState.collectAsStateWithLifecycle()
            val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
            // Pass State<Offset> (never read .value here!) so tilt changes NEVER recompose root!
            val tiltState = rememberDeviceTiltState(enabled = uiState.settings.gyroSpecularEnabled)
            val hazeState = remember { HazeState() }

            val isDark = when (uiState.settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            // Keep system status bar & navigation bar icons crisp white in dark mode, dark in light mode,
            // and sync the underlying window background so no white border ever flashes behind modals.
            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
                window.setBackgroundDrawable(
                    ColorDrawable(if (isDark) 0xFF0C0C0F.toInt() else 0xFFF6F7FA.toInt())
                )
            }

            QingKeTheme(themeMode = uiState.settings.themeMode) {
                CompositionLocalProvider(
                    LocalLiquidTilt provides tiltState,
                    LocalGlassIntensity provides uiState.settings.glassIntensity,
                    LocalHazeState provides hazeState
                ) {
                    var showLaunchSplash by remember { mutableStateOf(true) }
                    var revealProgress by remember { mutableStateOf(0f) }
                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    if (showLaunchSplash) {
                                        val s = 0.975f + 0.025f * revealProgress
                                        scaleX = s
                                        scaleY = s
                                    }
                                }
                        ) {
                            QingKeAppRoot(
                                viewModel = viewModel,
                                uiState = uiState,
                                importState = importState,
                                toastMessage = toastMessage,
                                hazeState = hazeState
                            )
                        }
                        if (showLaunchSplash) {
                            com.qingke.timetable.ui.components.LaunchSplashOverlay(
                                onProgressChange = { revealProgress = it },
                                onFinished = {
                                    revealProgress = 1f
                                    showLaunchSplash = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QingKeAppRoot(
    viewModel: TimetableViewModel,
    uiState: com.qingke.timetable.ui.TimetableUiState,
    importState: com.qingke.timetable.ui.ImportWorkflowState,
    toastMessage: String?,
    hazeState: HazeState
) {
    val colors = LocalQingKeColors.current
    var selectedTab by remember { mutableStateOf(MainTab.WEEK) }
    var isQuickActionsOpen by remember { mutableStateOf(false) }
    var showImportHub by remember { mutableStateOf(false) }
    var showWeekPicker by remember { mutableStateOf(false) }
    var showOverrideSheet by remember { mutableStateOf(false) }
    var showFriendRadar by remember { mutableStateOf(false) }
    var selectedClusterForDetail by remember { mutableStateOf<PeriodCluster?>(null) }

    var showCourseEditor by remember { mutableStateOf(false) }
    var editingCourse by remember { mutableStateOf<CourseEntity?>(null) }
    var editorDefaultDow by remember { mutableIntStateOf(1) }
    var editorDefaultPeriod by remember { mutableIntStateOf(1) }

    var preselectedCourseForTask by remember { mutableStateOf<CourseEntity?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        if (!toastMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(toastMessage)
            viewModel.clearToast()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        // Content layer wrapped in `Modifier.haze(hazeState)` so floating Liquid Glass dock
        // and menus perform REAL hardware backdrop blur of the aurora AND scrolling courses!
        // Explicitly provide `LocalHazeState provides null` inside this subtree so NO descendant
        // can ever accidentally nest `hazeChild` inside its own `haze` ancestor.
        CompositionLocalProvider(LocalHazeState provides null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .haze(state = hazeState)
            ) {
                AuroraWallpaperBackdrop(
                    style = uiState.settings.backdropStyle,
                    customWallpaperPath = uiState.settings.customWallpaperPath,
                    wallpaperBlurDp = uiState.settings.wallpaperBlurDp
                )

                if (uiState.isLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    // Smooth vertical slide+fade between Main Tabs and Import Hub
                    AnimatedContent(
                        targetState = showImportHub,
                        transitionSpec = {
                            if (targetState) {
                                (slideInVertically(
                                    initialOffsetY = { it / 4 },
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) + fadeIn(tween(180))) togetherWith fadeOut(tween(120))
                            } else {
                                fadeIn(tween(160)) togetherWith (slideOutVertically(
                                    targetOffsetY = { it / 4 },
                                    animationSpec = tween(160)
                                ) + fadeOut(tween(130)))
                            }
                        },
                        label = "importHubTransition"
                    ) { inImport ->
                        if (inImport) {
                            ImportHubScreen(
                                importState = importState,
                                settings = uiState.settings,
                                onClose = { showImportHub = false },
                                onSelectPhoto = viewModel::selectImportPhoto,
                                onUpdatePhotoTransform = viewModel::updatePhotoTransform,
                                onRecognizePhoto = viewModel::recognizeSelectedPhoto,
                                onLoadDemoDrafts = viewModel::loadDemoRecognizedDrafts,
                                onAddEmptyDraft = viewModel::addEmptyDraft,
                                onUpdateDraft = viewModel::updateDraft,
                                onRemoveDraft = viewModel::removeDraft,
                                onCommitDrafts = { replace, applyMeta ->
                                    viewModel.commitImportedDrafts(replace, applyMeta) {
                                        showImportHub = false
                                        selectedTab = MainTab.WEEK
                                    }
                                },
                                onSelectBellPhoto = viewModel::selectBellPhoto,
                                onUpdateBellPhotoTransform = viewModel::updateBellPhotoTransform,
                                onRecognizeBellPhoto = viewModel::recognizeBellSchedulePhoto,
                                onLoadSampleBellSchedule = viewModel::loadSampleMultiVenueBellSchedule,
                                onUpdateBellSlotDraft = viewModel::updateBellSlotDraft,
                                onAddBellVenueRuleDraft = viewModel::addBellVenueRuleDraft,
                                onUpdateBellVenueRuleDraft = viewModel::updateBellVenueRuleDraft,
                                onRemoveBellVenueRuleDraft = viewModel::removeBellVenueRuleDraft,
                                onCommitBellSchedule = {
                                    viewModel.commitImportedBellSchedule {
                                        showImportHub = false
                                        selectedTab = MainTab.WEEK
                                    }
                                },
                                onSaveAiConfig = viewModel::updateAiConfig,
                                onUpdatePortalUrl = viewModel::updateSavedPortalUrl,
                                onPortalExtracted = viewModel::loadDraftsFromExternal,
                                onBuildShareCode = viewModel::buildShareCode,
                                onImportShareCode = viewModel::importFromShareCode
                            )
                        } else {
                            // Crisp full-width non-overlapping horizontal spring push synced with
                            // the swipeable Liquid Glass dock (zero overlapping ghost text!)
                            AnimatedContent(
                                targetState = selectedTab,
                                transitionSpec = {
                                    val forward = targetState.ordinal >= initialState.ordinal
                                    val sign = if (forward) 1 else -1
                                    val pushSpec = spring<androidx.compose.ui.unit.IntOffset>(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                    slideInHorizontally(
                                        initialOffsetX = { sign * it },
                                        animationSpec = pushSpec
                                    ) togetherWith slideOutHorizontally(
                                        targetOffsetX = { -sign * it },
                                        animationSpec = pushSpec
                                    )
                                },
                                label = "mainTabTransition"
                            ) { tab ->
                                when (tab) {
                                    MainTab.WEEK -> WeekTimetableScreen(
                                        uiState = uiState,
                                        onSelectWeek = viewModel::selectWeek,
                                        onJumpCurrentWeek = viewModel::jumpToCurrentWeek,
                                        onOpenWeekPicker = { showWeekPicker = true },
                                        onOpenImportHub = { showImportHub = true },
                                        onOpenOverrideSheet = { showOverrideSheet = true },
                                        onClickCluster = { selectedClusterForDetail = it },
                                        onClickEmptySlot = { dow, period ->
                                            editingCourse = null
                                            editorDefaultDow = dow
                                            editorDefaultPeriod = period
                                            showCourseEditor = true
                                        },
                                        onOpenTodayTab = { selectedTab = MainTab.TODAY },
                                        onMoveSessionPermanently = viewModel::moveSessionPermanently,
                                        onMoveSessionTemporarily = { dateIso, sessionId, location, start, end ->
                                            viewModel.moveSingleSession(dateIso, sessionId, location, start, end)
                                        }
                                    )

                                    MainTab.TODAY -> TodayScreen(
                                        uiState = uiState,
                                        onClickCluster = { selectedClusterForDetail = it },
                                        onOpenOverrideSheet = { showOverrideSheet = true },
                                        onOpenFriendRadar = { showFriendRadar = true },
                                        onQuickCheckIn = { block -> viewModel.recordAttendance(block.course, true) }
                                    )

                                    MainTab.TASKS -> TasksScreen(
                                        uiState = uiState,
                                        preselectedCourseForNewTask = preselectedCourseForTask,
                                        onClearPreselectedCourse = { preselectedCourseForTask = null },
                                        onSaveTask = viewModel::saveTask,
                                        onToggleTask = viewModel::toggleTaskDone,
                                        onDeleteTask = viewModel::deleteTask
                                    )

                                    MainTab.SETTINGS -> SettingsScreen(
                                        uiState = uiState,
                                        onOpenImportHub = { showImportHub = true },
                                        onOpenFriendRadar = { showFriendRadar = true },
                                        onOpenOverrideSheet = { showOverrideSheet = true },
                                        onDeleteOverride = viewModel::deleteOverride,
                                        onAddVenueTimeRule = viewModel::addVenueTimeRule,
                                        onDeleteVenueTimeRule = viewModel::deleteVenueTimeRule,
                                        onClearAllCourses = viewModel::clearCurrentSemesterCourses,
                                        onUpdateSemester = viewModel::updateActiveSemester,
                                        onCreateSemester = viewModel::createSemester,
                                        onSwitchSemester = viewModel::switchSemester,
                                        onUpdateTimeSlot = viewModel::updateTimeSlot,
                                        onSetThemeMode = viewModel::setThemeMode,
                                        onSetBackdropStyle = viewModel::setBackdropStyle,
                                        onPickCustomWallpaper = viewModel::saveCustomWallpaper,
                                        onSetWallpaperBlur = viewModel::setWallpaperBlur,
                                        onSetGlassIntensity = viewModel::setGlassIntensity,
                                        onSetGyroSpecularEnabled = viewModel::setGyroSpecularEnabled,
                                        onSetShowWeekends = viewModel::setShowWeekends,
                                        onSetShowNonCurrentWeek = viewModel::setShowNonCurrentWeek,
                                        onSetReminderConfig = viewModel::setReminderConfig,
                                        onSetEveningPreviewConfig = viewModel::setEveningPreviewConfig,
                                        onSetOngoingCapsuleEnabled = viewModel::setOngoingCapsuleEnabled,
                                        onExportIcs = viewModel::exportIcsCalendar
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Real-Blur Liquid Glass Dock sits OUTSIDE `Modifier.haze()` so it blurs everything underneath!
        if (!uiState.isLoading && !showImportHub) {
            FloatingActionDockOverlay(
                selectedTab = selectedTab,
                isQuickActionsOpen = isQuickActionsOpen,
                onSelectTab = { selectedTab = it },
                onToggleQuickActions = { isQuickActionsOpen = !isQuickActionsOpen },
                onDismissQuickActions = { isQuickActionsOpen = false },
                onActionPhotoImport = { showImportHub = true },
                onActionAddCourse = {
                    editingCourse = null
                    editorDefaultDow = uiState.today.dayOfWeek.value
                    editorDefaultPeriod = 1
                    showCourseEditor = true
                },
                onActionOverrideOrTask = { showOverrideSheet = true },
                onActionFriendRadar = { showFriendRadar = true }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 56.dp, start = 16.dp, end = 16.dp)
        )
    }

    selectedClusterForDetail?.let { cluster ->
        CourseDetailSheet(
            cluster = cluster,
            allCourseTasks = uiState.tasks,
            onDismiss = { selectedClusterForDetail = null },
            onEditCourse = { course ->
                editingCourse = course
                showCourseEditor = true
            },
            onDeleteCourse = viewModel::deleteCourse,
            onRecordAttendance = viewModel::recordAttendance,
            onCancelSingleSession = viewModel::cancelSingleSession,
            onMoveSingleSession = viewModel::moveSingleSession,
            onSaveNextClassMemo = viewModel::updateCourseNextMemo,
            onAddTaskForCourse = { course ->
                preselectedCourseForTask = course
                selectedTab = MainTab.TASKS
            }
        )
    }

    if (showCourseEditor) {
        val existingSessions = editingCourse?.let { c ->
            uiState.sessions.filter { it.courseId == c.id }
        } ?: emptyList()

        CourseEditorSheet(
            existingCourse = editingCourse,
            existingSessions = existingSessions,
            totalWeeks = uiState.activeSemester?.totalWeeks ?: 18,
            defaultDayOfWeek = editorDefaultDow,
            defaultStartPeriod = editorDefaultPeriod,
            onDismiss = {
                showCourseEditor = false
                editingCourse = null
            },
            onSave = viewModel::saveCourse
        )
    }

    if (showOverrideSheet) {
        OverrideEditorSheet(
            defaultDate = uiState.today,
            onDismiss = { showOverrideSheet = false },
            onAddDaySwap = viewModel::addDaySwapOverride,
            onAddDayOff = viewModel::addDayOffOverride
        )
    }

    if (showWeekPicker) {
        WeekPickerSheet(
            totalWeeks = uiState.activeSemester?.totalWeeks ?: 18,
            currentWeek = uiState.currentWeek,
            selectedWeek = uiState.selectedWeek,
            onSelectWeek = viewModel::selectWeek,
            onDismiss = { showWeekPicker = false }
        )
    }

    if (showFriendRadar) {
        FriendRadarSheet(
            uiState = uiState,
            onAddFriend = viewModel::addFriendByShareCode,
            onDeleteFriend = viewModel::deleteFriend,
            onDismiss = { showFriendRadar = false }
        )
    }
}
