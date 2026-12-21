package com.campusweb.app.ui.timetable

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusweb.app.data.repository.CampusRepository
import com.campusweb.app.data.repository.PreferencesRepository
import com.campusweb.app.domain.model.AttendanceStatus
import com.campusweb.app.domain.model.AttendanceSummary
import com.campusweb.app.domain.model.Subject
import com.campusweb.app.domain.model.TimetableEntry
import com.campusweb.app.domain.model.TimetableSlot
import com.campusweb.app.domain.usecase.CalculateAttendanceSummaryUseCase
import com.campusweb.app.domain.usecase.RecordAttendanceUseCase
import com.campusweb.app.reminder.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

data class TimetableUiState(
    val selectedDay: DayOfWeek = defaultSchoolDay(),
    val subjects: List<Subject> = emptyList(),
    val entries: List<TimetableEntry> = emptyList(),
    val reminderMinutesBySlot: Map<Long, Int> = emptyMap(),
    val subjectSummaries: Map<Long, AttendanceSummary> = emptyMap()
)

private fun defaultSchoolDay(): DayOfWeek {
    val today = LocalDate.now().dayOfWeek
    return if (today == DayOfWeek.SUNDAY) DayOfWeek.MONDAY else today
}

@HiltViewModel
class TimetableViewModel @Inject constructor(
    private val campusRepository: CampusRepository,
    private val preferencesRepository: PreferencesRepository,
    private val calculateSummary: CalculateAttendanceSummaryUseCase,
    private val recordAttendance: RecordAttendanceUseCase,
    private val reminderScheduler: ReminderScheduler
) : ViewModel() {

    private val selectedDay = MutableStateFlow(defaultSchoolDay())

    val uiState: StateFlow<TimetableUiState> = combine(
        selectedDay,
        campusRepository.subjects,
        campusRepository.timetableSlots,
        campusRepository.attendanceRecords,
        reminderScheduler.classReminders,
        preferencesRepository.preferences
    ) { args: Array<Any?> ->
        @Suppress("UNCHECKED_CAST")
        val day = args[0] as DayOfWeek
        @Suppress("UNCHECKED_CAST")
        val subjects = args[1] as List<Subject>
        @Suppress("UNCHECKED_CAST")
        val slots = args[2] as List<TimetableSlot>
        @Suppress("UNCHECKED_CAST")
        val records = args[3] as List<com.campusweb.app.domain.model.AttendanceRecord>
        @Suppress("UNCHECKED_CAST")
        val reminders = args[4] as Map<Long, Int>
        val prefs = args[5] as com.campusweb.app.domain.model.UserPreferences

        val today = LocalDate.now()
        val subjectMap = subjects.associateBy { it.id }
        val summaries = subjects.associate { subject ->
            subject.id to calculateSummary(
                records = records.filter { it.subjectId == subject.id },
                minRequiredPercent = prefs.minAttendancePercent,
                subject = subject
            )
        }
        val entries = slots
            .filter { it.dayOfWeek == day }
            .sortedBy { it.startTime }
            .mapNotNull { slot ->
                val subject = subjectMap[slot.subjectId] ?: return@mapNotNull null
                val recorded = if (day == today.dayOfWeek) {
                    records.firstOrNull { it.slotId == slot.id && it.date == today }?.status
                } else {
                    null
                }
                TimetableEntry(slot, subject, recorded)
            }
        TimetableUiState(
            selectedDay = day,
            subjects = subjects,
            entries = entries,
            reminderMinutesBySlot = reminders,
            subjectSummaries = summaries
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TimetableUiState()
    )

    fun selectDay(day: DayOfWeek) {
        selectedDay.value = day
    }

    fun markAttendance(entry: TimetableEntry, status: AttendanceStatus) {
        viewModelScope.launch {
            recordAttendance(
                subject = entry.subject,
                date = LocalDate.now(),
                status = status,
                slotId = entry.slot.id
            )
        }
    }

    fun addSlot(
        subjectId: Long,
        dayOfWeek: DayOfWeek,
        startHour: Int,
        startMinute: Int,
        durationMinutes: Int,
        roomOverride: String,
        reminderMinutesBefore: Int? = null
    ) {
        viewModelScope.launch {
            val start = LocalTime.of(startHour.coerceIn(6, 21), startMinute.coerceIn(0, 59))
            val end = start.plusMinutes(durationMinutes.toLong().coerceIn(30, 240))
            val cleanRoom = roomOverride.trim().ifEmpty { null }
            campusRepository.addTimetableSlot(
                TimetableSlot(
                    subjectId = subjectId,
                    dayOfWeek = dayOfWeek,
                    startTime = start,
                    endTime = end,
                    roomOverride = cleanRoom
                )
            )
            if (reminderMinutesBefore != null) {
                val created = campusRepository.timetableSlots.first().lastOrNull {
                    it.subjectId == subjectId && it.dayOfWeek == dayOfWeek && it.startTime == start
                }
                if (created != null) {
                    reminderScheduler.scheduleClassReminder(
                        slotId = created.id,
                        subjectId = subjectId,
                        dayOfWeek = dayOfWeek,
                        startTime = start,
                        room = cleanRoom.orEmpty(),
                        minutesBefore = reminderMinutesBefore
                    )
                }
            }
        }
    }

    fun setClassReminder(entry: TimetableEntry, minutesBefore: Int?) {
        if (minutesBefore == null) {
            reminderScheduler.cancelClassReminder(entry.slot.id)
        } else {
            reminderScheduler.scheduleClassReminder(
                slotId = entry.slot.id,
                subjectId = entry.subject.id,
                dayOfWeek = entry.slot.dayOfWeek,
                startTime = entry.slot.startTime,
                room = entry.slot.roomOverride ?: entry.subject.room,
                minutesBefore = minutesBefore
            )
        }
    }

    fun sendPreviewNotification(entry: TimetableEntry, minutesBefore: Int) {
        reminderScheduler.sendImmediateClassPreview(
            slotId = entry.slot.id,
            subjectId = entry.subject.id,
            startTime = entry.slot.startTime,
            room = entry.slot.roomOverride ?: entry.subject.room,
            minutesBefore = minutesBefore
        )
    }

    fun deleteSlot(slot: TimetableSlot) {
        viewModelScope.launch {
            reminderScheduler.cancelClassReminder(slot.id)
            campusRepository.deleteTimetableSlot(slot)
        }
    }
}
