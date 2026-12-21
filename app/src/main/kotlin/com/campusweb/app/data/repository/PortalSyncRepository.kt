package com.campusweb.app.data.repository

import androidx.room.withTransaction
import com.campusweb.app.data.local.CampusWebDatabase
import com.campusweb.app.data.local.entity.AttendanceRecordEntity
import com.campusweb.app.data.local.entity.MarkEntity
import com.campusweb.app.data.local.entity.SubjectEntity
import com.campusweb.app.data.local.entity.TimetableSlotEntity
import com.campusweb.app.data.remote.AmritaCampuses
import com.campusweb.app.data.remote.AttendanceDetailsResponseDto
import com.campusweb.app.data.remote.CampusPortalApi
import com.campusweb.app.data.remote.LoginRequestDto
import com.campusweb.app.data.remote.PortalSectionResponseDto
import com.campusweb.app.data.remote.PortalSnapshotDto
import com.campusweb.app.data.security.SecureSessionStore
import com.campusweb.app.data.security.SessionState
import com.campusweb.app.domain.model.AssessmentType
import com.campusweb.app.domain.model.AttendanceStatus
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SyncResult {
    data class Success(val message: String, val syncedAtIso: String, val source: String) : SyncResult
    data class Error(val message: String, val requiresRelogin: Boolean = false) : SyncResult
}

interface PortalSyncer {
    val sessionState: StateFlow<SessionState>
    suspend fun login(
        username: String,
        password: String,
        campus: String,
        backendUrl: String,
        portalUrl: String
    ): SyncResult

    suspend fun refresh(): SyncResult
    suspend fun fetchSubjectAttendanceDetails(
        subjectCode: String,
        semester: String = "1",
        attendanceType: String = "Regular"
    ): AttendanceDetailsResponseDto

    suspend fun fetchPortalSection(section: String): PortalSectionResponseDto
    suspend fun searchOpac(
        kind: String,
        library: String,
        materialType: String,
        searchField: String,
        matchMode: String,
        query: String
    ): PortalSectionResponseDto

    suspend fun logout()
}

@Singleton
class PortalSyncRepository @Inject constructor(
    private val database: CampusWebDatabase,
    private val preferencesRepository: PreferencesRepository,
    private val sessionStore: SecureSessionStore,
    private val okHttpClient: OkHttpClient,
    private val json: Json
) : PortalSyncer {
    override val sessionState: StateFlow<SessionState> = sessionStore.sessionState

    private val subjectPalette = listOf(0xFF3949AB, 0xFF00897B, 0xFF6A1B9A, 0xFFEF6C00, 0xFF2E7D32)

    private fun buildApi(baseUrl: String): CampusPortalApi {
        val safeUrl = baseUrl.trim().let { if (it.endsWith("/")) it else "$it/" }
        return Retrofit.Builder()
            .baseUrl(safeUrl)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(CampusPortalApi::class.java)
    }

    override suspend fun login(
        username: String,
        password: String,
        campus: String,
        backendUrl: String,
        portalUrl: String
    ): SyncResult {
        val cleanUser = username.trim()
        val resolvedCampus = AmritaCampuses.findByName(campus)
            ?: return SyncResult.Error("Please select your campus first.")
        if (cleanUser.isEmpty() || password.isEmpty()) {
            return SyncResult.Error("Enter both username and password.")
        }

        val targetPortalUrl = portalUrl.trim().ifEmpty { resolvedCampus.loginUrl }
        val normalizedBackend = backendUrl.trim().ifEmpty { SessionState.DEFAULT_BACKEND_URL }
        return try {
            val api = buildApi(normalizedBackend)
            val response = api.login(
                LoginRequestDto(
                    username = cleanUser,
                    password = password,
                    campus = resolvedCampus.name,
                    portal_url = targetPortalUrl
                )
            )
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                val snap = body.snapshot
                sessionStore.saveLoginSession(
                    token = body.token,
                    username = cleanUser,
                    campus = snap.campus.ifBlank { resolvedCampus.name },
                    backendBaseUrl = normalizedBackend,
                    portalUrl = targetPortalUrl,
                    syncedAtIso = snap.syncedAtIso,
                    source = snap.source,
                    attendanceAvailable = snap.attendanceAvailable,
                    marksAvailable = snap.marksAvailable,
                    timetableAvailable = snap.timetableAvailable,
                    availabilityNotes = snap.availabilityNotes
                )
                persistSnapshotStrictly(snap)
                val statusMsg = buildSyncSummary(snap)
                SyncResult.Success(
                    message = statusMsg,
                    syncedAtIso = snap.syncedAtIso,
                    source = snap.source
                )
            } else {
                SyncResult.Error(parseErrorMessage(response.code(), response.errorBody()?.string(), resolvedCampus.name))
            }
        } catch (e: Exception) {
            SyncResult.Error(
                "Could not reach backend at $normalizedBackend (${e.localizedMessage ?: "network error"})."
            )
        }
    }

    override suspend fun refresh(): SyncResult {
        val session = sessionStore.sessionState.value
        if (!session.isLoggedIn) {
            return SyncResult.Error("Please sign in first.", requiresRelogin = true)
        }
        val api = try {
            buildApi(session.backendBaseUrl)
        } catch (e: Exception) {
            return SyncResult.Error("Invalid backend URL: ${session.backendBaseUrl}")
        }

        val token = sessionStore.getToken()
        if (!token.isNullOrBlank()) {
            try {
                val resp = api.sync("Bearer $token")
                if (resp.isSuccessful && resp.body() != null) {
                    val snap = resp.body()!!
                    sessionStore.updateSyncMeta(
                        syncedAtIso = snap.syncedAtIso,
                        source = snap.source,
                        attendanceAvailable = snap.attendanceAvailable,
                        marksAvailable = snap.marksAvailable,
                        timetableAvailable = snap.timetableAvailable,
                        availabilityNotes = snap.availabilityNotes
                    )
                    persistSnapshotStrictly(snap)
                    return SyncResult.Success(
                        message = buildSyncSummary(snap),
                        syncedAtIso = snap.syncedAtIso,
                        source = snap.source
                    )
                }
                if (resp.code() != 401) {
                    return SyncResult.Error(parseErrorMessage(resp.code(), resp.errorBody()?.string(), session.selectedCampus))
                }
            } catch (e: Exception) {
                return SyncResult.Error(
                    "Refresh failed — could not reach ${session.backendBaseUrl}."
                )
            }
        }

        // Stateless session policy: never replay or store passwords silently.
        return SyncResult.Error("Your portal session expired. Please sign in again.", requiresRelogin = true)
    }

    override suspend fun fetchSubjectAttendanceDetails(
        subjectCode: String,
        semester: String,
        attendanceType: String
    ): AttendanceDetailsResponseDto {
        val session = sessionStore.sessionState.value
        val token = sessionStore.getToken()
        if (token.isNullOrBlank()) {
            return AttendanceDetailsResponseDto(
                subjectCode = subjectCode,
                semester = semester,
                attendanceType = attendanceType,
                available = false,
                message = "Session expired. Please sign in again."
            )
        }
        return runCatching {
            val resp = buildApi(session.backendBaseUrl).attendanceDetails(
                bearer = "Bearer $token",
                subjectCode = subjectCode,
                semester = semester,
                attendanceType = attendanceType
            )
            if (resp.isSuccessful && resp.body() != null) {
                resp.body()!!
            } else {
                AttendanceDetailsResponseDto(
                    subjectCode = subjectCode,
                    semester = semester,
                    attendanceType = attendanceType,
                    available = false,
                    message = "Individual attendance data is unavailable (HTTP ${resp.code()})."
                )
            }
        }.getOrElse {
            AttendanceDetailsResponseDto(
                subjectCode = subjectCode,
                semester = semester,
                attendanceType = attendanceType,
                available = false,
                message = "Could not load individual attendance from backend."
            )
        }
    }

    override suspend fun fetchPortalSection(section: String): PortalSectionResponseDto {
        val session = sessionStore.sessionState.value
        val token = sessionStore.getToken()
        if (token.isNullOrBlank()) {
            return PortalSectionResponseDto(
                section = section,
                title = section.replace("_", " ").replaceFirstChar { it.uppercase() },
                available = false,
                message = "Session expired. Please sign in again."
            )
        }
        return runCatching {
            val resp = buildApi(session.backendBaseUrl).portalSection("Bearer $token", section)
            if (resp.isSuccessful && resp.body() != null) {
                resp.body()!!
            } else {
                PortalSectionResponseDto(
                    section = section,
                    title = section.replace("_", " ").replaceFirstChar { it.uppercase() },
                    available = false,
                    message = "Data is unavailable (HTTP ${resp.code()})."
                )
            }
        }.getOrElse {
            PortalSectionResponseDto(
                section = section,
                title = section.replace("_", " ").replaceFirstChar { it.uppercase() },
                available = false,
                message = "Could not reach backend to load this section."
            )
        }
    }

    override suspend fun searchOpac(
        kind: String,
        library: String,
        materialType: String,
        searchField: String,
        matchMode: String,
        query: String
    ): PortalSectionResponseDto {
        val session = sessionStore.sessionState.value
        val token = sessionStore.getToken()
        val fallbackTitle = if (kind == "journals") "OPAC — Journal Search" else "OPAC — Biblio Search"
        if (token.isNullOrBlank()) {
            return PortalSectionResponseDto(
                section = "opac_$kind",
                title = fallbackTitle,
                available = false,
                message = "Session expired. Please sign in again."
            )
        }
        return runCatching {
            val resp = buildApi(session.backendBaseUrl).opacSearch(
                bearer = "Bearer $token",
                kind = kind,
                library = library,
                materialType = materialType,
                searchField = searchField,
                matchMode = matchMode,
                query = query
            )
            if (resp.isSuccessful && resp.body() != null) {
                resp.body()!!
            } else {
                PortalSectionResponseDto(
                    section = "opac_$kind",
                    title = fallbackTitle,
                    available = false,
                    message = "No data available in table (HTTP ${resp.code()})."
                )
            }
        }.getOrElse {
            PortalSectionResponseDto(
                section = "opac_$kind",
                title = fallbackTitle,
                available = false,
                message = "Could not reach backend for OPAC search."
            )
        }
    }

    override suspend fun logout() {
        val session = sessionStore.sessionState.value
        val token = sessionStore.getToken()
        if (!token.isNullOrBlank()) {
            runCatching { buildApi(session.backendBaseUrl).logout("Bearer $token") }
        }
        database.withTransaction {
            val sqlDb = database.openHelper.writableDatabase
            sqlDb.execSQL("DELETE FROM attendance_records")
            sqlDb.execSQL("DELETE FROM marks")
            sqlDb.execSQL("DELETE FROM timetable_slots")
            sqlDb.execSQL("DELETE FROM subjects")
        }
        sessionStore.clearSession()
    }

    /**
     * Strictly mirrors ONLY real data returned by the backend.
     * Never fabricates fallback subjects, attendance, marks, or timetable slots.
     */
    private suspend fun persistSnapshotStrictly(snapshot: PortalSnapshotDto) {
        database.withTransaction {
            val subjectDao = database.subjectDao()
            val timetableDao = database.timetableDao()
            val attendanceDao = database.attendanceDao()
            val markDao = database.markDao()
            val sqlDb = database.openHelper.writableDatabase

            // Clear stale/previous rows completely so unavailable sections stay truthfully empty
            sqlDb.execSQL("DELETE FROM attendance_records")
            sqlDb.execSQL("DELETE FROM marks")
            sqlDb.execSQL("DELETE FROM timetable_slots")
            sqlDb.execSQL("DELETE FROM subjects")

            val codeToId = mutableMapOf<String, Long>()
            snapshot.subjects.forEachIndexed { idx, dto ->
                val id = subjectDao.insert(
                    SubjectEntity(
                        code = dto.code,
                        name = dto.name,
                        credits = dto.credits,
                        faculty = dto.faculty,
                        room = dto.room,
                        colorHex = subjectPalette[idx % subjectPalette.size]
                    )
                )
                codeToId[dto.code] = id
            }

            val attEntities = snapshot.attendance.mapNotNull { dto ->
                val subjectId = codeToId[dto.subjectCode] ?: return@mapNotNull null
                val epochDay = runCatching { LocalDate.parse(dto.dateIso).toEpochDay() }
                    .getOrDefault(LocalDate.now().toEpochDay())
                val status = runCatching { AttendanceStatus.valueOf(dto.status.uppercase()) }
                    .getOrDefault(AttendanceStatus.PRESENT)
                AttendanceRecordEntity(
                    subjectId = subjectId,
                    dateEpochDay = epochDay,
                    status = status.name,
                    slotId = null,
                    note = "Synced from ${snapshot.source}"
                )
            }
            if (attEntities.isNotEmpty()) attendanceDao.insertAll(attEntities)

            val markEntities = snapshot.marks.mapNotNull { dto ->
                val subjectId = codeToId[dto.subjectCode] ?: return@mapNotNull null
                val epochDay = runCatching { LocalDate.parse(dto.dateIso).toEpochDay() }
                    .getOrDefault(LocalDate.now().toEpochDay())
                val type = runCatching { AssessmentType.valueOf(dto.type.uppercase()) }
                    .getOrDefault(AssessmentType.QUIZ)
                MarkEntity(
                    subjectId = subjectId,
                    title = dto.title,
                    type = type.name,
                    obtained = dto.obtained,
                    maxMarks = dto.maxMarks,
                    weightage = dto.weightage,
                    dateEpochDay = epochDay
                )
            }
            if (markEntities.isNotEmpty()) markDao.insertAll(markEntities)

            val slotEntities = snapshot.timetable.mapNotNull { dto ->
                val subjectId = codeToId[dto.subjectCode] ?: return@mapNotNull null
                TimetableSlotEntity(
                    subjectId = subjectId,
                    dayOfWeek = dto.dayOfWeek.coerceIn(1, 7),
                    startTimeMinutes = dto.startTimeMinutes,
                    endTimeMinutes = dto.endTimeMinutes,
                    roomOverride = dto.room
                )
            }
            if (slotEntities.isNotEmpty()) timetableDao.insertAll(slotEntities)
        }

        preferencesRepository.setStudentProfile(
            name = snapshot.student.displayName,
            semester = snapshot.student.semesterLabel
        )
    }

    private fun buildSyncSummary(snap: PortalSnapshotDto): String {
        val unavailable = mutableListOf<String>()
        if (!snap.attendanceAvailable) unavailable += "Attendance"
        if (!snap.marksAvailable) unavailable += "Marks"
        if (!snap.timetableAvailable) unavailable += "Timetable"
        return when {
            unavailable.isEmpty() ->
                "Synced ${snap.attendance.size} attendance, ${snap.marks.size} marks, ${snap.timetable.size} classes."
            unavailable.size == 3 ->
                "Signed in to ${snap.campus}. Attendance, Marks, and Timetable data are currently unavailable from the portal."
            else ->
                "Synced from ${snap.campus}. Unavailable: ${unavailable.joinToString(", ")}."
        }
    }

    private fun parseErrorMessage(code: Int, rawBody: String?, campusName: String): String {
        val parsedDetail = rawBody?.let {
            runCatching {
                val root = json.parseToJsonElement(it).jsonObject
                val detail = root["detail"]
                detail?.jsonObject?.get("message")?.jsonPrimitive?.content
                    ?: detail?.jsonPrimitive?.content
            }.getOrNull()
        }
        if (!parsedDetail.isNullOrBlank()) return parsedDetail
        return when {
            code == 401 -> "Invalid username or password for ${campusName.ifBlank { "Amrita" }} AUMS."
            rawBody?.contains("CAPTCHA_REQUIRED") == true ->
                "This portal requires a CAPTCHA or OTP verification check. Complete it in a browser first."
            code == 503 -> "Campus portal is currently unreachable. Try again shortly."
            else -> "Login / sync failed (HTTP $code)."
        }
    }
}
