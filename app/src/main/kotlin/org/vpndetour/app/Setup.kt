package org.vpndetour.app

enum class SetupStep { DEVELOPER_MODE, WIRELESS_DEBUGGING, PAIRING_WINDOW, CODE, FINISHING }

enum class SetupFailure { NO_WIFI, NO_LOCAL_NETWORK, NO_NOTIFICATION, STOPPED, NOT_GRANTED }

enum class DebugSetting { DEVELOPER_MODE, USB_DEBUGGING, WIRELESS_DEBUGGING }

enum class PairingResult { REFUSED, NOT_GRANTED, GRANTED }

interface SetupSystem {
    fun permitted(): Boolean
    fun onWifi(): Boolean
    fun localNetworkAllowed(): Boolean
    fun notificationShown(): Boolean
    fun isOn(setting: DebugSetting): Boolean
    fun switchOff(setting: DebugSetting)
}

interface SetupStore {
    var offBefore: Set<DebugSetting>
    var setupFailure: SetupFailure?
}

/** [onEnd] receives null when the setup succeeded, and is not called when the setup is cancelled. */
class Setup(
    private val system: SetupSystem,
    private val store: SetupStore,
    private val onEnd: (SetupFailure?) -> Unit,
) {
    var listener: (() -> Unit)? = null

    var running = false
        private set

    var codeRefused = false
        private set

    var windowOpen = false

    private var finishing = false

    val failure: SetupFailure? get() = store.setupFailure

    fun start(): Boolean {
        if (running) return true
        store.setupFailure = null
        windowOpen = false
        codeRefused = false
        finishing = false
        running = true
        obstacle()?.let {
            fail(it)
            return false
        }
        store.offBefore += DebugSetting.entries.filterNot(system::isOn)
        listener?.invoke()
        return true
    }

    fun cancel() {
        running = false
        listener?.invoke()
    }

    fun fail(failure: SetupFailure) {
        if (!running) return
        store.setupFailure = failure
        end(failure)
    }

    fun check() {
        if (!running) return
        if (system.permitted()) {
            store.offBefore.filter(system::isOn).forEach(system::switchOff)
            forgetWhatIsOff()
            end(null)
        } else {
            obstacle()?.let(::fail)
        }
    }

    fun step() = when {
        finishing -> SetupStep.FINISHING
        !system.isOn(DebugSetting.DEVELOPER_MODE) -> SetupStep.DEVELOPER_MODE
        !system.isOn(DebugSetting.WIRELESS_DEBUGGING) -> SetupStep.WIRELESS_DEBUGGING
        !windowOpen -> SetupStep.PAIRING_WINDOW
        else -> SetupStep.CODE
    }

    /** The code to pair with, or null when [entered] is not one or no code is awaited. */
    fun takeCode(entered: String): String? {
        if (!running || step() != SetupStep.CODE) return null
        val digits = entered.filterNot(Char::isWhitespace).map(Char::digitToIntOrNull)
        codeRefused = digits.size != CODE_LENGTH || null in digits
        if (codeRefused) return null
        finishing = true
        return digits.joinToString("")
    }

    fun onAttempt(result: PairingResult) {
        check()
        if (!running) return
        when (result) {
            PairingResult.REFUSED -> {
                finishing = false
                codeRefused = true
            }
            PairingResult.NOT_GRANTED, PairingResult.GRANTED -> fail(SetupFailure.NOT_GRANTED)
        }
    }

    /** Forgets what is off, and returns what was off before the setup and is on now; empty while the setup runs. */
    fun leftOn(): List<DebugSetting> {
        if (running) return emptyList()
        forgetWhatIsOff()
        return store.offBefore.sorted()
    }

    private fun forgetWhatIsOff() {
        val on = store.offBefore.filter(system::isOn).toSet()
        if (on != store.offBefore) store.offBefore = on
    }

    private fun obstacle() = when {
        !system.onWifi() -> SetupFailure.NO_WIFI
        !system.localNetworkAllowed() -> SetupFailure.NO_LOCAL_NETWORK
        !system.notificationShown() -> SetupFailure.NO_NOTIFICATION
        else -> null
    }

    private fun end(failure: SetupFailure?) {
        running = false
        onEnd(failure)
        listener?.invoke()
    }

    private companion object {
        const val CODE_LENGTH = 6
    }
}
