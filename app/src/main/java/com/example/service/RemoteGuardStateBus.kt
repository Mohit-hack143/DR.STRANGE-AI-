package com.example.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.Inet4Address
import java.net.NetworkInterface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RemoteEventItem(
    val id: Long = System.nanoTime(),
    val timestamp: String = SimpleDateFormat("h:mm:ss a", Locale.getDefault()).format(Date()),
    val action: String,
    val detail: String,
    val source: String
)

data class RemoteGuardState(
    val isServerRunning: Boolean = false,
    val serverUrl: String = "",
    val localIp: String = "0.0.0.0",
    val port: Int = 8080,
    val lastError: String? = null,
    val isLostModeActive: Boolean = false,
    val lostMessage: String = "This phone is lost. Please tap Talk to Admin below to contact the owner immediately.",
    val adminName: String = "Device Admin",
    val adminPhone: String = "",
    val isSirenPlaying: Boolean = false,
    val commandCount: Int = 0,
    val eventLogs: List<RemoteEventItem> = emptyList()
)

object RemoteGuardStateBus {
    private val _state = MutableStateFlow(RemoteGuardState())
    val state: StateFlow<RemoteGuardState> = _state.asStateFlow()

    fun update(transform: (RemoteGuardState) -> RemoteGuardState) {
        _state.value = transform(_state.value)
    }

    fun addLog(action: String, detail: String, source: String) {
        val item = RemoteEventItem(action = action, detail = detail, source = source)
        _state.value = _state.value.copy(
            commandCount = _state.value.commandCount + 1,
            eventLogs = (listOf(item) + _state.value.eventLogs).take(30)
        )
    }

    fun clearLogs() {
        _state.value = _state.value.copy(eventLogs = emptyList())
    }

    fun findLocalIpv4(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "127.0.0.1"
            val candidates = mutableListOf<String>()
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                for (addr in intf.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        // Prefer standard Wi-Fi / Hotspot subnets
                        if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                            candidates.add(ip)
                        }
                    }
                }
            }
            candidates.firstOrNull() ?: "127.0.0.1"
        }.getOrDefault("127.0.0.1")
    }
}
