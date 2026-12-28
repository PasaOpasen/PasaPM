package com.pasa.pm

import android.app.Application
import com.pasa.pm.data.AppDatabase
import com.pasa.pm.data.AutoBackupStore
import com.pasa.pm.data.PmRepository
import com.pasa.pm.data.SettingsStore

class PasaPmApp : Application() {
    lateinit var repository: PmRepository
        private set
    lateinit var settings: SettingsStore
        private set

    override fun onCreate() {
        super.onCreate()
        val db = AppDatabase.create(this)
        repository = PmRepository(
            dao = db.pmDao(),
            autoBackup = AutoBackupStore(filesDir),
            checkpoint = {
                db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()
            },
        )
        settings = SettingsStore(this)
    }
}
