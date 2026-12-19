package org.vpndetour.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelSettingTest {
    private val control = "custom(org.vpndetour.app/.PanelControl)"
    private val system = FakePanelSystem()
    private val store = FakePanelStore()
    private val results = mutableListOf<AddingResult>()
    private val setting = PanelSetting(system, store, "org.vpndetour.app", "org.vpndetour.app.PanelControl").apply {
        listener = { results += it }
    }

    private fun switchOn() = setting.switchOn()

    @Test
    fun `S4 on 13 and newer switching on enables the control, then asks the system to add it`() {
        system.sdk = 33
        switchOn()
        assertTrue(system.enabled)
        assertEquals(listOf("enable", "request"), system.calls)
    }

    @Test
    fun `S4 on 13 and newer a running request is no waiting adding`() {
        system.permitted = false
        switchOn()
        system.sdk = 33
        setting.resumeWaiting()
        assertFalse(setting.waits)
    }

    @Test
    fun `S4 on 13 and newer the setting is stored as on only when the request ends`() {
        system.sdk = 34
        switchOn()
        assertFalse(store.panelOn)
        assertTrue(setting.adding)
        system.requests.single()(true)
        assertTrue(store.panelOn)
        assertFalse(setting.adding)
        assertEquals(listOf(AddingResult.ADDED), results)
    }

    @Test
    fun `S4 on 13 and newer a request ending otherwise disables the control and leaves the setting off`() {
        system.sdk = 37
        switchOn()
        system.requests.single()(false)
        assertFalse(system.enabled)
        assertFalse(store.panelOn)
        assertEquals(listOf(AddingResult.NOT_ADDED), results)
    }

    @Test
    fun `S4 on 13 and newer a second switch-on while a request runs asks nothing more`() {
        system.sdk = 33
        switchOn()
        switchOn()
        assertEquals(1, system.requests.size)
    }

    @Test
    fun `S4 on 9 to 12L with the grant the control is enabled and written at the end of the tile list`() {
        system.tiles = "wifi,bt"
        switchOn()
        assertTrue(system.enabled)
        assertEquals("wifi,bt,$control", system.tiles)
        assertTrue(store.panelOn)
        assertEquals(listOf(AddingResult.ADDED), results)
    }

    @Test
    fun `S4 on 9 to 12L a list already holding the control is not written`() {
        system.tiles = "wifi,custom(org.vpndetour.app/org.vpndetour.app.PanelControl),bt"
        switchOn()
        assertEquals(0, system.writes)
        assertTrue(store.panelOn)
    }

    @Test
    fun `S4 on 9 to 12L a list holding no value gets the default tiles first`() {
        system.tiles = null
        system.defaults = "wifi,cell"
        switchOn()
        assertEquals("wifi,cell,$control", system.tiles)
        assertTrue(store.panelOn)
    }

    @Test
    fun `S4 on 9 to 12L with no default tiles nothing is written and the setting is off`() {
        system.tiles = null
        system.defaults = null
        switchOn()
        assertEquals(0, system.writes)
        assertFalse(system.enabled)
        assertFalse(store.panelOn)
        assertEquals(listOf(AddingResult.NOT_ADDED), results)
    }

    @Test
    fun `S4 on 9 to 12L a failed write disables the control and leaves the setting off`() {
        system.tiles = "wifi"
        system.writeFails = true
        switchOn()
        assertFalse(system.enabled)
        assertFalse(store.panelOn)
        assertEquals(listOf(AddingResult.NOT_ADDED), results)
    }

    @Test
    fun `S4 on 9 to 12L a failed read writes nothing and leaves the setting off`() {
        system.readFails = true
        switchOn()
        assertEquals(0, system.writes)
        assertFalse(store.panelOn)
    }

    @Test
    fun `S4 on 9 to 12L without the grant the setting is on, the control stays disabled and the adding waits`() {
        system.permitted = false
        switchOn()
        assertTrue(store.panelOn)
        assertFalse(system.enabled)
        assertTrue(setting.waits)
        assertEquals(0, system.writes)
        assertEquals(listOf(AddingResult.WAITING), results)
    }

    @Test
    fun `S4 the waiting adding runs once the grant is present`() {
        system.permitted = false
        system.tiles = "wifi"
        switchOn()
        assertFalse(setting.resumeWaiting())
        system.permitted = true
        assertTrue(setting.resumeWaiting())
        assertEquals("wifi,$control", system.tiles)
        assertFalse(setting.waits)
        assertEquals(AddingResult.ADDED, results.last())
    }

    @Test
    fun `S4 the waiting adding runs as on 13 and newer once Android 13 or newer is running`() {
        system.permitted = false
        switchOn()
        system.sdk = 33
        assertTrue(setting.resumeWaiting())
        assertEquals(1, system.requests.size)
    }

    @Test
    fun `S4 nothing waits while no adding waits`() {
        assertFalse(setting.resumeWaiting())
        assertTrue(results.isEmpty())
    }

    @Test
    fun `S4 a process start with the setting off disables the control`() {
        system.enabled = true
        setting.onProcessStart()
        assertFalse(system.enabled)
    }

    @Test
    fun `S4 a process start on 9 to 12L with the grant runs the waiting adding`() {
        system.permitted = false
        system.tiles = "wifi"
        switchOn()
        system.permitted = true
        setting.onProcessStart()
        assertEquals("wifi,$control", system.tiles)
        assertFalse(setting.waits)
    }

    @Test
    fun `S4 a process start on 13 and newer asks nothing`() {
        system.permitted = false
        switchOn()
        system.sdk = 33
        setting.onProcessStart()
        assertTrue(system.requests.isEmpty())
        assertTrue(setting.waits)
    }

    @Test
    fun `S4 a process start with the setting on leaves the control enabled`() {
        system.tiles = "wifi"
        switchOn()
        setting.onProcessStart()
        assertTrue(system.enabled)
    }

    @Test
    fun `S4 on 9 to 13 with the grant withdrawing takes the control out of the list, then disables it`() {
        for (sdk in listOf(28, 32, 33)) {
            system.sdk = sdk
            system.enabled = true
            store.panelOn = true
            system.tiles = "wifi,$control,bt"
            setting.switchOff()
            assertEquals("wifi,bt", system.tiles)
            assertFalse(system.enabled)
            assertFalse(store.panelOn)
            assertEquals(listOf("write", "disable"), system.calls.takeLast(2))
        }
    }

    @Test
    fun `S4 withdrawing disables the control whether or not the write succeeds`() {
        store.panelOn = true
        system.enabled = true
        system.tiles = "wifi,$control"
        system.writeFails = true
        setting.switchOff()
        assertFalse(system.enabled)
    }

    @Test
    fun `S4 on 9 to 13 without the grant withdrawing disables the control`() {
        store.panelOn = true
        system.enabled = true
        system.permitted = false
        system.tiles = "wifi,$control"
        setting.switchOff()
        assertEquals("wifi,$control", system.tiles)
        assertFalse(system.enabled)
    }

    @Test
    fun `S4 on 14 and newer withdrawing disables the control and leaves the list alone`() {
        system.sdk = 34
        store.panelOn = true
        system.enabled = true
        system.tiles = "wifi,$control"
        setting.switchOff()
        assertEquals(0, system.writes)
        assertFalse(system.enabled)
    }

    @Test
    fun `S4 switching off ends a waiting adding`() {
        system.permitted = false
        switchOn()
        setting.switchOff()
        assertFalse(setting.waits)
        assertFalse(store.panelOn)
        system.permitted = true
        assertFalse(setting.resumeWaiting())
    }

    @Test
    fun `S4 switching off and on again runs the adding again`() {
        system.sdk = 33
        switchOn()
        system.requests.single()(true)
        setting.switchOff()
        switchOn()
        assertEquals(2, system.requests.size)
    }

    @Test
    fun `S4 a list with no control is not written on withdrawing`() {
        store.panelOn = true
        system.tiles = "wifi"
        setting.switchOff()
        assertEquals(0, system.writes)
    }

    @Test
    fun `S4 switching off while a request runs keeps the setting off and the control disabled when the request ends`() {
        system.sdk = 33
        switchOn()
        setting.switchOff()
        assertFalse(setting.adding)
        system.requests.single()(true)
        assertFalse(store.panelOn)
        assertFalse(system.enabled)
        assertTrue(results.isEmpty())
    }
}
