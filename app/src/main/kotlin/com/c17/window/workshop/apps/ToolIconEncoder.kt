package com.c17.window.workshop.apps

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.util.Base64
import com.c17.window.workshop.config.ModulePreferences
import java.io.ByteArrayOutputStream
import kotlin.math.min

/**
 * 用户选择的图片 → 侧边栏工具自定义图标（圆形裁剪后的透明底 PNG，Base64）。
 *
 * 处理规则：居中裁成方形 → 大于 [ModulePreferences.TOOL_ICON_PX] 的等比缩到该尺寸，
 * **小于该尺寸的保持原样**（只缩不放）→ 以抗锯齿圆角遮罩裁成圆形，圆外透明 → PNG 无损压缩。
 * 任何一步失败都返回 null，由调用方保持原图标不变。
 */
internal object ToolIconEncoder {
    private const val MAX_INPUT_BYTES = 32 * 1024 * 1024

    /** 解码并编码用户选择的图片；失败返回 null。 */
    fun encode(context: Context, uri: Uri): String? =
        runCatching {
            val bytes =
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    readBounded(stream) ?: return null
                } ?: return null
            val source = decodeBounded(bytes, ModulePreferences.TOOL_ICON_PX) ?: return null
            val icon = circularIcon(source, ModulePreferences.TOOL_ICON_PX)
            ByteArrayOutputStream().use { stream ->
                if (!icon.compress(Bitmap.CompressFormat.PNG, 100, stream)) return null
                Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            }
        }.getOrNull()

    private fun readBounded(stream: java.io.InputStream): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            total += read
            if (total > MAX_INPUT_BYTES) return null
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    /** 先读边界再按需采样解码，避免超大图片直接展开占满内存；短边不大于上限时保持原尺寸。 */
    private fun decodeBounded(bytes: ByteArray, maxSize: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val shortSide = min(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (shortSide / (sample * 2) >= maxSize) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    /** 居中裁方 → 只缩不放 → 圆形遮罩（圆外透明）。 */
    private fun circularIcon(source: Bitmap, maxSize: Int): Bitmap {
        val side = min(source.width, source.height).coerceAtLeast(1)
        val left = (source.width - side) / 2
        val top = (source.height - side) / 2
        val square =
            if (source.width == side && source.height == side) {
                source
            } else {
                Bitmap.createBitmap(source, left, top, side, side)
            }
        val size = min(side, maxSize)
        val scaled =
            if (size == side) {
                square
            } else {
                Bitmap.createScaledBitmap(square, size, size, true)
            }
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            }
        val radius = size / 2f
        canvas.drawCircle(radius, radius, radius, paint)
        return output
    }
}
