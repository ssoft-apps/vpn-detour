package org.vpndetour.app

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class PanelControl : TileService() {
    override fun onStartListening() {
        show()
    }

    override fun onClick() {
        if (panelSetting().isOn) {
            router().toggle()
            syncWatch()
        }
        show()
    }

    private fun show() {
        val tile = qsTile ?: return
        tile.state = when (router().state()) {
            RoutingState.ON, RoutingState.WAITING -> Tile.STATE_ACTIVE
            RoutingState.OFF -> Tile.STATE_INACTIVE
            RoutingState.NOT_READY -> Tile.STATE_UNAVAILABLE
        }
        tile.updateTile()
    }
}
