package org.vpndetour.app

interface PanelSystem {
    val sdk: Int
    fun permitted(): Boolean
    fun setControlEnabled(enabled: Boolean)

    /** Holds null where the panel's tile list holds no value. */
    fun readTiles(): Result<String?>
    fun writeTiles(value: String): Boolean
    fun defaultTiles(): String?
    fun requestAdd(done: (Boolean) -> Unit)
}

interface PanelStore {
    var panelOn: Boolean
    var addingWaits: Boolean
}

enum class AddingResult { ADDED, NOT_ADDED, WAITING }

class PanelSetting(
    private val system: PanelSystem,
    private val store: PanelStore,
    packageName: String,
    className: String,
) {
    private val shortEntry = "custom($packageName/${className.removePrefix(packageName)})"
    private val longEntry = "custom($packageName/$className)"

    var listener: ((AddingResult) -> Unit)? = null

    var adding = false
        private set

    private var request = 0

    val isOn: Boolean get() = store.panelOn

    val waits: Boolean get() = store.panelOn && store.addingWaits && !adding

    fun switchOn() {
        store.addingWaits = false
        add()
    }

    fun switchOff() {
        request++
        adding = false
        store.panelOn = false
        store.addingWaits = false
        if (system.sdk <= ANDROID_13 && system.permitted()) {
            system.readTiles().getOrNull()?.let { tiles ->
                val entries = tiles.split(',')
                if (entries.any(::isControl)) system.writeTiles(entries.filterNot(::isControl).joinToString(","))
            }
        }
        system.setControlEnabled(false)
    }

    fun resumeWaiting(): Boolean {
        if (!waits || (system.sdk < ANDROID_13 && !system.permitted())) return false
        add()
        return true
    }

    fun onProcessStart() {
        when {
            !store.panelOn -> system.setControlEnabled(false)
            system.sdk < ANDROID_13 -> resumeWaiting()
        }
    }

    private fun add() {
        when {
            adding -> Unit
            system.sdk >= ANDROID_13 -> {
                system.setControlEnabled(true)
                adding = true
                val current = ++request
                system.requestAdd { added ->
                    if (current == request) {
                        adding = false
                        finish(added)
                    }
                }
            }
            system.permitted() -> {
                system.setControlEnabled(true)
                finish(writeControl())
            }
            else -> {
                store.panelOn = true
                store.addingWaits = true
                listener?.invoke(AddingResult.WAITING)
            }
        }
    }

    private fun finish(added: Boolean) {
        store.addingWaits = false
        store.panelOn = added
        if (!added) system.setControlEnabled(false)
        listener?.invoke(if (added) AddingResult.ADDED else AddingResult.NOT_ADDED)
    }

    private fun writeControl(): Boolean {
        val current = system.readTiles().getOrElse { return false }
        val entries = current?.split(',')?.filter { it.isNotBlank() }.orEmpty()
        if (entries.any(::isControl)) return true
        val base = entries.ifEmpty {
            system.defaultTiles()?.split(',')?.filter { it.isNotBlank() }?.ifEmpty { null } ?: return false
        }
        return system.writeTiles((base + shortEntry).joinToString(","))
    }

    private fun isControl(entry: String) = entry.trim().let { it == shortEntry || it == longEntry }

    private companion object {
        const val ANDROID_13 = 33
    }
}
