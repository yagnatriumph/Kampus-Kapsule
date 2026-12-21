package com.campusweb.app.reminder

import android.content.Context
import androidx.core.content.edit
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _classReminders = MutableStateFlow(loadAllClassReminders())
    val classReminders: StateFlow<Map<Long, Int>> = _classReminders.asStateFlow()

    fun scheduleDaily(hour: Int, minute: Int) {
        val now = LocalDateTime.now()
        var target = now.withHour(hour.coerceIn(0, 23)).withMinute(minute.coerceIn(0, 59)).withSecond(0)
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        val initialDelayMinutes = Duration.between(now, target).toMinutes().coerceAtLeast(1)

        val request = PeriodicWorkRequestBuilder<AttendanceReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
    }

    fun scheduleClassReminder(
        slotId: Long,
        subjectId: Long,
        dayOfWeek: DayOfWeek,
        startTime: LocalTime,
        room: String,
        minutesBefore: Int
    ) {
        val safeMinutes = minutesBefore.coerceIn(0, 120)
        prefs.edit { putInt(slotKey(slotId), safeMinutes) }
        _classReminders.value = loadAllClassReminders()

        val now = LocalDateTime.now()
        val classStart = now
            .with(TemporalAdjusters.nextOrSame(dayOfWeek))
            .withHour(startTime.hour)
            .withMinute(startTime.minute)
            .withSecond(0)
            .withNano(0)
        var triggerAt = classStart.minusMinutes(safeMinutes.toLong())
        if (!triggerAt.isAfter(now)) {
            triggerAt = triggerAt.plusDays(7)
        }
        val initialDelayMinutes = Duration.between(now, triggerAt).toMinutes().coerceAtLeast(1)
        val timeLabel = startTime.format(DateTimeFormatter.ofPattern("hh:mm a"))

        val data = workDataOf(
            ClassReminderWorker.KEY_SLOT_ID to slotId,
            ClassReminderWorker.KEY_SUBJECT_ID to subjectId,
            ClassReminderWorker.KEY_MINUTES_BEFORE to safeMinutes,
            ClassReminderWorker.KEY_ROOM to room,
            ClassReminderWorker.KEY_TIME_LABEL to timeLabel
        )

        val request = PeriodicWorkRequestBuilder<ClassReminderWorker>(7, TimeUnit.DAYS)
            .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
            .setInputData(data)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            classWorkName(slotId),
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancelClassReminder(slotId: Long) {
        prefs.edit { remove(slotKey(slotId)) }
        _classReminders.value = loadAllClassReminders()
        WorkManager.getInstance(context).cancelUniqueWork(classWorkName(slotId))
    }

    fun sendImmediateClassPreview(
        slotId: Long,
        subjectId: Long,
        startTime: LocalTime,
        room: String,
        minutesBefore: Int
    ) {
        val timeLabel = startTime.format(DateTimeFormatter.ofPattern("hh:mm a"))
        val data = workDataOf(
            ClassReminderWorker.KEY_SLOT_ID to slotId,
            ClassReminderWorker.KEY_SUBJECT_ID to subjectId,
            ClassReminderWorker.KEY_MINUTES_BEFORE to minutesBefore.coerceIn(0, 120),
            ClassReminderWorker.KEY_ROOM to room,
            ClassReminderWorker.KEY_TIME_LABEL to timeLabel
        )
        val request = OneTimeWorkRequestBuilder<ClassReminderWorker>()
            .setInputData(data)
            .build()
        WorkManager.getInstance(context).enqueue(request)
    }

    private fun loadAllClassReminders(): Map<Long, Int> {
        return prefs.all.mapNotNull { (k, v) ->
            if (k.startsWith(KEY_PREFIX) && v is Int) {
                val id = k.removePrefix(KEY_PREFIX).toLongOrNull() ?: return@mapNotNull null
                id to v
            } else {
                null
            }
        }.toMap()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "daily_attendance_reminder"
        private const val PREFS_NAME = "class_reminders_prefs"
        private const val KEY_PREFIX = "slot_rem_"
        private fun slotKey(slotId: Long) = "$KEY_PREFIX$slotId"
        private fun classWorkName(slotId: Long) = "class_reminder_$slotId"
    }
}
