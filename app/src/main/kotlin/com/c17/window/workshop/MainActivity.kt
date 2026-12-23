package com.c17.window.workshop

import android.app.UiModeManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.c17.window.workshop.ui.navigation.WorkshopNavigation
import com.c17.window.workshop.ui.theme.WorkshopTheme
import com.c17.window.workshop.ui.theme.ThemeColorMode
import com.c17.window.workshop.ui.theme.ThemeConfig
import com.c17.window.workshop.viewmodel.WorkshopViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: WorkshopViewModel by viewModels {
        WorkshopViewModel.factory((application as WorkshopApplication).container)
    }

    private var latestThemeConfig: ThemeConfig? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val initialTheme = viewModel.themeConfig.value
        syncNightMode(initialTheme)
        updateEdgeToEdge(initialTheme)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.frameworkState.collect { framework ->
                        if (framework.canChangeSettings &&
                            viewModel.sidebarCatalog.value.status == com.c17.window.workshop.apps.SidebarCatalogStatus.Idle
                        ) {
                            viewModel.refreshSidebarCatalog(force = false)
                        }
                    }
                }
                launch {
                    viewModel.themeConfig.collect { config ->
                        syncNightMode(config)
                        updateEdgeToEdge(config)
                    }
                }
            }
        }

        setContent {
            val state = viewModel.frameworkState.collectAsStateWithLifecycle().value
            val themeConfig = viewModel.themeConfig.collectAsStateWithLifecycle().value
            val navRailExpanded = viewModel.navRailExpanded.collectAsStateWithLifecycle().value
            val apps = viewModel.apps.collectAsStateWithLifecycle().value
            val sidebarCatalog = viewModel.sidebarCatalog.collectAsStateWithLifecycle().value

            WorkshopTheme(themeConfig = themeConfig) {
                WorkshopNavigation(
                    state = state,
                    themeConfig = themeConfig,
                    navRailExpanded = navRailExpanded,
                    apps = apps,
                    sidebarCatalog = sidebarCatalog,
                    onNavRailExpandedChange = viewModel::setNavRailExpanded,
                    onThemeConfigChange = viewModel::updateThemeConfig,
                    onRefreshCatalog = { force -> viewModel.refreshSidebarCatalog(force) },
                    onCancelCatalog = viewModel::cancelSidebarCatalog,
                    onModuleEnabledChange = viewModel::setModuleEnabled,
                    onCornerSidesChange = viewModel::setCornerSides,
                    onCornerTriggerRangeChange = viewModel::setCornerTriggerRangeDp,
                    onTriggerShapeChange = viewModel::setTriggerShape,
                    onTriggerHorizontalChange = viewModel::setTriggerHorizontalDp,
                    onTriggerVerticalChange = viewModel::setTriggerVerticalDp,
                    onRadialRadiusChange = viewModel::setRadialRadiusPercent,
                    onOutsideTapCloseModeChange = viewModel::setOutsideTapCloseMode,
                    onHandleSwipeUpToMiniEnabledChange = viewModel::setHandleSwipeUpToMiniEnabled,
                    onPauseInLandscapeChange = viewModel::setPauseInLandscape,
                    onPauseInGameModeChange = viewModel::setPauseInGameMode,
                    onToolIconOverrideChange = viewModel::setToolIconOverride,
                    onRequestScopes = viewModel::requestMissingScopes,
                    onPinnedTargetsChange = viewModel::setPinnedTargets,
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) latestThemeConfig?.let(::updateEdgeToEdge)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        latestThemeConfig?.let(::updateEdgeToEdge)
    }

    private fun syncNightMode(config: ThemeConfig) {
        val manager = getSystemService(UiModeManager::class.java) ?: return
        val mode = when (config.colorMode) {
            ThemeColorMode.System -> UiModeManager.MODE_NIGHT_AUTO
            ThemeColorMode.Light -> UiModeManager.MODE_NIGHT_NO
            ThemeColorMode.Dark -> UiModeManager.MODE_NIGHT_YES
        }
        if (manager.nightMode != mode) {
            manager.setApplicationNightMode(mode)
        }
    }

    private fun updateEdgeToEdge(config: ThemeConfig) {
        latestThemeConfig = config
        val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val isDark = config.resolveIsDark(systemDark)
        val systemBarStyle = when (config.colorMode) {
            ThemeColorMode.Light -> SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            ThemeColorMode.Dark -> SystemBarStyle.dark(Color.TRANSPARENT)
            ThemeColorMode.System -> SystemBarStyle.auto(
                lightScrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT,
            )
        }
        enableEdgeToEdge(
            statusBarStyle = systemBarStyle,
            navigationBarStyle = systemBarStyle,
        )
        window.isNavigationBarContrastEnforced = false
        enforceSystemBarsAppearance(isDark)
        window.decorView.post {
            enforceSystemBarsAppearance(isDark)
        }
    }

    private fun enforceSystemBarsAppearance(isDark: Boolean) {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
    }
}
