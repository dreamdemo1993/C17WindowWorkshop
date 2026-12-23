package com.c17.window.workshop.gesture

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

internal data class GesturePoint(val x: Float, val y: Float)

internal data class RadialLayout(
    val side: CornerSide,
    val origin: GesturePoint,
    val radius: Float,
    val itemCenters: List<GesturePoint>,
)

internal object RadialGeometry {
    private const val SPAN_DEGREES = 84f
    private const val SAFE_DEGREES = 3f

    fun layout(
        side: CornerSide,
        width: Float,
        height: Float,
        radius: Float,
        itemCount: Int,
        offsetX: Float = 0f,
        offsetY: Float = 0f,
    ): RadialLayout {
        val origin = GesturePoint(offsetX + if (side == CornerSide.Left) 0f else width, offsetY + height)
        if (itemCount <= 0) return RadialLayout(side, origin, radius, emptyList())
        val step = SPAN_DEGREES / itemCount
        val centers =
            List(itemCount) { index ->
                // 固定项按列表顺序从外侧向角落排列，第一个应用使用最外侧的槽位，
                // 避免设置页与扇形视觉顺序相反。
                val slot = itemCount - index - 1
                val angle =
                    if (side == CornerSide.Left) {
                        -SAFE_DEGREES - (slot + 0.5f) * step
                    } else {
                        -180f + SAFE_DEGREES + (slot + 0.5f) * step
                    }
                val radians = angle * PI.toFloat() / 180f
                GesturePoint(
                    x = origin.x + cos(radians) * radius,
                    y = origin.y + sin(radians) * radius,
                )
            }
        return RadialLayout(side, origin, radius, centers)
    }

    fun selection(
        layout: RadialLayout,
        x: Float,
        y: Float,
        previous: Int?,
        enterRadius: Float,
        keepRadius: Float,
    ): Int? {
        if (layout.radius <= 0f) return null
        val nearestIndex = layout.itemCenters
            .indices
            .minByOrNull { index ->
                val center = layout.itemCenters[index]
                hypot(x - center.x, y - center.y)
            }
        val nearestCenter = nearestIndex?.let(layout.itemCenters::get)
        val nearestDistance = nearestCenter?.let { hypot(x - it.x, y - it.y) } ?: return null
        val previousCenter = previous?.takeIf { it in layout.itemCenters.indices }?.let(layout.itemCenters::get)
        if (previousCenter != null) {
            val previousDistance = hypot(x - previousCenter.x, y - previousCenter.y)
            if (previousDistance <= keepRadius) {
                if (nearestIndex == previous) return previous
                // 新图标核心区优先，但在两图标交界处保留旧选择，避免来回抖动。
                val switchHysteresis = (keepRadius - enterRadius).coerceAtLeast(0f)
                if (nearestDistance <= enterRadius &&
                    previousDistance - nearestDistance >= switchHysteresis
                ) {
                    return nearestIndex
                }
                return previous
            }
        }
        return nearestIndex?.takeIf { nearestDistance <= enterRadius }
    }

    fun polarAngle(layout: RadialLayout, point: GesturePoint): Float =
        atan2(point.y - layout.origin.y, point.x - layout.origin.x)
}
