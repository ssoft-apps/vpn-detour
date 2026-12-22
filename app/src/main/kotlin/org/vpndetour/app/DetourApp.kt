package org.vpndetour.app

import android.app.Application

class DetourApp : Application() {
    lateinit var panelSetting: PanelSetting
        internal set

    override fun onCreate() {
        super.onCreate()
        panelSetting = PanelSetting(AndroidPanelSystem(this), PreferenceStore(this), packageName, PanelControl::class.java.name)
        panelSetting.onProcessStart()
        createChannels(this)
    }
}
