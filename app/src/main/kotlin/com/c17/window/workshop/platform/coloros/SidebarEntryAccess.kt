package com.c17.window.workshop.platform.coloros

import android.content.Context
import android.graphics.drawable.Drawable
import com.c17.window.workshop.config.PinnedTarget
import com.c17.window.workshop.config.PinnedTargetCodec
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Modifier

private const val SIDEBAR_VIEW_DATA_HANDLER_CLASS =
    "com.oplus.smartsidebar.panelview.edgepanel.data.viewdatahandlers.ViewDataHandlerImpl"

/**
 * 侧边栏目录与启动接口的版本适配。
 *
 * 17.9.x（及更早）使用具名 API；17.13.x 起宿主经 R8 重构：getter 被内联成字段、
 * 工具/快捷/应用目录改为静态代理数据源，启动时按类型分流：工具走宿主工具任务、
 * 快捷方式走宿主快捷方式任务、应用与分身走 `PageRoutUtils.f(EntryBean)`。
 * 两套实现只按类名（R8 保留类名）与成员签名探测，无需 DexKit，也不依赖 Android SDK 版本。
 */
internal interface SidebarEntryAccess {
    fun ready(): Boolean
    fun sidebarHidden(): Boolean
    fun isBean(bean: Any): Boolean
    fun entries(includeClones: Boolean): List<Any>
    fun target(bean: Any, ownerUserId: Int): PinnedTarget.Sidebar?
    fun title(bean: Any): String?
    fun packageName(bean: Any): String?
    fun activityName(bean: Any): String?
    fun cloneUserId(bean: Any): Int
    fun isCloned(bean: Any): Boolean
    fun iconRes(bean: Any): Int
    fun launch(bean: Any, kind: PinnedTarget.Kind): Boolean
    fun toolIconDrawable(context: Context, bean: Any): Drawable?
    fun shortcutIconBytes(alias: String): ByteArray?

    companion object {
        private const val HELPER_CLASS = "com.oplus.smartsidebar.panelview.edgepanel.data.entrybeans.EntryBeanHelper"
        private const val BEAN_CLASS = "com.oplus.smartsidebar.panelview.edgepanel.data.entrybeans.models.beans.EntryBean"
        private const val ROUTE_CLASS = "com.oplus.smartsidebar.panelview.edgepanel.utils.PageRoutUtils"
        private const val SHORTCUT_HELPER_CLASS = "com.oplus.smartsidebar.panelview.edgepanel.data.entrybeans.ShortcutEntryHelper"

        fun create(loader: ClassLoader): SidebarEntryAccess {
            var legacyFailure: Throwable? = null
            try {
                return LegacySidebarEntryAccess(loader)
            } catch (exception: ReflectiveOperationException) {
                legacyFailure = exception
            } catch (exception: RuntimeException) {
                legacyFailure = exception
            }
            try {
                return ModernSidebarEntryAccess(loader)
            } catch (exception: ReflectiveOperationException) {
                throw IllegalStateException("SIDEBAR_ENTRY_API_UNSUPPORTED", legacyFailure ?: exception)
            } catch (exception: RuntimeException) {
                throw IllegalStateException("SIDEBAR_ENTRY_API_UNSUPPORTED", legacyFailure ?: exception)
            }
        }

        /** 共用的条目身份判定：类型/分类/分身规则两代保持一致。 */
        fun targetOf(
            type: Int,
            category: Int,
            cloned: Boolean,
            entryUserId: Int,
            ownerUserId: Int,
            alias: String?,
        ): PinnedTarget.Sidebar? {
            if (alias.isNullOrEmpty()) return null
            val kind = SidebarEntryKind.fromNative(type, category, cloned, entryUserId, ownerUserId) ?: return null
            val result = PinnedTarget.Sidebar(kind, alias, ownerUserId)
            return result.takeIf { PinnedTargetCodec.decode(PinnedTargetCodec.encode(it)) == it }
        }

        /**
         * 状态对象的可读名称。
         * 17.13 的 PanelMainView.State 是 R8 去掉 enum 修饰后的普通类（字段名仍在），
         * 因此先按枚举处理，再按静态单例字段名反查。
         */
        fun stateName(state: Any?): String? {
            if (state == null) return null
            if (state is Enum<*>) return state.name
            val type = state.javaClass
            for (field in type.fields) {
                if (Modifier.isStatic(field.modifiers) && field.type == type && field.get(null) === state) {
                    return field.name
                }
            }
            return null
        }
    }
}

/** 17.9.x 及更早：具名 getter 与静态路由。 */
private class LegacySidebarEntryAccess(loader: ClassLoader) : SidebarEntryAccess {
    private val helperClass = loader.loadClass("com.oplus.smartsidebar.panelview.edgepanel.data.entrybeans.EntryBeanHelper")
    private val active = helperClass.getMethod("getActiveInstance")
    private val tools = helperClass.getMethod("getAllAppListForTool")
    private val apps = helperClass.getMethod("getShownShortcuts")
    private val shownApps = helperClass.getMethod("getShownApps")
    private val beanClass = loader.loadClass("com.oplus.smartsidebar.panelview.edgepanel.data.entrybeans.models.beans.EntryBean")
    private val type = beanClass.getMethod("getType")
    private val category = beanClass.getMethod("getCategory")
    private val alias = beanClass.getMethod("getAlias")
    private val label = beanClass.getMethod("getLabel")
    private val pkg = beanClass.getMethod("getPkg")
    private val activity = beanClass.getMethod("getActivity")
    private val cloned = beanClass.getMethod("isCloned")
    private val cloneUserId = beanClass.getMethod("getMutiUserId")
    private val hidden = beanClass.getMethod("isHidden")
    private val iconRes = beanClass.getMethod("getIconRes")
    private val routeClass = loader.loadClass("com.oplus.smartsidebar.panelview.edgepanel.utils.PageRoutUtils")
    private val launchTool = routeClass.getMethod("startSysTool", beanClass)
    private val launchShortcut = routeClass.getMethod("startShortcut", beanClass)
    private val launchApp = routeClass.getMethod("startNormalApp", beanClass)
    private val shortcutClass = loader.loadClass("com.oplus.smartsidebar.panelview.edgepanel.data.entrybeans.ShortcutEntryHelper")
    private val shortcuts = shortcutClass.getMethod("getActiveInstance")
    private val shortcut = shortcutClass.getMethod("getShortcut", String::class.java)
    private val shortcutIcon = shortcut.returnType.getMethod("getIcon")
    private val handlerClass = loader.loadClass(SIDEBAR_VIEW_DATA_HANDLER_CLASS)
    private val handler = handlerClass.getField("INSTANCE").get(null)
    private val getMain = handlerClass.getMethod("getMPanelMainView")
    private val getState = getMain.returnType.getMethod("getMState")

    override fun ready(): Boolean = active.call(null) != null && getMain.call(handler) != null

    override fun sidebarHidden(): Boolean =
        SidebarEntryAccess.stateName(getMain.call(handler)?.let { getState.call(it) }) == "FLOAT_BAR_SHOWING"

    override fun isBean(bean: Any): Boolean = beanClass.isInstance(bean)

    override fun entries(includeClones: Boolean): List<Any> {
        val owner = active.call(null) ?: throw IllegalStateException("SIDEBAR_ENTRIES_NOT_READY")
        val result = (tools.call(owner) as? List<*>).orEmpty() + (apps.call(owner) as? List<*>).orEmpty() +
            if (includeClones) (shownApps.call(owner) as? List<*>).orEmpty().filter { bean ->
                bean != null && beanClass.isInstance(bean) && cloned.call(bean) == true
            } else emptyList()
        return result.filterNotNull().filter(beanClass::isInstance)
    }

    override fun target(bean: Any, ownerUserId: Int): PinnedTarget.Sidebar? {
        if (hidden.call(bean) == true) return null
        return SidebarEntryAccess.targetOf(
            type = type.call(bean) as? Int ?: return null,
            category = category.call(bean) as? Int ?: return null,
            cloned = cloned.call(bean) == true,
            entryUserId = cloneUserId.call(bean) as? Int ?: return null,
            ownerUserId = ownerUserId,
            alias = alias.call(bean) as? String,
        )
    }

    override fun title(bean: Any): String? = label.call(bean) as? String

    override fun packageName(bean: Any): String? = pkg.call(bean) as? String

    override fun activityName(bean: Any): String? = activity.call(bean) as? String

    override fun cloneUserId(bean: Any): Int = cloneUserId.call(bean) as? Int ?: 0

    override fun isCloned(bean: Any): Boolean = cloned.call(bean) == true

    override fun iconRes(bean: Any): Int = iconRes.call(bean) as? Int ?: 0

    override fun launch(bean: Any, kind: PinnedTarget.Kind): Boolean {
        when (kind) {
            PinnedTarget.Kind.Tool -> launchTool
            PinnedTarget.Kind.Shortcut -> launchShortcut
            PinnedTarget.Kind.AppEntry, PinnedTarget.Kind.CloneApp -> launchApp
        }.call(null, bean)
        return true
    }

    override fun toolIconDrawable(context: Context, bean: Any): Drawable? {
        val id = iconRes.call(bean) as? Int ?: return null
        return if (id == 0) null else context.getDrawable(id)
    }

    override fun shortcutIconBytes(alias: String): ByteArray? {
        val owner = shortcuts.call(null) ?: return null
        val source = shortcut.call(owner, alias) ?: return null
        return shortcutIcon.call(source) as? ByteArray
    }
}

/**
 * 17.13.x：宿主重构后的混淆 API。
 *
 * - 目录：`EntryBeanHelper.c` 为单例；静态 `d()` 返回展示中的工具，静态 `e()` 返回用户固定条目；
 *   `LauncherAppProxy.e.f()` 返回全部应用条目（用于识别分身）。
 * - 字段：`EntryBean` / `ItemBean` 的公开字段保留（a=alias、b=label、c=iconRes、p=pkg、q=activity、
 *   m=type、t=category、A=多开用户、w=隐藏、r=分身标记）。
 * - 启动：工具、快捷方式、应用/分身按宿主点击分发路径分别处理。
 */
private class ModernSidebarEntryAccess(loader: ClassLoader) : SidebarEntryAccess {
    private val helperClass = loader.loadClass("com.oplus.smartsidebar.panelview.edgepanel.data.entrybeans.EntryBeanHelper")
    private val beanClass = loader.loadClass("com.oplus.smartsidebar.panelview.edgepanel.data.entrybeans.models.beans.EntryBean")
    private val shortcutClass = loader.loadClass("com.oplus.smartsidebar.panelview.edgepanel.data.entrybeans.models.shortcuts.Shortcut")
    private val shortcutHelperClass = loader.loadClass("com.oplus.smartsidebar.panelview.edgepanel.data.entrybeans.ShortcutEntryHelper")
    private val routeClass = loader.loadClass("com.oplus.smartsidebar.panelview.edgepanel.utils.PageRoutUtils")
    private val viewHandlerClass = loader.loadClass(SIDEBAR_VIEW_DATA_HANDLER_CLASS)
    private val platformUtilsClass = loader.loadClass("com.oplus.smartsidebar.utils.AppPlatformUtils")
    private val launcherProxyClass = loader.loadClass("com.oplus.smartsidebar.panelview.edgepanel.data.entrybeans.proxies.LauncherAppProxy")

    private val activeField = helperClass.getField("c")
    private val toolsMethod = helperClass.getMethod("d")
    private val launcherProxyField = launcherProxyClass.getField("e")
    private val proxyDataMethod = launcherProxyField.type.getMethod("f")
    private val shortcutProxyClass = loader.loadClass("com.oplus.smartsidebar.panelview.edgepanel.data.entrybeans.proxies.ShortcutProxy")
    private val shortcutProxyField = shortcutProxyClass.getField("e")
    private val shortcutProxyDataMethod = shortcutProxyField.type.getMethod("f")
    private val routeLaunch = routeClass.getMethod("f", beanClass)

    // 17.13 的点击分发（AllAppPanelView 侧）：type 2 走 PageRoutUtils.f，
    // type 1（快捷方式）与 type 0（系统工具）走 defpackage.j32 的 v21 任务。
    private val toolHelperClass = loader.loadClass("com.oplus.smartsidebar.panelview.edgepanel.data.entrybeans.ToolEntryHelper")
    private val toolHelperField = toolHelperClass.getField("b")
    private val toolLookup = toolHelperClass.getMethod("a", String::class.java)
    private val absToolClass = loader.loadClass("com.oplus.smartsidebar.panelview.edgepanel.data.entrybeans.models.tools.AbsTool")
    private val absToolPositionField = absToolClass.getField("g")
    private val absToolHandle = absToolClass.getMethod("k")
    private val itemBeanClickIndexField = beanClass.getField("o")
    private val shortcutDispatchClass = runCatching { loader.loadClass("defpackage.j32") }.getOrNull()
    private val shortcutDispatchCtor = shortcutDispatchClass?.let { runCatching { it.getDeclaredConstructor(Int::class.javaPrimitiveType) }.getOrNull() }
    private val shortcutDispatchBeanField = shortcutDispatchClass?.let { runCatching { it.getField("b") }.getOrNull() }
    private val shortcutDispatchInvoke = shortcutDispatchClass?.let { runCatching { it.getMethod("mo84invoke") }.getOrNull() }
    private val v21Class = runCatching { loader.loadClass("defpackage.v21") }.getOrNull()
    private val threadUtilPost = runCatching {
        val threadUtil = loader.loadClass("com.oplus.smartsidebar.utils.ThreadUtilKt")
        val v21 = loader.loadClass("defpackage.v21")
        threadUtil.getMethod("b", v21)
    }.getOrNull()

    private val shortcutHelperField = shortcutHelperClass.getField("h")
    private val shortcutLookup = shortcutHelperClass.getMethod("a", String::class.java)
    private val shortcutIconField = shortcutClass.getField("c")

    private val viewMainField = viewHandlerClass.getField("b")
    private val mainStateMethod = viewMainField.type.getMethod("getMState")
    private val cloneCheck = platformUtilsClass.getMethod("c", Int::class.javaPrimitiveType)

    private val aliasField = beanClass.getField("a")
    private val labelField = beanClass.getField("b")
    private val iconField = beanClass.getField("c")
    private val typeField = beanClass.getField("m")
    private val categoryField = beanClass.getField("t")
    private val pkgField = beanClass.getField("p")
    private val activityField = beanClass.getField("q")
    private val userIdField = beanClass.getField("A")
    private val hiddenField = beanClass.getField("w")
    private val clonedField = beanClass.getField("r")

    override fun ready(): Boolean = activeField.get(null) != null && viewMainField.get(null) != null

    override fun sidebarHidden(): Boolean {
        val main = viewMainField.get(null) ?: return false
        return SidebarEntryAccess.stateName(mainStateMethod.call(main)) == "FLOAT_BAR_SHOWING"
    }

    override fun isBean(bean: Any): Boolean = beanClass.isInstance(bean)

    override fun entries(includeClones: Boolean): List<Any> {
        if (activeField.get(null) == null) throw IllegalStateException("SIDEBAR_ENTRIES_NOT_READY")
        val result = mutableListOf<Any>()
        result.addAll((toolsMethod.call(null) as? List<*>).orEmpty().filterNotNull())
        shortcutProxyField.get(null)?.let { proxy ->
            result.addAll((shortcutProxyDataMethod.call(proxy) as? List<*>).orEmpty().filterNotNull())
        }
        if (includeClones) {
            val proxy = launcherProxyField.get(null)
            if (proxy != null) {
                val apps = (proxyDataMethod.call(proxy) as? List<*>).orEmpty()
                result.addAll(apps.filterNotNull().filter { bean -> beanClass.isInstance(bean) && isCloned(bean) })
            }
        }
        return result.filterNotNull().filter(beanClass::isInstance)
    }

    override fun target(bean: Any, ownerUserId: Int): PinnedTarget.Sidebar? {
        if (hiddenField.getBoolean(bean)) return null
        return SidebarEntryAccess.targetOf(
            type = typeField.getInt(bean),
            category = categoryField.getInt(bean),
            cloned = isCloned(bean),
            entryUserId = userIdField.getInt(bean),
            ownerUserId = ownerUserId,
            alias = aliasField.get(bean) as? String,
        )
    }

    override fun title(bean: Any): String? = labelField.get(bean) as? String

    override fun packageName(bean: Any): String? = pkgField.get(bean) as? String

    override fun activityName(bean: Any): String? = activityField.get(bean) as? String

    override fun cloneUserId(bean: Any): Int = userIdField.getInt(bean)

    override fun isCloned(bean: Any): Boolean {
        val userId = userIdField.getInt(bean)
        if (userId == 0) return false
        // 17.13 用 AppPlatformUtils.c(int) 判定多开用户；缺失时退回“非零即分身”的保守判断。
        return runCatching { cloneCheck.call(null, userId) as? Boolean }.getOrNull()
            ?: (clonedField.getBoolean(bean) || userId != 0)
    }

    override fun iconRes(bean: Any): Int = iconField.getInt(bean)

    override fun launch(bean: Any, kind: PinnedTarget.Kind): Boolean = when (kind) {
        PinnedTarget.Kind.Tool -> launchTool(bean)
        PinnedTarget.Kind.Shortcut -> launchShortcut(bean)
        PinnedTarget.Kind.AppEntry, PinnedTarget.Kind.CloneApp -> {
            routeLaunch.call(null, bean)
            true
        }
    }

    /** 系统工具：与宿主一致，取 ToolEntryHelper 中对应 AbsTool 并触发 handle()。 */
    private fun launchTool(bean: Any): Boolean {
        val helper = toolHelperField.get(null) ?: return false
        val alias = aliasField.get(bean) as? String ?: return false
        val tool = toolLookup.call(helper, alias) ?: return false
        absToolPositionField.setInt(tool, itemBeanClickIndexField.getInt(bean))
        // 宿主在后台任务中触发工具 handle()（截图/录屏等会先等界面退出），这里保持同样的调度。
        postSidebarTask { absToolHandle.call(tool) }
        return true
    }

    /** 快捷方式：与宿主一致，走 defpackage.j32 的 v21 任务；缺失时退回直接调用系统快捷方式接口。 */
    private fun launchShortcut(bean: Any): Boolean {
        val dispatcher = shortcutDispatchCtor?.newInstance(0)
        if (dispatcher != null && shortcutDispatchBeanField != null) {
            shortcutDispatchBeanField.set(dispatcher, bean)
            val invoke = shortcutDispatchInvoke
            if (invoke != null) {
                if (threadUtilPost != null) {
                    threadUtilPost.call(null, dispatcher)
                } else {
                    invoke.call(dispatcher)
                }
                return true
            }
        }
        return launchShortcutDirect(bean)
    }

    /** 通过宿主的 v21 接口投递到其后台调度线程；不可用时直接执行。 */
    private fun postSidebarTask(action: () -> Unit) {
        val post = threadUtilPost
        val v21 = v21Class
        if (post == null || v21 == null) {
            action()
            return
        }
        try {
            val proxy = java.lang.reflect.Proxy.newProxyInstance(v21.classLoader, arrayOf(v21)) { _, method, _ ->
                when (method.name) {
                    "mo84invoke" -> { action(); null }
                    "toString" -> "C17WorkshopSidebarTask"
                    "hashCode" -> System.identityHashCode(this)
                    "equals" -> false
                    else -> null
                }
            }
            post.call(null, proxy)
        } catch (_: RuntimeException) {
            action()
        }
    }

    private fun launchShortcutDirect(bean: Any): Boolean = runCatching {
        val pkg = pkgField.get(bean) as? String ?: return false
        val alias = aliasField.get(bean) as? String ?: return false
        val userId = userIdField.getInt(bean)
        var shortcutId = alias
        val prefix = pkg + "_"
        if (shortcutId.startsWith(prefix)) shortcutId = shortcutId.substring(prefix.length)
        shortcutId = shortcutId.substringBefore("#999")
        val bundle = android.app.ActivityOptions.makeBasic().setLaunchDisplayId(0).toBundle()
        bundle.putBoolean("android.pendingIntent.backgroundActivityAllowedByPermission", true)
        bundle.putInt("android.pendingIntent.backgroundActivityAllowed", 3)
        val userHandle = android.os.UserHandle::class.java
            .getConstructor(Int::class.javaPrimitiveType)
            .newInstance(userId)
        val managerClass = Class.forName("android.content.pm.OplusLauncherAppsManager")
        val manager = managerClass.getMethod("getInstance").invoke(null)
        managerClass.getMethod(
            "startShortcut",
            String::class.java,
            String::class.java,
            android.graphics.Rect::class.java,
            android.os.Bundle::class.java,
            android.os.UserHandle::class.java,
        ).invoke(manager, pkg, shortcutId, null, bundle, userHandle)
        true
    }.getOrDefault(false)

    override fun toolIconDrawable(context: Context, bean: Any): Drawable? {
        val id = iconField.getInt(bean)
        return if (id == 0) null else context.getDrawable(id)
    }

    override fun shortcutIconBytes(alias: String): ByteArray? {
        val helper = shortcutHelperField.get(null) ?: return null
        val shortcut = shortcutLookup.call(helper, alias) ?: return null
        return shortcutIconField.get(shortcut) as? ByteArray
    }
}

private fun Method.call(receiver: Any?, vararg args: Any?): Any? = try {
    invoke(receiver, *args)
} catch (exception: InvocationTargetException) {
    val cause = exception.cause
    if (cause is Error) throw cause
    throw exception
}
