package com.campusweb.app.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

enum class AttendanceStatus {
    PRESENT,
    ABSENT,
    CANCELLED
}

enum class RiskLevel {
    SAFE,
    WARNING,
    CRITICAL
}

enum class AssessmentType(val label: String) {
    QUIZ("Quiz"),
    MID_SEM("Mid-Sem"),
    ASSIGNMENT("Assignment"),
    LAB("Lab"),
    FINAL("Final")
}

data class Subject(
    val id: Long = 0,
    val code: String,
    val name: String,
    val credits: Int,
    val faculty: String,
    val room: String,
    val colorHex: Long = 0xFF3F51B5
)

data class TimetableSlot(
    val id: Long = 0,
    val subjectId: Long,
    val dayOfWeek: DayOfWeek,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val roomOverride: String? = null
)

data class TimetableEntry(
    val slot: TimetableSlot,
    val subject: Subject,
    val recordedStatusToday: AttendanceStatus? = null
)

data class AttendanceRecord(
    val id: Long = 0,
    val subjectId: Long,
    val date: LocalDate,
    val status: AttendanceStatus,
    val slotId: Long? = null,
    val note: String = ""
)

data class MarkEntry(
    val id: Long = 0,
    val subjectId: Long,
    val title: String,
    val type: AssessmentType,
    val obtained: Double,
    val maxMarks: Double,
    val weightage: Double,
    val date: LocalDate
)

data class Holiday(
    val id: Long = 0,
    val date: LocalDate,
    val name: String,
    val isExamDay: Boolean = false
)

data class CampusEvent(
    val id: Long = 0,
    val date: LocalDate,
    val title: String,
    val description: String,
    val location: String
)

data class UserPreferences(
    val studentName: String = "Student",
    val username: String = "kampus_champ",
    val semesterLabel: String = "Semester 5",
    val avatarUri: String? = null,
    val avatarPresetIndex: Int = 0,
    val minAttendancePercent: Double = 75.0,
    val remindersEnabled: Boolean = true,
    val reminderHour: Int = 8,
    val reminderMinute: Int = 0,
    val dynamicColor: Boolean = false
)

sealed interface UsernameUpdateResult {
    data class Success(val normalizedUsername: String) : UsernameUpdateResult
    data class Error(val reason: String) : UsernameUpdateResult
}

data class AttendanceSummary(
    val subject: Subject? = null,
    val attended: Int,
    val conducted: Int,
    val cancelled: Int,
    val percentage: Double,
    val minRequiredPercent: Double,
    /** Positive: how many consecutive classes can be skipped safely. */
    val safeMargin: Int,
    /** Positive: how many consecutive classes must be attended to reach minimum. */
    val classesNeeded: Int,
    val riskLevel: RiskLevel
)

enum class PlannedDayStatus {
    ATTEND,
    MISS
}

data class ForesightResult(
    val subject: Subject,
    val currentAttended: Int,
    val currentConducted: Int,
    val currentPercent: Double,
    val plannedAttendClasses: Int,
    val plannedMissClasses: Int,
    val holidaysSkipped: Int,
    val projectedAttended: Int,
    val projectedConducted: Int,
    val projectedPercent: Double,
    val projectedSafeMargin: Int,
    val projectedClassesNeeded: Int,
    val projectedRisk: RiskLevel
)

data class MarksTrendPoint(
    val label: String,
    val percent: Double,
    val date: LocalDate
)

data class SubjectMarksSummary(
    val subject: Subject,
    val totalObtained: Double,
    val totalMaxMarks: Double,
    val percentage: Double,
    val gradeLetter: String,
    val gradePoint: Double,
    val assessments: List<MarkEntry>
)

data class MarksAnalytics(
    val overallPercent: Double,
    val totalObtained: Double,
    val totalMaxMarks: Double,
    val estimatedGpa: Double,
    val totalCredits: Int,
    val publishedCount: Int,
    val subjectSummaries: List<SubjectMarksSummary>,
    val trendPoints: List<MarksTrendPoint>
)

data class TargetScoreResult(
    val achievable: Boolean,
    val requiredMarks: Double,
    val maxMarks: Double,
    val targetGrade: String,
    val creditPoints: Double,
    val message: String
)
