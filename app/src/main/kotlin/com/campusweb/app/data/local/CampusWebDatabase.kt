package com.campusweb.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.campusweb.app.data.local.dao.AttendanceDao
import com.campusweb.app.data.local.dao.EventDao
import com.campusweb.app.data.local.dao.HolidayDao
import com.campusweb.app.data.local.dao.MarkDao
import com.campusweb.app.data.local.dao.SubjectDao
import com.campusweb.app.data.local.dao.TimetableDao
import com.campusweb.app.data.local.dao.UserProfileDao
import com.campusweb.app.data.local.entity.AttendanceRecordEntity
import com.campusweb.app.data.local.entity.CampusEventEntity
import com.campusweb.app.data.local.entity.HolidayEntity
import com.campusweb.app.data.local.entity.MarkEntity
import com.campusweb.app.data.local.entity.SubjectEntity
import com.campusweb.app.data.local.entity.TimetableSlotEntity
import com.campusweb.app.data.local.entity.UserProfileEntity

@Database(
    entities = [
        UserProfileEntity::class,
        SubjectEntity::class,
        TimetableSlotEntity::class,
        AttendanceRecordEntity::class,
        MarkEntity::class,
        HolidayEntity::class,
        CampusEventEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class CampusWebDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun subjectDao(): SubjectDao
    abstract fun timetableDao(): TimetableDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun markDao(): MarkDao
    abstract fun holidayDao(): HolidayDao
    abstract fun eventDao(): EventDao
}
