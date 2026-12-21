package com.campusweb.app.ui.more

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.campusweb.app.data.remote.PortalSectionResponseDto
import com.campusweb.app.ui.components.BubblyCard
import com.campusweb.app.ui.components.BubblyIconBadge
import com.campusweb.app.ui.components.BubblyIconButton
import com.campusweb.app.ui.components.BubblyToggleChip
import com.campusweb.app.ui.components.EmptyStateCard
import com.campusweb.app.ui.components.MidnightActionButton
import com.campusweb.app.ui.components.MidnightEyebrow
import com.campusweb.app.ui.components.SectionHeader
import com.campusweb.app.ui.theme.HapticsStore
import com.campusweb.app.ui.theme.MidnightCrimson
import com.campusweb.app.ui.theme.MidnightHeroBorder
import com.campusweb.app.ui.theme.MidnightMuted
import com.campusweb.app.ui.theme.MidnightPink
import com.campusweb.app.ui.theme.MidnightWhite
import com.campusweb.app.ui.theme.RetroEmerald
import com.campusweb.app.ui.theme.RetroGold
import com.campusweb.app.ui.theme.RetroPanelHigh
import com.campusweb.app.ui.theme.RetroPanelTrack
import com.campusweb.app.ui.theme.RetroSageGray
import com.campusweb.app.ui.theme.RetroVoid
import com.campusweb.app.ui.theme.StatusCritical
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val moreDateFmt = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")

@Composable
fun MoreScreen(
    onOpenAttendance: () -> Unit = {},
    onOpenMarks: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: MoreViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showHolidayDialog by remember { mutableStateOf(false) }
    var showEventDialog by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showLibraryDialog by remember { mutableStateOf(false) }
    var opacDialogKind by remember { mutableStateOf<String?>(null) }
    var expandReg by remember { mutableStateOf(false) }
    var expandExam by remember { mutableStateOf(false) }
    var expandOpac by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.setRemindersEnabled(granted)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BubblyIconBadge(
                    icon = Icons.Rounded.Settings,
                    tint = RetroGold,
                    size = 40.dp,
                    iconSize = 22.dp
                )
                Text(
                    text = "More",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = RetroGold
                )
            }
        }

        // 2-column translucent glass quick-tile grid matching Screenshot 1
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MoreQuickTile(Icons.Rounded.ConfirmationNumber, "Events", RetroEmerald, { showEventDialog = true }, Modifier.weight(1f))
                    MoreQuickTile(Icons.Rounded.BeachAccess, "Holidays", RetroGold, { showHolidayDialog = true }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MoreQuickTile(Icons.Rounded.NotificationsActive, "Reminders", RetroEmerald, {
                        val next = !state.preferences.remindersEnabled
                        if (next && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.setRemindersEnabled(next)
                        }
                    }, Modifier.weight(1f))
                    MoreQuickTile(Icons.Rounded.Person, "Profile", RetroGold, { showProfileDialog = true }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MoreQuickTile(Icons.Rounded.Balance, "Min Target", RetroGold, { showProfileDialog = false }, Modifier.weight(1f))
                    MoreQuickTile(Icons.Rounded.Settings, "Dynamic UI", RetroEmerald, {
                        viewModel.setDynamicColor(!state.preferences.dynamicColor)
                    }, Modifier.weight(1f))
                }
            }
        }

        // Haptics & Vibration Intensity Settings Card
        item {
            val context = LocalContext.current
            val hapticSettings by HapticsStore.settings.collectAsStateWithLifecycle()
            BubblyCard(borderColor = MidnightHeroBorder) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BubblyIconBadge(Icons.Rounded.Vibration, tint = MidnightPink, size = 36.dp)
                            Column {
                                MidnightEyebrow("TACTILE FEEDBACK")
                                Text(
                                    text = "Haptics & Intensity",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MidnightWhite
                                )
                            }
                        }
                        Switch(
                            checked = hapticSettings.enabled,
                            onCheckedChange = { HapticsStore.setEnabled(context, it) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            0.25f to "Light",
                            0.60f to "Medium",
                            1.00f to "Strong"
                        ).forEach { (level, label) ->
                            BubblyToggleChip(
                                label = label,
                                selected = kotlin.math.abs(hapticSettings.intensity - level) < 0.12f,
                                onClick = {
                                    HapticsStore.setIntensity(context, level)
                                    HapticsStore.vibrate(context, heavy = level >= 0.9f)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Intensity", fontSize = 11.sp, color = MidnightMuted)
                            Text(
                                "${(hapticSettings.intensity * 100).roundToInt()}%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MidnightPink
                            )
                        }
                        Slider(
                            value = hapticSettings.intensity,
                            onValueChange = { HapticsStore.setIntensity(context, it) },
                            onValueChangeFinished = { HapticsStore.vibrate(context, heavy = false) },
                            valueRange = 0.15f..1.0f,
                            enabled = hapticSettings.enabled
                        )
                    }

                    MidnightActionButton(
                        text = if (hapticSettings.enabled) "Test Haptic" else "Haptics Off",
                        enabled = hapticSettings.enabled,
                        onClick = { HapticsStore.vibrate(context, heavy = true) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // AUMS Main Menu Hub (Registration, Exam Scores, Fee, Dues, Personal, Library, OPAC)
        item {
            SectionHeader(title = "AUMS Portal Menu", icon = Icons.Rounded.School)
        }
        item {
            BubblyCard(borderColor = RetroEmerald.copy(alpha = 0.6f), backgroundColor = RetroPanelHigh) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Registration
                    PortalMenuGroupRow(
                        icon = Icons.Rounded.HowToReg,
                        title = "Registration",
                        expanded = expandReg,
                        onToggle = { expandReg = !expandReg }
                    )
                    AnimatedVisibility(visible = expandReg) {
                        Column(modifier = Modifier.padding(start = 28.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            PortalSubItem("Track Registration Status") {
                                viewModel.openPortalSection("registration_status", "Track Registration Status")
                            }
                            PortalSubItem("View Course Registration") {
                                viewModel.openPortalSection("course_registration", "View Course Registration")
                            }
                            PortalSubItem("Course Registration With Category") {
                                viewModel.openPortalSection("course_registration_category", "Course Registration With Category")
                            }
                        }
                    }

                    // Exam Scores
                    PortalMenuGroupRow(
                        icon = Icons.Rounded.School,
                        title = "Exam Scores",
                        expanded = expandExam,
                        onToggle = { expandExam = !expandExam }
                    )
                    AnimatedVisibility(visible = expandExam) {
                        Column(modifier = Modifier.padding(start = 28.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            PortalSubItem("View Attendance (Sem 1 · Regular)") { onOpenAttendance() }
                            PortalSubItem("View Marks") { onOpenMarks() }
                            PortalSubItem("View Grades") {
                                viewModel.openPortalSection("grades", "View Grades")
                            }
                        }
                    }

                    // Direct rows
                    PortalDirectRow(Icons.Rounded.AccountBalanceWallet, "Fee") {
                        viewModel.openPortalSection("fee", "Fee Details")
                    }
                    PortalDirectRow(Icons.Rounded.ReceiptLong, "Dues") {
                        viewModel.openPortalSection("dues", "Dues")
                    }
                    PortalDirectRow(Icons.Rounded.Person, "Personal") {
                        viewModel.openPortalSection("personal", "Personal Profile")
                    }
                    PortalDirectRow(Icons.Rounded.LibraryBooks, "Library · Renew Books") {
                        showLibraryDialog = true
                    }

                    // OPAC
                    PortalMenuGroupRow(
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        title = "OPAC",
                        expanded = expandOpac,
                        onToggle = { expandOpac = !expandOpac }
                    )
                    AnimatedVisibility(visible = expandOpac) {
                        Column(modifier = Modifier.padding(start = 28.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            PortalSubItem("Books (Biblio Search)") { opacDialogKind = "books" }
                            PortalSubItem("Journals (Journal Search)") { opacDialogKind = "journals" }
                        }
                    }
                }
            }
        }

        // Connected Portal Backend Card (Sync Now & Log Out)
        item {
            BubblyCard(
                borderColor = RetroGold.copy(alpha = 0.7f),
                backgroundColor = RetroPanelHigh
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BubblyIconBadge(
                            icon = Icons.Rounded.CloudDone,
                            tint = RetroEmerald,
                            size = 38.dp,
                            iconSize = 20.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Connected Portal",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = RetroGold
                            )
                            Text(
                                text = "@${state.session.username.ifBlank { state.preferences.username }} · ${state.session.selectedCampus.ifBlank { state.session.syncSource }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = RetroEmerald
                            )
                        }
                    }
                    if (state.session.availabilityNotes.isNotEmpty()) {
                        state.session.availabilityNotes.forEach { note ->
                            Text(
                                text = "• $note",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusCritical
                            )
                        }
                    }
                    Text(
                        text = "Backend: ${state.session.backendBaseUrl}",
                        style = MaterialTheme.typography.labelSmall,
                        color = RetroSageGray
                    )
                    Text(
                        text = "Last synced: ${state.session.lastSyncedAtIso?.take(19)?.replace('T', ' ') ?: "Just now"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = RetroSageGray
                    )
                    state.syncMessage?.let { msg ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = msg, style = MaterialTheme.typography.bodySmall, color = RetroGold, modifier = Modifier.weight(1f))
                            TextButton(onClick = viewModel::dismissSyncMessage) { Text("OK", color = RetroEmerald) }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = viewModel::syncNow,
                            enabled = !state.isSyncing,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RetroEmerald,
                                contentColor = RetroVoid
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (state.isSyncing) {
                                CircularProgressIndicator(
                                    color = RetroVoid,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.size(6.dp))
                            Text(if (state.isSyncing) "Syncing…" else "Sync Now", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = viewModel::logout,
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                tint = StatusCritical,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.size(6.dp))
                            Text("Log Out", color = StatusCritical, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Settings Card
        item {
            BubblyCard(
                borderColor = RetroEmerald.copy(alpha = 0.65f),
                backgroundColor = RetroPanelHigh
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = state.preferences.studentName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = state.preferences.semesterLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { showProfileDialog = true }) { Text("Edit") }
                    }

                    Column {
                        Text(
                            text = "Minimum Attendance Target: ${state.preferences.minAttendancePercent.roundToInt()}%",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Slider(
                            value = state.preferences.minAttendancePercent.toFloat(),
                            onValueChange = { viewModel.setMinAttendance(it.roundToInt().toDouble()) },
                            valueRange = 50f..95f,
                            steps = 8
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Daily Attendance Reminders", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Scheduled via WorkManager",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.preferences.remindersEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.setRemindersEnabled(enable)
                                }
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dynamic Material You Color", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Uses wallpaper palette on Android 12+",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.preferences.dynamicColor,
                            onCheckedChange = viewModel::setDynamicColor
                        )
                    }
                }
            }
        }

        // Holidays Section
        item {
            SectionHeader(
                title = "Holidays & Exam Days",
                icon = Icons.Rounded.BeachAccess,
                trailing = {
                    BubblyIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Add holiday",
                        size = 36.dp,
                        onClick = { showHolidayDialog = true }
                    )
                }
            )
        }

        if (state.holidays.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No holidays added",
                    subtitle = "Holidays are automatically excluded from Foresight calculations."
                )
            }
        } else {
            items(state.holidays, key = { "hol_${it.id}" }) { holiday ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = holiday.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${holiday.date.format(moreDateFmt)}${if (holiday.isExamDay) " · Exam day" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { viewModel.deleteHoliday(holiday) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete holiday")
                        }
                    }
                }
            }
        }

        // Events Section
        item {
            SectionHeader(
                title = "Campus Events",
                icon = Icons.Rounded.ConfirmationNumber,
                trailing = {
                    BubblyIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Add event",
                        size = 36.dp,
                        onClick = { showEventDialog = true }
                    )
                }
            )
        }

        if (state.events.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No events added",
                    subtitle = "Track deadlines, fests, workshops, and club meets."
                )
            }
        } else {
            items(state.events, key = { "evt_${it.id}" }) { event ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${event.date.format(moreDateFmt)} · ${event.location}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (event.description.isNotBlank()) {
                                Text(
                                    text = event.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.deleteEvent(event) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete event")
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }

    if (showHolidayDialog) {
        AddHolidayDialog(
            onDismiss = { showHolidayDialog = false },
            onSave = { name, daysFromNow, isExam ->
                viewModel.addHoliday(name, LocalDate.now().plusDays(daysFromNow.toLong()), isExam)
                showHolidayDialog = false
            }
        )
    }

    if (showEventDialog) {
        AddEventDialog(
            onDismiss = { showEventDialog = false },
            onSave = { title, desc, loc, daysFromNow ->
                viewModel.addEvent(title, desc, loc, LocalDate.now().plusDays(daysFromNow.toLong()))
                showEventDialog = false
            }
        )
    }

    if (showProfileDialog) {
        EditProfileDialog(
            currentName = state.preferences.studentName,
            currentSemester = state.preferences.semesterLabel,
            onDismiss = { showProfileDialog = false },
            onSave = { name, sem ->
                viewModel.setProfile(name, sem)
                showProfileDialog = false
            }
        )
    }

    if (showLibraryDialog) {
        LibraryHistoryDialog(
            onDismiss = { showLibraryDialog = false },
            onLoadHistory = {
                showLibraryDialog = false
                viewModel.openPortalSection("library_history", "Library — Member Book Issue History")
            }
        )
    }

    opacDialogKind?.let { kind ->
        OpacSearchDialog(
            kind = kind,
            onDismiss = { opacDialogKind = null },
            onSearch = { library, materialType, field, mode, query ->
                opacDialogKind = null
                viewModel.searchOpac(kind, library, materialType, field, mode, query)
            }
        )
    }

    if (state.activePortalDialogTitle != null) {
        PortalSectionViewerDialog(
            title = state.activePortalDialogTitle!!,
            isLoading = state.isLoadingPortalSection,
            section = state.activePortalSection,
            onDismiss = viewModel::dismissPortalSection
        )
    }
}

@Composable
private fun PortalMenuGroupRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BubblyIconBadge(icon = icon, tint = RetroGold, size = 32.dp, iconSize = 16.dp)
        Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = RetroEmerald
        )
    }
}

@Composable
private fun PortalDirectRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BubblyIconBadge(icon = icon, tint = RetroEmerald, size = 32.dp, iconSize = 16.dp)
        Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = RetroSageGray)
    }
}

@Composable
private fun PortalSubItem(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(RetroPanelTrack.copy(alpha = 0.7f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = RetroGold, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun LibraryHistoryDialog(
    onDismiss: () -> Unit,
    onLoadHistory: () -> Unit
) {
    var library by remember { mutableStateOf("All") }
    var startDate by remember { mutableStateOf("") }
    var endDate by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RetroPanelHigh,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Member Book Issue History", fontWeight = FontWeight.Bold, color = RetroGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Total Fine Paid: 0.0 · Pending Fine: 0.0", style = MaterialTheme.typography.labelSmall, color = RetroSageGray)
                OutlinedTextField(value = library, onValueChange = { library = it }, label = { Text("Library") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = startDate, onValueChange = { startDate = it }, label = { Text("Start Date") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = endDate, onValueChange = { endDate = it }, label = { Text("End Date") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onLoadHistory,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = RetroEmerald, contentColor = RetroVoid),
                        modifier = Modifier.weight(1f)
                    ) { Text("Checked Out", fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = onLoadHistory,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) { Text("Full History") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = RetroEmerald) } }
    )
}

@Composable
private fun OpacSearchDialog(
    kind: String,
    onDismiss: () -> Unit,
    onSearch: (String, String, String, String, String) -> Unit
) {
    var library by remember { mutableStateOf("All") }
    var materialType by remember { mutableStateOf("") }
    var field by remember { mutableStateOf("Title") }
    var mode by remember { mutableStateOf("Starts With") }
    var query by remember { mutableStateOf("") }
    val isBooks = kind == "books"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RetroPanelHigh,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = RetroGold)
                Text(if (isBooks) "Biblio Search (Books)" else "Journal Search", fontWeight = FontWeight.Bold, color = RetroGold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = library, onValueChange = { library = it }, label = { Text("Select Library") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (isBooks) {
                    OutlinedTextField(value = materialType, onValueChange = { materialType = it }, label = { Text("Material Type (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = field, onValueChange = { field = it }, label = { Text("Field") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = mode, onValueChange = { mode = it }, label = { Text("Match") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text(if (isBooks) "Book title / ISBN / author" else "Journal title / ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSearch(library, materialType, field, mode, query) },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = RetroEmerald, contentColor = RetroVoid)
            ) { Text(if (isBooks) "Search Biblio" else "Search Journal", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = RetroGold) } }
    )
}

@Composable
private fun PortalSectionViewerDialog(
    title: String,
    isLoading: Boolean,
    section: PortalSectionResponseDto?,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RetroPanelHigh,
        shape = RoundedCornerShape(24.dp),
        title = { Text(title, fontWeight = FontWeight.Bold, color = RetroGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    isLoading -> Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(color = RetroEmerald, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.size(10.dp))
                        Text("Fetching live data from AUMS…", color = RetroSageGray)
                    }
                    section == null || !section.available -> Text(
                        text = section?.message ?: "Data is unavailable from the portal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = RetroSageGray
                    )
                    else -> {
                        section.fields.forEach { pair ->
                            if (pair.size >= 2) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(pair[0], style = MaterialTheme.typography.labelSmall, color = RetroSageGray)
                                    Text(pair[1], style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        section.tables.forEach { table ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(RetroPanelTrack)
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (table.headers.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        table.headers.forEach { h ->
                                            Text(h, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = RetroGold, modifier = Modifier.width(100.dp))
                                        }
                                    }
                                }
                                table.rows.take(15).forEach { r ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        r.forEach { c ->
                                            Text(c, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(100.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = RetroEmerald, fontWeight = FontWeight.Bold) } }
    )
}

@Composable
private fun MoreQuickTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BubblyCard(
        modifier = modifier,
        borderColor = tint.copy(alpha = 0.45f),
        cornerRadius = 18.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BubblyIconBadge(icon = icon, tint = tint, size = 34.dp, iconSize = 18.dp)
            Text(text = label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AddHolidayDialog(
    onDismiss: () -> Unit,
    onSave: (String, Int, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var daysAhead by remember { mutableStateOf("5") }
    var isExam by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Holiday / Exam Day") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = daysAhead,
                    onValueChange = { daysAhead = it.filter(Char::isDigit) },
                    label = { Text("Days from today") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isExam, onCheckedChange = { isExam = it })
                    Text("Mark as exam day")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, daysAhead.toIntOrNull() ?: 1, isExam) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddEventDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var loc by remember { mutableStateOf("") }
    var daysAhead by remember { mutableStateOf("4") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Campus Event") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = loc, onValueChange = { loc = it }, label = { Text("Location") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = daysAhead,
                    onValueChange = { daysAhead = it.filter(Char::isDigit) },
                    label = { Text("Days from today") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(title, desc, loc, daysAhead.toIntOrNull() ?: 1) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EditProfileDialog(
    currentName: String,
    currentSemester: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    var semester by remember { mutableStateOf(currentSemester) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = semester, onValueChange = { semester = it }, label = { Text("Semester") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, semester) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
