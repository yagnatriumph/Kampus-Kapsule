package com.campusweb.app.domain

import com.campusweb.app.domain.model.AttendanceRecord
import com.campusweb.app.domain.model.AttendanceStatus
import com.campusweb.app.domain.model.RiskLevel
import com.campusweb.app.domain.usecase.CalculateAttendanceSummaryUseCase
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.LocalDate

class CalculateAttendanceSummaryUseCaseTest {

    private val useCase = CalculateAttendanceSummaryUseCase()

    @Test
    fun `zero conducted returns 100 percent and safe`() {
        val result = useCase(records = emptyList(), minRequiredPercent = 75.0)
        assertEquals(100.0, result.percentage, 0.001)
        assertEquals(0, result.safeMargin)
        assertEquals(0, result.classesNeeded)
        assertEquals(RiskLevel.SAFE, result.riskLevel)
    }

    @Test
    fun `cancelled classes are excluded from denominator`() {
        val today = LocalDate.of(2026, 12, 20)
        val records = listOf(
            AttendanceRecord(subjectId = 1, date = today, status = AttendanceStatus.PRESENT),
            AttendanceRecord(subjectId = 1, date = today.minusDays(1), status = AttendanceStatus.PRESENT),
            AttendanceRecord(subjectId = 1, date = today.minusDays(2), status = AttendanceStatus.PRESENT),
            AttendanceRecord(subjectId = 1, date = today.minusDays(3), status = AttendanceStatus.ABSENT),
            AttendanceRecord(subjectId = 1, date = today.minusDays(4), status = AttendanceStatus.CANCELLED)
        )
        val result = useCase(records, minRequiredPercent = 75.0)
        assertEquals(3, result.attended)
        assertEquals(4, result.conducted)
        assertEquals(1, result.cancelled)
        assertEquals(75.0, result.percentage, 0.001)
        assertEquals(0, result.safeMargin)
        assertEquals(0, result.classesNeeded)
        assertEquals(RiskLevel.WARNING, result.riskLevel)
    }

    @ParameterizedTest
    @CsvSource(
        "19, 22, 75.0, 3, 0, SAFE",
        "15, 20, 75.0, 0, 0, WARNING",
        "12, 18, 75.0, 0, 6, CRITICAL",
        "16, 20, 75.0, 1, 0, WARNING",
        "17, 20, 85.0, 0, 0, WARNING",
        "18, 20, 80.0, 2, 0, SAFE"
    )
    fun `computes margin, recovery, and risk accurately`(
        attended: Int,
        conducted: Int,
        target: Double,
        expectedMargin: Int,
        expectedNeeded: Int,
        expectedRisk: RiskLevel
    ) {
        val result = useCase.fromCounts(
            attended = attended,
            conducted = conducted,
            minRequiredPercent = target
        )
        assertEquals(expectedMargin, result.safeMargin)
        assertEquals(expectedNeeded, result.classesNeeded)
        assertEquals(expectedRisk, result.riskLevel)
    }
}
