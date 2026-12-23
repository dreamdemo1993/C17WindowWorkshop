package com.c17.window.workshop.framework

import android.annotation.SuppressLint
import android.app.BroadcastOptions
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.SystemClock
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import com.c17.window.workshop.config.ModulePreferences
import com.c17.window.workshop.config.ModuleSettingsSnapshot
import com.c17.window.workshop.config.SettingsPushCodec
import com.c17.window.workshop.config.OutsideTapCloseMode
import com.c17.window.workshop.config.PinnedTarget
import com.c17.window.workshop.config.PinnedTargetCodec
import com.c17.window.workshop.config.TriggerShape
import com.c17.window.workshop.config.ToolIconOverrideCodec
import java.util.IdentityHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Service 102 的进程级所有者；所有同步 Binder 调用都串行限制在单一后台线程。 */
internal class FrameworkConnectionRepository(private val context: Context) {
    private val started = AtomicBoolean(false)
    private val worker = Executors.newSingleThreadExecutor { task -> Thread(task, WORKER_THREAD_NAME) }
    private val liveServices = IdentityHashMap<XposedService, Unit>()
    private val diedBeforeBind = IdentityHashMap<XposedService, Unit>()
    private val pendingServices = IdentityHashMap<XposedService, Unit>()
    private val unavailableServices = IdentityHashMap<XposedService, FrameworkConnectionState>()
    private var activeConnection: ActiveConnection? = null
    private val settingsRevision = AtomicLong(0L)

    private val mutableState = MutableStateFlow(FrameworkConnectionState())
    val state: StateFlow<FrameworkConnectionState> = mutableState.asStateFlow()

    private val serviceListener =
        object : XposedServiceHelper.OnServiceListener {
            override fun onServiceBind(service: XposedService) {
                worker.execute { handleServiceBind(service) }
            }

            override fun onServiceDied(service: XposedService) {
                worker.execute { handleServiceDied(service) }
            }
        }

    fun start() {
        check(started.compareAndSet(false, true)) { "Xposed Service listener is already registered" }
        XposedServiceHelper.registerListener(serviceListener)
    }

    fun setModuleEnabled(enabled: Boolean) =
        updateSettings { it.copy(enabled = enabled) }

    fun setCornerSides(leftEnabled: Boolean, rightEnabled: Boolean) =
        updateSettings {
            val bothDisabled = !leftEnabled && !rightEnabled
            it.copy(
                leftCornerEnabled = if (bothDisabled) true else leftEnabled,
                rightCornerEnabled = if (bothDisabled) true else rightEnabled,
            )
        }

    fun setCornerTriggerRangeDp(rangeDp: Int) =
        updateSettings {
            it.copy(
                cornerTriggerRangeDp =
                    ModulePreferences.coerceCornerTriggerRangeDp(rangeDp),
            )
        }

    fun setTriggerShape(shape: TriggerShape) =
        updateSettings { it.copy(triggerShape = shape) }

    fun setTriggerHorizontalDp(horizontalDp: Int) =
        updateSettings {
            it.copy(triggerHorizontalDp = ModulePreferences.coerceTriggerExtentDp(horizontalDp))
        }

    fun setTriggerVerticalDp(verticalDp: Int) =
        updateSettings {
            it.copy(triggerVerticalDp = ModulePreferences.coerceTriggerExtentDp(verticalDp))
        }

    fun setRadialRadiusPercent(percent: Int) =
        updateSettings {
            it.copy(radialRadiusPercent = ModulePreferences.coerceRadialRadiusPercent(percent))
        }

    fun setOutsideTapCloseMode(mode: OutsideTapCloseMode) =
        updateSettings { it.copy(outsideTapCloseMode = mode) }

    fun setHandleSwipeUpToMiniEnabled(enabled: Boolean) =
        updateSettings { it.copy(handleSwipeUpToMiniEnabled = enabled) }

    fun setPauseInLandscape(enabled: Boolean) =
        updateSettings { it.copy(pauseInLandscape = enabled) }

    fun setPauseInGameMode(enabled: Boolean) =
        updateSettings { it.copy(pauseInGameMode = enabled) }

    /** 设置或清除某个侧边栏工具的自定义图标；encoded 为 null 时清除覆盖。 */
    fun setToolIconOverride(alias: String, encoded: String?) =
        updateSettings { settings ->
            val next = settings.toolIconOverrides.toMutableMap()
            if (encoded == null) next.remove(alias) else next[alias] = encoded
            settings.copy(toolIconOverrides = next.toMap())
        }

    fun setPinnedTargets(components: List<PinnedTarget>) =
        updateSettings {
            it.copy(
                pinsSaved = true,
                pinnedTargets =
                    com.c17.window.workshop.config.PinnedTargetCodec.normalize(components),
            )
        }

    fun requestMissingScopes() {
        worker.execute {
            val connection = activeConnection ?: return@execute
            val current = mutableState.value
            if (!current.canRequestScope) return@execute
            val requested = current.missingScopes.toList()
            val requesting = current.copy(isRequestingScope = true, issue = null)
            activeConnection = connection.copy(confirmedState = requesting)
            mutableState.value = requesting
            try {
                connection.service.requestScope(
                    requested,
                    object : XposedService.OnScopeEventListener {
                        override fun onScopeRequestApproved(approved: List<String>) {
                            worker.execute { refreshAfterScopeRequest(connection) }
                        }

                        override fun onScopeRequestFailed(message: String) {
                            worker.execute { finishScopeRequestWithError(connection) }
                        }
                    },
                )
            } catch (exception: XposedService.ServiceException) {
                finishScopeRequestWithError(connection)
            } catch (exception: UnsupportedOperationException) {
                finishScopeRequestWithError(connection)
            } catch (exception: SecurityException) {
                finishScopeRequestWithError(connection)
            } catch (exception: RuntimeException) {
                finishScopeRequestWithError(connection)
            }
        }
    }

    private fun updateSettings(transform: (ModuleSettingsSnapshot) -> ModuleSettingsSnapshot) {
        worker.execute {
            val connection = activeConnection ?: return@execute
            val previous = mutableState.value
            if (!previous.canChangeSettings) return@execute
            val next = transform(previous.settings)
            if (next == previous.settings) return@execute
            mutableState.value = previous.copy(isUpdating = true, issue = null)
            val committed = commitSettings(connection.preferences, next)
            if (activeConnection?.service !== connection.service) return@execute
            if (committed) {
                val confirmed = previous.copy(settings = next, isUpdating = false, issue = null)
                activeConnection = connection.copy(confirmedState = confirmed)
                mutableState.value = confirmed
                // Hook 进程读取的 RemotePreferences 是进程内缓存且不跨进程回调，
                // 落盘后立刻把完整快照推过去，设置改动（如图标距离）才能即时生效。
                val revision = settingsRevision.updateAndGet { last ->
                    maxOf(last + 1, SystemClock.elapsedRealtime())
                }
                pushSettingsToHooks(next, previous.settings, revision)
                if (next.pinsSaved != previous.settings.pinsSaved ||
                    next.pinnedTargets != previous.settings.pinnedTargets
                ) {
                    notifyPinnedTargetsChanged(next, revision)
                }
            } else {
                isolateFailedConnection(connection, previous)
            }
        }
    }

    private val SETTINGS_PUSH_TARGETS = arrayOf(
        "android",
        "com.android.systemui",
        "com.android.launcher",
        "com.coloros.smartsidebar",
    )

    private fun pushSettingsToHooks(
        settings: ModuleSettingsSnapshot,
        previous: ModuleSettingsSnapshot,
        revision: Long,
    ) {
        try {
            var payload = SettingsPushCodec.encode(settings, revision = revision)
            if (payload.length > SettingsPushCodec.MAX_PUSH_CHARS) {
                // 大图标不进入完整快照：常规设置保留现有图标，图标本身走增量广播。
                payload =
                    SettingsPushCodec.encode(
                        settings,
                        includeToolIconOverrides = false,
                        preserveToolIconOverrides = true,
                        revision = revision,
                    )
                if (payload.length > SettingsPushCodec.MAX_PUSH_CHARS) return
                sendSettingsBroadcast(payload)
                pushToolIconChanges(previous, settings, revision)
                return
            }
            sendSettingsBroadcast(payload)
        } catch (_: RuntimeException) {
            // 广播只是加速生效；远端偏好落盘仍是权威数据，失败不影响持久化。
        }
    }

    private fun sendSettingsBroadcast(payload: String) {
        val intent =
            Intent(ModulePreferences.ACTION_SETTINGS_CHANGED)
                .putExtra(ModulePreferences.EXTRA_SETTINGS_SNAPSHOT, payload)
        // 显式指定各 Hook 进程所在包名，避免隐式广播被厂商策略拦截；接收端按值去重。
        for (target in SETTINGS_PUSH_TARGETS) {
            broadcastWithIdentity(Intent(intent).setPackage(target))
        }
        broadcastWithIdentity(Intent(intent))
    }

    private fun pushToolIconChanges(
        previous: ModuleSettingsSnapshot,
        next: ModuleSettingsSnapshot,
        revision: Long,
    ) {
        val aliases =
            (previous.toolIconOverrides.keys + next.toolIconOverrides.keys)
                .filter { alias -> previous.toolIconOverrides[alias] != next.toolIconOverrides[alias] }
                .distinct()
        for (alias in aliases) {
            val encoded = next.toolIconOverrides[alias]
            if (encoded != null && encoded.length > ToolIconOverrideCodec.MAX_ENCODED_LENGTH) continue
            val intent =
                Intent(ModulePreferences.ACTION_TOOL_ICON_CHANGED)
                    .putExtra(ModulePreferences.EXTRA_TOOL_ICON_ALIAS, alias)
                    .putExtra(ModulePreferences.EXTRA_SETTINGS_REVISION, revision)
            if (encoded == null) {
                intent.putExtra(ModulePreferences.EXTRA_TOOL_ICON_CLEARED, true)
            } else {
                intent.putExtra(ModulePreferences.EXTRA_TOOL_ICON_ENCODED, encoded)
            }
            for (target in SETTINGS_PUSH_TARGETS) {
                broadcastWithIdentity(Intent(intent).setPackage(target))
            }
            broadcastWithIdentity(Intent(intent))
        }
    }

    private fun broadcastWithIdentity(intent: Intent) {
        val options =
            BroadcastOptions.makeBasic()
                .setShareIdentityEnabled(true)
                .toBundle()
        context.sendBroadcast(intent, null, options)
    }

    private fun notifyPinnedTargetsChanged(settings: ModuleSettingsSnapshot, revision: Long) {
        val intent = Intent(ModulePreferences.ACTION_PINNED_TARGETS_CHANGED).apply {
            putExtra(
                ModulePreferences.EXTRA_PINNED_TARGETS,
                PinnedTargetCodec.encodeList(settings.pinnedTargets),
            )
            putExtra(ModulePreferences.EXTRA_PINS_SAVED, settings.pinsSaved)
            putExtra(ModulePreferences.EXTRA_MODULE_ENABLED, settings.enabled)
            putExtra(ModulePreferences.EXTRA_SETTINGS_REVISION, revision)
        }
        try {
            broadcastWithIdentity(Intent(intent).setPackage("android"))
            broadcastWithIdentity(Intent(intent).setPackage("com.coloros.smartsidebar"))
        } catch (_: RuntimeException) {
            // Remote preference commit remains authoritative if a target process is unavailable.
        }
    }

    private fun handleServiceBind(service: XposedService) {
        if (diedBeforeBind.remove(service) != null) return
        if (liveServices.put(service, Unit) != null) return
        pendingServices[service] = Unit
        reconcileServices()
    }

    private fun handleServiceDied(service: XposedService) {
        if (liveServices.remove(service) == null) {
            diedBeforeBind[service] = Unit
            return
        }
        pendingServices.remove(service)
        unavailableServices.remove(service)
        if (activeConnection?.service === service) activeConnection = null
        reconcileServices()
    }

    private fun reconcileServices() {
        if (liveServices.size > 1) {
            mutableState.value = multipleServicesState()
            return
        }
        val service = liveServices.keys.firstOrNull()
        if (service == null) {
            activeConnection = null
            mutableState.value = FrameworkConnectionState()
            return
        }
        activeConnection?.takeIf { it.service === service }?.let { connection ->
            mutableState.value = connection.confirmedState
            return
        }
        unavailableServices[service]?.let { state ->
            mutableState.value = state
            return
        }
        if (pendingServices.remove(service) != null) {
            activateService(service)
            return
        }
        mutableState.value =
            FrameworkConnectionState(
                status = FrameworkConnectionStatus.Error,
                issue = FrameworkConnectionIssue.ConnectionFailed,
            )
    }

    private fun activateService(service: XposedService) {
        val result = probeService(service)
        if (result.connection != null) {
            unavailableServices.remove(service)
            activeConnection = result.connection
        } else {
            activeConnection = null
            unavailableServices[service] = result.state
        }
        mutableState.value = result.state
    }

    private fun probeService(service: XposedService): ProbeResult {
        var frameworkName: String? = null
        var frameworkVersion: String? = null
        var apiVersion: Int? = null
        return try {
            apiVersion = service.apiVersion
            frameworkName = service.frameworkName.normalizedMetadata()
            frameworkVersion = service.frameworkVersion.normalizedMetadata()
            val properties = service.frameworkProperties
            when {
                apiVersion < XposedService.API_102 ->
                    ProbeResult.failure(frameworkName, frameworkVersion, apiVersion, FrameworkConnectionIssue.ServiceApiTooOld)
                properties and XposedService.PROP_CAP_REMOTE == 0L ->
                    ProbeResult.failure(frameworkName, frameworkVersion, apiVersion, FrameworkConnectionIssue.RemoteCapabilityMissing)
                properties and XposedService.PROP_CAP_SYSTEM == 0L ->
                    ProbeResult.failure(frameworkName, frameworkVersion, apiVersion, FrameworkConnectionIssue.SystemCapabilityMissing)
                else -> {
                    val preferences = service.getRemotePreferences(ModulePreferences.GROUP)
                    val settings = readOrRepairSettings(preferences) ?: return ProbeResult.error(
                        frameworkName,
                        frameworkVersion,
                        apiVersion,
                        FrameworkConnectionIssue.WriteFailed,
                    )
                    val scopes = service.scope.filterTo(linkedSetOf()) { it in FrameworkConnectionState.REQUIRED_SCOPES }
                    ProbeResult.connected(service, preferences, frameworkName, frameworkVersion, apiVersion, settings, scopes)
                }
            }
        } catch (exception: XposedService.ServiceException) {
            ProbeResult.error(frameworkName, frameworkVersion, apiVersion)
        } catch (exception: UnsupportedOperationException) {
            ProbeResult.failure(frameworkName, frameworkVersion, apiVersion, FrameworkConnectionIssue.RemoteCapabilityMissing)
        } catch (exception: SecurityException) {
            ProbeResult.error(frameworkName, frameworkVersion, apiVersion)
        } catch (exception: RuntimeException) {
            ProbeResult.error(frameworkName, frameworkVersion, apiVersion)
        }
    }

    private fun readOrRepairSettings(preferences: SharedPreferences): ModuleSettingsSnapshot? =
        try {
            ModuleSettingsSnapshot.readFrom(preferences)
        } catch (exception: ClassCastException) {
            ModuleSettingsSnapshot().takeIf { defaults -> commitSettings(preferences, defaults) }
        }

    // KTX edit 返回 Unit；这里必须将远端 commit 的失败结果传回 UI。
    @SuppressLint("UseKtx")
    private fun commitSettings(preferences: SharedPreferences, settings: ModuleSettingsSnapshot): Boolean =
        try {
            settings.writeTo(preferences.edit()).commit()
        } catch (exception: XposedService.ServiceException) {
            false
        } catch (exception: UnsupportedOperationException) {
            false
        } catch (exception: SecurityException) {
            false
        } catch (exception: RuntimeException) {
            false
        }

    private fun isolateFailedConnection(connection: ActiveConnection, previous: FrameworkConnectionState) {
        activeConnection = null
        val failed =
            previous.copy(
                status = FrameworkConnectionStatus.Error,
                isUpdating = false,
                isRequestingScope = false,
                issue = FrameworkConnectionIssue.WriteFailed,
            )
        unavailableServices[connection.service] = failed
        mutableState.value = failed
    }

    private fun refreshAfterScopeRequest(connection: ActiveConnection) {
        if (activeConnection?.service !== connection.service) return
        pendingServices[connection.service] = Unit
        activeConnection = null
        reconcileServices()
    }

    private fun finishScopeRequestWithError(connection: ActiveConnection) {
        if (activeConnection?.service !== connection.service) return
        val failed =
            connection.confirmedState.copy(
                isRequestingScope = false,
                issue = FrameworkConnectionIssue.ScopeRequestFailed,
            )
        activeConnection = connection.copy(confirmedState = failed)
        mutableState.value = if (liveServices.size > 1) multipleServicesState() else failed
    }

    private fun multipleServicesState() =
        FrameworkConnectionState(
            status = FrameworkConnectionStatus.Incompatible,
            issue = FrameworkConnectionIssue.MultipleServices,
        )

    private fun String.normalizedMetadata(): String? = trim().take(MAX_METADATA_LENGTH).ifEmpty { null }

    private data class ActiveConnection(
        val service: XposedService,
        val preferences: SharedPreferences,
        val confirmedState: FrameworkConnectionState,
    )

    private data class ProbeResult(val connection: ActiveConnection?, val state: FrameworkConnectionState) {
        companion object {
            fun connected(
                service: XposedService,
                preferences: SharedPreferences,
                frameworkName: String?,
                frameworkVersion: String?,
                apiVersion: Int,
                settings: ModuleSettingsSnapshot,
                scopes: Set<String>,
            ): ProbeResult {
                val state =
                    FrameworkConnectionState(
                        status = FrameworkConnectionStatus.Connected,
                        frameworkName = frameworkName,
                        frameworkVersion = frameworkVersion,
                        apiVersion = apiVersion,
                        settings = settings,
                        grantedScopes = scopes,
                    )
                return ProbeResult(ActiveConnection(service, preferences, state), state)
            }

            fun failure(name: String?, version: String?, api: Int?, issue: FrameworkConnectionIssue) =
                ProbeResult(
                    null,
                    FrameworkConnectionState(
                        status = FrameworkConnectionStatus.Incompatible,
                        frameworkName = name,
                        frameworkVersion = version,
                        apiVersion = api,
                        issue = issue,
                    ),
                )

            fun error(
                name: String?,
                version: String?,
                api: Int?,
                issue: FrameworkConnectionIssue = FrameworkConnectionIssue.ConnectionFailed,
            ) =
                ProbeResult(
                    null,
                    FrameworkConnectionState(
                        status = FrameworkConnectionStatus.Error,
                        frameworkName = name,
                        frameworkVersion = version,
                        apiVersion = api,
                        issue = issue,
                    ),
                )
        }
    }

    private companion object {
        const val WORKER_THREAD_NAME = "C17Workshop-Service"
        const val MAX_METADATA_LENGTH = 80
    }
}
