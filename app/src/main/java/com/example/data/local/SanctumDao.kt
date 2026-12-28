package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SanctumDao {
    // Voice Shortcuts
    @Query("SELECT * FROM voice_shortcuts ORDER BY isEnabled DESC, usageCount DESC, id ASC")
    fun observeShortcuts(): Flow<List<VoiceShortcutEntity>>

    @Query("SELECT * FROM voice_shortcuts WHERE isEnabled = 1")
    suspend fun getEnabledShortcuts(): List<VoiceShortcutEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShortcut(shortcut: VoiceShortcutEntity): Long

    @Update
    suspend fun updateShortcut(shortcut: VoiceShortcutEntity)

    @Delete
    suspend fun deleteShortcut(shortcut: VoiceShortcutEntity)

    @Query("UPDATE voice_shortcuts SET usageCount = usageCount + 1 WHERE id = :id")
    suspend fun incrementShortcutUsage(id: Int)

    // Spam Rules
    @Query("SELECT * FROM spam_rules ORDER BY isEnabled DESC, hitCount DESC, createdAt DESC")
    fun observeSpamRules(): Flow<List<SpamRuleEntity>>

    @Query("SELECT * FROM spam_rules WHERE isEnabled = 1")
    suspend fun getEnabledSpamRules(): List<SpamRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpamRule(rule: SpamRuleEntity): Long

    @Update
    suspend fun updateSpamRule(rule: SpamRuleEntity)

    @Delete
    suspend fun deleteSpamRule(rule: SpamRuleEntity)

    @Query("UPDATE spam_rules SET hitCount = hitCount + 1 WHERE id = :id")
    suspend fun incrementSpamRuleHit(id: Int)

    // Call Logs
    @Query("SELECT * FROM call_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeCallLogs(): Flow<List<CallLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallLog(log: CallLogEntity): Long

    @Query("DELETE FROM call_logs")
    suspend fun clearCallLogs()

    // Command History
    @Query("SELECT * FROM command_history ORDER BY timestamp DESC LIMIT 50")
    fun observeCommandHistory(): Flow<List<CommandHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCommandHistory(entry: CommandHistoryEntity): Long

    @Query("DELETE FROM command_history")
    suspend fun clearCommandHistory()

    @Query("DELETE FROM voice_shortcuts")
    suspend fun clearAllShortcuts()

    @Query("DELETE FROM spam_rules")
    suspend fun clearAllSpamRules()
}
