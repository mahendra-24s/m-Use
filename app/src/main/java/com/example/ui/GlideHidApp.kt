package com.example.ui

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.hid.HidConnectionState
import com.example.ui.screens.DevicesScreen
import com.example.ui.screens.TrackpadScreen
import com.example.ui.screens.TuneScreen

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val Destinations = listOf(
    NavDestination(
        tab = AppTab.TRACKPAD,
        labelRes = R.string.nav_trackpad,
        selectedIcon = Icons.Rounded.TouchApp,
        unselectedIcon = Icons.Outlined.TouchApp,
        tag = "nav_trackpad"
    ),
    NavDestination(
        tab = AppTab.DEVICES,
        labelRes = R.string.nav_devices,
        selectedIcon = Icons.Rounded.Devices,
        unselectedIcon = Icons.Outlined.Devices,
        tag = "nav_devices"
    ),
    NavDestination(
        tab = AppTab.TUNE,
        labelRes = R.string.nav_tune,
        selectedIcon = Icons.Rounded.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        tag = "nav_tune"
    )
)

@Composable
fun GlideHidApp(
    viewModel: MainViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity

    val shouldKeepAwake = uiState.settings.keepScreenOn &&
        uiState.connectionState is HidConnectionState.Connected
    DisposableEffect(activity, shouldKeepAwake) {
        if (shouldKeepAwake) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onBluetoothPermissionsResult()
    }

    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.initializeBluetooth()
    }

    val discoverableLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshHosts()
    }

    fun requestPermissions() {
        val perms = viewModel.requiredBluetoothPermissions()
        if (perms.isNotEmpty()) {
            permissionLauncher.launch(perms)
        } else {
            viewModel.initializeBluetooth()
        }
    }

    fun requestEnableBluetooth() {
        runCatching {
            enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        }
    }

    fun requestDiscoverable() {
        val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
            putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 180)
        }
        runCatching {
            discoverableLauncher.launch(intent)
        }
    }

    BackHandler(enabled = uiState.currentTab != AppTab.TRACKPAD) {
        viewModel.selectTab(AppTab.TRACKPAD)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useNavRail = maxWidth >= 600.dp

        if (useNavRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                ) {
                    Destinations.forEach { dest ->
                        val selected = uiState.currentTab == dest.tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(dest.tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = stringResource(dest.labelRes)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(dest.labelRes),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag(dest.tag)
                        )
                    }
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing
                ) { innerPadding ->
                    ActiveTabContent(
                        uiState = uiState,
                        viewModel = viewModel,
                        onRequestPermissions = ::requestPermissions,
                        onEnableBluetooth = ::requestEnableBluetooth,
                        onMakeDiscoverable = ::requestDiscoverable,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        Destinations.forEach { dest ->
                            val selected = uiState.currentTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                ActiveTabContent(
                    uiState = uiState,
                    viewModel = viewModel,
                    onRequestPermissions = ::requestPermissions,
                    onEnableBluetooth = ::requestEnableBluetooth,
                    onMakeDiscoverable = ::requestDiscoverable,
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }
}

@Composable
private fun ActiveTabContent(
    uiState: MouseUiState,
    viewModel: MainViewModel,
    onRequestPermissions: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        when (uiState.currentTab) {
            AppTab.TRACKPAD -> TrackpadScreen(
                uiState = uiState,
                onOpenDevices = { viewModel.selectTab(AppTab.DEVICES) },
                onCyclePowerProfile = viewModel::cyclePowerProfile,
                onGestureStart = viewModel::onGestureStart,
                onPointerDrag = viewModel::onPointerDrag,
                onTwoFingerScroll = viewModel::onTwoFingerScroll,
                onEdgeRailScroll = viewModel::onEdgeRailScroll,
                onTapClick = viewModel::onTapClick,
                onPrimaryButtonChanged = viewModel::onPrimaryButtonChanged,
                onMiddleButtonChanged = viewModel::onMiddleButtonChanged,
                onSecondaryButtonChanged = viewModel::onSecondaryButtonChanged,
                onBackClick = viewModel::onBackClick,
                onForwardClick = viewModel::onForwardClick,
                onToggleSniper = viewModel::toggleSniperMode,
                onToggleDragLock = viewModel::toggleDragLock,
                onWakeOledDim = viewModel::wakeFromOledDim
            )

            AppTab.DEVICES -> DevicesScreen(
                uiState = uiState,
                onRequestPermissions = onRequestPermissions,
                onEnableBluetooth = onEnableBluetooth,
                onMakeDiscoverable = onMakeDiscoverable,
                onRefreshHosts = viewModel::refreshHosts,
                onConnectHost = viewModel::connectHost,
                onDisconnectHost = viewModel::disconnectHost
            )

            AppTab.TUNE -> TuneScreen(
                settings = uiState.settings,
                onPowerProfileSelected = viewModel::updatePowerProfile,
                onSensitivityChanged = viewModel::updateSensitivityDpi,
                onCurveSelected = viewModel::updateAccelerationCurve,
                onScrollSpeedChanged = viewModel::updateScrollSpeed,
                onJitterFilterChanged = viewModel::updateJitterFilter,
                onNaturalScrollChanged = viewModel::updateNaturalScroll,
                onTapToClickChanged = viewModel::updateTapToClick,
                onHapticsChanged = viewModel::updateHaptics,
                onLeftHandedChanged = viewModel::updateLeftHanded,
                onOledDimSecondsChanged = viewModel::updateOledDimSeconds,
                onKeepScreenOnChanged = viewModel::updateKeepScreenOn,
                onResetDefaults = viewModel::resetDefaults
            )
        }
    }
}
