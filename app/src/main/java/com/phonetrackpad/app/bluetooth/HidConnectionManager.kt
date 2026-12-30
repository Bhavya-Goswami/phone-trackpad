package com.phonetrackpad.app.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppQosSettings
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.ArrayDeque
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

/**
 * Owns BluetoothHidDevice proxy lifecycle, app registration, and report sending.
 */
class HidConnectionManager(private val context: Context) {

    private val tag = "HidConnectionManager"
    private val callbackExecutor = Executors.newSingleThreadExecutor()
    private val mouseExecutor: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor()

    private val _state = MutableStateFlow(HidUiState())
    val state: StateFlow<HidUiState> = _state.asStateFlow()

    private var adapter: BluetoothAdapter? = null
    private var hidDevice: BluetoothHidDevice? = null
    private var connectedHost: BluetoothDevice? = null
    private var registered = false
    private val mouseLock = Any()
    private val discreteMouseReports = ArrayDeque<ByteArray>()
    private var liveButtons = 0
    private var liveDx = 0
    private var liveDy = 0
    private var liveWheel = 0
    private var livePan = 0
    private var lastMouseFlushAtMs = 0L
    private var lastSentButtons = 0
    private var lastButtonChangeSentAtMs = 0L
    private val hidSendLock = Any()

    init {
        mouseExecutor.scheduleWithFixedDelay(
            ::safeFlushMouseReport,
            0L,
            MOUSE_FLUSH_INTERVAL_MS,
            TimeUnit.MILLISECONDS
        )
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
            if (profile != BluetoothProfile.HID_DEVICE || proxy !is BluetoothHidDevice) return
            hidDevice = proxy
            Log.i(tag, "HID_DEVICE profile connected")
            registerApp()
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            Log.w(tag, "HID_DEVICE profile disconnected")
            hidDevice = null
            registered = false
            connectedHost = null
            _state.update {
                it.copy(
                    link = LinkState.ERROR,
                    message = "HID profile disconnected",
                    hostName = null,
                    hostAddress = null
                )
            }
        }
    }

    private val callback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            this@HidConnectionManager.registered = registered
            Log.i(tag, "onAppStatusChanged registered=$registered plugged=${pluggedDevice?.address}")
            if (registered) {
                _state.update {
                    it.copy(
                        capability = HidCapability.SUPPORTED,
                        link = LinkState.READY,
                        message = "Ready — select a host to connect"
                    )
                }
                refreshBonded()
                // Auto-connect last plugged device if present
                if (pluggedDevice != null) {
                    connect(pluggedDevice.address)
                }
            } else {
                _state.update {
                    it.copy(
                        link = LinkState.IDLE,
                        message = "HID app unregistered"
                    )
                }
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            val name = safeName(device)
            Log.i(tag, "onConnectionStateChanged $name state=$state")
            when (state) {
                BluetoothProfile.STATE_CONNECTING -> {
                    _state.update {
                        it.copy(
                            link = LinkState.CONNECTING,
                            hostName = name,
                            hostAddress = device?.address,
                            message = "Connecting to $name…"
                        )
                    }
                }
                BluetoothProfile.STATE_CONNECTED -> {
                    connectedHost = device
                    clearPendingMouseReports()
                    _state.update {
                        it.copy(
                            link = LinkState.CONNECTED,
                            hostName = name,
                            hostAddress = device?.address,
                            message = "Connected to $name"
                        )
                    }
                }
                BluetoothProfile.STATE_DISCONNECTING -> {
                    _state.update {
                        it.copy(link = LinkState.DISCONNECTING, message = "Disconnecting…")
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (connectedHost?.address == device?.address) {
                        connectedHost = null
                    }
                    clearPendingMouseReports()
                    _state.update {
                        it.copy(
                            link = if (registered) LinkState.READY else LinkState.IDLE,
                            hostName = null,
                            hostAddress = null,
                            message = if (registered) "Disconnected — ready" else "Disconnected"
                        )
                    }
                }
            }
        }
    }

    fun start() {
        if (!hasBluetoothConnectPermission()) {
            setPermissionDenied()
            return
        }
        val manager = context.getSystemService(BluetoothManager::class.java)
        val bt = manager?.adapter
        if (bt == null) {
            _state.update {
                it.copy(
                    capability = HidCapability.NO_ADAPTER,
                    link = LinkState.ERROR,
                    message = "No Bluetooth adapter"
                )
            }
            return
        }
        adapter = bt
        val enabled = try {
            bt.isEnabled
        } catch (e: SecurityException) {
            Log.w(tag, "Bluetooth permission denied while checking adapter", e)
            setPermissionDenied()
            return
        }
        if (!enabled) {
            _state.update {
                it.copy(
                    capability = HidCapability.BLUETOOTH_OFF,
                    link = LinkState.ERROR,
                    message = "Bluetooth is off"
                )
            }
            return
        }
        _state.update {
            it.copy(link = LinkState.REGISTERING, message = "Binding HID profile…")
        }
        val ok = try {
            bt.getProfileProxy(context, profileListener, BluetoothProfile.HID_DEVICE)
        } catch (e: SecurityException) {
            Log.w(tag, "Bluetooth permission denied while binding HID profile", e)
            setPermissionDenied()
            return
        }
        if (!ok) {
            _state.update {
                it.copy(
                    capability = HidCapability.UNSUPPORTED,
                    link = LinkState.ERROR,
                    message = "HID Device profile unavailable on this device"
                )
            }
        }
        refreshBonded()
    }

    fun stop() {
        try {
            connectedHost?.let { hidDevice?.disconnect(it) }
            if (registered) hidDevice?.unregisterApp()
        } catch (e: SecurityException) {
            Log.w(tag, "stop security", e)
        }
        try {
            adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hidDevice)
        } catch (e: SecurityException) {
            Log.w(tag, "closeProfileProxy security", e)
        }
        hidDevice = null
        registered = false
        connectedHost = null
        clearPendingMouseReports()
        mouseExecutor.shutdownNow()
        callbackExecutor.shutdownNow()
        _state.update { HidUiState(message = "Stopped") }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String) {
        if (!hasBluetoothConnectPermission()) {
            setPermissionDenied()
            return
        }
        val device = try {
            adapter?.getRemoteDevice(address)
        } catch (e: SecurityException) {
            Log.w(tag, "Bluetooth permission denied while resolving device", e)
            setPermissionDenied()
            return
        } catch (_: IllegalArgumentException) {
            null
        } ?: run {
            _state.update { it.copy(message = "Invalid device address") }
            return
        }
        val hid = hidDevice
        if (hid == null || !registered) {
            _state.update { it.copy(message = "HID not ready yet") }
            return
        }
        _state.update {
            it.copy(
                link = LinkState.CONNECTING,
                hostName = safeName(device),
                hostAddress = address,
                message = "Connecting…"
            )
        }
        val result = try {
            hid.connect(device)
        } catch (e: SecurityException) {
            Log.w(tag, "Bluetooth permission denied while connecting", e)
            setPermissionDenied()
            return
        }
        if (!result) {
            _state.update {
                it.copy(
                    link = LinkState.READY,
                    message = "Connect request failed — ensure host is paired & in range"
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        val host = connectedHost ?: return
        try {
            hidDevice?.disconnect(host)
        } catch (e: SecurityException) {
            Log.w(tag, "Bluetooth permission denied while disconnecting", e)
            setPermissionDenied()
        }
    }

    fun sendMouse(report: ByteArray): Boolean {
        if (report.size < 5 || connectedHost == null || hidDevice == null) return false
        synchronized(mouseLock) {
            if (isStationaryMouseReport(report)) {
                if (mouseButtons(report) != 0 || liveButtons != 0 ||
                    lastSentButtons != 0 || discreteMouseReports.isNotEmpty()
                ) {
                    liveButtons = mouseButtons(report)
                    enqueueButtonReportLocked(report)
                } else {
                    stopLivePointerLocked()
                }
            } else {
                val buttons = mouseButtons(report)
                if (buttons != liveButtons && buttons != 0) {
                    enqueueButtonReportLocked(MouseReportBuilder.empty(buttons))
                }
                liveButtons = buttons
                liveDx += report[1].toInt()
                liveDy += report[2].toInt()
                liveWheel += report[3].toInt()
                livePan += report[4].toInt()
            }
        }
        return true
    }

    fun sendKeyboard(report: ByteArray): Boolean {
        val host = connectedHost ?: return false
        val hid = hidDevice ?: return false
        return try {
            synchronized(hidSendLock) {
                hid.sendReport(host, HidDescriptors.ID_KEYBOARD.toInt(), report)
            }
        } catch (e: SecurityException) {
            Log.w(tag, "sendKeyboard", e)
            false
        } catch (e: Exception) {
            Log.w(tag, "sendKeyboard", e)
            false
        }
    }

    fun sendConsumer(report: ByteArray): Boolean {
        val host = connectedHost ?: return false
        val hid = hidDevice ?: return false
        return try {
            synchronized(hidSendLock) {
                hid.sendReport(host, HidDescriptors.ID_CONSUMER.toInt(), report)
            }
        } catch (e: SecurityException) {
            Log.w(tag, "sendConsumer", e)
            false
        } catch (e: Exception) {
            Log.w(tag, "sendConsumer", e)
            false
        }
    }

    /** Clears transient input state and asks the host to release every HID control. */
    fun releaseAllInputs() {
        clearPendingMouseReports()
        sendMouseNow(MouseReportBuilder.empty())
        sendKeyboard(KeyboardReportBuilder.release())
        sendConsumer(ConsumerReportBuilder.release())
    }

    fun isConnected(): Boolean = connectedHost != null && _state.value.link == LinkState.CONNECTED

    @SuppressLint("MissingPermission")
    fun refreshBonded() {
        val bonded = try {
            adapter?.bondedDevices?.map {
                BondedDevice(name = it.name ?: "Unknown", address = it.address)
            }?.sortedBy { it.name.lowercase() } ?: emptyList()
        } catch (e: SecurityException) {
            Log.w(tag, "refreshBonded", e)
            emptyList()
        }
        _state.update { it.copy(bondedDevices = bonded) }
    }

    private fun registerApp() {
        val hid = hidDevice ?: return
        _state.update { it.copy(link = LinkState.REGISTERING, message = "Registering HID app…") }

        val sdp = BluetoothHidDeviceAppSdpSettings(
            "PhoneTrackpad",
            "Bluetooth trackpad, mouse & keyboard",
            "PhoneTrackpad",
            BluetoothHidDevice.SUBCLASS1_COMBO,
            HidDescriptors.COMPOSITE
        )

        // Best-effort QoS for low latency interrupt channel
        val inQos = BluetoothHidDeviceAppQosSettings(
            BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT,
            800, 9, 0, 11250, BluetoothHidDeviceAppQosSettings.MAX
        )
        val outQos = BluetoothHidDeviceAppQosSettings(
            BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT,
            800, 9, 0, 11250, BluetoothHidDeviceAppQosSettings.MAX
        )

        val ok = try {
            hid.registerApp(sdp, inQos, outQos, callbackExecutor, callback)
        } catch (e: SecurityException) {
            Log.e(tag, "registerApp security", e)
            _state.update {
                it.copy(
                    capability = HidCapability.PERMISSION_DENIED,
                    link = LinkState.ERROR,
                    message = "Bluetooth permission denied"
                )
            }
            return
        } catch (e: Exception) {
            Log.e(tag, "registerApp failed", e)
            false
        }

        if (!ok) {
            // Some stacks return false if already registered or unsupported
            _state.update {
                it.copy(
                    capability = HidCapability.UNSUPPORTED,
                    link = LinkState.ERROR,
                    message = "Failed to register HID app (OEM may not support HID Device)"
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun safeName(device: BluetoothDevice?): String {
        if (device == null) return "Host"
        return try {
            device.name?.takeIf { it.isNotBlank() } ?: device.address
        } catch (_: SecurityException) {
            device.address
        }
    }

    private fun safeFlushMouseReport() {
        try {
            flushMouseReport()
        } catch (e: Exception) {
            // A periodic executor stops future executions when a task throws.
            Log.e(tag, "mouse report flush failed", e)
            clearPendingMouseReports()
        }
    }

    private fun flushMouseReport() {
        val now = System.currentTimeMillis()
        val report = synchronized(mouseLock) {
            if (lastMouseFlushAtMs != 0L && now - lastMouseFlushAtMs > STALE_FLUSH_GAP_MS) {
                dropStaleLiveMotionLocked()
            }
            lastMouseFlushAtMs = now

            val discrete = discreteMouseReports.peekFirst()
            if (discrete != null) {
                if (shouldDelayButtonRelease(discrete, now)) return
                discreteMouseReports.pollFirst()
            } else if (hasLiveMotionLocked()) {
                buildLiveMotionReportLocked()
            } else {
                null
            }
        } ?: return

        if (sendMouseNow(report)) {
            val buttons = mouseButtons(report)
            if (buttons != lastSentButtons) {
                lastButtonChangeSentAtMs = now
            }
            lastSentButtons = buttons
        } else {
            clearPendingMouseReports()
        }
    }

    private fun sendMouseNow(report: ByteArray): Boolean {
        val host = connectedHost ?: return false
        val hid = hidDevice ?: return false
        return try {
            synchronized(hidSendLock) {
                hid.sendReport(host, HidDescriptors.ID_MOUSE.toInt(), report)
            }
        } catch (e: SecurityException) {
            Log.w(tag, "sendMouse", e)
            false
        } catch (e: Exception) {
            Log.w(tag, "sendMouse", e)
            false
        }
    }

    private fun clearPendingMouseReports() {
        synchronized(mouseLock) {
            discreteMouseReports.clear()
            liveButtons = 0
            stopLivePointerLocked()
            lastSentButtons = 0
            lastButtonChangeSentAtMs = 0L
            lastMouseFlushAtMs = 0L
        }
    }

    private fun enqueueButtonReportLocked(report: ByteArray) {
        dropStaleLiveMotionLocked()
        val previous = discreteMouseReports.peekLast()
        if (previous != null &&
            isStationaryMouseReport(previous) &&
            isStationaryMouseReport(report) &&
            mouseButtons(previous) == mouseButtons(report)
        ) {
            // Repeated identical state packets carry no new information and
            // can otherwise grow the queue while the Bluetooth stack stalls.
            discreteMouseReports.pollLast()
        }
        discreteMouseReports.addLast(report.copyOf())
        trimDiscreteMouseReportsLocked()
    }

    private fun buildLiveMotionReportLocked(): ByteArray {
        val dx = liveDx.coerceIn(-127, 127)
        val dy = liveDy.coerceIn(-127, 127)
        val wheel = liveWheel.coerceIn(-127, 127)
        val pan = livePan.coerceIn(-127, 127)
        val report = MouseReportBuilder.build(liveButtons, dx, dy, wheel, pan)
        liveDx -= dx
        liveDy -= dy
        liveWheel -= wheel
        livePan -= pan
        return report
    }

    private fun hasLiveMotionLocked(): Boolean =
        liveDx != 0 || liveDy != 0 || liveWheel != 0 || livePan != 0

    private fun dropStaleLiveMotionLocked() {
        liveDx = 0
        liveDy = 0
        liveWheel = 0
        livePan = 0
    }

    private fun stopLivePointerLocked() {
        dropStaleLiveMotionLocked()
    }

    private fun trimDiscreteMouseReportsLocked() {
        while (discreteMouseReports.size > MAX_DISCRETE_MOUSE_REPORTS) {
            val next = discreteMouseReports.peekFirst()
            if (next == null || isStationaryMouseReport(next)) break
            discreteMouseReports.pollFirst()
        }
    }

    private fun shouldDelayButtonRelease(report: ByteArray, nowMs: Long): Boolean =
        lastSentButtons != 0 &&
            mouseButtons(report) == 0 &&
            isStationaryMouseReport(report) &&
            nowMs - lastButtonChangeSentAtMs < CLICK_RELEASE_DELAY_MS

    private fun mouseButtons(report: ByteArray): Int =
        if (report.isNotEmpty()) report[0].toInt() and 0x1F else 0

    private fun isStationaryMouseReport(report: ByteArray): Boolean =
        report.size >= 5 &&
            report[1].toInt() == 0 &&
            report[2].toInt() == 0 &&
            report[3].toInt() == 0 &&
            report[4].toInt() == 0

    private fun hasBluetoothConnectPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED

    private fun setPermissionDenied() {
        hidDevice = null
        connectedHost = null
        registered = false
        clearPendingMouseReports()
        _state.update {
            it.copy(
                capability = HidCapability.PERMISSION_DENIED,
                link = LinkState.ERROR,
                hostName = null,
                hostAddress = null,
                message = "Bluetooth permission denied"
            )
        }
    }

    companion object {
        private const val MOUSE_FLUSH_INTERVAL_MS = 8L
        private const val CLICK_RELEASE_DELAY_MS = 24L
        private const val MAX_DISCRETE_MOUSE_REPORTS = 32
        private const val STALE_FLUSH_GAP_MS = 32L
    }
}
