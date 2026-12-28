package com.pasa.pm

import android.app.Application
import com.pasa.pm.data.AppDatabase
import com.pasa.pm.data.PmRepository
import com.pasa.pm.data.SettingsStore

class PasaPmApp : Application() {
    lateinit var repository: PmRepository
        private set
    lateinit var settings: SettingsStore
        private set

    override fun onCreate() {
        super.onCreate()
        repository = PmRepository(AppDatabase.create(this).pmDao())
        settings = SettingsStore(this)
    }
}
