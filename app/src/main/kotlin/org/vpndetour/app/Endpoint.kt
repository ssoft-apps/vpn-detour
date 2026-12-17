package org.vpndetour.app

data class Endpoint(val host: String, val port: Int) {
    val proxyValue: String get() = "$host:$port"

    companion object {
        private val label = "[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?"
        private val hostName = Regex("$label(\\.$label)*")
        private val octet = "(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)"
        private val ipv4 = Regex("$octet(\\.$octet){3}")
        private val digitsAndDots = Regex("[\\d.]+")

        fun parse(host: String, port: String): Endpoint? {
            val trimmedHost = host.trim()
            val number = port.trim().toIntOrNull() ?: return null
            if (number !in 1..65535 || trimmedHost.length > 253) return null
            val valid = if (digitsAndDots.matches(trimmedHost)) ipv4.matches(trimmedHost) else hostName.matches(trimmedHost)
            return if (valid) Endpoint(trimmedHost, number) else null
        }
    }
}
