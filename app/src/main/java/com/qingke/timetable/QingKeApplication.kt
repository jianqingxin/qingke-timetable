package com.qingke.timetable

import android.app.Application
import com.qingke.timetable.data.AppPreferences
import com.qingke.timetable.data.TimetableDatabase
import com.qingke.timetable.data.TimetableRepository
import com.qingke.timetable.notification.ReminderScheduler

class QingKeApplication : Application() {
    lateinit var database: TimetableDatabase
        private set
    lateinit var repository: TimetableRepository
        private set
    lateinit var preferences: AppPreferences
        private set

    override fun onCreate() {
        super.onCreate()
        CrashGuardActivity.install(this)
        database = TimetableDatabase.getInstance(this)
        repository = TimetableRepository(database.timetableDao())
        preferences = AppPreferences(this)
        runCatching { ReminderScheduler.ensureChannel(this) }
    }
}
