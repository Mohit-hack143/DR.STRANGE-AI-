package com.example.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import androidx.core.app.NotificationCompat
import com.example.DrStrangeApp
import com.example.R
import com.example.data.local.CallLogEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SanctumCallScreeningService : CallScreeningService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onScreenCall(callDetails: Call.Details) {
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val rawNumber = callDetails.handle?.schemeSpecificPart.orEmpty()
        val normalized = rawNumber.filter { it.isDigit() || it == '+' }
        val app = application as DrStrangeApp

        serviceScope.launch {
            val settings = app.repository.settings.first()
            val rules = app.repository.getEnabledSpamRules()
            val contactName = app.deviceController.lookupContactNameByNumber(rawNumber)

            // 1. Spam evaluation
            val matchedRule = if (settings.spamAutoBlockEnabled) {
                rules.firstOrNull { rule ->
                    val pat = rule.pattern.filter { it.isDigit() || it == '+' }
                    if (pat.isBlank()) false
                    else if (rule.isPrefix) normalized.startsWith(pat) || normalized.removePrefix("+91").startsWith(pat)
                    else normalized == pat || normalized.endsWith(pat)
                }
            } else null

            val isBlockedUnknown = settings.blockUnknownNumbers && contactName == null && rawNumber.isNotBlank()

            if (matchedRule != null || isBlockedUnknown) {
                val reason = matchedRule?.label ?: "Unknown caller blocked"
                matchedRule?.let { app.repository.incrementSpamRuleHit(it.id) }
                app.repository.logCall(
                    CallLogEntity(
                        phoneNumber = rawNumber.ifBlank { "Private" },
                        callerName = contactName ?: "Spam / Blocked",
                        disposition = "BLOCKED_SPAM",
                        reason = reason
                    )
                )
                WakeWordStateBus.emitSpamBlocked(rawNumber.ifBlank { "Spam" })
                app.soundEngine.playSpamBlocked()
                postShieldNotification(
                    title = "Spam Call Blocked",
                    body = "${rawNumber.ifBlank { "Private number" }} • $reason"
                )
                respondToCall(
                    callDetails,
                    CallResponse.Builder()
                        .setDisallowCall(true)
                        .setRejectCall(true)
                        .setSkipCallLog(false)
                        .setSkipNotification(false)
                        .build()
                )
                return@launch
            }

            // 2. Allow call & read out caller name aloud if enabled
            val displayCaller = contactName ?: rawNumber.ifBlank { "Unknown Caller" }
            respondToCall(callDetails, CallResponse.Builder().build())

            val disposition = if (settings.callerAnnouncerEnabled) "ANNOUNCED" else "ALLOWED"
            app.repository.logCall(
                CallLogEntity(
                    phoneNumber = rawNumber.ifBlank { "Private" },
                    callerName = displayCaller,
                    disposition = disposition,
                    reason = if (settings.callerAnnouncerEnabled) "Caller name announced" else "Screened & allowed"
                )
            )

            if (settings.callerAnnouncerEnabled) {
                app.soundEngine.playCallAnnounceChime()
                delay(280)
                app.speechEngine.speak("Incoming call from $displayCaller", force = true)
            }
        }
    }

    private fun postShieldNotification(title: String, body: String) {
        val mgr = getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_CALLS,
                getString(R.string.notification_channel_calls_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.notification_channel_calls_desc)
            }
            mgr.createNotificationChannel(channel)
        }
        val notif = NotificationCompat.Builder(this, CHANNEL_CALLS)
            .setSmallIcon(R.drawable.ic_drstrange_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .build()
        mgr.notify((System.currentTimeMillis() and 0xFFFF).toInt(), notif)
    }

    companion object {
        const val CHANNEL_CALLS = "sanctum_call_shield_channel"
    }
}
