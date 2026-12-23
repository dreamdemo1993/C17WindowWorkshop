package com.c17.window.workshop.config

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
                radialRadiusPercent = 999,
            ),
        )
        val decoded = SettingsPushCodec.decode(raw)!!
        assertEquals(ModulePreferences.MAX_CORNER_TRIGGER_RANGE_DP, decoded.cornerTriggerRangeDp)
        assertEquals(ModulePreferences.MAX_RADIAL_RADIUS_PERCENT, decoded.radialRadiusPercent)
    }

    @Test
    fun envelopeCarriesPreserveFlagAndRevisionWithoutIconPayload() {
        val original = ModuleSettingsSnapshot(
            enabled = true,
            toolIconOverrides = mapOf("screen_record" to "iVBORw0KGgo="),
        )
        val envelope = SettingsPushCodec.decodeEnvelope(
            SettingsPushCodec.encode(
                original,
                includeToolIconOverrides = false,
                preserveToolIconOverrides = true,
                revision = 12345L,
            ),
        )!!
        assertEquals(12345L, envelope.revision)
        assertEquals(true, envelope.preserveToolIconOverrides)
        assertEquals(emptyMap<String, String>(), envelope.snapshot.toolIconOverrides)
        assertEquals(true, envelope.snapshot.enabled)
    }
}
