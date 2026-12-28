package com.example.data.cloud

import android.content.Context
import android.provider.Settings
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CloudFindRepository(
    private val context: Context,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    )
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google first.")
    }

    fun getStableDeviceId(): String {
        val prefs = context.getSharedPreferences("sanctum_device_meta", Context.MODE_PRIVATE)
        val existing = prefs.getString("device_id", null)
        if (!existing.isNullOrBlank()) return existing
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().filter { it.isLetterOrDigit() }
        val generated = if (androidId.length >= 6) {
            "dev_$androidId"
        } else {
            "dev_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        }
        prefs.edit().putString("device_id", generated).apply()
        return generated
    }

    fun observeDevices(uid: String): Flow<List<ManagedDevice>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid/devices"
        emitAll(
            db.collection("users").document(uid).collection("devices")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ManagedDevice::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.lastSeenAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCommandsForDevice(uid: String, targetDeviceId: String): Flow<List<RemoteCommand>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid/commands"
        emitAll(
            db.collection("users").document(uid).collection("commands")
                .whereEqualTo("targetDeviceId", targetDeviceId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RemoteCommand::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { it.status == "PENDING" }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertCurrentDevice(
        deviceName: String,
        model: String,
        battery: Int,
        torchOn: Boolean,
        volume: Int,
        lostMode: Boolean,
        sirenActive: Boolean,
        adminName: String,
        adminPhone: String,
        lostMessage: String,
        lat: Double?,
        lng: Double?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/devices"
        return try {
            val uid = requireUserId()
            val deviceId = getStableDeviceId()
            val docRef = db.collection("users").document(uid).collection("devices").document(deviceId)
            docPath = docRef.path
            val existing = docRef.get().await()
            val onlineStatus = when {
                lostMode -> "LOST"
                else -> "ONLINE"
            }

            if (!existing.exists()) {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "deviceName" to deviceName.take(80).ifBlank { "My Phone" },
                    "model" to model.take(100).ifBlank { "Android" },
                    "battery" to battery.coerceIn(-1, 100),
                    "torchOn" to torchOn,
                    "volume" to volume.coerceIn(0, 100),
                    "lostMode" to lostMode,
                    "sirenActive" to sirenActive,
                    "adminName" to adminName.take(80),
                    "adminPhone" to adminPhone.take(32),
                    "lostMessage" to lostMessage.take(400),
                    "lat" to lat?.takeIf { it in -90.0..90.0 },
                    "lng" to lng?.takeIf { it in -180.0..180.0 },
                    "onlineStatus" to onlineStatus,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any?>(
                    "deviceName" to deviceName.take(80).ifBlank { "My Phone" },
                    "model" to model.take(100).ifBlank { "Android" },
                    "battery" to battery.coerceIn(-1, 100),
                    "torchOn" to torchOn,
                    "volume" to volume.coerceIn(0, 100),
                    "lostMode" to lostMode,
                    "sirenActive" to sirenActive,
                    "adminName" to adminName.take(80),
                    "adminPhone" to adminPhone.take(32),
                    "lostMessage" to lostMessage.take(400),
                    "onlineStatus" to onlineStatus,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (lat != null && lat in -90.0..90.0) updates["lat"] = lat
                if (lng != null && lng in -180.0..180.0) updates["lng"] = lng
                docRef.update(updates.filterValues { it != null }).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendCommand(
        targetDeviceId: String,
        action: CloudCommandAction,
        message: String = "",
        adminName: String = "",
        adminPhone: String = ""
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/commands"
        return try {
            val uid = requireUserId()
            require(targetDeviceId.isNotBlank()) { "Select a device first" }
            val cmdId = "cmd_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = db.collection("users").document(uid).collection("commands").document(cmdId)
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "targetDeviceId" to targetDeviceId,
                "action" to action.name,
                "message" to message.take(400),
                "adminName" to adminName.take(80),
                "adminPhone" to adminPhone.take(32),
                "status" to "PENDING",
                "resultText" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun completeCommand(
        commandId: String,
        success: Boolean,
        resultText: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/commands/$commandId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("commands").document(commandId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to if (success) "EXECUTED" else "FAILED",
                    "resultText" to resultText.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
