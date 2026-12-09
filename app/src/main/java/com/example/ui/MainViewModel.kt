package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccelerationCurve
import com.example.data.MousePreferencesRepository
import com.example.data.MouseSettings
import com.example.data.PowerProfile
import com.example.engine.PointerPhysicsEngine
import com.example.hid.BluetoothHidMouseController
import com.example.hid.BluetoothHostDevice
import com.example.hid.HidConnectionState
import com.example.hid.HidMouseDescriptor
import com.example.hid.TelemetrySnapshot
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab {
    TRACKPAD,
    DEVICES,
    TUNE
}

data class MouseUiState(
    val currentTab: AppTab = AppTab.TRACKPAD,
    val connectionState: HidConnectionState = HidConnectionState.Registering,
    val bondedHosts: List<BluetoothHostDevice> = emptyList(),
    val telemetry: TelemetrySnapshot = TelemetrySnapshot(),
    val settings: MouseSettings = MouseSettings(),
    val sniperModeActive: Boolean = false,
    val dragLockActive: Boolean = false,
    val isOledDimmed: Boolean = false,
    val activeLeftPressed: Boolean = false,
    val activeMiddlePressed: Boolean = false,
    val activeRightPressed: Boolean = false
)

private data class LocalControlState(
    val currentTab: AppTab = AppTab.TRACKPAD,
    val sniperModeActive: Boolean = false,
    val dragLockActive: Boolean = false,
    val isOledDimmed: Boolean = false,
    val activeLeftPressed: Boolean = false,
    val activeMiddlePressed: Boolean = false,
    val activeRightPressed: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val preferencesRepo = MousePreferencesRepository(application.applicationContext)
    private val hidController = BluetoothHidMouseController(application.applicationContext)
    private val physicsEngine = PointerPhysicsEngine()

    private val localState = MutableStateFlow(LocalControlState())
    private var currentSettings: MouseSettings = MouseSettings()
    private var oledDimJob: Job? = null

    val uiState: StateFlow<MouseUiState> = combine(
        hidController.connectionState,
        hidController.bondedHosts,
        hidController.telemetry,
        preferencesRepo.settingsFlow,
        localState
    ) { conn, hosts, telemetry, settings, local ->
        MouseUiState(
            currentTab = local.currentTab,
            connectionState = conn,
            bondedHosts = hosts,
            telemetry = telemetry,
            settings = settings,
            sniperModeActive = local.sniperModeActive,
            dragLockActive = local.dragLockActive,
            isOledDimmed = local.isOledDimmed,
            activeLeftPressed = local.activeLeftPressed,
            activeMiddlePressed = local.activeMiddlePressed,
            activeRightPressed = local.activeRightPressed
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = MouseUiState()
    )

    init {
        viewModelScope.launch {
            preferencesRepo.settingsFlow.collect { settings ->
                currentSettings = settings
                hidController.setPowerProfile(settings.powerProfile)
                scheduleOledDim()
            }
        }
        viewModelScope.launch {
            hidController.connectionState.collect { state ->
                if (state is HidConnectionState.Connected) {
                    preferencesRepo.updateLastHostAddress(state.host.address)
                }
            }
        }
        hidController.initialize()
        scheduleOledDim()
    }

    fun requiredBluetoothPermissions(): Array<String> = hidController.requiredPermissions()

    fun onBluetoothPermissionsResult() {
        hidController.initialize()
    }

    fun initializeBluetooth() {
        hidController.initialize()
    }

    fun refreshHosts() {
        hidController.refreshBondedDevices()
    }

    fun connectHost(address: String) {
        hidController.connectToHost(address)
    }

    fun disconnectHost() {
        if (localState.value.dragLockActive) {
            localState.update { it.copy(dragLockActive = false, activeLeftPressed = false) }
        }
        hidController.disconnectHost()
    }

    fun selectTab(tab: AppTab) {
        localState.update { it.copy(currentTab = tab, isOledDimmed = false) }
        if (tab == AppTab.DEVICES) {
            hidController.refreshBondedDevices()
        }
        if (tab == AppTab.TRACKPAD) {
            scheduleOledDim()
        } else {
            oledDimJob?.cancel()
        }
    }

    fun wakeFromOledDim() {
        if (localState.value.isOledDimmed) {
            localState.update { it.copy(isOledDimmed = false) }
        }
        scheduleOledDim()
    }

    private fun recordInteraction() {
        if (localState.value.isOledDimmed) {
            localState.update { it.copy(isOledDimmed = false) }
        }
        scheduleOledDim()
    }

    private fun scheduleOledDim() {
        oledDimJob?.cancel()
        val dimSeconds = currentSettings.oledDimSeconds
        if (dimSeconds <= 0 || localState.value.currentTab != AppTab.TRACKPAD) {
            localState.update { it.copy(isOledDimmed = false) }
            return
        }
        oledDimJob = viewModelScope.launch {
            delay(dimSeconds * 1000L)
            if (localState.value.currentTab == AppTab.TRACKPAD) {
                localState.update { it.copy(isOledDimmed = true) }
            }
        }
    }

    fun onGestureStart() {
        recordInteraction()
        physicsEngine.resetGesture()
    }

    fun onPointerDrag(rawDx: Float, rawDy: Float, dtMs: Float) {
        recordInteraction()
        val (dx, dy) = physicsEngine.processPointerMove(
            rawDx = rawDx,
            rawDy = rawDy,
            dtMs = dtMs,
            settings = currentSettings,
            sniperActive = localState.value.sniperModeActive
        )
        if (dx != 0 || dy != 0) {
            hidController.queueMotion(dx = dx, dy = dy)
        }
    }

    fun onTwoFingerScroll(rawDx: Float, rawDy: Float) {
        recordInteraction()
        val (vScroll, hScroll) = physicsEngine.processScroll(
            rawDx = rawDx,
            rawDy = rawDy,
            settings = currentSettings
        )
        if (vScroll != 0 || hScroll != 0) {
            hidController.queueMotion(dx = 0, dy = 0, vScroll = vScroll, hScroll = hScroll)
        }
    }

    fun onEdgeRailScroll(rawDy: Float): Boolean {
        recordInteraction()
        val (vScroll, _) = physicsEngine.processScroll(
            rawDx = 0f,
            rawDy = rawDy,
            settings = currentSettings
        )
        if (vScroll != 0) {
            hidController.queueMotion(dx = 0, dy = 0, vScroll = vScroll, hScroll = 0)
            return true
        }
        return false
    }

    fun onTapClick(fingerCount: Int) {
        recordInteraction()
        if (!currentSettings.tapToClick) return
        val primaryBit = if (currentSettings.leftHanded) {
            HidMouseDescriptor.BUTTON_RIGHT
        } else {
            HidMouseDescriptor.BUTTON_LEFT
        }
        val secondaryBit = if (currentSettings.leftHanded) {
            HidMouseDescriptor.BUTTON_LEFT
        } else {
            HidMouseDescriptor.BUTTON_RIGHT
        }
        when (fingerCount) {
            1 -> {
                if (localState.value.dragLockActive) {
                    toggleDragLock()
                } else {
                    hidController.performClick(primaryBit)
                }
            }
            2 -> hidController.performClick(secondaryBit)
            3 -> hidController.performClick(HidMouseDescriptor.BUTTON_MIDDLE)
        }
    }

    fun onPrimaryButtonChanged(pressed: Boolean) {
        recordInteraction()
        val bit = if (currentSettings.leftHanded) {
            HidMouseDescriptor.BUTTON_RIGHT
        } else {
            HidMouseDescriptor.BUTTON_LEFT
        }
        if (pressed && localState.value.dragLockActive) {
            localState.update { it.copy(dragLockActive = false, activeLeftPressed = false) }
            hidController.setButtonState(bit, false)
            return
        }
        localState.update { it.copy(activeLeftPressed = pressed) }
        hidController.setButtonState(bit, pressed)
    }

    fun onMiddleButtonChanged(pressed: Boolean) {
        recordInteraction()
        localState.update { it.copy(activeMiddlePressed = pressed) }
        hidController.setButtonState(HidMouseDescriptor.BUTTON_MIDDLE, pressed)
    }

    fun onSecondaryButtonChanged(pressed: Boolean) {
        recordInteraction()
        val bit = if (currentSettings.leftHanded) {
            HidMouseDescriptor.BUTTON_LEFT
        } else {
            HidMouseDescriptor.BUTTON_RIGHT
        }
        localState.update { it.copy(activeRightPressed = pressed) }
        hidController.setButtonState(bit, pressed)
    }

    fun onBackClick() {
        recordInteraction()
        hidController.performClick(HidMouseDescriptor.BUTTON_BACK)
    }

    fun onForwardClick() {
        recordInteraction()
        hidController.performClick(HidMouseDescriptor.BUTTON_FORWARD)
    }

    fun toggleSniperMode() {
        recordInteraction()
        localState.update { it.copy(sniperModeActive = !it.sniperModeActive) }
    }

    fun toggleDragLock() {
        recordInteraction()
        val nextLocked = !localState.value.dragLockActive
        val primaryBit = if (currentSettings.leftHanded) {
            HidMouseDescriptor.BUTTON_RIGHT
        } else {
            HidMouseDescriptor.BUTTON_LEFT
        }
        localState.update {
            it.copy(
                dragLockActive = nextLocked,
                activeLeftPressed = nextLocked
            )
        }
        hidController.setButtonState(primaryBit, nextLocked)
    }

    fun cyclePowerProfile() {
        recordInteraction()
        val profiles = PowerProfile.entries
        val nextIndex = (profiles.indexOf(currentSettings.powerProfile) + 1) % profiles.size
        updatePowerProfile(profiles[nextIndex])
    }

    fun updatePowerProfile(profile: PowerProfile) {
        viewModelScope.launch { preferencesRepo.updatePowerProfile(profile) }
    }

    fun updateSensitivityDpi(dpi: Int) {
        viewModelScope.launch { preferencesRepo.updateSensitivityDpi(dpi) }
    }

    fun updateAccelerationCurve(curve: AccelerationCurve) {
        viewModelScope.launch { preferencesRepo.updateAccelerationCurve(curve) }
    }

    fun updateScrollSpeed(speed: Float) {
        viewModelScope.launch { preferencesRepo.updateScrollSpeed(speed) }
    }

    fun updateJitterFilter(enabled: Boolean) {
        viewModelScope.launch { preferencesRepo.updateJitterFilter(enabled) }
    }

    fun updateNaturalScroll(enabled: Boolean) {
        viewModelScope.launch { preferencesRepo.updateNaturalScroll(enabled) }
    }

    fun updateTapToClick(enabled: Boolean) {
        viewModelScope.launch { preferencesRepo.updateTapToClick(enabled) }
    }

    fun updateHaptics(enabled: Boolean) {
        viewModelScope.launch { preferencesRepo.updateHaptics(enabled) }
    }

    fun updateLeftHanded(enabled: Boolean) {
        viewModelScope.launch { preferencesRepo.updateLeftHanded(enabled) }
    }

    fun updateOledDimSeconds(seconds: Int) {
        viewModelScope.launch { preferencesRepo.updateOledDimSeconds(seconds) }
    }

    fun updateKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { preferencesRepo.updateKeepScreenOn(enabled) }
    }

    fun resetDefaults() {
        viewModelScope.launch { preferencesRepo.resetDefaults() }
    }

    override fun onCleared() {
        super.onCleared()
        oledDimJob?.cancel()
        hidController.release()
    }
}
