package com.example.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.SanctumRepository
import com.example.data.cloud.CloudFindRepository
import com.example.service.RemoteGuardStateBus
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class AntiTheftStatus(
    val isOnline: Boolean = true,
    val isLowBattery: Boolean = false,
    val pendingSync: Boolean = false,
    val lastSyncTimeMs: Long = 0L,
    val cachedLocation: CachedLocationSnapshot? = null,
    val lastEventNote: String = "Offline cache & auto-sync armed."
)

/**
 * Monitors connectivity recovery and low-battery events to cache the last-known location
 * (GPS -> Wi-Fi/Cell Network -> Passive) and auto-sync telemetry when the device returns online.
 */
class AntiTheftSyncMonitor(
    private val context: Context,
    private val executor: CloudDeviceExecutor,
    private val deviceController: DeviceController,
    private val repository: SanctumRepository,
    private val cloudRepository: CloudFindRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _status = MutableStateFlow(
        AntiTheftStatus(
            isOnline = executor.isNetworkOnline(),
            isLowBattery = deviceController.getBatteryPercent() in 0..15,
            pendingSync = executor.isPendingSync(),
            lastSyncTimeMs = executor.getLastSyncTimeMs(),
            cachedLocation = executor.loadCachedLocation()
        )
    )
    val status: StateFlow<AntiTheftStatus> = _status.asStateFlow()

    @Volatile
    private var started = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _status.value = _status.value.copy(
                isOnline = true,
                lastEventNote = "Back online — auto-syncing last location & status..."
            )
            scope.launch {
                syncNow(reason = "NETWORK_RECONNECTED", requestFreshLocation = false)
            }
        }

        override fun onLost(network: Network) {
            val onlineNow = executor.isNetworkOnline()
            if (!onlineNow) {
                val cached = executor.getBestLocationSnapshot()
                executor.setPendingSync(true)
                _status.value = _status.value.copy(
                    isOnline = false,
                    pendingSync = true,
                    cachedLocation = cached,
                    lastEventNote = "Offline — location cached locally, will auto-sync online."
                )
            }
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_BATTERY_LOW -> {
                    scope.launch {
                        val snap = executor.fetchFreshLocationSnapshot(timeoutMs = 3500L)
                        executor.setPendingSync(true)
                        _status.value = _status.value.copy(
                            isLowBattery = true,
                            pendingSync = true,
                            cachedLocation = snap,
                            lastEventNote = "Low battery! Last location saved automatically."
                        )
                        RemoteGuardStateBus.addLog(
                            "LOW_BATTERY_SAVE",
                            if (snap != null) "Saved ${snap.source} fix before shutdown" else "Low battery alert recorded",
                            "LOCAL"
                        )
                        syncNow(reason = "LOW_BATTERY", requestFreshLocation = false)
                    }
                }
                Intent.ACTION_BATTERY_OKAY -> {
                    _status.value = _status.value.copy(isLowBattery = false)
                }
            }
        }
    }

    fun start() {
        if (started) return
        started = true

        runCatching {
            val cm = context.getSystemService(ConnectivityManager::class.java)
            cm?.registerDefaultNetworkCallback(networkCallback)
        }

        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_LOW)
                addAction(Intent.ACTION_BATTERY_OKAY)
            }
            ContextCompat.registerReceiver(
                context,
                batteryReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
    }

    suspend fun syncNow(
        reason: String = "MANUAL",
        requestFreshLocation: Boolean = false
    ): Result<Unit> {
        val online = executor.isNetworkOnline()
        val snap = if (requestFreshLocation) {
            executor.fetchFreshLocationSnapshot(timeoutMs = 4500L)
        } else {
            executor.getBestLocationSnapshot()
        }
        val battery = deviceController.getBatteryPercent()
        val lowBat = battery in 0..15

        if (!online) {
            executor.setPendingSync(true)
            _status.value = _status.value.copy(
                isOnline = false,
                isLowBattery = lowBat,
                pendingSync = true,
                cachedLocation = snap,
                lastEventNote = "Offline ($reason) — saved locally, waiting for internet."
            )
            return Result.failure(IllegalStateException("Device offline. Saved locally for auto-sync."))
        }

        if (Firebase.auth.currentUser == null) {
            _status.value = _status.value.copy(
                isOnline = true,
                isLowBattery = lowBat,
                cachedLocation = snap,
                lastEventNote = "Local cache updated. Sign in with Gmail for cloud auto-sync."
            )
            return Result.failure(IllegalStateException("Sign in with Google to sync to cloud."))
        }

        val settings = repository.settings.first()
        val guard = RemoteGuardStateBus.state.value
        val modelName = listOfNotNull(
            Build.MANUFACTURER?.takeIf { it.isNotBlank() },
            Build.MODEL?.takeIf { it.isNotBlank() }
        ).joinToString(" ").ifBlank { "Android Phone" }

        val res = cloudRepository.upsertCurrentDevice(
            deviceName = modelName,
            model = modelName,
            battery = battery,
            torchOn = deviceController.isTorchOn(),
            volume = deviceController.getVolumePercent(),
            lostMode = guard.isLostModeActive,
            sirenActive = guard.isSirenPlaying,
            adminName = settings.adminName,
            adminPhone = settings.adminPhone,
            lostMessage = settings.lostRecoveryMessage,
            lat = snap?.lat,
            lng = snap?.lng
        )

        if (res.isSuccess) {
            val now = System.currentTimeMillis()
            executor.setPendingSync(false)
            executor.setLastSyncTimeMs(now)
            val srcText = snap?.source?.let { " ($it)" }.orEmpty()
            _status.value = AntiTheftStatus(
                isOnline = true,
                isLowBattery = lowBat,
                pendingSync = false,
                lastSyncTimeMs = now,
                cachedLocation = snap,
                lastEventNote = "Synced$srcText • $reason"
            )
        } else {
            executor.setPendingSync(true)
            _status.value = _status.value.copy(
                isOnline = true,
                isLowBattery = lowBat,
                pendingSync = true,
                cachedLocation = snap,
                lastEventNote = "Sync queued — will retry automatically."
            )
        }
        return res
    }
}
