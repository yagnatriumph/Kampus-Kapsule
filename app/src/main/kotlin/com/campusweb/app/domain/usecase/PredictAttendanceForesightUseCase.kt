package com.campusweb.app.domain.usecase

import com.campusweb.app.domain.model.AttendanceRecord
import com.campusweb.app.domain.model.AttendanceStatus
import com.campusweb.app.domain.model.ForesightResult
import com.campusweb.app.domain.model.Holiday
import com.campusweb.app.domain.model.PlannedDayStatus
import com.campusweb.app.domain.model.Subject
import com.campusweb.app.domain.model.TimetableSlot
import java.time.LocalDate
import javax.inject.Inject

/**
 * Projects future attendance for a subject strictly from the user's selected
 * calendar dates marked as [PlannedDayStatus.ATTEND] or [PlannedDayStatus.MISS].
 * Holidays are automatically excluded even if a date is selected.
 */
class PredictAttendanceForesightUseCase @Inject constructor(
    private val calculateSummary: CalculateAttendanceSummaryUseCase
) {
    operator fun invoke(
        subject: Subject,
        records: List<AttendanceRecord>,
        slots: List<TimetableSlot>,
        holidays: List<Holiday>,
        minRequiredPercent: Double,
        plannedDays: Map<LocalDate, PlannedDayStatus>
    ): ForesightResult {
        val currentAttended = records.count { it.status == AttendanceStatus.PRESENT }
        val currentConducted = records.count {
            it.status == AttendanceStatus.PRESENT || it.status == AttendanceStatus.ABSENT
        }
        val currentSummary = calculateSummary.fromCounts(
            attended = currentAttended,
            conducted = currentConducted,
            minRequiredPercent = minRequiredPercent,
            subject = subject
        )

        val holidayDates = holidays.map { it.date }.toSet()
        val slotsByDay = slots.filter { it.subjectId == subject.id }.groupBy { it.dayOfWeek }

        var plannedAttendClasses = 0
        var plannedMissClasses = 0
        var holidaysSkipped = 0

        for ((date, plan) in plannedDays) {
            val daySlots = slotsByDay[date.dayOfWeek].orEmpty()
            if (daySlots.isEmpty()) continue
            if (date in holidayDates) {
                holidaysSkipped += daySlots.size
                continue
            }
            when (plan) {
                PlannedDayStatus.ATTEND -> plannedAttendClasses += daySlots.size
                PlannedDayStatus.MISS -> plannedMissClasses += daySlots.size
            }
        }

        val projectedAttended = currentAttended + plannedAttendClasses
        val projectedConducted = currentConducted + plannedAttendClasses + plannedMissClasses

        val projectedSummary = calculateSummary.fromCounts(
            attended = projectedAttended,
            conducted = projectedConducted,
            minRequiredPercent = minRequiredPercent,
            subject = subject
        )

        return ForesightResult(
            subject = subject,
            currentAttended = currentAttended,
            currentConducted = currentConducted,
            currentPercent = currentSummary.percentage,
            plannedAttendClasses = plannedAttendClasses,
            plannedMissClasses = plannedMissClasses,
            holidaysSkipped = holidaysSkipped,
            projectedAttended = projectedAttended,
            projectedConducted = projectedConducted,
            projectedPercent = projectedSummary.percentage,
            projectedSafeMargin = projectedSummary.safeMargin,
            projectedClassesNeeded = projectedSummary.classesNeeded,
            projectedRisk = projectedSummary.riskLevel
        )
    }
}
