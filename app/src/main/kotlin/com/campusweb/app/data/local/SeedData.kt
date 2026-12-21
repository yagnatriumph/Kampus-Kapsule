package com.campusweb.app.data.local

import com.campusweb.app.data.local.entity.UserProfileEntity

object SeedData {
    suspend fun populateIfEmpty(db: CampusWebDatabase) {
        // Only seed local user_profiles registry (for unique @username validation).
        // Never seed fake/hallucinated subjects, attendance, marks, or timetable data —
        // real academic data comes strictly from the student's Amrita AUMS portal.
        db.userProfileDao().insertAllIgnore(
            listOf(
                UserProfileEntity(
                    id = "current_user",
                    username = "kampus_champ",
                    displayName = "Student",
                    semesterLabel = "Current Semester",
                    avatarUri = null,
                    avatarPresetIndex = 0,
                    isCurrentUser = true
                ),
                UserProfileEntity(
                    id = "user_alex",
                    username = "alex_k",
                    displayName = "Alex K",
                    semesterLabel = "Current Semester",
                    avatarUri = null,
                    avatarPresetIndex = 1,
                    isCurrentUser = false
                ),
                UserProfileEntity(
                    id = "user_maya",
                    username = "maya_s",
                    displayName = "Maya S",
                    semesterLabel = "Current Semester",
                    avatarUri = null,
                    avatarPresetIndex = 2,
                    isCurrentUser = false
                )
            )
        )
    }
}
