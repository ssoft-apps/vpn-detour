package org.vpndetour.app

import android.app.Application

class DetourApp : Application() {
    lateinit var panelSetting: PanelSetting
        internal set

    lateinit var setup: Setup
        internal set

    override fun onCreate() {
        super.onCreate()
        if (hasSecureSettingsPermission()) GlobalProxy(this, PreferenceStore(this)).onProcessStart()
        panelSetting = PanelSetting(AndroidPanelSystem(this), PreferenceStore(this), packageName, PanelControl::class.java.name)
        panelSetting.onProcessStart()
        createChannels(this)
        if (setupPossible()) createSetupChannel(this)
        setup = Setup(AndroidSetupSystem(this), PreferenceStore(this), ::showSetupEnd)
    }
}
