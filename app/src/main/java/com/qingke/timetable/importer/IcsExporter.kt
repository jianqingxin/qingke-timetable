package com.qingke.timetable.importer

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.qingke.timetable.data.CourseEntity
import com.qingke.timetable.data.CourseSessionEntity
import com.qingke.timetable.data.ScheduleOverrideEntity
import com.qingke.timetable.data.SemesterEntity
import com.qingke.timetable.data.TimeSlotEntity
import com.qingke.timetable.data.VenueTimeRuleEntity
import com.qingke.timetable.domain.TimetableEngine
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object IcsExporter {
    private val ICS_DATE = DateTimeFormatter.ofPattern("yyyyMMdd")

    /**
     * Generates a standards-compliant RFC 5545 ICS calendar string covering every active class
     * across the entire semester, automatically honoring holiday swaps, day-offs, single overrides,
     * and building/venue-specific bell schedules.
     */
    fun buildIcsContent(
        semester: SemesterEntity,
        courses: List<CourseEntity>,
        sessions: List<CourseSessionEntity>,
        overrides: List<ScheduleOverrideEntity>,
        timeSlots: List<TimeSlotEntity>,
        reminderMinutes: Int = 15,
        venueTimeRules: List<VenueTimeRuleEntity> = emptyList()
    ): String {
        val sb = StringBuilder()
        sb.appendLine("BEGIN:VCALENDAR")
        sb.appendLine("VERSION:2.0")
        sb.appendLine("PRODID:-//QingKe Timetable//Android//CN")
        sb.appendLine("CALSCALE:GREGORIAN")
        sb.appendLine("X-WR-CALNAME:${escapeIcs(semester.name)}")

        val startMonday = TimetableEngine.parseStartMonday(semester)
        val totalDays = semester.totalWeeks * 7

        for (dayOffset in 0 until totalDays) {
            val date: LocalDate = startMonday.plusDays(dayOffset.toLong())
            val schedule = TimetableEngine.resolveDaySchedule(
                date = date,
                semester = semester,
                courses = courses,
                sessions = sessions,
                overrides = overrides,
                timeSlots = timeSlots,
                includeNonCurrentWeek = false,
                venueTimeRules = venueTimeRules
            )
            for (block in schedule.blocks) {
                if (!block.isActiveThisWeek || block.isCanceled) continue
                val datePart = date.format(ICS_DATE)
                val startPart = block.startTime.replace(":", "") + "00"
                val endPart = block.endTime.replace(":", "") + "00"
                val uid = "qk-${semester.id}-${block.session.id}-$datePart@qingke.app"
                val description = buildString {
                    if (block.course.teacher.isNotBlank()) append("教师：${block.course.teacher}\\n")
                    append("第${block.weekNumber}周 · 第${block.startPeriod}-${block.endPeriod}节")
                    block.matchedVenueLabel?.let { append("（${it}作息）") }
                    if (block.isTemporarilyMoved) append("\\n（临时调课）")
                }

                sb.appendLine("BEGIN:VEVENT")
                sb.appendLine("UID:$uid")
                sb.appendLine("DTSTART:${datePart}T$startPart")
                sb.appendLine("DTEND:${datePart}T$endPart")
                sb.appendLine("SUMMARY:${escapeIcs(block.course.name)}")
                if (block.location.isNotBlank()) {
                    sb.appendLine("LOCATION:${escapeIcs(block.location)}")
                }
                sb.appendLine("DESCRIPTION:${escapeIcs(description)}")
                if (reminderMinutes > 0) {
                    sb.appendLine("BEGIN:VALARM")
                    sb.appendLine("TRIGGER:-PT${reminderMinutes}M")
                    sb.appendLine("ACTION:DISPLAY")
                    sb.appendLine("DESCRIPTION:${escapeIcs("${block.course.name} 即将开始")}")
                    sb.appendLine("END:VALARM")
                }
                sb.appendLine("END:VEVENT")
            }
        }

        sb.appendLine("END:VCALENDAR")
        return sb.toString()
    }

    fun exportAndShare(
        context: Context,
        semester: SemesterEntity,
        courses: List<CourseEntity>,
        sessions: List<CourseSessionEntity>,
        overrides: List<ScheduleOverrideEntity>,
        timeSlots: List<TimeSlotEntity>,
        reminderMinutes: Int,
        venueTimeRules: List<VenueTimeRuleEntity> = emptyList()
    ): Result<File> = runCatching {
        val content = buildIcsContent(
            semester, courses, sessions, overrides, timeSlots, reminderMinutes, venueTimeRules
        )
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = semester.name.replace(Regex("[^\\w\\u4e00-\\u9fa5-]"), "_")
        val file = File(dir, "${safeName}_课表.ics")
        file.writeText(content, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/calendar"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${semester.name} - 轻刻课表导出")
            clipData = android.content.ClipData.newRawUri("${semester.name}课表", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "导出课表到系统日历或分享").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
        file
    }

    private fun escapeIcs(text: String): String =
        text.replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace("\n", "\\n")
}
