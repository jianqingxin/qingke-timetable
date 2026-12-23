package com.qingke.timetable.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TimetableDao {
    // Semesters
    @Query("SELECT * FROM semesters ORDER BY id ASC")
    fun observeSemesters(): Flow<List<SemesterEntity>>

    @Query("SELECT * FROM semesters WHERE isActive = 1 LIMIT 1")
    fun observeActiveSemester(): Flow<SemesterEntity?>

    @Query("SELECT * FROM semesters WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveSemesterSync(): SemesterEntity?

    @Query("SELECT COUNT(*) FROM semesters")
    suspend fun countSemesters(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSemester(semester: SemesterEntity): Long

    @Update
    suspend fun updateSemester(semester: SemesterEntity)

    @Query("UPDATE semesters SET isActive = CASE WHEN id = :semesterId THEN 1 ELSE 0 END")
    suspend fun setActiveSemester(semesterId: Long)

    // Time slots
    @Query("SELECT * FROM time_slots WHERE semesterId = :semesterId ORDER BY periodIndex ASC")
    fun observeTimeSlots(semesterId: Long): Flow<List<TimeSlotEntity>>

    @Query("SELECT * FROM time_slots WHERE semesterId = :semesterId ORDER BY periodIndex ASC")
    suspend fun getTimeSlotsSync(semesterId: Long): List<TimeSlotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimeSlots(slots: List<TimeSlotEntity>)

    @Update
    suspend fun updateTimeSlot(slot: TimeSlotEntity)

    @Query("DELETE FROM time_slots WHERE semesterId = :semesterId")
    suspend fun deleteTimeSlotsForSemester(semesterId: Long)

    // Courses
    @Query("SELECT * FROM courses WHERE semesterId = :semesterId ORDER BY id ASC")
    fun observeCourses(semesterId: Long): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses WHERE semesterId = :semesterId ORDER BY id ASC")
    suspend fun getCoursesSync(semesterId: Long): List<CourseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourse(course: CourseEntity): Long

    @Update
    suspend fun updateCourse(course: CourseEntity)

    @Delete
    suspend fun deleteCourse(course: CourseEntity)

    @Query("DELETE FROM courses WHERE semesterId = :semesterId")
    suspend fun clearCoursesForSemester(semesterId: Long)

    // Sessions
    @Query(
        """
        SELECT cs.* FROM course_sessions cs
        INNER JOIN courses c ON cs.courseId = c.id
        WHERE c.semesterId = :semesterId
        ORDER BY cs.dayOfWeek ASC, cs.startPeriod ASC
        """
    )
    fun observeSessionsForSemester(semesterId: Long): Flow<List<CourseSessionEntity>>

    @Query(
        """
        SELECT cs.* FROM course_sessions cs
        INNER JOIN courses c ON cs.courseId = c.id
        WHERE c.semesterId = :semesterId
        ORDER BY cs.dayOfWeek ASC, cs.startPeriod ASC
        """
    )
    suspend fun getSessionsForSemesterSync(semesterId: Long): List<CourseSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: CourseSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(sessions: List<CourseSessionEntity>)

    @Update
    suspend fun updateSession(session: CourseSessionEntity)

    @Delete
    suspend fun deleteSession(session: CourseSessionEntity)

    @Query("DELETE FROM course_sessions WHERE courseId = :courseId")
    suspend fun deleteSessionsByCourseId(courseId: Long)

    // Schedule overrides (holiday swap, single cancel, single room change)
    @Query("SELECT * FROM schedule_overrides WHERE semesterId = :semesterId ORDER BY dateIso DESC, id DESC")
    fun observeOverrides(semesterId: Long): Flow<List<ScheduleOverrideEntity>>

    @Query("SELECT * FROM schedule_overrides WHERE semesterId = :semesterId")
    suspend fun getOverridesSync(semesterId: Long): List<ScheduleOverrideEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOverride(override: ScheduleOverrideEntity): Long

    @Delete
    suspend fun deleteOverride(override: ScheduleOverrideEntity)

    // Course tasks (homework / exam countdowns)
    @Query("SELECT * FROM course_tasks WHERE semesterId = :semesterId ORDER BY isDone ASC, dueDateIso ASC, dueTime ASC")
    fun observeTasks(semesterId: Long): Flow<List<CourseTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: CourseTaskEntity): Long

    @Update
    suspend fun updateTask(task: CourseTaskEntity)

    @Delete
    suspend fun deleteTask(task: CourseTaskEntity)

    @Query("DELETE FROM course_tasks WHERE semesterId = :semesterId AND courseId IS NOT NULL")
    suspend fun clearCourseLinkedTasksForSemester(semesterId: Long)

    // Venue-specific bell schedule rules
    @Query("SELECT * FROM venue_time_rules WHERE semesterId = :semesterId ORDER BY venueLabel ASC, periodIndex ASC")
    fun observeVenueTimeRules(semesterId: Long): Flow<List<VenueTimeRuleEntity>>

    @Query("SELECT * FROM venue_time_rules WHERE semesterId = :semesterId ORDER BY periodIndex ASC")
    suspend fun getVenueTimeRulesSync(semesterId: Long): List<VenueTimeRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVenueTimeRule(rule: VenueTimeRuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVenueTimeRules(rules: List<VenueTimeRuleEntity>)

    @Delete
    suspend fun deleteVenueTimeRule(rule: VenueTimeRuleEntity)

    @Query("DELETE FROM venue_time_rules WHERE semesterId = :semesterId")
    suspend fun clearVenueTimeRules(semesterId: Long)

    // Next-class sticky memo
    @Query("UPDATE courses SET nextClassMemo = :memo WHERE id = :courseId")
    suspend fun updateCourseNextMemo(courseId: Long, memo: String)

    // Friend schedules
    @Query("SELECT * FROM friend_schedules ORDER BY updatedAtMillis DESC, id DESC")
    fun observeFriends(): Flow<List<FriendScheduleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFriend(friend: FriendScheduleEntity): Long

    @Delete
    suspend fun deleteFriend(friend: FriendScheduleEntity)
}
