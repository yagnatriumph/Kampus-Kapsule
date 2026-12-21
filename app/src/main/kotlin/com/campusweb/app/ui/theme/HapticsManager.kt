package com.campusweb.app.ui.theme

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

data class HapticSettings(
    val enabled: Boolean = true,
    val intensity: Float = 0.6f // 0.15f (Light) .. 1.0f (Strong)
)

/**
 * App-wide persisted haptics controller.
 * Overrides Compose's LocalHapticFeedback so every button, chip, tab, and card tap
 * respects the user's on/off toggle and exact intensity setting.
 */
object HapticsStore {
    private const val PREFS_NAME = "kampus_haptics_prefs"
    private const val KEY_ENABLED = "haptics_enabled"
    private const val KEY_INTENSITY = "haptics_intensity"

    private val _settings = MutableStateFlow(HapticSettings())
    val settings: StateFlow<HapticSettings> = _settings.asStateFlow()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _settings.value = HapticSettings(
            enabled = prefs.getBoolean(KEY_ENABLED, true),
            intensity = prefs.getFloat(KEY_INTENSITY, 0.6f).coerceIn(0.15f, 1.0f)
        )
        initialized = true
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        init(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putBoolean(KEY_ENABLED, enabled)
        }
        _settings.value = _settings.value.copy(enabled = enabled)
        if (enabled) vibrate(context, heavy = false)
    }

    fun setIntensity(context: Context, intensity: Float) {
        init(context)
        val clamped = intensity.coerceIn(0.15f, 1.0f)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putFloat(KEY_INTENSITY, clamped)
        }
        _settings.value = _settings.value.copy(intensity = clamped)
    }

    fun vibrate(context: Context, heavy: Boolean = false) {
        init(context)
        val s = _settings.value
        if (!s.enabled) return

        val vibrator = getVibrator(context.applicationContext) ?: return
        if (!vibrator.hasVibrator()) return

        val baseMs = if (heavy) 32L else 18L
        val durationMs = (baseMs * (0.5f + s.intensity * 0.8f)).roundToInt().coerceIn(8, 60).toLong()
        val amplitude = (s.intensity * (if (heavy) 255f else 220f)).roundToInt().coerceIn(1, 255)

        runCatching {
            val effect = if (vibrator.hasAmplitudeControl()) {
                VibrationEffect.createOneShot(durationMs, amplitude)
            } else {
                VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
            }
            vibrator.vibrate(effect)
        }
    }

    @Suppress("DEPRECATION")
    private fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}

class KampusHapticFeedback(private val context: Context) : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        val heavy = hapticFeedbackType == HapticFeedbackType.LongPress
        HapticsStore.vibrate(context, heavy = heavy)
    }
}
