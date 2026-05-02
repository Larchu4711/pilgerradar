package com.pilgerradar

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class PilgerRadarApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // Globale Initialisierungen hier
    }
}
