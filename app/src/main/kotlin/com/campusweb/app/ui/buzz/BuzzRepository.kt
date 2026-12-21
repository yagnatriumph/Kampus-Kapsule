package com.campusweb.app.ui.buzz

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import com.campusweb.app.data.remote.BuzzActionResponseDto
import com.campusweb.app.data.remote.BuzzFollowRequestDto
import com.campusweb.app.data.remote.BuzzLikeResponseDto
import com.campusweb.app.data.remote.BuzzPostDto
import com.campusweb.app.data.remote.BuzzProfileDto
import com.campusweb.app.data.remote.CampusPortalApi
import com.campusweb.app.data.remote.FollowRequestBodyDto
import com.campusweb.app.data.remote.ReportPostBodyDto
import com.campusweb.app.data.remote.RespondRequestBodyDto
import com.campusweb.app.data.security.SecureSessionStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BuzzRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessionStore: SecureSessionStore,
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    val backendBaseUrl: String
        get() = sessionStore.sessionState.value.backendBaseUrl.trimEnd('/')

    private fun apiAndBearer(): Pair<CampusPortalApi, String>? {
        val session = sessionStore.sessionState.value
        val token = sessionStore.getToken() ?: return null
        val safeUrl = session.backendBaseUrl.trim().let { if (it.endsWith("/")) it else "$it/" }
        val api = Retrofit.Builder()
            .baseUrl(safeUrl)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(CampusPortalApi::class.java)
        return api to "Bearer $token"
    }

    suspend fun getMyProfile(): BuzzProfileDto? {
        val (api, bearer) = apiAndBearer() ?: return null
        return runCatching {
            val r = api.buzzMe(bearer)
            if (r.isSuccessful) r.body() else null
        }.getOrNull()
    }

    suspend fun listPosts(
        scope: String,
        campus: String?,
        category: String? = null,
        sort: String = "newest"
    ): Result<List<BuzzPostDto>> {
        val (api, bearer) = apiAndBearer() ?: return Result.failure(Exception("Sign in first."))
        return runCatching {
            val cleanCategory = category?.takeIf { it.isNotBlank() && !it.equals("All", ignoreCase = true) }
            val r = api.buzzPosts(bearer, scope, campus, cleanCategory, sort)
            if (r.isSuccessful && r.body() != null) r.body()!!
            else error("Could not load Buzz feed (HTTP ${r.code()}).")
        }
    }

    suspend fun createPost(
        text: String,
        campus: String,
        category: String,
        mediaUri: Uri?
    ): Result<BuzzPostDto> {
        val (api, bearer) = apiAndBearer() ?: return Result.failure(Exception("Sign in first."))
        return runCatching {
            val textBody = text.toRequestBody("text/plain".toMediaType())
            val campusBody = campus.toRequestBody("text/plain".toMediaType())
            val categoryBody = category.toRequestBody("text/plain".toMediaType())
            val mediaPart = mediaUri?.let { uri ->
                val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: if (mime.startsWith("video")) "mp4" else "jpg"
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Could not read selected media.")
                val reqBody = bytes.toRequestBody(mime.toMediaTypeOrNull())
                MultipartBody.Part.createFormData("media", "upload.$ext", reqBody)
            }
            val r = api.createBuzzPost(bearer, textBody, campusBody, categoryBody, mediaPart)
            if (r.isSuccessful && r.body() != null) r.body()!!
            else {
                val errText = r.errorBody()?.string().orEmpty()
                val detailMsg = runCatching {
                    json.parseToJsonElement(errText)
                        .jsonObject["detail"]
                        ?.jsonObject?.get("message")
                        ?.jsonPrimitive?.content
                }.getOrNull()
                error(detailMsg ?: "Post failed (HTTP ${r.code()}).")
            }
        }
    }

    suspend fun toggleLike(postId: String): BuzzLikeResponseDto? {
        val (api, bearer) = apiAndBearer() ?: return null
        return runCatching {
            val r = api.toggleBuzzLike(bearer, postId)
            if (r.isSuccessful) r.body() else null
        }.getOrNull()
    }

    suspend fun toggleDislike(postId: String): BuzzLikeResponseDto? {
        val (api, bearer) = apiAndBearer() ?: return null
        return runCatching {
            val r = api.toggleBuzzDislike(bearer, postId)
            if (r.isSuccessful) r.body() else null
        }.getOrNull()
    }

    suspend fun reportPost(postId: String, reason: String, details: String = ""): BuzzActionResponseDto {
        val (api, bearer) = apiAndBearer() ?: return BuzzActionResponseDto(false, "", "Sign in first.")
        return runCatching {
            val r = api.reportBuzzPost(bearer, postId, ReportPostBodyDto(reason, details))
            r.body() ?: BuzzActionResponseDto(false, "", "Report failed (HTTP ${r.code()}).")
        }.getOrElse {
            BuzzActionResponseDto(false, "", "Could not reach backend.")
        }
    }

    suspend fun sendFollowRequest(targetKkId: String): BuzzActionResponseDto {
        val (api, bearer) = apiAndBearer() ?: return BuzzActionResponseDto(false, "", "Sign in first.")
        return runCatching {
            val r = api.sendFollowRequest(bearer, FollowRequestBodyDto(targetKkId))
            r.body() ?: BuzzActionResponseDto(false, "", "Request failed (HTTP ${r.code()}).")
        }.getOrElse {
            BuzzActionResponseDto(false, "", "Could not reach backend.")
        }
    }

    suspend fun listIncomingRequests(): List<BuzzFollowRequestDto> {
        val (api, bearer) = apiAndBearer() ?: return emptyList()
        return runCatching {
            val r = api.buzzRequests(bearer)
            if (r.isSuccessful) r.body().orEmpty() else emptyList()
        }.getOrDefault(emptyList())
    }

    suspend fun respondRequest(reqId: String, accept: Boolean): BuzzActionResponseDto? {
        val (api, bearer) = apiAndBearer() ?: return null
        return runCatching {
            val r = api.respondFollowRequest(bearer, reqId, RespondRequestBodyDto(accept))
            if (r.isSuccessful) r.body() else null
        }.getOrNull()
    }
}
