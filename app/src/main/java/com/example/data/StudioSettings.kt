package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class StudioSettings(
    val defaultAspectRatio: String = "9:16",
    val defaultResolution: String = "1080p",
    val defaultFps: Long = 60L,
    val defaultTransitionId: String = "crossfade",
    val autoSaveEnabled: Boolean = true,
    val showGuidesByDefault: Boolean = false,
    val decoderFallbackEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
)

/**
 * Persists user studio preferences in SharedPreferences and broadcasts updates
 * in real time via StateFlow across Home, Editor, and Settings screens.
 */
class StudioSettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<StudioSettings> = _settings.asStateFlow()

    fun update(transform: (StudioSettings) -> StudioSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        save(next)
    }

    fun resetDefaults() {
        val defaults = StudioSettings()
        _settings.value = defaults
        save(defaults)
    }

    private fun load(): StudioSettings {
        val ratio = prefs.getString(KEY_ASPECT, "9:16") ?: "9:16"
        val res = prefs.getString(KEY_RESOLUTION, "1080p") ?: "1080p"
        val fps = prefs.getLong(KEY_FPS, 60L).takeIf { it in listOf(24L, 30L, 60L) } ?: 60L
        val trans = prefs.getString(KEY_TRANSITION, "crossfade") ?: "crossfade"
        return StudioSettings(
            defaultAspectRatio = ratio,
            defaultResolution = res,
            defaultFps = fps,
            defaultTransitionId = trans,
            autoSaveEnabled = prefs.getBoolean(KEY_AUTO_SAVE, true),
            showGuidesByDefault = prefs.getBoolean(KEY_SHOW_GUIDES, false),
            decoderFallbackEnabled = prefs.getBoolean(KEY_DECODER_FALLBACK, true),
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true),
        )
    }

    private fun save(s: StudioSettings) {
        prefs.edit()
            .putString(KEY_ASPECT, s.defaultAspectRatio)
            .putString(KEY_RESOLUTION, s.defaultResolution)
            .putLong(KEY_FPS, s.defaultFps)
            .putString(KEY_TRANSITION, s.defaultTransitionId)
            .putBoolean(KEY_AUTO_SAVE, s.autoSaveEnabled)
            .putBoolean(KEY_SHOW_GUIDES, s.showGuidesByDefault)
            .putBoolean(KEY_DECODER_FALLBACK, s.decoderFallbackEnabled)
            .putBoolean(KEY_HAPTICS, s.hapticsEnabled)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "framecut_studio_settings"
        const val KEY_ASPECT = "default_aspect_ratio"
        const val KEY_RESOLUTION = "default_resolution"
        const val KEY_FPS = "default_fps"
        const val KEY_TRANSITION = "default_transition"
        const val KEY_AUTO_SAVE = "auto_save_enabled"
        const val KEY_SHOW_GUIDES = "show_guides_default"
        const val KEY_DECODER_FALLBACK = "decoder_fallback_enabled"
        const val KEY_HAPTICS = "haptics_enabled"
    }
}
