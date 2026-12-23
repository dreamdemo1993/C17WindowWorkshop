package com.c17.window.workshop.gesture

import com.c17.window.workshop.window.OverlaySafeInsets
import com.c17.window.workshop.window.RadialIconGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RadialGeometryTest {
    @Test
    fun noAvailablePinsProducesNoSelectableSlots() {
        val layout = RadialGeometry.layout(CornerSide.Left, 400f, 890f, 242f, 0)
        assertTrue(layout.itemCenters.isEmpty())
        assertNull(RadialGeometry.selection(layout, 0f, 890f, null, 30f, 40f))
    }

    @Test
    fun hiddenMenuCannotSelectAnItemAtTheCollapsedOrigin() {
        val layout = RadialGeometry.layout(CornerSide.Left, 400f, 890f, 0f, 6)
        assertNull(RadialGeometry.selection(layout, 0f, 890f, 0, 0f, 0f))
    }

    @Test
    fun listOrderRunsFromOuterSlotTowardCorner() {
        val layout = RadialGeometry.layout(CornerSide.Left, 400f, 890f, 242f, 6)
        val degrees = layout.itemCenters.map { RadialGeometry.polarAngle(layout, it) * 180f / kotlin.math.PI.toFloat() }
        degrees.zip(listOf(-80f, -66f, -52f, -38f, -24f, -10f)).forEach { (actual, expected) ->
            assertEquals(expected, actual, 0.001f)
        }
        val onlyEntry = RadialGeometry.layout(CornerSide.Left, 400f, 890f, 242f, 1)
        assertEquals(-45f, RadialGeometry.polarAngle(onlyEntry, onlyEntry.itemCenters.single()) * 180f / kotlin.math.PI.toFloat(), 0.001f)
    }

    @Test
    fun leftAndRightLayoutsAreExactMirrors() {
        val left = RadialGeometry.layout(CornerSide.Left, 1000f, 2000f, 400f, 6)
        val right = RadialGeometry.layout(CornerSide.Right, 1000f, 2000f, 400f, 6)
        left.itemCenters.zip(right.itemCenters).forEach { (l, r) ->
            assertEquals(1000f, l.x + r.x, 0.001f)
            assertEquals(l.y, r.y, 0.001f)
        }
    }

    @Test
    fun previousSelectionUsesLargerKeepRadius() {
        val layout = RadialGeometry.layout(CornerSide.Left, 1000f, 2000f, 400f, 6)
        val center = layout.itemCenters[2]
        assertEquals(2, RadialGeometry.selection(layout, center.x + 39f, center.y, 2, 30f, 42f))
        assertNull(RadialGeometry.selection(layout, center.x + 45f, center.y, 2, 30f, 42f))
    }

    @Test
    fun movingToNextCenterSwitchesEvenInsideOldKeepRadius() {
        for (count in listOf(5, 6)) {
            val metrics = RadialIconGeometry.fit(
                width = 400f,
                height = 890f,
                density = 1f,
                safeInsets = OverlaySafeInsets(),
                itemCount = count,
                radiusScale = 0.8f,
            )
            for (side in CornerSide.entries) {
                val layout = RadialGeometry.layout(side, 400f, 890f, metrics.radius, count)
                val first = layout.itemCenters[0]
                val second = layout.itemCenters[1]
                assertEquals(0, RadialGeometry.selection(
                    layout, first.x, first.y, null,
                    metrics.selectionEnterRadius, metrics.selectionKeepRadius,
                ))
                assertEquals(1, RadialGeometry.selection(
                    layout, second.x, second.y, 0,
                    metrics.selectionEnterRadius, metrics.selectionKeepRadius,
                ))
                val midpoint = GesturePoint(
                    x = (first.x + second.x) / 2f,
                    y = (first.y + second.y) / 2f,
                )
                assertEquals(0, RadialGeometry.selection(
                    layout, midpoint.x, midpoint.y, 0,
                    metrics.selectionEnterRadius, metrics.selectionKeepRadius,
                ))
            }
        }
    }

    @Test
    fun appCentersStayInsideScreenAndLastEntryRemainsClosestToCorner() {
        val width = 1000f
        val height = 2000f
        val left = RadialGeometry.layout(CornerSide.Left, width, height, 400f, 6)
        val right = RadialGeometry.layout(CornerSide.Right, width, height, 400f, 6)

        assertTrue(left.itemCenters.dropLast(1).all { center -> center.x > 0f })
        assertTrue(right.itemCenters.dropLast(1).all { center -> center.x < width })
        assertTrue(left.itemCenters.last().y > left.itemCenters.dropLast(1).maxOf { it.y })
        assertTrue(right.itemCenters.last().y > right.itemCenters.dropLast(1).maxOf { it.y })
    }

}
