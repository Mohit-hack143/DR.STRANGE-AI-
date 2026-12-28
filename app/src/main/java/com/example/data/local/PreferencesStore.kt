package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sanctumDataStore: DataStore<Preferences> by preferencesDataStore(name = "sanctum_prefs")

data class SanctumSettings(
    val wakeWord: String = "Hey Strange",
    val wakeWordEnabled: Boolean = false,
    val lockScreenListenEnabled: Boolean = true,
    val wakeSensitivity: Float = 0.55f, // 0.1 low .. 1.0 ultra-sensitive
    val preferOfflineSpeech: Boolean = true,
    val soundEffectsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val ttsEnabled: Boolean = true,
    val ttsSpeechRate: Float = 0.96f,
    val ttsPitch: Float = 1.0f,
    val voiceLanguage: String = "AUTO", // "AUTO" (Hindi + EN), "EN", "HI"
    val callerAnnouncerEnabled: Boolean = true,
    val spamAutoBlockEnabled: Boolean = true,
    val blockUnknownNumbers: Boolean = false,
    val keepCpuAwakeWhenLocked: Boolean = true,
    val remoteServerEnabled: Boolean = false,
    val remoteServerPort: Int = 8080,
    val adminPin: String = "482910",
    val adminName: String = "Device Admin",
    val adminPhone: String = "",
    val lostRecoveryMessage: String = "This phone is lost. Please tap Talk to Admin below to contact the owner immediately.",
    val lastRemoteHostUrl: String = ""
)

class PreferencesStore(private val context: Context) {
    private object Keys {
        val WAKE_WORD = stringPreferencesKey("wake_word")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val LOCK_SCREEN_LISTEN = booleanPreferencesKey("lock_screen_listen")
        val WAKE_SENSITIVITY = floatPreferencesKey("wake_sensitivity")
        val PREFER_OFFLINE = booleanPreferencesKey("prefer_offline")
        val SOUND_EFFECTS = booleanPreferencesKey("sound_effects")
        val HAPTICS = booleanPreferencesKey("haptics")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val TTS_RATE = floatPreferencesKey("tts_rate")
        val TTS_PITCH = floatPreferencesKey("tts_pitch")
        val VOICE_LANG = stringPreferencesKey("voice_lang")
        val CALLER_ANNOUNCER = booleanPreferencesKey("caller_announcer")
        val SPAM_AUTO_BLOCK = booleanPreferencesKey("spam_auto_block")
        val BLOCK_UNKNOWN = booleanPreferencesKey("block_unknown")
        val KEEP_CPU_AWAKE = booleanPreferencesKey("keep_cpu_awake")
        val REMOTE_SERVER_ENABLED = booleanPreferencesKey("remote_server_enabled")
        val REMOTE_SERVER_PORT = stringPreferencesKey("remote_server_port")
        val ADMIN_PIN = stringPreferencesKey("admin_pin")
        val ADMIN_NAME = stringPreferencesKey("admin_name")
        val ADMIN_PHONE = stringPreferencesKey("admin_phone")
        val LOST_MESSAGE = stringPreferencesKey("lost_message")
        val LAST_REMOTE_HOST_URL = stringPreferencesKey("last_remote_host_url")
    }

    val settingsFlow: Flow<SanctumSettings> = context.sanctumDataStore.data.map { prefs ->
        SanctumSettings(
            wakeWord = prefs[Keys.WAKE_WORD] ?: "Hey Strange",
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            lockScreenListenEnabled = prefs[Keys.LOCK_SCREEN_LISTEN] ?: true,
            wakeSensitivity = prefs[Keys.WAKE_SENSITIVITY] ?: 0.55f,
            preferOfflineSpeech = prefs[Keys.PREFER_OFFLINE] ?: true,
            soundEffectsEnabled = prefs[Keys.SOUND_EFFECTS] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
            ttsSpeechRate = prefs[Keys.TTS_RATE] ?: 0.96f,
            ttsPitch = prefs[Keys.TTS_PITCH] ?: 1.0f,
            voiceLanguage = prefs[Keys.VOICE_LANG] ?: "AUTO",
            callerAnnouncerEnabled = prefs[Keys.CALLER_ANNOUNCER] ?: true,
            spamAutoBlockEnabled = prefs[Keys.SPAM_AUTO_BLOCK] ?: true,
            blockUnknownNumbers = prefs[Keys.BLOCK_UNKNOWN] ?: false,
            keepCpuAwakeWhenLocked = prefs[Keys.KEEP_CPU_AWAKE] ?: true,
            remoteServerEnabled = prefs[Keys.REMOTE_SERVER_ENABLED] ?: false,
            remoteServerPort = prefs[Keys.REMOTE_SERVER_PORT]?.toIntOrNull()?.coerceIn(1024, 65535) ?: 8080,
            adminPin = prefs[Keys.ADMIN_PIN] ?: "482910",
            adminName = prefs[Keys.ADMIN_NAME] ?: "Device Admin",
            adminPhone = prefs[Keys.ADMIN_PHONE] ?: "",
            lostRecoveryMessage = prefs[Keys.LOST_MESSAGE]
                ?: "This phone is lost. Please tap Talk to Admin below to contact the owner immediately.",
            lastRemoteHostUrl = prefs[Keys.LAST_REMOTE_HOST_URL] ?: ""
        )
    }

    suspend fun updateWakeWord(word: String) {
        context.sanctumDataStore.edit { it[Keys.WAKE_WORD] = word.trim().ifBlank { "Hey Strange" } }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.sanctumDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setLockScreenListen(enabled: Boolean) {
        context.sanctumDataStore.edit { it[Keys.LOCK_SCREEN_LISTEN] = enabled }
    }

    suspend fun setWakeSensitivity(value: Float) {
        context.sanctumDataStore.edit { it[Keys.WAKE_SENSITIVITY] = value.coerceIn(0.1f, 1.0f) }
    }

    suspend fun setPreferOfflineSpeech(enabled: Boolean) {
        context.sanctumDataStore.edit { it[Keys.PREFER_OFFLINE] = enabled }
    }

    suspend fun setSoundEffectsEnabled(enabled: Boolean) {
        context.sanctumDataStore.edit { it[Keys.SOUND_EFFECTS] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.sanctumDataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setTtsEnabled(enabled: Boolean) {
        context.sanctumDataStore.edit { it[Keys.TTS_ENABLED] = enabled }
    }

    suspend fun setTtsSpeechRate(rate: Float) {
        context.sanctumDataStore.edit { it[Keys.TTS_RATE] = rate.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setTtsPitch(pitch: Float) {
        context.sanctumDataStore.edit { it[Keys.TTS_PITCH] = pitch.coerceIn(0.6f, 1.4f) }
    }

    suspend fun setVoiceLanguage(lang: String) {
        context.sanctumDataStore.edit { it[Keys.VOICE_LANG] = lang }
    }

    suspend fun setCallerAnnouncerEnabled(enabled: Boolean) {
        context.sanctumDataStore.edit { it[Keys.CALLER_ANNOUNCER] = enabled }
    }

    suspend fun setSpamAutoBlockEnabled(enabled: Boolean) {
        context.sanctumDataStore.edit { it[Keys.SPAM_AUTO_BLOCK] = enabled }
    }

    suspend fun setBlockUnknownNumbers(enabled: Boolean) {
        context.sanctumDataStore.edit { it[Keys.BLOCK_UNKNOWN] = enabled }
    }

    suspend fun setKeepCpuAwake(enabled: Boolean) {
        context.sanctumDataStore.edit { it[Keys.KEEP_CPU_AWAKE] = enabled }
    }

    suspend fun setRemoteServerEnabled(enabled: Boolean) {
        context.sanctumDataStore.edit { it[Keys.REMOTE_SERVER_ENABLED] = enabled }
    }

    suspend fun setAdminPin(pin: String) {
        val clean = pin.filter { it.isDigit() }.take(8).ifBlank { "482910" }
        context.sanctumDataStore.edit { it[Keys.ADMIN_PIN] = clean }
    }

    suspend fun setAdminProfile(name: String, phone: String, message: String) {
        context.sanctumDataStore.edit {
            it[Keys.ADMIN_NAME] = name.trim().ifBlank { "Device Admin" }
            it[Keys.ADMIN_PHONE] = phone.trim()
            it[Keys.LOST_MESSAGE] = message.trim()
                .ifBlank { "This phone is lost. Please tap Talk to Admin below to contact the owner immediately." }
        }
    }

    suspend fun setLastRemoteHostUrl(url: String) {
        context.sanctumDataStore.edit { it[Keys.LAST_REMOTE_HOST_URL] = url.trim() }
    }
}
