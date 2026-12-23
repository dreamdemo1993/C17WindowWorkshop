package com.c17.window.workshop

import android.app.Application
import com.c17.window.workshop.di.AppContainer

class WorkshopApplication : Application() {
    internal lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this).also { it.start() }
    }
}
