package com.qingke.timetable.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.qingke.timetable.MainActivity
import com.qingke.timetable.R
import com.qingke.timetable.data.TimetableDatabase
import com.qingke.timetable.domain.TimetableEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

/**
 * Redesigned 2×2 Liquid Glass Desktop AppWidget ("轻刻 · 下节课"):
 * - Adaptive Light/Dark translucent frosted glass
 * - Live class progress bar + remaining minutes + bottom frosted time/classroom pill
 */
class NextClassWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateWidgetsNow(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == TimetableWidgetProvider.ACTION_REFRESH_WIDGET) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, NextClassWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                onUpdate(context, manager, ids)
            }
        }
    }

    companion object {
        private suspend fun updateWidgetsNow(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val dao = TimetableDatabase.getInstance(context).timetableDao()
            val semester = dao.getActiveSemesterSync()
            val today = LocalDate.now()
            val now = LocalTime.now()

            var statusText = "轻刻课表"
            var weekBadge = "今日"
            var courseText = "点击导入课表"
            var subText = "支持双图识图与口令"
            var progressPercent: Int? = null
            var timeText = "暂无排课"
            var roomText = "轻刻课表"

            if (semester != null) {
                val courses = dao.getCoursesSync(semester.id)
                val sessions = dao.getSessionsForSemesterSync(semester.id)
                val overrides = dao.getOverridesSync(semester.id)
                val timeSlots = dao.getTimeSlotsSync(semester.id)
                val venueRules = dao.getVenueTimeRulesSync(semester.id)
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
                weekBadge = "第${todaySchedule.weekNumber.coerceIn(1, semester.totalWeeks)}周"
                val nextOrOngoing = TimetableEngine.findNextOrOngoingBlock(todaySchedule, now)

                if (nextOrOngoing != null) {
                    val (block, ongoing) = nextOrOngoing
                    val startT = TimetableEngine.parseLocalTime(block.startTime)
                    val endT = TimetableEngine.parseLocalTime(block.endTime)
                    courseText = compactCourseName(block.course.name)
                    timeText = "${block.startTime} – ${block.endTime}"
                    roomText = if (block.course.nextClassMemo.isNotBlank()) {
                        "${block.location.ifBlank { "待定" }} · ${block.course.nextClassMemo}"
                    } else {
                        block.location.ifBlank { "教室待定" }
                    }

                    if (ongoing && startT != null && endT != null) {
                        val total = Duration.between(startT, endT).toMinutes().coerceAtLeast(1)
                        val elapsed = Duration.between(startT, now).toMinutes().coerceIn(0, total)
                        val remain = (total - elapsed).coerceAtLeast(1)
                        statusText = "上课中"
                        subText = "还有 ${remain} 分钟下课"
                        progressPercent = ((elapsed * 100) / total).toInt().coerceIn(2, 100)
                    } else {
                        statusText = "下节课"
                        subText = if (startT != null) {
                            val mins = Duration.between(now, startT).toMinutes().coerceAtLeast(1)
                            if (mins >= 60) "${mins / 60}小时${mins % 60}分后上课" else "${mins}分钟后上课"
                        } else "第${block.startPeriod}-${block.endPeriod}节"
                    }
                } else {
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
                    val tomorrowFirst = tomorrowSchedule.blocks
                        .filter { it.isActiveThisWeek && !it.isCanceled }
                        .minByOrNull { it.startPeriod }
                    if (tomorrowFirst != null) {
                        statusText = "明早首节"
                        courseText = compactCourseName(tomorrowFirst.course.name)
                        subText = "今日已结课 · 好好休息"
                        timeText = "明天 ${tomorrowFirst.startTime}"
                        roomText = tomorrowFirst.location.ifBlank { "教室待定" }
                    } else {
                        statusText = if (todaySchedule.isDayOff) "假期愉快" else "无课日"
                        courseText = "今日无待上课程"
                        subText = "享受自由时光"
                        timeText = "全天空闲"
                        roomText = "点此查看本周课表"
                    }
                }
            }

            val launchIntent = Intent(context, MainActivity::class.java)
            val pi = PendingIntent.getActivity(
                context,
                1002,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_next_class).apply {
                    setTextViewText(R.id.next_widget_status, statusText)
                    setTextViewText(R.id.next_widget_week, weekBadge)
                    setTextViewText(R.id.next_widget_course, courseText)
                    setTextViewText(R.id.next_widget_sub, subText)
                    if (progressPercent != null) {
                        setViewVisibility(R.id.next_widget_progress, View.VISIBLE)
                        setProgressBar(R.id.next_widget_progress, 100, progressPercent, false)
                    } else {
                        setViewVisibility(R.id.next_widget_progress, View.GONE)
                    }
                    setTextViewText(R.id.next_widget_time, timeText)
                    setTextViewText(R.id.next_widget_room, roomText)
                    setOnClickPendingIntent(R.id.next_widget_root, pi)
                }
                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }

        private fun compactCourseName(raw: String): String {
            val clean = raw.trim()
            return when {
                clean.contains("毛泽东思想和中国特色社会主义") -> "毛概"
                clean.contains("习近平新时代中国特色社会主义") -> "习概"
                clean.contains("中国近现代史纲要") -> "近代史"
                clean.contains("马克思主义基本原理") -> "马原"
                clean.contains("思想道德与法治") -> "思修"
                else -> clean
            }
        }
    }
}
