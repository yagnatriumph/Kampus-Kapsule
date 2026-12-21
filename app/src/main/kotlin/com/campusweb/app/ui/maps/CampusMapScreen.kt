package com.campusweb.app.ui.maps

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Domain
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.campusweb.app.R
import com.campusweb.app.data.remote.AmritaCampuses
import com.campusweb.app.data.remote.CampusPortalApi
import com.campusweb.app.data.remote.MapPresenceBlipDto
import com.campusweb.app.data.remote.MapPresenceUpdateDto
import com.campusweb.app.data.security.SecureSessionStore
import com.campusweb.app.ui.components.BubblyCard
import com.campusweb.app.ui.components.BubblyIconBadge
import com.campusweb.app.ui.components.BubblyIconButton
import com.campusweb.app.ui.components.BubblyToggleChip
import com.campusweb.app.ui.components.MidnightActionButton
import com.campusweb.app.ui.components.MidnightEyebrow
import com.campusweb.app.ui.components.MidnightPill
import com.campusweb.app.ui.theme.MidnightCrimson
import com.campusweb.app.ui.theme.MidnightCrimsonBright
import com.campusweb.app.ui.theme.MidnightHeroBorder
import com.campusweb.app.ui.theme.MidnightMuted
import com.campusweb.app.ui.theme.MidnightPink
import com.campusweb.app.ui.theme.MidnightWhite
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import javax.inject.Inject
import kotlin.math.roundToInt

private val SpideyRadarGreen = Color(0xFF56C97C)
private val SpideyRadarRed = Color(0xFFED2638)
private const val CAMPUS_GEOFENCE_METERS = 2500f

private data class CampusAtlasProfile(
    val tintColor: Color,
    val mirrorX: Boolean,
    val tagline: String,
    val mainName: String,
    val libName: String,
    val labName: String
)

private fun atlasProfileFor(campusName: String): CampusAtlasProfile = when (campusName.lowercase()) {
    "amritapuri" -> CampusAtlasProfile(Color(0x2800A896), false, "Backwater Coastal Campus", "Amritapuri Prayer Hall", "Central Coastal Library", "Amrita Cyber & AI Labs")
    "bengaluru" -> CampusAtlasProfile(Color(0x286C5CE7), true, "Tech Valley Campus", "Kasavanahalli Quad", "Bengaluru Knowledge Center", "Innovation & Cloud Labs")
    "coimbatore" -> CampusAtlasProfile(Color(0x28F39C12), false, "Ettimadai Foothills Campus", "AB1 Academic Courtyard", "Ettimadai Central Library", "Robotics & Aero Labs")
    "kochi" -> CampusAtlasProfile(Color(0x2800B4D8), true, "Health Sciences Campus", "AIMS Main Atrium", "Medical Sciences Library", "Clinical Research Labs")
    "chennai" -> CampusAtlasProfile(Color(0x28E74C3C), false, "Vengal Engineering Campus", "Chennai Central Plaza", "Vengal Central Library", "Embedded & VLSI Labs")
    "amaravati" -> CampusAtlasProfile(Color(0x28ED2638), false, "Capital Region Campus", "Central Amphitheater & Pond", "Central Library", "Computing & Research Labs")
    "mysuru" -> CampusAtlasProfile(Color(0x282ECC71), true, "Bogadi Heritage Campus", "Mysuru Main Lawn", "Heritage Reading Hall", "Computing & Media Labs")
    "asas kochi" -> CampusAtlasProfile(Color(0x289B59B6), true, "Brahmasthanam Campus", "ASAS Courtyard", "Brahmasthanam Library", "Arts & Media Studios")
    else -> CampusAtlasProfile(Color(0x28E67E22), false, "Management Campus", "B School Main Block", "Management Library", "Analytics Lab")
}

private fun landmarksFor(campusName: String): List<CampusLandmark> {
    val p = atlasProfileFor(campusName)
    return listOf(
        CampusLandmark("main", p.mainName, "Heart of Campus", "Primary gathering court and central hub at Amrita $campusName.", Icons.Rounded.Domain, 0.50f, 0.49f),
        CampusLandmark("library", p.libName, "Academics", "Quiet reading halls, digital journals, and OPAC book search desks.", Icons.Rounded.AutoStories, if (p.mirrorX) 0.70f else 0.30f, 0.30f),
        CampusLandmark("labs", p.labName, "Labs", "Practical engineering, computing, and research laboratories.", Icons.Rounded.Biotech, if (p.mirrorX) 0.28f else 0.72f, 0.49f),
        CampusLandmark("auditorium", "$campusName Auditorium", "Events", "Convocations, cultural fests, hackathons, and guest lectures.", Icons.Rounded.TheaterComedy, if (p.mirrorX) 0.81f else 0.19f, 0.67f),
        CampusLandmark("cafe", "Campus Canteen & Plaza", "Dining", "Main food court, coffee kiosk, and evening hangout lawn.", Icons.Rounded.Restaurant, 0.50f, 0.68f),
        CampusLandmark("hostel", "Student Hostels", "Residence", "Residential blocks, common rooms, and study lounges.", Icons.Rounded.Home, if (p.mirrorX) 0.27f else 0.73f, 0.79f),
        CampusLandmark("sports", "Sports Grounds", "Athletics", "Football turf, basketball courts, and outdoor running track.", Icons.Rounded.SportsSoccer, 0.51f, 0.17f)
    )
}

private data class CampusLandmark(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val icon: ImageVector,
    val xFraction: Float,
    val yFraction: Float
)

private val CAMPUS_LANDMARKS = listOf(
    CampusLandmark(
        id = "main",
        name = "Central Amphitheater & Pond",
        category = "Heart of Campus",
        description = "Circular water court and stepped gathering ring connecting the main academic blocks.",
        icon = Icons.Rounded.Domain,
        xFraction = 0.50f,
        yFraction = 0.49f
    ),
    CampusLandmark(
        id = "library",
        name = "Central Library",
        category = "Academics",
        description = "Quiet reading halls, digital journals, and OPAC book search desks.",
        icon = Icons.Rounded.AutoStories,
        xFraction = 0.30f,
        yFraction = 0.30f
    ),
    CampusLandmark(
        id = "labs",
        name = "Computing & Research Labs",
        category = "Labs",
        description = "AI, systems, robotics, and core engineering practical laboratories.",
        icon = Icons.Rounded.Biotech,
        xFraction = 0.72f,
        yFraction = 0.49f
    ),
    CampusLandmark(
        id = "auditorium",
        name = "Main Auditorium",
        category = "Events",
        description = "Convocations, cultural fests, hackathons, and guest lectures.",
        icon = Icons.Rounded.TheaterComedy,
        xFraction = 0.19f,
        yFraction = 0.67f
    ),
    CampusLandmark(
        id = "cafe",
        name = "Campus Canteen & Plaza",
        category = "Dining",
        description = "Main food court, coffee kiosk, and evening hangout lawn.",
        icon = Icons.Rounded.Restaurant,
        xFraction = 0.50f,
        yFraction = 0.68f
    ),
    CampusLandmark(
        id = "hostel",
        name = "Student Hostels",
        category = "Residence",
        description = "Residential blocks, common rooms, and late-night study lounges.",
        icon = Icons.Rounded.Home,
        xFraction = 0.73f,
        yFraction = 0.79f
    ),
    CampusLandmark(
        id = "sports",
        name = "Sports Grounds",
        category = "Athletics",
        description = "Football turf, basketball courts, and outdoor running track.",
        icon = Icons.Rounded.SportsSoccer,
        xFraction = 0.51f,
        yFraction = 0.17f
    )
)

@HiltViewModel
class MapTrackerViewModel @Inject constructor(
    private val sessionStore: SecureSessionStore,
    private val okHttpClient: OkHttpClient,
    private val json: Json
) : ViewModel() {
    private val _peerBlips = MutableStateFlow<List<MapPresenceBlipDto>>(emptyList())
    val peerBlips: StateFlow<List<MapPresenceBlipDto>> = _peerBlips.asStateFlow()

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

    fun syncPresence(campus: String, visible: Boolean, xFraction: Float, yFraction: Float) {
        viewModelScope.launch {
            val (api, bearer) = apiAndBearer() ?: return@launch
            runCatching {
                api.updateMapPresence(
                    bearer,
                    MapPresenceUpdateDto(campus = campus, visible = visible, xFraction = xFraction, yFraction = yFraction)
                )
            }
            refreshPeers(campus)
        }
    }

    fun refreshPeers(campus: String) {
        viewModelScope.launch {
            val (api, bearer) = apiAndBearer() ?: return@launch
            val list = runCatching {
                val r = api.getMapPresence(bearer, campus)
                if (r.isSuccessful) r.body().orEmpty() else emptyList()
            }.getOrDefault(emptyList())
            _peerBlips.value = list
        }
    }
}

@Composable
fun CampusMapScreen(
    initialCampusName: String,
    modifier: Modifier = Modifier,
    onZoomChanged: (Boolean) -> Unit = {},
    trackerViewModel: MapTrackerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val peerBlips by trackerViewModel.peerBlips.collectAsStateWithLifecycle()
    var selectedCampus by remember(initialCampusName) {
        mutableStateOf(AmritaCampuses.findByName(initialCampusName) ?: AmritaCampuses.all.first())
    }
    val atlasProfile = remember(selectedCampus.name) { atlasProfileFor(selectedCampus.name) }
    val campusLandmarks = remember(selectedCampus.name) { landmarksFor(selectedCampus.name) }
    var selectedLandmark by remember(selectedCampus.name) { mutableStateOf(campusLandmarks.first()) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    var hasLocationPermission by remember { mutableStateOf(hasLocationPerm(context)) }
    var isVisibleToAll by remember { mutableStateOf(false) } // Ghost mode by default for privacy
    var lastLocation by remember { mutableStateOf<Location?>(null) }

    val distanceToSelectedMeters = remember(lastLocation, selectedCampus.name) {
        lastLocation?.let { loc ->
            val out = FloatArray(1)
            Location.distanceBetween(loc.latitude, loc.longitude, selectedCampus.latitude, selectedCampus.longitude, out)
            out[0]
        }
    }
    val isUserOnSelectedCampus = distanceToSelectedMeters != null && distanceToSelectedMeters <= CAMPUS_GEOFENCE_METERS
    val userFraction = remember(lastLocation, selectedCampus.name, atlasProfile.mirrorX) {
        lastLocation?.let { loc ->
            val (fx, fy) = mapLatLngToCampusFraction(loc, selectedCampus.latitude, selectedCampus.longitude)
            (if (atlasProfile.mirrorX) 1f - fx else fx) to fy
        } ?: (0.5f to 0.5f)
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (granted) {
            lastLocation = readLastLocation(context)
        }
    }

    // Prompt location access when opening Maps if not yet granted
    LaunchedEffect(Unit) {
        if (!hasLocationPermission) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else {
            lastLocation = readLastLocation(context)
        }
    }

    // Only broadcast anonymous Spidey Tracker presence if physically inside this campus geofence
    LaunchedEffect(selectedCampus.name, isVisibleToAll, hasLocationPermission, isUserOnSelectedCampus, userFraction) {
        while (true) {
            if (hasLocationPermission) {
                lastLocation = readLastLocation(context)
            }
            if (isVisibleToAll && hasLocationPermission && isUserOnSelectedCampus) {
                trackerViewModel.syncPresence(selectedCampus.name, true, userFraction.first, userFraction.second)
            } else {
                trackerViewModel.syncPresence(selectedCampus.name, false, userFraction.first, userFraction.second)
            }
            delay(20_000L)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 17.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    MidnightEyebrow("SPIDEY TRACKER · CAMPUS ATLAS")
                    Text(
                        text = buildAnnotatedString {
                            append("Find your way")
                            withStyle(SpanStyle(color = MidnightCrimson)) { append(".") }
                        },
                        fontSize = 29.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MidnightWhite,
                        letterSpacing = (-1.1).sp
                    )
                    Text(
                        text = "${atlasProfile.tagline} · Tap any pin for directions.",
                        fontSize = 11.sp,
                        color = MidnightMuted
                    )
                }
                BubblyIconButton(
                    icon = Icons.Rounded.MyLocation,
                    contentDescription = "Locate & Reset Zoom",
                    onClick = {
                        scale = 1f
                        offsetX = 0f
                        offsetY = 0f
                        onZoomChanged(false)
                        if (!hasLocationPermission) {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        } else {
                            lastLocation = readLastLocation(context)
                        }
                    },
                    size = 36.dp
                )
            }
        }

        // Visibility / Ghost Mode toggle row + campus selector strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(if (!isVisibleToAll) Color(0x33ED2638) else Color(0x18FFFFFF))
                        .border(
                            1.dp,
                            if (!isVisibleToAll) MidnightCrimson else MidnightHeroBorder,
                            RoundedCornerShape(50)
                        )
                        .clickable { isVisibleToAll = false }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        tint = if (!isVisibleToAll) MidnightPink else MidnightMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        "Ghost Mode",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (!isVisibleToAll) MidnightWhite else MidnightMuted
                    )
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(if (isVisibleToAll) Color(0x2856C97C) else Color(0x18FFFFFF))
                        .border(
                            1.dp,
                            if (isVisibleToAll) SpideyRadarGreen else MidnightHeroBorder,
                            RoundedCornerShape(50)
                        )
                        .clickable {
                            if (!hasLocationPermission) {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                            isVisibleToAll = true
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = if (isVisibleToAll) SpideyRadarGreen else MidnightMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        "Visible (Anon)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isVisibleToAll) MidnightWhite else MidnightMuted
                    )
                }
            }
        }

        // Campus selector strip
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AmritaCampuses.all.forEach { campus ->
                    BubblyToggleChip(
                        label = campus.name,
                        selected = selectedCampus.name == campus.name,
                        onClick = { selectedCampus = campus }
                    )
                }
            }
        }

        // Stylized Midnight Edition Illustrated Campus Map with Spidey Tracker Radar Overlay
        item {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(440.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF080809))
                    .border(1.dp, MidnightHeroBorder, RoundedCornerShape(18.dp))
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, 3f)
                            val maxOffsetX = (size.width * (nextScale - 1f)) / 2f
                            val maxOffsetY = (size.height * (nextScale - 1f)) / 2f
                            scale = nextScale
                            offsetX = (offsetX + pan.x).coerceIn(-maxOffsetX, maxOffsetX)
                            offsetY = (offsetY + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
                            onZoomChanged(nextScale > 1.02f)
                        }
                    }
            ) {
                val density = LocalDensity.current
                val boxWidthPx = constraints.maxWidth.toFloat()
                val boxHeightPx = constraints.maxHeight.toFloat()

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offsetX
                            translationY = offsetY
                        }
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.campus_map_art),
                        contentDescription = "Illustrated map of ${selectedCampus.name} campus",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = if (atlasProfile.mirrorX) -1f else 1f
                            }
                    )

                    // Campus-specific atmosphere tint so every campus feels distinct
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(atlasProfile.tintColor)
                    )

                    // Subtle vignette
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color.Transparent, Color(0x55080809))
                                )
                            )
                    )

                    // Anonymous visible peer Spidey Tracker blips (NO names or IDs!)
                    peerBlips.forEach { blip ->
                        val blipSizePx = with(density) { 26.dp.toPx() }
                        SpideyTrackerBlinker(
                            color = SpideyRadarGreen,
                            size = 26.dp,
                            modifier = Modifier.offset {
                                IntOffset(
                                    x = (blip.xFraction * boxWidthPx - blipSizePx / 2f).roundToInt(),
                                    y = (blip.yFraction * boxHeightPx - blipSizePx / 2f).roundToInt()
                                )
                            }
                        )
                    }

                    // User's own Spidey Tracker blinker ONLY when physically inside this campus geofence!
                    if (hasLocationPermission && isUserOnSelectedCampus) {
                        val userSizePx = with(density) { 36.dp.toPx() }
                        SpideyTrackerBlinker(
                            color = if (isVisibleToAll) SpideyRadarGreen else SpideyRadarRed,
                            size = 36.dp,
                            isSelf = true,
                            modifier = Modifier.offset {
                                IntOffset(
                                    x = (userFraction.first * boxWidthPx - userSizePx / 2f).roundToInt(),
                                    y = (userFraction.second * boxHeightPx - userSizePx / 2f).roundToInt()
                                )
                            }
                        )
                    }

                    // Interactive Landmark Pins (tailored to selected campus)
                    campusLandmarks.forEach { landmark ->
                        val isSelected = selectedLandmark.id == landmark.id
                        val pinSizePx = with(density) { (if (isSelected) 34.dp else 28.dp).toPx() }
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        x = (landmark.xFraction * boxWidthPx - pinSizePx / 2f).roundToInt(),
                                        y = (landmark.yFraction * boxHeightPx - pinSizePx / 2f).roundToInt()
                                    )
                                }
                                .size(if (isSelected) 34.dp else 28.dp)
                                .shadow(if (isSelected) 12.dp else 4.dp, CircleShape)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MidnightCrimsonBright else Color(0xDD1A0F12)
                                )
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MidnightWhite else MidnightPink,
                                    shape = CircleShape
                                )
                                .clickable { selectedLandmark = landmark },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = landmark.icon,
                                contentDescription = landmark.name,
                                tint = MidnightWhite,
                                modifier = Modifier.size(if (isSelected) 18.dp else 14.dp)
                            )
                        }
                    }
                }

                // Floating Spidey status badge
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MidnightPill(
                        text = "${selectedCampus.name.uppercase()} · ${(scale * 100).toInt()}%",
                        textColor = MidnightWhite,
                        bgColor = Color(0xCC160B0E)
                    )
                    MidnightPill(
                        text = when {
                            !hasLocationPermission -> "GPS OFF"
                            !isUserOnSelectedCampus -> "OUTSIDE ${selectedCampus.name.uppercase()}"
                            isVisibleToAll -> "VISIBLE · ${peerBlips.size + 1}"
                            else -> "GHOST MODE"
                        },
                        textColor = if (isVisibleToAll && isUserOnSelectedCampus) SpideyRadarGreen else MidnightPink,
                        bgColor = Color(0xCC160B0E)
                    )
                }

                if (hasLocationPermission && !isUserOnSelectedCampus) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                    ) {
                        MidnightPill(
                            text = "YOU ARE NOT AT ${selectedCampus.name.uppercase()}",
                            textColor = MidnightMuted,
                            bgColor = Color(0xDD160B0E)
                        )
                    }
                }
            }
        }

        // Selected Landmark Inspector Card with Directions action right on it
        item {
            BubblyCard(borderColor = MidnightHeroBorder) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BubblyIconBadge(selectedLandmark.icon, tint = MidnightPink, size = 40.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        MidnightEyebrow(selectedLandmark.category.uppercase())
                        Text(
                            text = selectedLandmark.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MidnightWhite
                        )
                        Text(
                            text = selectedLandmark.description,
                            fontSize = 11.sp,
                            color = MidnightMuted
                        )
                    }
                    MidnightActionButton(
                        text = "Directions ↗",
                        onClick = {
                            val q = Uri.encode("${selectedLandmark.name}, Amrita ${selectedCampus.name}")
                            val gmm = Uri.parse(
                                "geo:${selectedCampus.latitude},${selectedCampus.longitude}?q=$q"
                            )
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, gmm))
                            }
                        }
                    )
                }
            }
        }

        // Quick Landmark Jump Chips
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                campusLandmarks.forEach { lm ->
                    BubblyToggleChip(
                        label = lm.name.substringBefore(" &").substringBefore(" "),
                        selected = selectedLandmark.id == lm.id,
                        onClick = { selectedLandmark = lm }
                    )
                }
            }
        }

        item { Spacer(Modifier.height(10.dp)) }
    }
}

/**
 * Custom Spidey Tracker radar blinker with pulsing rings and a minimal spider emblem.
 * Never displays names or identifiers — purely anonymous spatial presence.
 */
@Composable
private fun SpideyTrackerBlinker(
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    isSelf: Boolean = false
) {
    val transition = rememberInfiniteTransition(label = "spidey_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isSelf) 1400 else 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxR = this.size.minDimension / 2f
            val coreR = maxR * 0.56f

            // Pulsing radar ring
            drawCircle(
                color = color.copy(alpha = (1f - pulse) * 0.65f),
                radius = coreR + (maxR - coreR) * pulse,
                center = c,
                style = Stroke(width = 2.dp.toPx())
            )
            // Outer dark outline + radar disc
            drawCircle(color = Color(0xFF0A0A0D), radius = coreR + 1.5.dp.toPx(), center = c)
            drawCircle(color = color, radius = coreR, center = c)

            // Stylized spider body + legs (black silhouette like Spidey Tracker)
            val bodyColor = Color(0xFF0D0D10)
            drawCircle(color = bodyColor, radius = coreR * 0.24f, center = Offset(c.x, c.y + coreR * 0.14f))
            drawCircle(color = bodyColor, radius = coreR * 0.16f, center = Offset(c.x, c.y - coreR * 0.18f))

            val legStroke = Stroke(width = (if (isSelf) 1.7.dp else 1.3.dp).toPx(), cap = StrokeCap.Round)
            val legOffsets = listOf(-0.26f, -0.06f, 0.16f, 0.34f)
            legOffsets.forEachIndexed { idx, yOff ->
                val spread = if (idx == 0 || idx == 3) 0.62f else 0.72f
                val tipY = c.y + coreR * (if (idx < 2) yOff - 0.18f else yOff + 0.16f)
                // Left leg
                drawLine(bodyColor, Offset(c.x - coreR * 0.14f, c.y + coreR * yOff), Offset(c.x - coreR * spread, tipY), strokeWidth = legStroke.width, cap = legStroke.cap)
                // Right leg
                drawLine(bodyColor, Offset(c.x + coreR * 0.14f, c.y + coreR * yOff), Offset(c.x + coreR * spread, tipY), strokeWidth = legStroke.width, cap = legStroke.cap)
            }
        }
    }
}

private fun hasLocationPerm(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
}

@SuppressLint("MissingPermission")
private fun readLastLocation(context: Context): Location? {
    if (!hasLocationPerm(context)) return null
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    return runCatching {
        lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
    }.getOrNull()
}

private fun mapLatLngToCampusFraction(loc: Location, campusLat: Double, campusLng: Double): Pair<Float, Float> {
    // Map ~800m campus bounding box around the campus center to 0.10..0.90 of the artwork
    val spanDeg = 0.008
    val dx = ((loc.longitude - campusLng) / spanDeg).toFloat()
    val dy = ((campusLat - loc.latitude) / spanDeg).toFloat()
    return (0.5f + dx * 0.4f).coerceIn(0.10f, 0.90f) to (0.5f + dy * 0.4f).coerceIn(0.10f, 0.90f)
}
