package com.example.core.common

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

private val Context.mtManDataStore: DataStore<Preferences> by preferencesDataStore(name = "mt_man_prefs")

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val hudMode: HudMode = HudMode.PRO,
    val hudOpacity: Float = 0.88f,
    val hudScale: Float = 1.0f,
    val hudPosX: Int = 24,
    val hudPosY: Int = 180,
    val hudShowLatency: Boolean = true,
    val hudShowJitter: Boolean = true,
    val hudShowPacketLoss: Boolean = true,
    val hudShowTemp: Boolean = true,
    val hudShowBattery: Boolean = true,
    val hudShowRam: Boolean = true,
    val hudShowRefreshRate: Boolean = true,
    val hudShowSensors: Boolean = true,
    val selectedEndpointHost: String = "1.1.1.1",
    val selectedEndpointName: String = "Cloudflare DNS",
    val selectedEndpointPort: Int = 443,
    val monitoringIntervalMs: Long = 2000L
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val HUD_MODE = stringPreferencesKey("hud_mode")
        val HUD_OPACITY = floatPreferencesKey("hud_opacity")
        val HUD_SCALE = floatPreferencesKey("hud_scale")
        val HUD_POS_X = intPreferencesKey("hud_pos_x")
        val HUD_POS_Y = intPreferencesKey("hud_pos_y")
        val HUD_SHOW_LATENCY = booleanPreferencesKey("hud_show_latency")
        val HUD_SHOW_JITTER = booleanPreferencesKey("hud_show_jitter")
        val HUD_SHOW_LOSS = booleanPreferencesKey("hud_show_loss")
        val HUD_SHOW_TEMP = booleanPreferencesKey("hud_show_temp")
        val HUD_SHOW_BATTERY = booleanPreferencesKey("hud_show_battery")
        val HUD_SHOW_RAM = booleanPreferencesKey("hud_show_ram")
        val HUD_SHOW_HZ = booleanPreferencesKey("hud_show_hz")
        val HUD_SHOW_SENSORS = booleanPreferencesKey("hud_show_sensors")
        val ENDPOINT_HOST = stringPreferencesKey("endpoint_host")
        val ENDPOINT_NAME = stringPreferencesKey("endpoint_name")
        val ENDPOINT_PORT = intPreferencesKey("endpoint_port")
        val INTERVAL_MS = intPreferencesKey("interval_ms")
    }

    val preferencesFlow: Flow<UserPreferences> = context.mtManDataStore.data.map { prefs ->
        UserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            themeMode = AppThemeMode.fromId(prefs[Keys.THEME_MODE] ?: "dark"),
            language = AppLanguage.fromTag(prefs[Keys.LANGUAGE] ?: "system"),
            hudMode = HudMode.fromId(prefs[Keys.HUD_MODE] ?: "pro"),
            hudOpacity = (prefs[Keys.HUD_OPACITY] ?: 0.88f).coerceIn(0.35f, 1.0f),
            hudScale = (prefs[Keys.HUD_SCALE] ?: 1.0f).coerceIn(0.75f, 1.35f),
            hudPosX = prefs[Keys.HUD_POS_X] ?: 24,
            hudPosY = prefs[Keys.HUD_POS_Y] ?: 180,
            hudShowLatency = prefs[Keys.HUD_SHOW_LATENCY] ?: true,
            hudShowJitter = prefs[Keys.HUD_SHOW_JITTER] ?: true,
            hudShowPacketLoss = prefs[Keys.HUD_SHOW_LOSS] ?: true,
            hudShowTemp = prefs[Keys.HUD_SHOW_TEMP] ?: true,
            hudShowBattery = prefs[Keys.HUD_SHOW_BATTERY] ?: true,
            hudShowRam = prefs[Keys.HUD_SHOW_RAM] ?: true,
            hudShowRefreshRate = prefs[Keys.HUD_SHOW_HZ] ?: true,
            hudShowSensors = prefs[Keys.HUD_SHOW_SENSORS] ?: true,
            selectedEndpointHost = prefs[Keys.ENDPOINT_HOST] ?: "1.1.1.1",
            selectedEndpointName = prefs[Keys.ENDPOINT_NAME] ?: "Cloudflare DNS",
            selectedEndpointPort = prefs[Keys.ENDPOINT_PORT] ?: 443,
            monitoringIntervalMs = (prefs[Keys.INTERVAL_MS] ?: 2000).toLong().coerceIn(500L, 10000L)
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.mtManDataStore.edit { it[Keys.ONBOARDING_DONE] = completed }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.mtManDataStore.edit { it[Keys.THEME_MODE] = mode.id }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.mtManDataStore.edit { it[Keys.LANGUAGE] = language.tag }
    }

    suspend fun setHudMode(mode: HudMode) {
        context.mtManDataStore.edit { it[Keys.HUD_MODE] = mode.id }
    }

    suspend fun setHudOpacity(opacity: Float) {
        context.mtManDataStore.edit { it[Keys.HUD_OPACITY] = opacity.coerceIn(0.35f, 1.0f) }
    }

    suspend fun setHudScale(scale: Float) {
        context.mtManDataStore.edit { it[Keys.HUD_SCALE] = scale.coerceIn(0.75f, 1.35f) }
    }

    suspend fun setHudPosition(x: Int, y: Int) {
        context.mtManDataStore.edit {
            it[Keys.HUD_POS_X] = x.coerceAtLeast(0)
            it[Keys.HUD_POS_Y] = y.coerceAtLeast(0)
        }
    }

    suspend fun updateHudMetricVisibility(
        latency: Boolean? = null,
        jitter: Boolean? = null,
        loss: Boolean? = null,
        temp: Boolean? = null,
        battery: Boolean? = null,
        ram: Boolean? = null,
        hz: Boolean? = null,
        sensors: Boolean? = null
    ) {
        context.mtManDataStore.edit { prefs ->
            latency?.let { prefs[Keys.HUD_SHOW_LATENCY] = it }
            jitter?.let { prefs[Keys.HUD_SHOW_JITTER] = it }
            loss?.let { prefs[Keys.HUD_SHOW_LOSS] = it }
            temp?.let { prefs[Keys.HUD_SHOW_TEMP] = it }
            battery?.let { prefs[Keys.HUD_SHOW_BATTERY] = it }
            ram?.let { prefs[Keys.HUD_SHOW_RAM] = it }
            hz?.let { prefs[Keys.HUD_SHOW_HZ] = it }
            sensors?.let { prefs[Keys.HUD_SHOW_SENSORS] = it }
        }
    }

    suspend fun setEndpoint(name: String, host: String, port: Int) {
        val safeHost = host.trim().take(128)
        if (safeHost.isEmpty()) return
        context.mtManDataStore.edit {
            it[Keys.ENDPOINT_NAME] = name.trim().take(64)
            it[Keys.ENDPOINT_HOST] = safeHost
            it[Keys.ENDPOINT_PORT] = port.coerceIn(1, 65535)
        }
    }

    suspend fun setMonitoringIntervalMs(intervalMs: Long) {
        context.mtManDataStore.edit { it[Keys.INTERVAL_MS] = intervalMs.toInt().coerceIn(500, 10000) }
    }
}
