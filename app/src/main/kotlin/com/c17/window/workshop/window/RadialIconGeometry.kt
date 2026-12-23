package com.c17.window.workshop.window

import com.c17.window.workshop.config.ModulePreferences

internal data class OverlaySafeInsets(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 0f,
    val bottom: Float = 0f,
)

internal data class RadialVisualMetrics(
    val radius: Float,
    val plateDiameter: Float,
    val iconDiameter: Float,
    val selectionEnterRadius: Float,
    val selectionKeepRadius: Float,
    val itemPadding: Float,
    val pixelsPerBaseDp: Float,
)

/** 扇形与图标共享屏幕比例；条目数量只改变角度，不改变半径。 */
internal object RadialIconGeometry {
    private const val BASE_SHORT_EDGE_DP = 400f
    private const val BASE_RADIUS_DP = 242f
    private const val BASE_ICON_DIAMETER_DP = 44f
    private const val BASE_ITEM_PADDING_DP = 3.25f

    fun fit(
        width: Float,
        height: Float,
        density: Float,
        safeInsets: OverlaySafeInsets,
        itemCount: Int,
        radiusScale: Float = 1f,
    ): RadialVisualMetrics {
        require(width.isFinite() && width > 0f && height.isFinite() && height > 0f)
        require(density.isFinite() && density > 0f)
        require(itemCount in 1..ModulePreferences.MAX_PINNED_APPS)
        require(radiusScale.isFinite() && radiusScale > 0f)
        val safeWidth = (width - safeInsets.left - safeInsets.right).coerceAtLeast(0f)
        val safeHeight = (height - safeInsets.top - safeInsets.bottom).coerceAtLeast(0f)
        val windowScale = (minOf(width, height) / density) / BASE_SHORT_EDGE_DP
        val pixelsPerBaseDp = density * windowScale
        // 为整个四分之一圆弧保留同一外缘，避免增删条目时安全区适配改变半径。
        // 外缘包含入场回摆和选中外圈；选中不改变图标大小。
        val radiusDp = BASE_RADIUS_DP * radiusScale
        val requestedExtent =
            (radiusDp + BASE_ICON_DIAMETER_DP * 1.05f / 2f + BASE_ITEM_PADDING_DP +
                RadialEntryMotion.HORIZONTAL_OVERSHOOT_DP) * pixelsPerBaseDp
        val fitScale = minOf(1f, safeWidth / requestedExtent, safeHeight / requestedExtent)
        val unit = pixelsPerBaseDp * fitScale
        // 半径缩小后相邻图标的弦长会变短；必要时同步收小直径，避免图标重叠。
        val chordDp =
            2f * radiusDp * kotlin.math.sin((Math.PI / 180.0 * 84.0 / itemCount) / 2.0).toFloat()
        val maxDiameterDp = (chordDp - BASE_ITEM_PADDING_DP).coerceAtLeast(0f)
        val diameter = minOf(BASE_ICON_DIAMETER_DP, maxDiameterDp) * unit
        return RadialVisualMetrics(
            radius = radiusDp * unit,
            plateDiameter = diameter,
            iconDiameter = diameter,
            selectionEnterRadius = diameter * 0.9f,
            selectionKeepRadius = diameter * 1.25f,
            itemPadding = BASE_ITEM_PADDING_DP * unit,
            pixelsPerBaseDp = unit,
        )
    }
}
