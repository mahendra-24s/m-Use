package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.mouseDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "glidehid_mouse_settings"
)

enum class PowerProfile(
    val displayName: String,
    val frameIntervalMs: Long,
    val maxHz: Int,
    val radioSavingsBadge: String,
    val summary: String
) {
    ULTRA_ECO(
        displayName = "Ultra Eco",
        frameIntervalMs = 22L,
        maxHz = 45,
        radioSavingsBadge = "Lowest TX",
        summary = "45 Hz coalesced packets · Instant 0 Hz idle sleep"
    ),
    BALANCED(
        displayName = "Balanced",
        frameIntervalMs = 16L,
        maxHz = 62,
        radioSavingsBadge = "Optimal",
        summary = "62 Hz crisp response · Adaptive zero-idle radio"
    ),
    PRO_PRECISION(
        displayName = "Pro Burst",
        frameIntervalMs = 8L,
        maxHz = 125,
        radioSavingsBadge = "125 Hz Burst",
        summary = "125 Hz peak burst on move · Drops to 0 Hz at rest"
    )
}

enum class AccelerationCurve(
    val displayName: String,
    val summary: String
) {
    LINEAR(
        displayName = "Linear",
        summary = "Pure 1:1 raw tracking across all speeds"
    ),
    PRECISION_S(
        displayName = "Precision S",
        summary = "Micro-damped slow aim with smooth glide acceleration"
    ),
    ADAPTIVE_FLICK(
        displayName = "Adaptive Flick",
        summary = "Extended dynamic range for ultrawide & multi-monitor setups"
    )
}

data class MouseSettings(
    val powerProfile: PowerProfile = PowerProfile.BALANCED,
    val sensitivityDpi: Int = 1400,
    val accelerationCurve: AccelerationCurve = AccelerationCurve.PRECISION_S,
    val scrollSpeed: Float = 1.0f,
    val jitterFilterEnabled: Boolean = true,
    val naturalScroll: Boolean = true,
    val tapToClick: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val leftHanded: Boolean = false,
    val oledDimSeconds: Int = 30,
    val keepScreenOn: Boolean = true,
    val lastHostAddress: String = ""
)

class MousePreferencesRepository(private val context: Context) {

    private object Keys {
        val POWER_PROFILE = stringPreferencesKey("power_profile")
        val SENSITIVITY_DPI = intPreferencesKey("sensitivity_dpi")
        val ACCEL_CURVE = stringPreferencesKey("accel_curve")
        val SCROLL_SPEED = floatPreferencesKey("scroll_speed")
        val JITTER_FILTER = booleanPreferencesKey("jitter_filter")
        val NATURAL_SCROLL = booleanPreferencesKey("natural_scroll")
        val TAP_TO_CLICK = booleanPreferencesKey("tap_to_click")
        val HAPTICS = booleanPreferencesKey("haptics")
        val LEFT_HANDED = booleanPreferencesKey("left_handed")
        val OLED_DIM_SECONDS = intPreferencesKey("oled_dim_seconds")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val LAST_HOST_ADDRESS = stringPreferencesKey("last_host_address")
    }

    val settingsFlow: Flow<MouseSettings> = context.mouseDataStore.data.map { prefs ->
        val profileName = prefs[Keys.POWER_PROFILE] ?: PowerProfile.BALANCED.name
        val curveName = prefs[Keys.ACCEL_CURVE] ?: AccelerationCurve.PRECISION_S.name
        MouseSettings(
            powerProfile = runCatching { PowerProfile.valueOf(profileName) }
                .getOrDefault(PowerProfile.BALANCED),
            sensitivityDpi = (prefs[Keys.SENSITIVITY_DPI] ?: 1400).coerceIn(400, 3200),
            accelerationCurve = runCatching { AccelerationCurve.valueOf(curveName) }
                .getOrDefault(AccelerationCurve.PRECISION_S),
            scrollSpeed = (prefs[Keys.SCROLL_SPEED] ?: 1.0f).coerceIn(0.4f, 2.5f),
            jitterFilterEnabled = prefs[Keys.JITTER_FILTER] ?: true,
            naturalScroll = prefs[Keys.NATURAL_SCROLL] ?: true,
            tapToClick = prefs[Keys.TAP_TO_CLICK] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            leftHanded = prefs[Keys.LEFT_HANDED] ?: false,
            oledDimSeconds = prefs[Keys.OLED_DIM_SECONDS] ?: 30,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            lastHostAddress = prefs[Keys.LAST_HOST_ADDRESS] ?: ""
        )
    }

    suspend fun updatePowerProfile(profile: PowerProfile) {
        context.mouseDataStore.edit { it[Keys.POWER_PROFILE] = profile.name }
    }

    suspend fun updateSensitivityDpi(dpi: Int) {
        context.mouseDataStore.edit { it[Keys.SENSITIVITY_DPI] = dpi.coerceIn(400, 3200) }
    }

    suspend fun updateAccelerationCurve(curve: AccelerationCurve) {
        context.mouseDataStore.edit { it[Keys.ACCEL_CURVE] = curve.name }
    }

    suspend fun updateScrollSpeed(speed: Float) {
        context.mouseDataStore.edit { it[Keys.SCROLL_SPEED] = speed.coerceIn(0.4f, 2.5f) }
    }

    suspend fun updateJitterFilter(enabled: Boolean) {
        context.mouseDataStore.edit { it[Keys.JITTER_FILTER] = enabled }
    }

    suspend fun updateNaturalScroll(enabled: Boolean) {
        context.mouseDataStore.edit { it[Keys.NATURAL_SCROLL] = enabled }
    }

    suspend fun updateTapToClick(enabled: Boolean) {
        context.mouseDataStore.edit { it[Keys.TAP_TO_CLICK] = enabled }
    }

    suspend fun updateHaptics(enabled: Boolean) {
        context.mouseDataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun updateLeftHanded(enabled: Boolean) {
        context.mouseDataStore.edit { it[Keys.LEFT_HANDED] = enabled }
    }

    suspend fun updateOledDimSeconds(seconds: Int) {
        context.mouseDataStore.edit { it[Keys.OLED_DIM_SECONDS] = seconds }
    }

    suspend fun updateKeepScreenOn(enabled: Boolean) {
        context.mouseDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun updateLastHostAddress(address: String) {
        context.mouseDataStore.edit { it[Keys.LAST_HOST_ADDRESS] = address }
    }

    suspend fun resetDefaults() {
        context.mouseDataStore.edit { prefs ->
            val savedHost = prefs[Keys.LAST_HOST_ADDRESS] ?: ""
            prefs.clear()
            if (savedHost.isNotEmpty()) {
                prefs[Keys.LAST_HOST_ADDRESS] = savedHost
            }
        }
    }
}
