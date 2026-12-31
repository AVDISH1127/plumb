package com.example.feedback

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioManager
import android.media.ToneGenerator
import android.app.NotificationManager
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * User-configurable feedback preferences for intentional save/add successes.
 * Tones are strictly optional, non-musical, system-style acknowledgements — never ambient.
 */
data class PlumbFeedbackPreferences(
    val hapticsEnabled: Boolean = true,
    val tonesEnabled: Boolean = false
)

class PlumbFeedbackPreferencesStore internal constructor(
    private val prefs: SharedPreferences
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    fun load(): PlumbFeedbackPreferences = PlumbFeedbackPreferences(
        hapticsEnabled = prefs.getBoolean(KEY_HAPTICS_ENABLED, true),
        tonesEnabled = prefs.getBoolean(KEY_TONES_ENABLED, false)
    )

    fun save(value: PlumbFeedbackPreferences) {
        prefs.edit()
            .putBoolean(KEY_HAPTICS_ENABLED, value.hapticsEnabled)
            .putBoolean(KEY_TONES_ENABLED, value.tonesEnabled)
            .apply()
    }

    fun update(transform: (PlumbFeedbackPreferences) -> PlumbFeedbackPreferences): PlumbFeedbackPreferences {
        val next = transform(load())
        save(next)
        return next
    }

    companion object {
        internal const val PREFS_NAME = "plumb_feedback_prefs_v1"
        internal const val KEY_HAPTICS_ENABLED = "success_haptics_enabled"
        internal const val KEY_TONES_ENABLED = "success_tones_enabled"
    }
}

/**
 * Pure gating policy for optional success feedback tones and haptics.
 * Easily unit-tested without audio hardware.
 */
object PlumbFeedbackPolicy {
    fun shouldPlayTone(
        tonesEnabled: Boolean,
        ringerMode: Int,
        interruptionFilter: Int?,
        systemStreamVolume: Int
    ): Boolean {
        if (!tonesEnabled) return false
        if (ringerMode != AudioManager.RINGER_MODE_NORMAL) return false
        if (systemStreamVolume <= 0) return false
        if (interruptionFilter != null && interruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) {
            return false
        }
        return true
    }

    fun shouldPerformHaptic(
        hapticsEnabled: Boolean,
        systemHapticsEnabled: Boolean
    ): Boolean = hapticsEnabled && systemHapticsEnabled
}

/**
 * Plays subtle native haptics and an optional short non-musical system acknowledgement tone
 * strictly on intentional user successes. Uses zero audio assets and zero external libraries.
 */
class PlumbFeedbackController(private val context: Context) {
    private val appContext = context.applicationContext

    fun performSuccessFeedback(
        view: View?,
        prefs: PlumbFeedbackPreferences,
        scope: CoroutineScope? = null
    ) {
        val systemHaptics = runCatching {
            Settings.System.getInt(appContext.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0
        }.getOrDefault(true)

        if (view != null && PlumbFeedbackPolicy.shouldPerformHaptic(prefs.hapticsEnabled, systemHaptics)) {
            runCatching {
                val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.VIRTUAL_KEY
                }
                view.performHapticFeedback(constant)
            }
        }

        if (!prefs.tonesEnabled) return

        val audioManager = runCatching {
            appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        }.getOrNull() ?: return

        val notificationManager = runCatching {
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        }.getOrNull()

        val ringerMode = runCatching { audioManager.ringerMode }.getOrDefault(AudioManager.RINGER_MODE_SILENT)
        val systemVol = runCatching { audioManager.getStreamVolume(AudioManager.STREAM_SYSTEM) }.getOrDefault(0)
        val interruptionFilter = runCatching {
            notificationManager?.currentInterruptionFilter
        }.getOrNull()

        if (!PlumbFeedbackPolicy.shouldPlayTone(prefs.tonesEnabled, ringerMode, interruptionFilter, systemVol)) {
            return
        }

        val playTask: suspend () -> Unit = {
            var toneGen: ToneGenerator? = null
            try {
                // Short (70ms) native non-musical acknowledgement tick on STREAM_SYSTEM at restrained volume.
                toneGen = ToneGenerator(AudioManager.STREAM_SYSTEM, 28)
                toneGen.startTone(ToneGenerator.TONE_PROP_ACK, 70)
                delay(120L)
            } catch (_: Throwable) {
                // Audio hardware may be unavailable in restricted/headless contexts; fail silently.
            } finally {
                runCatching { toneGen?.release() }
            }
        }

        if (scope != null) {
            scope.launch(Dispatchers.Default) { playTask() }
        } else {
            CoroutineScope(Dispatchers.Default).launch { playTask() }
        }
    }
}
