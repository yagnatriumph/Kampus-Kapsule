package com.campusweb.app.domain

import com.campusweb.app.data.repository.CampusRepository
import com.campusweb.app.data.repository.PreferencesRepository
import com.campusweb.app.domain.model.AttendanceRecord
import com.campusweb.app.domain.model.AttendanceStatus
import com.campusweb.app.domain.model.CampusEvent
import com.campusweb.app.domain.model.Holiday
import com.campusweb.app.domain.model.MarkEntry
import com.campusweb.app.domain.model.Subject
import com.campusweb.app.domain.model.TimetableSlot
import com.campusweb.app.domain.model.UserPreferences
import com.campusweb.app.domain.model.UsernameUpdateResult
import com.campusweb.app.domain.usecase.AttendanceChangeType
import com.campusweb.app.domain.usecase.AttendanceNotificationEvent
import com.campusweb.app.domain.usecase.CalculateAttendanceSummaryUseCase
import com.campusweb.app.domain.usecase.RecordAttendanceUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

class RecordAttendanceUseCaseTest {

    private val subject = Subject(
        id = 1L,
        code = "CS301",
        name = "Algorithms",
        credits = 4,
        faculty = "Dr. A",
        room = "AB-1"
    )
    private val today = LocalDate.of(2026, 12, 20)

    @Test
    fun `marking present notifies attended increased when percentage rises`() = runTest {
        val repo = FakeRepo(
            initialRecords = listOf(
                AttendanceRecord(1, 1L, today.minusDays(2), AttendanceStatus.PRESENT),
                AttendanceRecord(2, 1L, today.minusDays(1), AttendanceStatus.ABSENT)
            )
        )
        val events = mutableListOf<AttendanceNotificationEvent>()
        val useCase = RecordAttendanceUseCase(
            campusRepository = repo,
            preferencesRepository = FakePrefs(enabled = true),
            calculateSummary = CalculateAttendanceSummaryUseCase(),
            attendanceNotifier = { events += it }
        )

        useCase(subject, today, AttendanceStatus.PRESENT, slotId = 10L)

        assertEquals(1, events.size)
        assertEquals(AttendanceChangeType.ATTENDED_INCREASED, events.first().changeType)
        assertEquals(50.0, events.first().previousPercent, 0.001)
        assertEquals(66.666, events.first().updatedSummary.percentage, 0.01)
    }

    @Test
    fun `marking absent notifies missed and re-tapping same status does not duplicate`() = runTest {
        val repo = FakeRepo(
            initialRecords = listOf(
                AttendanceRecord(1, 1L, today.minusDays(1), AttendanceStatus.PRESENT)
            )
        )
        val events = mutableListOf<AttendanceNotificationEvent>()
        val useCase = RecordAttendanceUseCase(
            campusRepository = repo,
            preferencesRepository = FakePrefs(enabled = true),
            calculateSummary = CalculateAttendanceSummaryUseCase(),
            attendanceNotifier = { events += it }
        )

        useCase(subject, today, AttendanceStatus.ABSENT, slotId = 10L)
        useCase(subject, today, AttendanceStatus.ABSENT, slotId = 10L) // duplicate tap

        assertEquals(1, events.size)
        assertEquals(AttendanceChangeType.MISSED, events.first().changeType)
        assertEquals(50.0, events.first().updatedSummary.percentage, 0.001)
    }

    @Test
    fun `cancelled class and disabled reminders emit no notification`() = runTest {
        val repo = FakeRepo(emptyList())
        val events = mutableListOf<AttendanceNotificationEvent>()

        val enabledUseCase = RecordAttendanceUseCase(
            campusRepository = repo,
            preferencesRepository = FakePrefs(enabled = true),
            calculateSummary = CalculateAttendanceSummaryUseCase(),
            attendanceNotifier = { events += it }
        )
        enabledUseCase(subject, today, AttendanceStatus.CANCELLED, slotId = 10L)
        assertTrue(events.isEmpty())

        val disabledUseCase = RecordAttendanceUseCase(
            campusRepository = repo,
            preferencesRepository = FakePrefs(enabled = false),
            calculateSummary = CalculateAttendanceSummaryUseCase(),
            attendanceNotifier = { events += it }
        )
        disabledUseCase(subject, today, AttendanceStatus.PRESENT, slotId = 11L)
        assertTrue(events.isEmpty())
    }

    private class FakeRepo(initialRecords: List<AttendanceRecord>) : CampusRepository {
        override val subjects = MutableStateFlow(emptyList<Subject>())
        override val timetableSlots = MutableStateFlow(emptyList<TimetableSlot>())
        override val attendanceRecords = MutableStateFlow(initialRecords)
        override val marks = MutableStateFlow(emptyList<MarkEntry>())
        override val holidays = MutableStateFlow(emptyList<Holiday>())
        override val events = MutableStateFlow(emptyList<CampusEvent>())

        override suspend fun ensureSeeded() = Unit
        override suspend fun addSubject(subject: Subject): Long = 1L
        override suspend fun deleteSubject(subject: Subject) = Unit
        override suspend fun addTimetableSlot(slot: TimetableSlot): Long = 1L
        override suspend fun deleteTimetableSlot(slot: TimetableSlot) = Unit
        override suspend fun recordAttendance(subjectId: Long, date: LocalDate, status: AttendanceStatus, slotId: Long?, note: String) {
            attendanceRecords.update { list ->
                val existing = if (slotId != null) list.firstOrNull { it.subjectId == subjectId && it.date == date && it.slotId == slotId } else null
                if (existing != null) {
                    list.map { if (it.id == existing.id) it.copy(status = status) else it }
                } else {
                    list + AttendanceRecord(id = list.size + 1L, subjectId = subjectId, date = date, status = status, slotId = slotId, note = note)
                }
            }
        }
        override suspend fun deleteAttendance(record: AttendanceRecord) = Unit
        override suspend fun addMark(mark: MarkEntry): Long = 1L
        override suspend fun deleteMark(mark: MarkEntry) = Unit
        override suspend fun addHoliday(holiday: Holiday): Long = 1L
        override suspend fun deleteHoliday(holiday: Holiday) = Unit
        override suspend fun addEvent(event: CampusEvent): Long = 1L
        override suspend fun deleteEvent(event: CampusEvent) = Unit
    }

    private class FakePrefs(enabled: Boolean) : PreferencesRepository {
        override val preferences: Flow<UserPreferences> = MutableStateFlow(
            UserPreferences(minAttendancePercent = 75.0, remindersEnabled = enabled)
        )
        override suspend fun setMinAttendancePercent(value: Double) = Unit
        override suspend fun setRemindersEnabled(enabled: Boolean) = Unit
        override suspend fun setReminderTime(hour: Int, minute: Int) = Unit
        override suspend fun setDynamicColor(enabled: Boolean) = Unit
        override suspend fun setStudentProfile(name: String, semester: String) = Unit
        override suspend fun updateProfileWithUniqueUsername(
            displayName: String,
            username: String,
            semester: String,
            avatarUri: String?,
            avatarPresetIndex: Int
        ): UsernameUpdateResult = UsernameUpdateResult.Success(username.trim().lowercase())
    }
}
