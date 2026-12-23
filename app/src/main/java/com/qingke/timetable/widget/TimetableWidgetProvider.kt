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
import com.qingke.timetable.domain.ResolvedCourseBlock
import com.qingke.timetable.domain.TimetableEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class TimetableWidgetProvider : AppWidgetProvider() {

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
        if (intent.action == ACTION_REFRESH_WIDGET) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TimetableWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                onUpdate(context, manager, ids)
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.qingke.timetable.ACTION_REFRESH_WIDGET"
        private val DATE_FMT = DateTimeFormatter.ofPattern("M月d日")

        fun requestUpdate(context: Context) {
            context.sendBroadcast(
                Intent(context, TimetableWidgetProvider::class.java).apply {
                    action = ACTION_REFRESH_WIDGET
                }
            )
            context.sendBroadcast(
                Intent(context, NextClassWidgetProvider::class.java).apply {
                    action = ACTION_REFRESH_WIDGET
                }
            )
        }

        /** Triggers the OS native "Add Widget to Home Screen" confirmation dialog (works cleanly on ColorOS!). */
        fun requestPinWidget(context: Context, compact2x2: Boolean): Boolean {
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) return false
            val provider = ComponentName(
                context,
                if (compact2x2) NextClassWidgetProvider::class.java else TimetableWidgetProvider::class.java
            )
            return runCatching { manager.requestPinAppWidget(provider, null, null) }.getOrDefault(false)
        }

        private suspend fun updateWidgetsNow(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val dao = TimetableDatabase.getInstance(context).timetableDao()
            val semester = dao.getActiveSemesterSync()
            val today = LocalDate.now()

            val titleText: String
            val badgeText: String
            val overrideBanner: String?
            var emptyText: String? = null
            var activeBlocks: List<ResolvedCourseBlock> = emptyList()

            if (semester == null) {
                titleText = "今日课表 · ${today.format(DATE_FMT)}"
                badgeText = "轻刻课表"
                overrideBanner = null
                emptyText = "点击打开轻刻课表，拍照或口令导入课程"
            } else {
                val courses = dao.getCoursesSync(semester.id)
                val sessions = dao.getSessionsForSemesterSync(semester.id)
                val overrides = dao.getOverridesSync(semester.id)
                val timeSlots = dao.getTimeSlotsSync(semester.id)
                val venueRules = dao.getVenueTimeRulesSync(semester.id)
                val schedule = TimetableEngine.resolveDaySchedule(
                    date = today,
                    semester = semester,
                    courses = courses,
                    sessions = sessions,
                    overrides = overrides,
                    timeSlots = timeSlots,
                    includeNonCurrentWeek = false,
                    venueTimeRules = venueRules
                )

                val week = schedule.weekNumber.coerceIn(1, semester.totalWeeks)
                titleText = "${today.format(DATE_FMT)} ${TimetableEngine.dayOfWeekShortLabel(today.dayOfWeek.value)}"
                badgeText = "第${week}周"
                overrideBanner = schedule.bannerMessage

                activeBlocks = schedule.blocks.filter { it.isActiveThisWeek && !it.isCanceled }
                emptyText = when {
                    schedule.isDayOff -> "今日放假无课，好好休息"
                    activeBlocks.isEmpty() -> "今天没有课程安排，享受自由时光"
                    else -> null
                }
            }

            val launchIntent = Intent(context, MainActivity::class.java)
            val pi = PendingIntent.getActivity(
                context,
                1001,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val rowSpecs = listOf(
                Triple(R.id.widget_row_1, R.id.widget_row_1_name, Pair(R.id.widget_row_1_room, R.id.widget_row_1_time)),
                Triple(R.id.widget_row_2, R.id.widget_row_2_name, Pair(R.id.widget_row_2_room, R.id.widget_row_2_time)),
                Triple(R.id.widget_row_3, R.id.widget_row_3_name, Pair(R.id.widget_row_3_room, R.id.widget_row_3_time))
            )

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_timetable).apply {
                    setTextViewText(R.id.widget_title, titleText)
                    setTextViewText(R.id.widget_badge, badgeText)

                    if (!overrideBanner.isNullOrBlank()) {
                        setViewVisibility(R.id.widget_override_banner, View.VISIBLE)
                        setTextViewText(R.id.widget_override_banner, overrideBanner)
                    } else {
                        setViewVisibility(R.id.widget_override_banner, View.GONE)
                    }

                    if (emptyText != null) {
                        setViewVisibility(R.id.widget_empty_text, View.VISIBLE)
                        setTextViewText(R.id.widget_empty_text, emptyText)
                        setViewVisibility(R.id.widget_rows_container, View.GONE)
                    } else {
                        setViewVisibility(R.id.widget_empty_text, View.GONE)
                        setViewVisibility(R.id.widget_rows_container, View.VISIBLE)
                        rowSpecs.forEachIndexed { idx, (rowId, nameId, roomTime) ->
                            val block = activeBlocks.getOrNull(idx)
                            if (block != null) {
                                setViewVisibility(rowId, View.VISIBLE)
                                setTextViewText(nameId, block.course.name)
                                val roomStr = if (block.course.nextClassMemo.isNotBlank()) {
                                    "${block.location.ifBlank { "待定" }} · ${block.course.nextClassMemo}"
                                } else {
                                    block.location.ifBlank { "教室待定" }
                                }
                                setTextViewText(roomTime.first, roomStr)
                                setTextViewText(roomTime.second, block.startTime)
                            } else {
                                setViewVisibility(rowId, View.GONE)
                            }
                        }
                        if (activeBlocks.size > 3) {
                            setViewVisibility(R.id.widget_more_hint, View.VISIBLE)
                            setTextViewText(R.id.widget_more_hint, "还有 ${activeBlocks.size - 3} 节课 ›")
                        } else {
                            setViewVisibility(R.id.widget_more_hint, View.GONE)
                        }
                    }

                    setOnClickPendingIntent(R.id.widget_root, pi)
                }
                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}
