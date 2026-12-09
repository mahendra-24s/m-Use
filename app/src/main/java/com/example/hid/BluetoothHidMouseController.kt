package com.example.hid

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppQosSettings
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.PowerProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

enum class HostDeviceType {
    COMPUTER,
    TABLET_PHONE,
    DISPLAY_TV,
    OTHER
}

data class BluetoothHostDevice(
    val name: String,
    val address: String,
    val deviceType: HostDeviceType,
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false
)

sealed interface HidConnectionState {
    data object Unsupported : HidConnectionState
    data object PermissionRequired : HidConnectionState
    data object BluetoothDisabled : HidConnectionState
    data object Registering : HidConnectionState
    data object Ready : HidConnectionState
    data class Connecting(val host: BluetoothHostDevice) : HidConnectionState
    data class Connected(val host: BluetoothHostDevice) : HidConnectionState
}

enum class RadioDutyState {
    IDLE_ZERO_TX,
    ACTIVE_BURST,
    LOCAL_PREVIEW
}

data class TelemetrySnapshot(
    val packetsPerSecond: Int = 0,
    val lastDx: Int = 0,
    val lastDy: Int = 0,
    val lastScrollV: Int = 0,
    val lastScrollH: Int = 0,
    val radioDutyState: RadioDutyState = RadioDutyState.LOCAL_PREVIEW,
    val buttonMask: Int = 0
)

/**
 * Manages the Android Bluetooth HID Device Profile (API 28+) with an event-driven,
 * zero-idle packet coalescing engine designed for ultra-low power consumption and
 * sub-frame cursor responsiveness.
 */
class BluetoothHidMouseController(private val context: Context) {

    private val tag = "mUseHidController"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val btExecutor = Executors.newSingleThreadExecutor()

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val _connectionState = MutableStateFlow<HidConnectionState>(HidConnectionState.Registering)
    val connectionState: StateFlow<HidConnectionState> = _connectionState.asStateFlow()

    private val _bondedHosts = MutableStateFlow<List<BluetoothHostDevice>>(emptyList())
    val bondedHosts: StateFlow<List<BluetoothHostDevice>> = _bondedHosts.asStateFlow()

    private val _telemetry = MutableStateFlow(TelemetrySnapshot())
    val telemetry: StateFlow<TelemetrySnapshot> = _telemetry.asStateFlow()

    @Volatile
    private var hidDevice: BluetoothHidDevice? = null

    @Volatile
    private var connectedDevice: BluetoothDevice? = null

    @Volatile
    private var isAppRegistered: Boolean = false

    @Volatile
    private var currentPowerProfile: PowerProfile = PowerProfile.BALANCED

    // Thread-safe lock-free accumulators for zero-allocation event coalescing
    private val pendingDx = AtomicInteger(0)
    private val pendingDy = AtomicInteger(0)
    private val pendingScrollV = AtomicInteger(0)
    private val pendingScrollH = AtomicInteger(0)
    private val currentButtons = AtomicInteger(0)
    private val lastSentButtons = AtomicInteger(0)
    private val flushLoopRunning = AtomicBoolean(false)

    // Telemetry counters
    private val packetsSentThisWindow = AtomicInteger(0)
    private val lastPacketTimestampMs = AtomicLong(0L)
    private val reusableReportBuffer = ByteArray(5)

    private var telemetryJob: Job? = null
    private var receiverRegistered = false

    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    if (state == BluetoothAdapter.STATE_ON) {
                        initialize()
                    } else if (state == BluetoothAdapter.STATE_OFF) {
                        connectedDevice = null
                        isAppRegistered = false
                        _connectionState.value = HidConnectionState.BluetoothDisabled
                        _bondedHosts.value = emptyList()
                    }
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    refreshBondedDevices()
                }
            }
        }
    }

    init {
        startTelemetryMonitor()
        registerBroadcastReceiver()
    }

    fun setPowerProfile(profile: PowerProfile) {
        currentPowerProfile = profile
    }

    fun hasRequiredPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_ADVERTISE) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            emptyArray()
        }
    }

    @SuppressLint("MissingPermission")
    fun initialize() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || bluetoothAdapter == null) {
            _connectionState.value = HidConnectionState.Unsupported
            return
        }

        if (!hasRequiredPermissions()) {
            _connectionState.value = HidConnectionState.PermissionRequired
            return
        }

        if (!bluetoothAdapter.isEnabled) {
            _connectionState.value = HidConnectionState.BluetoothDisabled
            _bondedHosts.value = emptyList()
            return
        }

        refreshBondedDevices()

        if (hidDevice != null && isAppRegistered) {
            updateConnectionStateFromCurrentDevice()
            return
        }

        _connectionState.value = HidConnectionState.Registering
        val ok = bluetoothAdapter.getProfileProxy(
            context.applicationContext,
            profileServiceListener,
            BluetoothProfile.HID_DEVICE
        )
        if (!ok) {
            Log.w(tag, "BluetoothProfile.HID_DEVICE proxy unavailable on this hardware")
            _connectionState.value = HidConnectionState.Unsupported
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshBondedDevices() {
        if (bluetoothAdapter == null || !hasRequiredPermissions() || !bluetoothAdapter.isEnabled) {
            _bondedHosts.value = emptyList()
            return
        }

        val currentConnectedAddr = connectedDevice?.address
        val connectingAddr = (_connectionState.value as? HidConnectionState.Connecting)?.host?.address

        val hosts = try {
            bluetoothAdapter.bondedDevices
                .orEmpty()
                .map { device ->
                    device.toHostModel(
                        isConnected = device.address == currentConnectedAddr,
                        isConnecting = device.address == connectingAddr && device.address != currentConnectedAddr
                    )
                }
                .sortedWith(
                    compareByDescending<BluetoothHostDevice> { it.isConnected }
                        .thenByDescending { it.deviceType == HostDeviceType.COMPUTER }
                        .thenBy { it.name.lowercase() }
                )
        } catch (se: SecurityException) {
            Log.e(tag, "Permission denied while reading bonded devices", se)
            emptyList()
        }

        _bondedHosts.value = hosts
    }

    @SuppressLint("MissingPermission")
    fun connectToHost(address: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasRequiredPermissions()) return
        val adapter = bluetoothAdapter ?: return
        val proxy = hidDevice ?: return

        try {
            val device = adapter.getRemoteDevice(address)
            val hostModel = device.toHostModel(isConnecting = true)
            _connectionState.value = HidConnectionState.Connecting(hostModel)
            refreshBondedDevices()
            proxy.connect(device)
        } catch (e: Exception) {
            Log.e(tag, "Failed to initiate HID connect to $address", e)
            _connectionState.value = HidConnectionState.Ready
            refreshBondedDevices()
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnectHost() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasRequiredPermissions()) return
        val device = connectedDevice ?: return
        val proxy = hidDevice ?: return
        try {
            currentButtons.set(0)
            sendImmediateReport(device, 0, 0, 0, 0, 0)
            proxy.disconnect(device)
        } catch (e: Exception) {
            Log.e(tag, "Failed to disconnect HID host", e)
        }
    }

    /**
     * Enqueues relative motion/scroll deltas into lock-free accumulators and wakes the
     * adaptive coalescing loop only if needed (zero background polling when idle).
     */
    fun queueMotion(dx: Int, dy: Int, vScroll: Int = 0, hScroll: Int = 0) {
        if (dx == 0 && dy == 0 && vScroll == 0 && hScroll == 0) return
        if (dx != 0) pendingDx.addAndGet(dx)
        if (dy != 0) pendingDy.addAndGet(dy)
        if (vScroll != 0) pendingScrollV.addAndGet(vScroll)
        if (hScroll != 0) pendingScrollH.addAndGet(hScroll)
        ensureFlushLoopActive()
    }

    /**
     * Updates mouse button state immediately for crisp click latency.
     */
    fun setButtonState(buttonBit: Int, pressed: Boolean) {
        val newMask = if (pressed) {
            currentButtons.updateAndGet { it or buttonBit }
        } else {
            currentButtons.updateAndGet { it and buttonBit.inv() }
        }
        _telemetry.update { it.copy(buttonMask = newMask) }
        ensureFlushLoopActive()
    }

    /**
     * Dispatches a quick momentary click (press -> brief HID frame -> release).
     */
    fun performClick(buttonBit: Int) {
        scope.launch {
            setButtonState(buttonBit, true)
            delay(18L)
            setButtonState(buttonBit, false)
        }
    }

    private fun ensureFlushLoopActive() {
        if (flushLoopRunning.compareAndSet(false, true)) {
            scope.launch {
                try {
                    var idleFrames = 0
                    while (isActive) {
                        val dxRaw = pendingDx.getAndSet(0)
                        val dyRaw = pendingDy.getAndSet(0)
                        val vRaw = pendingScrollV.getAndSet(0)
                        val hRaw = pendingScrollH.getAndSet(0)
                        val buttons = currentButtons.get()
                        val buttonsChanged = buttons != lastSentButtons.get()

                        val hasWork = dxRaw != 0 || dyRaw != 0 || vRaw != 0 || hRaw != 0 || buttonsChanged
                        if (hasWork) {
                            idleFrames = 0
                            val dx = dxRaw.coerceIn(-127, 127)
                            val dy = dyRaw.coerceIn(-127, 127)
                            val v = vRaw.coerceIn(-127, 127)
                            val h = hRaw.coerceIn(-127, 127)

                            val remX = dxRaw - dx
                            val remY = dyRaw - dy
                            val remV = vRaw - v
                            val remH = hRaw - h
                            if (remX != 0) pendingDx.addAndGet(remX)
                            if (remY != 0) pendingDy.addAndGet(remY)
                            if (remV != 0) pendingScrollV.addAndGet(remV)
                            if (remH != 0) pendingScrollH.addAndGet(remH)

                            lastSentButtons.set(buttons)
                            dispatchHidReport(buttons, dx, dy, v, h)

                            delay(currentPowerProfile.frameIntervalMs)
                        } else {
                            idleFrames++
                            if (idleFrames >= 2) break
                            delay(currentPowerProfile.frameIntervalMs)
                        }
                    }
                } finally {
                    flushLoopRunning.set(false)
                    val pendingWork = pendingDx.get() != 0 ||
                        pendingDy.get() != 0 ||
                        pendingScrollV.get() != 0 ||
                        pendingScrollH.get() != 0 ||
                        currentButtons.get() != lastSentButtons.get()
                    if (pendingWork) {
                        ensureFlushLoopActive()
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun dispatchHidReport(buttons: Int, dx: Int, dy: Int, vScroll: Int, hScroll: Int) {
        val now = System.currentTimeMillis()
        lastPacketTimestampMs.set(now)
        packetsSentThisWindow.incrementAndGet()

        val device = connectedDevice
        val isLinked = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            device != null &&
            hidDevice != null &&
            hasRequiredPermissions()

        if (isLinked && device != null) {
            sendImmediateReport(device, buttons, dx, dy, vScroll, hScroll)
        }

        _telemetry.update {
            it.copy(
                lastDx = dx,
                lastDy = dy,
                lastScrollV = vScroll,
                lastScrollH = hScroll,
                buttonMask = buttons,
                radioDutyState = if (isLinked) RadioDutyState.ACTIVE_BURST else RadioDutyState.LOCAL_PREVIEW
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun sendImmediateReport(
        device: BluetoothDevice,
        buttons: Int,
        dx: Int,
        dy: Int,
        vScroll: Int,
        hScroll: Int
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val proxy = hidDevice ?: return
        try {
            val payload = HidMouseDescriptor.encodeReport(
                buttonMask = buttons,
                dx = dx,
                dy = dy,
                vScroll = vScroll,
                hScroll = hScroll,
                buffer = reusableReportBuffer
            )
            proxy.sendReport(device, HidMouseDescriptor.REPORT_ID_MOUSE, payload)
        } catch (e: Exception) {
            Log.w(tag, "sendReport failed: ${e.message}")
        }
    }

    private fun startTelemetryMonitor() {
        telemetryJob?.cancel()
        telemetryJob = scope.launch {
            while (isActive) {
                delay(500L)
                val countHalfSec = packetsSentThisWindow.getAndSet(0)
                val pps = countHalfSec * 2
                val isIdle = (System.currentTimeMillis() - lastPacketTimestampMs.get()) > 220L
                val isLinked = connectedDevice != null
                _telemetry.update {
                    it.copy(
                        packetsPerSecond = pps,
                        lastDx = if (isIdle) 0 else it.lastDx,
                        lastDy = if (isIdle) 0 else it.lastDy,
                        lastScrollV = if (isIdle) 0 else it.lastScrollV,
                        lastScrollH = if (isIdle) 0 else it.lastScrollH,
                        radioDutyState = when {
                            !isLinked -> RadioDutyState.LOCAL_PREVIEW
                            isIdle -> RadioDutyState.IDLE_ZERO_TX
                            else -> RadioDutyState.ACTIVE_BURST
                        }
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private val profileServiceListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
            if (profile != BluetoothProfile.HID_DEVICE) return
            val hid = proxy as? BluetoothHidDevice ?: return
            hidDevice = hid

            val sdp = BluetoothHidDeviceAppSdpSettings(
                "m-Use Mouse",
                "Low-Power Precision Wireless Mouse",
                "m-Use",
                BluetoothHidDevice.SUBCLASS1_MOUSE,
                HidMouseDescriptor.DESCRIPTOR
            )

            val outQos = BluetoothHidDeviceAppQosSettings(
                BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT,
                800,
                9,
                0,
                11250,
                BluetoothHidDeviceAppQosSettings.MAX
            )

            try {
                hid.registerApp(sdp, null, outQos, btExecutor, hidCallback)
            } catch (e: Exception) {
                Log.e(tag, "registerApp failed", e)
                _connectionState.value = HidConnectionState.Unsupported
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                hidDevice = null
                connectedDevice = null
                isAppRegistered = false
                _connectionState.value = HidConnectionState.Ready
                refreshBondedDevices()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            isAppRegistered = registered
            if (registered) {
                if (pluggedDevice != null && hidDevice?.getConnectionState(pluggedDevice) == BluetoothProfile.STATE_CONNECTED) {
                    connectedDevice = pluggedDevice
                    _connectionState.value = HidConnectionState.Connected(pluggedDevice.toHostModel(isConnected = true))
                } else {
                    _connectionState.value = HidConnectionState.Ready
                }
            } else {
                connectedDevice = null
                _connectionState.value = HidConnectionState.Ready
            }
            refreshBondedDevices()
        }

        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectedDevice = device
                    _connectionState.value = HidConnectionState.Connected(device.toHostModel(isConnected = true))
                }
                BluetoothProfile.STATE_CONNECTING -> {
                    _connectionState.value = HidConnectionState.Connecting(device.toHostModel(isConnecting = true))
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (connectedDevice?.address == device.address) {
                        connectedDevice = null
                    }
                    _connectionState.value = HidConnectionState.Ready
                }
            }
            refreshBondedDevices()
        }
    }

    @SuppressLint("MissingPermission")
    private fun updateConnectionStateFromCurrentDevice() {
        val current = connectedDevice
        _connectionState.value = if (current != null) {
            HidConnectionState.Connected(current.toHostModel(isConnected = true))
        } else {
            HidConnectionState.Ready
        }
    }

    @SuppressLint("MissingPermission")
    private fun BluetoothDevice.toHostModel(
        isConnected: Boolean = false,
        isConnecting: Boolean = false
    ): BluetoothHostDevice {
        val displayName = try {
            name?.takeIf { it.isNotBlank() } ?: address
        } catch (_: SecurityException) {
            address
        }

        val majorClass = try {
            bluetoothClass?.majorDeviceClass ?: BluetoothClass.Device.Major.MISC
        } catch (_: SecurityException) {
            BluetoothClass.Device.Major.MISC
        }

        val type = when (majorClass) {
            BluetoothClass.Device.Major.COMPUTER -> HostDeviceType.COMPUTER
            BluetoothClass.Device.Major.PHONE -> HostDeviceType.TABLET_PHONE
            BluetoothClass.Device.Major.AUDIO_VIDEO -> HostDeviceType.DISPLAY_TV
            else -> HostDeviceType.OTHER
        }

        return BluetoothHostDevice(
            name = displayName,
            address = address,
            deviceType = type,
            isConnected = isConnected,
            isConnecting = isConnecting
        )
    }

    private fun registerBroadcastReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        try {
            ContextCompat.registerReceiver(
                context.applicationContext,
                bluetoothStateReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        } catch (e: Exception) {
            Log.w(tag, "Failed to register Bluetooth state receiver: ${e.message}")
        }
    }

    @SuppressLint("MissingPermission")
    fun release() {
        telemetryJob?.cancel()
        if (receiverRegistered) {
            try {
                context.applicationContext.unregisterReceiver(bluetoothStateReceiver)
            } catch (_: Exception) {
            }
            receiverRegistered = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                if (hasRequiredPermissions()) {
                    hidDevice?.unregisterApp()
                }
                hidDevice?.let { proxy ->
                    bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy)
                }
            } catch (e: Exception) {
                Log.w(tag, "Error releasing HID proxy: ${e.message}")
            }
        }
        hidDevice = null
        connectedDevice = null
        scope.cancel()
        btExecutor.shutdown()
    }
}
