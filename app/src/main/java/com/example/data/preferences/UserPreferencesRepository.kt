package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AiModelProfile
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.ControlMode
import com.example.model.VoicePersona
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ariyaDataStore: DataStore<Preferences> by preferencesDataStore(name = "ariya_preferences")

data class UserPreferences(
    val userName: String = "বন্ধু",
    val language: AppLanguage = AppLanguage.BENGALI,
    val aiResponseLanguage: AppLanguage = AppLanguage.BENGALI,
    val voicePersona: VoicePersona = VoicePersona.MAYA,
    val themeMode: AppThemeMode = AppThemeMode.FUTURISTIC_NAVY,
    val controlMode: ControlMode = ControlMode.BASIC,
    val aiModelProfile: AiModelProfile = AiModelProfile.BALANCED,
    val voiceSpeedMultiplier: Float = 1.0f,
    val voicePitchMultiplier: Float = 1.0f,
    val continuousVoiceMode: Boolean = false,
    val wakeWordEnabled: Boolean = false,
    val wakeWordFeatureEnabled: Boolean = true,
    val floatingBubbleEnabled: Boolean = false,
    val appLockEnabled: Boolean = false,
    val memoryEnabled: Boolean = true,
    val sensitiveDataGuardEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val prayerCityId: String = "dhaka",
    val tradingDailyLossLimit: Double = 50.0,
    val tradingStrictMode: Boolean = true,
    val tradingOtcEnabled: Boolean = false,
    val tradingMaxEntriesPerDay: Int = 5,
    val micFeatureEnabled: Boolean = true,
    val cameraFeatureEnabled: Boolean = true,
    val contactsFeatureEnabled: Boolean = true,
    val phoneFeatureEnabled: Boolean = true,
    val screenShareFeatureEnabled: Boolean = true,
    val accessibilityFeatureEnabled: Boolean = false,
    val overlayFeatureEnabled: Boolean = true,
    val batteryOptPromptShown: Boolean = false,
    val lowBatteryAutoPauseWakeWord: Boolean = true,
    val porcupinePpnPath: String = ""
) {
    fun displayUserName(uiLanguage: AppLanguage = language): String {
        val clean = userName.trim()
        if (clean.isBlank() || clean == "বন্ধু" || clean == "Friend" || clean == "صديقي") {
            return when (uiLanguage) {
                AppLanguage.BENGALI -> "বন্ধু"
                AppLanguage.ENGLISH -> "Friend"
                AppLanguage.ARABIC -> "صديقي"
            }
        }
        return clean
    }
}

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val LANGUAGE = stringPreferencesKey("language_code")
        val AI_RESPONSE_LANGUAGE = stringPreferencesKey("ai_response_language_code")
        val VOICE_PERSONA = stringPreferencesKey("voice_persona_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CONTROL_MODE = stringPreferencesKey("control_mode")
        val AI_MODEL_PROFILE = stringPreferencesKey("ai_model_profile")
        val VOICE_SPEED = floatPreferencesKey("voice_speed_multiplier")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch_multiplier")
        val CONTINUOUS_VOICE = booleanPreferencesKey("continuous_voice_mode")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val WAKE_WORD_FEATURE = booleanPreferencesKey("feature_wake_word_enabled")
        val FLOATING_BUBBLE = booleanPreferencesKey("floating_bubble_enabled")
        val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        val MEMORY_ENABLED = booleanPreferencesKey("memory_enabled")
        val SENSITIVE_GUARD = booleanPreferencesKey("sensitive_guard_enabled")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val PRAYER_CITY_ID = stringPreferencesKey("prayer_city_id")
        val TRADING_LOSS_LIMIT = doublePreferencesKey("trading_daily_loss_limit")
        val TRADING_STRICT_MODE = booleanPreferencesKey("trading_strict_mode")
        val TRADING_OTC_ENABLED = booleanPreferencesKey("trading_otc_enabled")
        val TRADING_MAX_ENTRIES = intPreferencesKey("trading_max_entries_per_day")
        val MIC_FEATURE = booleanPreferencesKey("feature_mic_enabled")
        val CAMERA_FEATURE = booleanPreferencesKey("feature_camera_enabled")
        val CONTACTS_FEATURE = booleanPreferencesKey("feature_contacts_enabled")
        val PHONE_FEATURE = booleanPreferencesKey("feature_phone_enabled")
        val SCREEN_SHARE_FEATURE = booleanPreferencesKey("feature_screen_share_enabled")
        val ACCESSIBILITY_FEATURE = booleanPreferencesKey("feature_accessibility_enabled")
        val OVERLAY_FEATURE = booleanPreferencesKey("feature_overlay_enabled")
        val BATTERY_OPT_PROMPT_SHOWN = booleanPreferencesKey("battery_opt_prompt_shown")
        val LOW_BATTERY_AUTO_PAUSE = booleanPreferencesKey("low_battery_auto_pause_wake_word")
        val PORCUPINE_PPN_PATH = stringPreferencesKey("porcupine_ppn_path")
    }

    val preferences: Flow<UserPreferences> = context.ariyaDataStore.data.map { prefs ->
        val uiLang = AppLanguage.fromCode(prefs[Keys.LANGUAGE] ?: AppLanguage.BENGALI.code)
        val aiLang = prefs[Keys.AI_RESPONSE_LANGUAGE]?.let { AppLanguage.fromCode(it) } ?: uiLang
        UserPreferences(
            userName = prefs[Keys.USER_NAME] ?: "বন্ধু",
            language = uiLang,
            aiResponseLanguage = aiLang,
            voicePersona = VoicePersona.fromId(prefs[Keys.VOICE_PERSONA] ?: VoicePersona.MAYA.id),
            themeMode = AppThemeMode.fromId(prefs[Keys.THEME_MODE] ?: AppThemeMode.FUTURISTIC_NAVY.id),
            controlMode = ControlMode.fromId(prefs[Keys.CONTROL_MODE] ?: ControlMode.BASIC.id),
            aiModelProfile = AiModelProfile.fromId(prefs[Keys.AI_MODEL_PROFILE] ?: AiModelProfile.BALANCED.id),
            voiceSpeedMultiplier = (prefs[Keys.VOICE_SPEED] ?: 1.0f).coerceIn(0.6f, 1.5f),
            voicePitchMultiplier = (prefs[Keys.VOICE_PITCH] ?: 1.0f).coerceIn(0.7f, 1.4f),
            continuousVoiceMode = prefs[Keys.CONTINUOUS_VOICE] ?: false,
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            wakeWordFeatureEnabled = prefs[Keys.WAKE_WORD_FEATURE] ?: true,
            floatingBubbleEnabled = prefs[Keys.FLOATING_BUBBLE] ?: false,
            appLockEnabled = prefs[Keys.APP_LOCK] ?: false,
            memoryEnabled = prefs[Keys.MEMORY_ENABLED] ?: true,
            sensitiveDataGuardEnabled = prefs[Keys.SENSITIVE_GUARD] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            prayerCityId = prefs[Keys.PRAYER_CITY_ID] ?: "dhaka",
            tradingDailyLossLimit = prefs[Keys.TRADING_LOSS_LIMIT] ?: 50.0,
            tradingStrictMode = prefs[Keys.TRADING_STRICT_MODE] ?: true,
            tradingOtcEnabled = prefs[Keys.TRADING_OTC_ENABLED] ?: false,
            tradingMaxEntriesPerDay = (prefs[Keys.TRADING_MAX_ENTRIES] ?: 5).coerceIn(1, 5),
            micFeatureEnabled = prefs[Keys.MIC_FEATURE] ?: true,
            cameraFeatureEnabled = prefs[Keys.CAMERA_FEATURE] ?: true,
            contactsFeatureEnabled = prefs[Keys.CONTACTS_FEATURE] ?: true,
            phoneFeatureEnabled = prefs[Keys.PHONE_FEATURE] ?: true,
            screenShareFeatureEnabled = prefs[Keys.SCREEN_SHARE_FEATURE] ?: true,
            accessibilityFeatureEnabled = prefs[Keys.ACCESSIBILITY_FEATURE] ?: false,
            overlayFeatureEnabled = prefs[Keys.OVERLAY_FEATURE] ?: true,
            batteryOptPromptShown = prefs[Keys.BATTERY_OPT_PROMPT_SHOWN] ?: false,
            lowBatteryAutoPauseWakeWord = prefs[Keys.LOW_BATTERY_AUTO_PAUSE] ?: true,
            porcupinePpnPath = prefs[Keys.PORCUPINE_PPN_PATH] ?: ""
        )
    }

    suspend fun setUserName(name: String) {
        context.ariyaDataStore.edit { it[Keys.USER_NAME] = name.trim().ifEmpty { "বন্ধু" } }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.ariyaDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setAiResponseLanguage(language: AppLanguage) {
        context.ariyaDataStore.edit { it[Keys.AI_RESPONSE_LANGUAGE] = language.code }
    }

    suspend fun setVoicePersona(persona: VoicePersona) {
        context.ariyaDataStore.edit { it[Keys.VOICE_PERSONA] = persona.id }
    }

    suspend fun setThemeMode(themeMode: AppThemeMode) {
        context.ariyaDataStore.edit { it[Keys.THEME_MODE] = themeMode.id }
    }

    suspend fun setControlMode(mode: ControlMode) {
        context.ariyaDataStore.edit { it[Keys.CONTROL_MODE] = mode.id }
    }

    suspend fun setAiModelProfile(profile: AiModelProfile) {
        context.ariyaDataStore.edit { it[Keys.AI_MODEL_PROFILE] = profile.id }
    }

    suspend fun setVoiceTuning(speed: Float, pitch: Float) {
        context.ariyaDataStore.edit {
            it[Keys.VOICE_SPEED] = speed.coerceIn(0.6f, 1.5f)
            it[Keys.VOICE_PITCH] = pitch.coerceIn(0.7f, 1.4f)
        }
    }

    suspend fun setContinuousVoiceMode(enabled: Boolean) {
        context.ariyaDataStore.edit { it[Keys.CONTINUOUS_VOICE] = enabled }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.ariyaDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setBatteryOptPromptShown(shown: Boolean = true) {
        context.ariyaDataStore.edit { it[Keys.BATTERY_OPT_PROMPT_SHOWN] = shown }
    }

    suspend fun setLowBatteryAutoPauseWakeWord(enabled: Boolean) {
        context.ariyaDataStore.edit { it[Keys.LOW_BATTERY_AUTO_PAUSE] = enabled }
    }

    suspend fun setPorcupinePpnPath(path: String) {
        context.ariyaDataStore.edit { it[Keys.PORCUPINE_PPN_PATH] = path.trim() }
    }

    suspend fun setFloatingBubbleEnabled(enabled: Boolean) {
        context.ariyaDataStore.edit { it[Keys.FLOATING_BUBBLE] = enabled }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.ariyaDataStore.edit { it[Keys.APP_LOCK] = enabled }
    }

    suspend fun setMemoryEnabled(enabled: Boolean) {
        context.ariyaDataStore.edit { it[Keys.MEMORY_ENABLED] = enabled }
    }

    suspend fun setSensitiveDataGuardEnabled(enabled: Boolean) {
        context.ariyaDataStore.edit { it[Keys.SENSITIVE_GUARD] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.ariyaDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setPrayerCityId(cityId: String) {
        context.ariyaDataStore.edit { it[Keys.PRAYER_CITY_ID] = cityId }
    }

    suspend fun setFeatureToggle(featureKey: String, enabled: Boolean) {
        context.ariyaDataStore.edit { prefs ->
            when (featureKey) {
                "mic" -> prefs[Keys.MIC_FEATURE] = enabled
                "wake_word" -> prefs[Keys.WAKE_WORD_FEATURE] = enabled
                "camera" -> prefs[Keys.CAMERA_FEATURE] = enabled
                "contacts" -> prefs[Keys.CONTACTS_FEATURE] = enabled
                "phone" -> prefs[Keys.PHONE_FEATURE] = enabled
                "screen_share" -> prefs[Keys.SCREEN_SHARE_FEATURE] = enabled
                "accessibility" -> prefs[Keys.ACCESSIBILITY_FEATURE] = enabled
                "overlay" -> prefs[Keys.OVERLAY_FEATURE] = enabled
            }
        }
    }

    suspend fun updateTradingSettings(
        dailyLossLimit: Double,
        strictMode: Boolean,
        otcEnabled: Boolean,
        maxEntriesPerDay: Int
    ) {
        context.ariyaDataStore.edit { prefs ->
            prefs[Keys.TRADING_LOSS_LIMIT] = dailyLossLimit.coerceAtLeast(1.0)
            prefs[Keys.TRADING_STRICT_MODE] = strictMode
            prefs[Keys.TRADING_OTC_ENABLED] = otcEnabled
            prefs[Keys.TRADING_MAX_ENTRIES] = maxEntriesPerDay.coerceIn(1, 5)
        }
    }

    suspend fun resetAll() {
        context.ariyaDataStore.edit { it.clear() }
    }
}
