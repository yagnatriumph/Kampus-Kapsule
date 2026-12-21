package com.campusweb.app.ui.buzz

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbDownOffAlt
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.campusweb.app.data.remote.AmritaCampuses
import com.campusweb.app.data.remote.BuzzPostDto
import com.campusweb.app.ui.components.BubblyCard
import com.campusweb.app.ui.components.BubblyIconButton
import com.campusweb.app.ui.components.BubblyToggleChip
import com.campusweb.app.ui.components.EmptyStateCard
import com.campusweb.app.ui.components.MidnightActionButton
import com.campusweb.app.ui.components.MidnightEyebrow
import com.campusweb.app.ui.components.MidnightHeroCard
import com.campusweb.app.ui.components.MidnightPill
import com.campusweb.app.ui.theme.MidnightAvatarEnd
import com.campusweb.app.ui.theme.MidnightCardStart
import com.campusweb.app.ui.theme.MidnightCrimson
import com.campusweb.app.ui.theme.MidnightCrimsonBright
import com.campusweb.app.ui.theme.MidnightHeroBorder
import com.campusweb.app.ui.theme.MidnightInputBg
import com.campusweb.app.ui.theme.MidnightInputBorder
import com.campusweb.app.ui.theme.MidnightMuted
import com.campusweb.app.ui.theme.MidnightPink
import com.campusweb.app.ui.theme.MidnightWhite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL

@Composable
fun BuzzScreen(
    modifier: Modifier = Modifier,
    viewModel: BuzzViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showMyQr by remember { mutableStateOf(false) }
    var showFollowDialog by remember { mutableStateOf(false) }
    var reportingPost by remember { mutableStateOf<BuzzPostDto?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.onMediaSelected(uri, "Image attached")
    }
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.onMediaSelected(uri, "Video attached")
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 17.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Midnight Edition header block matching .md prototype
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    MidnightEyebrow("YOUR CAMPUS SOCIAL NETWORK")
                    Text(
                        text = buildAnnotatedString {
                            append("BUZZ")
                            withStyle(SpanStyle(color = MidnightCrimson)) { append(".") }
                        },
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MidnightWhite,
                        letterSpacing = (-1.2).sp
                    )
                    Text(
                        text = "The inside scoop. Only your campus.",
                        fontSize = 11.sp,
                        color = MidnightMuted
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BubblyIconButton(Icons.Rounded.Refresh, "Refresh Buzz", viewModel::refreshAll, size = 36.dp)
                    BubblyIconButton(Icons.Rounded.QrCode2, "My QR Code", { showMyQr = true }, active = true, size = 36.dp)
                    BubblyIconButton(Icons.Rounded.PersonAdd, "Follow by ID or QR", { showFollowDialog = true }, size = 36.dp)
                }
            }
        }

        // Unique Kampus Kapsule ID card
        if (state.myProfile.kkId.isNotBlank()) {
            item {
                MidnightHeroCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            MidnightEyebrow("YOUR UNIQUE KAMPUS ID")
                            Text(
                                text = state.myProfile.kkId,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MidnightWhite
                            )
                            Text(
                                text = "${state.myProfile.followersCount} followers · ${state.myProfile.followingCount} following",
                                fontSize = 11.sp,
                                color = MidnightMuted
                            )
                        }
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Kampus Kapsule ID", state.myProfile.kkId))
                            }
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy ID", tint = MidnightPink)
                        }
                    }
                }
            }
        }

        // Status banner
        state.statusMessage?.let { msg ->
            item {
                BubblyCard(borderColor = MidnightHeroBorder) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = viewModel::dismissStatus) { Text("OK", color = MidnightPink) }
                    }
                }
            }
        }

        // Pending Follow Requests
        if (state.pendingRequests.isNotEmpty()) {
            item {
                BubblyCard(borderColor = MidnightCrimson) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MidnightEyebrow("FOLLOW REQUESTS (${state.pendingRequests.size})")
                        state.pendingRequests.forEach { req ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(req.fromDisplayName, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("${req.fromKkId} · ${req.campus}", fontSize = 11.sp, color = MidnightMuted)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MidnightActionButton("Accept", { viewModel.respondToRequest(req.id, true) })
                                    TextButton(onClick = { viewModel.respondToRequest(req.id, false) }) {
                                        Text("Decline", color = MidnightMuted, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Composer card (only for user's home campus; read-only notice for other campuses)
        item {
            if (!state.canPostToSelectedCampus) {
                BubblyCard(borderColor = MidnightHeroBorder) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(15.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            MidnightEyebrow("READ-ONLY CAMPUS FEED")
                            Text(
                                text = "Viewing ${state.selectedCampus}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MidnightWhite
                            )
                            Text(
                                text = "You belong to ${state.homeCampus}. You can view, like, dislike, and report here — posting is restricted to your home campus.",
                                fontSize = 11.sp,
                                color = MidnightMuted
                            )
                        }
                        Spacer(Modifier.size(8.dp))
                        MidnightActionButton(
                            text = "Home Feed",
                            onClick = { viewModel.selectCampusFilter(state.homeCampus) }
                        )
                    }
                }
            } else BubblyCard {
                Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("What's the buzz?", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MidnightWhite)
                    OutlinedTextField(
                        value = state.draftText,
                        onValueChange = viewModel::onDraftTextChange,
                        placeholder = { Text("Share something with your campus...", fontSize = 12.sp, color = MidnightMuted) },
                        shape = RoundedCornerShape(9.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MidnightInputBg,
                            unfocusedContainerColor = MidnightInputBg,
                            focusedBorderColor = MidnightCrimson,
                            unfocusedBorderColor = MidnightInputBorder,
                            focusedTextColor = MidnightWhite,
                            unfocusedTextColor = MidnightWhite
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    // Category selector for composer
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BUZZ_CATEGORIES.forEach { cat ->
                            BubblyToggleChip(
                                label = cat,
                                selected = state.draftCategory == cat,
                                onClick = { viewModel.onDraftCategoryChange(cat) }
                            )
                        }
                    }
                    Text(
                        text = "Community Guidelines: No NSFW, explicit media, harassment, or spam.",
                        fontSize = 10.sp,
                        color = MidnightMuted
                    )
                    state.selectedMediaLabel?.let { label ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x22ED2638))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(label, fontSize = 11.sp, color = MidnightPink, fontWeight = FontWeight.Bold)
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Remove media",
                                tint = MidnightWhite,
                                modifier = Modifier.size(14.dp).clickable { viewModel.onMediaSelected(null, null) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                shape = RoundedCornerShape(9.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, tint = MidnightPink, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Image", fontSize = 11.sp, color = MidnightWhite)
                            }
                            OutlinedButton(
                                onClick = {
                                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                },
                                shape = RoundedCornerShape(9.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.Videocam, contentDescription = null, tint = MidnightPink, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Video", fontSize = 11.sp, color = MidnightWhite)
                            }
                        }
                        MidnightActionButton(
                            text = if (state.isPosting) "Posting…" else "Post ↗",
                            enabled = !state.isPosting,
                            onClick = viewModel::submitPost
                        )
                    }
                }
            }
        }

        // Two Feed Menus: Campus Feed (with compact dropdown selector) | Following
        item {
            var campusMenuOpen by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BubblyToggleChip(
                    label = "Campus Feed",
                    selected = state.activeScope == "campus",
                    onClick = { viewModel.selectScope("campus") },
                    modifier = Modifier.weight(1f)
                )
                BubblyToggleChip(
                    label = "Following",
                    selected = state.activeScope == "following",
                    onClick = { viewModel.selectScope("following") },
                    modifier = Modifier.weight(1f)
                )
                if (state.activeScope == "campus") {
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MidnightInputBg)
                                .border(1.dp, MidnightHeroBorder, RoundedCornerShape(50))
                                .clickable { campusMenuOpen = true }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MidnightPink,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = state.selectedCampus,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MidnightWhite,
                                maxLines = 1
                            )
                            Icon(
                                Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Choose campus",
                                tint = MidnightMuted,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = campusMenuOpen,
                            onDismissRequest = { campusMenuOpen = false },
                            containerColor = MidnightCardStart
                        ) {
                            AmritaCampuses.all.forEach { campus ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = campus.name,
                                            color = if (state.selectedCampus.equals(campus.name, ignoreCase = true)) {
                                                MidnightPink
                                            } else {
                                                MidnightWhite
                                            },
                                            fontWeight = if (state.selectedCampus.equals(campus.name, ignoreCase = true)) {
                                                FontWeight.Bold
                                            } else {
                                                FontWeight.Normal
                                            },
                                            fontSize = 13.sp
                                        )
                                    },
                                    onClick = {
                                        campusMenuOpen = false
                                        viewModel.selectCampusFilter(campus.name)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sort controls: Newest | Highest Likes | By Category
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MidnightEyebrow("SORT")
                listOf(
                    "newest" to "Newest",
                    "top" to "Highest Likes",
                    "category" to "By Category"
                ).forEach { (key, label) ->
                    BubblyToggleChip(
                        label = label,
                        selected = state.selectedSort == key,
                        onClick = { viewModel.onSortChange(key) }
                    )
                }
            }
        }

        // Category filter strip
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (listOf("All") + BUZZ_CATEGORIES).forEach { cat ->
                    BubblyToggleChip(
                        label = cat,
                        selected = state.selectedCategoryFilter == cat,
                        onClick = { viewModel.onCategoryFilterChange(cat) }
                    )
                }
            }
        }

        if (state.isLoading) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MidnightCrimson)
                }
            }
        } else if (state.posts.isEmpty()) {
            item {
                EmptyStateCard(
                    title = if (state.activeScope == "following") "No posts from friends yet" else "No buzz on ${state.selectedCampus} yet",
                    subtitle = if (state.activeScope == "following") {
                        "Tap the add-friend icon above to follow classmates by Kampus ID or QR code."
                    } else {
                        "Be the first to share a thought, photo, or video with your campus!"
                    }
                )
            }
        } else {
            items(state.posts, key = { it.id }) { post ->
                BuzzPostCard(
                    post = post,
                    backendBaseUrl = state.backendBaseUrl,
                    onLike = { viewModel.toggleLike(post.id) },
                    onDislike = { viewModel.toggleDislike(post.id) },
                    onReport = { reportingPost = post },
                    onFollow = { viewModel.sendFollowRequest(post.authorKkId) }
                )
            }
        }

        item { Spacer(Modifier.height(14.dp)) }
    }

    if (showMyQr) {
        MyQrCodeDialog(
            kkId = state.myProfile.kkId.ifBlank { "KK-26-000000" },
            displayName = state.myProfile.displayName.ifBlank { "Student" },
            campus = state.selectedCampus,
            onDismiss = { showMyQr = false }
        )
    }

    if (showFollowDialog) {
        FollowFriendDialog(
            onDismiss = { showFollowDialog = false },
            onSendRequest = { kkId ->
                showFollowDialog = false
                viewModel.sendFollowRequest(kkId)
            }
        )
    }

    reportingPost?.let { target ->
        ReportPostDialog(
            onDismiss = { reportingPost = null },
            onSubmit = { reason, details ->
                reportingPost = null
                viewModel.reportPost(target.id, reason, details)
            }
        )
    }
}

@Composable
private fun BuzzPostCard(
    post: BuzzPostDto,
    backendBaseUrl: String,
    onLike: () -> Unit,
    onDislike: () -> Unit,
    onReport: () -> Unit,
    onFollow: () -> Unit
) {
    val context = LocalContext.current
    BubblyCard {
        Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(MidnightCrimsonBright, MidnightAvatarEnd))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            post.authorName.take(1).uppercase(),
                            fontWeight = FontWeight.ExtraBold,
                            color = MidnightWhite,
                            fontSize = 13.sp
                        )
                    }
                    Column {
                        Text(post.authorName, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MidnightWhite)
                        Text("${post.authorKkId} · ${post.campus}", fontSize = 10.sp, color = MidnightMuted)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    MidnightPill(
                        text = post.category.uppercase(),
                        textColor = MidnightPink,
                        bgColor = Color(0x22ED2638)
                    )
                    if (!post.isMine && !post.isFollowingAuthor) {
                        MidnightPill(
                            text = "+ FOLLOW",
                            modifier = Modifier.clickable(onClick = onFollow)
                        )
                    } else if (post.isFollowingAuthor) {
                        MidnightPill(text = "FOLLOWING", textColor = MidnightMuted, bgColor = MidnightCardStart)
                    }
                }
            }

            if (post.text.isNotBlank()) {
                Text(post.text, fontSize = 13.sp, color = MidnightWhite, lineHeight = 19.sp)
            }

            if (post.mediaType == "IMAGE" && !post.mediaUrl.isNullOrBlank()) {
                val fullUrl = "$backendBaseUrl${post.mediaUrl}"
                var bitmap by remember(fullUrl) { mutableStateOf<android.graphics.Bitmap?>(null) }
                LaunchedEffect(fullUrl) {
                    bitmap = withContext(Dispatchers.IO) {
                        runCatching {
                            URL(fullUrl).openStream().use { BitmapFactory.decodeStream(it) }
                        }.getOrNull()
                    }
                }
                bitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Post image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            } else if (post.mediaType == "VIDEO" && !post.mediaUrl.isNullOrBlank()) {
                val fullUrl = "$backendBaseUrl${post.mediaUrl}"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MidnightInputBg)
                        .border(1.dp, MidnightHeroBorder, RoundedCornerShape(12.dp))
                        .clickable {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(fullUrl)).apply {
                                    setDataAndType(Uri.parse(fullUrl), "video/*")
                                }
                                context.startActivity(intent)
                            }
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = MidnightCrimsonBright, modifier = Modifier.size(30.dp))
                    Column {
                        Text("Video attachment", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Tap to watch", fontSize = 11.sp, color = MidnightMuted)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (post.likedByMe) Color(0x44ED2638) else Color(0x22ED2638))
                            .clickable(onClick = onLike)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (post.likedByMe) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Like",
                            tint = MidnightPink,
                            modifier = Modifier.size(14.dp)
                        )
                        Text("${post.likesCount}", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = MidnightPink)
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (post.dislikedByMe) Color(0x33FFFFFF) else Color(0x14FFFFFF))
                            .clickable(onClick = onDislike)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (post.dislikedByMe) Icons.Rounded.ThumbDown else Icons.Rounded.ThumbDownOffAlt,
                            contentDescription = "Dislike",
                            tint = if (post.dislikedByMe) MidnightWhite else MidnightMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            "${post.dislikesCount}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (post.dislikedByMe) MidnightWhite else MidnightMuted
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0x14FFFFFF))
                        .clickable(onClick = onReport)
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = "Report post",
                        tint = MidnightMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Text("Report", fontSize = 10.sp, color = MidnightMuted, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun ReportPostDialog(
    onDismiss: () -> Unit,
    onSubmit: (reason: String, details: String) -> Unit
) {
    val reasons = listOf(
        "NSFW / Explicit Content",
        "Harassment / Hate",
        "Spam / Scam",
        "Misinformation",
        "Other"
    )
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightCardStart,
        shape = RoundedCornerShape(17.dp),
        title = {
            Column {
                MidnightEyebrow("SAFETY & MODERATION")
                Text("Report Post", fontWeight = FontWeight.ExtraBold, color = MidnightWhite)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Posts with 3+ reports are automatically hidden while reviewed.",
                    fontSize = 11.sp,
                    color = MidnightMuted
                )
                reasons.forEach { reason ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selectedReason == reason) Color(0x33ED2638) else MidnightInputBg)
                            .border(
                                1.dp,
                                if (selectedReason == reason) MidnightCrimson else MidnightInputBorder,
                                RoundedCornerShape(9.dp)
                            )
                            .clickable { selectedReason = reason }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = reason,
                            fontSize = 12.sp,
                            fontWeight = if (selectedReason == reason) FontWeight.Bold else FontWeight.Normal,
                            color = MidnightWhite
                        )
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    placeholder = { Text("Optional context...", fontSize = 12.sp, color = MidnightMuted) },
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            MidnightActionButton("Submit Report", onClick = { onSubmit(selectedReason, details) })
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MidnightMuted) }
        }
    )
}

@Composable
fun MyQrCodeDialog(
    kkId: String,
    displayName: String,
    campus: String,
    onDismiss: () -> Unit
) {
    val payload = QrUtils.buildFollowPayload(kkId, campus)
    val qrBitmap = remember(payload) { QrUtils.generateQrBitmap(payload, 520) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightCardStart,
        shape = RoundedCornerShape(17.dp),
        title = {
            Column {
                MidnightEyebrow("SHARE TO CONNECT")
                Text("YOUR QR CODE", fontWeight = FontWeight.ExtraBold, color = MidnightWhite)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                qrBitmap?.let { bmp ->
                    Box(
                        modifier = Modifier
                            .size(210.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .padding(10.dp)
                    ) {
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = "Your QR code", modifier = Modifier.fillMaxSize())
                    }
                }
                Text(displayName, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MidnightWhite)
                MidnightPill(kkId)
                Text("Friends can scan this QR or enter $kkId to follow you.", fontSize = 11.sp, color = MidnightMuted)
            }
        },
        confirmButton = {
            MidnightActionButton("Close", onClick = onDismiss)
        }
    )
}

@Composable
private fun FollowFriendDialog(
    onDismiss: () -> Unit,
    onSendRequest: (String) -> Unit
) {
    val context = LocalContext.current
    var inputId by remember { mutableStateOf("") }
    var scanError by remember { mutableStateOf<String?>(null) }

    val qrImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val decoded = runCatching {
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it)
                }?.let(QrUtils::decodeQrFromBitmap)
            }.getOrNull()
            if (!decoded.isNullOrBlank()) {
                inputId = QrUtils.extractKkId(decoded)
                scanError = null
            } else {
                scanError = "No QR code detected in that image."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightCardStart,
        shape = RoundedCornerShape(17.dp),
        title = {
            Column {
                MidnightEyebrow("CONNECT WITH FRIENDS")
                Text("Follow by ID or QR", fontWeight = FontWeight.ExtraBold, color = MidnightWhite)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = inputId,
                    onValueChange = { inputId = it; scanError = null },
                    label = { Text("Kampus Kapsule ID") },
                    placeholder = { Text("KK-26-483921") },
                    singleLine = true,
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        qrImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = MidnightPink, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Scan QR from Image", color = MidnightWhite)
                }
                scanError?.let { Text(it, color = MidnightPink, fontSize = 11.sp) }
            }
        },
        confirmButton = {
            MidnightActionButton("Send Request", onClick = { onSendRequest(inputId) })
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MidnightMuted) }
        }
    )
}
