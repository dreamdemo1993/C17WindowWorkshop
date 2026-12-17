package io.github.mangi.flyna.data

import io.github.mangi.flyna.config.ModulePreferences
import io.github.mangi.flyna.config.ModuleSettingsSnapshot
import io.github.mangi.flyna.config.OutsideTapCloseMode
import io.github.mangi.flyna.config.PinnedTarget
import io.github.mangi.flyna.config.TriggerShape
import io.github.mangi.flyna.ui.theme.ThemeAccentColor
import io.github.mangi.flyna.ui.theme.ThemeColorMode
import io.github.mangi.flyna.ui.theme.ThemeConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

class SettingsBackupCodecTest {
    @Test
    fun roundTripPreservesAppearanceAndModuleSettings() {
        val theme = ThemeConfig(
            colorMode = ThemeColorMode.Dark,
            useMonet = true,
            paletteStyle = ThemePaletteStyle.Vibrant,
            accentColor = ThemeAccentColor.Purple,
            pureBlack = true,
            blurEnabled = false,
        )
        val settings = ModuleSettingsSnapshot(
            enabled = true,
            leftCornerEnabled = false,
            rightCornerEnabled = true,
            cornerTriggerRangeDp = 120,
            triggerShape = TriggerShape.Triangle,
            triggerHorizontalDp = 140,
            triggerVerticalDp = 60,
            panelScalePercent = 65,
            radialRadiusPercent = 55,
            pinsSaved = true,
            pinnedTargets = listOf(
                PinnedTarget.App("com.example.one", "com.example.one.MainActivity"),
                PinnedTarget.Sidebar(PinnedTarget.Kind.Tool, "screenshot", 0),
            ),
            outsideTapCloseMode = OutsideTapCloseMode.DoubleTap,
            handleSwipeUpToMiniEnabled = false,
            pauseInLandscape = true,
            pauseInGameMode = false,
        )

        val encoded = SettingsBackupCodec.encode(theme, settings)
        val decoded = requireNotNull(SettingsBackupCodec.decode(encoded))

        assertEquals(theme, decoded.themeConfig)
        assertEquals(settings, decoded.moduleSettings)
    }

    @Test
    fun decodeCoercesOutOfRangeValuesAndRepairsDisabledCorners() {
        val raw = """
            {
              "version": 1,
              "appearance": {
                "colorMode": "unknown_mode",
                "useMonet": true,
                "paletteStyle": "Unsupported",
                "accentColor": "missing"
              },
              "module": {
                "enabled": true,
                "leftCornerEnabled": false,
                "rightCornerEnabled": false,
                "cornerTriggerRangeDp": 999,
                "triggerShape": 99,
                "triggerHorizontalDp": 999,
                "triggerVerticalDp": 1,
                "panelScalePercent": 5,
                "pinsSaved": false,
                "pinnedTargets": "",
                "outsideTapCloseMode": 42
              }
            }
        """.trimIndent()

        val decoded = requireNotNull(SettingsBackupCodec.decode(raw))
        assertEquals(ThemeColorMode.System, decoded.themeConfig.colorMode)
        assertEquals(ThemePaletteStyle.TonalSpot, decoded.themeConfig.paletteStyle)
        assertEquals(ThemeAccentColor.Default, decoded.themeConfig.accentColor)

        val module = assertNotNullAndReturn(decoded.moduleSettings)
        assertTrue(module.leftCornerEnabled)
        assertTrue(module.rightCornerEnabled)
        assertEquals(ModulePreferences.MAX_CORNER_TRIGGER_RANGE_DP, module.cornerTriggerRangeDp)
        assertEquals(TriggerShape.Sector, module.triggerShape)
        assertEquals(ModulePreferences.MAX_TRIGGER_EXTENT_DP, module.triggerHorizontalDp)
        assertEquals(ModulePreferences.MIN_TRIGGER_EXTENT_DP, module.triggerVerticalDp)
        assertEquals(ModulePreferences.MIN_PANEL_SCALE_PERCENT, module.panelScalePercent)
        assertEquals(OutsideTapCloseMode.Disabled, module.outsideTapCloseMode)
    }

    @Test
    fun decodeRejectsMalformedOrFutureVersion() {
        assertNull(SettingsBackupCodec.decode(""))
        assertNull(SettingsBackupCodec.decode("{not-json"))
        assertNull(SettingsBackupCodec.decode("""{"version": 99}"""))
    }

    private fun <T> assertNotNullAndReturn(value: T?): T {
        assertNotNull(value)
        return value!!
    }
}
