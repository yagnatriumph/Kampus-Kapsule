package com.campusweb.app.domain.usecase

import com.campusweb.app.domain.model.AttendanceRecord
import com.campusweb.app.domain.model.AttendanceStatus
import com.campusweb.app.domain.model.AttendanceSummary
import com.campusweb.app.domain.model.RiskLevel
import com.campusweb.app.domain.model.Subject
import javax.inject.Inject
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Computes exact attendance percentage, safe bunk margin, and classes required to recover.
 *
 * Let A = attended, T = conducted (PRESENT + ABSENT, excluding CANCELLED), p = target fraction:
 * - If A/T >= p: safeMargin = floor(A / p - T)
 * - If A/T < p:  classesNeeded = ceil((p * T - A) / (1 - p))
 */
class CalculateAttendanceSummaryUseCase @Inject constructor() {

    operator fun invoke(
        records: List<AttendanceRecord>,
        minRequiredPercent: Double,
        subject: Subject? = null
    ): AttendanceSummary {
        val attended = records.count { it.status == AttendanceStatus.PRESENT }
        val absent = records.count { it.status == AttendanceStatus.ABSENT }
        val cancelled = records.count { it.status == AttendanceStatus.CANCELLED }
        val conducted = attended + absent
        return fromCounts(
            attended = attended,
            conducted = conducted,
            cancelled = cancelled,
            minRequiredPercent = minRequiredPercent,
            subject = subject
        )
    }

    fun fromCounts(
        attended: Int,
        conducted: Int,
        cancelled: Int = 0,
        minRequiredPercent: Double = 75.0,
        subject: Subject? = null
    ): AttendanceSummary {
        val safeTarget = minRequiredPercent.coerceIn(1.0, 99.9)
        val p = safeTarget / 100.0
        val pct = if (conducted == 0) 100.0 else (attended.toDouble() / conducted.toDouble()) * 100.0
        val epsilon = 1e-9

        val safeMargin: Int
        val classesNeeded: Int

        if (conducted == 0) {
            safeMargin = 0
            classesNeeded = 0
        } else if (pct + epsilon >= safeTarget) {
            safeMargin = floor((attended.toDouble() / p) - conducted.toDouble() + epsilon).toInt().coerceAtLeast(0)
            classesNeeded = 0
        } else {
            safeMargin = 0
            classesNeeded = ceil(((p * conducted.toDouble()) - attended.toDouble()) / (1.0 - p) - epsilon)
                .toInt()
                .coerceAtLeast(1)
        }

        val risk = when {
            conducted == 0 -> RiskLevel.SAFE
            pct + epsilon < safeTarget -> RiskLevel.CRITICAL
            safeMargin <= 1 || pct < safeTarget + 5.0 -> RiskLevel.WARNING
            else -> RiskLevel.SAFE
        }

        return AttendanceSummary(
            subject = subject,
            attended = attended,
            conducted = conducted,
            cancelled = cancelled,
            percentage = pct,
            minRequiredPercent = safeTarget,
            safeMargin = safeMargin,
            classesNeeded = classesNeeded,
            riskLevel = risk
        )
    }
}
