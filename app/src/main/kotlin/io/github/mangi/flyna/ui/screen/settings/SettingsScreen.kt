package io.github.mangi.flyna.ui.screen.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.mangi.flyna.BuildConfig
import io.github.mangi.flyna.R
import io.github.mangi.flyna.config.ModulePreferences
import io.github.mangi.flyna.config.OutsideTapCloseMode
import io.github.mangi.flyna.config.TriggerShape
import io.github.mangi.flyna.framework.FrameworkConnectionState
import io.github.mangi.flyna.ui.component.AdaptiveTopAppBar
import io.github.mangi.flyna.ui.component.CardItem
import io.github.mangi.flyna.ui.component.CornerTriggerPreviewState
import io.github.mangi.flyna.ui.component.LocalPageBackdrop
import io.github.mangi.flyna.ui.component.TopBarBackdropProvider
import io.github.mangi.flyna.ui.component.captureBackdrop
import io.github.mangi.flyna.ui.component.groupedCardItems
import io.github.mangi.flyna.ui.component.horizontalCutoutPadding
import io.github.mangi.flyna.ui.component.overScrollVertical
import io.github.mangi.flyna.ui.component.rememberBlurBackdrop
import io.github.mangi.flyna.ui.theme.ThemeColorMode
import io.github.mangi.flyna.ui.theme.ThemeConfig
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.glass.BackupData
import top.yukonga.miuix.kmp.icon.glass.FlipRight
import top.yukonga.miuix.kmp.icon.glass.ExpandList
import top.yukonga.miuix.kmp.icon.glass.FullScreen
import top.yukonga.miuix.kmp.icon.glass.GameConsole
import top.yukonga.miuix.kmp.icon.glass.IcSmallWindow
import top.yukonga.miuix.kmp.icon.glass.Import
import top.yukonga.miuix.kmp.icon.glass.Info
import top.yukonga.miuix.kmp.icon.glass.LengthConversion
import top.yukonga.miuix.kmp.icon.glass.RotateLeft
import top.yukonga.miuix.kmp.icon.glass.SmallWindowFold
import top.yukonga.miuix.kmp.icon.glass.SwapSmallWindows
import top.yukonga.miuix.kmp.icon.glass.Theme
import top.yukonga.miuix.kmp.icon.glass.ZoomRing
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun SettingsScreen(
    state: FrameworkConnectionState,
    themeConfig: ThemeConfig,
    previewState: CornerTriggerPreviewState,
    bottomPadding: Dp = 0.dp,
    onCornerSidesChange: (Boolean, Boolean) -> Unit,
    onCornerTriggerRangeChange: (Int) -> Unit,
    onTriggerShapeChange: (TriggerShape) -> Unit,
    onTriggerHorizontalChange: (Int) -> Unit,
    onTriggerVerticalChange: (Int) -> Unit,
    onPanelScaleChange: (Int) -> Unit,
    onRadialRadiusChange: (Int) -> Unit,
    onOutsideTapCloseModeChange: (OutsideTapCloseMode) -> Unit,
    onHandleSwipeUpToMiniEnabledChange: (Boolean) -> Unit,
    onPauseInLandscapeChange: (Boolean) -> Unit,
    onPauseInGameModeChange: (Boolean) -> Unit,
    onRadialMoreSlotHiddenChange: (Boolean) -> Unit,
    onNavigateTheme: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onNavigateAbout: () -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberBlurBackdrop()
    val pageBackdrop = LocalPageBackdrop.current
    val featuresEnabled = state.canChangeSettings && state.settings.enabled

    val selectedSideIndex = when {
        state.settings.leftCornerEnabled && !state.settings.rightCornerEnabled -> 1
        !state.settings.leftCornerEnabled && state.settings.rightCornerEnabled -> 2
        else -> 0
    }
    val sideItems = listOf(
        stringResource(R.string.corner_trigger_side_both),
        stringResource(R.string.corner_trigger_side_left),
        stringResource(R.string.corner_trigger_side_right),
    )
    val shapeItems = listOf(
        stringResource(R.string.trigger_shape_sector),
        stringResource(R.string.trigger_shape_triangle),
    )
    val outsideTapModes = OutsideTapCloseMode.entries
    val outsideTapItems = listOf(
        stringResource(R.string.outside_tap_mode_disabled),
        stringResource(R.string.outside_tap_mode_single),
        stringResource(R.string.outside_tap_mode_double),
    )
    val themeSummary = buildString {
        append(
            when (themeConfig.colorMode) {
                ThemeColorMode.System -> stringResource(R.string.theme_mode_system)
                ThemeColorMode.Light -> stringResource(R.string.theme_mode_light)
                ThemeColorMode.Dark -> stringResource(R.string.theme_mode_dark)
            },
        )
        if (themeConfig.useMonet) {
            append(" · ")
            append(stringResource(R.string.theme_summary_monet))
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        popupHost = {},
        topBar = {
            TopBarBackdropProvider(backdrop) {
                AdaptiveTopAppBar(
                    title = stringResource(R.string.nav_settings),
                    scrollBehavior = scrollBehavior,
                )
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .captureBackdrop(backdrop)
                .horizontalCutoutPadding()
                .scrollEndHaptic()
                .overScrollVertical(scrollBehavior)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = bottomPadding,
            ),
            overscrollEffect = null,
        ) {
            item(key = "gesture_title") {
                SmallTitle(
                    text = stringResource(R.string.section_gesture_title),
                    modifier = Modifier.semantics { heading() },
                )
            }
            groupedCardItems(
                keyPrefix = "settings_gesture",
                items = listOf(
                    CardItem("cornerSide") {
                        GlassDropdownPreference(
                            title = stringResource(R.string.corner_trigger_side_title),
                            backdrop = pageBackdrop,
                            items = sideItems,
                            selectedIndex = selectedSideIndex,
                            enabled = featuresEnabled,
                            startAction = { SettingIcon(MiuixIcons.Glass.FlipRight, featuresEnabled) },
                            onSelectedIndexChange = { index ->
                                when (index) {
                                    0 -> onCornerSidesChange(true, true)
                                    1 -> onCornerSidesChange(true, false)
                                    2 -> onCornerSidesChange(false, true)
                                }
                            },
                        )
                    },
                    CardItem("triggerShape") {
                        GlassDropdownPreference(
                            title = stringResource(R.string.trigger_shape_title),
                            summary = stringResource(R.string.trigger_shape_summary),
                            backdrop = pageBackdrop,
                            items = shapeItems,
                            selectedIndex = TriggerShape.entries.indexOf(state.settings.triggerShape),
                            enabled = featuresEnabled,
                            startAction = { SettingIcon(MiuixIcons.Glass.ExpandList, featuresEnabled) },
                            onSelectedIndexChange = { index ->
                                TriggerShape.entries.getOrNull(index)?.let(onTriggerShapeChange)
                            },
                        )
                    },
                    if (state.settings.triggerShape == TriggerShape.Triangle) {
                        CardItem("triggerHorizontal") {
                            DpSliderPreference(
                                icon = MiuixIcons.Glass.SwapSmallWindows,
                                confirmedValue = state.settings.triggerHorizontalDp,
                                isUpdating = state.isUpdating,
                                enabled = featuresEnabled,
                                title = stringResource(R.string.trigger_horizontal_title),
                                summary = stringResource(R.string.trigger_horizontal_summary),
                                valueRange = ModulePreferences.MIN_TRIGGER_EXTENT_DP..ModulePreferences.MAX_TRIGGER_EXTENT_DP,
                                discreteSteps = true,
                                onPreviewUpdate = previewState::updateHorizontalPreview,
                                onPreviewFinish = previewState::finishHorizontalPreview,
                                onCommit = onTriggerHorizontalChange,
                            )
                        }
                        CardItem("triggerVertical") {
                            DpSliderPreference(
                                icon = MiuixIcons.Glass.SwapSmallWindows,
                                confirmedValue = state.settings.triggerVerticalDp,
                                isUpdating = state.isUpdating,
                                enabled = featuresEnabled,
                                title = stringResource(R.string.trigger_vertical_title),
                                summary = stringResource(R.string.trigger_vertical_summary),
                                valueRange = ModulePreferences.MIN_TRIGGER_EXTENT_DP..ModulePreferences.MAX_TRIGGER_EXTENT_DP,
                                discreteSteps = true,
                                onPreviewUpdate = previewState::updateVerticalPreview,
                                onPreviewFinish = previewState::finishVerticalPreview,
                                onCommit = onTriggerVerticalChange,
                            )
                        }
                    } else {
                        CardItem("cornerTriggerRange") {
                            DpSliderPreference(
                                icon = MiuixIcons.Glass.LengthConversion,
                                confirmedValue = state.settings.cornerTriggerRangeDp,
                                isUpdating = state.isUpdating,
                                enabled = featuresEnabled,
                                title = stringResource(R.string.corner_trigger_range_title),
                                summary = stringResource(R.string.corner_trigger_range_summary),
                                valueRange = ModulePreferences.MIN_CORNER_TRIGGER_RANGE_DP..ModulePreferences.MAX_CORNER_TRIGGER_RANGE_DP,
                                discreteSteps = false,
                                onPreviewUpdate = previewState::updateRangePreview,
                                onPreviewFinish = previewState::finishRangePreview,
                                onCommit = onCornerTriggerRangeChange,
                            )
                        }
                    },
                    CardItem("radialRadius") {
                        PercentSliderPreference(
                            icon = MiuixIcons.Glass.SwapSmallWindows,
                            confirmedValue = state.settings.radialRadiusPercent,
                            isUpdating = state.isUpdating,
                            enabled = featuresEnabled,
                            title = stringResource(R.string.radial_radius_title),
                            summary = stringResource(R.string.radial_radius_summary),
                            valueRange = ModulePreferences.MIN_RADIAL_RADIUS_PERCENT..ModulePreferences.MAX_RADIAL_RADIUS_PERCENT,
                            coerce = ModulePreferences::coerceRadialRadiusPercent,
                            onCommit = onRadialRadiusChange,
                        )
                    },
                    CardItem("panelScale") {
                        PercentSliderPreference(
                            icon = MiuixIcons.Glass.FullScreen,
                            confirmedValue = state.settings.panelScalePercent,
                            isUpdating = state.isUpdating,
                            enabled = featuresEnabled,
                            title = stringResource(R.string.panel_scale_title),
                            summary = stringResource(R.string.panel_scale_summary),
                            valueRange = ModulePreferences.MIN_PANEL_SCALE_PERCENT..ModulePreferences.MAX_PANEL_SCALE_PERCENT,
                            coerce = ModulePreferences::coercePanelScalePercent,
                            onCommit = onPanelScaleChange,
                        )
                    },
                ),
            )

            item(key = "window_title") {
                SmallTitle(
                    text = stringResource(R.string.section_window_title),
                    modifier = Modifier.semantics { heading() },
                )
            }
            groupedCardItems(
                keyPrefix = "settings_window",
                items = listOf(
                    CardItem("outsideTap") {
                        GlassDropdownPreference(
                            title = stringResource(R.string.outside_tap_close_title),
                            backdrop = pageBackdrop,
                            items = outsideTapItems,
                            selectedIndex = outsideTapModes.indexOf(state.settings.outsideTapCloseMode),
                            enabled = featuresEnabled,
                            startAction = { SettingIcon(MiuixIcons.Glass.IcSmallWindow, featuresEnabled) },
                            onSelectedIndexChange = { index ->
                                outsideTapModes.getOrNull(index)?.let(onOutsideTapCloseModeChange)
                            },
                        )
                    },
                    CardItem("swipeUpMini") {
                        SwitchPreference(
                            checked = state.settings.handleSwipeUpToMiniEnabled,
                            onCheckedChange = onHandleSwipeUpToMiniEnabledChange,
                            title = stringResource(R.string.handle_swipe_up_to_mini_title),
                            enabled = featuresEnabled,
                            startAction = { SettingIcon(MiuixIcons.Glass.SmallWindowFold, featuresEnabled) },
                        )
                    },
                    CardItem("pauseLandscape") {
                        SwitchPreference(
                            checked = state.settings.pauseInLandscape,
                            onCheckedChange = onPauseInLandscapeChange,
                            title = stringResource(R.string.pause_in_landscape_title),
                            enabled = featuresEnabled,
                            startAction = { SettingIcon(MiuixIcons.Glass.RotateLeft, featuresEnabled) },
                        )
                    },
                    CardItem("pauseGameMode") {
                        SwitchPreference(
                            checked = state.settings.pauseInGameMode,
                            onCheckedChange = onPauseInGameModeChange,
                            title = stringResource(R.string.pause_in_game_mode_title),
                            enabled = featuresEnabled,
                            startAction = { SettingIcon(MiuixIcons.Glass.GameConsole, featuresEnabled) },
                        )
                    },
                    CardItem("radialMoreHidden") {
                        SwitchPreference(
                            checked = state.settings.radialMoreSlotHidden,
                            onCheckedChange = onRadialMoreSlotHiddenChange,
                            title = stringResource(R.string.radial_more_hidden_title),
                            summary = stringResource(R.string.radial_more_hidden_summary),
                            enabled = featuresEnabled,
                            startAction = { SettingIcon(MiuixIcons.Glass.IcSmallWindow, featuresEnabled) },
                        )
                    },
                ),
            )

            item(key = "app_title") {
                SmallTitle(
                    text = stringResource(R.string.section_app_title),
                    modifier = Modifier.semantics { heading() },
                )
            }
            groupedCardItems(
                keyPrefix = "settings_app",
                items = listOf(
                    CardItem("theme") {
                        ArrowPreference(
                            title = stringResource(R.string.settings_theme_title),
                            summary = themeSummary,
                            startAction = { SettingIcon(MiuixIcons.Glass.Theme) },
                            onClick = onNavigateTheme,
                        )
                    },
                    CardItem("backup") {
                        ArrowPreference(
                            title = stringResource(R.string.settings_backup_title),
                            startAction = { SettingIcon(MiuixIcons.Glass.BackupData) },
                            onClick = onExportBackup,
                        )
                    },
                    CardItem("restore") {
                        ArrowPreference(
                            title = stringResource(R.string.settings_restore_title),
                            startAction = { SettingIcon(MiuixIcons.Glass.Import) },
                            onClick = onImportBackup,
                        )
                    },
                    CardItem("about") {
                        ArrowPreference(
                            title = stringResource(R.string.about_title),
                            summary = "v${BuildConfig.VERSION_NAME}",
                            startAction = { SettingIcon(MiuixIcons.Glass.Info) },
                            onClick = onNavigateAbout,
                        )
                    },
                ),
            )
            item(key = "settings_bottom_spacer") {
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun DpSliderPreference(
    icon: ImageVector,
    confirmedValue: Int,
    isUpdating: Boolean,
    enabled: Boolean,
    title: String,
    valueRange: IntRange,
    discreteSteps: Boolean,
    summary: String? = null,
    onPreviewUpdate: (Float) -> Unit,
    onPreviewFinish: () -> Unit,
    onCommit: (Int) -> Unit,
) {
    var draftValue by rememberSaveable { mutableFloatStateOf(confirmedValue.coerceIn(valueRange).toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    val currentPreviewFinish by rememberUpdatedState(onPreviewFinish)
    DisposableEffect(Unit) { onDispose { currentPreviewFinish() } }
    LaunchedEffect(confirmedValue, isUpdating, enabled, valueRange) {
        if (!enabled) {
            isDragging = false
            onPreviewFinish()
        }
        if (!isDragging && !isUpdating) draftValue = confirmedValue.coerceIn(valueRange).toFloat()
    }
    val minValue = valueRange.first.toFloat()
    val maxValue = valueRange.last.toFloat()
    val steps = if (discreteSteps) (valueRange.last - valueRange.first - 1).coerceAtLeast(0) else 0
    SliderPreference(
        value = draftValue,
        onValueChange = { value ->
            isDragging = true
            val draft = if (discreteSteps) {
                value.roundToInt().coerceIn(valueRange).toFloat()
            } else {
                value.coerceIn(minValue, maxValue)
            }
            draftValue = draft
            onPreviewUpdate(draft)
        },
        title = title,
        summary = summary,
        startAction = { SettingIcon(icon, enabled) },
        valueText = stringResource(R.string.dp_value, draftValue.roundToInt()),
        enabled = enabled,
        valueRange = minValue..maxValue,
        steps = steps,
        onValueChangeFinished = {
            isDragging = false
            val committed = draftValue.roundToInt().coerceIn(valueRange)
            draftValue = committed.toFloat()
            onPreviewUpdate(draftValue)
            onPreviewFinish()
            if (committed != confirmedValue) onCommit(committed)
        },
    )
}

@Composable
private fun PercentSliderPreference(
    icon: ImageVector,
    confirmedValue: Int,
    isUpdating: Boolean,
    enabled: Boolean,
    title: String,
    summary: String,
    valueRange: IntRange,
    coerce: (Int) -> Int,
    onCommit: (Int) -> Unit,
) {
    var draftValue by rememberSaveable { mutableFloatStateOf(confirmedValue.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    LaunchedEffect(confirmedValue, isUpdating, enabled) {
        if (!isDragging && !isUpdating) draftValue = confirmedValue.toFloat()
    }
    val minDp = valueRange.first
    val maxDp = valueRange.last
    SliderPreference(
        value = draftValue,
        onValueChange = { value ->
            isDragging = true
            draftValue = coerce(value.roundToInt()).toFloat()
        },
        title = title,
        summary = summary,
        startAction = { SettingIcon(icon, enabled) },
        valueText = stringResource(R.string.percent_value, draftValue.roundToInt()),
        enabled = enabled,
        valueRange = minDp.toFloat()..maxDp.toFloat(),
        steps = (maxDp - minDp - 1).coerceAtLeast(0),
        onValueChangeFinished = {
            isDragging = false
            val committed = coerce(draftValue.roundToInt())
            draftValue = committed.toFloat()
            if (committed != confirmedValue) onCommit(committed)
        },
    )
}

@Composable
private fun SettingIcon(imageVector: ImageVector, enabled: Boolean = true) {
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        modifier = Modifier.padding(end = 6.dp).size(24.dp),
        tint = if (enabled) MiuixTheme.colorScheme.onBackground else MiuixTheme.colorScheme.disabledOnSecondaryVariant,
    )
}
