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
                    if (intent?.action != ModulePreferences.ACTION_SETTINGS_CHANGED) return
                    if (sentFromUid != moduleUid) {
                        log(Log.WARN, "SETTINGS_PUSH_SENDER_REJECTED", null)
                        return
                    }
                    val next =
                        SettingsPushCodec.decode(
                            intent.getStringExtra(ModulePreferences.EXTRA_SETTINGS_SNAPSHOT),
                        ) ?: return
                    log(Log.INFO, "SETTINGS_PUSH_RECEIVED_RADIUS${next.radialRadiusPercent}", null)
                    configuration.override(next)
                }
            }
        try {
            // Service 上下文可能随系统销毁；使用应用上下文让接收器与进程同寿命。
            (context.applicationContext ?: context).registerReceiver(
                receiver,
                IntentFilter(ModulePreferences.ACTION_SETTINGS_CHANGED),
                Context.RECEIVER_EXPORTED,
            )
        } catch (exception: RuntimeException) {
            registered.set(false)
            log(Log.WARN, "SETTINGS_PUSH_RECEIVER_FAILED", exception)
        }
    }
}
