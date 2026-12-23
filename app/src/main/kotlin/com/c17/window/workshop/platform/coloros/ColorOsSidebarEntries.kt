package com.c17.window.workshop.platform.coloros

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.UserHandle
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import com.c17.window.workshop.apps.AppIconFactory
import com.c17.window.workshop.apps.SelectableEntry
import com.c17.window.workshop.config.PinnedTarget

/** 侧边栏目录及执行适配；不保存原生条目，不自行初始化厂商数据所有者。 */
internal class ColorOsSidebarEntries(private val context: Context, loader: ClassLoader) {
    private val access = SidebarEntryAccess.create(loader)

    fun ready(): Boolean = access.ready()

    fun sidebarHidden(): Boolean = access.sidebarHidden()

    /** 在工作线程获取侧边栏目录；图标压到固定上限后才跨进程传输。 */
    fun load(userId: Int): List<SelectableEntry> = entries(includeClones = true).mapNotNull { bean ->
        val target = access.target(bean, userId) ?: return@mapNotNull null
        val packageName = access.packageName(bean) ?: ""
        val cloneInfo = if (target.kind == PinnedTarget.Kind.CloneApp) {
            clonedActivityInfo(bean, packageName) ?: return@mapNotNull null
        } else null
        val title = access.title(bean)?.takeIf { it.isNotBlank() }
            ?: cloneInfo?.label?.toString()?.takeIf { it.isNotBlank() }
            ?: return@mapNotNull null
        SelectableEntry(
            target,
            title.take(160),
            packageName.take(256),
            icon(bean, target, packageName, cloneInfo),
            cloneInfo?.let(::cloneBadge),
        )
    }.distinctBy(SelectableEntry::target).also { require(it.size <= SidebarEntryProtocol.MAX_ENTRIES) }

    /** 目录查询在工作线程完成；主线程只校验已解析条目并调用原生路由。 */
    fun resolve(target: PinnedTarget.Sidebar): Any? =
        entries(includeClones = target.kind == PinnedTarget.Kind.CloneApp)
            .firstOrNull { access.target(it, target.userId) == target }

    fun launch(target: PinnedTarget.Sidebar, current: Any): Boolean {
        if (!access.isBean(current) || access.target(current, target.userId) != target) return false
        return access.launch(current, target.kind)
    }

    private fun entries(includeClones: Boolean): List<Any> = access.entries(includeClones)

    private fun icon(bean: Any, target: PinnedTarget.Sidebar, packageName: String, cloneInfo: LauncherActivityInfo?): Bitmap {
        val drawable: Drawable? = when (target.kind) {
            PinnedTarget.Kind.Tool -> access.toolIconDrawable(context, bean)
            // 角标单独生成，避免圆形图标裁剪时切掉右下角。
            PinnedTarget.Kind.CloneApp -> try {
                cloneInfo?.getIcon(context.resources.displayMetrics.densityDpi)
            } catch (_: RuntimeException) { null }
            else -> decodeShortcut(access.shortcutIconBytes(target.alias))?.toDrawable(context.resources)
        }
        val source = drawable ?: try {
            context.packageManager.getApplicationIcon(packageName)
        } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
            context.packageManager.defaultActivityIcon
        }
        return AppIconFactory.fromDrawable(context.resources, source, SidebarEntryProtocol.ICON_SIZE)
    }

    private fun decodeShortcut(bytes: ByteArray?): Bitmap? {
        if (bytes == null || bytes.size > 1_048_576) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            // Options 默认值是 0；解码器会归一化，但这里的采样计算需要正除数。
            inSampleSize = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / inSampleSize > SidebarEntryProtocol.ICON_SIZE * 2) inSampleSize *= 2
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    /** 让系统在透明底图上绘制分身用户角标，位置与比例沿用系统徽标规则。 */
    private fun cloneBadge(info: LauncherActivityInfo): Bitmap? {
        val size = SidebarEntryProtocol.ICON_SIZE
        val blank = createBitmap(size, size, Bitmap.Config.ARGB_8888).toDrawable(context.resources)
        val badged = try {
            context.packageManager.getUserBadgedIcon(blank, info.user)
        } catch (_: RuntimeException) {
            return null
        }
        if (badged === blank) return null
        return badged.toIconBitmap().takeIf { bitmap ->
            IntArray(size * size).also { bitmap.getPixels(it, 0, size, 0, 0, size, size) }.any { it ushr 24 != 0 }
        }
    }

    private fun Drawable.toIconBitmap(): Bitmap =
        createBitmap(SidebarEntryProtocol.ICON_SIZE, SidebarEntryProtocol.ICON_SIZE, Bitmap.Config.ARGB_8888).also {
            setBounds(0, 0, it.width, it.height)
            draw(Canvas(it))
        }

    private fun clonedActivityInfo(bean: Any, packageName: String): LauncherActivityInfo? {
        val userId = access.cloneUserId(bean)
        val activityName = access.activityName(bean) ?: return null
        if (userId !in 1..21_474) return null
        return try {
            context.getSystemService(LauncherApps::class.java)
                ?.getActivityList(packageName, UserHandle.getUserHandleForUid(userId * 100_000))
                ?.firstOrNull { it.componentName == ComponentName(packageName, activityName) }
        } catch (_: RuntimeException) {
            null
        }
    }
}
