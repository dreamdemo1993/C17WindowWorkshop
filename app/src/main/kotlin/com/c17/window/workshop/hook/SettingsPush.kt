package com.c17.window.workshop.hook

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.util.Log
import com.c17.window.workshop.BuildConfig
import com.c17.window.workshop.config.ModulePreferences
import com.c17.window.workshop.config.SettingsPushCodec
import com.c17.window.workshop.config.ToolIconOverrideCodec
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 接收模块 App 广播推送的最新配置快照并即时应用。
 *
 * LSPosed 的 RemotePreferences 在 Hook 进程内是启动时的进程内缓存，
 * `OnSharedPreferenceChangeListener` 不会跨进程回调；不注册这个接收器，
 * 改完设置（如图标距离）需要重启相关进程才会生效。
 */
internal object SettingsPush {
    private val registered = AtomicBoolean(false)

    fun register(
        context: Context,
        configuration: ProcessConfiguration,
        log: (Int, String, Throwable?) -> Unit,
    ) {
        if (!registered.compareAndSet(false, true)) return
        val moduleUid = try {
            context.packageManager.getApplicationInfo(
                BuildConfig.APPLICATION_ID,
                PackageManager.ApplicationInfoFlags.of(0),
            ).uid
        } catch (exception: RuntimeException) {
            registered.set(false)
            log(Log.WARN, "SETTINGS_PUSH_MODULE_UID_UNAVAILABLE", exception)
            return
        }
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(receiverContext: Context?, intent: Intent?) {
                    val action = intent?.action ?: return
                    if (sentFromUid != moduleUid) {
                        log(Log.WARN, "SETTINGS_PUSH_SENDER_REJECTED", null)
                        return
                    }
                    when (action) {
                        ModulePreferences.ACTION_SETTINGS_CHANGED -> {
                            val envelope =
                                SettingsPushCodec.decodeEnvelope(
                                    intent.getStringExtra(ModulePreferences.EXTRA_SETTINGS_SNAPSHOT),
                                ) ?: return
                            val next = if (envelope.preserveToolIconOverrides) {
                                envelope.snapshot.copy(
                                    toolIconOverrides = configuration.snapshot.toolIconOverrides,
                                )
                            } else {
                                envelope.snapshot
                            }
                            log(Log.INFO, "SETTINGS_PUSH_RECEIVED_RADIUS${next.radialRadiusPercent}", null)
                            configuration.override(next, envelope.revision)
                        }

                        ModulePreferences.ACTION_TOOL_ICON_CHANGED -> {
                            val alias = intent.getStringExtra(ModulePreferences.EXTRA_TOOL_ICON_ALIAS)?.trim()
                            if (alias.isNullOrEmpty() || alias.length > 128) return
                            val encoded = intent.getStringExtra(ModulePreferences.EXTRA_TOOL_ICON_ENCODED)
                            if (encoded != null && encoded.length > ToolIconOverrideCodec.MAX_ENCODED_LENGTH) return
                            val revision = intent.getLongExtra(ModulePreferences.EXTRA_SETTINGS_REVISION, 0L)
                            val overrides = configuration.snapshot.toolIconOverrides.toMutableMap()
                            if (encoded.isNullOrEmpty() ||
                                intent.getBooleanExtra(ModulePreferences.EXTRA_TOOL_ICON_CLEARED, false)
                            ) {
                                overrides.remove(alias)
                            } else {
                                overrides[alias] = encoded
                            }
                            configuration.override(
                                configuration.snapshot.copy(toolIconOverrides = overrides.toMap()),
                                revision,
                            )
                        }
                    }
                }
            }
        try {
            // Service 上下文可能随系统销毁；使用应用上下文让接收器与进程同寿命。
            (context.applicationContext ?: context).registerReceiver(
                receiver,
                IntentFilter().apply {
                    addAction(ModulePreferences.ACTION_SETTINGS_CHANGED)
                    addAction(ModulePreferences.ACTION_TOOL_ICON_CHANGED)
                },
                Context.RECEIVER_EXPORTED,
            )
        } catch (exception: RuntimeException) {
            registered.set(false)
            log(Log.WARN, "SETTINGS_PUSH_RECEIVER_FAILED", exception)
        }
    }
}
