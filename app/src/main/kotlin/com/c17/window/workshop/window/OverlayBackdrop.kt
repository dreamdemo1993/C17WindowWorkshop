package com.c17.window.workshop.window

/** 扇形使用的遮罩强度。 */
internal object OverlayBackdrop {
    const val MAX_ALPHA = 0.1f

    fun color(progress: Float = 1f): Int =
        (progress.coerceIn(0f, 1f) * MAX_ALPHA * 255).toInt() shl 24
}
