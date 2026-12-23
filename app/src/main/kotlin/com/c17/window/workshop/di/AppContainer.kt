package com.c17.window.workshop.di

import android.content.Context
import com.c17.window.workshop.apps.LauncherAppRepository
import com.c17.window.workshop.apps.SidebarEntryRepository
import com.c17.window.workshop.data.AppearancePreferences
import com.c17.window.workshop.framework.FrameworkConnectionRepository

internal class AppContainer(context: Context) {
    val applicationContext: Context = context.applicationContext
    val frameworkConnectionRepository = FrameworkConnectionRepository(applicationContext)
    val launcherAppRepository = LauncherAppRepository(applicationContext)
    val sidebarEntryRepository = SidebarEntryRepository(applicationContext)
    val appearancePreferences = AppearancePreferences(applicationContext)

    fun start() {
        frameworkConnectionRepository.start()
        launcherAppRepository.refresh()
    }
}
