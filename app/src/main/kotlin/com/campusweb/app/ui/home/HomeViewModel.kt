package com.campusweb.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusweb.app.data.repository.CampusRepository
import com.campusweb.app.data.repository.PortalSyncer
import com.campusweb.app.data.repository.PreferencesRepository
import com.campusweb.app.data.repository.SyncResult
import com.campusweb.app.domain.model.AttendanceSummary
import com.campusweb.app.domain.model.CampusEvent
import com.campusweb.app.domain.model.Holiday
import com.campusweb.app.domain.model.RiskLevel
import com.campusweb.app.domain.model.TimetableEntry
import com.campusweb.app.domain.model.UserPreferences
import com.campusweb.app.domain.model.UsernameUpdateResult
import com.campusweb.app.domain.usecase.CalculateAttendanceSummaryUseCase
import com.campusweb.app.domain.usecase.CalculateMarksAnalyticsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class HomeUiState(
    val preferences: UserPreferences = UserPreferences(),
    val today: LocalDate = LocalDate.now(),
    val overallAttendance: AttendanceSummary = AttendanceSummary(
        attended = 0,
        conducted = 0,
        cancelled = 0,
        percentage = 100.0,
        minRequiredPercent = 75.0,
        safeMargin = 0,
        classesNeeded = 0,
        riskLevel = RiskLevel.SAFE
    ),
    val subjectCount: Int = 0,
    val estimatedGpa: Double = 0.0,
    val atRiskSubjects: List<AttendanceSummary> = emptyList(),
    val todayHoliday: Holiday? = null,
    val todayClasses: List<TimetableEntry> = emptyList(),
    val upcomingEvents: List<CampusEvent> = emptyList(),
    val pepTalkLine: String = "Hey Champ — you're unstoppable today! Let's own every class.",
    val profileError: String? = null,
    val profileSaved: Boolean = false,
    val isSyncing: Boolean = false,
    val syncStatusMessage: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    campusRepository: CampusRepository,
    private val preferencesRepository: PreferencesRepository,
    private val portalSyncRepository: PortalSyncer,
    private val calculateAttendanceSummary: CalculateAttendanceSummaryUseCase,
    private val calculateMarksAnalytics: CalculateMarksAnalyticsUseCase
) : ViewModel() {

    private val profileFeedback = MutableStateFlow<Pair<String?, Boolean>>(null to false)
    private val syncFeedback = MutableStateFlow<Pair<Boolean, String?>>(false to null)

    val uiState: StateFlow<HomeUiState> = combine(
        combine(
            campusRepository.subjects,
            campusRepository.timetableSlots,
            campusRepository.attendanceRecords
        ) { subjects, slots, records -> Triple(subjects, slots, records) },
        combine(
            campusRepository.marks,
            campusRepository.holidays,
            campusRepository.events
        ) { marks, holidays, events -> Triple(marks, holidays, events) },
        combine(preferencesRepository.preferences, profileFeedback, syncFeedback) { prefs, fb, sync ->
            Triple(prefs, fb, sync)
        }
    ) { (subjects, slots, records), (marks, holidays, events), (prefs, feedback, sync) ->
        val today = LocalDate.now()
        val subjectMap = subjects.associateBy { it.id }

        val overall = calculateAttendanceSummary(
            records = records,
            minRequiredPercent = prefs.minAttendancePercent
        )

        val perSubject = subjects.map { subject ->
            calculateAttendanceSummary(
                records = records.filter { it.subjectId == subject.id },
                minRequiredPercent = prefs.minAttendancePercent,
                subject = subject
            )
        }
        val atRisk = perSubject
            .filter { it.riskLevel == RiskLevel.CRITICAL || it.riskLevel == RiskLevel.WARNING }
            .sortedBy { it.percentage }

        val todayHoliday = holidays.firstOrNull { it.date == today }
        val todayClasses = if (todayHoliday != null) {
            emptyList()
        } else {
            slots
                .filter { it.dayOfWeek == today.dayOfWeek }
                .sortedBy { it.startTime }
                .mapNotNull { slot ->
                    val subject = subjectMap[slot.subjectId] ?: return@mapNotNull null
                    val recorded = records.firstOrNull {
                        it.slotId == slot.id && it.date == today
                    }?.status
                    TimetableEntry(slot, subject, recorded)
                }
        }

        val marksAnalytics = calculateMarksAnalytics(subjects, marks)
        val upcoming = events.filter { !it.date.isBefore(today) }.sortedBy { it.date }.take(3)

        val pepTalk = when {
            overall.conducted == 0 -> "Welcome back — tap Refresh anytime to check for updates from AUMS."
            overall.percentage >= 85.0 -> "Hey Champ — pure excellence! You're making this semester look effortless."
            overall.percentage >= prefs.minAttendancePercent -> "Hey Champ — you're in the winning zone! Keep that unstoppable streak alive."
            else -> "Hey Champ — one legendary comeback starts right now. Show up and shine!"
        }

        HomeUiState(
            preferences = prefs,
            today = today,
            overallAttendance = overall,
            subjectCount = subjects.size,
            estimatedGpa = marksAnalytics.estimatedGpa,
            atRiskSubjects = atRisk,
            todayHoliday = todayHoliday,
            todayClasses = todayClasses,
            upcomingEvents = upcoming,
            pepTalkLine = pepTalk,
            profileError = feedback.first,
            profileSaved = feedback.second,
            isSyncing = sync.first,
            syncStatusMessage = sync.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    fun saveProfile(
        displayName: String,
        username: String,
        semester: String,
        avatarUri: String?,
        avatarPresetIndex: Int
    ) {
        viewModelScope.launch {
            when (val result = preferencesRepository.updateProfileWithUniqueUsername(
                displayName = displayName,
                username = username,
                semester = semester,
                avatarUri = avatarUri,
                avatarPresetIndex = avatarPresetIndex
            )) {
                is UsernameUpdateResult.Success -> profileFeedback.value = null to true
                is UsernameUpdateResult.Error -> profileFeedback.value = result.reason to false
            }
        }
    }

    fun clearProfileFeedback() {
        profileFeedback.value = null to false
    }

    fun refreshFromPortal() {
        if (syncFeedback.value.first) return
        syncFeedback.value = true to null
        viewModelScope.launch {
            when (val result = portalSyncRepository.refresh()) {
                is SyncResult.Success -> syncFeedback.value = false to result.message
                is SyncResult.Error -> {
                    syncFeedback.value = false to result.message
                    if (result.requiresRelogin) {
                        portalSyncRepository.logout()
                    }
                }
            }
        }
    }

    fun dismissSyncStatus() {
        syncFeedback.value = syncFeedback.value.first to null
    }

    fun logout() {
        viewModelScope.launch {
            portalSyncRepository.logout()
        }
    }
}
