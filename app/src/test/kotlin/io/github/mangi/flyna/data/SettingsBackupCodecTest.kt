package io.github.mangi.flyna.data

import io.github.mangi.flyna.config.OutsideTapCloseMode
import io.github.mangi.flyna.config.PinnedTarget
import io.github.mangi.flyna.config.PinnedTargetCodec
import io.github.mangi.flyna.config.TriggerShape
import io.github.mangi.flyna.config.ModuleSettingsSnapshot
import io.github.mangi.flyna.ui.theme.ThemeAccentColor
import io.github.mangi.flyna.ui.theme.ThemeColorMode
import io.github.mangi.flyna.ui.theme.ThemeConfig
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

class SettingsBackupCodecTest {
    @Test
    fun exportContainsAppearanceAndModuleSettings() {
        val theme = ThemeConfig(
            colorMode = ThemeColorMode.Dark,
            useMonet = true,
            paletteStyle = ThemePaletteStyle.Vibrant,
            accentColor = ThemeAccentColor.Purple,
            pureBlack = true,
            blurEnabled = false,
        )
        val pinnedTargets = listOf(
            PinnedTarget.App("com.example.one", "com.example.one.MainActivity"),
            PinnedTarget.Sidebar(PinnedTarget.Kind.Tool, "screenshot", 0),
        )
        val settings = ModuleSettingsSnapshot(
            enabled = true,
            leftCornerEnabled = false,
            rightCornerEnabled = true,
            cornerTriggerRangeDp = 120,
            triggerShape = TriggerShape.Triangle,
            triggerHorizontalDp = 140,
            triggerVerticalDp = 60,
            radialRadiusPercent = 55,
            pinsSaved = true,
            pinnedTargets = pinnedTargets,
            outsideTapCloseMode = OutsideTapCloseMode.DoubleTap,
            handleSwipeUpToMiniEnabled = false,
            pauseInLandscape = true,
            pauseInGameMode = false,
        )

        val payload = Json.parseToJsonElement(SettingsBackupCodec.encode(theme, settings)).jsonObject
        assertEquals(1, payload.getValue("version").jsonPrimitive.int)

        val appearance = payload.getValue("appearance").jsonObject
        assertEquals("dark", appearance.getValue("colorMode").jsonPrimitive.content)
        assertTrue(appearance.getValue("useMonet").jsonPrimitive.boolean)
        assertEquals(ThemePaletteStyle.Vibrant.name, appearance.getValue("paletteStyle").jsonPrimitive.content)
        assertEquals(ThemeAccentColor.Purple.storageValue, appearance.getValue("accentColor").jsonPrimitive.content)
        assertTrue(appearance.getValue("pureBlack").jsonPrimitive.boolean)
        assertFalse(appearance.getValue("blurEnabled").jsonPrimitive.boolean)

        val module = payload.getValue("module").jsonObject
        assertTrue(module.getValue("enabled").jsonPrimitive.boolean)
        assertFalse(module.getValue("leftCornerEnabled").jsonPrimitive.boolean)
        assertTrue(module.getValue("rightCornerEnabled").jsonPrimitive.boolean)
        assertEquals(120, module.getValue("cornerTriggerRangeDp").jsonPrimitive.int)
        assertEquals(TriggerShape.Triangle.storedValue, module.getValue("triggerShape").jsonPrimitive.int)
        assertEquals(140, module.getValue("triggerHorizontalDp").jsonPrimitive.int)
        assertEquals(60, module.getValue("triggerVerticalDp").jsonPrimitive.int)
        assertEquals(55, module.getValue("radialRadiusPercent").jsonPrimitive.int)
        assertTrue(module.getValue("pinsSaved").jsonPrimitive.boolean)
        assertEquals(
            pinnedTargets,
            PinnedTargetCodec.decodeList(module.getValue("pinnedTargets").jsonPrimitive.content),
        )
        assertEquals(OutsideTapCloseMode.DoubleTap.storedValue, module.getValue("outsideTapCloseMode").jsonPrimitive.int)
        assertFalse(module.getValue("handleSwipeUpToMiniEnabled").jsonPrimitive.boolean)
        assertTrue(module.getValue("pauseInLandscape").jsonPrimitive.boolean)
        assertFalse(module.getValue("pauseInGameMode").jsonPrimitive.boolean)
    }

    @Test
    fun exportWithoutFrameworkConnectionOnlyContainsAppearance() {
        val payload = Json.parseToJsonElement(
            SettingsBackupCodec.encode(ThemeConfig(), moduleSettings = null),
        ).jsonObject
        assertTrue(payload.getValue("module").toString() == "null")
    }

    @Test
    fun exportExcludesCustomIconsAndRetiredPanelSettings() {
        val encodedIcon = "aWNvbi1kYXRh"
        val settings = ModuleSettingsSnapshot(
            pinsSaved = true,
            pinnedTargets = listOf(PinnedTarget.App("com.example.one", "com.example.one.Main")),
            toolIconOverrides = mapOf("screenshot" to encodedIcon),
        )
        val raw = SettingsBackupCodec.encode(ThemeConfig(), settings)
        val module = Json.parseToJsonElement(raw).jsonObject.getValue("module").jsonObject

        assertFalse(raw.contains(encodedIcon))
        assertFalse(module.containsKey("toolIconOverrides"))
        assertFalse(module.containsKey("panelScalePercent"))
        assertFalse(module.containsKey("radialMoreSlotHidden"))
        assertFalse(module.containsKey("cornerArcLengthDp"))
        assertFalse(module.containsKey("cornerArcWidthDp"))
    }
}
