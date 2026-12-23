package com.qingke.timetable.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "semesters")
data class SemesterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startMondayIso: String, // yyyy-MM-dd
    val totalWeeks: Int = 20,
    val isActive: Boolean = true
)

@Entity(
    tableName = "time_slots",
    foreignKeys = [
        ForeignKey(
            entity = SemesterEntity::class,
            parentColumns = ["id"],
            childColumns = ["semesterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("semesterId")]
)
data class TimeSlotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val semesterId: Long,
    val periodIndex: Int, // 1..12
    val startTime: String, // HH:mm
    val endTime: String    // HH:mm
)

@Entity(
    tableName = "courses",
    foreignKeys = [
        ForeignKey(
            entity = SemesterEntity::class,
            parentColumns = ["id"],
            childColumns = ["semesterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("semesterId")]
)
data class CourseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val semesterId: Long,
    val name: String,
    val teacher: String = "",
    val credits: Float = 2.0f,
    val colorIndex: Int = 0,
    val note: String = "",
    val attendedCount: Int = 0,
    val absentCount: Int = 0,
    val nextClassMemo: String = ""
)

@Entity(
    tableName = "course_sessions",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("courseId")]
)
data class CourseSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long,
    val dayOfWeek: Int, // 1 = Monday .. 7 = Sunday
    val startPeriod: Int,
    val endPeriod: Int,
    val location: String = "",
    val weeksCsv: String // e.g. "1,2,3,4,5,6,7,8"
)

enum class OverrideType {
    DAY_SWAP,       // 整日调休：某日按周 X 课表执行
    DAY_OFF,        // 整日放假：某日无课
    SESSION_CANCEL, // 单次停课：指定某天某节课取消
    SESSION_MOVE    // 单次换教室/临时改节次
}

@Entity(
    tableName = "schedule_overrides",
    foreignKeys = [
        ForeignKey(
            entity = SemesterEntity::class,
            parentColumns = ["id"],
            childColumns = ["semesterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("semesterId"), Index("dateIso")]
)
data class ScheduleOverrideEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val semesterId: Long,
    val dateIso: String, // yyyy-MM-dd
    val type: String,    // OverrideType.name
    val mappedDayOfWeek: Int? = null,
    val targetSessionId: Long? = null,
    val newLocation: String? = null,
    val newStartPeriod: Int? = null,
    val newEndPeriod: Int? = null,
    val note: String = ""
)

enum class TaskCategory(val label: String) {
    HOMEWORK("作业"),
    EXAM("考试"),
    QUIZ("测验"),
    PROJECT("实验/项目")
}

@Entity(
    tableName = "course_tasks",
    foreignKeys = [
        ForeignKey(
            entity = SemesterEntity::class,
            parentColumns = ["id"],
            childColumns = ["semesterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("semesterId"), Index("courseId")]
)
data class CourseTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val semesterId: Long,
    val courseId: Long? = null,
    val title: String,
    val category: String = TaskCategory.HOMEWORK.name,
    val dueDateIso: String, // yyyy-MM-dd
    val dueTime: String = "23:59",
    val note: String = "",
    val isDone: Boolean = false
)

/**
 * Building / venue-specific time rule for schools whose class times vary by location
 * (e.g., 1教 vs 2教 vs 操场/田径场 for periods 3–4).
 * `locationKeywords` supports comma-separated aliases like "操场,田径场".
 */
@Entity(
    tableName = "venue_time_rules",
    foreignKeys = [
        ForeignKey(
            entity = SemesterEntity::class,
            parentColumns = ["id"],
            childColumns = ["semesterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("semesterId")]
)
data class VenueTimeRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val semesterId: Long,
    val venueLabel: String,       // e.g. "2教" or "操场/田径场"
    val locationKeywords: String, // comma-separated match keywords, e.g. "2教,2号教学楼"
    val periodIndex: Int,         // 1..12
    val startTime: String,        // HH:mm
    val endTime: String,          // HH:mm
    val note: String = ""
)

/**
 * Saved friend timetable imported via QINGKE1/QINGKE2 share code, enabling live status checks
 * ("TA 现在在上什么课") and common free-slot radar for hanging out or studying together.
 */
@Entity(tableName = "friend_schedules")
data class FriendScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorIndex: Int = 0,
    val shareCode: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)
