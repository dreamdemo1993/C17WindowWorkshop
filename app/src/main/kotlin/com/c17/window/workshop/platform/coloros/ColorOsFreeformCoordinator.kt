package com.c17.window.workshop.platform.coloros

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import com.c17.window.workshop.config.ModulePreferences
import com.c17.window.workshop.config.ModuleSettingsSnapshot
import com.c17.window.workshop.config.PinnedTarget
import com.c17.window.workshop.config.PinnedTargetCodec
import com.c17.window.workshop.gesture.CornerSide
import com.c17.window.workshop.platform.DisplayCornerGeometry
import com.c17.window.workshop.hook.ModuleEnvironmentState
import com.c17.window.workshop.hook.ProcessConfiguration
import com.c17.window.workshop.hook.SettingsPush
import com.c17.window.workshop.window.CornerRadialOverlayView
import java.lang.reflect.Proxy
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** system_server 负责菜单、目录与启动；输入识别和抢占由 SystemUI 单独持有。 */
internal class ColorOsFreeformCoordinator(
    private val controller: Any,
    private val classLoader: ClassLoader,
    private val configuration: ProcessConfiguration,
    private val environmentState: ModuleEnvironmentState,
    private val logger: (priority: Int, code: String, throwable: Throwable?) -> Unit,
) : CornerRadialOverlayView.Listener {
    private val context = readField(controller, "mContext") as Context
    private val handler = Handler(Looper.getMainLooper())
    private val catalogExecutor =
        ThreadPoolExecutor(
            1,
            1,
            0L,
            TimeUnit.MILLISECONDS,
            ArrayBlockingQueue<Runnable>(1),
            { task -> Thread(task, CATALOG_THREAD_NAME) },
            ThreadPoolExecutor.DiscardOldestPolicy(),
        )
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val launcher = ColorOsFreeformLauncher(context)
    private val appCatalog =
        ColorOsAppCatalog(context, catalogExecutor) { snapshot ->
            handler.post {
                // 后台任务完成时配置可能已再次变化，旧结果不得覆盖新外观。
                if (snapshot.matches(lastSettings)) {
                    catalogSnapshot = snapshot
                    overlay?.updateRadialAppearance(snapshot)
                    syncInputReadiness()
                }
            }
        }
    private val entryCatalog = ColorOsEntryCatalogBroker(context, handler, logger) { entries ->
        appCatalog.updateSidebarEntries(entries, lastSettings)
    }
    private var entryLaunchGeneration = 0L
    private val packageReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (!lastSettings.enabled) return
                entryCatalog.invalidate()
                catalogSnapshot = catalogSnapshot.copy(radialApps = emptyList())
                syncInputReadiness()
                if (lastSettings.pinnedTargets.any { it is PinnedTarget.Sidebar }) entryCatalog.refresh()
            }
        }
    private val pinnedTargetsReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != ModulePreferences.ACTION_PINNED_TARGETS_CHANGED ||
                    sentFromUid != moduleUid()
                ) return
                val encoded = intent.getStringExtra(ModulePreferences.EXTRA_PINNED_TARGETS) ?: return
                val targets = PinnedTargetCodec.decodeList(encoded)
                configuration.override(
                    configuration.snapshot.copy(
                        enabled = intent.getBooleanExtra(
                            ModulePreferences.EXTRA_MODULE_ENABLED,
                            configuration.snapshot.enabled,
                        ),
                        pinsSaved = intent.getBooleanExtra(
                            ModulePreferences.EXTRA_PINS_SAVED,
                            configuration.snapshot.pinsSaved,
                        ),
                        pinnedTargets = targets,
                    ),
                    intent.getLongExtra(ModulePreferences.EXTRA_SETTINGS_REVISION, 0L),
                )
            }
        }

    @Volatile
    private var catalogSnapshot = AppCatalogSnapshot()
    private var pointerListener: Any? = null
    @Volatile
    private var pointerRegistered = false
    @Volatile
    private var pointerGeneration = 0L
    private var overlay: CornerRadialOverlayView? = null
    private var lastSettings = ModuleSettingsSnapshot(enabled = false)
    private var inputEnabled = false
    private val inputEndpoint = ColorOsCornerInputEndpoint(
        context, handler, ::prepareCornerInput, ::handleCornerInput,
        cancel = { overlay?.cancelGesture() }, log = logger,
    )
    private var lastOverlayFailureLogAt = -OVERLAY_FAILURE_LOG_INTERVAL_MS

    fun start() {
        handler.post {
            entryCatalog.start()
            inputEndpoint.start()
            environmentState.start(context)
            SettingsPush.register(context, configuration, logger)
            environmentState.observe { applySettings(configuration.snapshot) }
            registerPackageObserver()
            registerPinnedTargetsObserver()
            configuration.observe {
                handler.post { applySettings(configuration.snapshot) }
            }
        }
        logger(Log.INFO, "SYSTEM_GESTURE_COORDINATOR_READY", null)
    }

    private fun registerPackageObserver() {
        try {
            val filter =
                IntentFilter().apply {
                    addAction(Intent.ACTION_PACKAGE_ADDED)
                    addAction(Intent.ACTION_PACKAGE_CHANGED)
                    addAction(Intent.ACTION_PACKAGE_REMOVED)
                    addAction(Intent.ACTION_PACKAGE_REPLACED)
                    addDataScheme("package")
                }
            // Coordinator 与 system_server 同生命周期；热重载被拒绝，因此只注册一次。
            context.registerReceiver(packageReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } catch (exception: RuntimeException) {
            logger(Log.WARN, "PACKAGE_OBSERVER_UNAVAILABLE", exception)
        }
    }

    private fun registerPinnedTargetsObserver() {
        try {
            context.registerReceiver(
                pinnedTargetsReceiver,
                IntentFilter(ModulePreferences.ACTION_PINNED_TARGETS_CHANGED),
                Context.RECEIVER_EXPORTED,
            )
        } catch (exception: RuntimeException) {
            logger(Log.WARN, "PINNED_TARGETS_OBSERVER_UNAVAILABLE", exception)
        }
    }

    private fun moduleUid(): Int = try {
        context.packageManager.getApplicationInfo(
            SidebarEntryProtocol.MODULE_PACKAGE,
            android.content.pm.PackageManager.ApplicationInfoFlags.of(0),
        ).uid
    } catch (_: RuntimeException) {
        -1
    }

    private fun applySettings(settings: ModuleSettingsSnapshot) {
        val selectionChanged =
            settings.pinsSaved != lastSettings.pinsSaved ||
                settings.pinnedTargets != lastSettings.pinnedTargets
        if (settings != lastSettings) {
            inputEndpoint.invalidate()
            logger(Log.INFO, "COORDINATOR_SETTINGS_RADIUS${settings.radialRadiusPercent}", null)
        }
        lastSettings = settings
        if (environmentState.isGestureAllowed(refreshKeyguard = true) && (settings.leftCornerEnabled || settings.rightCornerEnabled)) {
            val resuming = !inputEnabled
            inputEnabled = true
            if (settings.pinnedTargets.isNotEmpty()) {
                if ((resuming || selectionChanged) && settings.pinnedTargets.any { it is PinnedTarget.Sidebar }) entryCatalog.refresh()
                registerPointerListener()
                if (resuming || selectionChanged || !catalogSnapshot.matches(settings) || catalogSnapshot.radialApps.isEmpty()) {
                    appCatalog.refresh(settings, reloadApps = resuming || selectionChanged || catalogSnapshot.radialApps.isEmpty())
                }
            } else {
                entryCatalog.cancelLaunch()
                unregisterPointerListener()
            }
        } else {
            entryLaunchGeneration++
            entryCatalog.cancel()
            unregisterPointerListener()
            inputEnabled = false
            inputEndpoint.invalidate()
            removeOverlay()
        }
        syncInputReadiness()
    }

    private fun hasUsableEntries(): Boolean =
        CornerInputReadiness.hasUsableEntries(
            inputEnabled = inputEnabled,
            radialEntryCount = catalogSnapshot.radialApps.size,
            snapshotPinsSaved = catalogSnapshot.settings.pinsSaved,
            snapshotPins = catalogSnapshot.settings.pinnedTargets,
            currentPinsSaved = lastSettings.pinsSaved,
            currentPins = lastSettings.pinnedTargets,
        )

    private fun syncInputReadiness() {
        val ready = hasUsableEntries()
        inputEndpoint.updateEntryAvailability(ready)
        if (!ready) {
            inputEndpoint.invalidate()
            removeOverlay()
        }
    }

    // 只取消等待中的启动动作，不在 WMS 的副本输入流上再次识别角落手势。
    @SuppressLint("PrivateApi")
    private fun registerPointerListener() {
        if (pointerRegistered) return
        try {
            val type = Class.forName("android.view.WindowManagerPolicyConstants\$PointerEventListener", false, classLoader)
            val listener = Proxy.newProxyInstance(classLoader, arrayOf(type)) { proxy, method, args ->
                when (method.name) {
                    "onPointerEvent" -> {
                        val event = args?.firstOrNull() as? MotionEvent
                        if (event?.actionMasked == MotionEvent.ACTION_DOWN) handler.post {
                            entryLaunchGeneration++
                            entryCatalog.cancelLaunch()
                        }
                        null
                    }
                    "hashCode" -> System.identityHashCode(proxy)
                    "equals" -> proxy === args?.firstOrNull()
                    "toString" -> "C17WorkshopLaunchCancellationListener"
                    else -> null
                }
            }
            val service = readWindowManagerService()
            findMethod(service.javaClass, "registerPointerEventListener", 2).invoke(service, listener, Display.DEFAULT_DISPLAY)
            pointerListener = listener
            pointerRegistered = true
        } catch (exception: ReflectiveOperationException) {
            logger(Log.WARN, "SYSTEM_POINTER_LISTENER_UNAVAILABLE", exception)
        } catch (exception: RuntimeException) {
            logger(Log.WARN, "SYSTEM_POINTER_LISTENER_FAILED", exception)
        }
    }

    private fun unregisterPointerListener() {
        pointerGeneration++
        val listener = pointerListener ?: return
        pointerListener = null
        pointerRegistered = false
        try {
            val service = readWindowManagerService()
            findMethod(service.javaClass, "unregisterPointerEventListener", 2).invoke(service, listener, Display.DEFAULT_DISPLAY)
        } catch (exception: ReflectiveOperationException) {
            logger(Log.WARN, "SYSTEM_POINTER_LISTENER_REMOVE_FAILED", exception)
        } catch (exception: RuntimeException) {
            logger(Log.WARN, "SYSTEM_POINTER_LISTENER_REMOVE_FAILED", exception)
        }
    }

    private fun prepareCornerInput(x: Float, y: Float): CornerSide? {
        if (!hasUsableEntries() || !isGestureEnvironmentAllowed()) return null
        val geometry = DisplayCornerGeometry.read(context, lastSettings) ?: return null
        val side = geometry.detectSide(x, y, lastSettings.leftCornerEnabled, lastSettings.rightCornerEnabled) ?: return null
        pointerGeneration++
        entryLaunchGeneration++
        entryCatalog.cancelLaunch()
        removeOverlay()
        return side
    }

    private fun handleCornerInput(what: Int, side: CornerSide, x: Float, y: Float) {
        if (!hasUsableEntries() || !isGestureEnvironmentAllowed()) {
            inputEndpoint.invalidate()
            removeOverlay()
            return
        }
        when (what) {
            CornerInputProtocol.ACTIVATE -> {
                showOverlay(side, x, y)
                if (overlay == null) inputEndpoint.invalidate()
            }
            CornerInputProtocol.MOVE -> overlay?.updateGesture(x, y)
            CornerInputProtocol.UP -> {
                overlay?.updateGesture(x, y)
                overlay?.finishGesture()
            }
        }
    }

    private fun showOverlay(
        side: com.c17.window.workshop.gesture.CornerSide,
        x: Float,
        y: Float,
    ) {
        entryLaunchGeneration++
        entryCatalog.cancelLaunch()
        removeOverlay()
        if (!hasUsableEntries()) {
            inputEndpoint.invalidate()
            return
        }
        val params = createOverlayParams()
        var view: CornerRadialOverlayView? = null
        try {
            view = CornerRadialOverlayView(context, this)
            view.radialRadiusPercent = lastSettings.radialRadiusPercent
            logger(
                Log.INFO,
                "OVERLAY_OPEN_RADIUS${lastSettings.radialRadiusPercent}",
                null,
            )
            view.begin(
                side = side,
                catalog = catalogSnapshot,
                x = x,
                y = y,
            )
            overlay = view
            windowManager.addView(view, params)
        } catch (exception: RuntimeException) {
            handleOverlayFailure(view, "SYSTEM_OVERLAY_ADD_FAILED", exception)
        } catch (error: LinkageError) {
            handleOverlayFailure(view, "SYSTEM_OVERLAY_ADD_FAILED", error)
        }
    }

    private fun handleOverlayFailure(
        view: CornerRadialOverlayView?,
        diagnosticCode: String,
        throwable: Throwable,
    ) {
        if (view != null) {
            overlay = view
            removeOverlay()
        } else {
            overlay = null
        }
        logOverlayFailure(diagnosticCode, throwable)
    }

    private fun logOverlayFailure(
        diagnosticCode: String,
        throwable: Throwable,
    ) {
        val now = SystemClock.uptimeMillis()
        if (now - lastOverlayFailureLogAt >= OVERLAY_FAILURE_LOG_INTERVAL_MS) {
            lastOverlayFailureLogAt = now
            logger(Log.WARN, diagnosticCode, throwable)
        }
    }

    override fun onEntryCommitted(entry: RadialEntry, side: CornerSide) {
        entryLaunchGeneration++
        entryCatalog.cancelLaunch()
        if (entry.target is PinnedTarget.App) {
            inputEndpoint.release()
            launchCommittedEntry(entry, side)
            return
        }
        val generation = pointerGeneration
        removeOverlay()
        handler.post {
            if (generation == pointerGeneration) launchCommittedEntry(entry, side)
        }
    }

    private fun launchCommittedEntry(entry: RadialEntry, side: CornerSide) {
        if (!isGestureEnvironmentAllowed()) return
        val target = entry.target
        if (target is PinnedTarget.Sidebar) {
            val focus = focusedWindow() ?: return
            val rotation = context.getSystemService(android.hardware.display.DisplayManager::class.java)
                .getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: return
            val generation = ++entryLaunchGeneration
            // removeViewImmediate 后等待两次合成帧，再把执行权交给取屏类工具。
            android.view.Choreographer.getInstance().postFrameCallback {
                android.view.Choreographer.getInstance().postFrameCallback {
                    if (generation == entryLaunchGeneration && overlay == null && isGestureEnvironmentAllowed()) {
                        entryCatalog.launch(target) {
                            generation == entryLaunchGeneration && overlay == null && isGestureEnvironmentAllowed() &&
                                focusedWindow() === focus &&
                                context.getSystemService(android.hardware.display.DisplayManager::class.java)
                                    .getDisplay(Display.DEFAULT_DISPLAY)?.rotation == rotation
                        }
                    }
                }
            }
            return
        }
        target as PinnedTarget.App
        when (val result = launcher.launch(android.content.ComponentName(target.packageName, target.className), side)) {
            FreeformLaunchResult.Started -> Unit
            FreeformLaunchResult.TargetUnavailable ->
                logger(Log.WARN, "FREEFORM_LAUNCH_TARGET_UNAVAILABLE", null)
            is FreeformLaunchResult.Failed ->
                logger(Log.WARN, result.diagnosticCode, result.cause)
        }
    }

    override fun onDismissRequested() {
        inputEndpoint.release()
        removeOverlay()
    }

    override fun onCleanupFailed(throwable: Throwable) {
        logOverlayFailure("SYSTEM_OVERLAY_DISPOSE_FAILED", throwable)
    }

    private fun createOverlayParams(): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.FILL
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            setFitInsetsTypes(0)
            title = "C17WorkshopCornerOverlay"
        }
    }

    private fun removeOverlay() {
        val view = overlay ?: return
        overlay = null
        val cleanupFailure = view.disposeOverlay()
        try {
            windowManager.removeViewImmediate(view)
        } catch (_: IllegalArgumentException) {
            // 已被系统移除；本地所有权仍需清空。
        } catch (exception: RuntimeException) {
            logger(Log.WARN, "SYSTEM_OVERLAY_REMOVE_FAILED", exception)
        }
        cleanupFailure?.let { throwable ->
            logOverlayFailure("SYSTEM_OVERLAY_DISPOSE_FAILED", throwable)
        }
    }

    private fun isGestureEnvironmentAllowed(): Boolean {
        if (!environmentState.isGestureAllowed(refreshKeyguard = true)) return false
        return !isCriticalSystemUiForeground()
    }

    private fun isCriticalSystemUiForeground(): Boolean {
        focusedWindowPackage()?.let { packageName ->
            if (packageName in CRITICAL_PACKAGES) return true
        }
        return try {
            val atms = readField(controller, "mAtms") ?: return false
            val root = readField(atms, "mRootWindowContainer") ?: return false
            val task = findMethod(root.javaClass, "getTopDisplayFocusedRootTask", 0).invoke(root) ?: return false
            val activity =
                findMethod(task.javaClass, "topRunningActivity", 0).invoke(task) ?: return false
            val packageName = readField(activity, "packageName") as? String ?: return false
            packageName in CRITICAL_PACKAGES
        } catch (_: ReflectiveOperationException) {
            false
        } catch (_: RuntimeException) {
            false
        }
    }

    private fun focusedWindowPackage(): String? = try {
        focusedWindow()?.let { findMethod(it.javaClass, "getOwningPackage", 0).invoke(it) as? String }
    } catch (_: ReflectiveOperationException) { null }
      catch (_: RuntimeException) { null }

    private fun focusedWindow(): Any? = try {
        val root = readField(readWindowManagerService(), "mRoot") ?: return null
        val display = findMethod(root.javaClass, "getTopFocusedDisplayContent", 0).invoke(root) ?: return null
        readField(display, "mCurrentFocus")
    } catch (_: ReflectiveOperationException) { null }
      catch (_: RuntimeException) { null }

    private fun readWindowManagerService(): Any {
        val atms = readField(controller, "mAtms") ?: throw NoSuchFieldException("mAtms")
        return readField(atms, "mWindowManager") ?: throw NoSuchFieldException("mWindowManager")
    }

    private fun readField(instance: Any, name: String): Any? {
        var current: Class<*>? = instance.javaClass
        while (current != null) {
            try {
                return current.getDeclaredField(name).also { it.isAccessible = true }.get(instance)
            } catch (_: NoSuchFieldException) {
                current = current.superclass
            }
        }
        return null
    }

    private fun findMethod(type: Class<*>, name: String, parameterCount: Int): java.lang.reflect.Method {
        var current: Class<*>? = type
        while (current != null) {
            current.declaredMethods.firstOrNull { method ->
                method.name == name && method.parameterCount == parameterCount
            }?.let { method ->
                method.isAccessible = true
                return method
            }
            current = current.superclass
        }
        throw NoSuchMethodException(name)
    }


    private companion object {
        const val CATALOG_THREAD_NAME = "C17Workshop-Catalog"
        const val OVERLAY_FAILURE_LOG_INTERVAL_MS = 10_000L
        val CRITICAL_PACKAGES =
            setOf(
                "com.android.systemui",
                "com.android.permissioncontroller",
                "com.google.android.permissioncontroller",
                "com.android.packageinstaller",
            )
    }
}
