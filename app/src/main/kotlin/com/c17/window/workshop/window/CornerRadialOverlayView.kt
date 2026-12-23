package com.c17.window.workshop.window

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.SystemClock
import android.view.Choreographer
import android.view.HapticFeedbackConstants
import android.view.RoundedCorner
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import com.c17.window.workshop.config.ModulePreferences
import com.c17.window.workshop.config.PinnedTarget
import com.c17.window.workshop.gesture.CornerSide
import com.c17.window.workshop.gesture.RadialGeometry
import com.c17.window.workshop.gesture.RadialLayout
import com.c17.window.workshop.platform.coloros.AppCatalogSnapshot
import com.c17.window.workshop.platform.coloros.RadialEntry
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** 纯原生角落扇形浮窗；只绘制当前可用的固定项。 */
@SuppressLint("ViewConstructor")
internal class CornerRadialOverlayView(
    context: Context,
    private val listener: Listener,
) : FrameLayout(context) {
    interface Listener {
        fun onEntryCommitted(entry: RadialEntry, side: CornerSide)

        fun onDismissRequested()

        fun onCleanupFailed(throwable: Throwable)
    }

    private enum class ExitMode { None, CancelDismiss, CommitFade }

    private val radialCanvas = RadialCanvasView(context)
    private var colors = RadialOverlayColors.resolve(resources.configuration)
    private var metrics: RadialVisualMetrics? = null
    private var layout = EMPTY_LAYOUT
    private var appliedWindowInsets: WindowInsets? = null
    private var catalog = AppCatalogSnapshot()
    private var side = CornerSide.Right
    private var latestX = 0f
    private var latestY = 0f
    /** 扇形菜单图标距角落百分比；由协调器在 begin 前按设置赋值。 */
    var radialRadiusPercent: Int = 100

    private var selectedIndex: Int? = null

    private var animationsEnabled = ValueAnimator.areAnimatorsEnabled()
    private var exitMode = ExitMode.None
    private var pendingCommitEntry: RadialEntry? = null
    private var dismissing = false
    private var dismissNotified = false
    private var disposed = false
    private var lastTickUptime = 0L

    private var entryProgress = 0f
    private var entryStartUptime = 0L
    private var handoffEntryProgress = 0f
    private var exitProgress = 0f
    private var exitStartUptime = 0L
    private var itemRingValues = FloatArray(0)
    private var itemRingStarts = FloatArray(0)
    private var itemRingTargetStates = BooleanArray(0)
    private var itemRingChangeUptimes = LongArray(0)

    private var frameLoopScheduled = false
    private val frameCallback = Choreographer.FrameCallback(::onAnimationFrame)
    private val timeout = Runnable(::requestDismiss)
    private val dismissFallback = Runnable(::completePendingExit)

    init {
        isFocusableInTouchMode = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        addView(radialCanvas, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun begin(
        side: CornerSide,
        catalog: AppCatalogSnapshot,
        x: Float,
        y: Float,
    ) {
        check(!isAttachedToWindow) { "Overlay must be initialized before it is attached" }
        require(catalog.radialApps.isNotEmpty()) { "Overlay requires at least one available entry" }
        this.side = side
        this.catalog = catalog
        colors = RadialOverlayColors.resolve(resources.configuration)
        animationsEnabled = ValueAnimator.areAnimatorsEnabled()
        latestX = x
        latestY = y
        selectedIndex = null
        exitMode = ExitMode.None
        pendingCommitEntry = null
        dismissing = false
        dismissNotified = false
        entryProgress = if (animationsEnabled) 0f else 1f
        entryStartUptime = 0L
        handoffEntryProgress = 0f
        exitProgress = 0f
        resetSelectionRings(catalog.radialApps.size)

        // 挂载前先同步当前窗口尺寸与 Insets，避免首帧与 Insets 到达后圆心位置跳变。
        val windowMetrics = context.getSystemService(WindowManager::class.java)?.currentWindowMetrics
        if (windowMetrics != null) {
            appliedWindowInsets = windowMetrics.windowInsets
            val bounds = windowMetrics.bounds
            updateLayout(
                requestedWidth = bounds.width(),
                requestedHeight = bounds.height(),
                safeInsets = currentSafeInsets(),
            )
        } else {
            val displayMetrics = resources.displayMetrics
            updateLayout(
                requestedWidth = displayMetrics.widthPixels,
                requestedHeight = displayMetrics.heightPixels,
                safeInsets = OverlaySafeInsets(),
            )
        }
        removeCallbacks(timeout)
        postDelayed(timeout, GESTURE_TIMEOUT_MS)
    }

    fun updateRadialAppearance(next: AppCatalogSnapshot) {
        if (disposed || dismissing) return
        // 只替换同一批应用的图像，不在滑选途中交换目标或重置入场动画。
        if (catalog.radialApps.map { it.target } != next.radialApps.map { it.target }) return
        catalog = next
        radialCanvas.invalidate()
    }

    fun updateGesture(x: Float, y: Float): Int? {
        latestX = x
        latestY = y
        if (dismissing) return selectedIndex
        removeCallbacks(timeout)
        postDelayed(timeout, GESTURE_TIMEOUT_MS)
        updateGestureFromLatestPoint()
        return selectedIndex
    }

    fun finishGesture() {
        val entry = selectedIndex?.let(catalog.radialApps::getOrNull)
        if (entry == null) {
            dismissAnimated()
            return
        }
        if (entry.target is PinnedTarget.App) {
            commitImmediateAndFade(entry)
        } else {
            dismissAnimated(entry)
        }
    }

    fun cancelGesture() {
        dismissAnimated()
    }

    fun dismissAnimated() = dismissAnimated(pendingCommit = null)

    fun disposeOverlay(): Throwable? {
        if (disposed) return null
        disposed = true
        stopFrameLoop()
        removeCallbacks(timeout)
        removeCallbacks(dismissFallback)
        return null
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!disposed && exitMode == ExitMode.None) {
            if (animationsEnabled) {
                entryProgress = 0f
                entryStartUptime = 0L
                scheduleFrameLoop()
            } else {
                entryProgress = 1f
                radialCanvas.invalidate()
            }
        }
        post {
            if (!disposed && isAttachedToWindow) {
                performHapticFeedback(HapticFeedbackConstants.GESTURE_START)
            }
        }
    }

    override fun onDetachedFromWindow() {
        disposeOverlay()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (oldw != 0 && (oldw != w || oldh != h)) {
            requestDismiss()
            return
        }
        updateLayout()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        colors = RadialOverlayColors.resolve(newConfig)
        updateLayout()
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        appliedWindowInsets = insets
        val result = super.onApplyWindowInsets(insets)
        updateLayout()
        return result
    }

    private fun resetSelectionRings(count: Int) {
        itemRingValues = FloatArray(count)
        itemRingStarts = FloatArray(count)
        itemRingTargetStates = BooleanArray(count)
        itemRingChangeUptimes = LongArray(count)
    }

    private fun updateLayout() {
        if (width <= 0 || height <= 0 || disposed) return
        updateLayout(
            requestedWidth = width,
            requestedHeight = height,
            safeInsets = currentSafeInsets(),
        )
    }

    private fun updateLayout(
        requestedWidth: Int,
        requestedHeight: Int,
        safeInsets: OverlaySafeInsets,
    ) {
        if (requestedWidth <= 0 || requestedHeight <= 0 || disposed) return
        if (catalog.radialApps.isEmpty()) return
        val radialInsets = currentRadialInsets()
        val safeWidth = (requestedWidth - radialInsets.left - radialInsets.right).coerceAtLeast(1f)
        val safeHeight = (requestedHeight - radialInsets.top - radialInsets.bottom).coerceAtLeast(1f)
        val nextMetrics =
            RadialIconGeometry.fit(
                width = requestedWidth.toFloat(),
                height = requestedHeight.toFloat(),
                density = resources.displayMetrics.density,
                safeInsets = radialInsets,
                itemCount = catalog.radialApps.size,
                radiusScale = ModulePreferences.coerceRadialRadiusPercent(radialRadiusPercent) / 100f,
            )
        metrics = nextMetrics
        layout =
            RadialGeometry.layout(
                side = side,
                width = safeWidth,
                height = safeHeight,
                offsetX = radialInsets.left,
                offsetY = radialInsets.top,
                radius = nextMetrics.radius,
                itemCount = catalog.radialApps.size,
            )
        if (!dismissing) updateGestureFromLatestPoint()
        radialCanvas.invalidate()
    }

    private fun updateGestureFromLatestPoint() {
        val currentMetrics = metrics ?: return
        if (layout.itemCenters.isEmpty()) return
        val next =
            RadialGeometry.selection(
                layout = layout,
                x = latestX,
                y = latestY,
                previous = selectedIndex,
                enterRadius = currentMetrics.selectionEnterRadius,
                keepRadius = currentMetrics.selectionKeepRadius,
            )
        if (next == selectedIndex) return
        selectedIndex = next
        val now = SystemClock.uptimeMillis()
        for (i in itemRingTargetStates.indices) {
            val shouldSelect = i == next
            if (itemRingTargetStates[i] != shouldSelect) {
                itemRingTargetStates[i] = shouldSelect
                if (!animationsEnabled) {
                    itemRingValues[i] = if (shouldSelect) 1f else 0f
                } else {
                    itemRingStarts[i] = itemRingValues[i]
                    itemRingChangeUptimes[i] = now
                }
            }
        }
        if (animationsEnabled) scheduleFrameLoop() else radialCanvas.invalidate()
        if (next != null && now - lastTickUptime >= TICK_INTERVAL_MS) {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            lastTickUptime = now
        }
    }

    private fun commitImmediateAndFade(entry: RadialEntry) {
        if (dismissing || disposed) return
        dismissing = true
        dismissNotified = true
        removeCallbacks(timeout)
        // 先立即按侧边栏自由窗协议发起启动，同时快速淡出扇形与遮罩。
        listener.onEntryCommitted(entry, side)
        if (!animationsEnabled) {
            listener.onDismissRequested()
            return
        }
        pendingCommitEntry = null
        handoffEntryProgress = entryProgress
        exitMode = ExitMode.CommitFade
        exitProgress = 0f
        exitStartUptime = 0L
        removeCallbacks(dismissFallback)
        val durationScale = ValueAnimator.getDurationScale().coerceAtLeast(1f)
        val fallbackDelay = (COMMIT_FADE_MILLIS * durationScale + DISMISS_FALLBACK_GRACE_MS).roundToInt().toLong()
        postDelayed(dismissFallback, fallbackDelay)
        scheduleFrameLoop()
    }

    private fun dismissAnimated(pendingCommit: RadialEntry?) {
        if (dismissing || disposed) return
        dismissing = true
        removeCallbacks(timeout)
        pendingCommitEntry = pendingCommit
        handoffEntryProgress = entryProgress
        if (!animationsEnabled) {
            completePendingExit()
            return
        }
        exitMode = ExitMode.CancelDismiss
        exitProgress = 0f
        exitStartUptime = 0L
        removeCallbacks(dismissFallback)
        val durationScale = ValueAnimator.getDurationScale().coerceAtLeast(1f)
        val fallbackDelay =
            (RadialDismissMotion.DURATION_MILLIS * durationScale + DISMISS_FALLBACK_GRACE_MS)
                .roundToInt()
                .toLong()
        postDelayed(dismissFallback, fallbackDelay)
        scheduleFrameLoop()
    }

    private fun completePendingExit() {
        removeCallbacks(dismissFallback)
        if (disposed) return
        val commit = pendingCommitEntry
        pendingCommitEntry = null
        exitMode = ExitMode.None
        if (commit == null) {
            if (dismissNotified) {
                removeCallbacks(timeout)
                listener.onDismissRequested()
            } else {
                requestDismiss()
            }
        } else if (!dismissNotified) {
            dismissNotified = true
            removeCallbacks(timeout)
            listener.onEntryCommitted(commit, side)
        }
    }

    private fun requestDismiss() {
        if (dismissNotified || disposed) {
            if (!disposed && exitMode == ExitMode.CommitFade) {
                removeCallbacks(dismissFallback)
                listener.onDismissRequested()
            }
            return
        }
        dismissNotified = true
        removeCallbacks(timeout)
        removeCallbacks(dismissFallback)
        listener.onDismissRequested()
    }

    private fun scheduleFrameLoop() {
        if (frameLoopScheduled || disposed) return
        frameLoopScheduled = true
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    private fun stopFrameLoop() {
        if (!frameLoopScheduled) return
        frameLoopScheduled = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }

    private fun onAnimationFrame(frameTimeNanos: Long) {
        frameLoopScheduled = false
        if (disposed) return
        val now = frameTimeNanos / 1_000_000L
        val scale = ValueAnimator.getDurationScale().coerceAtLeast(0.01f)
        var keepRunning = false

        if (exitMode == ExitMode.None && entryProgress < 1f) {
            if (entryStartUptime == 0L) entryStartUptime = now
            val duration = RadialEntryMotion.DURATION_MILLIS * scale
            entryProgress = ((now - entryStartUptime) / duration).coerceIn(0f, 1f)
            if (entryProgress < 1f) keepRunning = true
        }

        val ringDuration = RadialEntryMotion.SELECTION_DURATION_MILLIS * scale
        for (i in itemRingValues.indices) {
            val target = if (itemRingTargetStates[i]) 1f else 0f
            val current = itemRingValues[i]
            if (current != target) {
                val startTime = itemRingChangeUptimes[i]
                val elapsed = (now - startTime).coerceAtLeast(0L)
                val fraction = (elapsed / ringDuration).coerceIn(0f, 1f)
                val eased = RadialEntryMotion.selectionProgress(fraction)
                itemRingValues[i] = itemRingStarts[i] + (target - itemRingStarts[i]) * eased
                if (fraction < 1f) keepRunning = true else itemRingValues[i] = target
            }
        }

        if (exitMode != ExitMode.None) {
            if (exitStartUptime == 0L) exitStartUptime = now
            val totalMillis =
                if (exitMode == ExitMode.CommitFade) COMMIT_FADE_MILLIS else RadialDismissMotion.DURATION_MILLIS
            val duration = totalMillis * scale
            exitProgress = ((now - exitStartUptime) / duration).coerceIn(0f, 1f)
            if (exitProgress >= 1f) {
                radialCanvas.invalidate()
                if (exitMode == ExitMode.CommitFade) {
                    exitMode = ExitMode.None
                    removeCallbacks(dismissFallback)
                    listener.onDismissRequested()
                } else {
                    completePendingExit()
                }
                return
            }
            keepRunning = true
        }

        radialCanvas.invalidate()
        if (keepRunning) scheduleFrameLoop()
    }

    private fun currentRadialInsets(): OverlaySafeInsets {
        val windowInsets = appliedWindowInsets ?: rootWindowInsets ?: return OverlaySafeInsets()
        val insets = windowInsets.getInsets(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime(),
        )
        return OverlaySafeInsets(insets.left.toFloat(), insets.top.toFloat(), insets.right.toFloat(), insets.bottom.toFloat())
    }

    private fun currentSafeInsets(): OverlaySafeInsets {
        val windowInsets = appliedWindowInsets ?: rootWindowInsets ?: return OverlaySafeInsets()
        val drawingInsets =
            windowInsets.getInsets(
                WindowInsets.Type.systemBars() or
                    WindowInsets.Type.displayCutout() or
                    WindowInsets.Type.ime(),
            )
        val gestureInsets =
            windowInsets.getInsets(
                WindowInsets.Type.systemGestures() or
                    WindowInsets.Type.mandatorySystemGestures(),
            )
        val topLeft = windowInsets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)
        val topRight = windowInsets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)
        val bottomLeft = windowInsets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)
        val bottomRight = windowInsets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)
        return OverlaySafeInsets(
            left = maxOf(drawingInsets.left, gestureInsets.left).toFloat(),
            top =
                maxOf(
                    drawingInsets.top,
                    gestureInsets.top,
                    topLeft?.radius ?: 0,
                    topRight?.radius ?: 0,
                ).toFloat(),
            right = maxOf(drawingInsets.right, gestureInsets.right).toFloat(),
            bottom =
                maxOf(
                    drawingInsets.bottom,
                    gestureInsets.bottom,
                    bottomLeft?.radius ?: 0,
                    bottomRight?.radius ?: 0,
                ).toFloat(),
        )
    }

    private inner class RadialCanvasView(context: Context) : View(context) {
        private val scrimPaint = Paint().apply { color = Color.BLACK }
        private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
        private val edgeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = ICON_EDGE_WIDTH_PX
        }
        private val ringStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
        }

        private val circlePath = Path()
        private val dstRect = RectF()

        init {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        override fun onDraw(canvas: Canvas) {
            if (disposed) return
            val currentMetrics = metrics ?: return
            val effectiveProgress =
                when {
                    !animationsEnabled -> 1f
                    exitMode != ExitMode.None -> handoffEntryProgress
                    else -> entryProgress
                }
            val entrySample = RadialEntryMotion.sample(effectiveProgress)
            val commitSample = if (exitMode == ExitMode.CommitFade) RadialExitMotion.sample(exitProgress) else null
            val cancelSample = if (exitMode == ExitMode.CancelDismiss) RadialDismissMotion.sample(exitProgress) else null

            val scrimFraction =
                when {
                    commitSample != null -> entrySample.contentAlpha * commitSample.scrimAlpha
                    cancelSample != null -> entrySample.contentAlpha * cancelSample.contentAlpha
                    else -> entrySample.contentAlpha
                }
            val scrimAlphaInt = (OverlayBackdrop.MAX_ALPHA * scrimFraction * 255f).roundToInt().coerceIn(0, 255)
            if (scrimAlphaInt > 0) {
                scrimPaint.alpha = scrimAlphaInt
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)
            }

            val fadeAlpha = commitSample?.contentAlpha ?: 1f
            val fadeScale = commitSample?.contentScale ?: 1f
            drawRadialItems(
                canvas = canvas,
                visualMetrics = currentMetrics,
                radialLayout = layout,
                entryProgress = effectiveProgress,
                cancelSample = cancelSample,
                dismissalBlend = if (cancelSample != null) exitProgress.coerceIn(0f, 1f) else 0f,
                fadeAlpha = fadeAlpha,
                fadeScale = fadeScale,
            )
        }

        private fun drawRadialItems(
            canvas: Canvas,
            visualMetrics: RadialVisualMetrics,
            radialLayout: RadialLayout,
            entryProgress: Float,
            cancelSample: RadialDismissVisuals?,
            dismissalBlend: Float,
            fadeAlpha: Float,
            fadeScale: Float,
        ) {
            val radialApps = catalog.radialApps
            if (radialApps.isEmpty()) return
            val itemCount = minOf(radialLayout.itemCenters.size, radialApps.size)
            val direction = if (radialLayout.side == CornerSide.Left) 1f else -1f
            val overshootScale = direction * RadialEntryMotion.HORIZONTAL_OVERSHOOT_DP * visualMetrics.pixelsPerBaseDp

            for (index in 0 until itemCount) {
                val destination = radialLayout.itemCenters[index]
                val slot = (itemCount - index - 1).coerceAtLeast(0)
                val itemEntry = RadialEntryMotion.sampleItem(entryProgress, slot, itemCount)
                val motion =
                    if (cancelSample == null) {
                        itemEntry
                    } else {
                        RadialEntryVisuals(
                            contentAlpha = itemEntry.contentAlpha * cancelSample.contentAlpha,
                            radialProgress =
                                cancelSample.radialProgress +
                                    (itemEntry.radialProgress - 1f) * (1f - dismissalBlend),
                            horizontalOvershoot =
                                cancelSample.horizontalOvershoot +
                                    itemEntry.horizontalOvershoot * (1f - dismissalBlend),
                            rotationDegrees =
                                cancelSample.rotationDegrees +
                                    itemEntry.rotationDegrees * (1f - dismissalBlend),
                            iconScale =
                                cancelSample.iconScale +
                                    (itemEntry.iconScale - 1f) * (1f - dismissalBlend),
                            angularOffsetDegrees = itemEntry.angularOffsetDegrees * (1f - dismissalBlend),
                        )
                    }
                val itemAlpha = (motion.contentAlpha * fadeAlpha).coerceIn(0f, 1f)
                if (itemAlpha <= 0f) continue

                val rawDx = destination.x - radialLayout.origin.x
                val rawDy = destination.y - radialLayout.origin.y
                val angleOffsetRad = Math.toRadians((direction * motion.angularOffsetDegrees).toDouble())
                val cosA = cos(angleOffsetRad).toFloat()
                val sinA = sin(angleOffsetRad).toFloat()
                val rotatedDx = rawDx * cosA - rawDy * sinA
                val rotatedDy = rawDx * sinA + rawDy * cosA
                val overshoot = overshootScale * motion.horizontalOvershoot
                val centerX = radialLayout.origin.x + rotatedDx * motion.radialProgress + overshoot
                val centerY = radialLayout.origin.y + rotatedDy * motion.radialProgress
                val scale = motion.iconScale * fadeScale
                val diameter = visualMetrics.iconDiameter * scale
                if (diameter <= 0f) continue

                val ringProgress = itemRingValues.getOrNull(index) ?: 0f
                canvas.save()
                canvas.rotate(-direction * motion.rotationDegrees, centerX, centerY)

                val entry = radialApps[index]
                drawCircularIcon(canvas, entry.icon, centerX, centerY, diameter, itemAlpha)
                drawIconFinish(canvas, centerX, centerY, diameter, itemAlpha)
                drawSelectionRing(canvas, centerX, centerY, diameter, scale, visualMetrics.itemPadding, ringProgress, itemAlpha)
                entry.badge?.let { badge ->
                    val offsetFraction =
                        if (radialLayout.side == CornerSide.Left) entry.badgeLeftOffsetFraction else 0f
                    drawBadge(canvas, badge, centerX, centerY, diameter, itemAlpha, offsetFraction)
                }

                canvas.restore()
            }
        }

        private fun drawCircularIcon(
            canvas: Canvas,
            bitmap: android.graphics.Bitmap,
            centerX: Float,
            centerY: Float,
            diameter: Float,
            alpha: Float,
        ) {
            if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return
            val aspectRatio = bitmap.width.toFloat() / bitmap.height
            val drawWidth = if (aspectRatio >= 1f) diameter else diameter * aspectRatio
            val drawHeight = if (aspectRatio >= 1f) diameter / aspectRatio else diameter
            val halfW = drawWidth / 2f
            val halfH = drawHeight / 2f
            val radius = diameter / 2f

            circlePath.rewind()
            circlePath.addCircle(centerX, centerY, radius, Path.Direction.CW)
            dstRect.set(centerX - halfW, centerY - halfH, centerX + halfW, centerY + halfH)
            bitmapPaint.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)

            canvas.save()
            canvas.clipPath(circlePath)
            canvas.drawBitmap(bitmap, null, dstRect, bitmapPaint)
            canvas.restore()
        }

        private fun drawIconFinish(
            canvas: Canvas,
            centerX: Float,
            centerY: Float,
            diameter: Float,
            alpha: Float,
        ) {
            if (diameter <= ICON_EDGE_WIDTH_PX * 2f) return
            val radius = diameter / 2f
            if (colors.iconShadeAlpha > 0f) {
                shadePaint.alpha = (colors.iconShadeAlpha * alpha * 255f).roundToInt().coerceIn(0, 255)
                if (shadePaint.alpha > 0) canvas.drawCircle(centerX, centerY, radius, shadePaint)
            }
            edgeStrokePaint.alpha = (ICON_EDGE_ALPHA * alpha * 255f).roundToInt().coerceIn(0, 255)
            if (edgeStrokePaint.alpha > 0) {
                canvas.drawCircle(centerX, centerY, radius - ICON_EDGE_WIDTH_PX / 2f, edgeStrokePaint)
            }
        }

        private fun drawSelectionRing(
            canvas: Canvas,
            centerX: Float,
            centerY: Float,
            diameter: Float,
            scale: Float,
            itemPadding: Float,
            ringProgress: Float,
            alpha: Float,
        ) {
            val strokeWidth = itemPadding * scale * ringProgress
            if (strokeWidth <= 0f) return
            ringStrokePaint.strokeWidth = strokeWidth
            ringStrokePaint.alpha = (RadialEntryMotion.SELECTION_RING_ALPHA * alpha * 255f).roundToInt().coerceIn(0, 255)
            if (ringStrokePaint.alpha > 0) {
                canvas.drawCircle(centerX, centerY, diameter / 2f + strokeWidth / 2f, ringStrokePaint)
            }
        }

        private fun drawBadge(
            canvas: Canvas,
            badge: android.graphics.Bitmap,
            centerX: Float,
            centerY: Float,
            size: Float,
            alpha: Float,
            horizontalOffsetFraction: Float,
        ) {
            if (badge.isRecycled || size <= 0f) return
            val half = size / 2f
            val dx = size * horizontalOffsetFraction
            dstRect.set(centerX - half + dx, centerY - half, centerX + half + dx, centerY + half)
            bitmapPaint.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
            canvas.drawBitmap(badge, null, dstRect, bitmapPaint)
        }
    }

    private companion object {
        val EMPTY_LAYOUT =
            RadialLayout(
                side = CornerSide.Right,
                origin = com.c17.window.workshop.gesture.GesturePoint(0f, 0f),
                radius = 0f,
                itemCenters = emptyList(),
            )
        // 应用图标统一白色描边：深色图标（如抖音）在深色遮罩上会出现一圈浅色光圈，故取消。
        // 保留描边宽度常量仅用于绘制条件判断；深色下仍由 shadePaint 压暗图标。
        const val ICON_EDGE_ALPHA = 0f
        // 描边固定为物理 1px 发丝线，不随密度和扇形缩放加粗。
        const val ICON_EDGE_WIDTH_PX = 1f
        const val COMMIT_FADE_MILLIS = 90L
        const val TICK_INTERVAL_MS = 80L
        const val GESTURE_TIMEOUT_MS = 5_000L
        const val DISMISS_FALLBACK_GRACE_MS = 260L
    }
}
