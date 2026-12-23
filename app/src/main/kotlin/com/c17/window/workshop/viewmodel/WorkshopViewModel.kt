package com.c17.window.workshop.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.c17.window.workshop.apps.SelectableEntry
import com.c17.window.workshop.apps.SidebarCatalogState
import com.c17.window.workshop.apps.ToolIconOverrides
import com.c17.window.workshop.config.OutsideTapCloseMode
import com.c17.window.workshop.config.PinnedTarget
import com.c17.window.workshop.di.AppContainer
import com.c17.window.workshop.framework.FrameworkConnectionState
import com.c17.window.workshop.ui.theme.ThemeConfig
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

internal class WorkshopViewModel(private val container: AppContainer) : ViewModel() {
    private val frameworkRepository = container.frameworkConnectionRepository
    private val appRepository = container.launcherAppRepository
    private val sidebarRepository = container.sidebarEntryRepository
    private val appearancePreferences = container.appearancePreferences

    val frameworkState: StateFlow<FrameworkConnectionState> = frameworkRepository.state
    val themeConfig: StateFlow<ThemeConfig> = appearancePreferences.themeConfig
    val navRailExpanded: StateFlow<Boolean> = appearancePreferences.navRailExpanded
    val apps: StateFlow<List<SelectableEntry>> = appRepository.apps
    // 目录条目图标按用户选择的工具图标覆盖替换，UI 各页共享同一份结果。
    private var lastOverrideKey: Map<String, String>? = null
    private var lastOverrideIcons: Map<String, android.graphics.Bitmap> = emptyMap()
    val sidebarCatalog: StateFlow<SidebarCatalogState> =
        combine(sidebarRepository.state, frameworkRepository.state) { catalog, framework ->
            val overrides = framework.settings.toolIconOverrides
            if (overrides.isEmpty() || catalog.entries.isEmpty()) {
                catalog
            } else {
                if (lastOverrideKey != overrides) {
                    lastOverrideKey = overrides
                    lastOverrideIcons = overrides.mapNotNull { (alias, encoded) ->
                        ToolIconOverrides.decode(encoded)?.let { alias to it }
                    }.toMap()
                }
                catalog.copy(
                    entries = catalog.entries.map { entry ->
                        val icon = ToolIconOverrides.toolAlias(entry.target)?.let(lastOverrideIcons::get)
                        if (icon == null) entry else entry.copy(icon = icon)
                    },
                )
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, sidebarRepository.state.value)

    fun setModuleEnabled(enabled: Boolean) = frameworkRepository.setModuleEnabled(enabled)

    fun setCornerSides(leftEnabled: Boolean, rightEnabled: Boolean) =
        frameworkRepository.setCornerSides(leftEnabled, rightEnabled)

    fun setCornerTriggerRangeDp(rangeDp: Int) = frameworkRepository.setCornerTriggerRangeDp(rangeDp)

    fun setTriggerShape(shape: com.c17.window.workshop.config.TriggerShape) =
        frameworkRepository.setTriggerShape(shape)

    fun setTriggerHorizontalDp(horizontalDp: Int) = frameworkRepository.setTriggerHorizontalDp(horizontalDp)

    fun setTriggerVerticalDp(verticalDp: Int) = frameworkRepository.setTriggerVerticalDp(verticalDp)

    fun setRadialRadiusPercent(percent: Int) = frameworkRepository.setRadialRadiusPercent(percent)

    fun setOutsideTapCloseMode(mode: OutsideTapCloseMode) =
        frameworkRepository.setOutsideTapCloseMode(mode)

    fun setHandleSwipeUpToMiniEnabled(enabled: Boolean) =
        frameworkRepository.setHandleSwipeUpToMiniEnabled(enabled)

    fun setPauseInLandscape(enabled: Boolean) = frameworkRepository.setPauseInLandscape(enabled)

    fun setPauseInGameMode(enabled: Boolean) = frameworkRepository.setPauseInGameMode(enabled)

    fun setToolIconOverride(alias: String, encoded: String?) =
        frameworkRepository.setToolIconOverride(alias, encoded)

    fun setPinnedTargets(targets: List<PinnedTarget>) = frameworkRepository.setPinnedTargets(targets)

    fun requestMissingScopes() = frameworkRepository.requestMissingScopes()

    fun refreshSidebarCatalog(force: Boolean = true) = sidebarRepository.refresh(force = force)

    fun cancelSidebarCatalog() = sidebarRepository.cancel()

    fun updateThemeConfig(config: ThemeConfig) = appearancePreferences.updateThemeConfig(config)

    fun setNavRailExpanded(expanded: Boolean) = appearancePreferences.setNavRailExpanded(expanded)

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    WorkshopViewModel(container) as T
            }
    }
}
