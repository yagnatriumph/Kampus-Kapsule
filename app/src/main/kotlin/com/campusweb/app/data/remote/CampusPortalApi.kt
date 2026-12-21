package com.campusweb.app.data.remote

import kotlinx.serialization.Serializable
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Retrofit + Kotlinx Serialization API matching `backend/app/main.py`.
 */
interface CampusPortalApi {
    @POST("api/v1/auth/login")
    suspend fun login(@Body request: LoginRequestDto): Response<LoginResponseDto>

    @GET("api/v1/sync")
    suspend fun sync(@Header("Authorization") bearer: String): Response<PortalSnapshotDto>

    @GET("api/v1/attendance/details")
    suspend fun attendanceDetails(
        @Header("Authorization") bearer: String,
        @Query("subjectCode") subjectCode: String,
        @Query("semester") semester: String = "1",
        @Query("attendanceType") attendanceType: String = "Regular"
    ): Response<AttendanceDetailsResponseDto>

    @GET("api/v1/portal/section/{section}")
    suspend fun portalSection(
        @Header("Authorization") bearer: String,
        @Path("section") section: String
    ): Response<PortalSectionResponseDto>

    @GET("api/v1/opac/search")
    suspend fun opacSearch(
        @Header("Authorization") bearer: String,
        @Query("kind") kind: String,
        @Query("library") library: String = "All",
        @Query("materialType") materialType: String = "",
        @Query("searchField") searchField: String = "Title",
        @Query("matchMode") matchMode: String = "Starts With",
        @Query("query") query: String = ""
    ): Response<PortalSectionResponseDto>

    @POST("api/v1/auth/logout")
    suspend fun logout(@Header("Authorization") bearer: String): Response<Unit>

    @GET("api/v1/buzz/me")
    suspend fun buzzMe(@Header("Authorization") bearer: String): Response<BuzzProfileDto>

    @GET("api/v1/buzz/posts")
    suspend fun buzzPosts(
        @Header("Authorization") bearer: String,
        @Query("scope") scope: String = "campus",
        @Query("campus") campus: String? = null,
        @Query("category") category: String? = null,
        @Query("sort") sort: String = "newest"
    ): Response<List<BuzzPostDto>>

    @Multipart
    @POST("api/v1/buzz/posts")
    suspend fun createBuzzPost(
        @Header("Authorization") bearer: String,
        @Part("text") text: RequestBody,
        @Part("campus") campus: RequestBody,
        @Part("category") category: RequestBody,
        @Part media: MultipartBody.Part? = null
    ): Response<BuzzPostDto>

    @POST("api/v1/buzz/posts/{postId}/like")
    suspend fun toggleBuzzLike(
        @Header("Authorization") bearer: String,
        @Path("postId") postId: String
    ): Response<BuzzLikeResponseDto>

    @POST("api/v1/buzz/posts/{postId}/dislike")
    suspend fun toggleBuzzDislike(
        @Header("Authorization") bearer: String,
        @Path("postId") postId: String
    ): Response<BuzzLikeResponseDto>

    @POST("api/v1/buzz/posts/{postId}/report")
    suspend fun reportBuzzPost(
        @Header("Authorization") bearer: String,
        @Path("postId") postId: String,
        @Body body: ReportPostBodyDto
    ): Response<BuzzActionResponseDto>

    @POST("api/v1/buzz/follow")
    suspend fun sendFollowRequest(
        @Header("Authorization") bearer: String,
        @Body body: FollowRequestBodyDto
    ): Response<BuzzActionResponseDto>

    @GET("api/v1/buzz/requests")
    suspend fun buzzRequests(
        @Header("Authorization") bearer: String
    ): Response<List<BuzzFollowRequestDto>>

    @POST("api/v1/buzz/requests/{reqId}/respond")
    suspend fun respondFollowRequest(
        @Header("Authorization") bearer: String,
        @Path("reqId") reqId: String,
        @Body body: RespondRequestBodyDto
    ): Response<BuzzActionResponseDto>

    @POST("api/v1/maps/presence")
    suspend fun updateMapPresence(
        @Header("Authorization") bearer: String,
        @Body body: MapPresenceUpdateDto
    ): Response<Unit>

    @GET("api/v1/maps/presence")
    suspend fun getMapPresence(
        @Header("Authorization") bearer: String,
        @Query("campus") campus: String
    ): Response<List<MapPresenceBlipDto>>

    @GET("v1/profiles/check-username")
    suspend fun checkUsernameAvailable(@Query("username") username: String): UsernameCheckDto

    @PUT("v1/profiles/me")
    suspend fun updateProfile(@Body profile: UserProfileDto): UserProfileDto
}

@Serializable
data class LoginRequestDto(
    val username: String,
    val password: String,
    val campus: String? = null,
    val portal_url: String? = null
)

@Serializable
data class LoginResponseDto(
    val token: String,
    val expiresInSeconds: Int,
    val snapshot: PortalSnapshotDto
)

@Serializable
data class StudentProfileDto(
    val username: String,
    val displayName: String,
    val semesterLabel: String
)

@Serializable
data class TimetableSlotDto(
    val subjectCode: String,
    val dayOfWeek: Int,
    val startTimeMinutes: Int,
    val endTimeMinutes: Int,
    val room: String? = null
)

@Serializable
data class AttendanceSummaryDto(
    val subjectCode: String,
    val subjectName: String,
    val classesHappened: Int,
    val classesAttended: Int,
    val classesAbsent: Int,
    val percentage: Double,
    val credits: Int = 3
)

@Serializable
data class AttendanceDetailsResponseDto(
    val subjectCode: String,
    val semester: String,
    val attendanceType: String,
    val available: Boolean,
    val message: String? = null,
    val summary: AttendanceSummaryDto? = null,
    val entries: List<AttendanceDto> = emptyList()
)

@Serializable
data class PortalTableDto(
    val title: String = "",
    val headers: List<String> = emptyList(),
    val rows: List<List<String>> = emptyList()
)

@Serializable
data class PortalSectionResponseDto(
    val section: String,
    val title: String,
    val available: Boolean,
    val message: String? = null,
    val fields: List<List<String>> = emptyList(),
    val tables: List<PortalTableDto> = emptyList()
)

@Serializable
data class PortalSnapshotDto(
    val syncedAtIso: String,
    val source: String,
    val campus: String = "",
    val semester: String = "1",
    val attendanceType: String = "Regular",
    val student: StudentProfileDto,
    val subjects: List<SubjectDto>,
    val attendance: List<AttendanceDto>,
    val attendanceSummary: List<AttendanceSummaryDto> = emptyList(),
    val marks: List<MarkDto>,
    val timetable: List<TimetableSlotDto> = emptyList(),
    val attendanceAvailable: Boolean = true,
    val marksAvailable: Boolean = true,
    val timetableAvailable: Boolean = true,
    val availabilityNotes: List<String> = emptyList()
)

@Serializable
data class UsernameCheckDto(
    val username: String,
    val available: Boolean
)

@Serializable
data class UserProfileDto(
    val id: String,
    val username: String,
    val displayName: String,
    val semesterLabel: String,
    val avatarUrl: String? = null
)

@Serializable
data class SubjectDto(
    val code: String,
    val name: String,
    val credits: Int,
    val faculty: String,
    val room: String
)

@Serializable
data class AttendanceDto(
    val subjectCode: String,
    val dateIso: String,
    val status: String,
    val slotLabel: String = ""
)

@Serializable
data class MarkDto(
    val subjectCode: String,
    val title: String,
    val type: String,
    val obtained: Double,
    val maxMarks: Double,
    val weightage: Double,
    val dateIso: String
)

@Serializable
data class BuzzProfileDto(
    val username: String = "",
    val kkId: String = "",
    val displayName: String = "",
    val campus: String = "",
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val pendingRequestsCount: Int = 0
)

@Serializable
data class BuzzPostDto(
    val id: String,
    val authorKkId: String,
    val authorName: String,
    val campus: String,
    val category: String = "General",
    val text: String,
    val mediaType: String = "NONE",
    val mediaUrl: String? = null,
    val likesCount: Int = 0,
    val dislikesCount: Int = 0,
    val likedByMe: Boolean = false,
    val dislikedByMe: Boolean = false,
    val isFollowingAuthor: Boolean = false,
    val isMine: Boolean = false,
    val createdAtIso: String = ""
)

@Serializable
data class BuzzLikeResponseDto(
    val postId: String,
    val likedByMe: Boolean,
    val dislikedByMe: Boolean = false,
    val likesCount: Int,
    val dislikesCount: Int = 0
)

@Serializable
data class ReportPostBodyDto(
    val reason: String,
    val details: String = ""
)

@Serializable
data class FollowRequestBodyDto(val targetKkId: String)

@Serializable
data class RespondRequestBodyDto(val accept: Boolean)

@Serializable
data class BuzzActionResponseDto(
    val ok: Boolean = false,
    val status: String = "",
    val message: String = ""
)

@Serializable
data class BuzzFollowRequestDto(
    val id: String,
    val fromKkId: String,
    val fromDisplayName: String,
    val campus: String,
    val createdAtIso: String = ""
)

@Serializable
data class MapPresenceUpdateDto(
    val campus: String,
    val visible: Boolean,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.5f
)

@Serializable
data class MapPresenceBlipDto(
    val id: String,
    val xFraction: Float,
    val yFraction: Float
)

