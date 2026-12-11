package com.pixdroid.app

import android.app.Application
import com.pixdroid.app.core.AppContainer

class PixdroidApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
