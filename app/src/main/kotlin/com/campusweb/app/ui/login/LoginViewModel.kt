package com.campusweb.app.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusweb.app.data.remote.AmritaCampus
import com.campusweb.app.data.remote.AmritaCampuses
import com.campusweb.app.data.repository.PortalSyncer
import com.campusweb.app.data.repository.SyncResult
import com.campusweb.app.data.security.SessionState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LoginStep {
    SELECT_CAMPUS,
    CREDENTIALS
}

data class LoginUiState(
    val step: LoginStep = LoginStep.SELECT_CAMPUS,
    val selectedCampus: AmritaCampus? = null,
    val username: String = "",
    val password: String = "",
    val backendUrl: String = SessionState.DEFAULT_BACKEND_URL,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val portalSyncRepository: PortalSyncer
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        portalSyncRepository.sessionState.value.let { session ->
            val savedCampus = AmritaCampuses.findByName(session.selectedCampus)
            LoginUiState(
                step = LoginStep.SELECT_CAMPUS,
                selectedCampus = savedCampus,
                username = session.username,
                backendUrl = session.backendBaseUrl.ifBlank { SessionState.DEFAULT_BACKEND_URL }
            )
        }
    )
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun selectCampus(campus: AmritaCampus) {
        _uiState.update { it.copy(selectedCampus = campus, errorMessage = null) }
    }

    fun continueToCredentials() {
        if (_uiState.value.selectedCampus == null) {
            _uiState.update { it.copy(errorMessage = "Please choose your campus to continue.") }
            return
        }
        _uiState.update { it.copy(step = LoginStep.CREDENTIALS, errorMessage = null) }
    }

    fun backToCampusSelection() {
        _uiState.update { it.copy(step = LoginStep.SELECT_CAMPUS, errorMessage = null) }
    }

    fun onUsernameChange(value: String) {
        _uiState.update { it.copy(username = value, errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun onBackendUrlChange(value: String) {
        _uiState.update { it.copy(backendUrl = value, errorMessage = null) }
    }

    fun signIn() {
        val current = _uiState.value
        if (current.isLoading) return
        val campus = current.selectedCampus
        if (campus == null) {
            _uiState.update {
                it.copy(step = LoginStep.SELECT_CAMPUS, errorMessage = "Select your campus first.")
            }
            return
        }
        if (current.username.isBlank() || current.password.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Enter both your AUMS username and password.") }
            return
        }

        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            when (
                val result = portalSyncRepository.login(
                    username = current.username,
                    password = current.password,
                    campus = campus.name,
                    backendUrl = current.backendUrl,
                    portalUrl = campus.loginUrl
                )
            ) {
                is SyncResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, password = "", errorMessage = null) }
                }
                is SyncResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }
}
