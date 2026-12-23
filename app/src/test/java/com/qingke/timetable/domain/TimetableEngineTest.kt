package com.qingke.timetable.domain

import com.qingke.timetable.data.CourseEntity
import com.qingke.timetable.data.CourseSessionEntity
import com.qingke.timetable.data.OverrideType
import com.qingke.timetable.data.ScheduleOverrideEntity
import com.qingke.timetable.data.SemesterEntity
import com.qingke.timetable.importer.IcsExporter
import com.qingke.timetable.importer.PhotoTimetableImporter
import com.qingke.timetable.importer.ShareCodeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TimetableEngineTest {

    @Test
    fun parseWeeksSpec_handlesOddEvenAndIrregular() {
        assertEquals(listOf(1, 3, 5, 7, 9), TimetableEngine.parseWeeksSpec("1-9单"))
        assertEquals(listOf(2, 4, 6, 8), TimetableEngine.parseWeeksSpec("2-8双周"))
        assertEquals(listOf(1, 3, 5, 8, 9, 10), TimetableEngine.parseWeeksSpec("1,3,5,8-10"))
        assertEquals("1-9单周", TimetableEngine.formatWeeksCompact(listOf(1, 3, 5, 7, 9)))
        assertEquals("2-8双周", TimetableEngine.formatWeeksCompact(listOf(2, 4, 6, 8)))
        assertEquals("1-3,5,8-10周", TimetableEngine.formatWeeksCompact(listOf(1, 2, 3, 5, 8, 9, 10)))
    }

    @Test
    fun resolveDaySchedule_appliesHolidayDaySwapAndSingleMove() {
        val semester = SemesterEntity(
            id = 1,
            name = "2026 秋",
            startMondayIso = "2026-09-07",
            totalWeeks = 16
        )
        val courses = listOf(
            CourseEntity(id = 10, semesterId = 1, name = "高等数学", teacher = "张教授"),
            CourseEntity(id = 20, semesterId = 1, name = "计算机网络", teacher = "李教授")
        )
        val sessions = listOf(
            // Wednesday 1-2
            CourseSessionEntity(id = 100, courseId = 10, dayOfWeek = 3, startPeriod = 1, endPeriod = 2, location = "教一-101", weeksCsv = "1,2,3,4"),
            // Wednesday 1-2 colliding retake!
            CourseSessionEntity(id = 200, courseId = 20, dayOfWeek = 3, startPeriod = 1, endPeriod = 2, location = "教二-202", weeksCsv = "1,2,3,4")
        )
        // Sunday 2026-09-13 (week 1) swaps to Wednesday schedule, and session 100 temporarily moves room
        val overrides = listOf(
            ScheduleOverrideEntity(
                id = 1,
                semesterId = 1,
                dateIso = "2026-09-13",
                type = OverrideType.DAY_SWAP.name,
                mappedDayOfWeek = 3,
                note = "中秋调休"
            ),
            ScheduleOverrideEntity(
                id = 2,
                semesterId = 1,
                dateIso = "2026-09-13",
                type = OverrideType.SESSION_MOVE.name,
                targetSessionId = 100,
                newLocation = "临时大礼堂",
                newStartPeriod = 1,
                newEndPeriod = 2
            )
        )

        val resolved = TimetableEngine.resolveDaySchedule(
            date = LocalDate.of(2026, 9, 13),
            semester = semester,
            courses = courses,
            sessions = sessions,
            overrides = overrides,
            timeSlots = TimetableEngine.defaultTimeSlots(1)
        )

        assertFalse(resolved.isDayOff)
        assertEquals(3, resolved.effectiveDayOfWeek)
        assertTrue(resolved.bannerMessage!!.contains("周三"))
        assertEquals(2, resolved.blocks.size)
        assertEquals(1, resolved.clusters.size)
        assertTrue(resolved.clusters.first().hasConflict)
        val moved = resolved.blocks.first { it.session.id == 100L }
        assertEquals("临时大礼堂", moved.location)
        assertTrue(moved.isTemporarilyMoved)
    }

    @Test
    fun photoImporter_parsesFencedJsonResponse() {
        val raw = """
            ```json
            {
              "courses": [
                {
                  "name": "线性代数",
                  "teacher": "王老师",
                  "location": "理教-203",
                  "dayOfWeek": 2,
                  "startPeriod": 3,
                  "endPeriod": 4,
                  "weeksSpec": "1-16",
                  "credits": 3.0
                }
              ]
            }
            ```
        """.trimIndent()

        val drafts = PhotoTimetableImporter.parseCoursesFromAiText(raw)
        assertEquals(1, drafts.size)
        assertEquals("线性代数", drafts[0].name)
        assertEquals("理教-203", drafts[0].location)
        assertEquals(2, drafts[0].dayOfWeek)
        assertEquals(3, drafts[0].startPeriod)
        assertEquals(4, drafts[0].endPeriod)
    }

    @Test
    fun shareCodeCodec_roundTripPreservesCourses() {
        val courses = listOf(CourseEntity(id = 1, semesterId = 1, name = "数据结构", teacher = "陈老师", credits = 4.0f))
        val sessions = listOf(
            CourseSessionEntity(id = 10, courseId = 1, dayOfWeek = 1, startPeriod = 1, endPeriod = 2, location = "教三-204", weeksCsv = "1,3,5,7")
        )
        val code = ShareCodeCodec.encode("2026秋", courses, sessions)
        assertTrue(code.startsWith("QINGKE1:"))

        val decoded = ShareCodeCodec.decode(code).getOrThrow()
        assertEquals("2026秋", decoded.first)
        assertEquals(1, decoded.second.size)
        assertEquals("数据结构", decoded.second[0].name)
        assertEquals("1-7单周", decoded.second[0].weeksSpec)
    }

    @Test
    fun icsExporter_respectsDayOffOverride() {
        val semester = SemesterEntity(id = 1, name = "测试学期", startMondayIso = "2026-09-07", totalWeeks = 2)
        val courses = listOf(CourseEntity(id = 1, semesterId = 1, name = "编译原理", teacher = "刘老师"))
        val sessions = listOf(
            CourseSessionEntity(id = 1, courseId = 1, dayOfWeek = 1, startPeriod = 1, endPeriod = 2, location = "A101", weeksCsv = "1,2")
        )
        val overrides = listOf(
            ScheduleOverrideEntity(id = 1, semesterId = 1, dateIso = "2026-09-14", type = OverrideType.DAY_OFF.name, note = "放假")
        )
        val ics = IcsExporter.buildIcsContent(
            semester = semester,
            courses = courses,
            sessions = sessions,
            overrides = overrides,
            timeSlots = TimetableEngine.defaultTimeSlots(1)
        )
        assertTrue(ics.contains("DTSTART:20260907T080000"))
        assertFalse(ics.contains("DTSTART:20260914T080000"))
    }

    @Test
    fun photoCropTransform_computesNormalizedRect() {
        val tf = com.qingke.timetable.importer.PhotoCropTransform(
            rotationDegrees = -90,
            topInsetFraction = 0.1f,
            bottomInsetFraction = 0.2f,
            leftInsetFraction = 0.1f,
            rightInsetFraction = 0.1f
        ).normalized()
        assertEquals(270, tf.rotationDegrees)
        val rect = PhotoTimetableImporter.computeCropRect(1000, 2000, tf)
        assertEquals(100, rect[0])  // left
        assertEquals(200, rect[1])  // top
        assertEquals(800, rect[2])  // width
        assertEquals(1400, rect[3]) // height
    }

    @Test
    fun venueTimeRules_overrideBuildingAndTrackTimes() {
        val semester = SemesterEntity(id = 1, name = "2026秋", startMondayIso = "2026-09-07", totalWeeks = 20)
        val courses = listOf(
            CourseEntity(id = 1, semesterId = 1, name = "大学英语(1)", teacher = "申绍芳"),
            CourseEntity(id = 2, semesterId = 1, name = "体育与健康(1)", teacher = "李鹏辉")
        )
        val sessions = listOf(
            CourseSessionEntity(id = 10, courseId = 1, dayOfWeek = 4, startPeriod = 3, endPeriod = 4, location = "2号教学楼404", weeksCsv = "2"),
            CourseSessionEntity(id = 20, courseId = 2, dayOfWeek = 4, startPeriod = 3, endPeriod = 4, location = "田径场", weeksCsv = "2")
        )
        val venueRules = listOf(
            com.qingke.timetable.data.VenueTimeRuleEntity(semesterId = 1, venueLabel = "2教", locationKeywords = "2教,2号教学楼", periodIndex = 3, startTime = "10:30", endTime = "11:15"),
            com.qingke.timetable.data.VenueTimeRuleEntity(semesterId = 1, venueLabel = "2教", locationKeywords = "2教,2号教学楼", periodIndex = 4, startTime = "11:25", endTime = "12:10"),
            com.qingke.timetable.data.VenueTimeRuleEntity(semesterId = 1, venueLabel = "操场/田径场", locationKeywords = "操场,田径场", periodIndex = 3, startTime = "10:20", endTime = "11:00"),
            com.qingke.timetable.data.VenueTimeRuleEntity(semesterId = 1, venueLabel = "操场/田径场", locationKeywords = "操场,田径场", periodIndex = 4, startTime = "11:00", endTime = "11:40")
        )

        val resolved = TimetableEngine.resolveDaySchedule(
            date = LocalDate.of(2026, 9, 17), // Week 2 Thursday
            semester = semester,
            courses = courses,
            sessions = sessions,
            overrides = emptyList(),
            timeSlots = TimetableEngine.defaultTimeSlots(1),
            venueTimeRules = venueRules
        )

        val b2 = resolved.blocks.first { it.session.id == 10L }
        assertEquals("10:30", b2.startTime)
        assertEquals("12:10", b2.endTime)
        assertEquals("2教", b2.matchedVenueLabel)

        val track = resolved.blocks.first { it.session.id == 20L }
        assertEquals("10:20", track.startTime)
        assertEquals("11:40", track.endTime)
        assertEquals("操场/田径场", track.matchedVenueLabel)
    }

    @Test
    fun bellScheduleParser_andWrappedShareCode_workCleanly() {
        val bellJson = """
            ```json
            {
              "timeSlots": [
                { "periodIndex": 1, "startTime": "8:20", "endTime": "9:05" },
                { "periodIndex": 2, "startTime": "9:15", "endTime": "10:00" }
              ],
              "venueRules": [
                { "venueLabel": "操场", "locationKeywords": "操场,田径场", "periodIndex": 3, "startTime": "10:20", "endTime": "11:00" }
              ]
            }
            ```
        """.trimIndent()
        val parsed = PhotoTimetableImporter.parseBellScheduleFromAiText(bellJson)
        assertEquals(2, parsed.timeSlots.size)
        assertEquals("08:20", parsed.timeSlots[0].startTime)
        assertEquals(1, parsed.venueRules.size)
        assertEquals("操场", parsed.venueRules[0].venueLabel)

        // Verify wrapped share code with newlines/spaces decodes cleanly
        val courses = listOf(CourseEntity(id = 1, semesterId = 1, name = "电工电子技术", teacher = "方光辉"))
        val sessions = listOf(
            CourseSessionEntity(id = 1, courseId = 1, dayOfWeek = 1, startPeriod = 1, endPeriod = 2, location = "1号教学楼404", weeksCsv = "2,3,4,5")
        )
        val rawCode = ShareCodeCodec.encode("2026-2027年第1学期", courses, sessions)
        val wrapped = rawCode.chunked(24).joinToString("\n  ")
        val decoded = ShareCodeCodec.decode(wrapped).getOrThrow()
        assertEquals("电工电子技术", decoded.second.first().name)
    }
}
