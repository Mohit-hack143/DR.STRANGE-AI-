package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ShortcutActionType(val label: String) {
    OPEN_APP("Open App"),
    TOGGLE_TORCH("Flashlight"),
    SET_VOLUME("Volume Level"),
    SYSTEM_PANEL("System Panel"),
    CALL_NUMBER("Call Contact / #"),
    SPEAK_CUSTOM("Custom AI Reply"),
    MULTI_ROUTINE("Sanctum Routine")
}

@Entity(tableName = "voice_shortcuts")
data class VoiceShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val triggerPhrase: String,
    val actionType: String,
    val actionPayload: String,
    val spokenReply: String,
    val isEnabled: Boolean = true,
    val usageCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "spam_rules")
data class SpamRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val pattern: String,
    val label: String,
    val isPrefix: Boolean = true,
    val isEnabled: Boolean = true,
    val hitCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "call_logs")
data class CallLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val phoneNumber: String,
    val callerName: String,
    val disposition: String, // "BLOCKED_SPAM", "ANNOUNCED", "ALLOWED", "OUTGOING"
    val reason: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "command_history")
data class CommandHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val transcript: String,
    val response: String,
    val intentType: String,
    val latencyMs: Long,
    val source: String, // "VOICE", "WAKE", "SHORTCUT", "TEXT"
    val timestamp: Long = System.currentTimeMillis()
)
