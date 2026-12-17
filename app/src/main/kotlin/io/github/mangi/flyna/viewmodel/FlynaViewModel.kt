package io.github.mangi.flyna.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.mangi.flyna.apps.SelectableEntry
import io.github.mangi.flyna.apps.SidebarCatalogState
import io.github.mangi.flyna.apps.ToolIconOverrides
import io.github.mangi.flyna.config.OutsideTapCloseMode
import io.github.mangi.flyna.config.PinnedTarget
import io.github.mangi.flyna.data.SettingsBackupCodec
import io.github.mangi.flyna.di.AppContainer
import io.github.mangi.flyna.framework.FrameworkConnectionState
import io.github.mangi.flyna.framework.FrameworkConnectionStatus
import io.github.mangi.flyna.ui.theme.ThemeConfig
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal enum class BackupOutcome {
    ExportedAll,
    ExportedAppearanceOnly,
    ExportFailed,
    ImportedAll,
    ImportedAppearanceOnly,
    ImportInvalid,
    ImportFailed,
}

internal class FlynaViewModel(private val container: AppContainer) : ViewModel() {
    private val appContext: Context = container.applicationContext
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

    private val mutableBackupEvents = MutableSharedFlow<BackupOutcome>(extraBufferCapacity = 1)
    val backupEvents: SharedFlow<BackupOutcome> = mutableBackupEvents.asSharedFlow()

    fun setModuleEnabled(enabled: Boolean) = frameworkRepository.setModuleEnabled(enabled)

    fun setCornerSides(leftEnabled: Boolean, rightEnabled: Boolean) =
        frameworkRepository.setCornerSides(leftEnabled, rightEnabled)

    fun setCornerTriggerRangeDp(rangeDp: Int) = frameworkRepository.setCornerTriggerRangeDp(rangeDp)

    fun setTriggerShape(shape: io.github.mangi.flyna.config.TriggerShape) =
        frameworkRepository.setTriggerShape(shape)

    fun setTriggerHorizontalDp(horizontalDp: Int) = frameworkRepository.setTriggerHorizontalDp(horizontalDp)

    fun setTriggerVerticalDp(verticalDp: Int) = frameworkRepository.setTriggerVerticalDp(verticalDp)

    fun setPanelScalePercent(percent: Int) = frameworkRepository.setPanelScalePercent(percent)

    fun setRadialRadiusPercent(percent: Int) = frameworkRepository.setRadialRadiusPercent(percent)

    fun setOutsideTapCloseMode(mode: OutsideTapCloseMode) =
        frameworkRepository.setOutsideTapCloseMode(mode)

    fun setHandleSwipeUpToMiniEnabled(enabled: Boolean) =
        frameworkRepository.setHandleSwipeUpToMiniEnabled(enabled)

    fun setPauseInLandscape(enabled: Boolean) = frameworkRepository.setPauseInLandscape(enabled)

    fun setPauseInGameMode(enabled: Boolean) = frameworkRepository.setPauseInGameMode(enabled)

    fun setRadialMoreSlotHidden(hidden: Boolean) =
        frameworkRepository.setRadialMoreSlotHidden(hidden)

    fun setToolIconOverride(alias: String, encoded: String?) =
        frameworkRepository.setToolIconOverride(alias, encoded)

    fun setPinnedTargets(targets: List<PinnedTarget>) = frameworkRepository.setPinnedTargets(targets)

    fun requestMissingScopes() = frameworkRepository.requestMissingScopes()

    fun refreshSidebarCatalog(force: Boolean = true) = sidebarRepository.refresh(force = force)

    fun cancelSidebarCatalog() = sidebarRepository.cancel()

    fun updateThemeConfig(config: ThemeConfig) = appearancePreferences.updateThemeConfig(config)

    fun setNavRailExpanded(expanded: Boolean) = appearancePreferences.setNavRailExpanded(expanded)

    fun exportBackup(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val currentFramework = frameworkState.value
            val moduleSettings =
                if (currentFramework.status == FrameworkConnectionStatus.Connected) {
                    currentFramework.settings
                } else {
                    null
                }
            val payload = SettingsBackupCodec.encode(
                themeConfig = themeConfig.value,
                moduleSettings = moduleSettings,
            )
            val outcome = try {
                val stream = appContext.contentResolver.openOutputStream(uri, "wt")
                    ?: throw IOException("Unable to open output stream")
                stream.use { output ->
                    output.write(payload.toByteArray(Charsets.UTF_8))
                }
                if (moduleSettings != null) BackupOutcome.ExportedAll else BackupOutcome.ExportedAppearanceOnly
            } catch (_: IOException) {
                BackupOutcome.ExportFailed
            } catch (_: SecurityException) {
                BackupOutcome.ExportFailed
            } catch (_: RuntimeException) {
                BackupOutcome.ExportFailed
            }
            mutableBackupEvents.tryEmit(outcome)
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = try {
                val stream = appContext.contentResolver.openInputStream(uri)
                    ?: throw IOException("Unable to open input stream")
                stream.use { input ->
                    val buffer = ByteArray(MAX_READ_BYTES + 1)
                    var total = 0
                    while (total < buffer.size) {
                        val read = input.read(buffer, total, buffer.size - total)
                        if (read <= 0) break
                        total += read
                    }
                    if (total > MAX_READ_BYTES) {
                        mutableBackupEvents.tryEmit(BackupOutcome.ImportInvalid)
                        return@launch
                    }
                    String(buffer, 0, total, Charsets.UTF_8)
                }
            } catch (_: IOException) {
                mutableBackupEvents.tryEmit(BackupOutcome.ImportFailed)
                return@launch
            } catch (_: SecurityException) {
                mutableBackupEvents.tryEmit(BackupOutcome.ImportFailed)
                return@launch
            } catch (_: RuntimeException) {
                mutableBackupEvents.tryEmit(BackupOutcome.ImportFailed)
                return@launch
            }
            val decoded = SettingsBackupCodec.decode(raw)
            if (decoded == null) {
                mutableBackupEvents.tryEmit(BackupOutcome.ImportInvalid)
                return@launch
            }
            appearancePreferences.updateThemeConfig(decoded.themeConfig)
            val moduleSettings = decoded.moduleSettings
            val canWriteModule = frameworkState.value.canChangeSettings
            val outcome = if (moduleSettings != null && canWriteModule) {
                frameworkRepository.restoreSettings(moduleSettings)
                BackupOutcome.ImportedAll
            } else {
                BackupOutcome.ImportedAppearanceOnly
            }
            mutableBackupEvents.tryEmit(outcome)
        }
    }

    companion object {
        private const val MAX_READ_BYTES = 512 * 1024

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    FlynaViewModel(container) as T
            }
    }
}
