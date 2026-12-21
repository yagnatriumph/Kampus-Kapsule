package com.campusweb.app.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.campusweb.app.R
import com.campusweb.app.data.repository.CampusRepository
import com.campusweb.app.data.repository.PreferencesRepository
import com.campusweb.app.domain.usecase.CalculateAttendanceSummaryUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.Locale

@HiltWorker
class ClassReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val campusRepository: CampusRepository,
    private val preferencesRepository: PreferencesRepository,
    private val calculateSummary: CalculateAttendanceSummaryUseCase
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val subjectId = inputData.getLong(KEY_SUBJECT_ID, -1L)
        val minutesBefore = inputData.getInt(KEY_MINUTES_BEFORE, 15)
        val room = inputData.getString(KEY_ROOM).orEmpty()
        val timeLabel = inputData.getString(KEY_TIME_LABEL).orEmpty()
        val slotId = inputData.getLong(KEY_SLOT_ID, 0L)

        val subject = campusRepository.subjects.first().firstOrNull { it.id == subjectId }
            ?: return Result.success()
        val records = campusRepository.attendanceRecords.first().filter { it.subjectId == subject.id }
        val prefs = preferencesRepository.preferences.first()
        val summary = calculateSummary(
            records = records,
            minRequiredPercent = prefs.minAttendancePercent,
            subject = subject
        )

        val pctText = String.format(Locale.US, "%.1f%%", summary.percentage)
        val countText = "${summary.attended}/${summary.conducted}"
        val marginText = when {
            summary.conducted == 0 -> "No attendance recorded yet."
            summary.classesNeeded > 0 ->
                "Attend next ${summary.classesNeeded} class(es) for ${summary.minRequiredPercent.toInt()}%."
            summary.safeMargin > 0 ->
                "Margin: can skip ${summary.safeMargin} class(es) safely."
            else ->
                "Right on the ${summary.minRequiredPercent.toInt()}% threshold."
        }

        val title = if (minutesBefore > 0) {
            "${subject.code} in ${minutesBefore}m · $pctText"
        } else {
            "${subject.code} starting now · $pctText"
        }

        val locationPart = listOfNotNull(
            room.takeIf { it.isNotBlank() } ?: subject.room.takeIf { it.isNotBlank() },
            timeLabel.takeIf { it.isNotBlank() }
        ).joinToString(" · ")

        val body = buildString {
            append(subject.name)
            if (locationPart.isNotBlank()) append(" ($locationPart)")
            append("\nAttendance: $pctText ($countText) · $marginText")
        }

        showNotification(applicationContext, slotId, title, body)
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "campusweb_class_reminders"
        const val KEY_SLOT_ID = "slot_id"
        const val KEY_SUBJECT_ID = "subject_id"
        const val KEY_MINUTES_BEFORE = "minutes_before"
        const val KEY_ROOM = "room"
        const val KEY_TIME_LABEL = "time_label"
        private const val NOTIFICATION_ID_BASE = 3000

        fun ensureChannel(context: Context) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Class Timetable Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Upcoming weekly class alerts with live attendance percentage and margin"
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }

        fun showNotification(context: Context, slotId: Long, title: String, body: String) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }
            ensureChannel(context)
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()
            val notifId = NOTIFICATION_ID_BASE + (slotId.toInt() and 0x0FFF)
            NotificationManagerCompat.from(context).notify(notifId, notification)
        }
    }
}
