package com.smartagrocare.ai.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

data class AppSettings(
    val fontScale: String = "M",
    val modelTier: String = "auto",
    val pestDetection: Boolean = false,
    val ttsAutoplay: Boolean = false,
    val gps: Boolean = false,
    val demoMode: Boolean = false,
) {
    /** S=100%, M=115%, L=130%, XL=145%. */
    val fontScaleFactor: Float
        get() = when (fontScale) {
            "S" -> 1.0f
            "L" -> 1.3f
            "XL" -> 1.45f
            else -> 1.15f
        }
}

class AppPrefs(private val context: Context) {

    private val languageKey = stringPreferencesKey("language")
    private val fontKey = stringPreferencesKey("font_scale")
    private val tierKey = stringPreferencesKey("model_tier")
    private val pestKey = booleanPreferencesKey("pest_detection")
    private val ttsKey = booleanPreferencesKey("tts_autoplay")
    private val gpsKey = booleanPreferencesKey("gps")
    private val demoKey = booleanPreferencesKey("demo_mode")

    /** Emits "" when no language is saved yet (first launch). */
    val language: Flow<String> =
        context.dataStore.data.map { it[languageKey] ?: "" }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            fontScale = p[fontKey] ?: "M",
            modelTier = p[tierKey] ?: "auto",
            pestDetection = p[pestKey] ?: false,
            ttsAutoplay = p[ttsKey] ?: false,
            gps = p[gpsKey] ?: false,
            demoMode = p[demoKey] ?: false,
        )
    }

    suspend fun setLanguage(tag: String) {
        context.dataStore.edit { it[languageKey] = tag }
    }

    suspend fun setFontScale(value: String) {
        context.dataStore.edit { it[fontKey] = value }
    }

    suspend fun setModelTier(value: String) {
        context.dataStore.edit { it[tierKey] = value }
    }

    suspend fun setPestDetection(value: Boolean) {
        context.dataStore.edit { it[pestKey] = value }
    }

    suspend fun setTtsAutoplay(value: Boolean) {
        context.dataStore.edit { it[ttsKey] = value }
    }

    suspend fun setGps(value: Boolean) {
        context.dataStore.edit { it[gpsKey] = value }
    }

    suspend fun setDemoMode(value: Boolean) {
        context.dataStore.edit { it[demoKey] = value }
    }
}
