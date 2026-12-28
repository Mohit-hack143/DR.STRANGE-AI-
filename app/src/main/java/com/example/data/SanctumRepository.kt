package com.example.data

import com.example.data.local.CallLogEntity
import com.example.data.local.CommandHistoryEntity
import com.example.data.local.PreferencesStore
import com.example.data.local.SanctumDao
import com.example.data.local.SanctumSettings
import com.example.data.local.SpamRuleEntity
import com.example.data.local.VoiceShortcutEntity
import kotlinx.coroutines.flow.Flow

class SanctumRepository(
    private val dao: SanctumDao,
    val preferences: PreferencesStore
) {
    val settings: Flow<SanctumSettings> = preferences.settingsFlow
    val shortcuts: Flow<List<VoiceShortcutEntity>> = dao.observeShortcuts()
    val spamRules: Flow<List<SpamRuleEntity>> = dao.observeSpamRules()
    val callLogs: Flow<List<CallLogEntity>> = dao.observeCallLogs()
    val commandHistory: Flow<List<CommandHistoryEntity>> = dao.observeCommandHistory()

    suspend fun getEnabledShortcuts(): List<VoiceShortcutEntity> = dao.getEnabledShortcuts()
    suspend fun saveShortcut(shortcut: VoiceShortcutEntity): Long = dao.insertShortcut(shortcut)
    suspend fun updateShortcut(shortcut: VoiceShortcutEntity) = dao.updateShortcut(shortcut)
    suspend fun deleteShortcut(shortcut: VoiceShortcutEntity) = dao.deleteShortcut(shortcut)
    suspend fun incrementShortcutUsage(id: Int) = dao.incrementShortcutUsage(id)

    suspend fun getEnabledSpamRules(): List<SpamRuleEntity> = dao.getEnabledSpamRules()
    suspend fun saveSpamRule(rule: SpamRuleEntity): Long = dao.insertSpamRule(rule)
    suspend fun updateSpamRule(rule: SpamRuleEntity) = dao.updateSpamRule(rule)
    suspend fun deleteSpamRule(rule: SpamRuleEntity) = dao.deleteSpamRule(rule)
    suspend fun incrementSpamRuleHit(id: Int) = dao.incrementSpamRuleHit(id)

    suspend fun logCall(log: CallLogEntity) = dao.insertCallLog(log)
    suspend fun clearCallLogs() = dao.clearCallLogs()

    suspend fun logCommand(entry: CommandHistoryEntity) = dao.insertCommandHistory(entry)
    suspend fun clearCommandHistory() = dao.clearCommandHistory()

    suspend fun clearAllLocalData() {
        dao.clearCallLogs()
        dao.clearCommandHistory()
        dao.clearAllShortcuts()
        dao.clearAllSpamRules()
    }
}
