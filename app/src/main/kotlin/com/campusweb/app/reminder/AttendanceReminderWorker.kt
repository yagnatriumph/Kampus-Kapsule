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
import com.campusweb.app.domain.model.RiskLevel
import com.campusweb.app.domain.usecase.CalculateAttendanceSummaryUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.time.LocalDate

@HiltWorker
class AttendanceReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val campusRepository: CampusRepository,
    private val preferencesRepository: PreferencesRepository,
    private val calculateSummary: CalculateAttendanceSummaryUseCase
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = preferencesRepository.preferences.first()
        if (!prefs.remindersEnabled) return Result.success()

        val subjects = campusRepository.subjects.first()
        val records = campusRepository.attendanceRecords.first()
        val slots = campusRepository.timetableSlots.first()
        val holidays = campusRepository.holidays.first()

        val today = LocalDate.now()
        val isHoliday = holidays.any { it.date == today }
        val todayCount = if (isHoliday) 0 else slots.count { it.dayOfWeek == today.dayOfWeek }

        val atRisk = subjects.map { subject ->
            calculateSummary(
                records = records.filter { it.subjectId == subject.id },
                minRequiredPercent = prefs.minAttendancePercent,
                subject = subject
            )
        }.filter { it.riskLevel == RiskLevel.CRITICAL || it.riskLevel == RiskLevel.WARNING }

        if (atRisk.isEmpty() && todayCount == 0) return Result.success()

        ensureChannel(applicationContext)

        val message = buildString {
            if (todayCount > 0) append("$todayCount class(es) scheduled today. ")
            if (atRisk.isNotEmpty()) {
                val codes = atRisk.joinToString(", ") { it.subject?.code.orEmpty() }
                append("Watch margin: $codes.")
            }
        }.trim()

        showNotification(
            context = applicationContext,
            title = "CampusWeb Daily Brief",
            message = message
        )
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "campusweb_reminders"
        private const val NOTIFICATION_ID = 1001

        fun ensureChannel(context: Context) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Attendance & Class Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Daily schedule summaries and low-attendance alerts"
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }

        fun showNotification(context: Context, title: String, message: String) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()

            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }
}
