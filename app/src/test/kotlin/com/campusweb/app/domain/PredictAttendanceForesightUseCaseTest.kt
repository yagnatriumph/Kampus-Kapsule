package com.campusweb.app.domain

import com.campusweb.app.domain.model.AttendanceRecord
import com.campusweb.app.domain.model.AttendanceStatus
import com.campusweb.app.domain.model.Holiday
import com.campusweb.app.domain.model.PlannedDayStatus
import com.campusweb.app.domain.model.Subject
import com.campusweb.app.domain.model.TimetableSlot
import com.campusweb.app.domain.usecase.CalculateAttendanceSummaryUseCase
import com.campusweb.app.domain.usecase.PredictAttendanceForesightUseCase
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class PredictAttendanceForesightUseCaseTest {

    private val useCase = PredictAttendanceForesightUseCase(CalculateAttendanceSummaryUseCase())
    private val subject = Subject(
        id = 1,
        code = "CS301",
        name = "Algorithms",
        credits = 4,
        faculty = "Dr. A",
        room = "AB-1"
    )

    @Test
    fun `computes projection from selected attend and miss dates excluding holidays`() {
        val mon = LocalDate.of(2026, 12, 21)
        val wed = LocalDate.of(2026, 12, 23)
        val fri = LocalDate.of(2026, 12, 25)
        val slots = listOf(
            TimetableSlot(id = 1, subjectId = 1, dayOfWeek = DayOfWeek.MONDAY, startTime = LocalTime.of(9, 0), endTime = LocalTime.of(10, 0)),
            TimetableSlot(id = 2, subjectId = 1, dayOfWeek = DayOfWeek.WEDNESDAY, startTime = LocalTime.of(9, 0), endTime = LocalTime.of(10, 0)),
            TimetableSlot(id = 3, subjectId = 1, dayOfWeek = DayOfWeek.FRIDAY, startTime = LocalTime.of(9, 0), endTime = LocalTime.of(10, 0))
        )
        val holidays = listOf(Holiday(id = 1, date = fri, name = "Christmas"))
        val records = List(8) { idx ->
            AttendanceRecord(subjectId = 1, date = mon.minusDays(idx.toLong() + 1), status = AttendanceStatus.PRESENT)
        } + List(2) { idx ->
            AttendanceRecord(subjectId = 1, date = mon.minusDays(idx.toLong() + 10), status = AttendanceStatus.ABSENT)
        }

        val result = useCase(
            subject = subject,
            records = records,
            slots = slots,
            holidays = holidays,
            minRequiredPercent = 75.0,
            plannedDays = mapOf(
                mon to PlannedDayStatus.ATTEND,
                wed to PlannedDayStatus.MISS,
                fri to PlannedDayStatus.MISS // holiday: must be ignored
            )
        )

        assertEquals(1, result.plannedAttendClasses)
        assertEquals(1, result.plannedMissClasses)
        assertEquals(1, result.holidaysSkipped)
        assertEquals(9, result.projectedAttended)
        assertEquals(12, result.projectedConducted)
        assertEquals(75.0, result.projectedPercent, 0.001)
    }

    @Test
    fun `empty plannedDays leaves attendance unchanged`() {
        val today = LocalDate.of(2026, 12, 20)
        val records = List(15) {
            AttendanceRecord(subjectId = 1, date = today.minusDays(it.toLong() + 1), status = AttendanceStatus.PRESENT)
        } + List(5) {
            AttendanceRecord(subjectId = 1, date = today.minusDays(it.toLong() + 20), status = AttendanceStatus.ABSENT)
        }

        val result = useCase(
            subject = subject,
            records = records,
            slots = emptyList(),
            holidays = emptyList(),
            minRequiredPercent = 75.0,
            plannedDays = emptyMap()
        )

        assertEquals(15, result.projectedAttended)
        assertEquals(20, result.projectedConducted)
        assertEquals(75.0, result.projectedPercent, 0.001)
    }
}
