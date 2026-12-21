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
import com.campusweb.app.R
import com.campusweb.app.domain.usecase.AttendanceChangeType
import com.campusweb.app.domain.usecase.AttendanceNotificationEvent
import com.campusweb.app.domain.usecase.AttendanceNotifier
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidAttendanceNotifier @Inject constructor(
    @ApplicationContext private val context: Context
) : AttendanceNotifier {

    override fun notify(event: AttendanceNotificationEvent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)

        val delta = event.updatedSummary.percentage - event.previousPercent
        val deltaFormatted = String.format(Locale.US, "%+.1f%%", delta)
        val afterPct = String.format(Locale.US, "%.1f%%", event.updatedSummary.percentage)
        val prevPct = String.format(Locale.US, "%.1f%%", event.previousPercent)
        val countText = "${event.updatedSummary.attended}/${event.updatedSummary.conducted}"

        val marginText = when {
            event.updatedSummary.classesNeeded > 0 ->
                "Attend next ${event.updatedSummary.classesNeeded} class(es) for ${event.updatedSummary.minRequiredPercent.toInt()}%."
            event.updatedSummary.safeMargin > 0 ->
                "Can skip ${event.updatedSummary.safeMargin} class(es) safely."
            else ->
                "Right on the ${event.updatedSummary.minRequiredPercent.toInt()}% edge."
        }

        val (title, body) = when (event.changeType) {
            AttendanceChangeType.ATTENDED_INCREASED -> {
                "Attended ${event.subject.code} ($deltaFormatted)" to
                    "Attendance increased: $prevPct → $afterPct ($countText). $marginText"
            }
            AttendanceChangeType.ATTENDED_UNCHANGED -> {
                "Attended ${event.subject.code}" to
                    "Attendance stays at $afterPct ($countText). $marginText"
            }
            AttendanceChangeType.MISSED -> {
                "Class missed: ${event.subject.code} ($deltaFormatted)" to
                    "Attendance updated: $prevPct → $afterPct ($countText). $marginText"
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        // Use subject id so each subject gets its own updatable notification.
        val notificationId = NOTIFICATION_ID_BASE + (event.subject.id.toInt() and 0x0FFF)
        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    companion object {
        const val CHANNEL_ID = "campusweb_attendance_updates"
        private const val NOTIFICATION_ID_BASE = 2000

        fun ensureChannel(context: Context) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Attendance Updates",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a class is missed, attended, or attendance increases"
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }
}
