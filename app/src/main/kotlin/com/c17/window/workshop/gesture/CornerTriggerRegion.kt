package com.c17.window.workshop.gesture

import com.c17.window.workshop.config.ModulePreferences
import com.c17.window.workshop.config.ModuleSettingsSnapshot
import com.c17.window.workshop.config.TriggerShape
import kotlin.math.hypot
import kotlin.math.max

/**
 * 角落触发热区（trigger hot zone）的命中几何。
 *
 * 统一方向约定：判定时一律传入
 * - `inwardFromEdge`：横向，**离开该侧屏幕边缘**的距离（左侧＝x，右侧＝屏宽−x）
 * - `fromBottom`：纵向，**离开屏幕底边**的距离（屏高−y）
 *
 * 这样左右两侧共用同一套几何，只需一次镜像。
 *
 * @param horizontalPx 三角形横向长度（沿底边，px）
 * @param verticalPx 三角形纵向高度（沿侧边，px）
 * @param radiusPx 扇形半径（px）
 */
internal data class TriggerHitZone(
    val shape: TriggerShape,
    val horizontalPx: Float,
    val verticalPx: Float,
    val radiusPx: Float,
) {
    /**
     * 纵向预筛上限：任何形状的纵向延伸都不会超过「纵向长度」与「半径」中的较大者。
     * 用于在逐点判定前先排掉远离底边的绝大多数触摸事件。
     */
    val verticalLimitPx: Float = max(verticalPx, radiusPx)

    /** 横向预筛上限，同理（供宿主决定角落输入窗口要开多大）。 */
    val horizontalLimitPx: Float = max(horizontalPx, radiusPx)

    companion object {
        /** 纯扇形热区（半径 px）。 */
        fun sector(radiusPx: Float): TriggerHitZone =
            TriggerHitZone(
                shape = TriggerShape.Sector,
                horizontalPx = radiusPx,
                verticalPx = radiusPx,
                radiusPx = radiusPx,
            )
    }

    /**
     * 点是否落在热区内。
     *
     * @return 落在热区内为 true；越界、负值一律 false
     */
    fun contains(inwardFromEdge: Float, fromBottom: Float): Boolean {
        if (!inwardFromEdge.isFinite() || !fromBottom.isFinite()) return false
        if (fromBottom < 0f || fromBottom > verticalLimitPx) return false
        if (inwardFromEdge < 0f) return false
        return when (shape) {
            TriggerShape.Sector -> hypot(inwardFromEdge, fromBottom) <= radiusPx
            TriggerShape.Triangle ->
                inwardFromEdge <= horizontalPx &&
                    fromBottom <= verticalPx &&
                    // 斜边：x/宽 + y/高 ≤ 1（宽、高均被钳制为 > 0，不存在除零）
                    (inwardFromEdge / horizontalPx + fromBottom / verticalPx) <= 1f
        }
    }
}

/** 左右下角共享的四分之一圆/三角起点区域。 */
internal object CornerTriggerRegion {
    fun radiusPx(rangeDp: Int, density: Float): Float {
        val safeDensity = density.takeIf { it.isFinite() && it > 0f } ?: 1f
        return ModulePreferences.coerceCornerTriggerRangeDp(rangeDp) * safeDensity
    }

    /**
     * 构造热区几何（px）。
     *
     * @param density 屏幕密度；非法值（非有限值或 ≤0）按 1 兜底
     */
    fun zone(
        shape: TriggerShape,
        triggerRangeDp: Int,
        horizontalDp: Int,
        verticalDp: Int,
        density: Float,
    ): TriggerHitZone {
        val safeDensity = density.takeIf { it.isFinite() && it > 0f } ?: 1f
        return TriggerHitZone(
            shape = shape,
            horizontalPx = ModulePreferences.coerceTriggerExtentDp(horizontalDp) * safeDensity,
            verticalPx = ModulePreferences.coerceTriggerExtentDp(verticalDp) * safeDensity,
            radiusPx = ModulePreferences.coerceCornerTriggerRangeDp(triggerRangeDp) * safeDensity,
        )
    }

    /** 由配置快照 + 屏幕密度构造热区；各宿主进程共用，避免口径漂移。 */
    fun of(settings: ModuleSettingsSnapshot, density: Float): TriggerHitZone =
        zone(
            shape = settings.triggerShape,
            triggerRangeDp = settings.cornerTriggerRangeDp,
            horizontalDp = settings.triggerHorizontalDp,
            verticalDp = settings.triggerVerticalDp,
            density = density,
        )

    /**
     * 判断落点属于哪个角落热区。
     *
     * @return 命中的一侧；两侧都不命中（或在热区外）返回 null
     */
    fun detectSide(
        x: Float,
        y: Float,
        displayWidth: Float,
        displayHeight: Float,
        zone: TriggerHitZone,
        leftEnabled: Boolean,
        rightEnabled: Boolean,
    ): CornerSide? {
        val fromBottom = displayHeight - y
        if (leftEnabled && zone.contains(x, fromBottom)) {
            return CornerSide.Left
        }
        if (rightEnabled && zone.contains(displayWidth - x, fromBottom)) {
            return CornerSide.Right
        }
        return null
    }
}

/** 角落输入窗口（绝对显示坐标）的覆盖范围。 */
internal data class CornerInputBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

/** 触发热区在显示坐标中的完整描述：屏幕尺寸、密度与热区几何。 */
internal data class TriggerDisplayGeometry(
    val width: Float,
    val height: Float,
    val density: Float,
    val zone: TriggerHitZone,
) {
    fun bounds(side: CornerSide): CornerInputBounds {
        val horizontal = zone.horizontalLimitPx
        val vertical = zone.verticalLimitPx
        val left = if (side == CornerSide.Left) 0f else (width - horizontal).coerceAtLeast(0f)
        val right = if (side == CornerSide.Left) horizontal else width
        return CornerInputBounds(
            left = left,
            top = (height - vertical).coerceAtLeast(0f),
            right = right,
            bottom = height,
        )
    }

    fun detectSide(x: Float, y: Float, leftEnabled: Boolean, rightEnabled: Boolean): CornerSide? =
        CornerTriggerRegion.detectSide(x, y, width, height, zone, leftEnabled, rightEnabled)
}
