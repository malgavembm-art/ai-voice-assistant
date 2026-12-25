package com.assistant.aivoice.data

import android.content.Context
import android.content.SharedPreferences

class PreferencesManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("ai_voice_assistant_prefs", Context.MODE_PRIVATE)

    var geminiApiKey: String
        get() = prefs.getString(KEY_GEMINI_API, "") ?: ""
        set(value) = prefs.edit().putString(KEY_GEMINI_API, value.trim()).apply()

    var selectedModel: String
        get() = prefs.getString(KEY_SELECTED_MODEL, "auto") ?: "auto"
        set(value) = prefs.edit().putString(KEY_SELECTED_MODEL, value.trim()).apply()

    var languageCode: String
        get() = prefs.getString(KEY_LANGUAGE, "hi-IN") ?: "hi-IN"
        set(value) = prefs.edit().putString(KEY_LANGUAGE, value).apply()

    var themeMode: String
        get() = prefs.getString(KEY_THEME, "system") ?: "system"
        set(value) = prefs.edit().putString(KEY_THEME, value).apply()

    var voicePassphrase: String
        get() = prefs.getString(KEY_VOICE_PASS, "खोलो जार्विस") ?: "खोलो जार्विस"
        set(value) = prefs.edit().putString(KEY_VOICE_PASS, value.trim()).apply()

    var securityPhotoEnabled: Boolean
        get() = prefs.getBoolean(KEY_SECURITY_PHOTO, true)
        set(value) = prefs.edit().putBoolean(KEY_SECURITY_PHOTO, value).apply()

    companion object {
        private const val KEY_GEMINI_API = "gemini_api_key"
        private const val KEY_SELECTED_MODEL = "selected_gemini_model"
        private const val KEY_LANGUAGE = "language_code"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_VOICE_PASS = "voice_passphrase"
        private const val KEY_SECURITY_PHOTO = "security_photo_enabled"
    }
}
