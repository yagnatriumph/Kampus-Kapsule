package com.campusweb.app.ui.timetable

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.campusweb.app.domain.model.AttendanceStatus
import com.campusweb.app.domain.model.AttendanceSummary
import com.campusweb.app.domain.model.Subject
import com.campusweb.app.domain.model.TimetableEntry
import com.campusweb.app.ui.components.BubblyCard
import com.campusweb.app.ui.components.BubblyToggleChip
import com.campusweb.app.ui.components.EmptyStateCard
import com.campusweb.app.ui.components.MidnightActionButton
import com.campusweb.app.ui.components.MidnightEyebrow
import com.campusweb.app.ui.components.MidnightPill
import com.campusweb.app.ui.theme.MidnightCardStart
import com.campusweb.app.ui.theme.MidnightCrimson
import com.campusweb.app.ui.theme.MidnightHeroBorder
import com.campusweb.app.ui.theme.MidnightMuted
import com.campusweb.app.ui.theme.MidnightPink
import com.campusweb.app.ui.theme.MidnightWhite
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val slotTimeFmt = DateTimeFormatter.ofPattern("hh:mm a")
private val schoolDays = listOf(
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY,
    DayOfWeek.SATURDAY
)

@Composable
fun TimetableScreen(
    modifier: Modifier = Modifier,
    viewModel: TimetableViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var reminderTarget by remember { mutableStateOf<TimetableEntry?>(null) }
    val pendingNotificationAction = remember { mutableStateOf<(() -> Unit)?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        pendingNotificationAction.value?.invoke()
        pendingNotificationAction.value = null
    }

    fun runWithNotificationPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingNotificationAction.value = action
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (state.subjects.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MidnightCrimson,
                    contentColor = MidnightWhite
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add class slot")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        MidnightEyebrow("PLAN YOUR DAY")
                        Text(
                            text = "Timetable",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MidnightWhite
                        )
                    }
                    MidnightPill("WEEKLY · REMINDERS")
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    schoolDays.forEach { day ->
                        BubblyToggleChip(
                            label = day.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                            selected = state.selectedDay == day,
                            onClick = { viewModel.selectDay(day) }
                        )
                    }
                }
            }

            if (state.entries.isEmpty()) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        title = if (state.subjects.isEmpty()) {
                            "Timetable data is unavailable"
                        } else {
                            "No classes on ${state.selectedDay.getDisplayName(TextStyle.FULL, Locale.getDefault())}"
                        },
                        subtitle = if (state.subjects.isEmpty()) {
                            "Sync your AUMS portal first to load subjects, then add weekly classes & reminders."
                        } else {
                            "Tap + to add a weekly class and set an attendance-aware reminder notification."
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.entries, key = { it.slot.id }) { entry ->
                        val summary = state.subjectSummaries[entry.subject.id]
                        val reminderMins = state.reminderMinutesBySlot[entry.slot.id]

                        BubblyCard(
                            borderColor = if (reminderMins != null) MidnightCrimson else MidnightHeroBorder,
                            cornerRadius = 18.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(4.dp)
                                            .height(52.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(MidnightCrimson)
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "${entry.subject.code} · ${entry.subject.name}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MidnightWhite
                                        )
                                        Text(
                                            text = "${entry.slot.startTime.format(slotTimeFmt)} – ${entry.slot.endTime.format(slotTimeFmt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MidnightPink,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = listOfNotNull(
                                                (entry.slot.roomOverride ?: entry.subject.room).takeIf { it.isNotBlank() },
                                                reminderMins?.let { "Alert ${it}m before" }
                                            ).joinToString(" · ").ifBlank { "Tap bell for reminder" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MidnightMuted
                                        )
                                    }
                                    IconButton(onClick = { reminderTarget = entry }) {
                                        Icon(
                                            imageVector = if (reminderMins != null) {
                                                Icons.Rounded.NotificationsActive
                                            } else {
                                                Icons.Rounded.NotificationsNone
                                            },
                                            contentDescription = "Class reminder",
                                            tint = if (reminderMins != null) MidnightPink else MidnightMuted
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteSlot(entry.slot) }) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove slot",
                                            tint = MidnightMuted
                                        )
                                    }
                                }

                                // Live attendance percentage + margin/required pill
                                if (summary != null && summary.conducted > 0) {
                                    val pctStr = String.format(Locale.US, "%.1f%%", summary.percentage)
                                    val statusText = when {
                                        summary.classesNeeded > 0 -> "Need ${summary.classesNeeded} for ${summary.minRequiredPercent.toInt()}%"
                                        summary.safeMargin > 0 -> "Margin: skip ${summary.safeMargin}"
                                        else -> "On the ${summary.minRequiredPercent.toInt()}% edge"
                                    }
                                    MidnightPill(
                                        text = "$pctStr (${summary.attended}/${summary.conducted}) · $statusText",
                                        textColor = if (summary.classesNeeded > 0) MidnightPink else MidnightWhite,
                                        bgColor = if (summary.classesNeeded > 0) Color(0x33ED2638) else Color(0x1EFFFFFF)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AttendanceStatus.entries.forEach { status ->
                                        val statusIcon = when (status) {
                                            AttendanceStatus.PRESENT -> Icons.Rounded.CheckCircle
                                            AttendanceStatus.ABSENT -> Icons.Rounded.Cancel
                                            AttendanceStatus.CANCELLED -> Icons.Rounded.PauseCircle
                                        }
                                        BubblyToggleChip(
                                            label = status.name.lowercase()
                                                .replaceFirstChar { it.uppercase() },
                                            icon = statusIcon,
                                            selected = entry.recordedStatusToday == status,
                                            onClick = {
                                                if (status != AttendanceStatus.CANCELLED) {
                                                    runWithNotificationPermission {
                                                        viewModel.markAttendance(entry, status)
                                                    }
                                                } else {
                                                    viewModel.markAttendance(entry, status)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddSlotDialog(
            subjects = state.subjects,
            defaultDay = state.selectedDay,
            onDismiss = { showAddDialog = false },
            onSave = { subjectId, day, hour, minute, duration, room, reminderMins ->
                if (reminderMins != null) {
                    runWithNotificationPermission {
                        viewModel.addSlot(subjectId, day, hour, minute, duration, room, reminderMins)
                    }
                } else {
                    viewModel.addSlot(subjectId, day, hour, minute, duration, room, null)
                }
                showAddDialog = false
            }
        )
    }

    reminderTarget?.let { entry ->
        ClassReminderDialog(
            entry = entry,
            summary = state.subjectSummaries[entry.subject.id],
            currentMinutesBefore = state.reminderMinutesBySlot[entry.slot.id],
            onDismiss = { reminderTarget = null },
            onSave = { mins ->
                if (mins != null) {
                    runWithNotificationPermission {
                        viewModel.setClassReminder(entry, mins)
                    }
                } else {
                    viewModel.setClassReminder(entry, null)
                }
                reminderTarget = null
            },
            onSendTest = { mins ->
                runWithNotificationPermission {
                    viewModel.sendPreviewNotification(entry, mins)
                }
            }
        )
    }
}

@Composable
private fun ClassReminderDialog(
    entry: TimetableEntry,
    summary: AttendanceSummary?,
    currentMinutesBefore: Int?,
    onDismiss: () -> Unit,
    onSave: (Int?) -> Unit,
    onSendTest: (Int) -> Unit
) {
    val options = listOf(null to "Off", 5 to "5m", 10 to "10m", 15 to "15m", 30 to "30m")
    var selectedMinutes by remember { mutableStateOf(currentMinutesBefore ?: 15) }
    var reminderEnabled by remember { mutableStateOf(currentMinutesBefore != null) }

    val previewLine = if (summary != null && summary.conducted > 0) {
        val pct = String.format(Locale.US, "%.1f%%", summary.percentage)
        val margin = when {
            summary.classesNeeded > 0 -> "Attend next ${summary.classesNeeded} for ${summary.minRequiredPercent.toInt()}%"
            summary.safeMargin > 0 -> "Margin: can skip ${summary.safeMargin}"
            else -> "On the ${summary.minRequiredPercent.toInt()}% edge"
        }
        "Attendance: $pct (${summary.attended}/${summary.conducted}) · $margin"
    } else {
        "Notification will include your latest attendance % and margin/required."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightCardStart,
        shape = RoundedCornerShape(17.dp),
        title = {
            Column {
                MidnightEyebrow("WEEKLY CLASS NOTIFICATION")
                Text(entry.subject.code, fontWeight = FontWeight.ExtraBold, color = MidnightWhite)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${entry.subject.name} · ${entry.slot.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())} ${entry.slot.startTime.format(slotTimeFmt)}",
                    fontSize = 12.sp,
                    color = MidnightWhite
                )
                Text(text = previewLine, fontSize = 11.sp, color = MidnightPink)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    options.forEach { (mins, label) ->
                        val isSelected = if (mins == null) !reminderEnabled else (reminderEnabled && selectedMinutes == mins)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (mins == null) {
                                    reminderEnabled = false
                                } else {
                                    reminderEnabled = true
                                    selectedMinutes = mins
                                }
                            },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedButton(
                    onClick = { onSendTest(selectedMinutes) },
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MidnightPink,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text("Send Test Notification", color = MidnightWhite, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            MidnightActionButton(
                text = if (reminderEnabled) "Save (${selectedMinutes}m)" else "Turn Off",
                onClick = { onSave(if (reminderEnabled) selectedMinutes else null) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MidnightMuted) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddSlotDialog(
    subjects: List<Subject>,
    defaultDay: DayOfWeek,
    onDismiss: () -> Unit,
    onSave: (Long, DayOfWeek, Int, Int, Int, String, Int?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var selectedSubject by remember { mutableStateOf(subjects.first()) }
    var hourText by remember { mutableStateOf("9") }
    var minuteText by remember { mutableStateOf("00") }
    var duration by remember { mutableIntStateOf(60) }
    var roomOverride by remember { mutableStateOf("") }
    var reminderMinutes by remember { mutableStateOf<Int?>(15) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightCardStart,
        shape = RoundedCornerShape(17.dp),
        title = {
            Column {
                MidnightEyebrow("ADD WEEKLY CLASS")
                Text(
                    defaultDay.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                    fontWeight = FontWeight.ExtraBold,
                    color = MidnightWhite
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded }
                ) {
                    OutlinedTextField(
                        value = "${selectedSubject.code} · ${selectedSubject.name}",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Subject") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        subjects.forEach { subject ->
                            DropdownMenuItem(
                                text = { Text("${subject.code} · ${subject.name}") },
                                onClick = {
                                    selectedSubject = subject
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { hourText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Hour (24h)") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minuteText,
                        onValueChange = { minuteText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Minute") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(60, 90, 120).forEach { mins ->
                        FilterChip(
                            selected = duration == mins,
                            onClick = { duration = mins },
                            label = { Text("${mins}m") }
                        )
                    }
                }
                OutlinedTextField(
                    value = roomOverride,
                    onValueChange = { roomOverride = it },
                    label = { Text("Room / Lab (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MidnightEyebrow("REMINDER BEFORE CLASS")
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(null to "Off", 5 to "5m", 10 to "10m", 15 to "15m", 30 to "30m").forEach { (mins, label) ->
                            FilterChip(
                                selected = reminderMinutes == mins,
                                onClick = { reminderMinutes = mins },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            MidnightActionButton(
                text = "Save",
                onClick = {
                    onSave(
                        selectedSubject.id,
                        defaultDay,
                        hourText.toIntOrNull() ?: 9,
                        minuteText.toIntOrNull() ?: 0,
                        duration,
                        roomOverride,
                        reminderMinutes
                    )
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MidnightMuted) }
        }
    )
}
