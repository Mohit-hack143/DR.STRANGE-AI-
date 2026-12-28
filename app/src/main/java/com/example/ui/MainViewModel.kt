package com.example.ui

import android.app.Application
import android.content.Context
import android.os.Build
import android.app.role.RoleManager
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.DrStrangeApp
import com.example.data.cloud.CloudCommandAction
import com.example.data.cloud.ManagedDevice
import com.example.data.cloud.RemoteCommand
import com.example.data.local.CallLogEntity
import com.example.data.local.CommandHistoryEntity
import com.example.data.local.SanctumSettings
import com.example.data.local.SpamRuleEntity
import com.example.data.local.VoiceShortcutEntity
import com.example.engine.AntiTheftStatus
import com.example.service.OrbPhase
import com.example.service.RemoteGuardService
import com.example.service.RemoteGuardState
import com.example.service.RemoteGuardStateBus
import com.example.service.WakeServiceStatus
import com.example.service.WakeWordForegroundService
import com.example.service.WakeWordStateBus
import com.example.ui.screens.AdminClientUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.random.Random

data class CloudUiState(
    val devices: List<ManagedDevice> = emptyList(),
    val isLoadingDevices: Boolean = false,
    val error: String? = null
)

data class PortalUiState(
    val orbPhase: OrbPhase = OrbPhase.IDLE,
    val liveTranscript: String = "",
    val aiReply: String = "Local neural core online. Tap the magic circle or speak your wake word.",
    val lastLatencyMs: Long = 0L,
    val audioLevel: Float = 0f,
    val torchOn: Boolean = false,
    val batteryPercent: Int = -1,
    val statusNotice: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as DrStrangeApp
    private val repository = app.repository
    val deviceController = app.deviceController
    val soundEngine = app.soundEngine
    val speechEngine = app.speechEngine

    val settings: StateFlow<SanctumSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SanctumSettings())

    val shortcuts: StateFlow<List<VoiceShortcutEntity>> = repository.shortcuts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val spamRules: StateFlow<List<SpamRuleEntity>> = repository.spamRules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val callLogs: StateFlow<List<CallLogEntity>> = repository.callLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val commandHistory: StateFlow<List<CommandHistoryEntity>> = repository.commandHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wakeStatus: StateFlow<WakeServiceStatus> = WakeWordStateBus.serviceStatus
    val remoteGuardState: StateFlow<RemoteGuardState> = RemoteGuardStateBus.state
    val antiTheftStatus: StateFlow<AntiTheftStatus> = app.antiTheftMonitor.status
    val activeVoiceLabel: StateFlow<String> = speechEngine.activeVoiceLabel

    private val _adminClientState = MutableStateFlow(AdminClientUiState())
    val adminClientState: StateFlow<AdminClientUiState> = _adminClientState.asStateFlow()

    val currentDeviceId: String = app.cloudFindRepository.getStableDeviceId()

    private val _cloudState = MutableStateFlow(CloudUiState())
    val cloudState: StateFlow<CloudUiState> = _cloudState.asStateFlow()

    private var activeCloudUid: String? = null
    private var devicesListenerJob: Job? = null
    private var commandsListenerJob: Job? = null
    private val processedCommandIds = mutableSetOf<String>()
    private val inFlightCommandIds = mutableSetOf<String>()

    private val _portalState = MutableStateFlow(
        PortalUiState(
            torchOn = deviceController.isTorchOn(),
            batteryPercent = deviceController.getBatteryPercent()
        )
    )
    val portalState: StateFlow<PortalUiState> = _portalState.asStateFlow()

    init {
        viewModelScope.launch {
            speechEngine.isSpeaking.collect { speaking ->
                if (speaking) {
                    _portalState.value = _portalState.value.copy(orbPhase = OrbPhase.SPEAKING)
                } else if (_portalState.value.orbPhase == OrbPhase.SPEAKING) {
                    val restPhase = if (wakeStatus.value.isRunning) OrbPhase.ARMED else OrbPhase.IDLE
                    _portalState.value = _portalState.value.copy(orbPhase = restPhase)
                }
            }
        }
        viewModelScope.launch {
            WakeWordStateBus.serviceStatus.collect { status ->
                if (_portalState.value.orbPhase == OrbPhase.IDLE && status.isRunning) {
                    _portalState.value = _portalState.value.copy(orbPhase = OrbPhase.ARMED)
                } else if (_portalState.value.orbPhase == OrbPhase.ARMED && !status.isRunning) {
                    _portalState.value = _portalState.value.copy(orbPhase = OrbPhase.IDLE)
                }
                if (_portalState.value.orbPhase != OrbPhase.LISTENING) {
                    _portalState.value = _portalState.value.copy(audioLevel = status.liveMicLevel)
                }
            }
        }
        viewModelScope.launch {
            WakeWordStateBus.wakeTriggered.collect { phrase ->
                _portalState.value = _portalState.value.copy(
                    statusNotice = "Wake detected: \"$phrase\""
                )
            }
        }
        viewModelScope.launch {
            WakeWordStateBus.spamBlockedEvent.collect { num ->
                _portalState.value = _portalState.value.copy(
                    statusNotice = "Spam blocked: $num"
                )
            }
        }
    }

    fun refreshTelemetry() {
        _portalState.value = _portalState.value.copy(
            batteryPercent = deviceController.getBatteryPercent(),
            torchOn = deviceController.isTorchOn()
        )
    }

    fun onOrbTapped(hasMicPermission: Boolean, requestMicPermission: () -> Unit) {
        soundEngine.playOrbTap()
        if (_portalState.value.orbPhase == OrbPhase.LISTENING) {
            speechEngine.stopListening()
            val restPhase = if (wakeStatus.value.isRunning) OrbPhase.ARMED else OrbPhase.IDLE
            _portalState.value = _portalState.value.copy(orbPhase = restPhase, audioLevel = 0f)
            return
        }
        if (_portalState.value.orbPhase == OrbPhase.SPEAKING) {
            speechEngine.stopSpeaking()
            return
        }
        if (!hasMicPermission) {
            requestMicPermission()
            return
        }
        startVoiceCommandCapture()
    }

    fun startVoiceCommandCapture() {
        speechEngine.stopSpeaking()
        soundEngine.playWakeChime()
        _portalState.value = _portalState.value.copy(
            orbPhase = OrbPhase.LISTENING,
            liveTranscript = "Listening locally...",
            statusNotice = null
        )
        speechEngine.startListening(
            preferOffline = settings.value.preferOfflineSpeech,
            onReady = {
                _portalState.value = _portalState.value.copy(
                    orbPhase = OrbPhase.LISTENING,
                    liveTranscript = "Speak now..."
                )
            },
            onRmsChanged = { level ->
                _portalState.value = _portalState.value.copy(audioLevel = level)
            },
            onPartial = { partial ->
                _portalState.value = _portalState.value.copy(liveTranscript = partial)
            },
            onResult = { finalText ->
                executeCommand(finalText, source = "VOICE")
            },
            onError = { errMsg ->
                soundEngine.playErrorTone()
                val restPhase = if (wakeStatus.value.isRunning) OrbPhase.ARMED else OrbPhase.IDLE
                _portalState.value = _portalState.value.copy(
                    orbPhase = restPhase,
                    audioLevel = 0f,
                    liveTranscript = "",
                    aiReply = errMsg
                )
            }
        )
    }

    fun executeCommand(text: String, source: String = "TEXT") {
        viewModelScope.launch {
            _portalState.value = _portalState.value.copy(
                orbPhase = OrbPhase.PROCESSING,
                liveTranscript = text
            )
            delay(160) // Smooth arcane pulse feedback
            val result = app.commandEngine.processCommand(text, source = source)
            if (result.success) {
                soundEngine.playCommandExecuted()
            } else {
                soundEngine.playErrorTone()
            }
            val nextPhase = if (settings.value.ttsEnabled) OrbPhase.SPEAKING else {
                if (wakeStatus.value.isRunning) OrbPhase.ARMED else OrbPhase.IDLE
            }
            _portalState.value = _portalState.value.copy(
                orbPhase = nextPhase,
                aiReply = result.spokenReply,
                lastLatencyMs = result.latencyMs,
                torchOn = deviceController.isTorchOn(),
                batteryPercent = deviceController.getBatteryPercent(),
                audioLevel = 0f
            )
            speechEngine.speak(result.spokenReply)
        }
    }

    fun runShortcutNow(shortcut: VoiceShortcutEntity) {
        viewModelScope.launch {
            soundEngine.playWakeChime()
            val (reply, ok) = app.commandEngine.executeShortcut(shortcut)
            repository.incrementShortcutUsage(shortcut.id)
            if (ok) soundEngine.playCommandExecuted() else soundEngine.playErrorTone()
            _portalState.value = _portalState.value.copy(
                aiReply = reply,
                liveTranscript = "Shortcut: ${shortcut.title}",
                torchOn = deviceController.isTorchOn(),
                statusNotice = "Executed \"${shortcut.title}\""
            )
            speechEngine.speak(reply)
        }
    }

    fun toggleQuickTorch() {
        soundEngine.playOrbTap()
        val (_, msg) = deviceController.toggleTorch()
        _portalState.value = _portalState.value.copy(
            torchOn = deviceController.isTorchOn(),
            aiReply = msg,
            statusNotice = msg
        )
    }

    fun adjustQuickVolume(delta: Int) {
        soundEngine.playOrbTap()
        val msg = deviceController.adjustVolume(delta)
        _portalState.value = _portalState.value.copy(aiReply = msg, statusNotice = msg)
    }

    fun openQuickPanel(panel: String) {
        soundEngine.playOrbTap()
        val msg = deviceController.openSystemPanel(panel)
        _portalState.value = _portalState.value.copy(aiReply = msg, statusNotice = msg)
    }

    fun launchQuickApp(appName: String) {
        soundEngine.playOrbTap()
        val (_, msg) = deviceController.launchAppByName(appName)
        _portalState.value = _portalState.value.copy(aiReply = msg, statusNotice = msg)
    }

    fun placeOutgoingCall(number: String) {
        soundEngine.playCommandExecuted()
        val (ok, msg) = deviceController.placeCall(number)
        if (ok) {
            viewModelScope.launch {
                val resolved = deviceController.lookupContactNameByNumber(number) ?: "Direct Dial"
                repository.logCall(
                    CallLogEntity(
                        phoneNumber = number,
                        callerName = resolved,
                        disposition = "OUTGOING",
                        reason = "Mystic Dialer"
                    )
                )
            }
        }
        _portalState.value = _portalState.value.copy(statusNotice = msg)
    }

    // Wake service toggle
    fun setWakeWordServiceEnabled(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setWakeWordEnabled(enabled)
            if (enabled) {
                soundEngine.playWakeChime()
                WakeWordForegroundService.start(context)
            } else {
                WakeWordForegroundService.stop(context)
            }
        }
    }

    // Shortcut CRUD
    fun saveShortcut(shortcut: VoiceShortcutEntity) {
        viewModelScope.launch {
            if (shortcut.id == 0) repository.saveShortcut(shortcut)
            else repository.updateShortcut(shortcut)
            soundEngine.playCommandExecuted()
        }
    }

    fun deleteShortcut(shortcut: VoiceShortcutEntity) {
        viewModelScope.launch { repository.deleteShortcut(shortcut) }
    }

    fun toggleShortcut(shortcut: VoiceShortcutEntity, enabled: Boolean) {
        viewModelScope.launch { repository.updateShortcut(shortcut.copy(isEnabled = enabled)) }
    }

    // Spam Rules CRUD
    fun addSpamRule(pattern: String, label: String, isPrefix: Boolean) {
        viewModelScope.launch {
            val clean = pattern.trim()
            if (clean.isBlank()) return@launch
            repository.saveSpamRule(
                SpamRuleEntity(
                    pattern = clean,
                    label = label.trim().ifBlank { "Custom rule ($clean)" },
                    isPrefix = isPrefix
                )
            )
            soundEngine.playSpamBlocked()
        }
    }

    fun toggleSpamRule(rule: SpamRuleEntity, enabled: Boolean) {
        viewModelScope.launch { repository.updateSpamRule(rule.copy(isEnabled = enabled)) }
    }

    fun deleteSpamRule(rule: SpamRuleEntity) {
        viewModelScope.launch { repository.deleteSpamRule(rule) }
    }

    fun clearCallLogs() {
        viewModelScope.launch { repository.clearCallLogs() }
    }

    fun clearCommandHistory() {
        viewModelScope.launch { repository.clearCommandHistory() }
    }

    // Self-test tools for user to hear caller readout & spam shield chime immediately
    fun testCallerAnnouncer(sampleName: String = "Tony Stark") {
        viewModelScope.launch {
            soundEngine.playCallAnnounceChime()
            delay(280)
            speechEngine.speak("Incoming call from $sampleName", force = true)
            repository.logCall(
                CallLogEntity(
                    phoneNumber = "Test Check",
                    callerName = sampleName,
                    disposition = "ANNOUNCED",
                    reason = "Announcer voice test"
                )
            )
            _portalState.value = _portalState.value.copy(statusNotice = "Announced: $sampleName")
        }
    }

    fun testSpamShield(testNumber: String = "1409988776") {
        viewModelScope.launch {
            val rules = repository.getEnabledSpamRules()
            val normalized = testNumber.filter { it.isDigit() || it == '+' }
            val matched = rules.firstOrNull { rule ->
                val pat = rule.pattern.filter { it.isDigit() || it == '+' }
                pat.isNotBlank() && if (rule.isPrefix) normalized.startsWith(pat) else normalized == pat
            }
            if (matched != null) {
                soundEngine.playSpamBlocked()
                speechEngine.speak("Spam shield active. Blocked $testNumber.", force = true)
                _portalState.value = _portalState.value.copy(
                    statusNotice = "Rule matched: ${matched.label}"
                )
            } else {
                soundEngine.playCommandExecuted()
                _portalState.value = _portalState.value.copy(
                    statusNotice = "Number $testNumber allowed (no matching spam rule)"
                )
            }
        }
    }

    fun isCallScreeningRoleHeld(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            rm?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
        } else {
            true
        }
    }

    // Settings mutators
    fun updateWakeWord(word: String) {
        viewModelScope.launch { repository.preferences.updateWakeWord(word) }
    }

    fun setLockScreenListen(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setLockScreenListen(enabled) }
    }

    fun setKeepCpuAwake(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setKeepCpuAwake(enabled) }
    }

    fun setWakeSensitivity(value: Float) {
        viewModelScope.launch { repository.preferences.setWakeSensitivity(value) }
    }

    fun setPreferOfflineSpeech(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setPreferOfflineSpeech(enabled) }
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setSoundEffectsEnabled(enabled) }
        if (enabled) {
            soundEngine.soundEffectsEnabled = true
            soundEngine.playWakeChime()
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setHapticsEnabled(enabled) }
    }

    fun setTtsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setTtsEnabled(enabled) }
    }

    fun setTtsRate(rate: Float) {
        viewModelScope.launch { repository.preferences.setTtsSpeechRate(rate) }
    }

    fun setTtsPitch(pitch: Float) {
        viewModelScope.launch { repository.preferences.setTtsPitch(pitch) }
    }

    fun setVoiceLanguage(lang: String) {
        viewModelScope.launch {
            repository.preferences.setVoiceLanguage(lang)
            speechEngine.voiceLanguage = lang
            speechEngine.applyVoiceSettings()
        }
    }

    fun setCallerAnnouncerEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setCallerAnnouncerEnabled(enabled) }
    }

    fun setSpamAutoBlockEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setSpamAutoBlockEnabled(enabled) }
    }

    fun setBlockUnknownNumbers(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setBlockUnknownNumbers(enabled) }
    }

    fun previewArcaneSound() {
        soundEngine.playWakeChime()
    }

    fun previewVoiceReply() {
        speechEngine.speak(
            "Hello! I am Doctor Strange A.I., running privately on your phone with a natural voice.",
            force = true
        )
    }

    fun previewHindiVoice() {
        speechEngine.speak(
            "नमस्ते! मैं डॉक्टर स्ट्रेंज ए.आई. हूँ। अब आप हिंदी और अंग्रेज़ी दोनों में मुझसे बात कर सकते हैं।",
            force = true
        )
    }

    fun clearStatusNotice() {
        _portalState.value = _portalState.value.copy(statusNotice = null)
    }

    // Remote Guard & Lost Mode Controls
    fun setRemoteServerEnabled(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setRemoteServerEnabled(enabled)
            if (enabled) {
                soundEngine.playWakeChime()
                RemoteGuardService.startServer(context)
            } else {
                RemoteGuardService.stopServer(context)
            }
        }
    }

    fun saveAdminPin(pin: String) {
        viewModelScope.launch {
            repository.preferences.setAdminPin(pin)
            soundEngine.playCommandExecuted()
            _portalState.value = _portalState.value.copy(statusNotice = "Admin PIN updated")
        }
    }

    fun regenerateAdminPin() {
        val next = Random.nextInt(100000, 999999).toString()
        saveAdminPin(next)
    }

    fun saveAdminProfile(name: String, phone: String, message: String) {
        viewModelScope.launch {
            repository.preferences.setAdminProfile(name, phone, message)
            RemoteGuardStateBus.update {
                it.copy(adminName = name.trim().ifBlank { "Device Admin" }, adminPhone = phone.trim(), lostMessage = message.trim())
            }
            _portalState.value = _portalState.value.copy(statusNotice = "Recovery info saved")
        }
    }

    fun triggerLocalLostPopup(context: Context, ringSiren: Boolean) {
        val s = settings.value
        RemoteGuardService.triggerLostMode(
            context = context,
            message = s.lostRecoveryMessage,
            adminName = s.adminName,
            adminPhone = s.adminPhone,
            ringSiren = ringSiren
        )
    }

    fun stopLocalSiren() {
        app.sirenEngine.stopSiren()
        RemoteGuardStateBus.update { it.copy(isSirenPlaying = false) }
    }

    fun clearRemoteLogs() {
        RemoteGuardStateBus.clearLogs()
    }

    fun connectToRemoteDevice(url: String, pin: String) {
        viewModelScope.launch {
            repository.preferences.setLastRemoteHostUrl(url)
            _adminClientState.value = _adminClientState.value.copy(isConnecting = true, statusMessage = "Linking to $url...")
            val res = app.remoteAdminClient.fetchStatus(url, pin)
            if (res.success && res.data != null) {
                soundEngine.playCommandExecuted()
                _adminClientState.value = AdminClientUiState(
                    isConnecting = false,
                    isConnected = true,
                    telemetry = res.data,
                    statusMessage = "Linked to ${res.data.model}"
                )
            } else {
                soundEngine.playErrorTone()
                _adminClientState.value = _adminClientState.value.copy(
                    isConnecting = false,
                    isConnected = false,
                    statusMessage = res.message
                )
            }
        }
    }

    fun sendRemoteAdminAction(
        url: String,
        pin: String,
        action: String,
        message: String,
        command: String,
        adminPhone: String
    ) {
        viewModelScope.launch {
            val res = app.remoteAdminClient.sendAction(
                baseUrl = url,
                pin = pin,
                action = action,
                message = message,
                command = command,
                adminName = settings.value.adminName,
                adminPhone = adminPhone
            )
            if (res.success) soundEngine.playCommandExecuted() else soundEngine.playErrorTone()
            _adminClientState.value = _adminClientState.value.copy(statusMessage = res.message)
            _portalState.value = _portalState.value.copy(statusNotice = res.message)
            if (res.success) {
                val refresh = app.remoteAdminClient.fetchStatus(url, pin)
                if (refresh.success && refresh.data != null) {
                    _adminClientState.value = _adminClientState.value.copy(telemetry = refresh.data)
                }
            }
        }
    }

    // Cloud Find My Device (Firebase Firestore + Google Sign-In)
    fun isDeviceAdminActive(): Boolean = app.cloudDeviceExecutor.isDeviceAdminActive()

    fun getEnableDeviceAdminIntent(): Intent = app.cloudDeviceExecutor.buildEnableDeviceAdminIntent()

    fun attachCloudSession(uid: String) {
        if (uid.isBlank()) {
            detachCloudSession()
            return
        }
        if (activeCloudUid == uid && devicesListenerJob?.isActive == true && commandsListenerJob?.isActive == true) {
            return
        }
        detachCloudSession()
        activeCloudUid = uid
        _cloudState.value = CloudUiState(isLoadingDevices = true)

        devicesListenerJob = viewModelScope.launch {
            app.cloudFindRepository.observeDevices(uid)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (activeCloudUid == uid) {
                        _cloudState.value = _cloudState.value.copy(
                            isLoadingDevices = false,
                            error = fsError?.localizedMessage
                                ?: error.localizedMessage
                                ?: "Cloud sync unavailable."
                        )
                    }
                }
                .collect { deviceList ->
                    if (activeCloudUid == uid) {
                        _cloudState.value = CloudUiState(
                            devices = deviceList,
                            isLoadingDevices = false,
                            error = null
                        )
                    }
                }
        }

        commandsListenerJob = viewModelScope.launch {
            app.cloudFindRepository.observeCommandsForDevice(uid, currentDeviceId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (activeCloudUid == uid) {
                        _cloudState.value = _cloudState.value.copy(
                            error = fsError?.localizedMessage
                                ?: error.localizedMessage
                                ?: "Command listener interrupted."
                        )
                    }
                }
                .collect { pendingCommands ->
                    pendingCommands.forEach { cmd ->
                        if (cmd.id.isNotBlank() &&
                            cmd.id !in processedCommandIds &&
                            inFlightCommandIds.add(cmd.id)
                        ) {
                            viewModelScope.launch {
                                try {
                                    executeIncomingCloudCommand(cmd)
                                } finally {
                                    inFlightCommandIds.remove(cmd.id)
                                }
                            }
                        }
                    }
                }
        }

        syncCurrentDeviceToCloud()
    }

    fun detachCloudSession() {
        devicesListenerJob?.cancel()
        devicesListenerJob = null
        commandsListenerJob?.cancel()
        commandsListenerJob = null
        activeCloudUid = null
        processedCommandIds.clear()
        inFlightCommandIds.clear()
        _cloudState.value = CloudUiState()
    }

    fun syncCurrentDeviceToCloud(showToast: Boolean = false) {
        viewModelScope.launch {
            val result = app.antiTheftMonitor.syncNow(
                reason = if (showToast) "MANUAL" else "AUTO",
                requestFreshLocation = showToast
            )
            if (result.isSuccess) {
                if (showToast) {
                    soundEngine.playCommandExecuted()
                    _portalState.value = _portalState.value.copy(statusNotice = "Cloud telemetry & location synced")
                }
            } else {
                val msg = result.exceptionOrNull()?.localizedMessage ?: "Saved offline for auto-sync."
                if (showToast) {
                    _cloudState.value = _cloudState.value.copy(error = msg)
                    soundEngine.playErrorTone()
                    _portalState.value = _portalState.value.copy(statusNotice = msg)
                }
            }
        }
    }

    fun sendCloudCommand(
        targetDeviceId: String,
        action: CloudCommandAction,
        message: String,
        adminName: String,
        adminPhone: String
    ) {
        viewModelScope.launch {
            val result = app.cloudFindRepository.sendCommand(
                targetDeviceId = targetDeviceId,
                action = action,
                message = message,
                adminName = adminName.ifBlank { settings.value.adminName },
                adminPhone = adminPhone.ifBlank { settings.value.adminPhone }
            )
            if (result.isSuccess) {
                soundEngine.playCommandExecuted()
                _portalState.value = _portalState.value.copy(
                    statusNotice = "Sent ${action.name.replace('_', ' ').lowercase()} command"
                )
            } else {
                soundEngine.playErrorTone()
                _portalState.value = _portalState.value.copy(
                    statusNotice = result.exceptionOrNull()?.localizedMessage ?: "Failed to send command"
                )
            }
        }
    }

    private suspend fun executeIncomingCloudCommand(cmd: RemoteCommand) {
        val action = runCatching { CloudCommandAction.valueOf(cmd.action) }.getOrNull()
        val outcome: Pair<Boolean, String> = when (action) {
            CloudCommandAction.LOCATE -> {
                val snap = app.cloudDeviceExecutor.fetchFreshLocationSnapshot(timeoutMs = 5000L)
                if (snap != null) {
                    true to "Location (${snap.source}): ${"%.5f".format(snap.lat)}, ${"%.5f".format(snap.lng)}"
                } else {
                    false to "Location unavailable (enable location permission or wait for fix)."
                }
            }

            CloudCommandAction.LOCK_DEVICE -> {
                val lockRes = app.cloudDeviceExecutor.lockScreenNow()
                if (!lockRes.first) {
                    RemoteGuardService.triggerLostMode(
                        context = app,
                        message = cmd.message.ifBlank { settings.value.lostRecoveryMessage },
                        adminName = cmd.adminName.ifBlank { settings.value.adminName },
                        adminPhone = cmd.adminPhone.ifBlank { settings.value.adminPhone },
                        ringSiren = false
                    )
                    false to "${lockRes.second} Showed Lost Mode popup instead."
                } else {
                    lockRes
                }
            }

            CloudCommandAction.LOST_MODE_ON -> {
                val msg = cmd.message.ifBlank { settings.value.lostRecoveryMessage }
                val name = cmd.adminName.ifBlank { settings.value.adminName }
                val phone = cmd.adminPhone.ifBlank { settings.value.adminPhone }
                RemoteGuardService.triggerLostMode(
                    context = app,
                    message = msg,
                    adminName = name,
                    adminPhone = phone,
                    ringSiren = false
                )
                speechEngine.speak(msg, force = true)
                true to "Lost Mode popup displayed."
            }

            CloudCommandAction.LOST_MODE_OFF -> {
                RemoteGuardService.clearLostMode(app)
                true to "Lost Mode cleared."
            }

            CloudCommandAction.SIREN_ON -> {
                app.sirenEngine.startSiren()
                RemoteGuardStateBus.update { it.copy(isSirenPlaying = true) }
                true to "Remote siren activated."
            }

            CloudCommandAction.SIREN_OFF -> {
                stopLocalSiren()
                true to "Remote siren stopped."
            }

            CloudCommandAction.TORCH_ON -> deviceController.setTorch(true)
            CloudCommandAction.TORCH_OFF -> deviceController.setTorch(false)

            CloudCommandAction.SPEAK -> {
                val spoken = cmd.message.ifBlank { "Attention. This phone is controlled by its owner." }
                speechEngine.speak(spoken, force = true)
                true to "Spoke aloud: $spoken"
            }

            CloudCommandAction.AI_COMMAND -> {
                val text = cmd.message.trim()
                if (text.isBlank()) {
                    false to "Empty AI command."
                } else {
                    val res = app.commandEngine.processCommand(text, source = "CLOUD")
                    speechEngine.speak(res.spokenReply, force = true)
                    res.success to res.spokenReply
                }
            }

            CloudCommandAction.ERASE_APP_DATA -> {
                repository.clearAllLocalData()
                true to "DR.Strange Ai local data erased."
            }

            CloudCommandAction.FACTORY_RESET -> app.cloudDeviceExecutor.factoryWipeNow()

            null -> false to "Unknown command action: ${cmd.action}"
        }

        processedCommandIds.add(cmd.id)
        RemoteGuardStateBus.addLog("CLOUD_${cmd.action}", outcome.second, "CLOUD")
        app.cloudFindRepository.completeCommand(cmd.id, outcome.first, outcome.second)
        refreshTelemetry()
        syncCurrentDeviceToCloud(showToast = false)
    }

    override fun onCleared() {
        detachCloudSession()
        super.onCleared()
    }
}
