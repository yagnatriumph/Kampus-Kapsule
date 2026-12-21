package com.campusweb.app.ui.attendance

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.campusweb.app.R
import com.campusweb.app.domain.model.Holiday
import com.campusweb.app.domain.model.PlannedDayStatus
import com.campusweb.app.ui.components.AttendanceProgressRing
import com.campusweb.app.ui.components.BubblyCard
import com.campusweb.app.ui.components.BubblyIconButton
import com.campusweb.app.ui.components.BubblyMarksBar
import com.campusweb.app.ui.components.BubblyToggleChip
import com.campusweb.app.ui.components.EmptyStateCard
import com.campusweb.app.ui.components.MidnightEyebrow
import com.campusweb.app.ui.components.MidnightHeroCard
import com.campusweb.app.ui.components.MidnightPill
import com.campusweb.app.ui.components.ThresholdProgressBar
import com.campusweb.app.ui.components.formatPercent
import com.campusweb.app.ui.components.marginHeadline
import com.campusweb.app.ui.components.riskColors
import com.campusweb.app.ui.theme.MidnightCrimson
import com.campusweb.app.ui.theme.MidnightHeroBorder
import com.campusweb.app.ui.theme.MidnightMuted
import com.campusweb.app.ui.theme.MidnightPink
import com.campusweb.app.ui.theme.MidnightRiskRed
import com.campusweb.app.ui.theme.MidnightWhite
import com.campusweb.app.ui.theme.RetroEmerald
import com.campusweb.app.ui.theme.RetroGold
import com.campusweb.app.ui.theme.RetroPanelHigh
import com.campusweb.app.ui.theme.RetroPanelTrack
import com.campusweb.app.ui.theme.RetroSageGray
import com.campusweb.app.ui.theme.StatusCritical
import com.campusweb.app.ui.theme.StatusCriticalContainer
import com.campusweb.app.ui.theme.StatusSafe
import com.campusweb.app.ui.theme.StatusSafeContainer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val monthYearFmt = DateTimeFormatter.ofPattern("MMMM yyyy")
private val weekdayLabels = listOf("S", "M", "T", "W", "T", "F", "S")

@Composable
fun AttendanceScreen(
    modifier: Modifier = Modifier,
    viewModel: AttendanceViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedMode by rememberSaveable { mutableIntStateOf(0) } // 0 = Overview, 1 = Foresight Calendar
    val activeOverall = state.projectedOverall ?: state.overallSummary

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header row matching kampus_kapsule_latest_attendance_ui.md
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    MidnightEyebrow("ACADEMIC TRACKER")
                    Text(
                        text = "Attendance",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MidnightWhite
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MidnightPill("SEMESTER ${state.selectedSemester.padStart(2, '0')}")
                    if (state.isSyncing) {
                        CircularProgressIndicator(
                            color = MidnightCrimson,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(30.dp).padding(4.dp)
                        )
                    } else {
                        BubblyIconButton(
                            icon = Icons.Rounded.Sync,
                            contentDescription = "Refresh attendance from portal",
                            size = 36.dp,
                            onClick = viewModel::refreshFromPortal
                        )
                    }
                }
            }
        }

        state.syncStatusMessage?.let { msg ->
            item {
                BubblyCard(borderColor = MidnightHeroBorder) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = viewModel::dismissSyncStatus) { Text("OK", color = MidnightPink) }
                    }
                }
            }
        }

        // 3-column summary cards matching .att-summary in .md: Overall | Present | Absent
        item {
            val absentTotal = (activeOverall.conducted - activeOverall.attended).coerceAtLeast(0)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                BubblyCard(
                    modifier = Modifier.weight(1.1f),
                    borderColor = MidnightHeroBorder
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text("OVERALL", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MidnightMuted, letterSpacing = 0.7.sp)
                        Text(
                            text = if (activeOverall.conducted == 0) "N/A" else formatPercent(activeOverall.percentage),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (activeOverall.conducted == 0) MidnightMuted else MidnightWhite
                        )
                    }
                }
                BubblyCard(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text("PRESENT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MidnightMuted, letterSpacing = 0.7.sp)
                        Text(
                            text = activeOverall.attended.toString(),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MidnightWhite
                        )
                    }
                }
                BubblyCard(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text("ABSENT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MidnightMuted, letterSpacing = 0.7.sp)
                        Text(
                            text = absentTotal.toString(),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (absentTotal > 0) MidnightRiskRed else MidnightWhite
                        )
                    }
                }
            }
        }

        // Toggle between Overview & Foresight Calendar
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BubblyToggleChip(
                    label = "Your Subjects",
                    icon = Icons.Rounded.Dashboard,
                    selected = selectedMode == 0,
                    onClick = { selectedMode = 0 }
                )
                BubblyToggleChip(
                    label = "Foresight Calendar",
                    icon = Icons.Rounded.CalendarMonth,
                    selected = selectedMode == 1,
                    onClick = { selectedMode = 1 }
                )
            }
        }

        // AUMS Exam Scores -> View Attendance Filters (Semester 1 default, Course, Regular type default)
        item {
            AttendanceFilterCard(
                selectedSemester = state.selectedSemester,
                selectedType = state.selectedAttendanceType,
                selectedCourse = state.selectedCourseFilter,
                availableCourses = state.subjectSummaries.mapNotNull { it.subject?.let { s -> s.code to s.name } },
                onSemesterChange = viewModel::setSemester,
                onTypeChange = viewModel::setAttendanceType,
                onCourseChange = viewModel::setCourseFilter
            )
        }

        if (state.calendarState.isApplied && selectedMode == 0) {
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
                                text = "${state.calendarState.appliedAttendCount} attend · ${state.calendarState.appliedMissCount} miss day(s) applied",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        TextButton(onClick = viewModel::clearForesight) {
                            Text("Clear", color = RetroEmerald)
                        }
                    }
                }
            }
        }

        if (selectedMode == 0) {
            if (state.subjectSummaries.isEmpty() || state.overallSummary.conducted == 0) {
                item {
                    EmptyStateCard(
                        title = "Attendance data is unavailable",
                        subtitle = "No attendance records were returned by your AUMS portal. Tap the refresh icon above to try again."
                    )
                }
            } else if (state.calendarState.isApplied) {
                val filtered = state.foresightResults.filter {
                    state.selectedCourseFilter == "All" || it.subject.code == state.selectedCourseFilter
                }
                items(filtered, key = { "sim_${it.subject.id}" }) { result ->
                    ReferenceSubjectAttendanceCard(
                        subjectName = result.subject.name,
                        subjectCode = result.subject.code,
                        credits = result.subject.credits,
                        present = result.projectedAttended,
                        absent = result.projectedConducted - result.projectedAttended,
                        total = result.projectedConducted,
                        percentage = result.projectedPercent,
                        thresholdPercent = state.minRequiredPercent,
                        safeMargin = result.projectedSafeMargin,
                        classesNeeded = result.projectedClassesNeeded,
                        riskLevel = result.projectedRisk,
                        onClick = { viewModel.openSubjectDetails(result.subject.code, result.subject.name) }
                    )
                }
            } else {
                val filtered = state.subjectSummaries.filter {
                    state.selectedCourseFilter == "All" || it.subject?.code == state.selectedCourseFilter
                }
                items(filtered, key = { it.subject?.id ?: -1L }) { summary ->
                    val subject = summary.subject ?: return@items
                    ReferenceSubjectAttendanceCard(
                        subjectName = subject.name,
                        subjectCode = subject.code,
                        credits = subject.credits,
                        present = summary.attended,
                        absent = summary.conducted - summary.attended,
                        total = summary.conducted,
                        percentage = summary.percentage,
                        thresholdPercent = state.minRequiredPercent,
                        safeMargin = summary.safeMargin,
                        classesNeeded = summary.classesNeeded,
                        riskLevel = summary.riskLevel,
                        onClick = { viewModel.openSubjectDetails(subject.code, subject.name) }
                    )
                }
            }
        } else {
            item {
                ForesightCalendarCard(
                    calendarState = state.calendarState,
                    holidayDates = state.holidayDates,
                    scheduledDaysOfWeek = state.scheduledDaysOfWeek,
                    onPreviousMonth = { viewModel.changeMonth(-1) },
                    onNextMonth = { viewModel.changeMonth(1) },
                    onToggleDate = viewModel::toggleDate,
                    onApply = viewModel::applyForesight,
                    onClear = viewModel::clearForesight
                )
            }

            if (state.calendarState.isApplied) {
                state.projectedOverall?.let { overall ->
                    item {
                        BubblyCard(borderColor = RetroGold, backgroundColor = RetroPanelHigh) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                AttendanceProgressRing(
                                    percentage = overall.percentage,
                                    riskLevel = overall.riskLevel,
                                    size = 78.dp
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "Projected Overall",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = RetroGold
                                    )
                                    Text(
                                        text = "${formatPercent(state.overallSummary.percentage)} → ${formatPercent(overall.percentage)} (${overall.attended}/${overall.conducted})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = marginHeadline(overall),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = RetroSageGray
                                    )
                                }
                            }
                        }
                    }
                }

                items(state.foresightResults, key = { "fore_${it.subject.id}" }) { result ->
                    ReferenceSubjectAttendanceCard(
                        subjectName = result.subject.name,
                        subjectCode = result.subject.code,
                        credits = result.subject.credits,
                        present = result.projectedAttended,
                        absent = result.projectedConducted - result.projectedAttended,
                        total = result.projectedConducted,
                        percentage = result.projectedPercent,
                        thresholdPercent = state.minRequiredPercent,
                        safeMargin = result.projectedSafeMargin,
                        classesNeeded = result.projectedClassesNeeded,
                        riskLevel = result.projectedRisk
                    )
                }
            }
        }

        // Attendance guide card matching kampus_kapsule_latest_attendance_ui.md
        item {
            BubblyCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Attendance guide", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MidnightWhite)
                    Text(
                        text = "Keep each subject at or above ${state.minRequiredPercent.toInt()}% to stay on track. Percentages are calculated from present ÷ total classes.",
                        fontSize = 12.sp,
                        color = MidnightMuted,
                        lineHeight = 17.sp
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    // Individual Per-Subject Attendance Dialog (loaded when clicking a subject card)
    if (state.detailDialogSubjectCode != null) {
        SubjectIndividualAttendanceDialog(
            subjectCode = state.detailDialogSubjectCode!!,
            subjectName = state.detailDialogSubjectName ?: state.detailDialogSubjectCode!!,
            semester = state.selectedSemester,
            attendanceType = state.selectedAttendanceType,
            isLoading = state.isLoadingDetails,
            details = state.subjectDetails,
            onDismiss = viewModel::dismissSubjectDetails
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttendanceFilterCard(
    selectedSemester: String,
    selectedType: String,
    selectedCourse: String,
    availableCourses: List<Pair<String, String>>,
    onSemesterChange: (String) -> Unit,
    onTypeChange: (String) -> Unit,
    onCourseChange: (String) -> Unit
) {
    val semesters = listOf("1", "2", "3", "4", "5", "6", "7", "8")
    val types = listOf("Regular", "Medical", "Duty", "All")
    var semExp by rememberSaveable { mutableStateOf(false) }
    var typeExp by rememberSaveable { mutableStateOf(false) }
    var courseExp by rememberSaveable { mutableStateOf(false) }

    BubblyCard(borderColor = RetroEmerald.copy(alpha = 0.5f), backgroundColor = RetroPanelHigh) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Exam Scores → View Attendance Filters",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = RetroGold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExposedDropdownMenuBox(
                    expanded = semExp,
                    onExpandedChange = { semExp = !semExp },
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = "Semester $selectedSemester",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Semester") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(semExp) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = semExp, onDismissRequest = { semExp = false }) {
                        semesters.forEach { sem ->
                            DropdownMenuItem(
                                text = { Text("Semester $sem") },
                                onClick = { onSemesterChange(sem); semExp = false }
                            )
                        }
                    }
                }
                ExposedDropdownMenuBox(
                    expanded = typeExp,
                    onExpandedChange = { typeExp = !typeExp },
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = selectedType,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(typeExp) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = typeExp, onDismissRequest = { typeExp = false }) {
                        types.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t) },
                                onClick = { onTypeChange(t); typeExp = false }
                            )
                        }
                    }
                }
            }
            if (availableCourses.isNotEmpty()) {
                ExposedDropdownMenuBox(
                    expanded = courseExp,
                    onExpandedChange = { courseExp = !courseExp }
                ) {
                    val label = if (selectedCourse == "All") {
                        "All Courses"
                    } else {
                        availableCourses.firstOrNull { it.first == selectedCourse }?.let { "${it.first} · ${it.second}" }
                            ?: selectedCourse
                    }
                    OutlinedTextField(
                        value = label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Course") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(courseExp) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = courseExp, onDismissRequest = { courseExp = false }) {
                        DropdownMenuItem(
                            text = { Text("All Courses") },
                            onClick = { onCourseChange("All"); courseExp = false }
                        )
                        availableCourses.forEach { (code, name) ->
                            DropdownMenuItem(
                                text = { Text("$code · $name") },
                                onClick = { onCourseChange(code); courseExp = false }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectIndividualAttendanceDialog(
    subjectCode: String,
    subjectName: String,
    semester: String,
    attendanceType: String,
    isLoading: Boolean,
    details: com.campusweb.app.data.remote.AttendanceDetailsResponseDto?,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RetroPanelHigh,
        shape = RoundedCornerShape(24.dp),
        title = {
            Column {
                Text(subjectCode, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = RetroGold)
                Text("$subjectName · Sem $semester · $attendanceType", style = MaterialTheme.typography.labelSmall, color = RetroSageGray)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isLoading) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(color = RetroEmerald, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.size(10.dp))
                        Text("Loading individual attendance…", color = RetroSageGray)
                    }
                } else {
                    details?.summary?.let { s ->
                        BubblyCard(borderColor = RetroEmerald) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Happened: ${s.classesHappened}", style = MaterialTheme.typography.labelMedium)
                                Text("Attended: ${s.classesAttended}", style = MaterialTheme.typography.labelMedium, color = RetroEmerald)
                                Text("${formatPercent(s.percentage)}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = RetroGold)
                            }
                        }
                    }
                    if (details == null || details.entries.isEmpty()) {
                        Text(
                            text = details?.message ?: "Individual attendance data is unavailable for this subject.",
                            style = MaterialTheme.typography.bodySmall,
                            color = RetroSageGray
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            details.entries.take(30).forEach { entry ->
                                val color = when (entry.status.uppercase()) {
                                    "PRESENT" -> StatusSafe
                                    "ABSENT" -> StatusCritical
                                    else -> RetroSageGray
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(RetroPanelTrack)
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (entry.slotLabel.isNotBlank()) "${entry.dateIso} · ${entry.slotLabel}" else entry.dateIso,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Text(
                                        text = entry.status,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = color
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = RetroEmerald, fontWeight = FontWeight.Bold) }
        }
    )
}

@Composable
private fun SummaryStatCol(
    value: String,
    label: String,
    valueColor: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = valueColor
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = RetroSageGray
        )
    }
}

/**
 * Matches Screenshot 4: Uppercase title, code + credits, big right-aligned Margin/Need number,
 * colored P / A / T count pills, right-aligned percentage, and neon bar with threshold marker.
 */
@Composable
private fun ReferenceSubjectAttendanceCard(
    subjectName: String,
    subjectCode: String,
    credits: Int,
    present: Int,
    absent: Int,
    total: Int,
    percentage: Double,
    thresholdPercent: Double,
    safeMargin: Int,
    classesNeeded: Int,
    riskLevel: com.campusweb.app.domain.model.RiskLevel,
    onClick: (() -> Unit)? = null
) {
    val pctValue = String.format(java.util.Locale.US, "%.1f", percentage)
    val onTrack = percentage >= thresholdPercent
    val noteText = if (onTrack) {
        "On track · GOOD" + if (safeMargin > 0) " · Can skip $safeMargin" else " · Right on edge"
    } else {
        "Below ${thresholdPercent.toInt()}% · Attend next $classesNeeded class(es)"
    }

    BubblyCard(
        borderColor = if (onTrack) com.campusweb.app.ui.theme.MidnightCardBorder else MidnightHeroBorder,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = subjectName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MidnightWhite
                    )
                    Text(
                        text = "$subjectCode · $credits credits",
                        fontSize = 11.sp,
                        color = MidnightMuted
                    )
                }
                Text(
                    text = buildAnnotatedString {
                        append(pctValue)
                        withStyle(SpanStyle(color = MidnightPink)) { append("%") }
                    },
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MidnightWhite
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SubjectMetaText("Present", present.toString())
                SubjectMetaText("Absent", absent.toString())
                SubjectMetaText("Total", total.toString())
            }

            BubblyMarksBar(percentage = percentage, height = 6.dp)

            Text(
                text = noteText,
                fontSize = 11.sp,
                color = if (onTrack) MidnightMuted else MidnightPink
            )
        }
    }
}

@Composable
private fun SubjectMetaText(label: String, value: String) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = MidnightMuted)) { append("$label ") }
            withStyle(SpanStyle(color = MidnightWhite, fontWeight = FontWeight.Bold)) { append(value) }
        },
        fontSize = 11.sp
    )
}

@Composable
private fun CountPill(
    prefix: String,
    value: String,
    fg: Color,
    bg: Color
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = prefix, style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.Bold)
        Text(text = value, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ForesightCalendarCard(
    calendarState: CalendarForesightState,
    holidayDates: Map<LocalDate, Holiday>,
    scheduledDaysOfWeek: Map<DayOfWeek, Int>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToggleDate: (LocalDate) -> Unit,
    onApply: () -> Unit,
    onClear: () -> Unit
) {
    val month: YearMonth = calendarState.visibleMonth
    val today = LocalDate.now()
    val firstDayOfMonth = month.atDay(1)
    val leadingBlanks = firstDayOfMonth.dayOfWeek.value % 7
    val daysInMonth = month.lengthOfMonth()
    val cells = buildList<LocalDate?> {
        repeat(leadingBlanks) { add(null) }
        for (d in 1..daysInMonth) add(month.atDay(d))
        while (size % 7 != 0) add(null)
    }

    BubblyCard(borderColor = RetroEmerald, backgroundColor = RetroPanelHigh) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPreviousMonth) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month", tint = RetroGold)
                }
                Text(
                    text = month.format(monthYearFmt),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = RetroGold
                )
                IconButton(onClick = onNextMonth) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month", tint = RetroGold)
                }
            }

            Text(
                text = "Tap class dates to cycle: Attend (emerald) → Miss (red) → Clear. Then tap Apply.",
                style = MaterialTheme.typography.bodySmall,
                color = RetroSageGray
            )

            Row(modifier = Modifier.fillMaxWidth()) {
                weekdayLabels.forEach { label ->
                    Text(
                        text = label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = RetroSageGray
                    )
                }
            }

            cells.chunked(7).forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    week.forEach { date ->
                        if (date == null) {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val plan = calendarState.draftDays[date]
                            val isHoliday = date in holidayDates
                            val hasClasses = (scheduledDaysOfWeek[date.dayOfWeek] ?: 0) > 0
                            val isToday = date == today

                            val bg = when {
                                plan == PlannedDayStatus.ATTEND -> StatusSafeContainer
                                plan == PlannedDayStatus.MISS -> StatusCriticalContainer
                                isHoliday -> RetroPanelTrack
                                else -> Color.Transparent
                            }
                            val fg = when {
                                plan == PlannedDayStatus.ATTEND -> StatusSafe
                                plan == PlannedDayStatus.MISS -> StatusCritical
                                isHoliday -> RetroSageGray
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            val borderColor = when {
                                plan == PlannedDayStatus.ATTEND -> StatusSafe
                                plan == PlannedDayStatus.MISS -> StatusCritical
                                isToday -> RetroGold
                                else -> Color.Transparent
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(bg)
                                    .then(
                                        if (borderColor != Color.Transparent) {
                                            Modifier.border(1.5.dp, borderColor, RoundedCornerShape(12.dp))
                                        } else Modifier
                                    )
                                    .clickable(enabled = !isHoliday && hasClasses) { onToggleDate(date) },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isToday || plan != null) FontWeight.Bold else FontWeight.Normal,
                                        color = if (!hasClasses && !isHoliday && plan == null) fg.copy(alpha = 0.35f) else fg
                                    )
                                    val dotColor = when {
                                        plan == PlannedDayStatus.ATTEND -> StatusSafe
                                        plan == PlannedDayStatus.MISS -> StatusCritical
                                        isHoliday -> RetroSageGray
                                        hasClasses -> RetroEmerald.copy(alpha = 0.55f)
                                        else -> Color.Transparent
                                    }
                                    if (dotColor != Color.Transparent) {
                                        Box(
                                            modifier = Modifier
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendChip(color = StatusSafe, text = "Attend (${calendarState.draftAttendCount})")
                LegendChip(color = StatusCritical, text = "Miss (${calendarState.draftMissCount})")
                LegendChip(color = RetroSageGray, text = "Holiday")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onClear,
                    enabled = calendarState.draftDays.isNotEmpty() || calendarState.isApplied,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) { Text("Clear") }
                Button(
                    onClick = onApply,
                    enabled = calendarState.draftDays.isNotEmpty() && calendarState.hasPendingChanges,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) { Text("Apply", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun LegendChip(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = RetroSageGray)
    }
}
