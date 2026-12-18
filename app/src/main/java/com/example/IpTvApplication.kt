package com.example

import android.app.Application
import com.example.crash.CrashLogger
import com.example.data.local.IpTvDatabase
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.IpTvRepository

class IpTvApplication : Application() {

    lateinit var database: IpTvDatabase
        private set

    lateinit var settingsDataStore: SettingsDataStore
        private set

    lateinit var repository: IpTvRepository
        private set

    override fun onCreate() {
        super.onCreate()
        CrashLogger.init(this)
        database = IpTvDatabase.getInstance(this)
        settingsDataStore = SettingsDataStore(this)
        repository = IpTvRepository(this, database.ipTvDao(), database)
    }
}
