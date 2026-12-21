package com.campusweb.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.campusweb.app.data.repository.PreferencesRepository
import com.campusweb.app.data.security.SecureSessionStore
import com.campusweb.app.domain.model.UserPreferences
import com.campusweb.app.ui.components.BubblyEmeraldBackground
import com.campusweb.app.ui.login.LoginScreen
import com.campusweb.app.ui.navigation.CampusWebAppShell
import com.campusweb.app.ui.theme.CampusWebTheme
import com.campusweb.app.ui.theme.HapticsStore
import com.campusweb.app.ui.theme.KampusHapticFeedback
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    @Inject
    lateinit var secureSessionStore: SecureSessionStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        HapticsStore.init(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#080809")),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#080809"))
        )
        setContent {
            val prefs by preferencesRepository.preferences.collectAsStateWithLifecycle(
                initialValue = UserPreferences()
            )
            val session by secureSessionStore.sessionState.collectAsStateWithLifecycle()
            val kampusHaptics = remember { KampusHapticFeedback(applicationContext) }
            CompositionLocalProvider(LocalHapticFeedback provides kampusHaptics) {
                CampusWebTheme(dynamicColor = false) {
                    BubblyEmeraldBackground {
                        if (session.isLoggedIn) {
                            CampusWebAppShell(
                                studentName = prefs.studentName,
                                selectedCampus = session.selectedCampus.ifBlank { "Amaravati" }
                            )
                        } else {
                            LoginScreen()
                        }
                    }
                }
            }
        }
    }
}
