package com.qingke.timetable.domain

import androidx.compose.runtime.Immutable
import com.qingke.timetable.data.CourseEntity
import com.qingke.timetable.data.CourseSessionEntity
import com.qingke.timetable.data.OverrideType
import com.qingke.timetable.data.ScheduleOverrideEntity
import com.qingke.timetable.data.SemesterEntity
import com.qingke.timetable.data.TimeSlotEntity
import com.qingke.timetable.data.VenueTimeRuleEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@Immutable
data class ResolvedCourseBlock(
    val course: CourseEntity,
    val session: CourseSessionEntity,
    val date: LocalDate,
    val weekNumber: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val location: String,
    val startTime: String,
    val endTime: String,
    val isActiveThisWeek: Boolean,
    val isTemporarilyMoved: Boolean = false,
    val isCanceled: Boolean = false,
    val overrideNote: String = "",
    val matchedVenueLabel: String? = null
)

@Immutable
data class PeriodCluster(
    val startPeriod: Int,
    val endPeriod: Int,
    val blocks: List<ResolvedCourseBlock>
) {
    val hasConflict: Boolean get() = blocks.count { it.isActiveThisWeek && !it.isCanceled } > 1
    val primaryBlock: ResolvedCourseBlock
        get() = blocks.firstOrNull { it.isActiveThisWeek && !it.isCanceled } ?: blocks.first()
}

@Immutable
data class ResolvedDaySchedule(
    val date: LocalDate,
    val weekNumber: Int,
    val actualDayOfWeek: Int,
    val effectiveDayOfWeek: Int,
    val isDayOff: Boolean = false,
    val bannerMessage: String? = null,
    val blocks: List<ResolvedCourseBlock> = emptyList(),
    val clusters: List<PeriodCluster> = emptyList()
)

object TimetableEngine {
    val ISO_DATE: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun dayOfWeekShortLabel(dayOfWeek: Int): String = when (dayOfWeek) {
        1 -> "周一"
        2 -> "周二"
        3 -> "周三"
        4 -> "周四"
        5 -> "周五"
        6 -> "周六"
        7 -> "周日"
        else -> "周$dayOfWeek"
    }

    fun parseWeeksCsv(csv: String): List<Int> {
        return csv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it > 0 }
            .distinct()
            .sorted()
    }

    /**
     * Parses flexible Chinese / standard week expressions such as:
     * "1-16", "1-16周", "1-16单", "2-16双", "1,3,5,8-12", "3-5周(单),9-15周(单),19周"
     */
    fun parseWeeksSpec(spec: String, maxWeeks: Int = 25): List<Int> {
        val cleaned = spec.replace("周", "")
            .replace("第", "")
            .replace("（", "(")
            .replace("）", ")")
            .replace("，", ",")
            .replace("、", ",")
            .replace(" ", "")
        if (cleaned.isBlank()) return (1..16).toList()

        val result = mutableSetOf<Int>()
        for (segment in cleaned.split(",")) {
            if (segment.isBlank()) continue
            val oddOnly = segment.contains("单")
            val evenOnly = segment.contains("双")
            val numericPart = segment
                .replace("(单)", "").replace("(双)", "")
                .replace("单", "").replace("双", "")
                .replace("(", "").replace(")", "")

            if (numericPart.contains("-")) {
                val parts = numericPart.split("-")
                val start = parts.getOrNull(0)?.toIntOrNull() ?: continue
                val end = parts.getOrNull(1)?.toIntOrNull() ?: continue
                val low = minOf(start, end).coerceAtLeast(1)
                val high = maxOf(start, end).coerceAtMost(maxWeeks)
                for (w in low..high) {
                    if (oddOnly && w % 2 == 0) continue
                    if (evenOnly && w % 2 != 0) continue
                    result.add(w)
                }
            } else {
                numericPart.toIntOrNull()?.let { w ->
                    if (w in 1..maxWeeks) result.add(w)
                }
            }
        }
        return result.sorted()
    }

    fun toWeeksCsv(weeks: Collection<Int>): String =
        weeks.filter { it > 0 }.distinct().sorted().joinToString(",")

    fun formatWeeksCompact(weeks: List<Int>): String {
        val sorted = weeks.filter { it > 0 }.distinct().sorted()
        if (sorted.isEmpty()) return "未设置周次"
        if (sorted.size == 1) return "第${sorted.first()}周"

        val minW = sorted.first()
        val maxW = sorted.last()
        val isContiguous = sorted.size == (maxW - minW + 1)
        if (isContiguous) return "${minW}-${maxW}周"

        val allOdd = sorted.all { it % 2 == 1 }
        if (allOdd && sorted == (minW..maxW step 2).toList()) {
            return "${minW}-${maxW}单周"
        }

        val allEven = sorted.all { it % 2 == 0 }
        if (allEven && sorted == (minW..maxW step 2).toList()) {
            return "${minW}-${maxW}双周"
        }

        val runs = mutableListOf<String>()
        var runStart = sorted[0]
        var prev = sorted[0]
        for (i in 1 until sorted.size) {
            val cur = sorted[i]
            if (cur == prev + 1) {
                prev = cur
            } else {
                runs.add(if (runStart == prev) "$runStart" else "$runStart-$prev")
                runStart = cur
                prev = cur
            }
        }
        runs.add(if (runStart == prev) "$runStart" else "$runStart-$prev")
        return runs.joinToString(",") + "周"
    }

    fun mondayOfWeek(date: LocalDate): LocalDate = date.with(DayOfWeek.MONDAY)

    fun parseStartMonday(semester: SemesterEntity): LocalDate =
        runCatching { LocalDate.parse(semester.startMondayIso, ISO_DATE) }
            .getOrElse { mondayOfWeek(LocalDate.now()) }

    fun weekNumberForDate(startMonday: LocalDate, date: LocalDate): Int {
        val daysBetween = ChronoUnit.DAYS.between(startMonday, date)
        return Math.floorDiv(daysBetween, 7L).toInt() + 1
    }

    fun dateForWeekAndDay(startMonday: LocalDate, week: Int, dayOfWeek: Int): LocalDate {
        val offsetDays = (week - 1).toLong() * 7L + (dayOfWeek - 1).toLong()
        return startMonday.plusDays(offsetDays)
    }

    /**
     * Finds a matching venue-specific time rule for a given classroom string and period index.
     * Supports comma/slash-separated keywords like "2教,2号教学楼" or "操场,田径场".
     * If keyword is "*" or "其他", it acts as a fallback only when no specific keyword matches.
     */
    fun matchVenueRule(
        location: String,
        periodIndex: Int,
        venueTimeRules: List<VenueTimeRuleEntity>
    ): VenueTimeRuleEntity? {
        if (location.isBlank() || venueTimeRules.isEmpty()) return null
        val normalizedLoc = location.lowercase().replace(" ", "")
        var fallbackRule: VenueTimeRuleEntity? = null

        for (rule in venueTimeRules) {
            if (rule.periodIndex != periodIndex) continue
            val tokens = rule.locationKeywords
                .split(",", "，", "/", "、", ";")
                .map { it.trim().lowercase().replace(" ", "") }
                .filter { it.isNotEmpty() }

            if (tokens.any { it == "*" || it == "其他" || it == "其他场所" }) {
                if (fallbackRule == null) fallbackRule = rule
                continue
            }
            if (tokens.any { normalizedLoc.contains(it) }) {
                return rule
            }
        }
        return fallbackRule
    }

    fun resolveDaySchedule(
        date: LocalDate,
        semester: SemesterEntity,
        courses: List<CourseEntity>,
        sessions: List<CourseSessionEntity>,
        overrides: List<ScheduleOverrideEntity>,
        timeSlots: List<TimeSlotEntity>,
        includeNonCurrentWeek: Boolean = false,
        venueTimeRules: List<VenueTimeRuleEntity> = emptyList()
    ): ResolvedDaySchedule {
        val startMonday = parseStartMonday(semester)
        val weekNumber = weekNumberForDate(startMonday, date)
        val actualDow = date.dayOfWeek.value
        val dateIso = date.format(ISO_DATE)
        val dayOverrides = overrides.filter { it.dateIso == dateIso }

        val dayOff = dayOverrides.firstOrNull { it.type == OverrideType.DAY_OFF.name }
        if (dayOff != null) {
            val label = dayOff.note.ifBlank { "今日放假停课" }
            return ResolvedDaySchedule(
                date = date,
                weekNumber = weekNumber,
                actualDayOfWeek = actualDow,
                effectiveDayOfWeek = actualDow,
                isDayOff = true,
                bannerMessage = label,
                blocks = emptyList(),
                clusters = emptyList()
            )
        }

        val daySwap = dayOverrides.firstOrNull { it.type == OverrideType.DAY_SWAP.name }
        val effectiveDow = daySwap?.mappedDayOfWeek?.takeIf { it in 1..7 } ?: actualDow
        val banner = if (daySwap != null) {
            val customNote = daySwap.note.takeIf { it.isNotBlank() }?.let { "（$it）" } ?: ""
            "调休：今日按${dayOfWeekShortLabel(effectiveDow)}课表执行$customNote"
        } else null

        val courseById = courses.associateBy { it.id }
        val slotByPeriod = timeSlots.associateBy { it.periodIndex }
        val cancelBySession = dayOverrides
            .filter { it.type == OverrideType.SESSION_CANCEL.name && it.targetSessionId != null }
            .associateBy { it.targetSessionId!! }
        val moveBySession = dayOverrides
            .filter { it.type == OverrideType.SESSION_MOVE.name && it.targetSessionId != null }
            .associateBy { it.targetSessionId!! }

        val resolvedBlocks = mutableListOf<ResolvedCourseBlock>()
        for (session in sessions) {
            if (session.dayOfWeek != effectiveDow) continue
            val course = courseById[session.courseId] ?: continue
            val weeks = parseWeeksCsv(session.weeksCsv)
            val isActive = weekNumber in weeks

            if (!isActive && !includeNonCurrentWeek) continue

            val cancelOverride = cancelBySession[session.id]
            val moveOverride = moveBySession[session.id]

            val finalStart = moveOverride?.newStartPeriod ?: session.startPeriod
            val finalEnd = moveOverride?.newEndPeriod ?: session.endPeriod
            val finalLocation = moveOverride?.newLocation?.takeIf { it.isNotBlank() } ?: session.location

            val startVenueRule = matchVenueRule(finalLocation, finalStart, venueTimeRules)
            val endVenueRule = matchVenueRule(finalLocation, finalEnd, venueTimeRules)
            val startTime = startVenueRule?.startTime
                ?: slotByPeriod[finalStart]?.startTime
                ?: defaultStartTime(finalStart)
            val endTime = endVenueRule?.endTime
                ?: slotByPeriod[finalEnd]?.endTime
                ?: defaultEndTime(finalEnd)
            val venueLabel = startVenueRule?.venueLabel ?: endVenueRule?.venueLabel

            resolvedBlocks.add(
                ResolvedCourseBlock(
                    course = course,
                    session = session,
                    date = date,
                    weekNumber = weekNumber,
                    startPeriod = finalStart,
                    endPeriod = finalEnd,
                    location = finalLocation,
                    startTime = startTime,
                    endTime = endTime,
                    isActiveThisWeek = isActive,
                    isTemporarilyMoved = moveOverride != null,
                    isCanceled = cancelOverride != null,
                    overrideNote = cancelOverride?.note ?: moveOverride?.note ?: "",
                    matchedVenueLabel = venueLabel
                )
            )
        }

        // Exclude canceled courses when only active courses are needed (keep visible with tag if needed)
        val sortedBlocks = resolvedBlocks.sortedWith(
            compareBy<ResolvedCourseBlock> { it.startPeriod }
                .thenByDescending { it.isActiveThisWeek && !it.isCanceled }
                .thenBy { it.endPeriod }
        )

        val clusters = groupOverlappingBlocks(sortedBlocks)

        return ResolvedDaySchedule(
            date = date,
            weekNumber = weekNumber,
            actualDayOfWeek = actualDow,
            effectiveDayOfWeek = effectiveDow,
            isDayOff = false,
            bannerMessage = banner,
            blocks = sortedBlocks,
            clusters = clusters
        )
    }

    /**
     * Groups overlapping time blocks into PeriodClusters so colliding classes
     * (e.g., retake + elective at the same period) are displayed cleanly with a conflict badge.
     */
    fun groupOverlappingBlocks(blocks: List<ResolvedCourseBlock>): List<PeriodCluster> {
        if (blocks.isEmpty()) return emptyList()
        val sorted = blocks.sortedWith(
            compareBy<ResolvedCourseBlock> { it.startPeriod }.thenByDescending { it.endPeriod }
        )
        val clusters = mutableListOf<PeriodCluster>()
        var currentStart = sorted[0].startPeriod
        var currentEnd = sorted[0].endPeriod
        var currentList = mutableListOf(sorted[0])

        for (i in 1 until sorted.size) {
            val b = sorted[i]
            if (b.startPeriod <= currentEnd) {
                currentList.add(b)
                if (b.endPeriod > currentEnd) currentEnd = b.endPeriod
            } else {
                clusters.add(PeriodCluster(currentStart, currentEnd, currentList))
                currentStart = b.startPeriod
                currentEnd = b.endPeriod
                currentList = mutableListOf(b)
            }
        }
        clusters.add(PeriodCluster(currentStart, currentEnd, currentList))
        return clusters
    }

    fun findNextOrOngoingBlock(
        daySchedule: ResolvedDaySchedule,
        now: LocalTime
    ): Pair<ResolvedCourseBlock, Boolean>? {
        val active = daySchedule.blocks
            .filter { it.isActiveThisWeek && !it.isCanceled }
            .sortedBy { it.startPeriod }

        for (block in active) {
            val start = parseLocalTime(block.startTime) ?: continue
            val end = parseLocalTime(block.endTime) ?: continue
            if (!now.isBefore(start) && now.isBefore(end)) {
                return block to true // ongoing
            }
            if (now.isBefore(start)) {
                return block to false // upcoming
            }
        }
        return null
    }

    fun parseLocalTime(hhmm: String): LocalTime? =
        runCatching { LocalTime.parse(hhmm.trim()) }.getOrNull()

    fun defaultTimeSlots(semesterId: Long): List<TimeSlotEntity> = listOf(
        TimeSlotEntity(semesterId = semesterId, periodIndex = 1, startTime = "08:00", endTime = "08:45"),
        TimeSlotEntity(semesterId = semesterId, periodIndex = 2, startTime = "08:55", endTime = "09:40"),
        TimeSlotEntity(semesterId = semesterId, periodIndex = 3, startTime = "10:00", endTime = "10:45"),
        TimeSlotEntity(semesterId = semesterId, periodIndex = 4, startTime = "10:55", endTime = "11:40"),
        TimeSlotEntity(semesterId = semesterId, periodIndex = 5, startTime = "14:00", endTime = "14:45"),
        TimeSlotEntity(semesterId = semesterId, periodIndex = 6, startTime = "14:55", endTime = "15:40"),
        TimeSlotEntity(semesterId = semesterId, periodIndex = 7, startTime = "16:00", endTime = "16:45"),
        TimeSlotEntity(semesterId = semesterId, periodIndex = 8, startTime = "16:55", endTime = "17:40"),
        TimeSlotEntity(semesterId = semesterId, periodIndex = 9, startTime = "19:00", endTime = "19:45"),
        TimeSlotEntity(semesterId = semesterId, periodIndex = 10, startTime = "19:55", endTime = "20:40"),
        TimeSlotEntity(semesterId = semesterId, periodIndex = 11, startTime = "20:50", endTime = "21:35"),
        TimeSlotEntity(semesterId = semesterId, periodIndex = 12, startTime = "21:45", endTime = "22:30")
    )

    private fun defaultStartTime(period: Int): String =
        defaultTimeSlots(0).firstOrNull { it.periodIndex == period }?.startTime ?: "08:00"

    private fun defaultEndTime(period: Int): String =
        defaultTimeSlots(0).firstOrNull { it.periodIndex == period }?.endTime ?: "08:45"
}
