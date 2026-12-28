package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        VoiceShortcutEntity::class,
        SpamRuleEntity::class,
        CallLogEntity::class,
        CommandHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SanctumDatabase : RoomDatabase() {
    abstract fun sanctumDao(): SanctumDao

    companion object {
        @Volatile
        private var INSTANCE: SanctumDatabase? = null

        fun getInstance(context: Context): SanctumDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): SanctumDatabase {
            return Room.databaseBuilder(
                context,
                SanctumDatabase::class.java,
                "dr_strange_sanctum.db"
            ).addCallback(object : Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    CoroutineScope(Dispatchers.IO).launch {
                        seedDefaults(getInstance(context).sanctumDao())
                    }
                }
            }).build()
        }

        suspend fun seedDefaults(dao: SanctumDao) {
            val defaultShortcuts = listOf(
                VoiceShortcutEntity(
                    title = "Night Mode Sanctum",
                    triggerPhrase = "night mode",
                    actionType = ShortcutActionType.MULTI_ROUTINE.name,
                    actionPayload = "torch_off|volume_20",
                    spokenReply = "Night mode engaged. Torch sealed and volume lowered."
                ),
                VoiceShortcutEntity(
                    title = "Portal Torch",
                    triggerPhrase = "lumos",
                    actionType = ShortcutActionType.TOGGLE_TORCH.name,
                    actionPayload = "on",
                    spokenReply = "Igniting mystic light."
                ),
                VoiceShortcutEntity(
                    title = "Sanctum Brief",
                    triggerPhrase = "status report",
                    actionType = ShortcutActionType.MULTI_ROUTINE.name,
                    actionPayload = "brief_time_battery",
                    spokenReply = "All local neural shields are online."
                ),
                VoiceShortcutEntity(
                    title = "Silent Shield",
                    triggerPhrase = "focus mode",
                    actionType = ShortcutActionType.SET_VOLUME.name,
                    actionPayload = "0",
                    spokenReply = "Silence spell cast. Audio muted."
                ),
                VoiceShortcutEntity(
                    title = "Max Energy",
                    triggerPhrase = "party time",
                    actionType = ShortcutActionType.SET_VOLUME.name,
                    actionPayload = "100",
                    spokenReply = "Amplifying audio to maximum power."
                ),
                VoiceShortcutEntity(
                    title = "Open Camera Portal",
                    triggerPhrase = "selfie time",
                    actionType = ShortcutActionType.OPEN_APP.name,
                    actionPayload = "camera",
                    spokenReply = "Opening the visual portal."
                )
            )
            defaultShortcuts.forEach { dao.insertShortcut(it) }

            val defaultSpamRules = listOf(
                SpamRuleEntity(
                    pattern = "140",
                    label = "India Telemarketer Prefix (140)",
                    isPrefix = true
                ),
                SpamRuleEntity(
                    pattern = "+91140",
                    label = "Promo Robocall (+91140)",
                    isPrefix = true
                ),
                SpamRuleEntity(
                    pattern = "160",
                    label = "Service/Promotional Block (160)",
                    isPrefix = true
                ),
                SpamRuleEntity(
                    pattern = "1800",
                    label = "Automated Toll-Free Spam",
                    isPrefix = true,
                    isEnabled = false
                )
            )
            defaultSpamRules.forEach { dao.insertSpamRule(it) }
        }
    }
}
