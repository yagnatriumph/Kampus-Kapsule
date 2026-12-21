package com.campusweb.app.ui.buzz

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusweb.app.data.remote.BuzzFollowRequestDto
import com.campusweb.app.data.remote.BuzzPostDto
import com.campusweb.app.data.remote.BuzzProfileDto
import com.campusweb.app.data.security.SecureSessionStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

val BUZZ_CATEGORIES = listOf("General", "Academics", "Events", "Sports", "Memes", "Lost & Found")

data class BuzzUiState(
    val myProfile: BuzzProfileDto = BuzzProfileDto(),
    val homeCampus: String = "Amaravati",
    val activeScope: String = "campus", // "campus" | "following"
    val selectedCampus: String = "Amaravati",
    val selectedCategoryFilter: String = "All",
    val selectedSort: String = "newest", // "newest" | "top" | "category"
    val draftCategory: String = "General",
    val posts: List<BuzzPostDto> = emptyList(),
    val pendingRequests: List<BuzzFollowRequestDto> = emptyList(),
    val draftText: String = "",
    val selectedMediaUri: Uri? = null,
    val selectedMediaLabel: String? = null,
    val isLoading: Boolean = false,
    val isPosting: Boolean = false,
    val statusMessage: String? = null,
    val backendBaseUrl: String = ""
) {
    val canPostToSelectedCampus: Boolean
        get() = activeScope == "following" || selectedCampus.equals(homeCampus, ignoreCase = true)
}

@HiltViewModel
class BuzzViewModel @Inject constructor(
    private val buzzRepository: BuzzRepository,
    sessionStore: SecureSessionStore
) : ViewModel() {

    private val initialHome = sessionStore.sessionState.value.selectedCampus.ifBlank { "Amaravati" }
    private val _uiState = MutableStateFlow(
        BuzzUiState(
            homeCampus = initialHome,
            selectedCampus = initialHome,
            backendBaseUrl = buzzRepository.backendBaseUrl
        )
    )
    val uiState: StateFlow<BuzzUiState> = _uiState.asStateFlow()

    init {
        refreshAll()
    }

    fun refreshAll() {
        _uiState.update { it.copy(isLoading = true, statusMessage = null, backendBaseUrl = buzzRepository.backendBaseUrl) }
        viewModelScope.launch {
            val profile = buzzRepository.getMyProfile()
            val requests = buzzRepository.listIncomingRequests()
            val current = _uiState.value
            val resolvedHome = profile?.campus?.ifBlank { current.homeCampus } ?: current.homeCampus
            val viewingCampus = current.selectedCampus.ifBlank { resolvedHome }
            val postsResult = buzzRepository.listPosts(
                scope = current.activeScope,
                campus = viewingCampus,
                category = current.selectedCategoryFilter,
                sort = current.selectedSort
            )
            _uiState.update { state ->
                state.copy(
                    myProfile = profile ?: state.myProfile,
                    homeCampus = resolvedHome,
                    selectedCampus = viewingCampus,
                    pendingRequests = requests,
                    posts = postsResult.getOrDefault(emptyList()),
                    isLoading = false,
                    statusMessage = postsResult.exceptionOrNull()?.message
                )
            }
        }
    }

    fun selectScope(scope: String) {
        if (_uiState.value.activeScope == scope) return
        _uiState.update { it.copy(activeScope = scope) }
        refreshAll()
    }

    fun selectCampusFilter(campus: String) {
        _uiState.update { it.copy(selectedCampus = campus) }
        refreshAll()
    }

    fun onCategoryFilterChange(category: String) {
        if (_uiState.value.selectedCategoryFilter == category) return
        _uiState.update { it.copy(selectedCategoryFilter = category) }
        refreshAll()
    }

    fun onSortChange(sort: String) {
        if (_uiState.value.selectedSort == sort) return
        _uiState.update { it.copy(selectedSort = sort) }
        refreshAll()
    }

    fun onDraftCategoryChange(category: String) {
        _uiState.update { it.copy(draftCategory = category) }
    }

    fun onDraftTextChange(value: String) {
        _uiState.update { it.copy(draftText = value) }
    }

    fun onMediaSelected(uri: Uri?, label: String?) {
        _uiState.update { it.copy(selectedMediaUri = uri, selectedMediaLabel = label) }
    }

    fun submitPost() {
        val s = _uiState.value
        if (s.isPosting) return
        if (!s.canPostToSelectedCampus) {
            _uiState.update {
                it.copy(
                    statusMessage = "You can only post to your home campus (${s.homeCampus}). " +
                        "You can still view, like, dislike, and report here."
                )
            }
            return
        }
        if (s.draftText.isBlank() && s.selectedMediaUri == null) {
            _uiState.update { it.copy(statusMessage = "Write something or attach an image/video first.") }
            return
        }
        _uiState.update { it.copy(isPosting = true, statusMessage = null) }
        viewModelScope.launch {
            val result = buzzRepository.createPost(
                text = s.draftText,
                campus = s.homeCampus,
                category = s.draftCategory,
                mediaUri = s.selectedMediaUri
            )
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        draftText = "",
                        selectedMediaUri = null,
                        selectedMediaLabel = null,
                        isPosting = false,
                        statusMessage = "Posted to ${s.homeCampus} · ${s.draftCategory}!"
                    )
                }
                refreshAll()
            }.onFailure { err ->
                _uiState.update { it.copy(isPosting = false, statusMessage = err.message ?: "Post failed.") }
            }
        }
    }

    fun toggleLike(postId: String) {
        viewModelScope.launch {
            val updated = buzzRepository.toggleLike(postId) ?: return@launch
            _uiState.update { state ->
                state.copy(
                    posts = state.posts.map { p ->
                        if (p.id == postId) p.copy(
                            likedByMe = updated.likedByMe,
                            dislikedByMe = updated.dislikedByMe,
                            likesCount = updated.likesCount,
                            dislikesCount = updated.dislikesCount
                        ) else p
                    }
                )
            }
        }
    }

    fun toggleDislike(postId: String) {
        viewModelScope.launch {
            val updated = buzzRepository.toggleDislike(postId) ?: return@launch
            _uiState.update { state ->
                state.copy(
                    posts = state.posts.map { p ->
                        if (p.id == postId) p.copy(
                            likedByMe = updated.likedByMe,
                            dislikedByMe = updated.dislikedByMe,
                            likesCount = updated.likesCount,
                            dislikesCount = updated.dislikesCount
                        ) else p
                    }
                )
            }
        }
    }

    fun reportPost(postId: String, reason: String, details: String = "") {
        viewModelScope.launch {
            val resp = buzzRepository.reportPost(postId, reason, details)
            _uiState.update { state ->
                val remaining = if (resp.status == "HIDDEN") {
                    state.posts.filterNot { it.id == postId }
                } else state.posts
                state.copy(
                    posts = remaining,
                    statusMessage = resp.message.ifBlank { "Report submitted for review." }
                )
            }
        }
    }

    fun sendFollowRequest(rawInput: String) {
        val kkId = QrUtils.extractKkId(rawInput)
        if (kkId.isBlank()) {
            _uiState.update { it.copy(statusMessage = "Enter a valid Kampus Kapsule ID (e.g. KK-26-483921).") }
            return
        }
        viewModelScope.launch {
            val resp = buzzRepository.sendFollowRequest(kkId)
            _uiState.update { it.copy(statusMessage = resp.message) }
        }
    }

    fun respondToRequest(requestId: String, accept: Boolean) {
        viewModelScope.launch {
            buzzRepository.respondRequest(requestId, accept)
            refreshAll()
        }
    }

    fun dismissStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
