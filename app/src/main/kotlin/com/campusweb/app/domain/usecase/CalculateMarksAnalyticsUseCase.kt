package com.campusweb.app.domain.usecase

import com.campusweb.app.domain.model.MarkEntry
import com.campusweb.app.domain.model.MarksAnalytics
import com.campusweb.app.domain.model.MarksTrendPoint
import com.campusweb.app.domain.model.Subject
import com.campusweb.app.domain.model.SubjectMarksSummary
import com.campusweb.app.domain.model.TargetScoreResult
import javax.inject.Inject
import kotlin.math.ceil

class CalculateMarksAnalyticsUseCase @Inject constructor() {

    operator fun invoke(
        subjects: List<Subject>,
        marks: List<MarkEntry>
    ): MarksAnalytics {
        val marksBySubject = marks.groupBy { it.subjectId }
        val subjectSummaries = subjects.mapNotNull { subject ->
            val entries = marksBySubject[subject.id].orEmpty().sortedBy { it.date }
            if (entries.isEmpty()) return@mapNotNull null

            val totalMax = entries.sumOf { it.maxMarks }
            val totalObtained = entries.sumOf { it.obtained }
            val pct = if (totalMax <= 0.0) 0.0 else (totalObtained / totalMax) * 100.0
            val (letter, point) = toGrade(pct)

            SubjectMarksSummary(
                subject = subject,
                totalObtained = totalObtained,
                totalMaxMarks = totalMax,
                percentage = pct,
                gradeLetter = letter,
                gradePoint = point,
                assessments = entries
            )
        }

        val totalCredits = subjectSummaries.sumOf { it.subject.credits }
        val estimatedGpa = if (totalCredits == 0) {
            0.0
        } else {
            subjectSummaries.sumOf { it.gradePoint * it.subject.credits } / totalCredits.toDouble()
        }

        val totalObtained = subjectSummaries.sumOf { it.totalObtained }
        val totalMax = subjectSummaries.sumOf { it.totalMaxMarks }
        val overallPercent = if (totalMax <= 0.0) 0.0 else (totalObtained / totalMax) * 100.0

        val trendPoints = marks
            .filter { it.maxMarks > 0.0 }
            .sortedBy { it.date }
            .map { entry ->
                MarksTrendPoint(
                    label = entry.title.take(10),
                    percent = (entry.obtained / entry.maxMarks) * 100.0,
                    date = entry.date
                )
            }

        return MarksAnalytics(
            overallPercent = overallPercent,
            totalObtained = totalObtained,
            totalMaxMarks = totalMax,
            estimatedGpa = estimatedGpa,
            totalCredits = totalCredits,
            publishedCount = marks.size,
            subjectSummaries = subjectSummaries,
            trendPoints = trendPoints
        )
    }

    /**
     * Computes how many marks are required in the remaining/final exam given:
     * - [credits]: subject credits (for grade point contribution)
     * - [internalsObtained]: internal marks already scored (e.g., CA sum)
     * - [internalsMax]: maximum possible internal marks (auto-summed from recorded entries)
     * - [examMarks]: maximum marks available for the upcoming/final exam (e.g., 60)
     * - [goalTotal]: target total score out of ([internalsMax] + [examMarks]) (e.g., 85)
     */
    fun calculateGoal(
        credits: Int,
        internalsObtained: Double,
        internalsMax: Double,
        examMarks: Double,
        goalTotal: Double
    ): TargetScoreResult {
        if (credits <= 0 || examMarks <= 0.0 || goalTotal <= 0.0) {
            return TargetScoreResult(
                achievable = false,
                requiredMarks = 0.0,
                maxMarks = examMarks,
                targetGrade = "-",
                creditPoints = 0.0,
                message = "Enter positive values for credits, marks, and goal."
            )
        }

        val totalPossible = internalsMax.coerceAtLeast(0.0) + examMarks
        val goalPct = if (totalPossible > 0.0) (goalTotal / totalPossible) * 100.0 else 0.0
        val (letter, gradePoint) = toGrade(goalPct)
        val creditPoints = gradePoint * credits

        val rawNeeded = goalTotal - internalsObtained
        val rounded = ceil(rawNeeded * 10.0) / 10.0

        return when {
            rawNeeded <= 0.0 -> TargetScoreResult(
                achievable = true,
                requiredMarks = 0.0,
                maxMarks = examMarks,
                targetGrade = letter,
                creditPoints = creditPoints,
                message = "Goal of ${formatNum(goalTotal)}/${formatNum(totalPossible)} already secured with ${formatNum(internalsObtained)} internals! ($letter · ${formatNum(creditPoints)} credit pts)"
            )
            rounded > examMarks -> TargetScoreResult(
                achievable = false,
                requiredMarks = rounded,
                maxMarks = examMarks,
                targetGrade = letter,
                creditPoints = creditPoints,
                message = "Needs ${formatNum(rounded)}/${formatNum(examMarks)} to hit ${formatNum(goalTotal)}/${formatNum(totalPossible)} — exceeds exam max."
            )
            else -> TargetScoreResult(
                achievable = true,
                requiredMarks = rounded,
                maxMarks = examMarks,
                targetGrade = letter,
                creditPoints = creditPoints,
                message = "Score ${formatNum(rounded)}/${formatNum(examMarks)} in exam to reach ${formatNum(goalTotal)}/${formatNum(totalPossible)} (${String.format(java.util.Locale.US, "%.1f%%", goalPct)} · $letter · ${formatNum(creditPoints)} credit pts)."
            )
        }
    }

    private fun formatNum(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString()
        else String.format(java.util.Locale.US, "%.1f", value)

    fun toGrade(percentage: Double): Pair<String, Double> = when {
        percentage >= 90.0 -> "O" to 10.0
        percentage >= 80.0 -> "A+" to 9.0
        percentage >= 70.0 -> "A" to 8.0
        percentage >= 60.0 -> "B+" to 7.0
        percentage >= 50.0 -> "B" to 6.0
        percentage >= 40.0 -> "C" to 5.0
        else -> "F" to 0.0
    }
}
