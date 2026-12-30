package com.example.data.local

import android.content.Context
import com.example.data.model.AiProviderId
import com.example.data.model.SearchProviderId

/**
 * Local-only device preferences for voice controls and optional user-entered
 * third-party provider credentials. Keys are masked when displayed in UI.
 * Gemini uses Firebase AI Logic and requires NO API key here.
 */
class LocalPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "deno_local_prefs",
        Context.MODE_PRIVATE
    )

    var wakeWordEnabled: Boolean
        get() = prefs.getBoolean("wake_word_enabled", false)
        set(value) = prefs.edit().putBoolean("wake_word_enabled", value).apply()

    var continuousConversation: Boolean
        get() = prefs.getBoolean("continuous_conversation", true)
        set(value) = prefs.edit().putBoolean("continuous_conversation", value).apply()

    var micPrivacyMuted: Boolean
        get() = prefs.getBoolean("mic_privacy_muted", false)
        set(value) = prefs.edit().putBoolean("mic_privacy_muted", value).apply()

    var speechRate: Float
        get() = prefs.getFloat("speech_rate", 1.02f)
        set(value) = prefs.edit().putFloat("speech_rate", value).apply()

    var requireActionConfirmation: Boolean
        get() = prefs.getBoolean("require_action_confirmation", true)
        set(value) = prefs.edit().putBoolean("require_action_confirmation", value).apply()

    var autoWebSearch: Boolean
        get() = prefs.getBoolean("auto_web_search", true)
        set(value) = prefs.edit().putBoolean("auto_web_search", value).apply()

    var laptopToken: String
        get() = prefs.getString("laptop_token", "").orEmpty()
        set(value) = prefs.edit().putString("laptop_token", value).apply()

    fun getProviderKey(provider: AiProviderId): String =
        prefs.getString("key_${provider.name}", "").orEmpty()

    fun setProviderKey(provider: AiProviderId, key: String) {
        prefs.edit().putString("key_${provider.name}", key.trim()).apply()
    }

    fun getProviderModel(provider: AiProviderId): String =
        prefs.getString("model_${provider.name}", provider.defaultModel).orEmpty()
            .ifBlank { provider.defaultModel }

    fun setProviderModel(provider: AiProviderId, model: String) {
        prefs.edit().putString("model_${provider.name}", model.trim()).apply()
    }

    fun getProviderEndpoint(provider: AiProviderId): String =
        prefs.getString("endpoint_${provider.name}", provider.defaultEndpoint).orEmpty()
            .ifBlank { provider.defaultEndpoint }

    fun setProviderEndpoint(provider: AiProviderId, endpoint: String) {
        prefs.edit().putString("endpoint_${provider.name}", endpoint.trim()).apply()
    }

    fun isProviderEnabled(provider: AiProviderId): Boolean =
        prefs.getBoolean("enabled_${provider.name}", provider == AiProviderId.GEMINI)

    fun setProviderEnabled(provider: AiProviderId, enabled: Boolean) {
        prefs.edit().putBoolean("enabled_${provider.name}", enabled).apply()
    }

    fun getProviderPriority(provider: AiProviderId): Int =
        prefs.getInt("priority_${provider.name}", provider.ordinal + 1)

    fun setProviderPriority(provider: AiProviderId, priority: Int) {
        prefs.edit().putInt("priority_${provider.name}", priority).apply()
    }

    fun getSearchKey(provider: SearchProviderId): String =
        prefs.getString("search_key_${provider.name}", "").orEmpty()

    fun setSearchKey(provider: SearchProviderId, key: String) {
        prefs.edit().putString("search_key_${provider.name}", key.trim()).apply()
    }

    var activeSearchProvider: SearchProviderId
        get() {
            val raw = prefs.getString("active_search_provider", SearchProviderId.TAVILY.name)
            return SearchProviderId.entries.firstOrNull { it.name == raw } ?: SearchProviderId.TAVILY
        }
        set(value) = prefs.edit().putString("active_search_provider", value.name).apply()

    fun maskKey(key: String): String {
        if (key.isBlank()) return "Not configured"
        if (key.length <= 6) return "••••••"
        return "••••••${key.takeLast(4)}"
    }
}
