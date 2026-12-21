package com.campusweb.app.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.campusweb.app.ui.attendance.AttendanceScreen
import com.campusweb.app.ui.buzz.BuzzScreen
import com.campusweb.app.ui.components.MidnightActionButton
import com.campusweb.app.ui.components.MidnightEyebrow
import com.campusweb.app.ui.components.MidnightHeaderBar
import com.campusweb.app.ui.home.HomeScreen
import com.campusweb.app.ui.maps.CampusMapScreen
import com.campusweb.app.ui.marks.MarksScreen
import com.campusweb.app.ui.more.MoreScreen
import com.campusweb.app.ui.theme.MidnightCrimson
import com.campusweb.app.ui.theme.MidnightDrawerBg
import com.campusweb.app.ui.theme.MidnightHeroBorder
import com.campusweb.app.ui.theme.MidnightInactiveNav
import com.campusweb.app.ui.theme.MidnightNavBg
import com.campusweb.app.ui.theme.MidnightNavBorder
import com.campusweb.app.ui.theme.MidnightPink
import com.campusweb.app.ui.theme.MidnightWhite
import com.campusweb.app.ui.timetable.TimetableScreen
import kotlinx.coroutines.launch

enum class CampusTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home),
    ATTENDANCE("attendance", "Attend", Icons.Rounded.Schedule),
    TIMETABLE("timetable", "Timetable", Icons.Rounded.CalendarMonth),
    MARKS("marks", "Marks", Icons.Rounded.AutoAwesome),
    BUZZ("buzz", "BUZZ", Icons.Rounded.Forum),
    MAPS("maps", "Maps", Icons.Rounded.MyLocation),
    MORE("more", "More", Icons.Rounded.Settings) // opened via Hamburger drawer
}

private val bottomBarTabs = listOf(
    CampusTab.HOME,
    CampusTab.ATTENDANCE,
    CampusTab.TIMETABLE,
    CampusTab.MARKS,
    CampusTab.BUZZ,
    CampusTab.MAPS
)

@Composable
fun CampusWebAppShell(
    studentName: String = "Student",
    selectedCampus: String = "Amaravati",
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { bottomBarTabs.size })
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var showingMore by remember { mutableStateOf(false) }
    var drawerOpen by remember { mutableStateOf(false) }
    var openProfileTrigger by remember { mutableStateOf(0) }
    var isMapZoomed by remember { mutableStateOf(false) }

    val activeTab = if (showingMore) CampusTab.MORE else bottomBarTabs[pagerState.currentPage]

    val initials = remember(studentName) {
        studentName.trim().split(" ").filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.first().uppercase() }.ifEmpty { "K" }
    }

    fun navigateToTab(tab: CampusTab) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        drawerOpen = false
        if (tab == CampusTab.MORE) {
            showingMore = true
        } else {
            showingMore = false
            val targetIndex = bottomBarTabs.indexOf(tab).coerceAtLeast(0)
            scope.launch { pagerState.animateScrollToPage(targetIndex) }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                MidnightHeaderBar(
                    initials = initials,
                    onOpenDrawer = { drawerOpen = true },
                    onOpenProfile = {
                        navigateToTab(CampusTab.HOME)
                        openProfileTrigger++
                    },
                    modifier = Modifier.statusBarsPadding()
                )
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MidnightNavBg)
                        .navigationBarsPadding()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MidnightNavBorder)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        bottomBarTabs.forEach { tab ->
                            val selected = activeTab == tab
                            val color = if (selected) MidnightPink else MidnightInactiveNav
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { navigateToTab(tab) }
                                    .padding(vertical = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = color,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = tab.label,
                                    fontSize = 9.sp,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = color,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            if (showingMore) {
                Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                    MoreScreen(
                        onOpenAttendance = { navigateToTab(CampusTab.ATTENDANCE) },
                        onOpenMarks = { navigateToTab(CampusTab.MARKS) }
                    )
                }
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.padding(innerPadding).fillMaxSize(),
                    userScrollEnabled = !(bottomBarTabs[pagerState.currentPage] == CampusTab.MAPS && isMapZoomed),
                    beyondViewportPageCount = 1
                ) { page ->
                    when (bottomBarTabs[page]) {
                        CampusTab.HOME -> HomeScreen(
                            onOpenAttendance = { navigateToTab(CampusTab.ATTENDANCE) },
                            onOpenTimetable = { navigateToTab(CampusTab.TIMETABLE) },
                            onOpenBuzz = { navigateToTab(CampusTab.BUZZ) },
                            openProfileTrigger = openProfileTrigger
                        )
                        CampusTab.ATTENDANCE -> AttendanceScreen()
                        CampusTab.TIMETABLE -> TimetableScreen()
                        CampusTab.MARKS -> MarksScreen()
                        CampusTab.BUZZ -> BuzzScreen()
                        CampusTab.MAPS -> CampusMapScreen(
                            initialCampusName = selectedCampus,
                            onZoomChanged = { isMapZoomed = it }
                        )
                        CampusTab.MORE -> MoreScreen(
                            onOpenAttendance = { navigateToTab(CampusTab.ATTENDANCE) },
                            onOpenMarks = { navigateToTab(CampusTab.MARKS) }
                        )
                    }
                }
            }
        }

        // Slide-out Midnight Drawer ("MORE.") matching kampus_kapsule_midnight_edition.md
        AnimatedVisibility(
            visible = drawerOpen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xBB000000))
                    .clickable { drawerOpen = false }
            )
        }
        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInHorizontally { -it },
            exit = slideOutHorizontally { -it }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(290.dp)
                    .background(MidnightDrawerBg)
                    .border(width = 1.dp, color = MidnightHeroBorder)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildAnnotatedString {
                            append("MORE")
                            withStyle(SpanStyle(color = MidnightCrimson)) { append(".") }
                        },
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MidnightWhite
                    )
                    MidnightActionButton("Close", onClick = { drawerOpen = false })
                }

                Spacer(Modifier.height(26.dp))
                MidnightEyebrow("ACADEMICS")
                Spacer(Modifier.height(6.dp))
                DrawerMenuItem(Icons.Rounded.Schedule, "Attendance Summary") { navigateToTab(CampusTab.ATTENDANCE) }
                DrawerMenuItem(Icons.Rounded.CalendarMonth, "Timetable") { navigateToTab(CampusTab.TIMETABLE) }
                DrawerMenuItem(Icons.Rounded.AutoAwesome, "Marks & Target Goal") { navigateToTab(CampusTab.MARKS) }
                DrawerMenuItem(Icons.Rounded.School, "AUMS Portal Menu") { navigateToTab(CampusTab.MORE) }

                Spacer(Modifier.height(22.dp))
                MidnightEyebrow("CAMPUS LIFE")
                Spacer(Modifier.height(6.dp))
                DrawerMenuItem(Icons.Rounded.Forum, "BUZZ Social Feed") { navigateToTab(CampusTab.BUZZ) }
                DrawerMenuItem(Icons.Rounded.MyLocation, "Campus Map ($selectedCampus)") { navigateToTab(CampusTab.MAPS) }
                DrawerMenuItem(Icons.Rounded.Event, "Events, Holidays & Settings") { navigateToTab(CampusTab.MORE) }
            }
        }
    }
}

@Composable
private fun DrawerMenuItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = MidnightCrimson, modifier = Modifier.size(18.dp))
            Text(text = label, fontSize = 13.sp, color = MidnightWhite, fontWeight = FontWeight.Medium)
        }
        HorizontalDivider(color = MidnightNavBorder, thickness = 1.dp)
    }
}
