package com.campusweb.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.campusweb.app.data.repository.CampusRepository
import com.campusweb.app.data.repository.PreferencesRepository
import com.campusweb.app.reminder.AndroidAttendanceNotifier
import com.campusweb.app.reminder.AttendanceReminderWorker
import com.campusweb.app.reminder.ReminderScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class CampusWebApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var campusRepository: CampusRepository

    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    @Inject
    lateinit var reminderScheduler: ReminderScheduler

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        AttendanceReminderWorker.ensureChannel(this)
        AndroidAttendanceNotifier.ensureChannel(this)
        appScope.launch {
            campusRepository.ensureSeeded()
            val prefs = preferencesRepository.preferences.first()
            if (prefs.remindersEnabled) {
                reminderScheduler.scheduleDaily(prefs.reminderHour, prefs.reminderMinute)
            }
        }
    }
}
