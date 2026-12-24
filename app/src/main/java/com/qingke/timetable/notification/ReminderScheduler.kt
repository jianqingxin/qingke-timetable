package com.qingke.timetable.notification

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.qingke.timetable.MainActivity
import com.qingke.timetable.R
import com.qingke.timetable.data.AppPreferences
import com.qingke.timetable.data.TimetableDatabase
import com.qingke.timetable.domain.ResolvedDaySchedule
import com.qingke.timetable.domain.TimetableEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object ReminderScheduler {
    const val CHANNEL_ID = "qingke_class_reminders"
    const val CHANNEL_EVENING_ID = "qingke_evening_preview"
    // Dedicated IMPORTANCE_DEFAULT silent public channel required by Android 16 Live Updates / ColorOS 16 Fluid Cloud
    const val CHANNEL_LIVE_ISLAND_ID = "qingke_live_island"

    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_NOTIF_ID = "extra_notif_id"
    const val EXTRA_CHANNEL_ID = "extra_channel_id"

    private const val EVENING_ALARM_REQUEST_CODE = 5201
    private const val ONGOING_CAPSULE_NOTIF_ID = 5900
    private const val EXTRA_REQUEST_PROMOTED_ONGOING = "android.requestPromotedOngoing"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "课前提醒",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "在上课前提前提醒课程名称、上课教室与随堂小便签"
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_EVENING_ID,
                "睡前早八预告",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "睡前轻柔提示明天是否有早八，或安心多睡一会儿"
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_LIVE_ISLAND_ID,
                "灵动岛 / 流体云实时胶囊",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "在状态栏灵动岛、流体云及锁屏显示当前/下节课实时进度与教室（静默不响铃）"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
    }

    /** Returns true if Android 16+ / ColorOS 16+ allows this app to promote notifications into Live Updates / Fluid Cloud. */
    fun canPostLiveIsland(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 36) return false
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return runCatching { manager.canPostPromotedNotifications() }.getOrDefault(false)
    }

    /** Opens the system Live Updates / ColorOS Fluid Cloud permission screen (with graceful fallback). */
    fun openLiveIslandPermissionSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= 36) {
            Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        runCatching { context.startActivity(intent) }.onFailure {
            val fallback = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }
        }
    }

    /**
     * Schedules:
     * 1. Pre-class reminders for today + tomorrow (with venue times & sticky next-class memo)
     * 2. Bedtime morning-class preview / sleep-in alert at user's chosen evening time
     * 3. Android 16 Live Updates / ColorOS 16 Fluid Cloud real-time island capsule (with fallback on older OS)
     */
    suspend fun scheduleUpcomingReminders(context: Context) = withContext(Dispatchers.IO) {
        ensureChannel(context)
        val prefs = AppPreferences(context).settings.value
        val dao = TimetableDatabase.getInstance(context).timetableDao()
        val semester = dao.getActiveSemesterSync() ?: return@withContext
        val courses = dao.getCoursesSync(semester.id)
        val sessions = dao.getSessionsForSemesterSync(semester.id)
        val overrides = dao.getOverridesSync(semester.id)
        val timeSlots = dao.getTimeSlotsSync(semester.id)
        val venueRules = dao.getVenueTimeRulesSync(semester.id)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val nowMillis = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()

        val todaySchedule = TimetableEngine.resolveDaySchedule(
            date = today,
            semester = semester,
            courses = courses,
            sessions = sessions,
            overrides = overrides,
            timeSlots = timeSlots,
            includeNonCurrentWeek = false,
            venueTimeRules = venueRules
        )
        val tomorrowSchedule = TimetableEngine.resolveDaySchedule(
            date = today.plusDays(1),
            semester = semester,
            courses = courses,
            sessions = sessions,
            overrides = overrides,
            timeSlots = timeSlots,
            includeNonCurrentWeek = false,
            venueTimeRules = venueRules
        )

        // 1. Pre-class alarms
        if (prefs.reminderEnabled) {
            var requestCode = 4000
            for (schedule in listOf(todaySchedule, tomorrowSchedule)) {
                for (block in schedule.blocks) {
                    if (!block.isActiveThisWeek || block.isCanceled) continue
                    val startTime = TimetableEngine.parseLocalTime(block.startTime) ?: continue
                    val triggerAt = LocalDateTime.of(schedule.date, startTime)
                        .minusMinutes(prefs.reminderMinutesBefore.toLong())
                        .atZone(zone)
                        .toInstant()
                        .toEpochMilli()

                    if (triggerAt <= nowMillis) continue

                    val memoPart = block.course.nextClassMemo.trim()
                        .takeIf { it.isNotBlank() }
                        ?.let { " · 备忘：$it" }
                        .orEmpty()
                    val venueTag = block.matchedVenueLabel?.let { "[$it]" }.orEmpty()

                    scheduleBroadcast(
                        context = context,
                        alarmManager = alarmManager,
                        requestCode = requestCode,
                        triggerAt = triggerAt,
                        channelId = CHANNEL_ID,
                        title = "${block.course.name} 即将开始",
                        body = "${block.startTime}$venueTag · ${block.location.ifBlank { "教室待定" }}（第${block.startPeriod}-${block.endPeriod}节）$memoPart"
                    )
                    requestCode++
                }
            }
        }

        // 2. Bedtime "早八预警 / 安心赖床" warm preview
        if (prefs.eveningPreviewEnabled) {
            val previewTime = LocalTime.of(prefs.eveningPreviewHour, prefs.eveningPreviewMinute)
            val targetDate = if (LocalTime.now().isBefore(previewTime)) today else today.plusDays(1)
            val nextDayDate = targetDate.plusDays(1)
            val previewSchedule = if (nextDayDate == tomorrowSchedule.date) {
                tomorrowSchedule
            } else {
                TimetableEngine.resolveDaySchedule(
                    date = nextDayDate,
                    semester = semester,
                    courses = courses,
                    sessions = sessions,
                    overrides = overrides,
                    timeSlots = timeSlots,
                    includeNonCurrentWeek = false,
                    venueTimeRules = venueRules
                )
            }

            val nextDayActive = previewSchedule.blocks.filter { it.isActiveThisWeek && !it.isCanceled }
            val firstBlock = nextDayActive.minByOrNull { it.startPeriod }
            val hasEarlyClass = firstBlock != null && firstBlock.startPeriod <= 2

            val (eveningTitle, eveningBody) = when {
                previewSchedule.isDayOff || nextDayActive.isEmpty() -> {
                    "明早无课 · 安心多睡一会儿" to "明天全天没有课程安排，好好休息放松一下吧"
                }
                hasEarlyClass -> {
                    val memoHint = firstBlock.course.nextClassMemo.trim()
                        .takeIf { it.isNotBlank() }
                        ?.let { "（备忘：$it）" }
                        .orEmpty()
                    "早八预警 · 明天 ${firstBlock.startTime} 有课" to
                        "第一节《${firstBlock.course.name}》· ${firstBlock.location.ifBlank { "教室待定" }}，记得定好闹钟早点睡$memoHint"
                }
                firstBlock != null -> {
                    "明早无早八 · 可以安心多睡一会儿" to
                        "明天共 ${nextDayActive.size} 节课，首节 ${firstBlock.startTime}《${firstBlock.course.name}》· ${firstBlock.location.ifBlank { "教室待定" }}"
                }
                else -> "晚安 · 明日课表已就绪" to "点击查看明日完整安排"
            }

            val triggerAt = LocalDateTime.of(targetDate, previewTime)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
            if (triggerAt > nowMillis) {
                scheduleBroadcast(
                    context = context,
                    alarmManager = alarmManager,
                    requestCode = EVENING_ALARM_REQUEST_CODE,
                    triggerAt = triggerAt,
                    channelId = CHANNEL_EVENING_ID,
                    title = eveningTitle,
                    body = eveningBody
                )
            }
        } else {
            val cancelPi = PendingIntent.getBroadcast(
                context,
                EVENING_ALARM_REQUEST_CODE,
                Intent(context, CourseReminderReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(cancelPi)
        }

        // 3. Android 16 Live Updates / ColorOS 16 Fluid Cloud Live Island Capsule
        updateOngoingClassCapsule(context, prefs.ongoingCapsuleEnabled, todaySchedule, tomorrowSchedule)
    }

    fun updateOngoingClassCapsule(
        context: Context,
        enabled: Boolean,
        todaySchedule: ResolvedDaySchedule,
        tomorrowSchedule: ResolvedDaySchedule
    ) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!enabled) {
            manager.cancel(ONGOING_CAPSULE_NOTIF_ID)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        ensureChannel(context)
        val now = LocalTime.now()
        val zone = ZoneId.systemDefault()
        val today = todaySchedule.date
        val nextOrOngoing = TimetableEngine.findNextOrOngoingBlock(todaySchedule, now)
        val tomorrowFirst = tomorrowSchedule.blocks
            .filter { it.isActiveThisWeek && !it.isCanceled }
            .minByOrNull { it.startPeriod }

        var progressPercent: Int? = null
        var isMultiPeriod = false
        val shortChipText: String
        val title: String
        val body: String

        if (nextOrOngoing != null) {
            val (block, ongoing) = nextOrOngoing
            val startT = TimetableEngine.parseLocalTime(block.startTime)
            val endT = TimetableEngine.parseLocalTime(block.endTime)
            val shortName = shortCourseName(block.course.name)
            val roomShort = shortRoomName(block.location)
            val memoTag = block.course.nextClassMemo.trim()
                .takeIf { it.isNotBlank() }
                ?.let { " · ${it.take(8)}" }
                .orEmpty()
            isMultiPeriod = (block.endPeriod - block.startPeriod) >= 1

            if (ongoing && startT != null && endT != null) {
                val total = Duration.between(startT, endT).toMinutes().coerceAtLeast(1)
                val elapsed = Duration.between(startT, now).toMinutes().coerceIn(0, total)
                val remain = (total - elapsed).coerceAtLeast(1)
                progressPercent = ((elapsed * 100) / total).toInt().coerceIn(3, 99)
                shortChipText = "剩${remain}分"
                title = shortName
                body = "$roomShort · 剩${remain}分 · ${block.endTime}下课$memoTag"
            } else {
                shortChipText = block.startTime
                title = shortName
                body = "${block.startTime} · $roomShort$memoTag"
            }
        } else if (tomorrowFirst != null) {
            val shortName = shortCourseName(tomorrowFirst.course.name)
            val roomShort = shortRoomName(tomorrowFirst.location)
            shortChipText = "明${tomorrowFirst.startTime}"
            title = "明早 ${tomorrowFirst.startTime} · $shortName"
            body = "$roomShort · 今日已结课"
        } else {
            shortChipText = "无课日"
            title = "今日无课"
            body = "享受自由时光"
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            ONGOING_CAPSULE_NOTIF_ID,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (Build.VERSION.SDK_INT >= 36) {
            // Luxury minimal 2-line Fluid Cloud / Android 16 Live Updates with luminous emerald track
            val builder = Notification.Builder(context, CHANNEL_LIVE_ISLAND_ID)
                .setSmallIcon(R.drawable.ic_stat_qingke)
                .setColor(0xFF10B981.toInt())
                .setContentTitle(title)
                .setContentText(body)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_EVENT)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setShortCriticalText(shortChipText.take(7))
                .setContentIntent(contentPi)
                .addExtras(Bundle().apply { putBoolean(EXTRA_REQUEST_PROMOTED_ONGOING, true) })

            if (progressPercent != null) {
                val style = Notification.ProgressStyle()
                    .setProgress(progressPercent)
                    .setStyledByProgress(true)
                    .setProgressTrackerIcon(
                        android.graphics.drawable.Icon.createWithResource(context, R.drawable.ic_island_tracker)
                    )
                if (isMultiPeriod) {
                    // Two class halves separated by a subtle midpoint marker (46 / 8 / 46)
                    style
                        .addProgressSegment(Notification.ProgressStyle.Segment(46).setColor(0xFF34D399.toInt()))
                        .addProgressSegment(Notification.ProgressStyle.Segment(8).setColor(0xFF6EE7B7.toInt()))
                        .addProgressSegment(Notification.ProgressStyle.Segment(46).setColor(0xFF10B981.toInt()))
                        .addProgressPoint(Notification.ProgressStyle.Point(50).setColor(0xCCFFFFFF.toInt()))
                } else {
                    style.addProgressSegment(
                        Notification.ProgressStyle.Segment(100).setColor(0xFF34D399.toInt())
                    )
                }
                builder.setStyle(style)
            }

            manager.notify(ONGOING_CAPSULE_NOTIF_ID, builder.build())
        } else {
            // Android 8–15 fallback: clean 2-line silent ongoing capsule
            val builder = NotificationCompat.Builder(context, CHANNEL_LIVE_ISLAND_ID)
                .setSmallIcon(R.drawable.ic_stat_qingke)
                .setColor(0xFF5E6AD2.toInt())
                .setContentTitle(title)
                .setContentText(body)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setShowWhen(false)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(contentPi)
                .addExtras(Bundle().apply { putBoolean(EXTRA_REQUEST_PROMOTED_ONGOING, true) })

            if (progressPercent != null) {
                builder.setProgress(100, progressPercent, false)
            }

            NotificationManagerCompat.from(context).notify(ONGOING_CAPSULE_NOTIF_ID, builder.build())
        }
    }

    /** Keeps long Chinese course names crisp on compact Fluid Cloud & Dynamic Island surfaces. */
    private fun shortCourseName(raw: String): String {
        val clean = raw.trim()
        return when {
            clean.contains("毛泽东思想和中国特色社会主义") -> "毛概"
            clean.contains("习近平新时代中国特色社会主义") -> "习概"
            clean.contains("中国近现代史纲要") -> "近代史"
            clean.contains("马克思主义基本原理") -> "马原"
            clean.contains("思想道德与法治") -> "思修"
            clean.contains("职业发展与就业指导") -> "就业指导"
            clean.contains("安全与急救通识教育") -> "安全急救"
            clean.length > 9 -> clean.take(9) + "…"
            else -> clean
        }
    }

    private fun shortRoomName(raw: String): String {
        return raw
            .replace("号教学楼", "教")
            .replace("教学楼", "教")
            .trim()
            .ifBlank { "待定" }
    }

    private fun scheduleBroadcast(
        context: Context,
        alarmManager: AlarmManager,
        requestCode: Int,
        triggerAt: Long,
        channelId: String,
        title: String,
        body: String
    ) {
        val intent = Intent(context, CourseReminderReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_NOTIF_ID, requestCode)
            putExtra(EXTRA_CHANNEL_ID, channelId)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else true

        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }
}
