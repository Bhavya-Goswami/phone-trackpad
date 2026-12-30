package com.phonetrackpad.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.phonetrackpad.app.gesture.TrackpadSettings
import com.phonetrackpad.app.gesture.RightClickMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val sensitivity = floatPreferencesKey("sensitivity")
        val acceleration = floatPreferencesKey("acceleration")
        val scrollSensitivity = floatPreferencesKey("scroll_sensitivity")
        val longPressRightClickMs = floatPreferencesKey("long_press_right_click_ms")
        val rightClickMode = stringPreferencesKey("right_click_mode")
        val naturalScroll = booleanPreferencesKey("natural_scroll")
        val haptics = booleanPreferencesKey("haptics")
        val tapToClick = booleanPreferencesKey("tap_to_click")
        val lastDevice = stringPreferencesKey("last_device")
    }

    data class AppSettings(
        val trackpad: TrackpadSettings = TrackpadSettings(),
        val hapticsEnabled: Boolean = true,
        val lastDeviceAddress: String? = null
    )

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            trackpad = TrackpadSettings(
                sensitivity = p[Keys.sensitivity] ?: 1.15f,
                acceleration = p[Keys.acceleration] ?: 0.55f,
                scrollSensitivity = p[Keys.scrollSensitivity] ?: 0.08f,
                longPressRightClickMs = (p[Keys.longPressRightClickMs] ?: 520f).toLong(),
                rightClickMode = p[Keys.rightClickMode]?.let {
                    runCatching { RightClickMode.valueOf(it) }.getOrNull()
                } ?: RightClickMode.TWO_FINGER_TAP,
                naturalScrolling = p[Keys.naturalScroll] ?: true,
                tapToClick = p[Keys.tapToClick] ?: true
            ),
            hapticsEnabled = p[Keys.haptics] ?: true,
            lastDeviceAddress = p[Keys.lastDevice]
        )
    }

    suspend fun setSensitivity(v: Float) {
        context.dataStore.edit { it[Keys.sensitivity] = v }
    }

    suspend fun setAcceleration(v: Float) {
        context.dataStore.edit { it[Keys.acceleration] = v }
    }

    suspend fun setScrollSensitivity(v: Float) {
        context.dataStore.edit { it[Keys.scrollSensitivity] = v }
    }

    suspend fun setLongPressRightClickMs(v: Long) {
        context.dataStore.edit { it[Keys.longPressRightClickMs] = v.toFloat() }
    }

    suspend fun setRightClickMode(v: RightClickMode) {
        context.dataStore.edit { it[Keys.rightClickMode] = v.name }
    }

    suspend fun setNaturalScroll(v: Boolean) {
        context.dataStore.edit { it[Keys.naturalScroll] = v }
    }

    suspend fun setHaptics(v: Boolean) {
        context.dataStore.edit { it[Keys.haptics] = v }
    }

    suspend fun setTapToClick(v: Boolean) {
        context.dataStore.edit { it[Keys.tapToClick] = v }
    }

    suspend fun setLastDevice(address: String?) {
        context.dataStore.edit {
            if (address == null) it.remove(Keys.lastDevice)
            else it[Keys.lastDevice] = address
        }
    }
}
