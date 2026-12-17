package org.vpndetour.app

class FakeProxy(var value: String? = null) : SystemProxy {
    override fun read() = value

    override fun write(value: String) {
        this.value = value
    }
}

class FakeStore(override var endpoint: Endpoint? = null, override var waiting: Boolean = false) : StateStore
