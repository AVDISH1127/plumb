package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.viewmodel.ThemePreference

data class AppearancePreferences(
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val accentId: String = PlumbAccent.TEAL.id,
    val customAccentHex: Long = DEFAULT_CUSTOM_ACCENT_HEX,
    val backgroundStyle: PlumbBackgroundStyle = PlumbBackgroundStyle.SOFT_MESH,
    val cardSurface: PlumbCardSurface = PlumbCardSurface.TRANSLUCENT_GLASS,
    val privacyBlurEnabled: Boolean = false
) {
    val isCustomAccent: Boolean
        get() = PlumbAccent.isCustomId(accentId)

    val resolvedCustomHex: Long
        get() = PlumbAccent.parseCustomHex(accentId) ?: customAccentHex

    companion object {
        const val DEFAULT_CUSTOM_ACCENT_HEX: Long = 0xFF0D9488L
    }
}

/**
 * Persists Plumb's visual appearance preferences (theme mode, preset or custom accent,
 * drawn background style, card surface treatment, and privacy blur) across cold restarts.
 */
class AppearancePreferencesStore internal constructor(
    private val prefs: SharedPreferences
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    fun load(scopeKey: String): AppearancePreferences {
        val themeName = prefs.getString(key(scopeKey, KEY_THEME), null)
        val theme = themeName?.let { n -> ThemePreference.entries.firstOrNull { it.name == n } }
            ?: ThemePreference.SYSTEM
        val accentId = prefs.getString(key(scopeKey, KEY_ACCENT_ID), null)
            ?.takeIf { it.isNotBlank() }
            ?: PlumbAccent.TEAL.id
        val customHex = prefs.getLong(
            key(scopeKey, KEY_CUSTOM_ACCENT_HEX),
            AppearancePreferences.DEFAULT_CUSTOM_ACCENT_HEX
        )
        val bgId = prefs.getString(key(scopeKey, KEY_BACKGROUND_STYLE), null)
        val surfaceId = prefs.getString(key(scopeKey, KEY_CARD_SURFACE), null)
        val privacyBlur = prefs.getBoolean(key(scopeKey, KEY_PRIVACY_BLUR), false)

        return AppearancePreferences(
            themePreference = theme,
            accentId = accentId,
            customAccentHex = (customHex and 0xFFFFFFL) or 0xFF000000L,
            backgroundStyle = PlumbBackgroundStyle.fromId(bgId),
            cardSurface = PlumbCardSurface.fromId(surfaceId),
            privacyBlurEnabled = privacyBlur
        )
    }

    fun save(scopeKey: String, value: AppearancePreferences) {
        prefs.edit().apply {
            putString(key(scopeKey, KEY_THEME), value.themePreference.name)
            putString(key(scopeKey, KEY_ACCENT_ID), value.accentId)
            putLong(key(scopeKey, KEY_CUSTOM_ACCENT_HEX), (value.customAccentHex and 0xFFFFFFL) or 0xFF000000L)
            putString(key(scopeKey, KEY_BACKGROUND_STYLE), value.backgroundStyle.id)
            putString(key(scopeKey, KEY_CARD_SURFACE), value.cardSurface.id)
            putBoolean(key(scopeKey, KEY_PRIVACY_BLUR), value.privacyBlurEnabled)
        }.apply()
    }

    fun update(scopeKey: String, transform: (AppearancePreferences) -> AppearancePreferences): AppearancePreferences {
        val updated = transform(load(scopeKey))
        save(scopeKey, updated)
        return updated
    }

    private fun key(scopeKey: String, suffix: String): String = "${scopeKey}_$suffix"

    companion object {
        private const val PREFS_NAME = "plumb_appearance_prefs_v1"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_ACCENT_ID = "accent_id"
        private const val KEY_CUSTOM_ACCENT_HEX = "custom_accent_hex"
        private const val KEY_BACKGROUND_STYLE = "background_style"
        private const val KEY_CARD_SURFACE = "card_surface"
        private const val KEY_PRIVACY_BLUR = "privacy_blur"
    }
}
