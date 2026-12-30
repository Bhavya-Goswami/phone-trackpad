package com.phonetrackpad.app.bluetooth

enum class HidCapability {
    UNKNOWN,
    SUPPORTED,
    UNSUPPORTED,
    BLUETOOTH_OFF,
    NO_ADAPTER,
    PERMISSION_DENIED
}

enum class LinkState {
    IDLE,
    REGISTERING,
    READY,
    CONNECTING,
    CONNECTED,
    DISCONNECTING,
    ERROR
}

data class HidUiState(
    val capability: HidCapability = HidCapability.UNKNOWN,
    val link: LinkState = LinkState.IDLE,
    val hostName: String? = null,
    val hostAddress: String? = null,
    val message: String = "Starting…",
    val bondedDevices: List<BondedDevice> = emptyList()
)

data class BondedDevice(
    val name: String,
    val address: String
)
