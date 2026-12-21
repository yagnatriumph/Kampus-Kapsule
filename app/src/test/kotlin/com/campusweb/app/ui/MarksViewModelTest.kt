package com.campusweb.app.ui

import app.cash.turbine.test
import com.campusweb.app.data.remote.AttendanceDetailsResponseDto
import com.campusweb.app.data.remote.PortalSectionResponseDto
import com.campusweb.app.data.repository.CampusRepository
import com.campusweb.app.data.repository.PortalSyncer
import com.campusweb.app.data.repository.SyncResult
import com.campusweb.app.data.security.SessionState
import com.campusweb.app.domain.model.AssessmentType
import com.campusweb.app.domain.model.AttendanceRecord
import com.campusweb.app.domain.model.AttendanceStatus
import com.campusweb.app.domain.model.CampusEvent
import com.campusweb.app.domain.model.Holiday
import com.campusweb.app.domain.model.MarkEntry
import com.campusweb.app.domain.model.Subject
import com.campusweb.app.domain.model.TimetableSlot
import com.campusweb.app.domain.usecase.CalculateMarksAnalyticsUseCase
import com.campusweb.app.ui.marks.MarksViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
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
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class MarksViewModelTest {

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
    fun `simulated marks only apply on Apply and revert on Clear`() = runTest {
        val repo = FakeCampusRepository()
        val syncer = FakePortalSyncer()
        val vm = MarksViewModel(
            campusRepository = repo,
            portalSyncRepository = syncer,
            calculateMarksAnalytics = CalculateMarksAnalyticsUseCase()
        )

        vm.uiState.test {
            awaitItem() // initial
            val loaded = awaitItem()
            assertEquals(70.0, loaded.analytics.overallPercent, 0.001)
            assertNull(loaded.simulatedAnalytics)
            assertFalse(loaded.simulator.isOpen)

            // Open simulator icon
            vm.toggleSimulator()
            assertTrue(awaitItem().simulator.isOpen)

            // Edit draft score -> should NOT alter displayed/applied analytics yet
            vm.updateDraftScore(markId = 1L, maxMarks = 100.0, newScore = 90.0)
            val drafted = awaitItem()
            assertEquals(90.0, drafted.simulator.draftScores[1L])
            assertFalse(drafted.simulator.isApplied)
            assertNull(drafted.simulatedAnalytics)

            // Apply -> projects 90% and updates live view
            vm.applySimulation()
            val applied = awaitItem()
            assertTrue(applied.simulator.isApplied)
            assertEquals(90.0, applied.simulatedAnalytics?.overallPercent ?: 0.0, 0.001)
            assertEquals(70.0, applied.analytics.overallPercent, 0.001) // live portal data unchanged

            // Clear -> restores back to normal
            vm.clearSimulation()
            val cleared = awaitItem()
            assertFalse(cleared.simulator.isApplied)
            assertTrue(cleared.simulator.draftScores.isEmpty())
            assertNull(cleared.simulatedAnalytics)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `syncFromPortal triggers refresh and exposes status message`() = runTest {
        val vm = MarksViewModel(
            campusRepository = FakeCampusRepository(),
            portalSyncRepository = FakePortalSyncer(),
            calculateMarksAnalytics = CalculateMarksAnalyticsUseCase()
        )

        vm.uiState.test {
            awaitItem()
            awaitItem()
            vm.syncFromPortal()
            advanceUntilIdle()
            val synced = expectMostRecentItem()
            assertEquals("Synced 5 attendance & 8 marks.", synced.portalStatusMessage)
            assertFalse(synced.isSyncing)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private class FakeCampusRepository : CampusRepository {
        override val subjects = MutableStateFlow(
            listOf(Subject(id = 1L, code = "CS301", name = "DSA", credits = 4, faculty = "A", room = "R1"))
        )
        override val timetableSlots = MutableStateFlow(emptyList<TimetableSlot>())
        override val attendanceRecords = MutableStateFlow(emptyList<AttendanceRecord>())
        override val marks = MutableStateFlow(
            listOf(
                MarkEntry(
                    id = 1L,
                    subjectId = 1L,
                    title = "Mid-Sem",
                    type = AssessmentType.MID_SEM,
                    obtained = 70.0,
                    maxMarks = 100.0,
                    weightage = 100.0,
                    date = LocalDate.of(2026, 12, 10)
                )
            )
        )
        override val holidays = MutableStateFlow(emptyList<Holiday>())
        override val events = MutableStateFlow(emptyList<CampusEvent>())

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
            SyncResult.Success("Synced 5 attendance & 8 marks.", "2026-12-21T00:00:00Z", "fake")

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
