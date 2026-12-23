package com.qingke.timetable.data

import com.qingke.timetable.domain.TimetableEngine
import com.qingke.timetable.importer.ImportedCourseDraft
import java.time.LocalDate

data class SessionDraft(
    val dayOfWeek: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val location: String,
    val weeks: List<Int>
)

class TimetableRepository(private val dao: TimetableDao) {

    fun observeSemesters() = dao.observeSemesters()
    fun observeActiveSemester() = dao.observeActiveSemester()
    fun observeTimeSlots(semesterId: Long) = dao.observeTimeSlots(semesterId)
    fun observeCourses(semesterId: Long) = dao.observeCourses(semesterId)
    fun observeSessions(semesterId: Long) = dao.observeSessionsForSemester(semesterId)
    fun observeOverrides(semesterId: Long) = dao.observeOverrides(semesterId)
    fun observeTasks(semesterId: Long) = dao.observeTasks(semesterId)
    fun observeVenueTimeRules(semesterId: Long) = dao.observeVenueTimeRules(semesterId)

    suspend fun getActiveSemesterSync() = dao.getActiveSemesterSync()
    suspend fun getTimeSlotsSync(semesterId: Long) = dao.getTimeSlotsSync(semesterId)
    suspend fun getCoursesSync(semesterId: Long) = dao.getCoursesSync(semesterId)
    suspend fun getSessionsSync(semesterId: Long) = dao.getSessionsForSemesterSync(semesterId)
    suspend fun getOverridesSync(semesterId: Long) = dao.getOverridesSync(semesterId)
    suspend fun getVenueTimeRulesSync(semesterId: Long) = dao.getVenueTimeRulesSync(semesterId)

    /**
     * Seeds an initial semester + realistic sample schedule on first launch so the user
     * immediately experiences week grid, irregular weeks, conflict badge, overrides, and tasks.
     */
    suspend fun ensureSeeded() {
        if (dao.countSemesters() > 0) return

        val today = LocalDate.now()
        // Set semester start to 2 weeks before current Monday so current week is Week 3
        val startMonday = TimetableEngine.mondayOfWeek(today).minusWeeks(2)
        val semesterId = dao.insertSemester(
            SemesterEntity(
                name = "${today.year} 秋季学期",
                startMondayIso = startMonday.format(TimetableEngine.ISO_DATE),
                totalWeeks = 18,
                isActive = true
            )
        )
        dao.insertTimeSlots(TimetableEngine.defaultTimeSlots(semesterId))

        // Sample courses
        val cAlgo = dao.insertCourse(
            CourseEntity(
                semesterId = semesterId,
                name = "数据结构与算法",
                teacher = "陈明远",
                credits = 4.0f,
                colorIndex = 0,
                note = "期末闭卷 60% + 机试 25% + 平时 15%",
                attendedCount = 4
            )
        )
        val cOs = dao.insertCourse(
            CourseEntity(
                semesterId = semesterId,
                name = "操作系统原理",
                teacher = "林静怡",
                credits = 3.5f,
                colorIndex = 1,
                note = "实验课在双周三下午",
                attendedCount = 3
            )
        )
        val cMath = dao.insertCourse(
            CourseEntity(
                semesterId = semesterId,
                name = "概率论与数理统计",
                teacher = "周立峰",
                credits = 3.0f,
                colorIndex = 2,
                attendedCount = 4
            )
        )
        val cDesign = dao.insertCourse(
            CourseEntity(
                semesterId = semesterId,
                name = "人机交互与界面设计",
                teacher = "苏婉清",
                credits = 2.0f,
                colorIndex = 3,
                note = "小组作品展示在 14 周",
                attendedCount = 2
            )
        )
        val cEnglish = dao.insertCourse(
            CourseEntity(
                semesterId = semesterId,
                name = "学术英语写作",
                teacher = "Dr. Miller",
                credits = 2.0f,
                colorIndex = 4,
                attendedCount = 2
            )
        )
        val cAiLab = dao.insertCourse(
            CourseEntity(
                semesterId = semesterId,
                name = "人工智能实践（选修）",
                teacher = "赵子昂",
                credits = 1.5f,
                colorIndex = 5,
                note = "与周四晚间部分周次冲突示例",
                attendedCount = 1
            )
        )
        val cPe = dao.insertCourse(
            CourseEntity(
                semesterId = semesterId,
                name = "羽毛球专项",
                teacher = "王教练",
                credits = 1.0f,
                colorIndex = 6
            )
        )

        val all16 = TimetableEngine.toWeeksCsv((1..16).toList())
        val odd15 = TimetableEngine.toWeeksCsv((1..15 step 2).toList())
        val even16 = TimetableEngine.toWeeksCsv((2..16 step 2).toList())
        val irregular = TimetableEngine.toWeeksCsv(listOf(1, 2, 3, 5, 6, 8, 9, 10, 12))

        dao.insertSessions(
            listOf(
                CourseSessionEntity(courseId = cAlgo, dayOfWeek = 1, startPeriod = 1, endPeriod = 2, location = "教三-204", weeksCsv = all16),
                CourseSessionEntity(courseId = cAlgo, dayOfWeek = 3, startPeriod = 3, endPeriod = 4, location = "教三-204", weeksCsv = all16),
                CourseSessionEntity(courseId = cOs, dayOfWeek = 1, startPeriod = 5, endPeriod = 6, location = "计科楼-301", weeksCsv = all16),
                CourseSessionEntity(courseId = cOs, dayOfWeek = 3, startPeriod = 7, endPeriod = 8, location = "信息实验楼-B402", weeksCsv = even16),
                CourseSessionEntity(courseId = cMath, dayOfWeek = 2, startPeriod = 1, endPeriod = 2, location = "理教-108", weeksCsv = all16),
                CourseSessionEntity(courseId = cMath, dayOfWeek = 4, startPeriod = 3, endPeriod = 4, location = "理教-108", weeksCsv = all16),
                CourseSessionEntity(courseId = cDesign, dayOfWeek = 2, startPeriod = 5, endPeriod = 6, location = "艺设楼-405", weeksCsv = odd15),
                CourseSessionEntity(courseId = cDesign, dayOfWeek = 4, startPeriod = 9, endPeriod = 10, location = "艺设楼-405", weeksCsv = all16),
                // Deliberate conflict with cDesign on Thursday 9-10 for irregular weeks to showcase conflict stacking
                CourseSessionEntity(courseId = cAiLab, dayOfWeek = 4, startPeriod = 9, endPeriod = 10, location = "创新中心-512", weeksCsv = irregular),
                CourseSessionEntity(courseId = cEnglish, dayOfWeek = 5, startPeriod = 1, endPeriod = 2, location = "外语楼-210", weeksCsv = all16),
                CourseSessionEntity(courseId = cPe, dayOfWeek = 5, startPeriod = 5, endPeriod = 6, location = "综合体育馆-2F", weeksCsv = all16)
            )
        )

        // Sample tasks (homework + exam countdown)
        dao.insertTask(
            CourseTaskEntity(
                semesterId = semesterId,
                courseId = cAlgo,
                title = "Lab 2：红黑树插入与平衡实验报告",
                category = TaskCategory.HOMEWORK.name,
                dueDateIso = today.plusDays(2).format(TimetableEngine.ISO_DATE),
                dueTime = "23:59",
                note = "需提交源码与复杂度分析 PDF"
            )
        )
        dao.insertTask(
            CourseTaskEntity(
                semesterId = semesterId,
                courseId = cMath,
                title = "概率论期中随堂测验",
                category = TaskCategory.EXAM.name,
                dueDateIso = today.plusDays(9).format(TimetableEngine.ISO_DATE),
                dueTime = "10:00",
                note = "重点复习第 1–4 章条件概率与分布"
            )
        )
        dao.insertTask(
            CourseTaskEntity(
                semesterId = semesterId,
                courseId = cDesign,
                title = "课表 App 交互原型评审",
                category = TaskCategory.PROJECT.name,
                dueDateIso = today.plusDays(5).format(TimetableEngine.ISO_DATE),
                dueTime = "14:00",
                note = "准备动效演示与竞品痛点总结"
            )
        )
    }

    suspend fun createSemester(name: String, startMondayIso: String, totalWeeks: Int): Long {
        val id = dao.insertSemester(
            SemesterEntity(
                name = name.ifBlank { "新学期" },
                startMondayIso = startMondayIso,
                totalWeeks = totalWeeks.coerceIn(1, 30),
                isActive = true
            )
        )
        dao.setActiveSemester(id)
        dao.insertTimeSlots(TimetableEngine.defaultTimeSlots(id))
        return id
    }

    suspend fun updateSemester(semester: SemesterEntity) = dao.updateSemester(semester)
    suspend fun switchSemester(semesterId: Long) = dao.setActiveSemester(semesterId)
    suspend fun updateTimeSlot(slot: TimeSlotEntity) = dao.updateTimeSlot(slot)

    suspend fun saveCourseWithSessions(
        semesterId: Long,
        existingCourse: CourseEntity?,
        name: String,
        teacher: String,
        credits: Float,
        colorIndex: Int,
        note: String,
        sessions: List<SessionDraft>
    ): Long {
        val courseId = if (existingCourse == null) {
            dao.insertCourse(
                CourseEntity(
                    semesterId = semesterId,
                    name = name.trim(),
                    teacher = teacher.trim(),
                    credits = credits,
                    colorIndex = colorIndex,
                    note = note.trim()
                )
            )
        } else {
            dao.updateCourse(
                existingCourse.copy(
                    name = name.trim(),
                    teacher = teacher.trim(),
                    credits = credits,
                    colorIndex = colorIndex,
                    note = note.trim()
                )
            )
            dao.deleteSessionsByCourseId(existingCourse.id)
            existingCourse.id
        }

        val sessionEntities = sessions.map { draft ->
            CourseSessionEntity(
                courseId = courseId,
                dayOfWeek = draft.dayOfWeek.coerceIn(1, 7),
                startPeriod = draft.startPeriod.coerceIn(1, 12),
                endPeriod = draft.endPeriod.coerceIn(draft.startPeriod.coerceIn(1, 12), 12),
                location = draft.location.trim(),
                weeksCsv = TimetableEngine.toWeeksCsv(draft.weeks.ifEmpty { (1..16).toList() })
            )
        }
        dao.insertSessions(sessionEntities)
        return courseId
    }

    suspend fun deleteCourse(course: CourseEntity) = dao.deleteCourse(course)

    suspend fun moveSessionPermanently(
        session: CourseSessionEntity,
        newDayOfWeek: Int,
        newStartPeriod: Int,
        newEndPeriod: Int
    ) {
        val clampedDay = newDayOfWeek.coerceIn(1, 7)
        val clampedStart = newStartPeriod.coerceIn(1, 12)
        val clampedEnd = newEndPeriod.coerceIn(clampedStart, 12)
        dao.updateSession(
            session.copy(
                dayOfWeek = clampedDay,
                startPeriod = clampedStart,
                endPeriod = clampedEnd
            )
        )
    }

    suspend fun recordAttendance(course: CourseEntity, present: Boolean) {
        val updated = if (present) {
            course.copy(attendedCount = course.attendedCount + 1)
        } else {
            course.copy(absentCount = course.absentCount + 1)
        }
        dao.updateCourse(updated)
    }

    suspend fun clearSemesterCourses(semesterId: Long) {
        dao.clearCourseLinkedTasksForSemester(semesterId)
        dao.clearCoursesForSemester(semesterId)
    }

    suspend fun importCourseDrafts(
        semesterId: Long,
        drafts: List<ImportedCourseDraft>,
        replaceExisting: Boolean
    ): Int {
        if (replaceExisting) {
            dao.clearCourseLinkedTasksForSemester(semesterId)
            dao.clearCoursesForSemester(semesterId)
        }
        // Group drafts by course name + teacher so multiple sessions belong to one CourseEntity
        val grouped = drafts.filter { it.name.isNotBlank() }
            .groupBy { it.name.trim() to it.teacher.trim() }

        var colorCounter = dao.getCoursesSync(semesterId).size
        var importedSessions = 0
        for ((key, items) in grouped) {
            val (courseName, teacher) = key
            val colorIndex = colorCounter % 10
            colorCounter++
            val courseId = dao.insertCourse(
                CourseEntity(
                    semesterId = semesterId,
                    name = courseName,
                    teacher = teacher,
                    credits = items.firstOrNull()?.credits ?: 2.0f,
                    colorIndex = colorIndex,
                    note = items.firstOrNull()?.note ?: ""
                )
            )
            val sessions = items.map { item ->
                val weeks = TimetableEngine.parseWeeksSpec(item.weeksSpec).ifEmpty { (1..16).toList() }
                val start = item.startPeriod.coerceIn(1, 12)
                val end = item.endPeriod.coerceIn(start, 12)
                CourseSessionEntity(
                    courseId = courseId,
                    dayOfWeek = item.dayOfWeek.coerceIn(1, 7),
                    startPeriod = start,
                    endPeriod = end,
                    location = item.location.trim(),
                    weeksCsv = TimetableEngine.toWeeksCsv(weeks)
                )
            }
            dao.insertSessions(sessions)
            importedSessions += sessions.size
        }
        return importedSessions
    }

    // Overrides
    suspend fun addOverride(override: ScheduleOverrideEntity) = dao.insertOverride(override)
    suspend fun deleteOverride(override: ScheduleOverrideEntity) = dao.deleteOverride(override)

    // Tasks
    suspend fun saveTask(task: CourseTaskEntity) = dao.insertTask(task)
    suspend fun toggleTaskDone(task: CourseTaskEntity) = dao.updateTask(task.copy(isDone = !task.isDone))
    suspend fun deleteTask(task: CourseTaskEntity) = dao.deleteTask(task)

    // Venue-specific bell schedule rules & batch import
    suspend fun addVenueTimeRule(rule: VenueTimeRuleEntity) = dao.insertVenueTimeRule(rule)
    suspend fun deleteVenueTimeRule(rule: VenueTimeRuleEntity) = dao.deleteVenueTimeRule(rule)

    suspend fun applyBellSchedule(
        semesterId: Long,
        timeSlots: List<com.qingke.timetable.importer.ImportedTimeSlotDraft>,
        venueRules: List<com.qingke.timetable.importer.ImportedVenueRuleDraft>,
        replaceVenueRules: Boolean = true
    ) {
        if (timeSlots.isNotEmpty()) {
            val existing = dao.getTimeSlotsSync(semesterId).associateBy { it.periodIndex }.toMutableMap()
            timeSlots.forEach { draft ->
                val cur = existing[draft.periodIndex]
                if (cur != null) {
                    dao.updateTimeSlot(cur.copy(startTime = draft.startTime, endTime = draft.endTime))
                } else {
                    dao.insertTimeSlots(
                        listOf(
                            TimeSlotEntity(
                                semesterId = semesterId,
                                periodIndex = draft.periodIndex,
                                startTime = draft.startTime,
                                endTime = draft.endTime
                            )
                        )
                    )
                }
            }
        }
        if (replaceVenueRules) {
            dao.clearVenueTimeRules(semesterId)
        }
        if (venueRules.isNotEmpty()) {
            dao.insertVenueTimeRules(
                venueRules.map { r ->
                    VenueTimeRuleEntity(
                        semesterId = semesterId,
                        venueLabel = r.venueLabel.trim(),
                        locationKeywords = r.locationKeywords.trim(),
                        periodIndex = r.periodIndex.coerceIn(1, 12),
                        startTime = r.startTime.trim(),
                        endTime = r.endTime.trim(),
                        note = r.note.trim()
                    )
                }
            )
        }
    }

    // Sticky next-class memo
    suspend fun updateCourseNextMemo(courseId: Long, memo: String) {
        dao.updateCourseNextMemo(courseId, memo.trim())
    }

    // Friends' timetables
    fun observeFriends() = dao.observeFriends()

    suspend fun saveFriend(name: String, shareCode: String, colorIndex: Int): Long {
        return dao.insertFriend(
            FriendScheduleEntity(
                name = name.trim(),
                colorIndex = colorIndex,
                shareCode = shareCode.trim(),
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteFriend(friend: FriendScheduleEntity) = dao.deleteFriend(friend)
}
