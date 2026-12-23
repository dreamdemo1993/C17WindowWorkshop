package com.c17.window.workshop.ui.component

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.c17.window.workshop.config.TriggerShape
import com.c17.window.workshop.ui.theme.LocalAppDarkMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal enum class CornerPreviewDimension {
    Range,
    Horizontal,
    Vertical,
}

@Stable
internal class CornerTriggerPreviewState(
    initialShape: TriggerShape = TriggerShape.DEFAULT,
    initialRangeDp: Int,
    initialHorizontalDp: Int,
    initialVerticalDp: Int,
) {
    var shape by mutableStateOf(initialShape)
        private set
    var rangeDp by mutableFloatStateOf(initialRangeDp.toFloat())
        private set
    var horizontalDp by mutableFloatStateOf(initialHorizontalDp.toFloat())
        private set
    var verticalDp by mutableFloatStateOf(initialVerticalDp.toFloat())
        private set
    var activeDimension by mutableStateOf<CornerPreviewDimension?>(null)
        private set
    var isAdjustingRange by mutableStateOf(false)
        private set
    var isAdjustingHorizontal by mutableStateOf(false)
        private set
    var isAdjustingVertical by mutableStateOf(false)
        private set
    var releaseGeneration by mutableIntStateOf(0)
        private set

    val isActive: Boolean
        get() = isAdjustingRange || isAdjustingHorizontal || isAdjustingVertical

    fun syncConfirmed(
        shape: TriggerShape,
        rangeDp: Int,
        horizontalDp: Int,
        verticalDp: Int,
    ) {
        this.shape = shape
        if (!isAdjustingRange) this.rangeDp = rangeDp.toFloat()
        if (!isAdjustingHorizontal) this.horizontalDp = horizontalDp.toFloat()
        if (!isAdjustingVertical) this.verticalDp = verticalDp.toFloat()
    }

    fun updateRangePreview(draftDp: Float) {
        rangeDp = draftDp
        activeDimension = CornerPreviewDimension.Range
        isAdjustingRange = true
    }

    fun finishRangePreview() {
        if (!isAdjustingRange) return
        isAdjustingRange = false
        settle()
    }

    fun updateHorizontalPreview(draftDp: Float) {
        horizontalDp = draftDp
        activeDimension = CornerPreviewDimension.Horizontal
        isAdjustingHorizontal = true
    }

    fun finishHorizontalPreview() {
        if (!isAdjustingHorizontal) return
        isAdjustingHorizontal = false
        settle()
    }

    fun updateVerticalPreview(draftDp: Float) {
        verticalDp = draftDp
        activeDimension = CornerPreviewDimension.Vertical
        isAdjustingVertical = true
    }

    fun finishVerticalPreview() {
        if (!isAdjustingVertical) return
        isAdjustingVertical = false
        settle()
    }

    private fun settle() {
        activeDimension = when {
            isAdjustingRange -> CornerPreviewDimension.Range
            isAdjustingHorizontal -> CornerPreviewDimension.Horizontal
            isAdjustingVertical -> CornerPreviewDimension.Vertical
            else -> null
        }
        if (!isActive) releaseGeneration++
    }

    fun dismiss() {
        isAdjustingRange = false
        isAdjustingHorizontal = false
        isAdjustingVertical = false
        activeDimension = null
        releaseGeneration = 0
    }
}

/**
 * 只在调整滑条时显示，不接收输入。几何与命中判定同源（见 CornerTriggerRegion）：
 * 扇形为四分之一圆；三角形以屏幕角落为直角顶点，两条直角边分别沿底边与侧边。
 */
@Composable
internal fun CornerTriggerPreview(
    state: CornerTriggerPreviewState,
    leftEnabled: Boolean,
    rightEnabled: Boolean,
) {
    val primaryColor = MiuixTheme.colorScheme.primary
    val neutralColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val isDark = LocalAppDarkMode.current
    val visibility = remember { Animatable(0f) }

    LaunchedEffect(state.isActive, state.releaseGeneration) {
        if (state.isActive) {
            if (!ValueAnimator.areAnimatorsEnabled()) {
                visibility.snapTo(1f)
            } else {
                visibility.animateTo(targetValue = 1f, animationSpec = androidx.compose.animation.core.tween(120))
            }
        } else if (state.releaseGeneration == 0) {
            visibility.snapTo(0f)
        } else {
            delay(150L)
            if (!ValueAnimator.areAnimatorsEnabled()) {
                visibility.snapTo(0f)
            } else {
                visibility.animateTo(targetValue = 0f, animationSpec = androidx.compose.animation.core.tween(200))
            }
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val alpha = visibility.value.coerceIn(0f, 1f)
        if (alpha <= 0.004f) return@Canvas
        val radius = state.rangeDp.dp.toPx()
        val horizontal = state.horizontalDp.dp.toPx()
        val vertical = state.verticalDp.dp.toPx()
        val bottom = size.height
        val strokeWidth = 2.dp.toPx()
        val dash = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx()))
        val fillBoost = if (isDark) 0.26f else 0.22f

        fun sector(startAngle: Float, topLeft: Offset, enabled: Boolean) {
            val color = if (enabled) primaryColor else neutralColor
            drawArc(
                color = color.copy(alpha = (if (enabled) fillBoost else 0.08f) * alpha),
                startAngle = startAngle,
                sweepAngle = 90f,
                useCenter = true,
                topLeft = topLeft,
                size = Size(radius * 2f, radius * 2f),
            )
            drawArc(
                color = color.copy(alpha = (if (enabled) 0.82f else 0.30f) * alpha),
                startAngle = startAngle,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = topLeft,
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = strokeWidth, pathEffect = dash),
            )
        }

        fun triangle(cornerX: Float, mirror: Boolean, enabled: Boolean) {
            val color = if (enabled) primaryColor else neutralColor
            val path = Path().apply {
                moveTo(cornerX, bottom)
                lineTo(if (mirror) cornerX - horizontal else cornerX + horizontal, bottom)
                lineTo(cornerX, bottom - vertical)
                close()
            }
            drawPath(
                path,
                color = color.copy(alpha = (if (enabled) fillBoost else 0.08f) * alpha),
            )
            drawPath(
                path,
                color = color.copy(alpha = (if (enabled) 0.82f else 0.30f) * alpha),
                style = Stroke(width = strokeWidth, pathEffect = dash),
            )
        }

        when (state.shape) {
            TriggerShape.Sector -> {
                sector(startAngle = 270f, topLeft = Offset(-radius, bottom - radius), enabled = leftEnabled)
                sector(startAngle = 180f, topLeft = Offset(size.width - radius, bottom - radius), enabled = rightEnabled)
            }
            TriggerShape.Triangle -> {
                triangle(cornerX = 0f, mirror = false, enabled = leftEnabled)
                triangle(cornerX = size.width, mirror = true, enabled = rightEnabled)
            }
        }
    }
}
