package com.example

import android.app.Application
import com.example.core.di.AppContainer
import org.maplibre.android.MapLibre

class JavigationApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        container = AppContainer(this)
    }
}
