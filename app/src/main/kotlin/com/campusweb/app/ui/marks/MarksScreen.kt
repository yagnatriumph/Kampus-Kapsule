package com.campusweb.app.ui.marks

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.campusweb.app.R
import com.campusweb.app.domain.model.Subject
import com.campusweb.app.domain.model.SubjectMarksSummary
import com.campusweb.app.ui.components.BubblyCard
import com.campusweb.app.ui.components.BubblyIconButton
import com.campusweb.app.ui.components.BubblyMarksBar
import com.campusweb.app.ui.components.EmptyStateCard
import com.campusweb.app.ui.components.MidnightEyebrow
import com.campusweb.app.ui.components.MidnightHeroCard
import com.campusweb.app.ui.components.MidnightPill
import com.campusweb.app.ui.components.formatPercent
import com.campusweb.app.ui.theme.ArcaneViolet
import com.campusweb.app.ui.theme.MidnightHeroBorder
import com.campusweb.app.ui.theme.MidnightMuted
import com.campusweb.app.ui.theme.MidnightPink
import com.campusweb.app.ui.theme.MidnightWhite
import com.campusweb.app.ui.theme.RetroEmerald
import com.campusweb.app.ui.theme.RetroGold
import com.campusweb.app.ui.theme.RetroPanelHigh
import com.campusweb.app.ui.theme.RetroSageGray
import java.util.Locale

@Composable
fun MarksScreen(
    modifier: Modifier = Modifier,
    viewModel: MarksViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activeAnalytics = state.simulatedAnalytics ?: state.analytics

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header matching kampus_kapsule_latest_attendance_ui.md (no mascot/gem)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    MidnightEyebrow("ACADEMIC PERFORMANCE")
                    Text(
                        text = "Marks",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MidnightWhite
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (state.isSyncing) {
                        CircularProgressIndicator(
                            color = RetroEmerald,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp).padding(4.dp)
                        )
                    } else {
                        BubblyIconButton(
                            icon = Icons.Rounded.Sync,
                            contentDescription = "Sync from Student Portal",
                            onClick = viewModel::syncFromPortal
                        )
                    }
                    BubblyIconButton(
                        icon = Icons.Rounded.Tune,
                        contentDescription = "Simulate marks",
                        active = state.simulator.isOpen || state.simulator.isApplied,
                        onClick = viewModel::toggleSimulator
                    )
                }
            }
        }

        // Portal sync notice
        state.portalStatusMessage?.let { msg ->
            item {
                BubblyCard(borderColor = RetroGold, backgroundColor = RetroPanelHigh) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = viewModel::dismissPortalStatus) { Text("OK", color = RetroEmerald) }
                    }
                }
            }
        }

        // Active simulation banner
        if (state.simulator.isApplied) {
            item {
                BubblyCard(borderColor = RetroGold, backgroundColor = RetroPanelHigh) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Simulation Active",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = RetroGold
                            )
                            Text(
                                text = "${formatPercent(state.analytics.overallPercent)} → ${formatPercent(activeAnalytics.overallPercent)} · ${state.simulator.appliedScores.size} mark(s) adjusted",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        TextButton(onClick = viewModel::clearSimulation) { Text("Clear", color = RetroEmerald) }
                    }
                }
            }
        }

        // Split frosted summary card matching Screenshot 3: Published marks | SGPA estimate
        item {
            BubblyCard(borderColor = RetroEmerald) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp, horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.simulator.isApplied) "Simulated marks" else "Published marks",
                            style = MaterialTheme.typography.bodySmall,
                            color = RetroSageGray
                        )
                        Text(
                            text = formatPercent(activeAnalytics.overallPercent),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.simulator.isApplied) "Simulated SGPA" else "SGPA estimate",
                            style = MaterialTheme.typography.bodySmall,
                            color = RetroSageGray
                        )
                        Text(
                            text = String.format(Locale.US, "%.2f", activeAnalytics.estimatedGpa),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = RetroEmerald
                        )
                    }
                }
            }
        }

        // Expandable Marks Simulator Card (toggled by Tune icon, with Apply & Clear)
        if (state.simulator.isOpen) {
            item {
                MarksSimulatorCard(
                    summaries = state.analytics.subjectSummaries,
                    simulator = state.simulator,
                    onUpdateDraft = viewModel::updateDraftScore,
                    onApply = viewModel::applySimulation,
                    onClear = viewModel::clearSimulation
                )
            }
        }

        // Target Score Calculator (Credits / Internals / Marks / Goal)
        if (state.subjects.isNotEmpty()) {
            item {
                TargetScoreCard(
                    subjects = state.subjects,
                    subjectSummaries = activeAnalytics.subjectSummaries,
                    resultMessage = state.targetResult?.message,
                    onCalculate = viewModel::computeGoal
                )
            }
        }

        // Results header matching Screenshot 3
        item {
            Column {
                Text(
                    text = "Results",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${activeAnalytics.publishedCount} published · ${formatScore(activeAnalytics.totalObtained)} / ${formatScore(activeAnalytics.totalMaxMarks)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = RetroSageGray
                )
            }
        }

        if (activeAnalytics.subjectSummaries.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Marks data is unavailable",
                    subtitle = "No internal marks were returned by your AUMS portal. Tap the sync icon above to retry."
                )
            }
        } else {
            items(activeAnalytics.subjectSummaries, key = { it.subject.id }) { summary ->
                val liveSummary = state.analytics.subjectSummaries.firstOrNull { it.subject.id == summary.subject.id }
                val isSubjectSimulated = state.simulator.isApplied &&
                    liveSummary != null &&
                    liveSummary.totalObtained != summary.totalObtained

                BubblyCard(borderColor = if (isSubjectSimulated) RetroGold else RetroEmerald) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = summary.subject.name.uppercase(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.6.sp
                                )
                                Text(
                                    text = "${summary.subject.code} · ${summary.subject.credits} cr · ${summary.gradeLetter}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RetroSageGray
                                )
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                val scoreLabel = if (isSubjectSimulated) {
                                    "${formatScore(liveSummary.totalObtained)} → ${formatScore(summary.totalObtained)} / ${formatScore(summary.totalMaxMarks)}"
                                } else {
                                    "${formatScore(summary.totalObtained)} / ${formatScore(summary.totalMaxMarks)}"
                                }
                                MidnightPill(summary.gradeLetter)
                                Text(
                                    text = scoreLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSubjectSimulated) RetroGold else MidnightWhite
                                )
                            }
                        }
                        summary.assessments.forEach { entry ->
                            val isOverridden = state.simulator.isApplied && entry.id in state.simulator.appliedScores
                            val entryPct = if (entry.maxMarks <= 0.0) 0.0 else (entry.obtained / entry.maxMarks) * 100.0
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = RetroSageGray,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${formatScore(entry.obtained)} / ${formatScore(entry.maxMarks)}${if (isOverridden) " · Sim" else ""}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isOverridden) RetroGold else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                BubblyMarksBar(percentage = entryPct, height = 8.dp)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun MarksSimulatorCard(
    summaries: List<SubjectMarksSummary>,
    simulator: MarksSimulatorState,
    onUpdateDraft: (Long, Double, Double?) -> Unit,
    onApply: () -> Unit,
    onClear: () -> Unit
) {
    BubblyCard(borderColor = RetroGold, backgroundColor = RetroPanelHigh) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Marks Foresight Simulator",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = RetroGold
                )
                Text(
                    text = "Adjust any score below and tap Apply to preview your Marks % & SGPA. Live portal marks stay untouched.",
                    style = MaterialTheme.typography.bodySmall,
                    color = RetroSageGray
                )
            }

            summaries.forEach { summary ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${summary.subject.code} · ${summary.subject.name}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    summary.assessments.forEach { entry ->
                        var text by remember(entry.id, simulator.draftScores.isEmpty()) {
                            val initial = simulator.draftScores[entry.id] ?: entry.obtained
                            mutableStateOf(formatScore(initial))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                Text("Portal: ${formatScore(entry.obtained)} / ${formatScore(entry.maxMarks)}", style = MaterialTheme.typography.labelSmall, color = RetroSageGray)
                            }
                            OutlinedTextField(
                                value = text,
                                onValueChange = { raw ->
                                    text = raw
                                    val parsed = raw.toDoubleOrNull()
                                    if (parsed == null || parsed == entry.obtained) {
                                        onUpdateDraft(entry.id, entry.maxMarks, null)
                                    } else {
                                        onUpdateDraft(entry.id, entry.maxMarks, parsed)
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                suffix = { Text("/${formatScore(entry.maxMarks)}") },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.width(128.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onClear,
                    enabled = simulator.draftScores.isNotEmpty() || simulator.isApplied,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) { Text("Clear") }
                Button(
                    onClick = onApply,
                    enabled = simulator.draftScores.isNotEmpty() && simulator.hasPendingChanges,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) { Text("Apply", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

private fun formatScore(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString()
    else String.format(Locale.US, "%.1f", value)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TargetScoreCard(
    subjects: List<Subject>,
    subjectSummaries: List<SubjectMarksSummary>,
    resultMessage: String?,
    onCalculate: (Long, Int, Double, Double, Double) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var selectedSubject by remember(subjects) { mutableStateOf(subjects.first()) }

    val selectedSummary = subjectSummaries.firstOrNull { it.subject.id == selectedSubject.id }
    val defaultInternals = selectedSummary?.totalObtained ?: 0.0
    val internalsMax = selectedSummary?.totalMaxMarks ?: 0.0
    val defaultExamMax = (100.0 - internalsMax).coerceAtLeast(50.0)

    var creditsText by remember(selectedSubject) { mutableStateOf(selectedSubject.credits.toString()) }
    var internalsText by remember(selectedSubject, defaultInternals) { mutableStateOf(formatScore(defaultInternals)) }
    var marksText by remember(selectedSubject, internalsMax) { mutableStateOf(formatScore(defaultExamMax)) }
    var goalText by remember { mutableStateOf("85") }

    BubblyCard(borderColor = RetroEmerald, backgroundColor = RetroPanelHigh) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Target Score Calculator",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = RetroGold
            )
            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                OutlinedTextField(
                    value = "${selectedSubject.code} · ${selectedSubject.name}",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Subject") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    subjects.forEach { subject ->
                        DropdownMenuItem(
                            text = { Text("${subject.code} · ${subject.name}") },
                            onClick = { selectedSubject = subject; expanded = false }
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = creditsText,
                    onValueChange = { creditsText = it.filter(Char::isDigit) },
                    label = { Text("Credits") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = internalsText,
                    onValueChange = { internalsText = it },
                    label = { Text("Internals") },
                    supportingText = { if (internalsMax > 0.0) Text("out of ${formatScore(internalsMax)}") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = marksText,
                    onValueChange = { marksText = it },
                    label = { Text("Marks") },
                    supportingText = { Text("Exam max") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { goalText = it },
                    label = { Text("Goal") },
                    supportingText = {
                        val total = internalsMax + (marksText.toDoubleOrNull() ?: defaultExamMax)
                        Text("out of ${formatScore(total)}")
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Button(
                onClick = {
                    onCalculate(
                        selectedSubject.id,
                        creditsText.toIntOrNull() ?: selectedSubject.credits,
                        internalsText.toDoubleOrNull() ?: defaultInternals,
                        marksText.toDoubleOrNull() ?: defaultExamMax,
                        goalText.toDoubleOrNull() ?: 85.0
                    )
                },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Calculate Required Marks", fontWeight = FontWeight.Bold) }
            resultMessage?.let {
                Text(text = it, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = RetroEmerald)
            }
        }
    }
}
