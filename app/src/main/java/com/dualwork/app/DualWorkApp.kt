package com.dualwork.app

import android.app.Application
import com.dualwork.app.admin.PolicyConfigurator
import com.dualwork.app.core.NotificationHelper
import com.dualwork.app.core.ProfileManager
import com.dualwork.app.data.DualWorkPrefs

class DualWorkApp : Application() {

    lateinit var prefs: DualWorkPrefs
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = DualWorkPrefs(this)
        NotificationHelper.createChannels(this)
        if (ProfileManager.isWorkProfileOwner(this)) {
            runCatching {
                PolicyConfigurator.ensureCrossProfileFilters(this)
            }
        }
    }
}
