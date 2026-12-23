package com.c17.window.workshop.gesture

import com.c17.window.workshop.config.ModulePreferences
import com.c17.window.workshop.config.ModuleSettingsSnapshot
import com.c17.window.workshop.config.TriggerShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CornerTriggerRegionTest {
    @Test
    fun radiusUsesClampedDpAndDensity() {
        assertEquals(48f, CornerTriggerRegion.radiusPx(8, 2f), 0f)
        assertEquals(168f, CornerTriggerRegion.radiusPx(84, 2f), 0f)
        assertEquals(320f, CornerTriggerRegion.radiusPx(200, 2f), 0f)
    }

    @Test
    fun detectsMirroredQuarterCirclesAndHonorsSideSwitches() {
        val zone = TriggerHitZone.sector(50f)
        assertEquals(
            CornerSide.Left,
            CornerTriggerRegion.detectSide(30f, 1960f, 1000f, 2000f, zone, true, true),
        )
        assertEquals(
            CornerSide.Right,
            CornerTriggerRegion.detectSide(970f, 1960f, 1000f, 2000f, zone, true, true),
        )
        assertNull(
            CornerTriggerRegion.detectSide(30f, 1960f, 1000f, 2000f, zone, false, true),
        )
        assertNull(
            CornerTriggerRegion.detectSide(40f, 1960f, 1000f, 2000f, zone, true, true),
        )
        assertNull(CornerTriggerRegion.detectSide(Float.NaN, 1990f, 1000f, 2000f, zone, true, true))
        assertNull(CornerTriggerRegion.detectSide(5f, Float.POSITIVE_INFINITY, 1000f, 2000f, zone, true, true))
    }

    @Test
    fun triangleSpansWideBottomEdgeButStaysShortVertically() {
        val zone =
            CornerTriggerRegion.zone(
                shape = TriggerShape.Triangle,
                triggerRangeDp = 84,
                horizontalDp = 160,
                verticalDp = 40,
                density = 2f,
            )
        // 横向 160dp×2 = 320px、纵向 40dp×2 = 80px；斜边 x/320 + y/80 ≤ 1
        assertTrue(zone.contains(200f, 20f))
        assertFalse(zone.contains(300f, 20f))
        assertTrue(zone.contains(0f, 80f))
        assertFalse(zone.contains(10f, 80f))
        assertFalse(zone.contains(0f, 80.5f))
        assertFalse(zone.contains(-1f, 20f))
    }

    @Test
    fun boundingBoxCoversBothExtentsAndRadius() {
        val zone =
            CornerTriggerRegion.zone(
                shape = TriggerShape.Triangle,
                triggerRangeDp = 84,
                horizontalDp = 160,
                verticalDp = 40,
                density = 2f,
            )

        assertEquals(320f, zone.horizontalLimitPx, 0f)
        assertEquals(168f, zone.verticalLimitPx, 0f)
    }

    @Test
    fun extentLimitsMatchSectorRadiusLimits() {
        assertEquals(
            ModulePreferences.MAX_CORNER_TRIGGER_RANGE_DP,
            ModulePreferences.MAX_TRIGGER_EXTENT_DP,
        )
        assertEquals(
            ModulePreferences.MIN_CORNER_TRIGGER_RANGE_DP,
            ModulePreferences.MIN_TRIGGER_EXTENT_DP,
        )
        assertEquals(
            ModulePreferences.MAX_TRIGGER_EXTENT_DP,
            ModulePreferences.coerceTriggerExtentDp(ModulePreferences.MAX_TRIGGER_EXTENT_DP + 999),
        )
        assertEquals(
            ModulePreferences.MIN_TRIGGER_EXTENT_DP,
            ModulePreferences.coerceTriggerExtentDp(0),
        )
    }

    @Test
    fun unknownShapeFallsBackToSector() {
        assertEquals(TriggerShape.Sector, TriggerShape.fromStoredValue(99))
        assertEquals(TriggerShape.Triangle, TriggerShape.fromStoredValue(1))
    }

    @Test
    fun displayBoundsCoverWholeTriangleAndMirrorPerSide() {
        val settings = ModuleSettingsSnapshot(
            triggerShape = TriggerShape.Triangle,
            cornerTriggerRangeDp = 84,
            triggerHorizontalDp = 160,
            triggerVerticalDp = 40,
        )
        val geometry = TriggerDisplayGeometry(
            width = 1440f,
            height = 3136f,
            density = 3.5f,
            zone = CornerTriggerRegion.of(settings, 3.5f),
        )
        val left = geometry.bounds(CornerSide.Left)
        val right = geometry.bounds(CornerSide.Right)
        // 横向 160dp×3.5 = 560px；纵向 max(40dp, 84dp 半径)×3.5 = 294px
        assertEquals(560f, left.right - left.left, 0f)
        assertEquals(294f, left.bottom - left.top, 0f)
        assertEquals(0f, left.left, 0f)
        assertEquals(3136f, left.bottom, 0f)
        assertEquals(1440f, right.right, 0f)
        assertEquals(1440f - left.right, right.left, 0.01f)
        assertNull(geometry.detectSide(600f, 3000f, true, true))
        assertEquals(CornerSide.Left, geometry.detectSide(100f, 3100f, true, true))
        assertEquals(CornerSide.Right, geometry.detectSide(1340f, 3100f, true, true))
        assertEquals(CornerSide.Right, geometry.detectSide(1340f, 3100f, false, true))
        assertNull(geometry.detectSide(100f, 3100f, false, true))
    }
}
