package io.github.mangi.flyna.config

import io.github.mangi.flyna.BuildConfig

/** App 与 Hook 进程共享的框架配置协议；已发布的名称和类型不可随意复用。 */
internal object ModulePreferences {
    const val GROUP = "module_runtime"
    const val ACTION_PINNED_TARGETS_CHANGED =
        "${BuildConfig.APPLICATION_ID}.action.PINNED_TARGETS_CHANGED"
    /** 设置变更后由模块 App 推送给 Hook 进程的完整配置快照。 */
    const val ACTION_SETTINGS_CHANGED =
        "${BuildConfig.APPLICATION_ID}.action.SETTINGS_CHANGED"
    const val EXTRA_SETTINGS_SNAPSHOT = "settings_snapshot"
    const val EXTRA_PINNED_TARGETS = "pinned_targets"
    const val EXTRA_PINS_SAVED = "pins_saved"
    const val EXTRA_MODULE_ENABLED = "module_enabled"
    const val KEY_MODULE_ENABLED = "enabled"
    const val KEY_LEFT_CORNER_ENABLED = "corner_left_enabled"
    const val KEY_RIGHT_CORNER_ENABLED = "corner_right_enabled"
    /** 角落触发范围（扇形半径，dp）；沿用已发布存储名，升级不丢失用户设置。 */
    const val KEY_CORNER_TRIGGER_RANGE_DP = "corner_trigger_range_dp"
    /** 触发热区形状（存 [TriggerShape.storedValue]）。 */
    const val KEY_TRIGGER_SHAPE = "trigger_shape_v1"
    /** 触发热区横向长度（沿屏幕底边，dp）；三角形使用。 */
    const val KEY_TRIGGER_HORIZONTAL_DP = "trigger_horizontal_dp_v1"
    /** 触发热区纵向高度（沿屏幕侧边，dp）；三角形使用。 */
    const val KEY_TRIGGER_VERTICAL_DP = "trigger_vertical_dp_v1"
    /** 「全部」面板整体缩放百分比（80 = 原尺寸的 80%）。 */
    const val KEY_PANEL_SCALE_PERCENT = "panel_scale_percent_v1"
    /** 扇形菜单图标到角落的距离百分比（作用于径向半径）。 */
    const val KEY_RADIAL_RADIUS_PERCENT = "radial_radius_percent_v1"
    const val KEY_PINNED_TARGETS = "corner_targets_v2"
    const val KEY_CORNER_PINS = "corner_pins_v1"
    const val KEY_OUTSIDE_TAP_CLOSE_MODE = "outside_tap_close_mode_v1"
    const val KEY_HANDLE_SWIPE_UP_TO_MINI_ENABLED = "handle_swipe_up_to_mini_enabled"
    const val KEY_PAUSE_IN_LANDSCAPE = "pause_in_landscape"
    const val KEY_PAUSE_IN_GAME_MODE = "pause_in_game_mode"

    /** 隐藏扇形菜单贴角的「更多」（三个点）按钮；隐藏后应用直接从 0 号槽起均布。 */
    const val KEY_RADIAL_MORE_SLOT_HIDDEN = "radial_more_slot_hidden_v1"

    /** 侧边栏工具图标自定义覆盖（`alias → Base64 PNG`，协议见 [ToolIconOverrideCodec]）。 */
    const val KEY_TOOL_ICON_OVERRIDES = "tool_icon_overrides_v1"

    const val DEFAULT_ENABLED = false
    const val DEFAULT_CORNER_ENABLED = true
    const val DEFAULT_RADIAL_MORE_SLOT_HIDDEN = false
    const val DEFAULT_CORNER_TRIGGER_RANGE_DP = 84
    const val DEFAULT_PANEL_SCALE_PERCENT = 80
    const val DEFAULT_RADIAL_RADIUS_PERCENT = 80
    val DEFAULT_OUTSIDE_TAP_CLOSE_MODE = OutsideTapCloseMode.SingleTap
    const val DEFAULT_HANDLE_SWIPE_UP_TO_MINI_ENABLED = true
    const val DEFAULT_PAUSE_IN_LANDSCAPE = true
    const val DEFAULT_PAUSE_IN_GAME_MODE = true
    const val MIN_CORNER_TRIGGER_RANGE_DP = 24
    const val MAX_CORNER_TRIGGER_RANGE_DP = 160
    /** 三角形横/纵向长度与扇形半径共用同一上下限。 */
    const val MIN_TRIGGER_EXTENT_DP = MIN_CORNER_TRIGGER_RANGE_DP
    const val MAX_TRIGGER_EXTENT_DP = MAX_CORNER_TRIGGER_RANGE_DP
    const val MIN_PANEL_SCALE_PERCENT = 50
    const val MAX_PANEL_SCALE_PERCENT = 100
    const val MIN_RADIAL_RADIUS_PERCENT = 40
    const val MAX_RADIAL_RADIUS_PERCENT = 120
    const val MAX_PINNED_APPS = 6

    /** 自定义工具图标的上限边长（px）：大于该尺寸等比缩小，小于该尺寸保持原样。 */
    const val TOOL_ICON_PX = 256

    fun coerceCornerTriggerRangeDp(value: Int): Int =
        value.coerceIn(MIN_CORNER_TRIGGER_RANGE_DP, MAX_CORNER_TRIGGER_RANGE_DP)

    fun coerceTriggerExtentDp(value: Int): Int =
        value.coerceIn(MIN_TRIGGER_EXTENT_DP, MAX_TRIGGER_EXTENT_DP)

    fun coercePanelScalePercent(value: Int): Int =
        value.coerceIn(MIN_PANEL_SCALE_PERCENT, MAX_PANEL_SCALE_PERCENT)

    fun coerceRadialRadiusPercent(value: Int): Int =
        value.coerceIn(MIN_RADIAL_RADIUS_PERCENT, MAX_RADIAL_RADIUS_PERCENT)
}
