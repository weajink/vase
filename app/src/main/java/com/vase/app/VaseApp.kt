package com.vase.app

import android.app.Application
import com.vase.app.data.Reminders
import com.vase.app.data.Store
import com.vase.app.data.Timers

class VaseApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Timers.init(this)
        Reminders.createChannel(this)
        Reminders.rescheduleAll(this)
    }
}
