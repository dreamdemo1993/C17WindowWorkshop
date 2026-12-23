package com.c17.window.workshop.config

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * 把完整的模块配置快照编码成可放进广播 extras 的文本。
 *
 * Hook 进程读取 LSPosed RemotePreferences 是进程内缓存，配置变更不会跨进程回调；
 * 应用保存设置后通过广播直接推送最新快照（见 `FrameworkConnectionRepository.pushSettingsToHooks`），
 * Hook 侧解码后交给 `ProcessConfiguration.override`，各监听方即可即时刷新。
 */
internal object SettingsPushCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(
        snapshot: ModuleSettingsSnapshot,
        includeToolIconOverrides: Boolean = true,
        preserveToolIconOverrides: Boolean = false,
        revision: Long = 0L,
    ): String =
        json.encodeToString(
            SettingsPushPayload(
                enabled = snapshot.enabled,
                leftCornerEnabled = snapshot.leftCornerEnabled,
                rightCornerEnabled = snapshot.rightCornerEnabled,
                cornerTriggerRangeDp = snapshot.cornerTriggerRangeDp,
                triggerShape = snapshot.triggerShape.storedValue,
                triggerHorizontalDp = snapshot.triggerHorizontalDp,
                triggerVerticalDp = snapshot.triggerVerticalDp,
                radialRadiusPercent = snapshot.radialRadiusPercent,
                pinsSaved = snapshot.pinsSaved,
                pinnedTargets = if (snapshot.pinsSaved) {
                    PinnedTargetCodec.encodeList(snapshot.pinnedTargets)
                } else {
                    ""
                },
                outsideTapCloseMode = snapshot.outsideTapCloseMode.storedValue,
                handleSwipeUpToMiniEnabled = snapshot.handleSwipeUpToMiniEnabled,
                pauseInLandscape = snapshot.pauseInLandscape,
                pauseInGameMode = snapshot.pauseInGameMode,
                toolIconOverrides = if (includeToolIconOverrides) snapshot.toolIconOverrides else emptyMap(),
                preserveToolIconOverrides = preserveToolIconOverrides,
                revision = revision,
            ),
        )

    fun decode(raw: String?): ModuleSettingsSnapshot? = decodeEnvelope(raw)?.snapshot

    fun decodeEnvelope(raw: String?): SettingsPushEnvelope? {
        if (raw.isNullOrBlank() || raw.length > MAX_PUSH_CHARS) return null
        val payload = try {
            json.decodeFromString<SettingsPushPayload>(raw)
        } catch (_: SerializationException) {
            return null
        } catch (_: IllegalArgumentException) {
            return null
        }
        val bothDisabled = !payload.leftCornerEnabled && !payload.rightCornerEnabled
        val snapshot = ModuleSettingsSnapshot(
            enabled = payload.enabled,
            leftCornerEnabled = if (bothDisabled) true else payload.leftCornerEnabled,
            rightCornerEnabled = if (bothDisabled) true else payload.rightCornerEnabled,
            cornerTriggerRangeDp = ModulePreferences.coerceCornerTriggerRangeDp(payload.cornerTriggerRangeDp),
            triggerShape = TriggerShape.fromStoredValue(payload.triggerShape),
            triggerHorizontalDp = ModulePreferences.coerceTriggerExtentDp(payload.triggerHorizontalDp),
            triggerVerticalDp = ModulePreferences.coerceTriggerExtentDp(payload.triggerVerticalDp),
            radialRadiusPercent = ModulePreferences.coerceRadialRadiusPercent(payload.radialRadiusPercent),
            pinsSaved = payload.pinsSaved,
            pinnedTargets = if (payload.pinsSaved) {
                PinnedTargetCodec.decodeList(payload.pinnedTargets)
            } else {
                emptyList()
            },
            outsideTapCloseMode = OutsideTapCloseMode.fromStoredValue(payload.outsideTapCloseMode),
            handleSwipeUpToMiniEnabled = payload.handleSwipeUpToMiniEnabled,
            pauseInLandscape = payload.pauseInLandscape,
            pauseInGameMode = payload.pauseInGameMode,
            toolIconOverrides = payload.toolIconOverrides,
        )
        return SettingsPushEnvelope(
            snapshot = snapshot,
            preserveToolIconOverrides = payload.preserveToolIconOverrides,
            revision = payload.revision,
        )
    }

    /** 广播 extras 的安全上限（按 UTF-16 计约 600KB，给 Binder 事务留出余量）。 */
    const val MAX_PUSH_CHARS = 300_000

    @Serializable
    private data class SettingsPushPayload(
        val enabled: Boolean = ModulePreferences.DEFAULT_ENABLED,
        val leftCornerEnabled: Boolean = ModulePreferences.DEFAULT_CORNER_ENABLED,
        val rightCornerEnabled: Boolean = ModulePreferences.DEFAULT_CORNER_ENABLED,
        val cornerTriggerRangeDp: Int = ModulePreferences.DEFAULT_CORNER_TRIGGER_RANGE_DP,
        val triggerShape: Int = TriggerShape.DEFAULT.storedValue,
        val triggerHorizontalDp: Int = ModulePreferences.DEFAULT_CORNER_TRIGGER_RANGE_DP,
        val triggerVerticalDp: Int = ModulePreferences.DEFAULT_CORNER_TRIGGER_RANGE_DP,
        val radialRadiusPercent: Int = ModulePreferences.DEFAULT_RADIAL_RADIUS_PERCENT,
        val pinsSaved: Boolean = false,
        val pinnedTargets: String = "",
        val outsideTapCloseMode: Int = ModulePreferences.DEFAULT_OUTSIDE_TAP_CLOSE_MODE.storedValue,
        val handleSwipeUpToMiniEnabled: Boolean = ModulePreferences.DEFAULT_HANDLE_SWIPE_UP_TO_MINI_ENABLED,
        val pauseInLandscape: Boolean = ModulePreferences.DEFAULT_PAUSE_IN_LANDSCAPE,
        val pauseInGameMode: Boolean = ModulePreferences.DEFAULT_PAUSE_IN_GAME_MODE,
        val toolIconOverrides: Map<String, String> = emptyMap(),
        val preserveToolIconOverrides: Boolean = false,
        val revision: Long = 0L,
    )
}

internal data class SettingsPushEnvelope(
    val snapshot: ModuleSettingsSnapshot,
    val preserveToolIconOverrides: Boolean,
    val revision: Long,
)
