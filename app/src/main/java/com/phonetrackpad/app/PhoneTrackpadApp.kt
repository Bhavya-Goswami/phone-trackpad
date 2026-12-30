package com.phonetrackpad.app

import android.app.Application
import com.phonetrackpad.app.data.SettingsRepository
import com.phonetrackpad.app.haptics.AppHaptics

class PhoneTrackpadApp : Application() {
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var haptics: AppHaptics
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        haptics = AppHaptics(this)
    }
}
