package com.campusweb.app.domain

import com.campusweb.app.domain.model.AssessmentType
import com.campusweb.app.domain.model.MarkEntry
import com.campusweb.app.domain.model.Subject
import com.campusweb.app.domain.usecase.CalculateMarksAnalyticsUseCase
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

class CalculateMarksAnalyticsUseCaseTest {

    private val useCase = CalculateMarksAnalyticsUseCase()

    @Test
    fun `calculates total score, overall percent, SGPA, and sorted trend points`() {
        val subjects = listOf(
            Subject(id = 1, code = "CS301", name = "DSA", credits = 4, faculty = "A", room = "R1"),
            Subject(id = 2, code = "MA301", name = "Math", credits = 2, faculty = "B", room = "R2")
        )
        val marks = listOf(
            MarkEntry(1, 1, "Mid", AssessmentType.MID_SEM, obtained = 27.0, maxMarks = 30.0, weightage = 30.0, date = LocalDate.of(2026, 10, 10)),
            MarkEntry(2, 1, "Quiz", AssessmentType.QUIZ, obtained = 9.0, maxMarks = 10.0, weightage = 10.0, date = LocalDate.of(2026, 9, 20)),
            MarkEntry(3, 2, "Mid", AssessmentType.MID_SEM, obtained = 21.0, maxMarks = 30.0, weightage = 30.0, date = LocalDate.of(2026, 10, 15))
        )

        val analytics = useCase(subjects, marks)
        // Total obtained = 27 + 9 + 21 = 57; Total max = 30 + 10 + 30 = 70
        assertEquals(6, analytics.totalCredits)
        assertEquals(3, analytics.publishedCount)
        assertEquals(57.0, analytics.totalObtained, 0.001)
        assertEquals(70.0, analytics.totalMaxMarks, 0.001)
        assertEquals((57.0 / 70.0) * 100.0, analytics.overallPercent, 0.001)
        // CS301 = 36/40 = 90% (O = 10.0, 4 cr), MA301 = 21/30 = 70% (A = 8.0, 2 cr)
        assertEquals((40.0 + 16.0) / 6.0, analytics.estimatedGpa, 0.001)
        assertEquals("Quiz", analytics.trendPoints.first().label)
    }

    @Test
    fun `goal calculator computes exam marks needed from credits, internals, marks, and goal`() {
        val achievable = useCase.calculateGoal(
            credits = 4,
            internalsObtained = 34.5,
            internalsMax = 40.0,
            examMarks = 60.0,
            goalTotal = 85.0
        )
        assertTrue(achievable.achievable)
        assertEquals(50.5, achievable.requiredMarks, 0.01)
        assertEquals("A+", achievable.targetGrade)
        assertEquals(36.0, achievable.creditPoints, 0.01)

        val impossible = useCase.calculateGoal(
            credits = 3,
            internalsObtained = 15.0,
            internalsMax = 40.0,
            examMarks = 60.0,
            goalTotal = 90.0
        )
        assertFalse(impossible.achievable)
        assertEquals(75.0, impossible.requiredMarks, 0.01)

        val alreadyMet = useCase.calculateGoal(
            credits = 3,
            internalsObtained = 45.0,
            internalsMax = 50.0,
            examMarks = 50.0,
            goalTotal = 40.0
        )
        assertTrue(alreadyMet.achievable)
        assertEquals(0.0, alreadyMet.requiredMarks, 0.01)
    }
}
