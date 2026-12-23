package com.c17.window.workshop.apps

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.c17.window.workshop.config.PinnedTarget

/** 侧边栏工具自定义图标的查找与解码（覆盖表以工具 alias 为键）。 */
internal object ToolIconOverrides {

    /** 侧边栏工具目标的覆盖键（工具 alias）；非工具目标返回 null。 */
    fun toolAlias(target: PinnedTarget): String? {
        val sidebar = target as? PinnedTarget.Sidebar ?: return null
        return sidebar.alias.takeIf { sidebar.kind == PinnedTarget.Kind.Tool }
    }

    /** 目标为侧边栏工具且存在可解码覆盖时返回图标，否则 null 由调用方回落原图标。 */
    fun iconFor(target: PinnedTarget, overrides: Map<String, String>): Bitmap? =
        toolAlias(target)?.let { decode(overrides[it]) }

    fun decode(encoded: String?): Bitmap? {
        if (encoded.isNullOrEmpty()) return null
        return runCatching {
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }
}
