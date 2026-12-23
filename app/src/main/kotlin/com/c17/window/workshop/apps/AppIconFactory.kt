package com.c17.window.workshop.apps

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.core.graphics.createBitmap
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 统一的应用/侧边栏图标规格：先去掉图标位图四周的透明留白，再等比铺满正方形画布，
 * 最后用抗锯齿圆形遮罩裁切。所有来源（自适应图标、侧边栏工具、快捷方式、用户选图）
 * 输出都是同一尺寸、内容贴边的正圆，避免原生图标自带留白导致“有的圆有的方、大小不一”。
 */
internal object AppIconFactory {
    /** 扇形与内置面板使用的图标像素尺寸。 */
    const val RADIAL_ICON_PX = 192
    private const val ALPHA_THRESHOLD = 8

    fun fromDrawable(resources: Resources, drawable: Drawable, size: Int): Bitmap {
        val renderSize = (size * 2).coerceAtLeast(192)
        val raw =
            try {
                when (drawable) {
                    is AdaptiveIconDrawable -> drawAdaptiveFullBleed(resources, drawable, renderSize)
                    else -> drawGeneric(resources, drawable, renderSize)
                }
            } catch (_: RuntimeException) {
                drawGeneric(resources, drawable, renderSize)
            }
        return circularize(raw, size)
    }

    fun fromBitmap(source: Bitmap, size: Int): Bitmap = circularize(source, size)

    /** 对 AdaptiveIconDrawable 直接绘制背景/前景层，跳过系统默认圆角外框遮罩。 */
    private fun drawAdaptiveFullBleed(resources: Resources, source: AdaptiveIconDrawable, targetSize: Int): Bitmap {
        val result = createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val copy = (source.constantState?.newDrawable(resources)?.mutate() as? AdaptiveIconDrawable) ?: source
        copy.setBounds(0, 0, targetSize, targetSize)
        val center = targetSize / 2
        val halfSpan = (targetSize / ADAPTIVE_VIEWPORT_DIVISOR).roundToInt()
        val fullLayerBounds = Rect(center - halfSpan, center - halfSpan, center + halfSpan, center + halfSpan)
        copy.background?.let { background ->
            val bounds = background.bounds
            if (bounds.isEmpty || bounds.left > 0 || bounds.top > 0 || bounds.right < targetSize || bounds.bottom < targetSize) {
                background.bounds = fullLayerBounds
            }
            background.draw(canvas)
        }
        copy.foreground?.let { foreground ->
            val bounds = foreground.bounds
            if (bounds.isEmpty) {
                foreground.bounds = fullLayerBounds
            } else {
                val width = bounds.width()
                val height = bounds.height()
                val left = (targetSize - width) / 2
                val top = (targetSize - height) / 2
                if (bounds.left != left || bounds.top != top) {
                    foreground.setBounds(left, top, left + width, top + height)
                }
            }
            foreground.draw(canvas)
        }
        return result
    }

    private fun drawGeneric(resources: Resources, drawable: Drawable, targetSize: Int): Bitmap {
        val result = createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val copy = drawable.constantState?.newDrawable(resources)?.mutate() ?: drawable
        val srcWidth = copy.intrinsicWidth
        val srcHeight = copy.intrinsicHeight
        val drawWidth: Int
        val drawHeight: Int
        if (srcWidth > 0 && srcHeight > 0 && srcWidth != srcHeight) {
            val scale = min(targetSize.toFloat() / srcWidth, targetSize.toFloat() / srcHeight)
            drawWidth = (srcWidth * scale).roundToInt().coerceIn(1, targetSize)
            drawHeight = (srcHeight * scale).roundToInt().coerceIn(1, targetSize)
        } else {
            drawWidth = targetSize
            drawHeight = targetSize
        }
        val left = (targetSize - drawWidth) / 2
        val top = (targetSize - drawHeight) / 2
        copy.setBounds(left, top, left + drawWidth, top + drawHeight)
        copy.draw(canvas)
        return result
    }

    /** 去掉透明留白 → 等比铺满目标尺寸 → 圆形遮罩（圆外透明）。 */
    private fun circularize(source: Bitmap, size: Int): Bitmap {
        val safeSize = size.coerceAtLeast(1)
        val content = contentBounds(source)
        val output = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val scale = min(safeSize.toFloat() / content.width(), safeSize.toFloat() / content.height())
        val drawWidth = content.width() * scale
        val drawHeight = content.height() * scale
        val left = (safeSize - drawWidth) / 2f
        val top = (safeSize - drawHeight) / 2f
        val src = Rect(content)
        val dst = RectF(left, top, left + drawWidth, top + drawHeight)
        val circle = Path().apply {
            addCircle(safeSize / 2f, safeSize / 2f, safeSize / 2f, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(circle)
        canvas.drawBitmap(source, src, dst, paint)
        canvas.restore()
        return output
    }

    private fun contentBounds(bitmap: Bitmap): Rect {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        var left = width
        var top = height
        var right = 0
        var bottom = 0
        for (index in pixels.indices) {
            if (pixels[index] ushr 24 > ALPHA_THRESHOLD) {
                val x = index % width
                val y = index / width
                if (x < left) left = x
                if (x + 1 > right) right = x + 1
                if (y < top) top = y
                if (y + 1 > bottom) bottom = y + 1
            }
        }
        return if (left < right && top < bottom) Rect(left, top, right, bottom) else Rect(0, 0, width, height)
    }

    // AOSP AdaptiveIconDrawable 标准 108dp 图层到 72dp 可见视口的换算因子（4 / 3）。
    private const val ADAPTIVE_VIEWPORT_DIVISOR = 1.3333334f
}
