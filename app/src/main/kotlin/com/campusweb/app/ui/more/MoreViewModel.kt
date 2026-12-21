package com.campusweb.app.ui.more

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusweb.app.data.remote.PortalSectionResponseDto
import com.campusweb.app.data.repository.CampusRepository
import com.campusweb.app.data.repository.PortalSyncer
import com.campusweb.app.data.repository.PreferencesRepository
import com.campusweb.app.data.repository.SyncResult
import com.campusweb.app.data.security.SessionState
import com.campusweb.app.domain.model.CampusEvent
import com.campusweb.app.domain.model.Holiday
import com.campusweb.app.domain.model.UserPreferences
import com.campusweb.app.reminder.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class MoreUiState(
    val preferences: UserPreferences = UserPreferences(),
    val session: SessionState = SessionState(),
    val isSyncing: Boolean = false,
    val syncMessage: String? = null,
    val activePortalDialogTitle: String? = null,
    val isLoadingPortalSection: Boolean = false,
    val activePortalSection: PortalSectionResponseDto? = null,
    val holidays: List<Holiday> = emptyList(),
    val events: List<CampusEvent> = emptyList()
)

@HiltViewModel
class MoreViewModel @Inject constructor(
    private val campusRepository: CampusRepository,
    private val preferencesRepository: PreferencesRepository,
    private val portalSyncRepository: PortalSyncer,
    private val reminderScheduler: ReminderScheduler
) : ViewModel() {

    private data class PortalOverlayState(
        val isSyncing: Boolean = false,
        val syncMessage: String? = null,
        val dialogTitle: String? = null,
        val isLoadingSection: Boolean = false,
        val sectionData: PortalSectionResponseDto? = null
    )

    private val overlay = MutableStateFlow(PortalOverlayState())

    val uiState: StateFlow<MoreUiState> = combine(
        preferencesRepository.preferences,
        portalSyncRepository.sessionState,
        campusRepository.holidays,
        campusRepository.events,
        overlay
    ) { prefs, session, holidays, events, ov ->
        MoreUiState(
            preferences = prefs,
            session = session,
            isSyncing = ov.isSyncing,
            syncMessage = ov.syncMessage,
            activePortalDialogTitle = ov.dialogTitle,
            isLoadingPortalSection = ov.isLoadingSection,
            activePortalSection = ov.sectionData,
            holidays = holidays,
            events = events
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MoreUiState()
    )

    fun openPortalSection(section: String, title: String) {
        overlay.value = overlay.value.copy(
            dialogTitle = title,
            isLoadingSection = true,
            sectionData = null
        )
        viewModelScope.launch {
            val result = portalSyncRepository.fetchPortalSection(section)
            overlay.value = overlay.value.copy(
                isLoadingSection = false,
                sectionData = result
            )
        }
    }

    fun searchOpac(
        kind: String,
        library: String,
        materialType: String,
        searchField: String,
        matchMode: String,
        query: String
    ) {
        val title = if (kind == "journals") "OPAC — Journal Search" else "OPAC — Biblio Search (Books)"
        overlay.value = overlay.value.copy(
            dialogTitle = title,
            isLoadingSection = true,
            sectionData = null
        )
        viewModelScope.launch {
            val result = portalSyncRepository.searchOpac(
                kind = kind,
                library = library,
                materialType = materialType,
                searchField = searchField,
                matchMode = matchMode,
                query = query
            )
            overlay.value = overlay.value.copy(
                isLoadingSection = false,
                sectionData = result
            )
        }
    }

    fun dismissPortalSection() {
        overlay.value = overlay.value.copy(
            dialogTitle = null,
            isLoadingSection = false,
            sectionData = null
        )
    }

    fun syncNow() {
        if (overlay.value.isSyncing) return
        overlay.value = overlay.value.copy(isSyncing = true, syncMessage = null)
        viewModelScope.launch {
            when (val result = portalSyncRepository.refresh()) {
                is SyncResult.Success -> overlay.value = overlay.value.copy(isSyncing = false, syncMessage = result.message)
                is SyncResult.Error -> {
                    overlay.value = overlay.value.copy(isSyncing = false, syncMessage = result.message)
                    if (result.requiresRelogin) {
                        portalSyncRepository.logout()
                    }
                }
            }
        }
    }

    fun dismissSyncMessage() {
        overlay.value = overlay.value.copy(syncMessage = null)
    }

    fun logout() {
        viewModelScope.launch {
            portalSyncRepository.logout()
        }
    }

    fun setMinAttendance(percent: Double) {
        viewModelScope.launch {
            preferencesRepository.setMinAttendancePercent(percent)
        }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setRemindersEnabled(enabled)
            val prefs = uiState.value.preferences
            if (enabled) {
                reminderScheduler.scheduleDaily(prefs.reminderHour, prefs.reminderMinute)
            } else {
                reminderScheduler.cancel()
            }
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDynamicColor(enabled)
        }
    }

    fun setProfile(name: String, semester: String) {
        viewModelScope.launch {
            preferencesRepository.setStudentProfile(name, semester)
        }
    }

    fun addHoliday(name: String, date: LocalDate, isExamDay: Boolean) {
        viewModelScope.launch {
            campusRepository.addHoliday(
                Holiday(
                    date = date,
                    name = name.trim().ifEmpty { "Holiday" },
                    isExamDay = isExamDay
                )
            )
        }
    }

    fun deleteHoliday(holiday: Holiday) {
        viewModelScope.launch {
            campusRepository.deleteHoliday(holiday)
        }
    }

    fun addEvent(title: String, description: String, location: String, date: LocalDate) {
        viewModelScope.launch {
            campusRepository.addEvent(
                CampusEvent(
                    date = date,
                    title = title.trim().ifEmpty { "Campus Event" },
                    description = description.trim(),
                    location = location.trim().ifEmpty { "Campus" }
                )
            )
        }
    }

    fun deleteEvent(event: CampusEvent) {
        viewModelScope.launch {
            campusRepository.deleteEvent(event)
        }
    }
}
