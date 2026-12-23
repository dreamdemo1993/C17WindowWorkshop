package com.c17.window.workshop.platform.coloros

import com.c17.window.workshop.config.PinnedTarget

/** 判断 system_server 当前快照是否真的能展示至少一个固定项。 */
internal object CornerInputReadiness {
    fun hasUsableEntries(
        inputEnabled: Boolean,
        radialEntryCount: Int,
        snapshotPinsSaved: Boolean,
        snapshotPins: List<PinnedTarget>,
        currentPinsSaved: Boolean,
        currentPins: List<PinnedTarget>,
    ): Boolean =
        inputEnabled &&
            radialEntryCount > 0 &&
            snapshotPinsSaved == currentPinsSaved &&
            snapshotPins == currentPins
}
