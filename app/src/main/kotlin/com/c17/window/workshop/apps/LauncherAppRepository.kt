package com.c17.window.workshop.apps

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.os.Process
import com.c17.window.workshop.config.PinnedTarget
import java.text.Collator
import java.util.Locale
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class LauncherAppRepository(private val context: Context) {
    private val worker =
        ThreadPoolExecutor(
            1,
            1,
            0L,
            TimeUnit.MILLISECONDS,
            ArrayBlockingQueue<Runnable>(1),
            { task -> Thread(task, THREAD_NAME) },
            ThreadPoolExecutor.DiscardOldestPolicy(),
        )
    private val mutableApps = MutableStateFlow<List<SelectableEntry>>(emptyList())
    val apps: StateFlow<List<SelectableEntry>> = mutableApps.asStateFlow()

    private val packageReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                refresh()
            }
        }

    init {
        val filter =
            IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addDataScheme("package")
            }
        // Repository 由 Application 持有到进程结束，因此接收器也只注册一次。
        context.registerReceiver(packageReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
    }

    fun refresh() {
        worker.execute {
            val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return@execute
            val iconDensity =
                context.getSystemService(ActivityManager::class.java)?.launcherLargeIconDensity ?: 0
            val collator = Collator.getInstance(Locale.getDefault())
            mutableApps.value =
                launcherApps
                    .getActivityList(null, Process.myUserHandle())
                    .asSequence()
                    .filterNot { it.componentName.packageName == context.packageName }
                    .mapNotNull { info ->
                        try {
                            SelectableEntry(
                                target = PinnedTarget.App(info.componentName.packageName, info.componentName.className),
                                packageName = info.componentName.packageName,
                                label = info.label?.toString()?.trim().orEmpty().ifEmpty { info.componentName.packageName },
                                icon = AppIconFactory.fromDrawable(
                                    context.resources,
                                    info.getBadgedIcon(iconDensity),
                                    (ICON_CACHE_SIZE_DP * context.resources.displayMetrics.density).roundToInt().coerceAtLeast(1),
                                ),
                            )
                        } catch (_: RuntimeException) {
                            null
                        }
                    }
                    .distinctBy(SelectableEntry::target)
                    .sortedWith { first, second -> collator.compare(first.label, second.label) }
                    .toList()
        }
    }

    private companion object {
        const val THREAD_NAME = "C17Workshop-AppCatalog"
        const val ICON_CACHE_SIZE_DP = 56f
    }
}
