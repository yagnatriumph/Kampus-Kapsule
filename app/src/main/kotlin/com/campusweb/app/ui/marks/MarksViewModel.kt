package com.campusweb.app.ui.marks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusweb.app.data.repository.CampusRepository
import com.campusweb.app.data.repository.PortalSyncer
import com.campusweb.app.data.repository.SyncResult
import com.campusweb.app.domain.model.MarksAnalytics
import com.campusweb.app.domain.model.Subject
import com.campusweb.app.domain.model.TargetScoreResult
import com.campusweb.app.domain.usecase.CalculateMarksAnalyticsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MarksSimulatorState(
    val isOpen: Boolean = false,
    /** Draft simulated scores keyed by MarkEntry.id (never persisted to Room). */
    val draftScores: Map<Long, Double> = emptyMap(),
    /** Applied simulated scores actively reflected in displayed analytics. */
    val appliedScores: Map<Long, Double> = emptyMap()
) {
    val isApplied: Boolean get() = appliedScores.isNotEmpty()
    val hasPendingChanges: Boolean get() = draftScores != appliedScores
    val editedCount: Int get() = draftScores.size
}

data class MarksUiState(
    val subjects: List<Subject> = emptyList(),
    /** Live marks analytics from student portal (local Room cache). */
    val analytics: MarksAnalytics = emptyAnalytics(),
    /** Projected analytics when simulation is applied; null otherwise. */
    val simulatedAnalytics: MarksAnalytics? = null,
    val simulator: MarksSimulatorState = MarksSimulatorState(),
    val targetResult: TargetScoreResult? = null,
    val isSyncing: Boolean = false,
    val portalStatusMessage: String? = null
)

private fun emptyAnalytics() = MarksAnalytics(
    overallPercent = 0.0,
    totalObtained = 0.0,
    totalMaxMarks = 0.0,
    estimatedGpa = 0.0,
    totalCredits = 0,
    publishedCount = 0,
    subjectSummaries = emptyList(),
    trendPoints = emptyList()
)

@HiltViewModel
class MarksViewModel @Inject constructor(
    campusRepository: CampusRepository,
    private val portalSyncRepository: PortalSyncer,
    private val calculateMarksAnalytics: CalculateMarksAnalyticsUseCase
) : ViewModel() {

    private val simulator = MutableStateFlow(MarksSimulatorState())
    private val targetResult = MutableStateFlow<TargetScoreResult?>(null)
    private val isSyncing = MutableStateFlow(false)
    private val portalStatusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<MarksUiState> = combine(
        campusRepository.subjects,
        campusRepository.marks,
        combine(simulator, targetResult, isSyncing, portalStatusMessage) { sim, target, syncing, status ->
            listOf<Any?>(sim, target, syncing, status)
        }
    ) { subjects, marks, extras ->
        val sim = extras[0] as MarksSimulatorState
        val target = extras[1] as TargetScoreResult?
        val syncing = extras[2] as Boolean
        val status = extras[3] as String?
        val baseAnalytics = calculateMarksAnalytics(subjects, marks)
        val simAnalytics = if (sim.isApplied) {
            val overriddenMarks = marks.map { entry ->
                val overrideScore = sim.appliedScores[entry.id]
                if (overrideScore != null) {
                    entry.copy(obtained = overrideScore.coerceIn(0.0, entry.maxMarks))
                } else {
                    entry
                }
            }
            calculateMarksAnalytics(subjects, overriddenMarks)
        } else {
            null
        }

        MarksUiState(
            subjects = subjects,
            analytics = baseAnalytics,
            simulatedAnalytics = simAnalytics,
            simulator = sim,
            targetResult = target,
            isSyncing = syncing,
            portalStatusMessage = status
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MarksUiState()
    )

    fun toggleSimulator() {
        simulator.update { it.copy(isOpen = !it.isOpen) }
    }

    /** Updates a draft simulated score for an assessment without affecting live portal data. */
    fun updateDraftScore(markId: Long, maxMarks: Double, newScore: Double?) {
        simulator.update { state ->
            val updated = state.draftScores.toMutableMap()
            if (newScore == null) {
                updated.remove(markId)
            } else {
                updated[markId] = newScore.coerceIn(0.0, maxMarks)
            }
            state.copy(draftScores = updated)
        }
    }

    /** Explicitly applies drafted simulated marks to preview projected Marks % and SGPA. */
    fun applySimulation() {
        simulator.update { it.copy(appliedScores = it.draftScores.toMap()) }
    }

    /** Clears all drafted and applied simulated marks, returning to student portal values. */
    fun clearSimulation() {
        simulator.update { it.copy(draftScores = emptyMap(), appliedScores = emptyMap()) }
    }

    /** Refreshes attendance & marks from the backend using the saved encrypted session/credentials. */
    fun syncFromPortal() {
        if (isSyncing.value) return
        isSyncing.value = true
        portalStatusMessage.value = null
        viewModelScope.launch {
            when (val result = portalSyncRepository.refresh()) {
                is SyncResult.Success -> {
                    portalStatusMessage.value = result.message
                }
                is SyncResult.Error -> {
                    portalStatusMessage.value = result.message
                    if (result.requiresRelogin) {
                        portalSyncRepository.logout()
                    }
                }
            }
            isSyncing.value = false
        }
    }

    fun dismissPortalStatus() {
        portalStatusMessage.value = null
    }

    fun computeGoal(
        subjectId: Long,
        credits: Int,
        internalsObtained: Double,
        examMarks: Double,
        goalTotal: Double
    ) {
        val active = uiState.value.simulatedAnalytics ?: uiState.value.analytics
        val summary = active.subjectSummaries.firstOrNull { it.subject.id == subjectId }
        val internalsMax = summary?.totalMaxMarks ?: 0.0
        targetResult.value = calculateMarksAnalytics.calculateGoal(
            credits = credits,
            internalsObtained = internalsObtained,
            internalsMax = internalsMax,
            examMarks = examMarks,
            goalTotal = goalTotal
        )
    }
}
