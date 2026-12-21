package com.campusweb.app.ui.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusweb.app.data.remote.AttendanceDetailsResponseDto
import com.campusweb.app.data.repository.CampusRepository
import com.campusweb.app.data.repository.PortalSyncer
import com.campusweb.app.data.repository.PreferencesRepository
import com.campusweb.app.data.repository.SyncResult
import com.campusweb.app.domain.model.AttendanceSummary
import com.campusweb.app.domain.model.ForesightResult
import com.campusweb.app.domain.model.Holiday
import com.campusweb.app.domain.model.PlannedDayStatus
import com.campusweb.app.domain.model.RiskLevel
import com.campusweb.app.domain.usecase.CalculateAttendanceSummaryUseCase
import com.campusweb.app.domain.usecase.PredictAttendanceForesightUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class CalendarForesightState(
    val visibleMonth: YearMonth = YearMonth.now(),
    /** Draft selections tapped on the calendar (not applied until Apply is clicked). */
    val draftDays: Map<LocalDate, PlannedDayStatus> = emptyMap(),
    /** Active applied selections used to compute simulated attendance. */
    val appliedDays: Map<LocalDate, PlannedDayStatus> = emptyMap()
) {
    val isApplied: Boolean get() = appliedDays.isNotEmpty()
    val hasPendingChanges: Boolean get() = draftDays != appliedDays
    val draftAttendCount: Int get() = draftDays.values.count { it == PlannedDayStatus.ATTEND }
    val draftMissCount: Int get() = draftDays.values.count { it == PlannedDayStatus.MISS }
    val appliedAttendCount: Int get() = appliedDays.values.count { it == PlannedDayStatus.ATTEND }
    val appliedMissCount: Int get() = appliedDays.values.count { it == PlannedDayStatus.MISS }
}

data class AttendanceUiState(
    val minRequiredPercent: Double = 75.0,
    val overallSummary: AttendanceSummary = AttendanceSummary(
        attended = 0,
        conducted = 0,
        cancelled = 0,
        percentage = 100.0,
        minRequiredPercent = 75.0,
        safeMargin = 0,
        classesNeeded = 0,
        riskLevel = RiskLevel.SAFE
    ),
    val belowThresholdCount: Int = 0,
    val subjectSummaries: List<AttendanceSummary> = emptyList(),
    val calendarState: CalendarForesightState = CalendarForesightState(),
    val holidayDates: Map<LocalDate, Holiday> = emptyMap(),
    val scheduledDaysOfWeek: Map<DayOfWeek, Int> = emptyMap(),
    val foresightResults: List<ForesightResult> = emptyList(),
    val projectedOverall: AttendanceSummary? = null,
    val isSyncing: Boolean = false,
    val syncStatusMessage: String? = null,
    val selectedSemester: String = "1",
    val selectedAttendanceType: String = "Regular",
    val selectedCourseFilter: String = "All",
    val detailDialogSubjectCode: String? = null,
    val detailDialogSubjectName: String? = null,
    val isLoadingDetails: Boolean = false,
    val subjectDetails: AttendanceDetailsResponseDto? = null
)

@HiltViewModel
class AttendanceViewModel @Inject constructor(
    campusRepository: CampusRepository,
    preferencesRepository: PreferencesRepository,
    private val portalSyncRepository: PortalSyncer,
    private val calculateSummary: CalculateAttendanceSummaryUseCase,
    private val predictForesight: PredictAttendanceForesightUseCase
) : ViewModel() {

    private data class FilterAndDetailState(
        val isSyncing: Boolean = false,
        val syncStatusMessage: String? = null,
        val selectedSemester: String = "1",
        val selectedAttendanceType: String = "Regular",
        val selectedCourseFilter: String = "All",
        val detailDialogSubjectCode: String? = null,
        val detailDialogSubjectName: String? = null,
        val isLoadingDetails: Boolean = false,
        val subjectDetails: AttendanceDetailsResponseDto? = null
    )

    private val calendarState = MutableStateFlow(CalendarForesightState())
    private val extraState = MutableStateFlow(FilterAndDetailState())

    val uiState: StateFlow<AttendanceUiState> = combine(
        campusRepository.subjects,
        campusRepository.attendanceRecords,
        campusRepository.timetableSlots,
        campusRepository.holidays,
        combine(preferencesRepository.preferences, calendarState, extraState) { prefs, cal, extra ->
            Triple(prefs, cal, extra)
        }
    ) { subjects, records, slots, holidays, (prefs, cal, extra) ->
        val overall = calculateSummary(
            records = records,
            minRequiredPercent = prefs.minAttendancePercent
        )

        val summaries = subjects.map { subject ->
            calculateSummary(
                records = records.filter { it.subjectId == subject.id },
                minRequiredPercent = prefs.minAttendancePercent,
                subject = subject
            )
        }.sortedBy { it.percentage }

        val belowCount = summaries.count { it.conducted > 0 && it.classesNeeded > 0 }
        val holidayMap = holidays.associateBy { it.date }
        val scheduledCounts = slots.groupingBy { it.dayOfWeek }.eachCount()

        val foresightResults = if (cal.isApplied) {
            subjects.map { subject ->
                predictForesight(
                    subject = subject,
                    records = records.filter { it.subjectId == subject.id },
                    slots = slots,
                    holidays = holidays,
                    minRequiredPercent = prefs.minAttendancePercent,
                    plannedDays = cal.appliedDays
                )
            }.sortedBy { it.projectedPercent }
        } else {
            emptyList()
        }

        val projectedOverall = if (cal.isApplied) {
            val totalAttended = foresightResults.sumOf { it.projectedAttended }
            val totalConducted = foresightResults.sumOf { it.projectedConducted }
            calculateSummary.fromCounts(
                attended = totalAttended,
                conducted = totalConducted,
                minRequiredPercent = prefs.minAttendancePercent
            )
        } else {
            null
        }

        AttendanceUiState(
            minRequiredPercent = prefs.minAttendancePercent,
            overallSummary = overall,
            belowThresholdCount = belowCount,
            subjectSummaries = summaries,
            calendarState = cal,
            holidayDates = holidayMap,
            scheduledDaysOfWeek = scheduledCounts,
            foresightResults = foresightResults,
            projectedOverall = projectedOverall,
            isSyncing = extra.isSyncing,
            syncStatusMessage = extra.syncStatusMessage,
            selectedSemester = extra.selectedSemester,
            selectedAttendanceType = extra.selectedAttendanceType,
            selectedCourseFilter = extra.selectedCourseFilter,
            detailDialogSubjectCode = extra.detailDialogSubjectCode,
            detailDialogSubjectName = extra.detailDialogSubjectName,
            isLoadingDetails = extra.isLoadingDetails,
            subjectDetails = extra.subjectDetails
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AttendanceUiState()
    )

    fun changeMonth(deltaMonths: Long) {
        calendarState.update { it.copy(visibleMonth = it.visibleMonth.plusMonths(deltaMonths)) }
    }

    /** Cycles a calendar date: Unselected -> Attend -> Miss -> Unselected. */
    fun toggleDate(date: LocalDate) {
        calendarState.update { state ->
            val updated = state.draftDays.toMutableMap()
            when (updated[date]) {
                null -> updated[date] = PlannedDayStatus.ATTEND
                PlannedDayStatus.ATTEND -> updated[date] = PlannedDayStatus.MISS
                PlannedDayStatus.MISS -> updated.remove(date)
            }
            state.copy(draftDays = updated)
        }
    }

    /** Explicitly applies drafted calendar dates to calculate projected attendance. */
    fun applyForesight() {
        calendarState.update { it.copy(appliedDays = it.draftDays.toMap()) }
    }

    /** Clears all selected and applied calendar dates, returning attendance to normal. */
    fun clearForesight() {
        calendarState.update { it.copy(draftDays = emptyMap(), appliedDays = emptyMap()) }
    }

    fun setSemester(semester: String) {
        extraState.update { it.copy(selectedSemester = semester) }
    }

    fun setAttendanceType(type: String) {
        extraState.update { it.copy(selectedAttendanceType = type) }
    }

    fun setCourseFilter(courseCode: String) {
        extraState.update { it.copy(selectedCourseFilter = courseCode) }
    }

    fun openSubjectDetails(subjectCode: String, subjectName: String) {
        extraState.update {
            it.copy(
                detailDialogSubjectCode = subjectCode,
                detailDialogSubjectName = subjectName,
                isLoadingDetails = true,
                subjectDetails = null
            )
        }
        val sem = extraState.value.selectedSemester
        val type = extraState.value.selectedAttendanceType
        viewModelScope.launch {
            val details = portalSyncRepository.fetchSubjectAttendanceDetails(
                subjectCode = subjectCode,
                semester = sem,
                attendanceType = type
            )
            extraState.update { it.copy(isLoadingDetails = false, subjectDetails = details) }
        }
    }

    fun dismissSubjectDetails() {
        extraState.update {
            it.copy(
                detailDialogSubjectCode = null,
                detailDialogSubjectName = null,
                isLoadingDetails = false,
                subjectDetails = null
            )
        }
    }

    fun refreshFromPortal() {
        if (extraState.value.isSyncing) return
        extraState.update { it.copy(isSyncing = true, syncStatusMessage = null) }
        viewModelScope.launch {
            when (val result = portalSyncRepository.refresh()) {
                is SyncResult.Success -> extraState.update {
                    it.copy(isSyncing = false, syncStatusMessage = result.message)
                }
                is SyncResult.Error -> {
                    extraState.update { it.copy(isSyncing = false, syncStatusMessage = result.message) }
                    if (result.requiresRelogin) {
                        portalSyncRepository.logout()
                    }
                }
            }
        }
    }

    fun dismissSyncStatus() {
        extraState.update { it.copy(syncStatusMessage = null) }
    }
}
