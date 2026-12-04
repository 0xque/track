package art.querencia.track.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeTest {
    @Test fun missingOrUnsupportedPreferencesKeepTheDarkDefault() {
        listOf(null, "", "unknown").forEach { value ->
            assertEquals(ThemeMode.Dark, ThemeMode.fromStorageKey(value))
        }
    }

    @Test fun storedSelectionsRestoreWithoutDependingOnEnumOrdinals() {
        assertEquals(ThemeMode.Dark, ThemeMode.fromStorageKey("dark"))
        assertEquals(ThemeMode.Light, ThemeMode.fromStorageKey("light"))
        assertEquals(ThemeMode.System, ThemeMode.fromStorageKey("system"))
        ThemeMode.entries.forEach { assertEquals(it, ThemeMode.fromStorageKey(it.storageKey)) }
    }

    @Test fun explicitChoicesOverrideAndroidAndSystemFollowsIt() {
        assertTrue(ThemeMode.Dark.isDark(systemDark = false))
        assertTrue(ThemeMode.Dark.isDark(systemDark = true))
        assertFalse(ThemeMode.Light.isDark(systemDark = false))
        assertFalse(ThemeMode.Light.isDark(systemDark = true))
        assertFalse(ThemeMode.System.isDark(systemDark = false))
        assertTrue(ThemeMode.System.isDark(systemDark = true))
    }
}
