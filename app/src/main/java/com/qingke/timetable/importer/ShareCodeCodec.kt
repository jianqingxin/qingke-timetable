package com.qingke.timetable.importer

import com.google.gson.Gson
import com.qingke.timetable.data.CourseEntity
import com.qingke.timetable.data.CourseSessionEntity
import com.qingke.timetable.data.SemesterEntity
import com.qingke.timetable.data.TimeSlotEntity
import com.qingke.timetable.data.VenueTimeRuleEntity
import com.qingke.timetable.domain.TimetableEngine
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

private data class SharePayload(
    val version: Int = 2,
    val semesterName: String = "",
    val startMondayIso: String? = null,
    val totalWeeks: Int? = null,
    val items: List<ShareCourseItem> = emptyList(),
    val slots: List<ShareTimeSlotItem>? = null,
    val venueRules: List<ShareVenueRuleItem>? = null
)

private data class ShareCourseItem(
    val n: String = "", // name
    val t: String = "", // teacher
    val l: String = "", // location
    val d: Int = 1,     // dayOfWeek
    val s: Int = 1,     // startPeriod
    val e: Int = 2,     // endPeriod
    val w: String = "", // compact weeks spec
    val c: Float = 0f   // credits
)

private data class ShareTimeSlotItem(
    val p: Int = 1,
    val st: String = "",
    val et: String = ""
)

private data class ShareVenueRuleItem(
    val lb: String = "", // venueLabel
    val kw: String = "", // locationKeywords
    val p: Int = 3,      // periodIndex
    val st: String = "",
    val et: String = "",
    val nt: String = ""  // note
)

data class DecodedShareBundle(
    val semesterName: String,
    val startMondayIso: String? = null,
    val totalWeeks: Int? = null,
    val drafts: List<ImportedCourseDraft> = emptyList(),
    val timeSlots: List<ImportedTimeSlotDraft> = emptyList(),
    val venueRules: List<ImportedVenueRuleDraft> = emptyList()
)

object ShareCodeCodec {
    private const val PREFIX_V1 = "QINGKE1:"
    private const val PREFIX_V2 = "QINGKE2:"
    private val gson = Gson()

    /**
     * Share Code 2.0 (`QINGKE2:`): packs courses, semester start date, total weeks,
     * base bell schedule, and multi-building venue time rules into a single compact code.
     */
    fun encodeFull(
        semester: SemesterEntity,
        courses: List<CourseEntity>,
        sessions: List<CourseSessionEntity>,
        timeSlots: List<TimeSlotEntity>,
        venueRules: List<VenueTimeRuleEntity>
    ): String {
        val courseMap = courses.associateBy { it.id }
        val items = sessions.mapNotNull { session ->
            val course = courseMap[session.courseId] ?: return@mapNotNull null
            val weeks = TimetableEngine.parseWeeksCsv(session.weeksCsv)
            ShareCourseItem(
                n = course.name,
                t = course.teacher,
                l = session.location,
                d = session.dayOfWeek,
                s = session.startPeriod,
                e = session.endPeriod,
                w = TimetableEngine.formatWeeksCompact(weeks),
                c = course.credits
            )
        }
        val slotItems = timeSlots.sortedBy { it.periodIndex }.map {
            ShareTimeSlotItem(p = it.periodIndex, st = it.startTime, et = it.endTime)
        }
        val ruleItems = venueRules.map {
            ShareVenueRuleItem(
                lb = it.venueLabel,
                kw = it.locationKeywords,
                p = it.periodIndex,
                st = it.startTime,
                et = it.endTime,
                nt = it.note
            )
        }
        val payload = SharePayload(
            version = 2,
            semesterName = semester.name,
            startMondayIso = semester.startMondayIso,
            totalWeeks = semester.totalWeeks,
            items = items,
            slots = slotItems.takeIf { it.isNotEmpty() },
            venueRules = ruleItems.takeIf { it.isNotEmpty() }
        )
        return compressPayload(PREFIX_V2, payload)
    }

    /** Legacy v1 encoder kept for unit test & simple share compatibility. */
    fun encode(
        semesterName: String,
        courses: List<CourseEntity>,
        sessions: List<CourseSessionEntity>
    ): String {
        val courseMap = courses.associateBy { it.id }
        val items = sessions.mapNotNull { session ->
            val course = courseMap[session.courseId] ?: return@mapNotNull null
            val weeks = TimetableEngine.parseWeeksCsv(session.weeksCsv)
            ShareCourseItem(
                n = course.name,
                t = course.teacher,
                l = session.location,
                d = session.dayOfWeek,
                s = session.startPeriod,
                e = session.endPeriod,
                w = TimetableEngine.formatWeeksCompact(weeks),
                c = course.credits
            )
        }
        return compressPayload(PREFIX_V1, SharePayload(version = 1, semesterName = semesterName, items = items))
    }

    private fun compressPayload(prefix: String, payload: SharePayload): String {
        val json = gson.toJson(payload)
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { it.write(json.toByteArray(Charsets.UTF_8)) }
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(baos.toByteArray())
        return "$prefix$encoded"
    }

    /** Decodes both `QINGKE1:` and `QINGKE2:` share codes seamlessly. */
    fun decodeBundle(rawCode: String): Result<DecodedShareBundle> = runCatching {
        val trimmed = rawCode.trim()
        val afterPrefix = when {
            trimmed.contains(PREFIX_V2) -> trimmed.substringAfter(PREFIX_V2)
            trimmed.contains(PREFIX_V1) -> trimmed.substringAfter(PREFIX_V1)
            else -> trimmed
        }
        // Strip whitespace/line-breaks inserted by WeChat/QQ on long share codes
        val body = afterPrefix.filter { it.isLetterOrDigit() || it == '-' || it == '_' || it == '=' }
        require(body.isNotEmpty()) { "分享口令为空或格式无效" }
        val compressed = Base64.getUrlDecoder().decode(body)
        val json = GZIPInputStream(ByteArrayInputStream(compressed))
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        val payload = gson.fromJson(json, SharePayload::class.java)
            ?: error("分享口令格式无效")

        val drafts = payload.items.orEmpty().map { item ->
            ImportedCourseDraft(
                name = item.n,
                teacher = item.t,
                location = item.l,
                dayOfWeek = item.d.coerceIn(1, 7),
                startPeriod = item.s.coerceIn(1, 12),
                endPeriod = item.e.coerceIn(item.s.coerceIn(1, 12), 12),
                weeksSpec = item.w,
                credits = item.c
            )
        }
        val slots = payload.slots.orEmpty()
            .filter { it.st.isNotBlank() && it.et.isNotBlank() }
            .map {
                ImportedTimeSlotDraft(
                    periodIndex = it.p.coerceIn(1, 12),
                    startTime = it.st,
                    endTime = it.et
                )
            }
        val rules = payload.venueRules.orEmpty()
            .filter { it.lb.isNotBlank() && it.kw.isNotBlank() }
            .map {
                ImportedVenueRuleDraft(
                    venueLabel = it.lb,
                    locationKeywords = it.kw,
                    periodIndex = it.p.coerceIn(1, 12),
                    startTime = it.st,
                    endTime = it.et,
                    note = it.nt
                )
            }

        DecodedShareBundle(
            semesterName = payload.semesterName.ifBlank { "导入课表" },
            startMondayIso = payload.startMondayIso?.takeIf { Regex("\\d{4}-\\d{2}-\\d{2}").matches(it) },
            totalWeeks = payload.totalWeeks?.takeIf { it in 1..30 },
            drafts = drafts,
            timeSlots = slots,
            venueRules = rules
        )
    }

    /** Legacy pair wrapper kept for existing callers and tests. */
    fun decode(rawCode: String): Result<Pair<String, List<ImportedCourseDraft>>> =
        decodeBundle(rawCode).map { it.semesterName to it.drafts }
}
