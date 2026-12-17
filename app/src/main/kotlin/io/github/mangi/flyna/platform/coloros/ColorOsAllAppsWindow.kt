package io.github.mangi.flyna.platform.coloros

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.core.view.isNotEmpty
import io.github.mangi.flyna.config.ModulePreferences
import io.github.mangi.flyna.window.AllAppsPanelGeometry
import io.github.mangi.flyna.window.AllAppsPanelMotion

/** 独立窗口只承载本次新建的全部内容；不挂接原侧栏父视图，也不改变其状态机。 */
internal class ColorOsAllAppsWindow(
    private val context: Context,
    val content: ColorOsAllAppsContent,
    /** 「全部」面板整体缩放百分比（来自设置滑条）；内容按原生尺寸布局后等比缩放。 */
    panelScalePercent: Int,
    private val onShown: () -> Unit,
    private val onClosed: () -> Unit,
    private val onExitStarted: () -> Unit,
    private val beforeTool: (() -> Unit) -> Unit,
    private val onFailure: (Exception) -> Unit,
) {
    private val manager = context.getSystemService(WindowManager::class.java)
    private val card = content.createCard()
    private var attached = false
    private var closed = false
    private var exiting = false
    private var entering = true
    private var animationStart = 0L
    private var durationScale = 1f
    private var notified = false
    private var hiddenAction: (() -> Unit)? = null
    private val dimensions = content.dimensions()
    private val mode = content.mode()
    private val leftSide = content.leftSide()
    private val panelScale = ModulePreferences.coercePanelScalePercent(panelScalePercent) / 100f
    private var insets: WindowInsets? = null
    private var backDispatcher: OnBackInvokedDispatcher? = null
    private val backCallback = OnBackInvokedCallback { back() }
    private val animation = Runnable { animateFrame() }
    private val timeout = Runnable { dismiss() }
    private val firstFrame = ViewTreeObserver.OnPreDrawListener { prepareFirstFrame() }
    private var waitingForFirstFrame = true
    private val root = object : FrameLayout(context) {
        override fun dispatchTouchEvent(event: MotionEvent): Boolean {
            if (exiting || entering) return true
            resetTimeout()
            return super.dispatchTouchEvent(event)
        }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_UP) back()
                return true
            }
            return super.dispatchKeyEvent(event)
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            backDispatcher = findOnBackInvokedDispatcher()?.also {
                it.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, backCallback)
            }
        }

        override fun onDetachedFromWindow() {
            backDispatcher?.unregisterOnBackInvokedCallback(backCallback)
            backDispatcher = null
            super.onDetachedFromWindow()
            if (!closed) dispose()
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            placeCard()
        }
    }

    init {
        root.setBackgroundColor(0)
        root.isFocusableInTouchMode = true
        root.clipChildren = false
        card.alpha = 0f
        card.visibility = View.INVISIBLE
        content.view.alpha = 0f
        card.isClickable = true
        val metrics = manager.currentWindowMetrics
        val safe = metrics.windowInsets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
        val native = AllAppsPanelGeometry.calculate(
            metrics.bounds.width(), metrics.bounds.height(), dimensions, mode, leftSide,
            safe.left, safe.top, safe.right, safe.bottom,
        )
        // 卡片始终按原生面板尺寸布局，再整体缩放到设置的比例，避免网格被挤压变形。
        @SuppressLint("RtlHardcoded")
        val cardLayout = FrameLayout.LayoutParams(native.width, native.height).apply {
            leftMargin = native.left
            topMargin = native.top
            gravity = Gravity.TOP or Gravity.LEFT
        }
        root.addView(card, cardLayout)
        applyPanelOffset(native)
        root.setOnClickListener { dismiss() }
        root.setOnApplyWindowInsetsListener { _, value ->
            insets = value
            placeCard()
            value
        }
        content.bindClose { dismiss() }
    }

    fun show() {
        check(!attached && !closed)
        val params = WindowManager.LayoutParams(
            -1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
            setFitInsetsTypes(0)
            title = "FlynaAllApps"
        }
        manager.addView(root, params)
        attached = true
        root.viewTreeObserver.addOnPreDrawListener(firstFrame)
        root.requestApplyInsets()
        root.requestFocus()
    }

    private fun prepareFirstFrame(): Boolean {
        if (closed) return true
        if (!waitingForFirstFrame) return true
        return try {
            val layout = card.layoutParams as FrameLayout.LayoutParams
            if (root.width <= 0 || root.height <= 0 || insets == null ||
                card.isLayoutRequested || card.width != layout.width || card.height != layout.height ||
                card.left != layout.leftMargin || card.top != layout.topMargin || !content.attachBlur()
            ) return false
            applyPanelOffset(nativeBounds)
            val initial = AllAppsPanelMotion.enter(0f)
            card.scaleX = initial.scale * panelScale
            card.scaleY = initial.scale * panelScale
            content.view.alpha = initial.alpha
            card.alpha = 1f
            card.visibility = View.VISIBLE
            waitingForFirstFrame = false
            root.viewTreeObserver.removeOnPreDrawListener(firstFrame)
            startAnimation()
            resetTimeout()
            true
        } catch (exception: Exception) {
            onFailure(exception)
            dispose()
            true
        }
    }

    fun isShown(): Boolean = attached && !closed && !exiting && !entering &&
        root.isShown && card.width > 0 && content.view.isNotEmpty()

    fun beginItemClick(afterHidden: (() -> Unit)? = null): Boolean {
        if (!isShown()) return false
        hiddenAction = afterHidden
        dismiss()
        return true
    }

    fun dismiss() {
        if (closed || exiting) return
        exiting = true
        entering = false
        onExitStarted()
        root.removeCallbacks(timeout)
        if (waitingForFirstFrame) {
            dispose()
            return
        }
        context.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(root.windowToken, 0)
        startAnimation()
    }

    fun dispose() {
        if (closed) return
        closed = true
        if (root.viewTreeObserver.isAlive) root.viewTreeObserver.removeOnPreDrawListener(firstFrame)
        hiddenAction = null
        root.removeCallbacks(animation)
        root.removeCallbacks(timeout)
        try {
            content.close()
        } catch (exception: Exception) {
            onFailure(exception)
        } finally {
            if (attached) {
                attached = false
                try {
                    manager.removeViewImmediate(root)
                } catch (_: IllegalArgumentException) {
                    // 系统已移除窗口。
                }
            }
            root.removeAllViews()
            onClosed()
        }
    }

    private fun back() = safely {
        if (!exiting && !content.leaveSearch()) dismiss()
    }

    // leftMargin 是物理坐标，必须与初次放置使用同一坐标系。
    @SuppressLint("RtlHardcoded")
    private fun placeCard() {
        if (closed || root.width <= 0 || root.height <= 0) return
        val safe = insets?.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
        val ime = insets?.getInsets(WindowInsets.Type.ime())?.bottom ?: 0
        val native = AllAppsPanelGeometry.calculate(
            root.width, root.height, dimensions, mode, leftSide,
            safe?.left ?: 0, safe?.top ?: 0, safe?.right ?: 0, maxOf(safe?.bottom ?: 0, ime),
        )
        nativeBounds = native
        val params = card.layoutParams as FrameLayout.LayoutParams
        if (params.width != native.width || params.height != native.height ||
            params.leftMargin != native.left || params.topMargin != native.top
        ) {
            params.width = native.width
            params.height = native.height
            params.leftMargin = native.left
            params.topMargin = native.top
            params.gravity = Gravity.TOP or Gravity.LEFT
            card.layoutParams = params
        }
        applyPanelOffset(native)
    }

    private var nativeBounds: AllAppsPanelGeometry.Bounds? = null

    /** 缩小后的可视矩形：左右锚定呼出侧，竖屏垂直居中，其余模式顶部对齐。 */
    private fun scaledBounds(native: AllAppsPanelGeometry.Bounds): AllAppsPanelGeometry.Bounds {
        val width = (native.width * panelScale).toInt().coerceAtLeast(1)
        val height = (native.height * panelScale).toInt().coerceAtLeast(1)
        val left = if (leftSide) native.left else native.left + native.width - width
        val top = if (mode == AllAppsPanelGeometry.Mode.Portrait) {
            native.top + (native.height - height) / 2
        } else {
            native.top
        }
        return AllAppsPanelGeometry.Bounds(left, top, width, height)
    }

    /** 围绕中心按 panelScale 缩放，并平移使可视区域恰好落在缩放后的矩形内。 */
    private fun applyPanelOffset(native: AllAppsPanelGeometry.Bounds?) {
        val bounds = native ?: return
        val scaled = scaledBounds(bounds)
        card.pivotX = bounds.width / 2f
        card.pivotY = bounds.height / 2f
        card.translationX = (scaled.left + scaled.width / 2f) - (bounds.left + bounds.width / 2f)
        card.translationY = (scaled.top + scaled.height / 2f) - (bounds.top + bounds.height / 2f)
    }

    private fun startAnimation() {
        root.removeCallbacks(animation)
        durationScale = ValueAnimator.getDurationScale()
        animationStart = SystemClock.uptimeMillis()
        if (!ValueAnimator.areAnimatorsEnabled() || durationScale <= 0f) {
            if (exiting) finishExit() else finishEnter()
            return
        }
        root.postOnAnimation(animation)
    }

    private fun animateFrame(): Unit = safely {
        if (closed) return@safely
        val elapsed = (SystemClock.uptimeMillis() - animationStart) / durationScale
        val frame = if (exiting) AllAppsPanelMotion.exit(elapsed / 1_000f) else AllAppsPanelMotion.enter(elapsed / 1_000f)
        // 材质底色不参与入场渐变，只有内容淡入；避免暗色桌面透入后再变亮。
        card.alpha = if (exiting) frame.alpha else 1f
        content.view.alpha = if (exiting) 1f else frame.alpha
        applyPanelOffset(nativeBounds)
        card.scaleX = frame.scale * panelScale
        card.scaleY = frame.scale * panelScale
        content.updateBlur(if (exiting) frame.alpha else 1f)
        if (exiting && (frame.alpha <= AllAppsPanelMotion.EXIT_ALPHA_THRESHOLD || elapsed >= AllAppsPanelMotion.MAX_DURATION_MS)) {
            finishExit()
        } else if (!exiting && ((frame.alpha >= 0.997f && frame.scale >= 0.997f) || elapsed >= AllAppsPanelMotion.MAX_DURATION_MS)) {
            finishEnter()
        } else {
            root.postOnAnimation(animation)
        }
    }

    private fun finishEnter() {
        entering = false
        card.alpha = 1f
        content.view.alpha = 1f
        card.scaleX = panelScale
        card.scaleY = panelScale
        content.updateBlur(1f)
        if (!notified) {
            notified = true
            onShown()
        }
    }

    private fun finishExit() {
        card.alpha = 0f
        root.setBackgroundColor(0)
        content.updateBlur(0f)
        val action = hiddenAction
        hiddenAction = null
        if (action == null) {
            dispose()
            return
        }
        // 先提交不可见帧，再执行原厂工具；短暂保留窗口所有权供系统判断前台发起者。
        root.postOnAnimation {
            safely {
                if (closed) return@safely
                beforeTool {
                    safely {
                        if (closed) return@safely
                        action()
                        root.postOnAnimation { if (!closed) dispose() }
                    }
                }
            }
        }
    }

    private fun resetTimeout() {
        root.removeCallbacks(timeout)
        root.postDelayed(timeout, 120_000L)
    }

    private inline fun safely(action: () -> Unit) {
        try {
            action()
        } catch (exception: Exception) {
            onFailure(exception)
            dispose()
        }
    }
}
