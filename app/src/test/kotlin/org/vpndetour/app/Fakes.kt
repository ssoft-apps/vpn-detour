package org.vpndetour.app

class FakeProxy(var value: String? = null) : SystemProxy {
    override fun read() = value

    override fun write(value: String) {
        this.value = value
    }
}

class FakeStore(
    override var endpoint: Endpoint? = null,
    override var waiting: Boolean = false,
    override var refused: Boolean = false,
) : StateStore

class FakePanelSystem : PanelSystem {
    override var sdk = 32
    var permitted = true
    var enabled = false
    var tiles: String? = ""
    var defaults: String? = null
    var writeFails = false
    var readFails = false
    var writes = 0
    val calls = mutableListOf<String>()
    val requests = mutableListOf<(Boolean) -> Unit>()

    override fun permitted() = permitted

    override fun setControlEnabled(enabled: Boolean) {
        calls += if (enabled) "enable" else "disable"
        this.enabled = enabled
    }

    override fun readTiles() = if (readFails) Result.failure(SecurityException("read failed")) else Result.success(tiles)

    override fun writeTiles(value: String): Boolean {
        calls += "write"
        writes++
        if (writeFails) return false
        tiles = value
        return true
    }

    override fun defaultTiles() = defaults

    override fun requestAdd(done: (Boolean) -> Unit) {
        calls += "request"
        requests += done
    }
}

class FakePanelStore(
    override var panelOn: Boolean = false,
    override var addingWaits: Boolean = false,
) : PanelStore

class FakeSetupSystem : SetupSystem {
    var permitted = false
    var wifi = true
    var localNetwork = true
    var notification = true
    val on = mutableSetOf<DebugSetting>()
    val stuck = mutableSetOf<DebugSetting>()

    override fun permitted() = permitted

    override fun onWifi() = wifi

    override fun localNetworkAllowed() = localNetwork

    override fun notificationShown() = notification

    override fun isOn(setting: DebugSetting) = setting in on

    override fun switchOff(setting: DebugSetting) {
        if (setting !in stuck) on -= setting
    }
}

class FakeSetupStore(
    override var offBefore: Set<DebugSetting> = emptySet(),
    override var setupFailure: SetupFailure? = null,
) : SetupStore
