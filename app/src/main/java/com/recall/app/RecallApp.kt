package com.recall.app

import android.app.Application
import com.recall.app.data.RecallDatabase
import com.recall.app.data.RecallRepository
import com.recall.app.data.SettingsStore
import com.recall.app.notify.Notifier
import com.recall.app.notify.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Manual dependency container: small app, no DI framework needed. */
class RecallApp : Application() {
    lateinit var repository: RecallRepository
        private set
    lateinit var settings: SettingsStore
        private set

    /** Lives as long as the process; used for writes that must not be cancelled by navigation. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        repository = RecallRepository(this, RecallDatabase.build(this))
        settings = SettingsStore(this)
        Notifier.createChannels(this)
        ReminderScheduler.ensurePeriodicWork(this)
        appScope.launch { ReminderScheduler.rearm(this@RecallApp) }
    }
}
