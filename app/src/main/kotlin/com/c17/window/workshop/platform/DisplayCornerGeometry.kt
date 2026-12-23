package com.c17.window.workshop.platform

import android.content.Context
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.view.Display
import com.c17.window.workshop.config.ModuleSettingsSnapshot
import com.c17.window.workshop.gesture.CornerTriggerRegion
import com.c17.window.workshop.gesture.TriggerDisplayGeometry

/**
 * 使用显示真实坐标构造触发热区，避免小输入窗口的 WindowInsets 裁掉或平移几何信息。
 * 仅在配置更新或 DOWN 读取。
 */
internal object DisplayCornerGeometry {
    @Suppress("DEPRECATION")
    fun read(context: Context, settings: ModuleSettingsSnapshot): TriggerDisplayGeometry? {
        val display = context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY) ?: return null
        val size = Point()
        display.getRealSize(size)
        if (size.x <= 0 || size.y <= 0) return null
        val density = context.resources.displayMetrics.density.takeIf { it.isFinite() && it > 0f } ?: 1f
        return TriggerDisplayGeometry(
            width = size.x.toFloat(),
            height = size.y.toFloat(),
            density = density,
            zone = CornerTriggerRegion.of(settings, density),
        )
    }
}
