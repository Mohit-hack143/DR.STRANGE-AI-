package com.example

import android.app.Application
import com.example.data.SanctumRepository
import com.example.data.cloud.CloudFindRepository
import com.example.data.local.PreferencesStore
import com.example.data.local.SanctumDatabase
import com.example.engine.AntiTheftSyncMonitor
import com.example.engine.ArcaneSoundEngine
import com.example.engine.ArcaneSpeechEngine
import com.example.engine.CloudDeviceExecutor
import com.example.engine.DeviceController
import com.example.engine.LocalCommandEngine
import com.example.engine.RemoteAdminClient
import com.example.engine.RemoteSirenEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DrStrangeApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var repository: SanctumRepository
        private set
    lateinit var deviceController: DeviceController
        private set
    lateinit var soundEngine: ArcaneSoundEngine
        private set
    lateinit var speechEngine: ArcaneSpeechEngine
        private set
    lateinit var commandEngine: LocalCommandEngine
        private set
    lateinit var sirenEngine: RemoteSirenEngine
        private set
    lateinit var remoteAdminClient: RemoteAdminClient
        private set
    lateinit var cloudDeviceExecutor: CloudDeviceExecutor
        private set
    val cloudFindRepository: CloudFindRepository by lazy { CloudFindRepository(this) }
    lateinit var antiTheftMonitor: AntiTheftSyncMonitor
        private set

    override fun onCreate() {
        super.onCreate()
        val database = SanctumDatabase.getInstance(this)
        val prefs = PreferencesStore(this)
        repository = SanctumRepository(database.sanctumDao(), prefs)
        deviceController = DeviceController(this)
        soundEngine = ArcaneSoundEngine(this)
        speechEngine = ArcaneSpeechEngine(this)
        commandEngine = LocalCommandEngine(repository, deviceController)
        sirenEngine = RemoteSirenEngine(this)
        remoteAdminClient = RemoteAdminClient()
        cloudDeviceExecutor = CloudDeviceExecutor(this)
        antiTheftMonitor = AntiTheftSyncMonitor(
            context = this,
            executor = cloudDeviceExecutor,
            deviceController = deviceController,
            repository = repository,
            cloudRepository = cloudFindRepository
        )
        antiTheftMonitor.start()

        // Keep audio & TTS engines synchronized with local user preferences
        appScope.launch {
            repository.settings.collect { settings ->
                soundEngine.soundEffectsEnabled = settings.soundEffectsEnabled
                soundEngine.hapticsEnabled = settings.hapticsEnabled
                speechEngine.ttsEnabled = settings.ttsEnabled
                speechEngine.speechRate = settings.ttsSpeechRate
                speechEngine.pitch = settings.ttsPitch
                speechEngine.voiceLanguage = settings.voiceLanguage
            }
        }
    }
}
