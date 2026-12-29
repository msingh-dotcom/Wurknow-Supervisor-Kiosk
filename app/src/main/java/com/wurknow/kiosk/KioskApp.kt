package com.wurknow.kiosk

import android.app.Application
import com.wurknow.kiosk.data.KioskRepository
import com.wurknow.kiosk.data.SessionStore
import com.wurknow.kiosk.data.db.KioskDatabase
import com.wurknow.kiosk.data.net.ApiFactory
import com.wurknow.kiosk.sync.SyncWorker

class KioskApp : Application() {
    lateinit var repository: KioskRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val session = SessionStore(this)
        val db = KioskDatabase.create(this, session.databaseKey)
        repository = KioskRepository(db, ApiFactory.create(session), session)
        SyncWorker.schedulePeriodic(this)
        SyncWorker.syncSoon(this)
    }
}
