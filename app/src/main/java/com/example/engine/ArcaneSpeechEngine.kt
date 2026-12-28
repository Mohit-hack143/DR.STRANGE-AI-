package com.example.engine

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class ArcaneSpeechEngine(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _activeVoiceLabel = MutableStateFlow("Initializing natural voice...")
    val activeVoiceLabel: StateFlow<String> = _activeVoiceLabel.asStateFlow()

    @Volatile
    var ttsEnabled: Boolean = true

    // Warm, natural human pacing & pitch defaults
    @Volatile
    var speechRate: Float = 0.96f

    @Volatile
    var pitch: Float = 1.0f

    @Volatile
    var voiceLanguage: String = "AUTO" // "AUTO" (Hindi + English), "EN", "HI"

    init {
        initTts()
    }

    private fun initTts() {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    applyVoiceSettings()
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                        }

                        override fun onDone(utteranceId: String?) {
                            _isSpeaking.value = false
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _isSpeaking.value = false
                        }
                    })
                }
            }
        }
    }

    private fun containsDevanagari(text: String): Boolean =
        text.any { it in '\u0900'..'\u097F' }

    private fun selectBestNaturalVoice(engine: TextToSpeech, targetLocale: Locale): Voice? {
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        if (voices.isEmpty()) return null

        val lang = targetLocale.language.lowercase(Locale.ROOT)
        val country = targetLocale.country.uppercase(Locale.ROOT)

        val candidates = voices.filter { v ->
            v.locale?.language?.lowercase(Locale.ROOT) == lang
        }
        if (candidates.isEmpty()) return null

        return candidates.maxByOrNull { v ->
            var score = 0
            // Exact region bonus (hi-IN, en-IN, en-US)
            if (v.locale?.country?.uppercase(Locale.ROOT) == country) score += 250
            // Quality bonus (highest natural/neural voice quality first)
            score += v.quality * 2
            // Prefer low latency / offline-ready natural voices
            if (!v.isNetworkConnectionRequired) score += 120
            // Prefer Google's natural neural/local variants when present
            val nameLower = v.name.lowercase(Locale.ROOT)
            if (nameLower.contains("local") || nameLower.contains("neural") || nameLower.contains("wavenet")) score += 80
            if (nameLower.contains("network")) score -= 30
            if (v.latency <= Voice.LATENCY_NORMAL) score += 40
            score
        }
    }

    fun applyVoiceSettings(forText: String? = null) {
        val engine = tts ?: return
        if (!ttsReady) return

        val wantHindi = when {
            !forText.isNullOrBlank() && containsDevanagari(forText) -> true
            voiceLanguage == "HI" -> true
            else -> false
        }

        val targetLocale = when {
            wantHindi -> Locale.forLanguageTag("hi-IN")
            voiceLanguage == "EN" -> Locale.forLanguageTag("en-IN")
            else -> Locale.forLanguageTag("en-IN")
        }

        var selectedVoice = selectBestNaturalVoice(engine, targetLocale)
        if (selectedVoice == null && !wantHindi) {
            selectedVoice = selectBestNaturalVoice(engine, Locale.US)
        }

        if (selectedVoice != null) {
            runCatching { engine.voice = selectedVoice }
            val tag = selectedVoice.locale?.toLanguageTag().orEmpty()
            val qLabel = when {
                selectedVoice.quality >= Voice.QUALITY_VERY_HIGH -> "HD"
                selectedVoice.quality >= Voice.QUALITY_HIGH -> "Natural"
                else -> "Standard"
            }
            val modeLabel = if (selectedVoice.isNetworkConnectionRequired) "Online" else "Offline"
            _activeVoiceLabel.value = "$tag • $qLabel ($modeLabel)"
        } else {
            val res = engine.setLanguage(targetLocale)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.US)
                _activeVoiceLabel.value = "en-US • Standard"
            } else {
                _activeVoiceLabel.value = "${targetLocale.toLanguageTag()} • Standard"
            }
        }

        engine.setSpeechRate(speechRate.coerceIn(0.75f, 1.35f))
        engine.setPitch(pitch.coerceIn(0.75f, 1.25f))
    }

    fun speak(text: String, force: Boolean = false, flush: Boolean = true) {
        if ((!ttsEnabled && !force) || text.isBlank()) return
        if (!ttsReady) {
            initTts()
            return
        }
        applyVoiceSettings(forText = text)
        val mode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        tts?.speak(text, mode, null, UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
        _isSpeaking.value = false
    }

    fun isRecognitionAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(
        preferOffline: Boolean,
        onReady: () -> Unit,
        onRmsChanged: (Float) -> Unit,
        onPartial: (String) -> Unit,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        stopListening()
        if (!isRecognitionAvailable()) {
            onError("On-device speech recognizer unavailable. Use the command bar below or install Google Speech Services.")
            return
        }
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = onReady()
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                onRmsChanged(normalized)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission needed"
                    SpeechRecognizer.ERROR_NO_MATCH -> "Suna nahi — orb tap karke phir se bolein."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out"
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy, try again"
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Offline Hindi/English voice pack install karein ya internet ON karein."
                    else -> "Voice capture stopped (code $error)"
                }
                onError(msg)
            }

            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (text.isNotBlank()) onResult(text) else onError("No speech detected")
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (text.isNotBlank()) onPartial(text)
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val langTag = when (voiceLanguage) {
            "HI" -> "hi-IN"
            "EN" -> "en-US"
            else -> "en-IN"
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag)
            if (voiceLanguage == "AUTO" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                putStringArrayListExtra(
                    RecognizerIntent.EXTRA_SUPPORTED_LANGUAGES,
                    arrayListOf("hi-IN", "en-IN", "en-US")
                )
            }
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            if (preferOffline) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
        }
        runCatching { recognizer.startListening(intent) }
            .onFailure { onError("Could not launch recognizer: ${it.localizedMessage}") }
    }

    fun stopListening() {
        runCatching {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    fun shutdown() {
        stopListening()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ttsReady = false
    }
}
