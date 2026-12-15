package com.salsalvia.subsurf.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogSearchPreferencesTest {

    @Test
    fun acceptsOnlySupportedLookbackWindows() {
        assertEquals(30, SettingsStore.normalizeCatalogLookbackDays(30))
        assertEquals(90, SettingsStore.normalizeCatalogLookbackDays(90))
        assertEquals(180, SettingsStore.normalizeCatalogLookbackDays(180))
        assertEquals(
            SettingsStore.DEFAULT_CATALOG_LOOKBACK_DAYS,
            SettingsStore.normalizeCatalogLookbackDays(45),
        )
    }

    @Test
    fun clampsCloudCoverToTheApiContract() {
        assertEquals(0, SettingsStore.normalizeCatalogMaxCloudPercent(-5))
        assertEquals(30, SettingsStore.normalizeCatalogMaxCloudPercent(30))
        assertEquals(100, SettingsStore.normalizeCatalogMaxCloudPercent(125))
    }
}
