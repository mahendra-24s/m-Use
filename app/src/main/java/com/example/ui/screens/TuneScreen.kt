package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccelerationCurve
import com.example.data.MouseSettings
import com.example.data.PowerProfile
import com.example.engine.PointerPhysicsEngine
import com.example.ui.theme.TelemetryMonoStyle
import kotlin.math.roundToInt

@Composable
fun TuneScreen(
    settings: MouseSettings,
    onPowerProfileSelected: (PowerProfile) -> Unit,
    onSensitivityChanged: (Int) -> Unit,
    onCurveSelected: (AccelerationCurve) -> Unit,
    onScrollSpeedChanged: (Float) -> Unit,
    onJitterFilterChanged: (Boolean) -> Unit,
    onNaturalScrollChanged: (Boolean) -> Unit,
    onTapToClickChanged: (Boolean) -> Unit,
    onHapticsChanged: (Boolean) -> Unit,
    onLeftHandedChanged: (Boolean) -> Unit,
    onOledDimSecondsChanged: (Int) -> Unit,
    onKeepScreenOnChanged: (Boolean) -> Unit,
    onResetDefaults: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.tune_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.tune_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1. Power & Polling Profile Selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.section_power_profile),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    PowerProfile.entries.forEach { profile ->
                        PowerProfileCard(
                            profile = profile,
                            selected = settings.powerProfile == profile,
                            onClick = { onPowerProfileSelected(profile) }
                        )
                    }
                }
            }

            // 2. Pointer Precision & Live Velocity Curve
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.section_tracking),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.label_sensitivity),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${settings.sensitivityDpi} DPI",
                                        style = TelemetryMonoStyle,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Slider(
                                    value = settings.sensitivityDpi.toFloat(),
                                    onValueChange = { raw ->
                                        val snapped = (raw / 100f).roundToInt() * 100
                                        onSensitivityChanged(snapped)
                                    },
                                    valueRange = 400f..3200f,
                                    steps = 27,
                                    colors = SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.primary,
                                        activeTrackColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("dpi_slider")
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = stringResource(R.string.label_accel_curve),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AccelerationCurve.entries.forEach { curve ->
                                        val selected = settings.accelerationCurve == curve
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onCurveSelected(curve) }
                                                .testTag("curve_${curve.name.lowercase()}"),
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            border = BorderStroke(
                                                1.dp,
                                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                            )
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                                Text(
                                                    text = curve.displayName,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }

                                AccelerationCurveGraph(
                                    curve = settings.accelerationCurve,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(110.dp)
                                )

                                Text(
                                    text = settings.accelerationCurve.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.label_scroll_speed),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "%.1f×".format(settings.scrollSpeed),
                                        style = TelemetryMonoStyle,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Slider(
                                    value = settings.scrollSpeed,
                                    onValueChange = { raw ->
                                        val snapped = (raw * 10f).roundToInt() / 10f
                                        onScrollSpeedChanged(snapped)
                                    },
                                    valueRange = 0.4f..2.4f,
                                    steps = 19,
                                    modifier = Modifier.testTag("scroll_speed_slider")
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                            SettingSwitchRow(
                                title = stringResource(R.string.label_jitter_filter),
                                subtitle = stringResource(R.string.desc_jitter_filter),
                                checked = settings.jitterFilterEnabled,
                                onCheckedChange = onJitterFilterChanged,
                                testTag = "jitter_filter_switch"
                            )
                        }
                    }
                }
            }

            // 3. Ergonomics & OLED Display Saving
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.section_ergonomics),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(R.string.label_oled_dim),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.desc_oled_dim),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val options = listOf(0 to "Off", 15 to "15s", 30 to "30s", 60 to "60s")
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    options.forEach { (secs, label) ->
                                        val selected = settings.oledDimSeconds == secs
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onOledDimSecondsChanged(secs) }
                                                .testTag("oled_dim_$secs"),
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            border = BorderStroke(
                                                1.dp,
                                                if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                                            )
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.secondary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                            SettingSwitchRow(
                                title = stringResource(R.string.label_tap_to_click),
                                subtitle = stringResource(R.string.desc_tap_to_click),
                                checked = settings.tapToClick,
                                onCheckedChange = onTapToClickChanged,
                                testTag = "tap_to_click_switch"
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                            SettingSwitchRow(
                                title = stringResource(R.string.label_natural_scroll),
                                subtitle = stringResource(R.string.desc_natural_scroll),
                                checked = settings.naturalScroll,
                                onCheckedChange = onNaturalScrollChanged,
                                testTag = "natural_scroll_switch"
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                            SettingSwitchRow(
                                title = stringResource(R.string.label_haptics),
                                subtitle = stringResource(R.string.desc_haptics),
                                checked = settings.hapticsEnabled,
                                onCheckedChange = onHapticsChanged,
                                testTag = "haptics_switch"
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                            SettingSwitchRow(
                                title = stringResource(R.string.label_left_handed),
                                subtitle = stringResource(R.string.desc_left_handed),
                                checked = settings.leftHanded,
                                onCheckedChange = onLeftHandedChanged,
                                testTag = "left_handed_switch"
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                            SettingSwitchRow(
                                title = stringResource(R.string.label_keep_screen_on),
                                subtitle = stringResource(R.string.desc_keep_screen_on),
                                checked = settings.keepScreenOn,
                                onCheckedChange = onKeepScreenOnChanged,
                                testTag = "keep_screen_on_switch"
                            )
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onResetDefaults,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("reset_defaults_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(text = stringResource(R.string.action_reset_defaults))
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun PowerProfileCard(
    profile: PowerProfile,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accent = when (profile) {
        PowerProfile.ULTRA_ECO -> MaterialTheme.colorScheme.secondary
        PowerProfile.BALANCED -> MaterialTheme.colorScheme.primary
        PowerProfile.PRO_PRECISION -> MaterialTheme.colorScheme.tertiary
    }
    val container = when (profile) {
        PowerProfile.ULTRA_ECO -> MaterialTheme.colorScheme.secondaryContainer
        PowerProfile.BALANCED -> MaterialTheme.colorScheme.primaryContainer
        PowerProfile.PRO_PRECISION -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val icon = when (profile) {
        PowerProfile.ULTRA_ECO -> Icons.Rounded.Eco
        PowerProfile.BALANCED -> Icons.Rounded.Bolt
        PowerProfile.PRO_PRECISION -> Icons.Rounded.Speed
    }

    val bgColor by animateColorAsState(
        targetValue = if (selected) container.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surface,
        animationSpec = spring(),
        label = "profileBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accent else MaterialTheme.colorScheme.outline,
        animationSpec = spring(),
        label = "profileBorder"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("power_profile_${profile.name.lowercase()}"),
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) accent.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = profile.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accent.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = profile.radioSavingsBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = profile.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AccelerationCurveGraph(
    curve: AccelerationCurve,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outline
    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLow

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(surfaceBg)
            .padding(12.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            for (i in 1..3) {
                val y = h * (i / 4f)
                drawLine(
                    color = gridColor.copy(alpha = 0.45f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
                val x = w * (i / 4f)
                drawLine(
                    color = gridColor.copy(alpha = 0.35f),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val samples = 48
            val maxSpeed = 3.6f
            val maxGain = 3.5f

            val strokePath = Path()
            val fillPath = Path()

            for (i in 0..samples) {
                val t = i / samples.toFloat()
                val speed = t * maxSpeed
                val gain = PointerPhysicsEngine.evaluateCurveGain(speed, curve)
                val x = t * w
                val y = h - ((gain / maxGain).coerceIn(0.06f, 0.96f) * h)
                if (i == 0) {
                    strokePath.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    strokePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(w, h)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        lineColor.copy(alpha = 0.25f),
                        Color.Transparent
                    )
                )
            )
            drawPath(
                path = strokePath,
                color = lineColor,
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Text(
            text = "GAIN ×3.4",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.align(Alignment.TopStart)
        )
        Text(
            text = "SWIPE VELOCITY →",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.align(Alignment.BottomEnd)
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
