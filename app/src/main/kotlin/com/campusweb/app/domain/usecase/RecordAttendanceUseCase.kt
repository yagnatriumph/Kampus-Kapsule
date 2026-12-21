package com.campusweb.app.domain.usecase

import com.campusweb.app.data.repository.CampusRepository
import com.campusweb.app.data.repository.PreferencesRepository
import com.campusweb.app.domain.model.AttendanceStatus
import com.campusweb.app.domain.model.AttendanceSummary
import com.campusweb.app.domain.model.Subject
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject

enum class AttendanceChangeType {
    ATTENDED_INCREASED,
    ATTENDED_UNCHANGED,
    MISSED
}

data class AttendanceNotificationEvent(
    val subject: Subject,
    val changeType: AttendanceChangeType,
    val previousPercent: Double,
    val updatedSummary: AttendanceSummary
)

fun interface AttendanceNotifier {
    fun notify(event: AttendanceNotificationEvent)
}

/**
 * Records attendance for a subject/slot and emits an instant notification event
 * when a class is marked missed or attended (highlighting attendance increases).
 */
class RecordAttendanceUseCase @Inject constructor(
    private val campusRepository: CampusRepository,
    private val preferencesRepository: PreferencesRepository,
    private val calculateSummary: CalculateAttendanceSummaryUseCase,
    private val attendanceNotifier: AttendanceNotifier
) {
    suspend operator fun invoke(
        subject: Subject,
        date: LocalDate,
        status: AttendanceStatus,
        slotId: Long? = null,
        note: String = ""
    ) {
        val prefs = preferencesRepository.preferences.first()
        val beforeRecords = campusRepository.attendanceRecords.first()
            .filter { it.subjectId == subject.id }

        val existingStatus = if (slotId != null) {
            beforeRecords.firstOrNull { it.slotId == slotId && it.date == date }?.status
        } else {
            null
        }

        val beforeSummary = calculateSummary(
            records = beforeRecords,
            minRequiredPercent = prefs.minAttendancePercent,
            subject = subject
        )

        campusRepository.recordAttendance(
            subjectId = subject.id,
            date = date,
            status = status,
            slotId = slotId,
            note = note
        )

        // Skip notifications if disabled, if cancelled, or if re-tapping the same status.
        if (!prefs.remindersEnabled || status == AttendanceStatus.CANCELLED || existingStatus == status) {
            return
        }

        val afterRecords = campusRepository.attendanceRecords.first()
            .filter { it.subjectId == subject.id }
        val afterSummary = calculateSummary(
            records = afterRecords,
            minRequiredPercent = prefs.minAttendancePercent,
            subject = subject
        )

        val changeType = when (status) {
            AttendanceStatus.PRESENT -> {
                if (afterSummary.percentage > beforeSummary.percentage + 1e-6) {
                    AttendanceChangeType.ATTENDED_INCREASED
                } else {
                    AttendanceChangeType.ATTENDED_UNCHANGED
                }
            }
            AttendanceStatus.ABSENT -> AttendanceChangeType.MISSED
            AttendanceStatus.CANCELLED -> return
        }

        attendanceNotifier.notify(
            AttendanceNotificationEvent(
                subject = subject,
                changeType = changeType,
                previousPercent = beforeSummary.percentage,
                updatedSummary = afterSummary
            )
        )
    }
}
