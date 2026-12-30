package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class DenoLanguage(val displayName: String, val bcp47: String, val promptLabel: String) {
    ENGLISH("English", "en-US", "English"),
    HINDI("Hindi", "hi-IN", "Hindi (Devanagari)"),
    GUJARATI("Gujarati", "gu-IN", "Gujarati"),
    HINGLISH("Hinglish", "en-IN", "Hinglish (Hindi + English mix in Roman script)");

    companion object {
        fun fromRaw(raw: String?): DenoLanguage =
            entries.firstOrNull { it.name == raw } ?: ENGLISH
    }
}

enum class ResponseLength(val displayName: String, val instruction: String) {
    CONCISE("Concise", "Keep answers brief and punchy (1-3 sentences unless asked for more)."),
    BALANCED("Balanced", "Give clear, well-structured answers with practical detail."),
    DETAILED("Detailed", "Provide thorough explanations with helpful steps and context.");

    companion object {
        fun fromRaw(raw: String?): ResponseLength =
            entries.firstOrNull { it.name == raw } ?: BALANCED
    }
}

enum class AssistantOrbState(val label: String) {
    SLEEPING("SLEEPING"),
    IDLE("STANDBY"),
    WAKE_UP("ONLINE"),
    LISTENING("LISTENING"),
    THINKING("THINKING"),
    SPEAKING("SPEAKING"),
    EXECUTING("EXECUTING"),
    COMPLETED("COMPLETE"),
    ERROR("ALERT")
}

enum class TaskPriority(val label: String) {
    LOW("LOW"),
    NORMAL("NORMAL"),
    HIGH("HIGH");

    companion object {
        fun fromRaw(raw: String?): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class DeviceType(val label: String) {
    WINDOWS_LAPTOP("Windows Laptop"),
    ANDROID_PHONE("Android Phone"),
    OTHER("Companion Device");

    companion object {
        fun fromRaw(raw: String?): DeviceType =
            entries.firstOrNull { it.name == raw } ?: WINDOWS_LAPTOP
    }
}

enum class ActivityStatus {
    SUCCESS,
    CANCELLED,
    ERROR,
    PENDING;

    companion object {
        fun fromRaw(raw: String?): ActivityStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class AiProviderId(val displayName: String, val defaultModel: String, val defaultEndpoint: String, val needsApiKey: Boolean) {
    GEMINI("Firebase AI Logic (Gemini)", "gemini-4-hydrogen", "managed://firebase-ai-logic", false),
    GROQ("Groq", "llama-3.3-70b-versatile", "https://api.groq.com/openai/v1/chat/completions", true),
    OPENROUTER("OpenRouter", "meta-llama/llama-3.3-70b-instruct:free", "https://openrouter.ai/api/v1/chat/completions", true),
    OPENAI("OpenAI", "gpt-4o-mini", "https://api.openai.com/v1/chat/completions", true),
    MISTRAL("Mistral AI", "mistral-small-latest", "https://api.mistral.ai/v1/chat/completions", true),
    OLLAMA("Ollama (Local LAN)", "llama3.2", "http://192.168.1.100:11434/v1/chat/completions", false)
}

enum class SearchProviderId(val displayName: String) {
    NONE("Disabled"),
    TAVILY("Tavily Search"),
    BRAVE("Brave Search")
}

// --- Firestore Entities (no `is`-prefixed Booleans, default values, @Keep, @DocumentId) ---

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Sir",
    val preferredLanguage: String = DenoLanguage.ENGLISH.name,
    val addressAs: String = "Sir",
    val responseLength: String = ResponseLength.BALANCED.name,
    val autoSpeak: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "USER",
    val content: String = "",
    val provider: String = "DENO",
    val model: String = "local",
    val latencyMs: Long = 0L,
    val sources: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DenoTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val details: String = "",
    val dueLabel: String = "",
    val completed: Boolean = false,
    val priority: String = TaskPriority.NORMAL.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DenoNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = "General",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DenoMemory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val memoryKey: String = "",
    val memoryValue: String = "",
    val category: String = "Preferences",
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PairedDevice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val deviceType: String = DeviceType.WINDOWS_LAPTOP.name,
    val hostAddress: String = "",
    val port: Long = 8765L,
    val macAddress: String = "",
    val capabilities: List<String> = emptyList(),
    val useTls: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val action: String = "",
    val targetDevice: String = "Android Phone",
    val status: String = ActivityStatus.SUCCESS.name,
    val detail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

// --- Transient / UI Models ---

data class ProviderRuntimeStats(
    val provider: AiProviderId,
    val enabled: Boolean = provider == AiProviderId.GEMINI,
    val priority: Int = provider.ordinal + 1,
    val modelName: String = provider.defaultModel,
    val endpoint: String = provider.defaultEndpoint,
    val hasKeyConfigured: Boolean = !provider.needsApiKey,
    val requestsUsed: Int = 0,
    val estimatedTokens: Int = 0,
    val avgLatencyMs: Long = 0L,
    val lastError: String? = null,
    val cooldownUntilMs: Long = 0L
) {
    val inCooldown: Boolean get() = cooldownUntilMs > System.currentTimeMillis()
}

data class PendingConfirmation(
    val id: String,
    val title: String,
    val description: String,
    val actionLabel: String,
    val isDestructive: Boolean = false,
    val payloadSummary: String = "",
    val onConfirm: () -> Unit
)

data class PlannedStep(
    val stepOrder: Int,
    val tool: String,
    val targetDevice: String,
    val argumentsSummary: String,
    val status: String = "PENDING"
)

data class LaptopTelemetry(
    val connected: Boolean = false,
    val deviceName: String = "",
    val cpuPercent: Int = 0,
    val ramPercent: Int = 0,
    val diskPercent: Int = 0,
    val batteryPercent: Int? = null,
    val lastHeartbeatMs: Long = 0L,
    val statusMessage: String = "Offline"
)

data class EmailDraft(
    val to: String,
    val subject: String,
    val body: String
)

data class SearchResultItem(
    val title: String,
    val url: String,
    val snippet: String
)
