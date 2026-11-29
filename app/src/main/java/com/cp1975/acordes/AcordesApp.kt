package com.cp1975.acordes

import android.app.Application
import com.cp1975.acordes.data.AppDatabase

class AcordesApp : Application() {
    val db: AppDatabase by lazy { AppDatabase.build(this) }

    override fun onCreate() {
        super.onCreate()
        com.cp1975.acordes.ui.CrashLog.install(this)
    }
}
