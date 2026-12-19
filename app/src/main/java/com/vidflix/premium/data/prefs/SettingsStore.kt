package com.vidflix.premium.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.dataStore by preferencesDataStore(name = "rjflix_settings")

data class AppSettings(
    val themeMode: String = "PURPLE", // PURPLE, DARK, LIGHT, SYSTEM
    val accentHex: Long = 0xFFA855F7L,
    val fontScale: Float = 1.0f,
    val language: String = "en", // en, bn
    val wifiOnlyDownloads: Boolean = false,
    val lowRamMode: Boolean = false,
    val reduceAnimations: Boolean = false,
    val autoPlayNext: Boolean = true,
    val homepageUrl: String = "https://www.google.com",
    val vaultPinHash: String = "",
    val vaultAutoLockMinutes: Int = 5,
    val showShortsSection: Boolean = true,
    val showTrendingSection: Boolean = true,
    val showAiSection: Boolean = true
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_HEX = longPreferencesKey("accent_hex")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val LANGUAGE = stringPreferencesKey("language")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val LOW_RAM = booleanPreferencesKey("low_ram")
        val REDUCE_ANIM = booleanPreferencesKey("reduce_anim")
        val AUTO_PLAY = booleanPreferencesKey("auto_play")
        val HOMEPAGE = stringPreferencesKey("homepage")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val VAULT_LOCK_MIN = intPreferencesKey("vault_lock_min")
        val SHOW_SHORTS = booleanPreferencesKey("show_shorts")
        val SHOW_TRENDING = booleanPreferencesKey("show_trending")
        val SHOW_AI = booleanPreferencesKey("show_ai")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE] ?: "PURPLE",
            accentHex = prefs[Keys.ACCENT_HEX] ?: 0xFFA855F7L,
            fontScale = prefs[Keys.FONT_SCALE] ?: 1.0f,
            language = prefs[Keys.LANGUAGE] ?: "en",
            wifiOnlyDownloads = prefs[Keys.WIFI_ONLY] ?: false,
            lowRamMode = prefs[Keys.LOW_RAM] ?: false,
            reduceAnimations = prefs[Keys.REDUCE_ANIM] ?: false,
            autoPlayNext = prefs[Keys.AUTO_PLAY] ?: true,
            homepageUrl = prefs[Keys.HOMEPAGE] ?: "https://www.google.com",
            vaultPinHash = prefs[Keys.VAULT_PIN_HASH] ?: "",
            vaultAutoLockMinutes = prefs[Keys.VAULT_LOCK_MIN] ?: 5,
            showShortsSection = prefs[Keys.SHOW_SHORTS] ?: true,
            showTrendingSection = prefs[Keys.SHOW_TRENDING] ?: true,
            showAiSection = prefs[Keys.SHOW_AI] ?: true
        )
    }

    suspend fun setThemeMode(mode: String) = context.dataStore.edit { it[Keys.THEME_MODE] = mode }
    suspend fun setAccentHex(hex: Long) = context.dataStore.edit { it[Keys.ACCENT_HEX] = hex }
    suspend fun setFontScale(scale: Float) = context.dataStore.edit { it[Keys.FONT_SCALE] = scale }
    suspend fun setLanguage(lang: String) = context.dataStore.edit { it[Keys.LANGUAGE] = lang }
    suspend fun setWifiOnly(enabled: Boolean) = context.dataStore.edit { it[Keys.WIFI_ONLY] = enabled }
    suspend fun setLowRamMode(enabled: Boolean) = context.dataStore.edit { it[Keys.LOW_RAM] = enabled }
    suspend fun setReduceAnimations(enabled: Boolean) = context.dataStore.edit { it[Keys.REDUCE_ANIM] = enabled }
    suspend fun setAutoPlayNext(enabled: Boolean) = context.dataStore.edit { it[Keys.AUTO_PLAY] = enabled }
    suspend fun setHomepageUrl(url: String) = context.dataStore.edit { it[Keys.HOMEPAGE] = url }
    suspend fun setVaultPin(pin: String) = context.dataStore.edit { it[Keys.VAULT_PIN_HASH] = hashPin(pin) }
    suspend fun setVaultAutoLockMinutes(min: Int) = context.dataStore.edit { it[Keys.VAULT_LOCK_MIN] = min }
    suspend fun setHomeSection(key: String, visible: Boolean) = context.dataStore.edit {
        when (key) {
            "shorts" -> it[Keys.SHOW_SHORTS] = visible
            "trending" -> it[Keys.SHOW_TRENDING] = visible
            "ai" -> it[Keys.SHOW_AI] = visible
        }
    }

    suspend fun resetAll() = context.dataStore.edit { it.clear() }

    companion object {
        fun hashPin(pin: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(("rjflix_salt_$pin").toByteArray())
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
