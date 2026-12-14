package com.salsalvia.subsurf.data

import android.content.Context
import android.content.SharedPreferences
import com.salsalvia.subsurf.BuildConfig

/** How the app chooses between the light and the dark palette. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * Persistent app preferences: backend endpoint, appearance and Sentinel-2 catalog filters.
 */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var apiBaseUrl: String
        get() = prefs.getString(KEY_URL, null)?.takeIf { it.isNotBlank() }
            ?: BuildConfig.API_BASE_URL
        set(value) {
            prefs.edit().putString(KEY_URL, value).apply()
        }

    /**
     * Defaults to [ThemeMode.DARK]: the brand logo is luminous artwork on black, so the app opens
     * in the identity it was designed in. Users can switch to Light or follow the device.
     */
    var themeMode: ThemeMode
        get() {
            val raw = prefs.getString(KEY_THEME, null) ?: return ThemeMode.DARK
            return ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.DARK
        }
        set(value) {
            prefs.edit().putString(KEY_THEME, value.name).apply()
        }

    var catalogLookbackDays: Int
        get() = normalizeCatalogLookbackDays(
            prefs.getInt(KEY_CATALOG_LOOKBACK_DAYS, DEFAULT_CATALOG_LOOKBACK_DAYS),
        )
        set(value) {
            prefs.edit().putInt(KEY_CATALOG_LOOKBACK_DAYS, normalizeCatalogLookbackDays(value)).apply()
        }

    var catalogMaxCloudPercent: Int
        get() = normalizeCatalogMaxCloudPercent(
            prefs.getInt(KEY_CATALOG_MAX_CLOUD_PERCENT, DEFAULT_CATALOG_MAX_CLOUD_PERCENT),
        )
        set(value) {
            prefs.edit().putInt(KEY_CATALOG_MAX_CLOUD_PERCENT, normalizeCatalogMaxCloudPercent(value)).apply()
        }

    companion object {
        const val DEFAULT_CATALOG_LOOKBACK_DAYS = 90
        const val DEFAULT_CATALOG_MAX_CLOUD_PERCENT = 30
        val SUPPORTED_CATALOG_LOOKBACK_DAYS = setOf(30, 90, 180)

        fun normalizeCatalogLookbackDays(value: Int): Int =
            value.takeIf { it in SUPPORTED_CATALOG_LOOKBACK_DAYS }
                ?: DEFAULT_CATALOG_LOOKBACK_DAYS

        fun normalizeCatalogMaxCloudPercent(value: Int): Int = value.coerceIn(0, 100)

        private const val PREFS_NAME = "subsurf_settings"
        private const val KEY_URL = "api_base_url"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_CATALOG_LOOKBACK_DAYS = "catalog_lookback_days"
        private const val KEY_CATALOG_MAX_CLOUD_PERCENT = "catalog_max_cloud_percent"
    }
}
