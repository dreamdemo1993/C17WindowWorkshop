package com.c17.window.workshop.gesture

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CornerVisualGateTest {
    private val config = CornerGestureConfig(
        displayWidth = 1000f,
        displayHeight = 2000f,
        triggerZone = TriggerHitZone.sector(84f),
        activationDistance = 8f,
        reverseTolerance = 8f,
        leftEnabled = true,
        rightEnabled = true,
    )

    @Test
    fun eligibleDownImmediatelyDefersUntilPhysicalTerminal() {
        val gate = CornerVisualGate()
        gate.down(16f, 1984f, config)
        repeat(5) { assertTrue(gate.defersMoves) }
        gate.finish()
        assertFalse(gate.defersMoves)
    }

    @Test
    fun inputOwnerFailureReleasesPredictionWithoutRearming() {
        val gate = CornerVisualGate()
        gate.down(16f, 1984f, config)
        gate.releaseUnclaimed()
        repeat(5) { assertFalse(gate.defersMoves) }
        gate.down(984f, 1984f, config)
        assertTrue(gate.defersMoves)
    }

    @Test
    fun interiorAndBottomCenterDoNotDeferNativeMovement() {
        val gate = CornerVisualGate()
        for ((x, y) in listOf(60f to 1940f, 500f to 1999f, 1f to 1900f)) {
            gate.down(x, y, config)
            assertFalse(gate.defersMoves)
        }
    }
}
