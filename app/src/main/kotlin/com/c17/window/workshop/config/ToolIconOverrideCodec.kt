package com.c17.window.workshop.config

/**
 * 工具图标自定义覆盖的文本协议。
 *
 * 存储格式：每行一条 `alias\tBase64PNG`；别名为侧边栏工具条目里的工具别名
 * （[PinnedTarget.Sidebar.alias]）。覆盖随配置快照走远端配置与跨进程广播，
 * 解析失败时安全退化为空表，不抛错。
 */
internal object ToolIconOverrideCodec {
    private const val FIELD_SEPARATOR = '\t'
    private const val MAX_ALIAS_LENGTH = 128

    /** 单个图标 Base64 的上限（256px PNG 实测 10-60KB，字段上限只防御异常输入）。 */
    const val MAX_ENCODED_LENGTH = 256 * 1024

    fun encode(overrides: Map<String, String>): String =
        overrides.entries.joinToString("\n") { (alias, encoded) ->
            "${sanitizeAlias(alias)}$FIELD_SEPARATOR$encoded"
        }

    fun decode(value: String?): Map<String, String> {
        if (value.isNullOrEmpty()) return emptyMap()
        return value
            .lineSequence()
            .mapNotNull { line ->
                val fields = line.split(FIELD_SEPARATOR, limit = 2)
                if (fields.size != 2) return@mapNotNull null
                val alias = sanitizeAlias(fields[0])
                val encoded = fields[1].trim()
                if (alias.isEmpty() || encoded.isEmpty()) return@mapNotNull null
                if (encoded.length > MAX_ENCODED_LENGTH) return@mapNotNull null
                alias to encoded
            }
            .toMap()
    }

    private fun sanitizeAlias(alias: String): String =
        alias
            .replace(FIELD_SEPARATOR, ' ')
            .replace('\n', ' ')
            .trim()
            .take(MAX_ALIAS_LENGTH)
}
