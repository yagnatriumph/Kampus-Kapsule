package com.campusweb.app.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

data class SessionState(
    val isLoggedIn: Boolean = false,
    val username: String = "",
    val selectedCampus: String = "",
    val backendBaseUrl: String = DEFAULT_BACKEND_URL,
    val portalUrl: String = "",
    val lastSyncedAtIso: String? = null,
    val syncSource: String = "",
    val attendanceAvailable: Boolean = false,
    val marksAvailable: Boolean = false,
    val timetableAvailable: Boolean = false,
    val availabilityNotes: List<String> = emptyList()
) {
    companion object {
        // Android Emulator alias to host machine's localhost:8000
        const val DEFAULT_BACKEND_URL = "http://10.0.2.2:8000/"
    }
}

/**
 * Encrypts sensitive portal tokens and (optional) saved credentials with an
 * AES-256-GCM key stored inside AndroidKeyStore — zero plaintext passwords on disk.
 */
@Singleton
class SecureSessionStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences("kampus_secure_session", Context.MODE_PRIVATE).also {
        // Purge any legacy password key immediately — Play Store phishing/user-data compliance.
        it.edit().remove("enc_password").remove("keep_logged_in").apply()
    }

    private val _sessionState = MutableStateFlow(loadState())
    val sessionState: StateFlow<SessionState> = _sessionState.asStateFlow()

    private fun loadState(): SessionState = SessionState(
        isLoggedIn = prefs.getBoolean(KEY_LOGGED_IN, false),
        username = prefs.getString(KEY_USERNAME, "") ?: "",
        selectedCampus = prefs.getString(KEY_CAMPUS, "") ?: "",
        backendBaseUrl = prefs.getString(KEY_BACKEND_URL, SessionState.DEFAULT_BACKEND_URL)
            ?: SessionState.DEFAULT_BACKEND_URL,
        portalUrl = prefs.getString(KEY_PORTAL_URL, "") ?: "",
        lastSyncedAtIso = prefs.getString(KEY_LAST_SYNCED, null),
        syncSource = prefs.getString(KEY_SYNC_SOURCE, "") ?: "",
        attendanceAvailable = prefs.getBoolean(KEY_ATT_AVAIL, false),
        marksAvailable = prefs.getBoolean(KEY_MARKS_AVAIL, false),
        timetableAvailable = prefs.getBoolean(KEY_TT_AVAIL, false),
        availabilityNotes = (prefs.getString(KEY_NOTES, "") ?: "")
            .split("\n")
            .filter { it.isNotBlank() }
    )

    /**
     * Stores ONLY the opaque session token (encrypted via AndroidKeyStore AES-256-GCM).
     * Never accepts, stores, or persists user passwords.
     */
    fun saveLoginSession(
        token: String,
        username: String,
        campus: String,
        backendBaseUrl: String,
        portalUrl: String,
        syncedAtIso: String,
        source: String,
        attendanceAvailable: Boolean,
        marksAvailable: Boolean,
        timetableAvailable: Boolean,
        availabilityNotes: List<String>
    ) {
        prefs.edit()
            .putBoolean(KEY_LOGGED_IN, true)
            .putString(KEY_USERNAME, username.trim())
            .putString(KEY_CAMPUS, campus.trim())
            .putString(KEY_BACKEND_URL, normalizeBaseUrl(backendBaseUrl))
            .putString(KEY_PORTAL_URL, portalUrl.trim())
            .putString(KEY_LAST_SYNCED, syncedAtIso)
            .putString(KEY_SYNC_SOURCE, source)
            .putBoolean(KEY_ATT_AVAIL, attendanceAvailable)
            .putBoolean(KEY_MARKS_AVAIL, marksAvailable)
            .putBoolean(KEY_TT_AVAIL, timetableAvailable)
            .putString(KEY_NOTES, availabilityNotes.joinToString("\n"))
            .putString(KEY_ENC_TOKEN, encrypt(token))
            .apply()
        _sessionState.value = loadState()
    }

    fun updateSyncMeta(
        syncedAtIso: String,
        source: String,
        attendanceAvailable: Boolean,
        marksAvailable: Boolean,
        timetableAvailable: Boolean,
        availabilityNotes: List<String>
    ) {
        prefs.edit()
            .putString(KEY_LAST_SYNCED, syncedAtIso)
            .putString(KEY_SYNC_SOURCE, source)
            .putBoolean(KEY_ATT_AVAIL, attendanceAvailable)
            .putBoolean(KEY_MARKS_AVAIL, marksAvailable)
            .putBoolean(KEY_TT_AVAIL, timetableAvailable)
            .putString(KEY_NOTES, availabilityNotes.joinToString("\n"))
            .apply()
        _sessionState.value = loadState()
    }

    fun getToken(): String? = prefs.getString(KEY_ENC_TOKEN, null)?.let(::decrypt)

    fun clearSession() {
        val keptUrl = prefs.getString(KEY_BACKEND_URL, SessionState.DEFAULT_BACKEND_URL)
        val keptCampus = prefs.getString(KEY_CAMPUS, "")
        val keptPortal = prefs.getString(KEY_PORTAL_URL, "")
        prefs.edit()
            .clear()
            .putString(KEY_BACKEND_URL, keptUrl)
            .putString(KEY_CAMPUS, keptCampus)
            .putString(KEY_PORTAL_URL, keptPortal)
            .apply()
        _sessionState.value = loadState()
    }

    private fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim().ifEmpty { SessionState.DEFAULT_BACKEND_URL }
        return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ct = Base64.encodeToString(cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        return "$iv:$ct"
    }

    private fun decrypt(encoded: String): String? = runCatching {
        val parts = encoded.split(":")
        if (parts.size != 2) return null
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val ct = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(ct), Charsets.UTF_8)
    }.getOrNull()

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "kampus_kapsule_session_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        private const val KEY_LOGGED_IN = "is_logged_in"
        private const val KEY_USERNAME = "username"
        private const val KEY_CAMPUS = "selected_campus"
        private const val KEY_ENC_TOKEN = "enc_token"
        private const val KEY_BACKEND_URL = "backend_url"
        private const val KEY_PORTAL_URL = "portal_url"
        private const val KEY_LAST_SYNCED = "last_synced"
        private const val KEY_SYNC_SOURCE = "sync_source"
        private const val KEY_ATT_AVAIL = "att_available"
        private const val KEY_MARKS_AVAIL = "marks_available"
        private const val KEY_TT_AVAIL = "tt_available"
        private const val KEY_NOTES = "availability_notes"
    }
}
