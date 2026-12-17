package io.github.mangi.flyna.hook

import android.app.Service
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Handler
import android.os.Looper
import android.os.IBinder
import android.os.Process
import android.util.Log
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import io.github.mangi.flyna.platform.coloros.ColorOsAllAppsContent
import io.github.mangi.flyna.platform.coloros.ColorOsAllAppsEndpoint
import io.github.mangi.flyna.platform.coloros.ColorOsSidebarEntryEndpoint
import io.github.mangi.flyna.platform.coloros.ColorOsSidebarTarget
import io.github.mangi.flyna.platform.coloros.SidebarEntryAccess
import io.github.mangi.flyna.platform.coloros.SidebarEntryProtocol
import io.github.mangi.flyna.platform.coloros.ColorOsSidebarVisualTarget
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** 只注入侧边栏 UI 进程；服务方法照常执行一次，应用/工具的启动仍交给原厂路由。 */
internal class SidebarHookInstaller(private val module: XposedModule, private val configuration: ProcessConfiguration) {
    private var entryEndpoint: ColorOsSidebarEntryEndpoint? = null
    private var endpoint: ColorOsAllAppsEndpoint? = null

    private var visualTarget: ColorOsSidebarVisualTarget? = null
    @Volatile private var visualTargetPending = false
    private val resolutionStarted = AtomicBoolean(false)

    fun install(loader: ClassLoader, applicationInfo: ApplicationInfo) {
        val handles = mutableListOf<XposedInterface.HookHandle>()
        try {
            val serviceClass = loader.loadClass(ColorOsSidebarTarget.SERVICE_CLASS)
            require(Service::class.java.isAssignableFrom(serviceClass))
            val bind = serviceClass.getDeclaredMethod("onBind", Intent::class.java)
            val unbind = serviceClass.getDeclaredMethod("onUnbind", Intent::class.java)
            val destroy = serviceClass.getDeclaredMethod("onDestroy")
            require(bind.returnType == IBinder::class.java)
            val allClass = loader.loadClass(ColorOsAllAppsContent.ALL_CLASS)
            val adapter = allClass.getDeclaredMethod("getAllAppAdapter")
            require(adapter.returnType.name == ColorOsAllAppsContent.ADAPTER_CLASS)
            val mainClass = loader.loadClass(ColorOsAllAppsContent.MAIN_CLASS)
            // 17.13 起状态切换方法被 R8 改名（如 S(State)）；按参数类型探测，缺失时跳过该 hook 而不是整批回滚。
            val stateClass = loader.loadClass("${ColorOsAllAppsContent.MAIN_CLASS}\$State")
            val changeState = mainClass.declaredMethods.firstOrNull { method ->
                method.name == "changeState" && method.parameterCount == 1 && method.parameterTypes[0] == stateClass
            } ?: mainClass.declaredMethods.firstOrNull { method ->
                // 排除 setMState/setMLastState 等 setter，17.13 中真正的状态切换方法名为单字母（S）。
                method.parameterCount == 1 && method.parameterTypes[0] == stateClass &&
                    !java.lang.reflect.Modifier.isStatic(method.modifiers) &&
                    !method.name.startsWith("set") && !method.name.startsWith("get")
            }

            handles += module.hook(bind).setId("flyna.allapps.bind")
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).intercept { chain ->
                    val original = chain.proceed()
                    val service = chain.thisObject as? Service
                    val intent = chain.getArg(0) as? Intent
                    if (service != null && intent?.action == ColorOsSidebarTarget.BIND_ACTION) {
                        if (endpoint == null && ColorOsSidebarTarget.supportedUid(service) == Process.myUid()) {
                            endpoint = ColorOsAllAppsEndpoint(
                                service, loader, configuration, { visualTarget }, { visualTargetPending }, ::log,
                            )
                        }
                        endpoint?.takeIf { it.service === service }?.binder ?: original
                    } else if (service != null && intent?.action == SidebarEntryProtocol.BIND_ACTION) {
                        if (entryEndpoint == null && ColorOsSidebarTarget.supportedUid(service) == Process.myUid()) {
                            entryEndpoint = ColorOsSidebarEntryEndpoint(service, loader, configuration, ::log)
                        }
                        entryEndpoint?.takeIf { it.service === service }?.binder ?: original
                    } else original
                }
            handles += module.hook(unbind).setId("flyna.allapps.unbind")
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).intercept { chain ->
                    val original = chain.proceed()
                    val intent = chain.getArg(0) as? Intent
                    if (intent?.action == ColorOsSidebarTarget.BIND_ACTION) endpoint?.onUnbound(intent.identifier)
                    if (intent?.action == SidebarEntryProtocol.BIND_ACTION) entryEndpoint?.onUnbound(intent.identifier)
                    original
                }
            handles += module.hook(destroy).setId("flyna.allapps.destroy")
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).intercept { chain ->
                    if (entryEndpoint?.service === chain.thisObject) {
                        val previous = entryEndpoint
                        entryEndpoint = null
                        previous?.dispose()
                    }
                    if (endpoint?.service === chain.thisObject) {
                        val previous = endpoint
                        endpoint = null
                        previous?.dispose()
                    }
                    chain.proceed()
                }
            handles += module.hook(adapter).setId("flyna.allapps.adapter")
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).intercept { chain ->
                    val original = chain.proceed()
                    endpoint?.onAdapterCreated(chain.thisObject, original)
                    original
                }
            val onBindViewHolder = adapter.returnType.declaredMethods.firstOrNull { method ->
                method.name == "onBindViewHolder" && method.parameterCount == 2 &&
                    method.parameterTypes[1] == Int::class.javaPrimitiveType
            }
            if (onBindViewHolder != null) {
                handles += module.hook(onBindViewHolder).setId("flyna.allapps.bind_header")
                    .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).intercept { chain ->
                        val result = chain.proceed()
                        val currentAdapter = chain.thisObject
                        val holder = chain.getArg(0)
                        val position = chain.getArg(1) as? Int
                        if (currentAdapter != null && holder != null && position != null) {
                            endpoint?.onBindViewHolder(currentAdapter, holder, position)
                        }
                        result
                    }
            }
            if (changeState != null) {
                handles += module.hook(changeState).setId("flyna.allapps.native_state")
                    .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).intercept { chain ->
                        val original = chain.proceed()
                        SidebarEntryAccess.stateName(chain.getArg(0))?.let {
                            log(Log.INFO, "NATIVE_SIDEBAR_STATE_$it", null)
                            endpoint?.onNativeSidebarState(it)
                        }
                        original
                    }
            }
            log(Log.INFO, "ALL_APPS_BRIDGE_INSTALLED", null)
            // 17.13 起宿主重构了全部面板内部结构（DexKit 锚点与 SearchHelper 均失效），
            // 直接跳过旧版视觉目标解析，让“更多”按钮走内置面板，避免等待后无响应。
            if (hasLegacyEntryApi(loader)) {
                resolveVisualTarget(loader, applicationInfo)
            } else {
                log(Log.INFO, "ALL_APPS_BUILTIN_PANEL_FALLBACK", null)
            }
        } catch (exception: ReflectiveOperationException) {
            handles.forEach { it.unhook() }
            log(Log.WARN, "ALL_APPS_SIGNATURE_UNAVAILABLE", exception)
        } catch (exception: RuntimeException) {
            handles.forEach { it.unhook() }
            log(Log.WARN, "ALL_APPS_HOOK_INSTALL_FAILED", exception)
        } catch (error: LinkageError) {
            handles.forEach { it.unhook() }
            log(Log.WARN, "ALL_APPS_LINKAGE_FAILED", error)
        }
    }

    private fun hasLegacyEntryApi(loader: ClassLoader): Boolean = try {
        loader.loadClass("com.oplus.smartsidebar.panelview.edgepanel.data.entrybeans.EntryBeanHelper")
            .getDeclaredMethod("getActiveInstance")
        true
    } catch (_: ReflectiveOperationException) {
        false
    }

    private fun resolveVisualTarget(loader: ClassLoader, info: ApplicationInfo) {
        if (!resolutionStarted.compareAndSet(false, true)) return
        visualTargetPending = true
        val handler = Handler(Looper.getMainLooper())
        val finished = AtomicBoolean(false)
        val executor = Executors.newSingleThreadExecutor { task ->
            Thread(task, "Flyna-SidebarDex").apply { isDaemon = true }
        }
        val timeout = Runnable {
            if (finished.compareAndSet(false, true)) {
                visualTargetPending = false
                executor.shutdownNow()
                log(Log.WARN, "SIDEBAR_DEX_RESOLUTION_TIMEOUT", null)
            }
        }
        handler.postDelayed(timeout, 10_000L)
        executor.execute {
            try {
                val target = ColorOsSidebarVisualTarget.resolve(
                    loader, File(info.sourceDir), File(info.dataDir, "code_cache/flyna/sidebar-symbols"),
                ) { code, exception -> log(if (exception == null) Log.INFO else Log.WARN, code, exception) }
                handler.post {
                    if (finished.compareAndSet(false, true)) {
                        handler.removeCallbacks(timeout)
                        visualTarget = target
                        visualTargetPending = false
                    }
                }
            } catch (exception: ReflectiveOperationException) {
                log(Log.WARN, "SIDEBAR_DEX_TARGET_UNAVAILABLE", exception)
            } catch (exception: IOException) {
                log(Log.WARN, "SIDEBAR_DEX_IO_FAILED", exception)
            } catch (exception: RuntimeException) {
                log(Log.WARN, "SIDEBAR_DEX_RESOLUTION_FAILED", exception)
            } catch (error: LinkageError) {
                log(Log.WARN, "SIDEBAR_DEX_LINKAGE_FAILED", error)
            } finally {
                handler.post {
                    if (finished.compareAndSet(false, true)) handler.removeCallbacks(timeout)
                    visualTargetPending = false
                }
            }
        }
        executor.shutdown()
    }

    private fun log(priority: Int, code: String, throwable: Throwable?) = module.log(priority, "Flyna", code, throwable)
}
