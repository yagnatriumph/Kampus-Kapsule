package com.campusweb.app.ui.home

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.campusweb.app.ui.buzz.MyQrCodeDialog
import com.campusweb.app.ui.components.BubblyCard
import com.campusweb.app.ui.components.BubblyIconButton
import com.campusweb.app.ui.components.BubblyMarksBar
import com.campusweb.app.ui.components.MidnightActionButton
import com.campusweb.app.ui.components.MidnightEyebrow
import com.campusweb.app.ui.components.MidnightHeroCard
import com.campusweb.app.ui.components.MidnightPill
import com.campusweb.app.ui.components.avatarPresets
import com.campusweb.app.ui.components.formatPercent
import com.campusweb.app.ui.components.marginHeadline
import com.campusweb.app.ui.theme.MidnightAvatarBorder
import com.campusweb.app.ui.theme.MidnightCardStart
import com.campusweb.app.ui.theme.MidnightCrimson
import com.campusweb.app.ui.theme.MidnightHeroBorder
import com.campusweb.app.ui.theme.MidnightMuted
import com.campusweb.app.ui.theme.MidnightPink
import com.campusweb.app.ui.theme.MidnightRiskRed
import com.campusweb.app.ui.theme.MidnightWhite
import com.campusweb.app.ui.theme.StatusCritical
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateHeaderFormatter = DateTimeFormatter.ofPattern("EEEE · d MMMM")
private val timeFormatter = DateTimeFormatter.ofPattern("hh:mm a")
private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM")

@Composable
fun HomeScreen(
    onOpenAttendance: () -> Unit,
    onOpenTimetable: () -> Unit,
    onOpenBuzz: () -> Unit = {},
    openProfileTrigger: Int = 0,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showProfileDialog by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }

    LaunchedEffect(openProfileTrigger) {
        if (openProfileTrigger > 0) {
            viewModel.clearProfileFeedback()
            showProfileDialog = true
        }
    }

    LaunchedEffect(state.profileSaved) {
        if (state.profileSaved) {
            showProfileDialog = false
            viewModel.clearProfileFeedback()
        }
    }

    val kkId = remember(state.preferences.username) {
        val hash = state.preferences.username.lowercase().hashCode().let { if (it < 0) -it else it }
        "KK-26-${(hash % 900000 + 100000)}"
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 17.dp, end = 17.dp, top = 10.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Eyebrow + Greeting + Refresh icon (matching kampus_kapsule_midnight_edition.md)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MidnightEyebrow(state.today.format(dateHeaderFormatter))
                    Text(
                        text = "Welcome back,\n${state.preferences.studentName}",
                        fontSize = 29.sp,
                        lineHeight = 33.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MidnightWhite,
                        letterSpacing = (-1.1).sp
                    )
                    Text(
                        text = "Suit up. Make today count.",
                        fontSize = 11.sp,
                        color = MidnightMuted
                    )
                }
                if (state.isSyncing) {
                    CircularProgressIndicator(
                        color = MidnightCrimson,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(38.dp).padding(6.dp)
                    )
                } else {
                    BubblyIconButton(
                        icon = Icons.Rounded.Sync,
                        contentDescription = "Refresh portal data",
                        size = 38.dp,
                        onClick = viewModel::refreshFromPortal
                    )
                }
            }
        }

        // Sync notice
        state.syncStatusMessage?.let { msg ->
            item {
                BubblyCard(borderColor = MidnightHeroBorder) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = viewModel::dismissSyncStatus) { Text("OK", color = MidnightPink) }
                    }
                }
            }
        }

        // Midnight HERO ATTENDANCE Card
        item {
            MidnightHeroCard(onClick = onOpenAttendance) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MidnightEyebrow("YOUR ATTENDANCE")
                        val pillText = when {
                            state.overallAttendance.conducted == 0 -> "UNAVAILABLE"
                            state.overallAttendance.percentage >= state.preferences.minAttendancePercent -> "ON TRACK"
                            else -> "AT RISK"
                        }
                        MidnightPill(pillText)
                    }
                    Text(
                        text = if (state.overallAttendance.conducted == 0) "N/A" else formatPercent(state.overallAttendance.percentage),
                        fontSize = 43.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-2).sp,
                        color = MidnightWhite,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    BubblyMarksBar(
                        percentage = if (state.overallAttendance.conducted == 0) 0.0 else state.overallAttendance.percentage,
                        height = 5.dp
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (state.overallAttendance.conducted == 0) {
                            "Attendance data is unavailable from your portal."
                        } else {
                            "${state.overallAttendance.attended} of ${state.overallAttendance.conducted} classes attended · ${marginHeadline(state.overallAttendance)}"
                        },
                        fontSize = 11.sp,
                        color = MidnightMuted
                    )
                }
            }
        }

        // 2-Column Stat Grid: ALERTS | EST. SGPA
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                BubblyCard(modifier = Modifier.weight(1f), onClick = onOpenAttendance) {
                    Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        MidnightEyebrow("ALERTS")
                        Text(
                            text = String.format(Locale.US, "%02d", state.atRiskSubjects.size),
                            fontSize = 29.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MidnightRiskRed
                        )
                        Text("Subjects at risk", fontSize = 11.sp, color = MidnightMuted)
                    }
                }
                BubblyCard(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        MidnightEyebrow("EST. SGPA")
                        Text(
                            text = if (state.subjectCount == 0) "N/A" else String.format(Locale.US, "%.1f", state.estimatedGpa),
                            fontSize = 29.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MidnightWhite
                        )
                        Text("Current semester", fontSize = 11.sp, color = MidnightMuted)
                    }
                }
            }
        }

        // Margin alerts detail when subjects are at risk
        if (state.atRiskSubjects.isNotEmpty()) {
            item {
                BubblyCard(borderColor = MidnightHeroBorder, onClick = onOpenAttendance) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        MidnightEyebrow("MARGIN ALERTS")
                        state.atRiskSubjects.take(3).forEach { summary ->
                            val code = summary.subject?.code ?: "Subject"
                            Text(
                                text = "$code (${formatPercent(summary.percentage)}) — ${marginHeadline(summary)}",
                                fontSize = 11.sp,
                                color = MidnightPink
                            )
                        }
                    }
                }
            }
        }

        // Today's classes
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Today's classes", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = MidnightWhite)
                TextButton(onClick = onOpenTimetable) {
                    Text("Full timetable", color = MidnightPink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (state.todayClasses.isEmpty()) {
            item {
                BubblyCard {
                    Column(modifier = Modifier.padding(15.dp)) {
                        Text(
                            text = if (state.subjectCount == 0) "Timetable data is unavailable" else "No classes scheduled",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MidnightWhite
                        )
                        Text(
                            text = "Real classes appear automatically when published on AUMS.",
                            fontSize = 11.sp,
                            color = MidnightMuted
                        )
                    }
                }
            }
        } else {
            items(state.todayClasses, key = { "class_${it.slot.id}" }) { entry ->
                BubblyCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(15.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.subject.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MidnightWhite)
                            Text(
                                "${entry.slot.roomOverride ?: entry.subject.room} · ${entry.subject.code}",
                                fontSize = 11.sp,
                                color = MidnightMuted
                            )
                        }
                        MidnightPill(entry.slot.startTime.format(timeFormatter))
                    }
                }
            }
        }

        // Campus pulse — BUZZ promo card matching .md line 80–81!
        item {
            Text(
                text = "Campus pulse",
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MidnightWhite,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        item {
            BubblyCard(borderColor = MidnightHeroBorder) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(15.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = buildAnnotatedString {
                                append("BUZZ ")
                                withStyle(SpanStyle(color = MidnightCrimson)) { append("●") }
                            },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MidnightWhite
                        )
                        Text("See what's happening on campus", fontSize = 11.sp, color = MidnightMuted)
                    }
                    MidnightActionButton("Explore ↗", onClick = onOpenBuzz)
                }
            }
        }

        // Upcoming Events
        if (state.upcomingEvents.isNotEmpty()) {
            item {
                Text(
                    text = "Upcoming events",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MidnightWhite,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(state.upcomingEvents, key = { "event_${it.id}" }) { event ->
                BubblyCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(15.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(event.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MidnightWhite)
                            Text(event.location, fontSize = 11.sp, color = MidnightMuted)
                        }
                        MidnightPill(event.date.format(shortDateFormatter))
                    }
                }
            }
        }
    }

    if (showProfileDialog) {
        ProfileEditorDialog(
            currentName = state.preferences.studentName,
            currentUsername = state.preferences.username,
            kkId = kkId,
            currentSemester = state.preferences.semesterLabel,
            currentAvatarUri = state.preferences.avatarUri,
            currentPresetIndex = state.preferences.avatarPresetIndex,
            errorMessage = state.profileError,
            onDismiss = {
                viewModel.clearProfileFeedback()
                showProfileDialog = false
            },
            onSave = { name, username, semester, uri, preset ->
                viewModel.saveProfile(name, username, semester, uri, preset)
            },
            onOpenQr = {
                showProfileDialog = false
                showQrDialog = true
            },
            onLogout = {
                showProfileDialog = false
                viewModel.logout()
            }
        )
    }

    if (showQrDialog) {
        MyQrCodeDialog(
            kkId = kkId,
            displayName = state.preferences.studentName,
            campus = "Amaravati",
            onDismiss = { showQrDialog = false }
        )
    }
}

@Composable
fun ProfileAvatar(
    displayName: String,
    avatarUri: String?,
    presetIndex: Int,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bitmap = remember(avatarUri) {
        if (avatarUri.isNullOrBlank()) null
        else runCatching {
            context.contentResolver.openInputStream(Uri.parse(avatarUri))?.use {
                BitmapFactory.decodeStream(it)?.asImageBitmap()
            }
        }.getOrNull()
    }
    val preset = avatarPresets[presetIndex.mod(avatarPresets.size)]
    val initials = displayName.trim().split(" ").filter { it.isNotBlank() }.take(2)
        .joinToString("") { it.first().uppercase() }.ifEmpty { "K" }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(preset.start, preset.end)))
            .border(1.5.dp, MidnightAvatarBorder, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(bitmap, "Profile picture", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(initials, fontWeight = FontWeight.ExtraBold, color = MidnightWhite)
        }
    }
}

@Composable
private fun ProfileEditorDialog(
    currentName: String,
    currentUsername: String,
    kkId: String,
    currentSemester: String,
    currentAvatarUri: String?,
    currentPresetIndex: Int,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String?, Int) -> Unit,
    onOpenQr: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(currentName) }
    var username by remember { mutableStateOf(currentUsername) }
    var semester by remember { mutableStateOf(currentSemester) }
    var avatarUri by remember { mutableStateOf(currentAvatarUri) }
    var presetIndex by remember { mutableIntStateOf(currentPresetIndex) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            avatarUri = uri.toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(17.dp),
        containerColor = MidnightCardStart,
        title = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("YOUR PROFILE", fontWeight = FontWeight.ExtraBold, color = MidnightWhite)
                MidnightActionButton("Close", onClick = onDismiss)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    ProfileAvatar(name, avatarUri, presetIndex, 68.dp)
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(MidnightCrimson)
                            .clickable {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Edit, null, tint = MidnightWhite, modifier = Modifier.size(13.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        shape = RoundedCornerShape(9.dp)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, null, modifier = Modifier.size(15.dp), tint = MidnightPink)
                        Spacer(Modifier.size(5.dp))
                        Text("Picture", color = MidnightWhite, fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = onOpenQr, shape = RoundedCornerShape(9.dp)) {
                        Icon(Icons.Rounded.QrCode2, null, modifier = Modifier.size(15.dp), tint = MidnightPink)
                        Spacer(Modifier.size(5.dp))
                        Text("My QR", color = MidnightWhite, fontSize = 11.sp)
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("DISPLAY NAME") },
                    singleLine = true,
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = kkId,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("STUDENT ID") },
                    singleLine = true,
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("UNIQUE USERNAME") },
                    prefix = { Text("@") },
                    isError = errorMessage != null,
                    supportingText = { errorMessage?.let { Text(it, color = StatusCritical) } },
                    singleLine = true,
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, null, tint = StatusCritical, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Sign Out of Portal", color = StatusCritical, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            MidnightActionButton("Save profile", onClick = { onSave(name, username, semester, avatarUri, presetIndex) })
        }
    )
}
