package com.example.model

enum class ProxyProtocol(val label: String) {
    SOCKS5("SOCKS5"),
    HTTP("HTTP")
}

data class ProxyNode(
    val host: String,
    val port: Int,
    val protocol: ProxyProtocol,
    val pingMs: Int,
    val country: String = "Unknown",
    val countryCode: String = "",
    val flagEmoji: String = "\uD83C\uDF10",
    val city: String = "",
    val isp: String = "Public Relay",
    val isResidential: Boolean = false
) {
    val id: String get() = "${protocol.name}:$host:$port"

    val locationLabel: String
        get() = when {
            city.isNotBlank() && country.isNotBlank() && country != "Unknown" -> "$country · $city"
            country.isNotBlank() -> country
            else -> host
        }
}

sealed class ProxyConnectionState {
    data object Direct : ProxyConnectionState()
    data class Connecting(val label: String) : ProxyConnectionState()
    data class ConnectedProxy(val node: ProxyNode) : ProxyConnectionState()
    data class TorBootstrapping(val progressPercent: Int, val statusText: String) : ProxyConnectionState()
    data class TorConnected(val socksPort: Int) : ProxyConnectionState()
    data class Error(val message: String) : ProxyConnectionState()
}

data class ProxyScanState(
    val isRefreshing: Boolean = false,
    val scannedCount: Int = 0,
    val totalCandidates: Int = 0,
    val activeNodes: List<ProxyNode> = emptyList(),
    val lastUpdatedEpochMs: Long = 0L,
    val statusMessage: String = "Initializing proxy feeds...",
    val errorMessage: String? = null
)

enum class ProxyFilter(val label: String) {
    ALL("All"),
    SOCKS5("SOCKS5"),
    HTTP("HTTP"),
    RESIDENTIAL("Residential")
}
