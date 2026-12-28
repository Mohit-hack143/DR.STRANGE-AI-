package com.example.engine

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import com.example.service.SanctumDeviceAdminReceiver
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class CachedLocationSnapshot(
    val lat: Double,
    val lng: Double,
    val source: String, // GPS, NETWORK, PASSIVE, CACHED
    val accuracyMeters: Float = 0f,
    val timestampMs: Long = System.currentTimeMillis()
)

class CloudDeviceExecutor(private val context: Context) {

    private val metaPrefs by lazy {
        context.getSharedPreferences("sanctum_device_meta", Context.MODE_PRIVATE)
    }

    fun deviceAdminComponent(): ComponentName =
        ComponentName(context, SanctumDeviceAdminReceiver::class.java)

    fun isDeviceAdminActive(): Boolean {
        val dpm = context.getSystemService(DevicePolicyManager::class.java) ?: return false
        return dpm.isAdminActive(deviceAdminComponent())
    }

    fun buildEnableDeviceAdminIntent(): Intent {
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, deviceAdminComponent())
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Enable so DR.Strange Ai can lock or erase this phone remotely if lost via your Gmail account."
            )
        }
    }

    fun lockScreenNow(): Pair<Boolean, String> {
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
            ?: return false to "DevicePolicyManager unavailable"
        return if (dpm.isAdminActive(deviceAdminComponent())) {
            runCatching {
                dpm.lockNow()
                true to "Device screen locked remotely."
            }.getOrElse {
                false to "Lock failed: ${it.localizedMessage}"
            }
        } else {
            false to "Device Admin permission not enabled on target phone."
        }
    }

    fun factoryWipeNow(): Pair<Boolean, String> {
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
            ?: return false to "DevicePolicyManager unavailable"
        return if (dpm.isAdminActive(deviceAdminComponent())) {
            runCatching {
                dpm.wipeData(0)
                true to "Factory reset initiated."
            }.getOrElse {
                false to "Wipe failed: ${it.localizedMessage}"
            }
        } else {
            false to "Device Admin permission required for Factory Reset."
        }
    }

    fun hasLocationPermission(): Boolean {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return hasFine || hasCoarse
    }

    fun isNetworkOnline(): Boolean {
        return runCatching {
            val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(false)
    }

    fun getLastKnownLatLng(): Pair<Double, Double>? {
        val snap = getBestLocationSnapshot() ?: return null
        return snap.lat to snap.lng
    }

    /**
     * Checks GPS -> Network (Wi-Fi/Cell) -> Passive providers and persists the best fix
     * locally. Falls back to the persistent offline cache when providers are off/unavailable.
     */
    fun getBestLocationSnapshot(): CachedLocationSnapshot? {
        if (hasLocationPermission()) {
            val fresh = runCatching {
                val lm = context.getSystemService(LocationManager::class.java) ?: return@runCatching null
                val providers = listOf(
                    LocationManager.GPS_PROVIDER,
                    LocationManager.NETWORK_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER
                )
                val best = providers.mapNotNull { provider ->
                    runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
                }.maxByOrNull { it.time }

                best?.toSnapshot()
            }.getOrNull()

            if (fresh != null) {
                saveCachedLocation(fresh)
                return fresh
            }
        }
        return loadCachedLocation()
    }

    /**
     * Attempts a single-shot fresh location fix via Network (works even if GPS is off)
     * or GPS on Android 11+, then falls back to best cached location.
     */
    suspend fun fetchFreshLocationSnapshot(timeoutMs: Long = 4500L): CachedLocationSnapshot? {
        if (!hasLocationPermission()) return loadCachedLocation()
        val lm = context.getSystemService(LocationManager::class.java) ?: return getBestLocationSnapshot()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val candidateProviders = buildList {
                if (runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                    add(LocationManager.NETWORK_PROVIDER)
                }
                if (runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
                    add(LocationManager.GPS_PROVIDER)
                }
            }
            for (provider in candidateProviders) {
                val loc = withTimeoutOrNull(timeoutMs) {
                    requestSingleLocationApi30(lm, provider)
                }
                if (loc != null) {
                    val snap = loc.toSnapshot()
                    saveCachedLocation(snap)
                    return snap
                }
            }
        }
        return getBestLocationSnapshot()
    }

    private suspend fun requestSingleLocationApi30(
        lm: LocationManager,
        provider: String
    ): Location? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        suspendCancellableCoroutine { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            try {
                lm.getCurrentLocation(
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context)
                ) { location ->
                    if (cont.isActive) cont.resume(location)
                }
            } catch (_: SecurityException) {
                if (cont.isActive) cont.resume(null)
            } catch (_: Exception) {
                if (cont.isActive) cont.resume(null)
            }
        }
    } else {
        null
    }

    private fun Location.toSnapshot(): CachedLocationSnapshot {
        val label = when (provider) {
            LocationManager.GPS_PROVIDER -> "GPS"
            LocationManager.NETWORK_PROVIDER -> "NETWORK"
            LocationManager.PASSIVE_PROVIDER -> "PASSIVE"
            else -> "CACHED"
        }
        return CachedLocationSnapshot(
            lat = latitude,
            lng = longitude,
            source = label,
            accuracyMeters = if (hasAccuracy()) accuracy else 0f,
            timestampMs = if (time > 0L) time else System.currentTimeMillis()
        )
    }

    fun saveCachedLocation(snapshot: CachedLocationSnapshot) {
        val existingTime = metaPrefs.getLong(KEY_LOC_TIME_MS, 0L)
        if (snapshot.timestampMs < existingTime && existingTime > 0L) return
        metaPrefs.edit()
            .putString(KEY_LOC_LAT, snapshot.lat.toString())
            .putString(KEY_LOC_LNG, snapshot.lng.toString())
            .putString(KEY_LOC_SOURCE, snapshot.source)
            .putFloat(KEY_LOC_ACC, snapshot.accuracyMeters)
            .putLong(KEY_LOC_TIME_MS, snapshot.timestampMs)
            .apply()
    }

    fun loadCachedLocation(): CachedLocationSnapshot? {
        val lat = metaPrefs.getString(KEY_LOC_LAT, null)?.toDoubleOrNull() ?: return null
        val lng = metaPrefs.getString(KEY_LOC_LNG, null)?.toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
        val source = metaPrefs.getString(KEY_LOC_SOURCE, "CACHED") ?: "CACHED"
        val acc = metaPrefs.getFloat(KEY_LOC_ACC, 0f)
        val ts = metaPrefs.getLong(KEY_LOC_TIME_MS, 0L)
        return CachedLocationSnapshot(lat = lat, lng = lng, source = source, accuracyMeters = acc, timestampMs = ts)
    }

    fun setPendingSync(pending: Boolean) {
        metaPrefs.edit().putBoolean(KEY_PENDING_SYNC, pending).apply()
    }

    fun isPendingSync(): Boolean = metaPrefs.getBoolean(KEY_PENDING_SYNC, false)

    fun setLastSyncTimeMs(timeMs: Long) {
        metaPrefs.edit().putLong(KEY_LAST_SYNC_MS, timeMs).apply()
    }

    fun getLastSyncTimeMs(): Long = metaPrefs.getLong(KEY_LAST_SYNC_MS, 0L)

    companion object {
        private const val KEY_LOC_LAT = "cached_loc_lat"
        private const val KEY_LOC_LNG = "cached_loc_lng"
        private const val KEY_LOC_SOURCE = "cached_loc_source"
        private const val KEY_LOC_ACC = "cached_loc_acc"
        private const val KEY_LOC_TIME_MS = "cached_loc_time_ms"
        private const val KEY_PENDING_SYNC = "pending_cloud_sync"
        private const val KEY_LAST_SYNC_MS = "last_cloud_sync_ms"
    }
}
