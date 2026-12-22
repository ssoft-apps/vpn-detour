package org.vpndetour.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupTest {
    private val system = FakeSetupSystem()
    private val store = FakeSetupStore()
    private val ends = mutableListOf<SetupFailure?>()
    private val setup = Setup(system, store) { ends += it }

    private fun startedWithEverythingOn() {
        system.on += DebugSetting.entries
        setup.start()
    }

    private fun paired() {
        startedWithEverythingOn()
        setup.windowOpen = true
        setup.takeCode(CODE)
    }

    @Test
    fun `S8 the current step is the first one that is not done`() {
        setup.start()
        assertEquals(SetupStep.DEVELOPER_MODE, setup.step())
        system.on += DebugSetting.DEVELOPER_MODE
        assertEquals(SetupStep.WIRELESS_DEBUGGING, setup.step())
        system.on += DebugSetting.WIRELESS_DEBUGGING
        assertEquals(SetupStep.PAIRING_WINDOW, setup.step())
        setup.windowOpen = true
        assertEquals(SetupStep.CODE, setup.step())
        setup.windowOpen = false
        assertEquals(SetupStep.PAIRING_WINDOW, setup.step())
        system.on -= DebugSetting.DEVELOPER_MODE
        assertEquals(SetupStep.DEVELOPER_MODE, setup.step())
    }

    @Test
    fun `S8 the code is taken only in the last step`() {
        startedWithEverythingOn()
        assertNull(setup.takeCode(CODE))
        setup.windowOpen = true
        assertEquals(CODE, setup.takeCode(CODE))
        assertEquals(SetupStep.FINISHING, setup.step())
        assertNull(setup.takeCode(CODE))
    }

    @Test
    fun `S8 when the pairing fails the steps go on`() {
        paired()
        setup.onAttempt(PairingResult.REFUSED)
        assertTrue(setup.running)
        assertTrue(setup.codeRefused)
        assertEquals(SetupStep.CODE, setup.step())
        assertEquals(CODE, setup.takeCode(CODE))
        assertFalse(setup.codeRefused)
    }

    @Test
    fun `S8 the setup succeeds as soon as the permission is granted, whoever granted it`() {
        setup.start()
        system.permitted = true
        setup.check()
        assertFalse(setup.running)
        assertEquals(listOf(null), ends)
        assertNull(store.setupFailure)
    }

    @Test
    fun `S8 success switches off only what was off before`() {
        system.on += DebugSetting.USB_DEBUGGING
        setup.start()
        system.on += DebugSetting.entries
        system.permitted = true
        setup.check()
        assertEquals(setOf(DebugSetting.USB_DEBUGGING), system.on)
        assertEquals(emptySet<DebugSetting>(), store.offBefore)
        assertEquals(emptyList<DebugSetting>(), setup.leftOn())
    }

    @Test
    fun `S8 a setup remembers what is off in addition to what it still remembers`() {
        setup.start()
        system.on += DebugSetting.DEVELOPER_MODE
        setup.cancel()
        setup.start()
        system.on += DebugSetting.entries
        system.permitted = true
        setup.check()
        assertEquals(emptySet<DebugSetting>(), system.on)
    }

    @Test
    fun `S8 the setup does not start without what it needs, and remembers nothing`() {
        val obstacles = mapOf<SetupFailure, (Boolean) -> Unit>(
            SetupFailure.NO_WIFI to { system.wifi = it },
            SetupFailure.NO_LOCAL_NETWORK to { system.localNetwork = it },
            SetupFailure.NO_NOTIFICATION to { system.notification = it },
        )
        for ((failure, allow) in obstacles) {
            allow(false)
            assertFalse(setup.start())
            assertFalse(setup.running)
            assertEquals(failure, store.setupFailure)
            assertEquals(failure, ends.last())
            assertEquals(emptySet<DebugSetting>(), store.offBefore)
            allow(true)
            assertTrue(setup.start())
            assertNull(store.setupFailure)
            allow(false)
            setup.check()
            assertFalse(setup.running)
            assertEquals(failure, store.setupFailure)
            allow(true)
            store.offBefore = emptySet()
        }
    }

    @Test
    fun `S8 the setup fails when the grant fails after the pairing, and leaves the settings as they are`() {
        setup.start()
        system.on += DebugSetting.entries
        setup.windowOpen = true
        setup.takeCode(CODE)
        setup.onAttempt(PairingResult.NOT_GRANTED)
        assertFalse(setup.running)
        assertEquals(SetupFailure.NOT_GRANTED, store.setupFailure)
        assertEquals(DebugSetting.entries.toSet(), system.on)
        assertEquals(DebugSetting.entries, setup.leftOn())
    }

    @Test
    fun `S8 a cancelled setup ends without a reason`() {
        setup.start()
        setup.cancel()
        assertFalse(setup.running)
        assertNull(store.setupFailure)
        assertTrue(ends.isEmpty())
        setup.check()
        setup.onAttempt(PairingResult.NOT_GRANTED)
        setup.fail(SetupFailure.STOPPED)
        assertNull(store.setupFailure)
    }

    @Test
    fun `S8 the reason is gone when the setup is next started`() {
        system.wifi = false
        setup.start()
        system.wifi = true
        setup.start()
        setup.cancel()
        assertNull(store.setupFailure)
    }

    @Test
    fun `S8 a remembered setting that is off is forgotten when the screen shows`() {
        setup.start()
        system.on += DebugSetting.DEVELOPER_MODE
        assertEquals(emptyList<DebugSetting>(), setup.leftOn())
        assertEquals(DebugSetting.entries.toSet(), store.offBefore)
        setup.cancel()
        assertEquals(listOf(DebugSetting.DEVELOPER_MODE), setup.leftOn())
        assertEquals(setOf(DebugSetting.DEVELOPER_MODE), store.offBefore)
        system.on -= DebugSetting.DEVELOPER_MODE
        assertEquals(emptyList<DebugSetting>(), setup.leftOn())
        system.on += DebugSetting.DEVELOPER_MODE
        assertEquals(emptyList<DebugSetting>(), setup.leftOn())
    }

    @Test
    fun `S8 a setting that does not switch off stays remembered`() {
        setup.start()
        system.on += DebugSetting.entries
        system.stuck += DebugSetting.DEVELOPER_MODE
        system.permitted = true
        setup.check()
        assertEquals(listOf(DebugSetting.DEVELOPER_MODE), setup.leftOn())
    }

    @Test
    fun `S8 anything but six digits is a failed pairing`() {
        startedWithEverythingOn()
        setup.windowOpen = true
        for (entered in listOf("", "12345", "1234567", "12345a", "123456a")) {
            assertNull(setup.takeCode(entered))
            assertTrue(setup.codeRefused)
            assertEquals(SetupStep.CODE, setup.step())
        }
        assertEquals(CODE, setup.takeCode(" 123 456 "))
        assertFalse(setup.codeRefused)
    }

    @Test
    fun `digits of any script make the code`() {
        startedWithEverythingOn()
        setup.windowOpen = true
        assertEquals(CODE, setup.takeCode("\u0661\u0662\u0663\u0664\u0665\u0666"))
    }

    private companion object {
        const val CODE = "123456"
    }
}
