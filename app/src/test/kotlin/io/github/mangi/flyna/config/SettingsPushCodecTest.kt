package io.github.mangi.flyna.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsPushCodecTest {
    @Test
    fun roundTripPreservesEverySetting() {
        val original = ModuleSettingsSnapshot(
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
                PinnedTarget.App("com.example.app", "com.example.app.Main"),
                PinnedTarget.Sidebar(PinnedTarget.Kind.Tool, "screen_record", 0),
            ),
            outsideTapCloseMode = OutsideTapCloseMode.DoubleTap,
            handleSwipeUpToMiniEnabled = false,
            pauseInLandscape = false,
            pauseInGameMode = false,
            radialMoreSlotHidden = true,
            toolIconOverrides = mapOf("screen_record" to "iVBORw0KGgo="),
        )
        val decoded = SettingsPushCodec.decode(SettingsPushCodec.encode(original))
        assertEquals(original, decoded)
    }

    @Test
    fun malformedOrOversizedPayloadIsRejected() {
        assertNull(SettingsPushCodec.decode(null))
        assertNull(SettingsPushCodec.decode(""))
        assertNull(SettingsPushCodec.decode("not-json"))
        assertNull(SettingsPushCodec.decode("x".repeat(SettingsPushCodec.MAX_PUSH_CHARS + 1)))
    }

    @Test
    fun outOfRangeValuesAreClampedOnDecode() {
        val raw = SettingsPushCodec.encode(
            ModuleSettingsSnapshot(
                cornerTriggerRangeDp = 999,
                panelScalePercent = 5,
                radialRadiusPercent = 999,
            ),
        )
        val decoded = SettingsPushCodec.decode(raw)!!
        assertEquals(ModulePreferences.MAX_CORNER_TRIGGER_RANGE_DP, decoded.cornerTriggerRangeDp)
        assertEquals(ModulePreferences.MIN_PANEL_SCALE_PERCENT, decoded.panelScalePercent)
        assertEquals(ModulePreferences.MAX_RADIAL_RADIUS_PERCENT, decoded.radialRadiusPercent)
    }
}
