package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.PowerProfile
import com.example.hid.HidConnectionState
import com.example.hid.RadioDutyState
import com.example.ui.MouseUiState
import com.example.ui.theme.TelemetryMonoStyle
import kotlinx.coroutines.delay
import kotlin.math.hypot

@Composable
fun TrackpadScreen(
    uiState: MouseUiState,
    onOpenDevices: () -> Unit,
    onCyclePowerProfile: () -> Unit,
    onGestureStart: () -> Unit,
    onPointerDrag: (dx: Float, dy: Float, dtMs: Float) -> Unit,
    onTwoFingerScroll: (dx: Float, dy: Float) -> Unit,
    onEdgeRailScroll: (dy: Float) -> Boolean,
    onTapClick: (fingerCount: Int) -> Unit,
    onPrimaryButtonChanged: (Boolean) -> Unit,
    onMiddleButtonChanged: (Boolean) -> Unit,
    onSecondaryButtonChanged: (Boolean) -> Unit,
    onBackClick: () -> Unit,
    onForwardClick: () -> Unit,
    onToggleSniper: () -> Unit,
    onToggleDragLock: () -> Unit,
    onWakeOledDim: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    fun hapticClick() {
        if (uiState.settings.hapticsEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
    }

    fun hapticTick() {
        if (uiState.settings.hapticsEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Compact Hardware Status Header
            TopHardwareStatusBar(
                connectionState = uiState.connectionState,
                powerProfile = uiState.settings.powerProfile,
                radioDutyState = uiState.telemetry.radioDutyState,
                packetsPerSecond = uiState.telemetry.packetsPerSecond,
                onHostPillClick = onOpenDevices,
                onPowerPillClick = {
                    hapticTick()
                    onCyclePowerProfile()
                }
            )

            // 2. Quick Precision & Browser Controls Row (Sniper, Drag Lock, Back, Forward)
            QuickPrecisionStrip(
                sniperActive = uiState.sniperModeActive,
                dragLockActive = uiState.dragLockActive,
                onToggleSniper = {
                    hapticTick()
                    onToggleSniper()
                },
                onToggleDragLock = {
                    hapticClick()
                    onToggleDragLock()
                },
                onBackClick = {
                    hapticClick()
                    onBackClick()
                },
                onForwardClick = {
                    hapticClick()
                    onForwardClick()
                }
            )

            // 3. Expansive OLED Multi-Touch Precision Trackpad + Dedicated Edge Scroll Rail
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (uiState.settings.leftHanded) {
                    PrecisionScrollRail(
                        onScrollDelta = { dy ->
                            if (onEdgeRailScroll(dy)) hapticTick()
                        },
                        modifier = Modifier
                            .width(48.dp)
                            .fillMaxHeight()
                    )
                }

                PrecisionTrackpadCanvas(
                    uiState = uiState,
                    onGestureStart = onGestureStart,
                    onPointerDrag = onPointerDrag,
                    onTwoFingerScroll = onTwoFingerScroll,
                    onTapClick = { fingers ->
                        hapticClick()
                        onTapClick(fingers)
                    },
                    onOpenDevices = onOpenDevices,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )

                if (!uiState.settings.leftHanded) {
                    PrecisionScrollRail(
                        onScrollDelta = { dy ->
                            if (onEdgeRailScroll(dy)) hapticTick()
                        },
                        modifier = Modifier
                            .width(48.dp)
                            .fillMaxHeight()
                    )
                }
            }

            // 4. Tactile Physical-Feel Mouse Buttons (Left / Mid / Right)
            TactileMouseButtonsRow(
                leftHanded = uiState.settings.leftHanded,
                leftPressed = uiState.activeLeftPressed,
                middlePressed = uiState.activeMiddlePressed,
                rightPressed = uiState.activeRightPressed,
                dragLocked = uiState.dragLockActive,
                onPrimaryChanged = { pressed ->
                    if (pressed) hapticClick()
                    onPrimaryButtonChanged(pressed)
                },
                onMiddleChanged = { pressed ->
                    if (pressed) hapticClick()
                    onMiddleButtonChanged(pressed)
                },
                onSecondaryChanged = { pressed ->
                    if (pressed) hapticClick()
                    onSecondaryButtonChanged(pressed)
                }
            )
        }

        // True-Black OLED Eco Auto-Dim Canopy (wakes instantaneously on any touch)
        AnimatedVisibility(
            visible = uiState.isOledDimmed,
            enter = fadeIn(tween(450)),
            exit = fadeOut(tween(120))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.90f))
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            onWakeOledDim()
                        }
                    }
                    .testTag("oled_sleep_overlay"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NightlightRound,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f),
                        modifier = Modifier.size(30.dp)
                    )
                    Text(
                        text = stringResource(R.string.oled_sleep_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TopHardwareStatusBar(
    connectionState: HidConnectionState,
    powerProfile: PowerProfile,
    radioDutyState: RadioDutyState,
    packetsPerSecond: Int,
    onHostPillClick: () -> Unit,
    onPowerPillClick: () -> Unit
) {
    val (hostText, statusColor, statusIcon) = when (connectionState) {
        is HidConnectionState.Connected -> Triple(
            connectionState.host.name,
            MaterialTheme.colorScheme.primary,
            Icons.Rounded.BluetoothConnected
        )
        is HidConnectionState.Connecting -> Triple(
            stringResource(R.string.status_connecting),
            MaterialTheme.colorScheme.tertiary,
            Icons.Rounded.Bluetooth
        )
        HidConnectionState.Ready -> Triple(
            stringResource(R.string.status_ready),
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Rounded.Bluetooth
        )
        HidConnectionState.Registering -> Triple(
            stringResource(R.string.status_ready),
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Rounded.Bluetooth
        )
        HidConnectionState.BluetoothDisabled -> Triple(
            stringResource(R.string.status_bluetooth_off),
            MaterialTheme.colorScheme.error,
            Icons.Rounded.BluetoothDisabled
        )
        HidConnectionState.PermissionRequired -> Triple(
            stringResource(R.string.status_permission_needed),
            MaterialTheme.colorScheme.tertiary,
            Icons.Rounded.Bluetooth
        )
        HidConnectionState.Unsupported -> Triple(
            stringResource(R.string.status_unsupported),
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Rounded.BluetoothDisabled
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onHostPillClick)
                .testTag("host_status_pill"),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                1.dp,
                if (connectionState is HidConnectionState.Connected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.outline
                }
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Icon(
                    imageVector = statusIcon,
                    contentDescription = stringResource(R.string.cd_host_device),
                    tint = statusColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = hostText,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        val powerColor = when (powerProfile) {
            PowerProfile.ULTRA_ECO -> MaterialTheme.colorScheme.secondary
            PowerProfile.BALANCED -> MaterialTheme.colorScheme.primary
            PowerProfile.PRO_PRECISION -> MaterialTheme.colorScheme.tertiary
        }
        val powerIcon = when (powerProfile) {
            PowerProfile.ULTRA_ECO -> Icons.Rounded.Eco
            PowerProfile.BALANCED -> Icons.Rounded.Bolt
            PowerProfile.PRO_PRECISION -> Icons.Rounded.Speed
        }
        val dutySuffix = when (radioDutyState) {
            RadioDutyState.IDLE_ZERO_TX -> "0 Hz"
            RadioDutyState.ACTIVE_BURST -> "${packetsPerSecond} Hz"
            RadioDutyState.LOCAL_PREVIEW -> "${powerProfile.maxHz} Hz"
        }

        Surface(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onPowerPillClick)
                .testTag("power_mode_pill"),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, powerColor.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = powerIcon,
                    contentDescription = stringResource(R.string.cd_power_mode),
                    tint = powerColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${powerProfile.displayName} · $dutySuffix",
                    style = MaterialTheme.typography.labelMedium,
                    color = powerColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun QuickPrecisionStrip(
    sniperActive: Boolean,
    dragLockActive: Boolean,
    onToggleSniper: () -> Unit,
    onToggleDragLock: () -> Unit,
    onBackClick: () -> Unit,
    onForwardClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ToggleActionPill(
            label = if (sniperActive) "${stringResource(R.string.chip_sniper)} 0.35×" else stringResource(R.string.chip_sniper),
            icon = Icons.Rounded.CenterFocusStrong,
            active = sniperActive,
            activeColor = MaterialTheme.colorScheme.tertiary,
            activeContainer = MaterialTheme.colorScheme.tertiaryContainer,
            onClick = onToggleSniper,
            modifier = Modifier
                .weight(1f)
                .testTag("sniper_mode_toggle")
        )

        ToggleActionPill(
            label = stringResource(R.string.chip_drag_lock),
            icon = if (dragLockActive) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
            active = dragLockActive,
            activeColor = MaterialTheme.colorScheme.primary,
            activeContainer = MaterialTheme.colorScheme.primaryContainer,
            onClick = onToggleDragLock,
            modifier = Modifier
                .weight(1f)
                .testTag("drag_lock_toggle")
        )

        MiniHardwareIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(R.string.cd_back_button),
            onClick = onBackClick,
            modifier = Modifier.testTag("mouse_back_button")
        )

        MiniHardwareIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = stringResource(R.string.cd_forward_button),
            onClick = onForwardClick,
            modifier = Modifier.testTag("mouse_forward_button")
        )
    }
}

@Composable
private fun ToggleActionPill(
    label: String,
    icon: ImageVector,
    active: Boolean,
    activeColor: Color,
    activeContainer: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (active) activeContainer else MaterialTheme.colorScheme.surface,
        animationSpec = spring(),
        label = "pillBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = spring(),
        label = "pillContent"
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) activeColor.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline,
        animationSpec = spring(),
        label = "pillBorder"
    )

    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MiniHardwareIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun PrecisionTrackpadCanvas(
    uiState: MouseUiState,
    onGestureStart: () -> Unit,
    onPointerDrag: (dx: Float, dy: Float, dtMs: Float) -> Unit,
    onTwoFingerScroll: (dx: Float, dy: Float) -> Unit,
    onTapClick: (fingerCount: Int) -> Unit,
    onOpenDevices: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTouchPoint by remember { mutableStateOf<Offset?>(null) }
    var tapRipplePoint by remember { mutableStateOf<Offset?>(null) }
    var activeFingerCount by remember { mutableStateOf(0) }

    LaunchedEffect(tapRipplePoint) {
        if (tapRipplePoint != null) {
            delay(260L)
            tapRipplePoint = null
        }
    }

    val haloAlpha by animateFloatAsState(
        targetValue = if (activeTouchPoint != null) 1f else 0f,
        animationSpec = tween(durationMillis = if (activeTouchPoint != null) 80 else 280),
        label = "touchHalo"
    )

    val accentColor = when {
        uiState.sniperModeActive -> MaterialTheme.colorScheme.tertiary
        uiState.dragLockActive -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.primary
    }

    val borderColor by animateColorAsState(
        targetValue = when {
            uiState.sniperModeActive -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)
            activeTouchPoint != null -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.outline
        },
        animationSpec = tween(180),
        label = "trackpadBorder"
    )

    val trackpadSurfaceColor = MaterialTheme.colorScheme.surfaceContainerLow
    val dotGridColor = MaterialTheme.colorScheme.outlineVariant

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(trackpadSurfaceColor)
            .border(1.2.dp, borderColor, RoundedCornerShape(22.dp))
            .testTag("precision_trackpad_surface")
            .pointerInput(uiState.settings.tapToClick, uiState.settings.leftHanded) {
                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    onGestureStart()
                    val startTime = firstDown.uptimeMillis
                    var lastTime = startTime
                    var maxPointers = 1
                    var totalMoved = 0f
                    var lastTapPos = firstDown.position
                    activeTouchPoint = firstDown.position
                    activeFingerCount = 1

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedChanges = event.changes.filter { it.pressed }
                        val pressedCount = pressedChanges.size
                        if (pressedCount > maxPointers) {
                            maxPointers = pressedCount
                        }
                        activeFingerCount = pressedCount

                        if (pressedCount == 0) {
                            val elapsed = (event.changes.firstOrNull()?.uptimeMillis ?: lastTime) - startTime
                            if (elapsed < 230L && totalMoved < 14f) {
                                tapRipplePoint = lastTapPos
                                onTapClick(maxPointers.coerceIn(1, 3))
                            }
                            activeTouchPoint = null
                            activeFingerCount = 0
                            break
                        }

                        if (event.type == PointerEventType.Move) {
                            val now = pressedChanges.first().uptimeMillis
                            val dtMs = (now - lastTime).coerceAtLeast(4L).toFloat()
                            lastTime = now

                            var sumDx = 0f
                            var sumDy = 0f
                            var avgX = 0f
                            var avgY = 0f
                            for (change in pressedChanges) {
                                val d = change.position - change.previousPosition
                                sumDx += d.x
                                sumDy += d.y
                                avgX += change.position.x
                                avgY += change.position.y
                                change.consume()
                            }
                            val dx = sumDx / pressedCount
                            val dy = sumDy / pressedCount
                            val center = Offset(avgX / pressedCount, avgY / pressedCount)
                            activeTouchPoint = center
                            lastTapPos = center
                            totalMoved += hypot(dx, dy)

                            if (pressedCount == 1 && maxPointers == 1) {
                                onPointerDrag(dx, dy, dtMs)
                            } else if (pressedCount >= 2) {
                                onTwoFingerScroll(dx, dy)
                            }
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val spacingPx = 28.dp.toPx()
            val cols = (size.width / spacingPx).toInt()
            val rows = (size.height / spacingPx).toInt()
            val startX = (size.width - cols * spacingPx) / 2f
            val startY = (size.height - rows * spacingPx) / 2f
            val touch = activeTouchPoint

            for (r in 0..rows) {
                val y = startY + r * spacingPx
                for (c in 0..cols) {
                    val x = startX + c * spacingPx
                    val proximity = if (touch != null) {
                        val dist = hypot(x - touch.x, y - touch.y)
                        (1f - dist / (110.dp.toPx())).coerceIn(0f, 1f)
                    } else 0f

                    val dotColor = if (proximity > 0.05f) {
                        accentColor.copy(alpha = 0.16f + proximity * 0.55f * haloAlpha)
                    } else {
                        dotGridColor.copy(alpha = 0.28f)
                    }
                    drawCircle(
                        color = dotColor,
                        radius = (1.1f + proximity * 1.1f).dp.toPx(),
                        center = Offset(x, y)
                    )
                }
            }

            if (touch != null && haloAlpha > 0.02f) {
                val radius = if (uiState.sniperModeActive) 54.dp.toPx() else 72.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.22f * haloAlpha),
                            accentColor.copy(alpha = 0.04f * haloAlpha),
                            Color.Transparent
                        ),
                        center = touch,
                        radius = radius
                    ),
                    radius = radius,
                    center = touch
                )
                drawCircle(
                    color = accentColor.copy(alpha = 0.75f * haloAlpha),
                    radius = 12.dp.toPx(),
                    center = touch,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            val ripple = tapRipplePoint
            if (ripple != null) {
                drawCircle(
                    color = accentColor.copy(alpha = 0.6f),
                    radius = 24.dp.toPx(),
                    center = ripple,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val dpiReadout = if (uiState.sniperModeActive) {
                "${(uiState.settings.sensitivityDpi * 0.35f).toInt()} DPI"
            } else {
                "${uiState.settings.sensitivityDpi} DPI"
            }
            Text(
                text = dpiReadout,
                style = TelemetryMonoStyle,
                color = if (uiState.sniperModeActive) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                }
            )
            Text(
                text = "·",
                style = TelemetryMonoStyle,
                color = MaterialTheme.colorScheme.outlineVariant
            )
            Text(
                text = uiState.settings.accelerationCurve.displayName.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
            )
        }

        val telemetry = uiState.telemetry
        val deltaText = when {
            activeFingerCount >= 2 -> "SCROLL ${telemetry.lastScrollV}, ${telemetry.lastScrollH}"
            telemetry.lastDx != 0 || telemetry.lastDy != 0 ->
                "Δ %+d, %+d".format(telemetry.lastDx, telemetry.lastDy)
            telemetry.radioDutyState == RadioDutyState.IDLE_ZERO_TX -> "IDLE · 0 TX"
            else -> "READY"
        }
        val deltaColor = when {
            telemetry.lastDx != 0 || telemetry.lastDy != 0 || activeFingerCount >= 2 -> accentColor
            telemetry.radioDutyState == RadioDutyState.IDLE_ZERO_TX -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        }
        Text(
            text = deltaText,
            style = TelemetryMonoStyle,
            color = deltaColor,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp)
        )

        val isConnected = uiState.connectionState is HidConnectionState.Connected
        if (!isConnected) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenDevices),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
            ) {
                Text(
                    text = stringResource(R.string.local_preview_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        } else {
            Text(
                text = stringResource(R.string.gestures_guide_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
            )
        }
    }
}

@Composable
private fun PrecisionScrollRail(
    onScrollDelta: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var isDragging by remember { mutableStateOf(false) }
    var scrollPhase by remember { mutableFloatStateOf(0f) }

    val borderColor by animateColorAsState(
        targetValue = if (isDragging) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.outline
        },
        animationSpec = tween(150),
        label = "scrollBorder"
    )
    val tickActiveColor = MaterialTheme.colorScheme.primary
    val tickIdleColor = MaterialTheme.colorScheme.outlineVariant

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .testTag("edge_scroll_rail")
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        scrollPhase = (scrollPhase + dragAmount) % 24f
                        onScrollDelta(dragAmount)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stepPx = 12.dp.toPx()
            val insetX = size.width * 0.28f
            val offsetMod = (scrollPhase % stepPx)
            var y = 24.dp.toPx() + offsetMod
            val maxY = size.height - 24.dp.toPx()
            while (y < maxY) {
                val normCenter = 1f - kotlin.math.abs((y / size.height) - 0.5f) * 2f
                val alpha = (0.18f + normCenter * 0.45f).coerceIn(0.15f, 0.75f)
                drawLine(
                    color = if (isDragging) tickActiveColor.copy(alpha = alpha) else tickIdleColor.copy(alpha = alpha * 0.8f),
                    start = Offset(insetX, y),
                    end = Offset(size.width - insetX, y),
                    strokeWidth = 1.5.dp.toPx()
                )
                y += stepPx
            }
        }
    }
}

@Composable
private fun TactileMouseButtonsRow(
    leftHanded: Boolean,
    leftPressed: Boolean,
    middlePressed: Boolean,
    rightPressed: Boolean,
    dragLocked: Boolean,
    onPrimaryChanged: (Boolean) -> Unit,
    onMiddleChanged: (Boolean) -> Unit,
    onSecondaryChanged: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val leftLabel = if (leftHanded) {
            stringResource(R.string.btn_right_click)
        } else {
            stringResource(R.string.btn_left_click)
        }
        val rightLabel = if (leftHanded) {
            stringResource(R.string.btn_left_click)
        } else {
            stringResource(R.string.btn_right_click)
        }

        HardwareMouseKeycap(
            label = leftLabel,
            subLabel = if (!leftHanded && dragLocked) "LOCKED" else null,
            pressed = if (leftHanded) rightPressed else leftPressed,
            accentWhenPressed = MaterialTheme.colorScheme.primary,
            onPressChanged = if (leftHanded) onSecondaryChanged else onPrimaryChanged,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("left_mouse_button")
        )

        HardwareMouseKeycap(
            label = stringResource(R.string.btn_middle_click),
            subLabel = null,
            pressed = middlePressed,
            accentWhenPressed = MaterialTheme.colorScheme.secondary,
            onPressChanged = onMiddleChanged,
            modifier = Modifier
                .width(68.dp)
                .fillMaxHeight()
                .testTag("middle_mouse_button")
        )

        HardwareMouseKeycap(
            label = rightLabel,
            subLabel = if (leftHanded && dragLocked) "LOCKED" else null,
            pressed = if (leftHanded) leftPressed else rightPressed,
            accentWhenPressed = MaterialTheme.colorScheme.primary,
            onPressChanged = if (leftHanded) onPrimaryChanged else onSecondaryChanged,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("right_mouse_button")
        )
    }
}

@Composable
private fun HardwareMouseKeycap(
    label: String,
    subLabel: String?,
    pressed: Boolean,
    accentWhenPressed: Color,
    onPressChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (pressed) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(75),
        label = "keycapBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (pressed) {
            accentWhenPressed.copy(alpha = 0.85f)
        } else {
            MaterialTheme.colorScheme.outline
        },
        animationSpec = tween(75),
        label = "keycapBorder"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .border(1.2.dp, borderColor, RoundedCornerShape(18.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onPressChanged(true)
                    waitForUpOrCancellation()
                    onPressChanged(false)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                ),
                color = if (pressed) accentWhenPressed else MaterialTheme.colorScheme.onSurface
            )
            if (subLabel != null) {
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentWhenPressed
                )
            }
        }
    }
}
