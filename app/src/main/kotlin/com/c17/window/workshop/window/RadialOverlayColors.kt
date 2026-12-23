package com.c17.window.workshop.window

import android.content.res.Configuration

/** 扇形原生绘制配色；仅保留图标压暗所需信息。 */
internal data class RadialOverlayColors(
    val isDark: Boolean,
    val iconShadeAlpha: Float,
) {
    companion object {
        private val Light = RadialOverlayColors(
            isDark = false,
            iconShadeAlpha = 0f,
        )

        // 深色下应用图标压暗，以免在黑色遮罩上刺眼。
        private val Dark = RadialOverlayColors(
            isDark = true,
            iconShadeAlpha = 0x1F / 255f,
        )

        fun resolve(configuration: Configuration): RadialOverlayColors {
            val dark = (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            return if (dark) Dark else Light
        }
    }
}
