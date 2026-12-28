package com.example.service

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OrbPhase {
    IDLE,
    ARMED,
    LISTENING,
    PROCESSING,
    SPEAKING
}

data class WakeServiceStatus(
    val isRunning: Boolean = false,
    val liveMicLevel: Float = 0f,
    val lastDetectedText: String = "",
    val lastError: String? = null,
    val wakeHitCount: Int = 0
)

object WakeWordStateBus {
    private val _serviceStatus = MutableStateFlow(WakeServiceStatus())
    val serviceStatus: StateFlow<WakeServiceStatus> = _serviceStatus.asStateFlow()

    private val _wakeTriggered = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val wakeTriggered: SharedFlow<String> = _wakeTriggered.asSharedFlow()

    private val _spamBlockedEvent = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val spamBlockedEvent: SharedFlow<String> = _spamBlockedEvent.asSharedFlow()

    fun updateStatus(transform: (WakeServiceStatus) -> WakeServiceStatus) {
        _serviceStatus.value = transform(_serviceStatus.value)
    }

    fun emitWakeDetected(matchedPhrase: String) {
        _serviceStatus.value = _serviceStatus.value.copy(
            wakeHitCount = _serviceStatus.value.wakeHitCount + 1,
            lastDetectedText = matchedPhrase
        )
        _wakeTriggered.tryEmit(matchedPhrase)
    }

    fun emitSpamBlocked(number: String) {
        _spamBlockedEvent.tryEmit(number)
    }
}
