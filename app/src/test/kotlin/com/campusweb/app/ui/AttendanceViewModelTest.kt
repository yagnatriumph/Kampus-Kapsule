package com.campusweb.app.ui

import app.cash.turbine.test
import com.campusweb.app.data.remote.AttendanceDetailsResponseDto
import com.campusweb.app.data.remote.PortalSectionResponseDto
import com.campusweb.app.data.repository.CampusRepository
import com.campusweb.app.data.repository.PortalSyncer
import com.campusweb.app.data.repository.PreferencesRepository
import com.campusweb.app.data.repository.SyncResult
import com.campusweb.app.data.security.SessionState
import com.campusweb.app.domain.model.AttendanceRecord
import com.campusweb.app.domain.model.AttendanceStatus
import com.campusweb.app.domain.model.CampusEvent
import com.campusweb.app.domain.model.Holiday
import com.campusweb.app.domain.model.MarkEntry
import com.campusweb.app.domain.model.PlannedDayStatus
import com.campusweb.app.domain.model.Subject
import com.campusweb.app.domain.model.TimetableSlot
import com.campusweb.app.domain.model.UserPreferences
import com.campusweb.app.domain.model.UsernameUpdateResult
import com.campusweb.app.domain.usecase.CalculateAttendanceSummaryUseCase
import com.campusweb.app.domain.usecase.PredictAttendanceForesightUseCase
import com.campusweb.app.ui.attendance.AttendanceViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setup() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `calendar selection only applies on Apply and resets on Clear`() = runTest {
        val repo = FakeCampusRepository()
        val prefsRepo = FakePreferencesRepository()
        val calc = CalculateAttendanceSummaryUseCase()
        val vm = AttendanceViewModel(
            campusRepository = repo,
            preferencesRepository = prefsRepo,
            portalSyncRepository = FakePortalSyncer(),
            calculateSummary = calc,
            predictForesight = PredictAttendanceForesightUseCase(calc)
        )
        val monday = LocalDate.of(2026, 12, 21)

        vm.uiState.test {
            // initial empty state + loaded state
            awaitItem()
            val loaded = awaitItem()
            assertFalse(loaded.calendarState.isApplied)
            assertNull(loaded.projectedOverall)

            // Tap Monday once -> ATTEND (draft only, NOT applied!)
            vm.toggleDate(monday)
            val draftedAttend = awaitItem()
            assertEquals(PlannedDayStatus.ATTEND, draftedAttend.calendarState.draftDays[monday])
            assertFalse(draftedAttend.calendarState.isApplied)
            assertNull(draftedAttend.projectedOverall)

            // Tap Monday again -> MISS (draft only)
            vm.toggleDate(monday)
            val draftedMiss = awaitItem()
            assertEquals(PlannedDayStatus.MISS, draftedMiss.calendarState.draftDays[monday])
            assertFalse(draftedMiss.calendarState.isApplied)

            // Apply -> projects 3/4 (75.0%)
            vm.applyForesight()
            val applied = awaitItem()
            assertTrue(applied.calendarState.isApplied)
            assertEquals(3, applied.projectedOverall?.attended)
            assertEquals(4, applied.projectedOverall?.conducted)
            assertEquals(75.0, applied.projectedOverall!!.percentage, 0.001)

            // Clear -> returns back to normal
            vm.clearForesight()
            val cleared = awaitItem()
            assertFalse(cleared.calendarState.isApplied)
            assertTrue(cleared.calendarState.draftDays.isEmpty())
            assertNull(cleared.projectedOverall)

            cancelAndIgnoreRemainingEvents()
        }
    }

    private class FakeCampusRepository : CampusRepository {
        override val subjects = MutableStateFlow(
            listOf(Subject(id = 1L, code = "CS301", name = "DSA", credits = 4, faculty = "A", room = "R1"))
        )
        override val timetableSlots = MutableStateFlow(
            listOf(TimetableSlot(id = 1L, subjectId = 1L, dayOfWeek = DayOfWeek.MONDAY, startTime = LocalTime.of(9, 0), endTime = LocalTime.of(10, 0)))
        )
        override val attendanceRecords = MutableStateFlow(
            listOf(
                AttendanceRecord(1, 1L, LocalDate.of(2026, 12, 14), AttendanceStatus.PRESENT),
                AttendanceRecord(2, 1L, LocalDate.of(2026, 12, 15), AttendanceStatus.PRESENT),
                AttendanceRecord(3, 1L, LocalDate.of(2026, 12, 16), AttendanceStatus.PRESENT)
            )
        )
        override val marks = MutableStateFlow<List<MarkEntry>>(emptyList())
        override val holidays = MutableStateFlow<List<Holiday>>(emptyList())
        override val events = MutableStateFlow<List<CampusEvent>>(emptyList())

        override suspend fun ensureSeeded() = Unit
        override suspend fun addSubject(subject: Subject): Long = 1L
        override suspend fun deleteSubject(subject: Subject) = Unit
        override suspend fun addTimetableSlot(slot: TimetableSlot): Long = 1L
        override suspend fun deleteTimetableSlot(slot: TimetableSlot) = Unit
        override suspend fun recordAttendance(subjectId: Long, date: LocalDate, status: AttendanceStatus, slotId: Long?, note: String) = Unit
        override suspend fun deleteAttendance(record: AttendanceRecord) = Unit
        override suspend fun addMark(mark: MarkEntry): Long = 1L
        override suspend fun deleteMark(mark: MarkEntry) = Unit
        override suspend fun addHoliday(holiday: Holiday): Long = 1L
        override suspend fun deleteHoliday(holiday: Holiday) = Unit
        override suspend fun addEvent(event: CampusEvent): Long = 1L
        override suspend fun deleteEvent(event: CampusEvent) = Unit
    }

    private class FakePreferencesRepository : PreferencesRepository {
        private val flow = MutableStateFlow(UserPreferences(minAttendancePercent = 75.0))
        override val preferences: Flow<UserPreferences> = flow
        override suspend fun setMinAttendancePercent(value: Double) { flow.update { it.copy(minAttendancePercent = value) } }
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

    private class FakePortalSyncer : PortalSyncer {
        override val sessionState = MutableStateFlow(SessionState(isLoggedIn = true, username = "student"))
        override suspend fun login(
            username: String,
            password: String,
            campus: String,
            backendUrl: String,
            portalUrl: String
        ): SyncResult = SyncResult.Success("ok", "2026-12-21T00:00:00Z", "fake")

        override suspend fun refresh(): SyncResult =
            SyncResult.Success("refreshed", "2026-12-21T00:00:00Z", "fake")

        override suspend fun fetchSubjectAttendanceDetails(
            subjectCode: String,
            semester: String,
            attendanceType: String
        ): AttendanceDetailsResponseDto = AttendanceDetailsResponseDto(
            subjectCode = subjectCode,
            semester = semester,
            attendanceType = attendanceType,
            available = false,
            message = "unavailable"
        )

        override suspend fun fetchPortalSection(section: String): PortalSectionResponseDto =
            PortalSectionResponseDto(section = section, title = section, available = false)

        override suspend fun searchOpac(
            kind: String,
            library: String,
            materialType: String,
            searchField: String,
            matchMode: String,
            query: String
        ): PortalSectionResponseDto =
            PortalSectionResponseDto(section = "opac_$kind", title = kind, available = false)

        override suspend fun logout() {
            sessionState.value = SessionState(isLoggedIn = false)
        }
    }
}
