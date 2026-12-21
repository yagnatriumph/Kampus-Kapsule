package com.campusweb.app.data.repository

import com.campusweb.app.data.local.CampusWebDatabase
import com.campusweb.app.data.local.SeedData
import com.campusweb.app.data.local.dao.AttendanceDao
import com.campusweb.app.data.local.dao.EventDao
import com.campusweb.app.data.local.dao.HolidayDao
import com.campusweb.app.data.local.dao.MarkDao
import com.campusweb.app.data.local.dao.SubjectDao
import com.campusweb.app.data.local.dao.TimetableDao
import com.campusweb.app.data.local.dao.UserProfileDao
import com.campusweb.app.data.local.entity.UserProfileEntity
import com.campusweb.app.data.local.entity.toDomain
import com.campusweb.app.data.local.entity.toEntity
import com.campusweb.app.data.preferences.UserPreferencesDataStore
import com.campusweb.app.domain.model.AttendanceRecord
import com.campusweb.app.domain.model.AttendanceStatus
import com.campusweb.app.domain.model.CampusEvent
import com.campusweb.app.domain.model.Holiday
import com.campusweb.app.domain.model.MarkEntry
import com.campusweb.app.domain.model.Subject
import com.campusweb.app.domain.model.TimetableSlot
import com.campusweb.app.domain.model.UserPreferences
import com.campusweb.app.domain.model.UsernameUpdateResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

interface CampusRepository {
    val subjects: Flow<List<Subject>>
    val timetableSlots: Flow<List<TimetableSlot>>
    val attendanceRecords: Flow<List<AttendanceRecord>>
    val marks: Flow<List<MarkEntry>>
    val holidays: Flow<List<Holiday>>
    val events: Flow<List<CampusEvent>>

    suspend fun ensureSeeded()
    suspend fun addSubject(subject: Subject): Long
    suspend fun deleteSubject(subject: Subject)
    suspend fun addTimetableSlot(slot: TimetableSlot): Long
    suspend fun deleteTimetableSlot(slot: TimetableSlot)
    suspend fun recordAttendance(
        subjectId: Long,
        date: LocalDate,
        status: AttendanceStatus,
        slotId: Long? = null,
        note: String = ""
    )
    suspend fun deleteAttendance(record: AttendanceRecord)
    suspend fun addMark(mark: MarkEntry): Long
    suspend fun deleteMark(mark: MarkEntry)
    suspend fun addHoliday(holiday: Holiday): Long
    suspend fun deleteHoliday(holiday: Holiday)
    suspend fun addEvent(event: CampusEvent): Long
    suspend fun deleteEvent(event: CampusEvent)
}

interface PreferencesRepository {
    val preferences: Flow<UserPreferences>
    suspend fun setMinAttendancePercent(value: Double)
    suspend fun setRemindersEnabled(enabled: Boolean)
    suspend fun setReminderTime(hour: Int, minute: Int)
    suspend fun setDynamicColor(enabled: Boolean)
    suspend fun setStudentProfile(name: String, semester: String)
    suspend fun updateProfileWithUniqueUsername(
        displayName: String,
        username: String,
        semester: String,
        avatarUri: String?,
        avatarPresetIndex: Int
    ): UsernameUpdateResult
}

@Singleton
class RoomCampusRepository @Inject constructor(
    private val database: CampusWebDatabase,
    private val subjectDao: SubjectDao,
    private val timetableDao: TimetableDao,
    private val attendanceDao: AttendanceDao,
    private val markDao: MarkDao,
    private val holidayDao: HolidayDao,
    private val eventDao: EventDao
) : CampusRepository {

    override val subjects: Flow<List<Subject>> =
        subjectDao.observeAll().map { list -> list.map { it.toDomain() } }

    override val timetableSlots: Flow<List<TimetableSlot>> =
        timetableDao.observeAll().map { list -> list.map { it.toDomain() } }

    override val attendanceRecords: Flow<List<AttendanceRecord>> =
        attendanceDao.observeAll().map { list -> list.map { it.toDomain() } }

    override val marks: Flow<List<MarkEntry>> =
        markDao.observeAll().map { list -> list.map { it.toDomain() } }

    override val holidays: Flow<List<Holiday>> =
        holidayDao.observeAll().map { list -> list.map { it.toDomain() } }

    override val events: Flow<List<CampusEvent>> =
        eventDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun ensureSeeded() {
        SeedData.populateIfEmpty(database)
    }

    override suspend fun addSubject(subject: Subject): Long =
        subjectDao.insert(subject.toEntity())

    override suspend fun deleteSubject(subject: Subject) =
        subjectDao.delete(subject.toEntity())

    override suspend fun addTimetableSlot(slot: TimetableSlot): Long =
        timetableDao.insert(slot.toEntity())

    override suspend fun deleteTimetableSlot(slot: TimetableSlot) =
        timetableDao.delete(slot.toEntity())

    override suspend fun recordAttendance(
        subjectId: Long,
        date: LocalDate,
        status: AttendanceStatus,
        slotId: Long?,
        note: String
    ) {
        val epochDay = date.toEpochDay()
        val existingId = if (slotId != null) {
            attendanceDao.findBySlotAndDate(subjectId, epochDay, slotId)?.id ?: 0L
        } else {
            0L
        }
        attendanceDao.insert(
            AttendanceRecord(
                id = existingId,
                subjectId = subjectId,
                date = date,
                status = status,
                slotId = slotId,
                note = note
            ).toEntity()
        )
    }

    override suspend fun deleteAttendance(record: AttendanceRecord) =
        attendanceDao.delete(record.toEntity())

    override suspend fun addMark(mark: MarkEntry): Long =
        markDao.insert(mark.toEntity())

    override suspend fun deleteMark(mark: MarkEntry) =
        markDao.delete(mark.toEntity())

    override suspend fun addHoliday(holiday: Holiday): Long =
        holidayDao.insert(holiday.toEntity())

    override suspend fun deleteHoliday(holiday: Holiday) =
        holidayDao.delete(holiday.toEntity())

    override suspend fun addEvent(event: CampusEvent): Long =
        eventDao.insert(event.toEntity())

    override suspend fun deleteEvent(event: CampusEvent) =
        eventDao.delete(event.toEntity())
}

@Singleton
class DataStorePreferencesRepository @Inject constructor(
    private val dataStore: UserPreferencesDataStore,
    private val userProfileDao: UserProfileDao
) : PreferencesRepository {
    override val preferences: Flow<UserPreferences> = dataStore.preferences

    override suspend fun setMinAttendancePercent(value: Double) = dataStore.setMinAttendancePercent(value)
    override suspend fun setRemindersEnabled(enabled: Boolean) = dataStore.setRemindersEnabled(enabled)
    override suspend fun setReminderTime(hour: Int, minute: Int) = dataStore.setReminderTime(hour, minute)
    override suspend fun setDynamicColor(enabled: Boolean) = dataStore.setDynamicColor(enabled)

    override suspend fun setStudentProfile(name: String, semester: String) {
        dataStore.setStudentProfile(name, semester)
        val current = userProfileDao.getCurrentUser()
        if (current != null) {
            userProfileDao.upsert(
                current.copy(
                    displayName = name.trim().ifEmpty { "Student" },
                    semesterLabel = semester.trim().ifEmpty { "Semester 5" }
                )
            )
        }
    }

    override suspend fun updateProfileWithUniqueUsername(
        displayName: String,
        username: String,
        semester: String,
        avatarUri: String?,
        avatarPresetIndex: Int
    ): UsernameUpdateResult {
        val normalized = username.trim().removePrefix("@").lowercase()
        val usernameRegex = Regex("^[a-z0-9_]{3,20}$")
        if (!usernameRegex.matches(normalized)) {
            return UsernameUpdateResult.Error(
                "Use 3–20 lowercase letters, numbers, or underscores."
            )
        }

        val current = userProfileDao.getCurrentUser()
        val existingOwner = userProfileDao.findByUsername(normalized)
        if (existingOwner != null && existingOwner.id != (current?.id ?: "current_user")) {
            return UsernameUpdateResult.Error("@$normalized is already taken. Try another handle!")
        }

        val cleanName = displayName.trim().ifEmpty { "Student" }
        val cleanSemester = semester.trim().ifEmpty { "Semester 5" }

        userProfileDao.upsert(
            UserProfileEntity(
                id = current?.id ?: "current_user",
                username = normalized,
                displayName = cleanName,
                semesterLabel = cleanSemester,
                avatarUri = avatarUri,
                avatarPresetIndex = avatarPresetIndex,
                isCurrentUser = true
            )
        )
        dataStore.setStudentProfile(cleanName, cleanSemester)
        dataStore.setUsername(normalized)
        dataStore.setAvatar(avatarUri, avatarPresetIndex)

        return UsernameUpdateResult.Success(normalized)
    }
}
