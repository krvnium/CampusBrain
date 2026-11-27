package tech.krvnium.campusbrain.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeTest {
    @Test
    fun systemModeFollowsSystem() {
        assertTrue(ThemeMode.SYSTEM.isDark(systemIsDark = true))
        assertFalse(ThemeMode.SYSTEM.isDark(systemIsDark = false))
    }

    @Test
    fun lightModeOverridesDarkSystem() {
        assertFalse(ThemeMode.LIGHT.isDark(systemIsDark = true))
        assertFalse(ThemeMode.LIGHT.isDark(systemIsDark = false))
    }

    @Test
    fun darkModeOverridesLightSystem() {
        assertTrue(ThemeMode.DARK.isDark(systemIsDark = false))
        assertTrue(ThemeMode.DARK.isDark(systemIsDark = true))
    }
}
