package com.c17.window.workshop.platform.coloros

import com.c17.window.workshop.config.PinnedTarget
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CornerInputReadinessTest {
    private val app = PinnedTarget.App("com.example.app", "com.example.app.Main")

    @Test
    fun readyOnlyWhenAtLeastOneEntryMatchesCurrentPins() {
        assertTrue(
            CornerInputReadiness.hasUsableEntries(
                inputEnabled = true,
                radialEntryCount = 1,
                snapshotPinsSaved = true,
                snapshotPins = listOf(app),
                currentPinsSaved = true,
                currentPins = listOf(app),
            ),
        )
        assertFalse(
            CornerInputReadiness.hasUsableEntries(
                inputEnabled = true,
                radialEntryCount = 0,
                snapshotPinsSaved = true,
                snapshotPins = listOf(app),
                currentPinsSaved = true,
                currentPins = listOf(app),
            ),
        )
    }

    @Test
    fun disabledOrChangedPinsCannotKeepOldInputReady() {
        assertFalse(
            CornerInputReadiness.hasUsableEntries(
                inputEnabled = false,
                radialEntryCount = 1,
                snapshotPinsSaved = true,
                snapshotPins = listOf(app),
                currentPinsSaved = true,
                currentPins = listOf(app),
            ),
        )
        assertFalse(
            CornerInputReadiness.hasUsableEntries(
                inputEnabled = true,
                radialEntryCount = 1,
                snapshotPinsSaved = true,
                snapshotPins = listOf(app),
                currentPinsSaved = true,
                currentPins = emptyList(),
            ),
        )
        assertFalse(
            CornerInputReadiness.hasUsableEntries(
                inputEnabled = true,
                radialEntryCount = 1,
                snapshotPinsSaved = true,
                snapshotPins = listOf(app),
                currentPinsSaved = false,
                currentPins = listOf(app),
            ),
        )
    }
}
