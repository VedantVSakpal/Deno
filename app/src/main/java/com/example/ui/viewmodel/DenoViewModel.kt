package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.DenoAiEngine
import com.example.data.local.LocalPreferences
import com.example.data.model.ActivityLog
import com.example.data.model.ActivityStatus
import com.example.data.model.AiProviderId
import com.example.data.model.AssistantOrbState
import com.example.data.model.ChatMessage
import com.example.data.model.DenoLanguage
import com.example.data.model.DenoMemory
import com.example.data.model.DenoNote
import com.example.data.model.DenoTask
import com.example.data.model.DeviceType
import com.example.data.model.EmailDraft
import com.example.data.model.LaptopTelemetry
import com.example.data.model.PairedDevice
import com.example.data.model.PendingConfirmation
import com.example.data.model.PlannedStep
import com.example.data.model.ProviderRuntimeStats
import com.example.data.model.ResponseLength
import com.example.data.model.SearchProviderId
import com.example.data.model.TaskPriority
import com.example.data.model.UserProfile
import com.example.data.repository.DenoRepository
import com.example.desktop.LaptopBridgeClient
import com.example.device.AndroidControlManager
import com.example.device.DeviceDiagnostics
import com.example.voice.ACTION_STOP_VOICE_SERVICE
import com.example.voice.DenoVoiceManager
import com.example.voice.DenoVoiceService
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface LoadableList<out T> {
    data object Loading : LoadableList<Nothing>
    data class Ready<T>(val items: List<T>) : LoadableList<T>
    data class Error(val message: String) : LoadableList<Nothing>
}

class DenoViewModel(
    private val appContext: Context,
    private val repository: DenoRepository
) : ViewModel() {
    val prefs = LocalPreferences(appContext)
    val controls = AndroidControlManager(appContext)
    private val aiEngine = DenoAiEngine(prefs)

    private var activeTaskJob: Job? = null

    val laptopBridge = LaptopBridgeClient { message, ok ->
        _statusBanner.value = message
        viewModelScope.launch {
            repository.logActivity(
                action = "Windows Companion",
                targetDevice = "Windows Laptop",
                status = if (ok) ActivityStatus.SUCCESS else ActivityStatus.ERROR,
                detail = message
            )
        }
    }

    private val voiceManager = DenoVoiceManager(
        context = appContext,
        onFinalTranscript = { text -> handleUserInput(text, spokenSource = true) },
        onListeningStateChanged = { listening ->
            if (listening) {
                _orbState.value = AssistantOrbState.LISTENING
            } else if (_orbState.value == AssistantOrbState.LISTENING) {
                _orbState.value = if (_wakeWordActive.value) AssistantOrbState.IDLE else AssistantOrbState.SLEEPING
            }
        },
        onSpeakingStateChanged = { speaking ->
            if (speaking) {
                _orbState.value = AssistantOrbState.SPEAKING
            } else if (_orbState.value == AssistantOrbState.SPEAKING) {
                _orbState.value = AssistantOrbState.IDLE
            }
        },
        onError = { err ->
            _orbState.value = AssistantOrbState.ERROR
            _statusBanner.value = err
        }
    )

    private fun <T> Flow<List<T>>.asLoadable(): StateFlow<LoadableList<T>> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            _statusBanner.value = (firestoreError ?: error).message ?: "Data sync error"
            emit(emptyList())
        }.let { flow ->
            val wrapped = MutableStateFlow<LoadableList<T>>(LoadableList.Loading)
            viewModelScope.launch {
                flow.collect { list -> wrapped.value = LoadableList.Ready(list) }
            }
            wrapped.asStateFlow()
        }

    val profile: StateFlow<UserProfile?> = repository.observeProfile()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val messagesState: StateFlow<LoadableList<ChatMessage>> = repository.observeMessages().asLoadable()
    val tasksState: StateFlow<LoadableList<DenoTask>> = repository.observeTasks().asLoadable()
    val notesState: StateFlow<LoadableList<DenoNote>> = repository.observeNotes().asLoadable()
    val memoriesState: StateFlow<LoadableList<DenoMemory>> = repository.observeMemories().asLoadable()
    val devicesState: StateFlow<LoadableList<PairedDevice>> = repository.observeDevices().asLoadable()
    val activityState: StateFlow<LoadableList<ActivityLog>> = repository.observeActivity().asLoadable()

    val partialTranscript: StateFlow<String> = voiceManager.partialText
    val audioLevel: StateFlow<Float> = voiceManager.audioLevel
    val isListening: StateFlow<Boolean> = voiceManager.isListening
    val isSpeaking: StateFlow<Boolean> = voiceManager.isSpeaking
    val laptopTelemetry: StateFlow<LaptopTelemetry> = laptopBridge.telemetry
    val providerStats: StateFlow<List<ProviderRuntimeStats>> = aiEngine.providerStats

    private val _orbState = MutableStateFlow(AssistantOrbState.IDLE)
    val orbState: StateFlow<AssistantOrbState> = _orbState.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _lastAssistantReply = MutableStateFlow("Ready whenever you are, Sir.")
    val lastAssistantReply: StateFlow<String> = _lastAssistantReply.asStateFlow()

    private val _lastLatencyMs = MutableStateFlow<Long?>(null)
    val lastLatencyMs: StateFlow<Long?> = _lastLatencyMs.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _plannedSteps = MutableStateFlow<List<PlannedStep>>(emptyList())
    val plannedSteps: StateFlow<List<PlannedStep>> = _plannedSteps.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _emailDraft = MutableStateFlow<EmailDraft?>(null)
    val emailDraft: StateFlow<EmailDraft?> = _emailDraft.asStateFlow()

    private val _isDraftingEmail = MutableStateFlow(false)
    val isDraftingEmail: StateFlow<Boolean> = _isDraftingEmail.asStateFlow()

    private val _isAnalyzingImage = MutableStateFlow(false)
    val isAnalyzingImage: StateFlow<Boolean> = _isAnalyzingImage.asStateFlow()

    private val _visionResult = MutableStateFlow<String?>(null)
    val visionResult: StateFlow<String?> = _visionResult.asStateFlow()

    private val _mediaVolume = MutableStateFlow(controls.getMediaVolumePercent())
    val mediaVolume: StateFlow<Int> = _mediaVolume.asStateFlow()

    private val _torchOn = MutableStateFlow(controls.isTorchEnabled())
    val torchOn: StateFlow<Boolean> = _torchOn.asStateFlow()

    private val _diagnostics = MutableStateFlow(controls.getDiagnostics())
    val diagnostics: StateFlow<DeviceDiagnostics> = _diagnostics.asStateFlow()

    private val _wakeWordActive = MutableStateFlow(prefs.wakeWordEnabled)
    val wakeWordActive: StateFlow<Boolean> = _wakeWordActive.asStateFlow()

    private val _micMuted = MutableStateFlow(prefs.micPrivacyMuted)
    val micMuted: StateFlow<Boolean> = _micMuted.asStateFlow()

    private val _providerTestMessage = MutableStateFlow<String?>(null)
    val providerTestMessage: StateFlow<String?> = _providerTestMessage.asStateFlow()

    init {
        val displayName = Firebase.auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Sir"
        viewModelScope.launch {
            repository.ensureProfile(displayName)
        }
        viewModelScope.launch {
            profile.collect { p ->
                if (p != null) {
                    voiceManager.updateLanguage(DenoLanguage.fromRaw(p.preferredLanguage))
                    voiceManager.updateSpeechRate(prefs.speechRate)
                }
            }
        }
    }

    private fun currentAddressAs(): String = profile.value?.addressAs?.ifBlank { "Sir" } ?: "Sir"
    private fun currentLanguage(): DenoLanguage = DenoLanguage.fromRaw(profile.value?.preferredLanguage)
    private fun currentResponseLength(): ResponseLength = ResponseLength.fromRaw(profile.value?.responseLength)
    private fun currentAutoSpeak(): Boolean = profile.value?.autoSpeak ?: true

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun dismissConfirmation() {
        _pendingConfirmation.value = null
    }

    fun requestConfirmation(confirmation: PendingConfirmation) {
        _pendingConfirmation.value = confirmation
    }

    fun refreshDiagnostics() {
        _diagnostics.value = controls.getDiagnostics()
        _mediaVolume.value = controls.getMediaVolumePercent()
        _torchOn.value = controls.isTorchEnabled()
    }

    // --- Voice & Privacy Controls ---

    fun startVoiceListening() {
        if (_micMuted.value) {
            _statusBanner.value = "Microphone privacy mute is ON. Turn it off in Security or the top bar."
            return
        }
        voiceManager.startListening()
    }

    fun stopVoiceOrInterrupt() {
        activeTaskJob?.cancel()
        voiceManager.stopListening()
        voiceManager.stopSpeaking()
        _streamingReply.value = ""
        _orbState.value = AssistantOrbState.IDLE
    }

    fun emergencyStop() {
        stopVoiceOrInterrupt()
        laptopBridge.disconnect()
        setWakeWordServiceEnabled(false)
        _pendingConfirmation.value = null
        _statusBanner.value = "Emergency stop engaged: voice, active tasks, and laptop link halted."
    }

    fun setMicPrivacyMuted(muted: Boolean) {
        prefs.micPrivacyMuted = muted
        _micMuted.value = muted
        if (muted) {
            voiceManager.stopListening()
            setWakeWordServiceEnabled(false)
            _orbState.value = AssistantOrbState.SLEEPING
        }
    }

    fun setWakeWordServiceEnabled(enabled: Boolean) {
        prefs.wakeWordEnabled = enabled
        _wakeWordActive.value = enabled
        val intent = Intent(appContext, DenoVoiceService::class.java)
        try {
            if (enabled && !_micMuted.value) {
                ContextCompat.startForegroundService(appContext, intent)
                _statusBanner.value = "Voice standby notification enabled."
            } else {
                intent.action = ACTION_STOP_VOICE_SERVICE
                appContext.startService(intent)
            }
        } catch (e: Exception) {
            _statusBanner.value = "Could not toggle foreground service: ${e.localizedMessage}"
        }
    }

    fun speakText(text: String) {
        voiceManager.speak(text)
    }

    // --- Main Natural-Language Command & AI Pipeline ---

    fun handleUserInput(rawText: String, spokenSource: Boolean = false) {
        val text = rawText.trim()
        if (text.isBlank()) return
        activeTaskJob?.cancel()
        activeTaskJob = viewModelScope.launch {
            val addressAs = currentAddressAs()
            val startMs = System.currentTimeMillis()
            _streamingReply.value = ""
            _plannedSteps.value = emptyList()

            repository.addMessage(
                role = "USER",
                content = text,
                provider = if (spokenSource) "Voice" else "Text",
                model = "input",
                latencyMs = 0L
            )

            // 1. Instant offline local execution (< 100ms, works with no internet)
            val offline = controls.tryExecuteOffline(text, addressAs)
            if (offline.handled) {
                val ms = System.currentTimeMillis() - startMs
                _lastLatencyMs.value = ms
                _lastAssistantReply.value = offline.reply
                _orbState.value = AssistantOrbState.COMPLETED
                refreshDiagnostics()
                repository.addMessage("ASSISTANT", offline.reply, "DENO Local", "offline-engine", ms)
                repository.logActivity(offline.actionName, "Android Phone", ActivityStatus.SUCCESS, offline.reply)
                if (currentAutoSpeak() || spokenSource) voiceManager.speak(offline.reply)
                return@launch
            }

            // 2. Intelligent planning + web search + streaming AI
            _orbState.value = AssistantOrbState.THINKING
            val lower = text.lowercase()
            val looksLikeAction = listOf(
                "open ", "launch ", "laptop", "chrome", "vs code", "vscode", "word", "excel",
                "shutdown", "restart", "sleep", "lock", "task", "remind", "note", "remember",
                "email", "mail", "call ", "whatsapp", "sms", "text ", "alarm", "timer",
                "flashlight", "torch", "volume", "screenshot", "navigate", "maps"
            ).any { it in lower }

            var webResults = emptyList<com.example.data.model.SearchResultItem>()
            if (looksLikeAction) {
                val planRes = aiEngine.planCommand(text, addressAs, currentLanguage())
                planRes.onSuccess { plan ->
                    if (plan.steps.isNotEmpty()) {
                        _plannedSteps.value = plan.steps.mapIndexed { idx, s ->
                            PlannedStep(idx + 1, plan.toolName, plan.targetDevice, s, "RUNNING")
                        }
                    }
                    if (executePlannedTool(plan.intentType, plan.toolName, plan.toolArgument, plan.assistantReply, plan.requiresConfirmation)) {
                        val ms = System.currentTimeMillis() - startMs
                        _lastLatencyMs.value = ms
                        _plannedSteps.value = _plannedSteps.value.map { it.copy(status = "DONE") }
                        repository.addMessage("ASSISTANT", plan.assistantReply, "DENO Planner", "gemini-4-hydrogen", ms)
                        return@launch
                    }
                    if (plan.needsWebSearch && prefs.autoWebSearch) {
                        webResults = aiEngine.searchWeb(plan.toolArgument.ifBlank { text })
                    }
                }
            } else if (prefs.autoWebSearch && listOf("latest", "news", "weather", "today", "price", "score", "current").any { it in lower }) {
                webResults = aiEngine.searchWeb(text)
            }

            val history = (messagesState.value as? LoadableList.Ready)?.items
                ?.takeLast(12)
                ?.map { it.role to it.content }
                .orEmpty()
            val activeMemories = (memoriesState.value as? LoadableList.Ready)?.items.orEmpty()

            val result = aiEngine.streamReply(
                userMessage = text,
                historyPairs = history,
                language = currentLanguage(),
                addressAs = addressAs,
                responseLength = currentResponseLength(),
                memories = activeMemories,
                webResults = webResults,
                onPartial = { partial ->
                    _streamingReply.value = partial
                }
            )
            result.onSuccess { res ->
                _streamingReply.value = ""
                _lastAssistantReply.value = res.text
                _lastLatencyMs.value = res.latencyMs
                _orbState.value = AssistantOrbState.IDLE
                repository.addMessage("ASSISTANT", res.text, res.provider, res.model, res.latencyMs, res.sources)
                if (currentAutoSpeak() || spokenSource) voiceManager.speak(res.text)
            }.onFailure { err ->
                _streamingReply.value = ""
                _orbState.value = AssistantOrbState.ERROR
                val msg = err.localizedMessage ?: "AI request failed."
                _lastAssistantReply.value = msg
                _statusBanner.value = msg
                repository.logActivity("AI Response", "Cloud AI", ActivityStatus.ERROR, msg)
            }
        }
    }

    private fun executePlannedTool(
        intentType: String,
        toolName: String,
        arg: String,
        reply: String,
        needsConfirm: Boolean
    ): Boolean {
        val addressAs = currentAddressAs()
        when (intentType) {
            "CREATE_TASK" -> {
                if (arg.isBlank()) return false
                viewModelScope.launch { repository.addTask(arg) }
                _lastAssistantReply.value = reply
                _orbState.value = AssistantOrbState.COMPLETED
                voiceManager.speak(reply)
                return true
            }
            "CREATE_NOTE" -> {
                if (arg.isBlank()) return false
                viewModelScope.launch { repository.addNote(arg.take(40), arg, "Voice") }
                _lastAssistantReply.value = reply
                _orbState.value = AssistantOrbState.COMPLETED
                voiceManager.speak(reply)
                return true
            }
            "SAVE_MEMORY" -> {
                val parts = arg.split(":", "=").map { it.trim() }
                if (parts.size < 2) return false
                viewModelScope.launch { repository.addMemory(parts[0], parts[1], "Personal") }
                _lastAssistantReply.value = reply
                _orbState.value = AssistantOrbState.COMPLETED
                voiceManager.speak(reply)
                return true
            }
            "EMAIL_DRAFT" -> {
                generateEmailDraft(arg)
                _lastAssistantReply.value = "Drafting your email now, $addressAs. Review it in Productivity → Email."
                return true
            }
            "LAPTOP_CONTROL" -> {
                if (!laptopTelemetry.value.connected) {
                    _statusBanner.value = "Your Windows laptop is offline. Connect it in Control Center first."
                    _lastAssistantReply.value = "Your laptop is currently offline, $addressAs. Connect it from the Control Center."
                    _orbState.value = AssistantOrbState.ERROR
                    return true
                }
                if (needsConfirm && prefs.requireActionConfirmation) {
                    requestConfirmation(
                        PendingConfirmation(
                            id = UUID.randomUUID().toString(),
                            title = "Confirm Laptop Action",
                            description = "DENO requests permission to run '$toolName' on your Windows laptop.",
                            actionLabel = "Execute",
                            isDestructive = toolName in listOf("shutdown", "restart", "sleep"),
                            payloadSummary = "$toolName ${arg}".trim()
                        ) {
                            laptopBridge.sendCommand(toolName, arg, confirmed = true)
                        }
                    )
                } else {
                    laptopBridge.sendCommand(toolName, arg, confirmed = false)
                }
                _lastAssistantReply.value = reply
                _orbState.value = AssistantOrbState.EXECUTING
                return true
            }
            "MOBILE_CONTROL" -> {
                when (toolName) {
                    "flashlight_on" -> toggleTorch(true)
                    "flashlight_off" -> toggleTorch(false)
                    "open_camera" -> controls.openCamera()
                    "open_maps" -> controls.openMaps(arg)
                    "navigate" -> controls.startNavigation(arg)
                    "wifi_settings" -> controls.openWifiSettings()
                    "bluetooth_settings" -> controls.openBluetoothSettings()
                    "toggle_media" -> controls.toggleMediaPlayPause()
                    "open_app" -> controls.openAppByName(arg)
                    "dial_number" -> requestConfirmation(
                        PendingConfirmation(
                            id = UUID.randomUUID().toString(),
                            title = "Confirm Phone Call",
                            description = "Open the dialer to call $arg?",
                            actionLabel = "Open Dialer"
                        ) { controls.dialNumber(arg) }
                    )
                    "compose_sms" -> requestConfirmation(
                        PendingConfirmation(
                            id = UUID.randomUUID().toString(),
                            title = "Confirm SMS Draft",
                            description = "Open your SMS app to message?",
                            actionLabel = "Compose SMS",
                            payloadSummary = arg
                        ) { controls.composeSms("", arg) }
                    )
                    "compose_whatsapp" -> requestConfirmation(
                        PendingConfirmation(
                            id = UUID.randomUUID().toString(),
                            title = "Confirm WhatsApp Draft",
                            description = "Open WhatsApp with this drafted message?",
                            actionLabel = "Open WhatsApp",
                            payloadSummary = arg
                        ) { controls.composeWhatsApp("", arg) }
                    )
                    else -> return false
                }
                _lastAssistantReply.value = reply
                _orbState.value = AssistantOrbState.COMPLETED
                return true
            }
        }
        return false
    }

    // --- Mobile Device Controls ---

    fun toggleTorch(target: Boolean = !_torchOn.value) {
        controls.setFlashlight(target)
            .onSuccess { msg ->
                _torchOn.value = target
                _statusBanner.value = msg
                viewModelScope.launch {
                    repository.logActivity("Flashlight", "Android Phone", ActivityStatus.SUCCESS, msg)
                }
            }
            .onFailure { _statusBanner.value = it.localizedMessage ?: "Flashlight unavailable." }
    }

    fun setMediaVolume(percent: Int) {
        _mediaVolume.value = controls.setMediaVolumePercent(percent)
    }

    // --- Vision Multimodal Analysis ---

    fun analyzeImageUri(uri: Uri, question: String) {
        viewModelScope.launch {
            _isAnalyzingImage.value = true
            _visionResult.value = null
            _orbState.value = AssistantOrbState.THINKING
            try {
                val bitmap: Bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(appContext.contentResolver, uri)) { decoder, _, _ ->
                        decoder.isMutableRequired = false
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(appContext.contentResolver, uri)
                }
                val scaled = scaleDownBitmap(bitmap, 1280)
                aiEngine.analyzeImage(scaled, question, currentLanguage(), currentAddressAs())
                    .onSuccess { res ->
                        _visionResult.value = res.text
                        _lastLatencyMs.value = res.latencyMs
                        _orbState.value = AssistantOrbState.COMPLETED
                        repository.addMessage("ASSISTANT", "[Vision Analysis] ${res.text}", res.provider, res.model, res.latencyMs)
                    }
                    .onFailure { err ->
                        _orbState.value = AssistantOrbState.ERROR
                        _statusBanner.value = err.localizedMessage ?: "Image analysis failed."
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _orbState.value = AssistantOrbState.ERROR
                _statusBanner.value = "Could not load selected image: ${e.localizedMessage}"
            } finally {
                _isAnalyzingImage.value = false
            }
        }
    }

    private fun scaleDownBitmap(src: Bitmap, maxDim: Int): Bitmap {
        val ratio = maxDim.toFloat() / maxOf(src.width, src.height).coerceAtLeast(1)
        if (ratio >= 1f) return src
        return Bitmap.createScaledBitmap(
            src,
            (src.width * ratio).toInt().coerceAtLeast(1),
            (src.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    // --- Email Assistant ---

    fun generateEmailDraft(instruction: String) {
        if (instruction.isBlank()) return
        viewModelScope.launch {
            _isDraftingEmail.value = true
            aiEngine.draftEmail(instruction, currentAddressAs(), currentLanguage())
                .onSuccess { _emailDraft.value = it }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not draft email." }
            _isDraftingEmail.value = false
        }
    }

    fun confirmAndSendEmail(draft: EmailDraft) {
        requestConfirmation(
            PendingConfirmation(
                id = UUID.randomUUID().toString(),
                title = "Confirm Email Handoff",
                description = "DENO will open your email client with this draft so you can send it safely.",
                actionLabel = "Open Mail App",
                payloadSummary = "To: ${draft.to.ifBlank { "(choose in mail app)" }}\nSubject: ${draft.subject}"
            ) {
                val ok = controls.composeEmail(draft.to, draft.subject, draft.body)
                _statusBanner.value = if (ok) "Email opened in your mail app." else "No email client installed."
                viewModelScope.launch {
                    repository.logActivity(
                        "Email Draft Handoff",
                        "Android Phone",
                        if (ok) ActivityStatus.SUCCESS else ActivityStatus.ERROR,
                        draft.subject
                    )
                }
            }
        )
    }

    // --- CRUD Helpers ---

    fun addTask(title: String, details: String, dueLabel: String, priority: TaskPriority) {
        viewModelScope.launch {
            repository.addTask(title, details, dueLabel, priority)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun toggleTask(task: DenoTask) {
        viewModelScope.launch { repository.toggleTaskCompleted(task.id, !task.completed) }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch { repository.deleteTask(taskId) }
    }

    fun addNote(title: String, content: String, category: String) {
        viewModelScope.launch {
            repository.addNote(title, content, category)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch { repository.deleteNote(noteId) }
    }

    fun addMemory(key: String, value: String, category: String) {
        viewModelScope.launch {
            repository.addMemory(key, value, category)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun toggleMemory(memory: DenoMemory) {
        viewModelScope.launch {
            repository.updateMemory(memory.id, memory.memoryKey, memory.memoryValue, memory.category, !memory.enabled)
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch { repository.deleteMemory(memoryId) }
    }

    fun saveAndConnectDevice(
        name: String,
        host: String,
        port: Int,
        mac: String,
        token: String,
        useTls: Boolean
    ) {
        if (token.isNotBlank()) prefs.laptopToken = token.trim()
        viewModelScope.launch {
            repository.saveDevice(name, DeviceType.WINDOWS_LAPTOP, host, port, mac, useTls)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
        val tempDevice = PairedDevice(
            name = name,
            deviceType = DeviceType.WINDOWS_LAPTOP.name,
            hostAddress = host,
            port = port.toLong(),
            macAddress = mac,
            useTls = useTls
        )
        laptopBridge.connect(tempDevice, token.ifBlank { prefs.laptopToken })
    }

    fun connectDevice(device: PairedDevice) {
        laptopBridge.connect(device, prefs.laptopToken)
    }

    fun deleteDevice(device: PairedDevice) {
        requestConfirmation(
            PendingConfirmation(
                id = UUID.randomUUID().toString(),
                title = "Revoke Paired Device",
                description = "Disconnect and remove '${device.name}' from your account?",
                actionLabel = "Revoke",
                isDestructive = true
            ) {
                laptopBridge.disconnect()
                viewModelScope.launch { repository.deleteDevice(device.id) }
            }
        )
    }

    fun sendLaptopCommand(action: String, argument: String = "", destructive: Boolean = false) {
        if (!laptopTelemetry.value.connected) {
            _statusBanner.value = "Connect your Windows companion first."
            return
        }
        if (destructive || (action in listOf("lock", "sleep", "restart", "shutdown") && prefs.requireActionConfirmation)) {
            requestConfirmation(
                PendingConfirmation(
                    id = UUID.randomUUID().toString(),
                    title = "Confirm ${action.replaceFirstChar { it.uppercase() }}",
                    description = "Execute '$action' on your connected Windows laptop?",
                    actionLabel = "Confirm",
                    isDestructive = action in listOf("restart", "shutdown", "sleep")
                ) {
                    laptopBridge.sendCommand(action, argument, confirmed = true)
                }
            )
        } else {
            laptopBridge.sendCommand(action, argument, confirmed = false)
        }
    }

    fun wakeLaptop(macAddress: String) {
        viewModelScope.launch {
            laptopBridge.sendWakeOnLan(macAddress)
                .onSuccess { _statusBanner.value = it }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Wake-on-LAN failed." }
        }
    }

    // --- Profile & Provider Config ---

    fun updateProfile(
        displayName: String,
        language: DenoLanguage,
        addressAs: String,
        responseLength: ResponseLength,
        autoSpeak: Boolean
    ) {
        viewModelScope.launch {
            repository.updateProfile(displayName, language, addressAs, responseLength, autoSpeak)
                .onSuccess { _statusBanner.value = "Preferences saved." }
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun saveProviderConfig(
        provider: AiProviderId,
        enabled: Boolean,
        priority: Int,
        model: String,
        endpoint: String,
        apiKey: String?
    ) {
        prefs.setProviderEnabled(provider, enabled)
        prefs.setProviderPriority(provider, priority.coerceIn(1, 10))
        prefs.setProviderModel(provider, model)
        prefs.setProviderEndpoint(provider, endpoint)
        if (apiKey != null && apiKey.isNotBlank()) prefs.setProviderKey(provider, apiKey)
        aiEngine.refreshProviderConfigs()
        _statusBanner.value = "${provider.displayName} configuration saved."
    }

    fun clearProviderKey(provider: AiProviderId) {
        prefs.setProviderKey(provider, "")
        aiEngine.refreshProviderConfigs()
    }

    fun testProvider(provider: AiProviderId) {
        viewModelScope.launch {
            _providerTestMessage.value = "Testing ${provider.displayName}…"
            aiEngine.testProviderConnection(provider)
                .onSuccess { _providerTestMessage.value = it }
                .onFailure { _providerTestMessage.value = "${provider.displayName} failed: ${it.localizedMessage}" }
        }
    }

    fun saveSearchConfig(provider: SearchProviderId, key: String) {
        prefs.activeSearchProvider = provider
        if (key.isNotBlank()) prefs.setSearchKey(provider, key)
        _statusBanner.value = "Web search set to ${provider.displayName}."
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch { repository.deleteMessage(messageId) }
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.release()
        laptopBridge.disconnect()
    }
}
