package com.campusweb.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.campusweb.app.domain.model.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "campusweb_prefs")

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val STUDENT_NAME = stringPreferencesKey("student_name")
        val USERNAME = stringPreferencesKey("username")
        val SEMESTER_LABEL = stringPreferencesKey("semester_label")
        val AVATAR_URI = stringPreferencesKey("avatar_uri")
        val AVATAR_PRESET = intPreferencesKey("avatar_preset")
        val MIN_ATTENDANCE_PERCENT = doublePreferencesKey("min_attendance_percent")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            studentName = prefs[Keys.STUDENT_NAME] ?: "Student",
            username = prefs[Keys.USERNAME] ?: "kampus_champ",
            semesterLabel = prefs[Keys.SEMESTER_LABEL] ?: "Semester 5",
            avatarUri = prefs[Keys.AVATAR_URI],
            avatarPresetIndex = prefs[Keys.AVATAR_PRESET] ?: 0,
            minAttendancePercent = prefs[Keys.MIN_ATTENDANCE_PERCENT] ?: 75.0,
            remindersEnabled = prefs[Keys.REMINDERS_ENABLED] ?: true,
            reminderHour = prefs[Keys.REMINDER_HOUR] ?: 8,
            reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: 0,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false
        )
    }

    suspend fun setMinAttendancePercent(value: Double) {
        context.dataStore.edit { it[Keys.MIN_ATTENDANCE_PERCENT] = value.coerceIn(50.0, 95.0) }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REMINDERS_ENABLED] = enabled }
    }

    suspend fun setReminderTime(hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            it[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setStudentProfile(name: String, semester: String) {
        context.dataStore.edit {
            it[Keys.STUDENT_NAME] = name.trim().ifEmpty { "Student" }
            it[Keys.SEMESTER_LABEL] = semester.trim().ifEmpty { "Semester 5" }
        }
    }

    suspend fun setUsername(username: String) {
        context.dataStore.edit {
            it[Keys.USERNAME] = username
        }
    }

    suspend fun setAvatar(uri: String?, presetIndex: Int) {
        context.dataStore.edit {
            if (uri.isNullOrBlank()) {
                it.remove(Keys.AVATAR_URI)
            } else {
                it[Keys.AVATAR_URI] = uri
            }
            it[Keys.AVATAR_PRESET] = presetIndex
        }
    }
}
