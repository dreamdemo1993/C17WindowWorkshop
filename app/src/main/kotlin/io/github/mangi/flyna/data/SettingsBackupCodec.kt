package io.github.mangi.flyna.data

import io.github.mangi.flyna.config.ModuleSettingsSnapshot
import io.github.mangi.flyna.config.PinnedTargetCodec
import io.github.mangi.flyna.ui.theme.ThemeConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 只负责生成可留存的设置快照，不提供读取或恢复入口。
 * 自定义工具图标与已移除的面板设置不写入导出文件。
 */
@Serializable
internal data class FlynaBackupPayload(
    val version: Int = CURRENT_VERSION,
    val appearance: AppearanceBackup,
    val module: ModuleBackup? = null,
) {
    @Serializable
    data class AppearanceBackup(
        val colorMode: String,
        val useMonet: Boolean,
        val paletteStyle: String,
        val accentColor: String,
        val pureBlack: Boolean,
        val blurEnabled: Boolean,
    )

    @Serializable
    data class ModuleBackup(
        val enabled: Boolean,
        val leftCornerEnabled: Boolean,
        val rightCornerEnabled: Boolean,
        val cornerTriggerRangeDp: Int,
        val triggerShape: Int,
        val triggerHorizontalDp: Int,
        val triggerVerticalDp: Int,
        val radialRadiusPercent: Int,
        val pinsSaved: Boolean,
        val pinnedTargets: String,
        val outsideTapCloseMode: Int,
        val handleSwipeUpToMiniEnabled: Boolean,
        val pauseInLandscape: Boolean,
        val pauseInGameMode: Boolean,
    )

    companion object {
        const val CURRENT_VERSION = 1
    }
}

internal object SettingsBackupCodec {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    fun encode(
        themeConfig: ThemeConfig,
        moduleSettings: ModuleSettingsSnapshot?,
    ): String =
        json.encodeToString(
            FlynaBackupPayload(
                appearance = FlynaBackupPayload.AppearanceBackup(
                    colorMode = themeConfig.colorMode.storageValue,
                    useMonet = themeConfig.useMonet,
                    paletteStyle = themeConfig.paletteStyle.name,
                    accentColor = themeConfig.accentColor.storageValue,
                    pureBlack = themeConfig.pureBlack,
                    blurEnabled = themeConfig.blurEnabled,
                ),
                module = moduleSettings?.let { settings ->
                    FlynaBackupPayload.ModuleBackup(
                        enabled = settings.enabled,
                        leftCornerEnabled = settings.leftCornerEnabled,
                        rightCornerEnabled = settings.rightCornerEnabled,
                        cornerTriggerRangeDp = settings.cornerTriggerRangeDp,
                        triggerShape = settings.triggerShape.storedValue,
                        triggerHorizontalDp = settings.triggerHorizontalDp,
                        triggerVerticalDp = settings.triggerVerticalDp,
                        radialRadiusPercent = settings.radialRadiusPercent,
                        pinsSaved = settings.pinsSaved,
                        pinnedTargets = if (settings.pinsSaved) {
                            PinnedTargetCodec.encodeList(settings.pinnedTargets)
                        } else {
                            ""
                        },
                        outsideTapCloseMode = settings.outsideTapCloseMode.storedValue,
                        handleSwipeUpToMiniEnabled = settings.handleSwipeUpToMiniEnabled,
                        pauseInLandscape = settings.pauseInLandscape,
                        pauseInGameMode = settings.pauseInGameMode,
                    )
                },
            ),
        )
}
