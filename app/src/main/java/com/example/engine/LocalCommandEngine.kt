package com.example.engine

import com.example.data.SanctumRepository
import com.example.data.local.CallLogEntity
import com.example.data.local.CommandHistoryEntity
import com.example.data.local.ShortcutActionType
import com.example.data.local.SpamRuleEntity
import com.example.data.local.VoiceShortcutEntity
import java.util.Locale

data class CommandExecutionResult(
    val spokenReply: String,
    val intentType: String,
    val success: Boolean,
    val latencyMs: Long
)

class LocalCommandEngine(
    private val repository: SanctumRepository,
    private val deviceController: DeviceController
) {

    suspend fun processCommand(
        rawInput: String,
        source: String = "VOICE"
    ): CommandExecutionResult {
        val startNanos = System.nanoTime()
        val input = rawInput.trim()
        val isHindiInput = input.any { it in '\u0900'..'\u097F' }

        // Preserve both Latin letters and Hindi Devanagari characters (\u0900-\u097F)
        val lower = input.lowercase(Locale.getDefault())
            .replace(Regex("[^a-z0-9\\u0900-\\u097F+\\s:]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (lower.isBlank()) {
            return CommandExecutionResult(
                spokenReply = if (isHindiInput) "जी, मैं सुन रहा हूँ। कृपया कमांड बोलें।"
                else "I am listening. Speak your command in Hindi or English.",
                intentType = "EMPTY",
                success = false,
                latencyMs = elapsedMs(startNanos)
            )
        }

        // 1. Check Custom User Voice Shortcuts in local Room DB first
        val shortcuts = repository.getEnabledShortcuts()
        val matchedShortcut = shortcuts.firstOrNull { sc ->
            val trig = sc.triggerPhrase.lowercase(Locale.getDefault()).trim()
            trig.isNotBlank() && (lower == trig || lower.contains(trig))
        }
        if (matchedShortcut != null) {
            val result = executeShortcut(matchedShortcut)
            val latency = elapsedMs(startNanos)
            repository.incrementShortcutUsage(matchedShortcut.id)
            repository.logCommand(
                CommandHistoryEntity(
                    transcript = input,
                    response = result.first,
                    intentType = "SHORTCUT:${matchedShortcut.title}",
                    latencyMs = latency,
                    source = "SHORTCUT"
                )
            )
            return CommandExecutionResult(
                spokenReply = result.first,
                intentType = "SHORTCUT",
                success = result.second,
                latencyMs = latency
            )
        }

        // 2. Full Bilingual (Hindi Devanagari + Hinglish + English) Local Intent Parser
        val (reply, intent, ok) = when {
            // Greetings / Identity
            containsAny(
                lower,
                "who are you", "your name", "tum kaun ho", "kaun ho", "hello", "hi strange", "hey strange",
                "नमस्ते", "नमस्कार", "हेलो", "हैलो", "कैसे हो", "कौन हो", "तुम कौन हो", "तुम्हारा नाम"
            ) -> {
                Triple(
                    if (isHindiInput) "नमस्ते। मैं डॉक्टर स्ट्रेंज ए.आई. हूँ। मैं पूरी तरह आपके फ़ोन पर ऑफलाइन और सुरक्षित रूप से काम करता हूँ।"
                    else "Hello. I am Doctor Strange A.I., running privately right here on your device in both Hindi and English.",
                    "IDENTITY",
                    true
                )
            }

            // Flashlight / Torch ON
            containsAny(lower, "flashlight", "torch", "light", "flash", "टॉर्च", "फ्लैशलाइट", "फ्लैश", "लाइट", "बत्ती") &&
                containsAny(lower, "on", "chalu", "open", "start", "enable", "ignite", "jala", "चालू", "ऑन", "जलाओ", "जला", "खोलो", "शुरू") -> {
                val (ok, msg) = deviceController.setTorch(true)
                val replyText = if (isHindiInput && ok) "टॉर्च चालू कर दी गई है।" else if (isHindiInput) "टॉर्च उपलब्ध नहीं है।" else msg
                Triple(replyText, "TORCH_ON", ok)
            }
            // Flashlight / Torch OFF
            containsAny(lower, "flashlight", "torch", "light", "flash", "टॉर्च", "फ्लैशलाइट", "फ्लैश", "लाइट", "बत्ती") &&
                containsAny(lower, "off", "band", "close", "stop", "disable", "bujha", "बंद", "ऑफ", "बुझाओ", "बुझा", "रोको") -> {
                val (ok, msg) = deviceController.setTorch(false)
                val replyText = if (isHindiInput && ok) "टॉर्च बंद कर दी गई है।" else if (isHindiInput) "टॉर्च उपलब्ध नहीं है।" else msg
                Triple(replyText, "TORCH_OFF", ok)
            }
            containsAny(lower, "toggle flashlight", "toggle torch", "lumos") -> {
                val (ok, msg) = deviceController.toggleTorch()
                Triple(msg, "TORCH_TOGGLE", ok)
            }

            // Volume Controls (English + Hinglish + Hindi)
            containsAny(lower, "mute", "silent", "shant", "chup", "awaaz band", "म्यूट", "साइलेंट", "शांत", "चुप", "आवाज़ बंद", "आवाज बंद") -> {
                deviceController.setVolumePercent(0)
                Triple(
                    if (isHindiInput) "फ़ोन की आवाज़ म्यूट कर दी गई है।" else "Audio muted.",
                    "VOLUME_MUTE",
                    true
                )
            }
            containsAny(lower, "max volume", "full volume", "volume full", "awaaz full", "आवाज़ फुल", "आवाज फुल", "फुल वॉल्यूम", "वॉल्यूम फुल") -> {
                deviceController.setVolumePercent(100)
                Triple(
                    if (isHindiInput) "आवाज़ सौ प्रतिशत कर दी गई है।" else "Volume set to 100 percent.",
                    "VOLUME_MAX",
                    true
                )
            }
            containsAny(
                lower,
                "volume up", "increase volume", "louder", "awaaz badhao", "sound badhao", "volume badhao",
                "आवाज़ बढ़ाओ", "आवाज बढ़ाओ", "वॉल्यूम बढ़ाओ", "साउंड बढ़ाओ", "तेज करो"
            ) -> {
                val msg = deviceController.adjustVolume(18)
                Triple(
                    if (isHindiInput) "आवाज़ बढ़ा दी गई है।" else msg,
                    "VOLUME_UP",
                    true
                )
            }
            containsAny(
                lower,
                "volume down", "decrease volume", "quieter", "awaaz kam", "sound kam", "volume kam",
                "आवाज़ कम", "आवाज कम", "वॉल्यूम कम", "साउंड कम", "धीमा करो"
            ) -> {
                val msg = deviceController.adjustVolume(-18)
                Triple(
                    if (isHindiInput) "आवाज़ कम कर दी गई है।" else msg,
                    "VOLUME_DOWN",
                    true
                )
            }
            lower.contains("volume") || lower.contains("वॉल्यूम") || lower.contains("आवाज़") || lower.contains("आवाज") -> {
                val number = Regex("(\\d{1,3})").find(lower)?.groupValues?.get(1)?.toIntOrNull()
                if (number != null) {
                    val msg = deviceController.setVolumePercent(number)
                    Triple(
                        if (isHindiInput) "आवाज़ ${number.coerceIn(0, 100)} प्रतिशत कर दी गई है।" else msg,
                        "VOLUME_SET",
                        true
                    )
                } else {
                    val pct = deviceController.getVolumePercent()
                    Triple(
                        if (isHindiInput) "अभी आवाज़ $pct प्रतिशत है।" else "Current volume is $pct percent.",
                        "VOLUME_STATUS",
                        true
                    )
                }
            }

            // Block Spam Number via Voice
            ((lower.contains("block") || lower.contains("ब्लॉक")) && Regex("\\+?\\d{3,}").containsMatchIn(lower)) -> {
                val num = Regex("\\+?\\d{3,}").find(lower)?.value.orEmpty()
                repository.saveSpamRule(
                    SpamRuleEntity(
                        pattern = num,
                        label = "Voice-blocked ($num)",
                        isPrefix = false
                    )
                )
                Triple(
                    if (isHindiInput) "स्पैम शील्ड अपडेट हो गई है। नंबर $num ब्लॉक कर दिया गया है।"
                    else "Spam shield updated. Number $num is now blocked locally.",
                    "SPAM_BLOCK_ADD",
                    true
                )
            }

            // Call Shield Toggles via Voice
            containsAny(lower, "caller name", "announce caller", "read caller", "कॉलर नाम") -> {
                val turnOff = containsAny(lower, "off", "band", "disable", "stop", "बंद")
                repository.preferences.setCallerAnnouncerEnabled(!turnOff)
                Triple(
                    when {
                        isHindiInput && turnOff -> "कॉलर नाम अनाउंसर बंद कर दिया गया है।"
                        isHindiInput -> "कॉलर नाम अनाउंसर चालू कर दिया गया है।"
                        turnOff -> "Caller name announcer paused."
                        else -> "Caller name announcer activated."
                    },
                    "CALLER_ANNOUNCER_TOGGLE",
                    true
                )
            }
            containsAny(lower, "spam shield", "spam block", "auto block", "स्पैम शील्ड") -> {
                val turnOff = containsAny(lower, "off", "band", "disable", "stop", "बंद")
                repository.preferences.setSpamAutoBlockEnabled(!turnOff)
                Triple(
                    when {
                        isHindiInput && turnOff -> "ऑटो स्पैम ब्लॉकिंग बंद कर दी गई है।"
                        isHindiInput -> "ऑटो स्पैम शील्ड चालू और सक्रिय है।"
                        turnOff -> "Auto spam blocking disabled."
                        else -> "Auto spam shield is armed and protecting your calls."
                    },
                    "SPAM_SHIELD_TOGGLE",
                    true
                )
            }

            // Outgoing Calls (English + Hinglish + Hindi)
            lower.startsWith("call ") || lower.startsWith("dial ") ||
                containsAny(lower, "call karo", "phone lagao", "कॉल करो", "फोन लगाओ", "फ़ोन लगाओ", "कॉल लगाओ") -> {
                val target = lower
                    .removePrefix("call ")
                    .removePrefix("dial ")
                    .replace("call karo", "")
                    .replace("phone lagao", "")
                    .replace("कॉल करो", "")
                    .replace("फोन लगाओ", "")
                    .replace("फ़ोन लगाओ", "")
                    .replace("कॉल लगाओ", "")
                    .replace("को", "")
                    .replace("ko", "")
                    .trim()
                val digits = Regex("\\+?\\d{3,}").find(target)?.value
                if (digits != null) {
                    val (ok, msg) = deviceController.placeCall(digits)
                    if (ok) {
                        repository.logCall(
                            CallLogEntity(
                                phoneNumber = digits,
                                callerName = deviceController.lookupContactNameByNumber(digits) ?: "Direct Dial",
                                disposition = "OUTGOING",
                                reason = "Voice command"
                            )
                        )
                    }
                    Triple(if (isHindiInput && ok) "$digits पर कॉल लगा रहा हूँ।" else msg, "CALL_NUMBER", ok)
                } else if (target.isNotBlank()) {
                    val contact = deviceController.lookupPhoneByContactName(target)
                    if (contact != null) {
                        val (ok, msg) = deviceController.placeCall(contact.second)
                        if (ok) {
                            repository.logCall(
                                CallLogEntity(
                                    phoneNumber = contact.second,
                                    callerName = contact.first,
                                    disposition = "OUTGOING",
                                    reason = "Voice call"
                                )
                            )
                        }
                        Triple(
                            when {
                                isHindiInput && ok -> "${contact.first} को कॉल लगा रहा हूँ।"
                                ok -> "Calling ${contact.first}."
                                else -> msg
                            },
                            "CALL_CONTACT",
                            ok
                        )
                    } else {
                        Triple(
                            if (isHindiInput) "$target कॉन्टैक्ट्स में नहीं मिला। कृपया सही नाम या नंबर बोलें।"
                            else "Could not find $target in contacts. Grant Contacts permission or speak the phone number.",
                            "CALL_NOT_FOUND",
                            false
                        )
                    }
                } else {
                    Triple(
                        if (isHindiInput) "कॉल करने के लिए नाम या नंबर बोलें।" else "Say a contact name or phone number to call.",
                        "CALL_EMPTY",
                        false
                    )
                }
            }

            // System Panels (Wi-Fi, Bluetooth, Brightness, Hotspot, Airplane)
            containsAny(lower, "wifi", "wi fi", "internet", "mobile data", "वाईफाई", "वाई फाई", "इंटरनेट", "डेटा") -> {
                deviceController.openSystemPanel("wifi")
                Triple(if (isHindiInput) "वाई-फाई और इंटरनेट सेटिंग्स खोल रहा हूँ।" else "Opening Wifi controls.", "PANEL_WIFI", true)
            }
            containsAny(lower, "bluetooth", "bt", "ब्लूटूथ") -> {
                deviceController.openSystemPanel("bluetooth")
                Triple(if (isHindiInput) "ब्लूटूथ सेटिंग्स खोल रहा हूँ।" else "Opening Bluetooth controls.", "PANEL_BT", true)
            }
            containsAny(lower, "brightness", "display", "screen light", "ब्राइटनेस", "रोशनी", "डिस्प्ले") -> {
                deviceController.openSystemPanel("brightness")
                Triple(if (isHindiInput) "डिस्प्ले और ब्राइटनेस सेटिंग्स खोल रहा हूँ।" else "Opening Brightness controls.", "PANEL_DISPLAY", true)
            }
            containsAny(lower, "airplane", "flight mode", "एयरप्लेन", "फ्लाइट मोड") -> {
                deviceController.openSystemPanel("airplane")
                Triple(if (isHindiInput) "फ्लाइट मोड सेटिंग्स खोल रहा हूँ।" else "Opening Airplane controls.", "PANEL_AIRPLANE", true)
            }
            containsAny(lower, "hotspot", "हॉटस्पॉट") -> {
                deviceController.openSystemPanel("hotspot")
                Triple(if (isHindiInput) "हॉटस्पॉट सेटिंग्स खोल रहा हूँ।" else "Opening Hotspot controls.", "PANEL_HOTSPOT", true)
            }

            // Battery / Time / Date Utilities
            containsAny(lower, "battery", "charge", "power left", "बैटरी", "चार्ज", "चार्जिंग") -> {
                val pct = deviceController.getBatteryPercent()
                val msg = when {
                    pct < 0 && isHindiInput -> "बैटरी की जानकारी उपलब्ध नहीं है।"
                    pct < 0 -> "Unable to read battery sensor."
                    isHindiInput -> "आपके फ़ोन की बैटरी अभी $pct प्रतिशत है।"
                    else -> "Battery is currently at $pct percent."
                }
                Triple(msg, "BATTERY", pct >= 0)
            }
            containsAny(
                lower,
                "what time", "current time", "time kya", "kitne baje", "tell time",
                "समय", "टाइम", "कितने बजे", "क्या समय"
            ) || lower == "time" -> {
                val t = deviceController.getFormattedTime()
                Triple(if (isHindiInput) "अभी समय $t है।" else "It is $t.", "TIME", true)
            }
            containsAny(lower, "date", "today", "aaj kya", "tarikh", "तारीख", "आज क्या", "आज की तारीख") -> {
                val d = deviceController.getFormattedDate()
                Triple(if (isHindiInput) "आज $d है।" else "Today is $d.", "DATE", true)
            }

            // Timers & Alarms
            lower.contains("timer") || lower.contains("टाइमर") -> {
                val amount = Regex("(\\d+)").find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 1
                val seconds = when {
                    lower.contains("second") || lower.contains("सेकंड") -> amount
                    lower.contains("hour") || lower.contains("घंट") -> amount * 3600
                    else -> amount * 60
                }
                val msg = deviceController.setTimerSeconds(seconds)
                Triple(if (isHindiInput) "टाइमर सेट कर दिया गया है।" else msg, "TIMER", true)
            }
            lower.contains("alarm") || lower.contains("अलार्म") -> {
                val match = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?").find(lower)
                var hour = match?.groupValues?.get(1)?.toIntOrNull() ?: 7
                val min = match?.groupValues?.get(2)?.toIntOrNull() ?: 0
                val ampm = match?.groupValues?.get(3).orEmpty()
                if (ampm == "pm" && hour < 12) hour += 12
                if (ampm == "am" && hour == 12) hour = 0
                val msg = deviceController.setAlarm(hour, min)
                Triple(if (isHindiInput) "अलार्म सेट करने के लिए क्लॉक खोल रहा हूँ।" else msg, "ALARM", true)
            }

            // Open / Launch Apps (English + Hinglish + Hindi Devanagari)
            lower.startsWith("open ") || lower.startsWith("launch ") || lower.startsWith("start ") ||
                lower.endsWith(" kholo") || lower.endsWith(" open karo") ||
                lower.contains("खोलो") || lower.contains("ओपन करो") || lower.contains("चालू करो") -> {
                val rawApp = lower
                    .removePrefix("open ")
                    .removePrefix("launch ")
                    .removePrefix("start ")
                    .removeSuffix(" kholo")
                    .removeSuffix(" open karo")
                    .replace("खोलो", "")
                    .replace("ओपन करो", "")
                    .replace("चालू करो", "")
                    .trim()
                val mappedApp = mapHindiAppAlias(rawApp)
                val (ok, msg) = deviceController.launchAppByName(mappedApp)
                val replyText = if (isHindiInput && ok) "$rawApp खोल रहा हूँ।" else if (isHindiInput) "$rawApp फ़ोन में नहीं मिला।" else msg
                Triple(replyText, "OPEN_APP", ok)
            }

            // Fallback: try launching directly if matches a known app alias
            else -> {
                val mapped = mapHindiAppAlias(lower)
                val (launched, msg) = deviceController.launchAppByName(mapped)
                if (launched) {
                    Triple(if (isHindiInput) "$lower खोल रहा हूँ।" else msg, "OPEN_APP", true)
                } else {
                    Triple(
                        if (isHindiInput) "\"$input\" समझ नहीं आया। बोलें: \"टॉर्च चालू करो\", \"यूट्यूब खोलो\", \"बैटरी कितनी है\", या \"आवाज़ बढ़ाओ\"।"
                        else "Didn't match \"$input\". Try \"turn on flashlight\", \"open YouTube\", \"टॉर्च चालू करो\", or \"बैटरी कितनी है\".",
                        "UNKNOWN",
                        false
                    )
                }
            }
        }

        val latency = elapsedMs(startNanos)
        repository.logCommand(
            CommandHistoryEntity(
                transcript = input,
                response = reply,
                intentType = intent,
                latencyMs = latency,
                source = source
            )
        )
        return CommandExecutionResult(
            spokenReply = reply,
            intentType = intent,
            success = ok,
            latencyMs = latency
        )
    }

    private fun mapHindiAppAlias(query: String): String {
        val map = mapOf(
            "यूट्यूब" to "youtube",
            "व्हाट्सएप" to "whatsapp",
            "वॉट्सएप" to "whatsapp",
            "कैमरा" to "camera",
            "इंस्टाग्राम" to "instagram",
            "क्रोम" to "chrome",
            "गूगल" to "chrome",
            "सेटिंग" to "settings",
            "सेटिंग्स" to "settings",
            "कैलकुलेटर" to "calculator",
            "गैलरी" to "gallery",
            "फोटो" to "gallery",
            "म्यूजिक" to "music",
            "गाना" to "music",
            "मैप" to "maps",
            "मैप्स" to "maps",
            "जीमेल" to "gmail",
            "ईमेल" to "gmail",
            "घड़ी" to "clock",
            "क्लॉक" to "clock",
            "फोन" to "dialer",
            "फ़ोन" to "dialer",
            "डायलर" to "dialer",
            "मैसेज" to "messages",
            "संदेश" to "messages",
            "टेलीग्राम" to "telegram"
        )
        return map[query.trim()] ?: map.entries.firstOrNull { query.contains(it.key) }?.value ?: query
    }

    suspend fun executeShortcut(shortcut: VoiceShortcutEntity): Pair<String, Boolean> {
        val type = runCatching { ShortcutActionType.valueOf(shortcut.actionType) }
            .getOrDefault(ShortcutActionType.SPEAK_CUSTOM)
        val ok: Boolean
        val computedReply = when (type) {
            ShortcutActionType.OPEN_APP -> {
                val res = deviceController.launchAppByName(mapHindiAppAlias(shortcut.actionPayload))
                ok = res.first
                shortcut.spokenReply.ifBlank { res.second }
            }
            ShortcutActionType.TOGGLE_TORCH -> {
                val res = when (shortcut.actionPayload.lowercase(Locale.getDefault())) {
                    "on" -> deviceController.setTorch(true)
                    "off" -> deviceController.setTorch(false)
                    else -> deviceController.toggleTorch()
                }
                ok = res.first
                shortcut.spokenReply.ifBlank { res.second }
            }
            ShortcutActionType.SET_VOLUME -> {
                val pct = shortcut.actionPayload.toIntOrNull() ?: 50
                val res = deviceController.setVolumePercent(pct)
                ok = true
                shortcut.spokenReply.ifBlank { res }
            }
            ShortcutActionType.SYSTEM_PANEL -> {
                val res = deviceController.openSystemPanel(shortcut.actionPayload)
                ok = true
                shortcut.spokenReply.ifBlank { res }
            }
            ShortcutActionType.CALL_NUMBER -> {
                val res = deviceController.placeCall(shortcut.actionPayload)
                ok = res.first
                shortcut.spokenReply.ifBlank { res.second }
            }
            ShortcutActionType.SPEAK_CUSTOM -> {
                ok = true
                shortcut.spokenReply.ifBlank { shortcut.actionPayload.ifBlank { "Shortcut executed." } }
            }
            ShortcutActionType.MULTI_ROUTINE -> {
                val parts = mutableListOf<String>()
                shortcut.actionPayload.split("|").map { it.trim().lowercase(Locale.getDefault()) }.forEach { step ->
                    when {
                        step == "torch_on" -> deviceController.setTorch(true)
                        step == "torch_off" -> deviceController.setTorch(false)
                        step.startsWith("volume_") -> {
                            step.removePrefix("volume_").toIntOrNull()?.let { deviceController.setVolumePercent(it) }
                        }
                        step == "brief_time_battery" -> {
                            val bat = deviceController.getBatteryPercent()
                            parts.add("It is ${deviceController.getFormattedTime()} on ${deviceController.getFormattedDate()}. Battery is at $bat percent.")
                        }
                        step.startsWith("open_") -> deviceController.launchAppByName(step.removePrefix("open_"))
                    }
                }
                ok = true
                if (parts.isNotEmpty()) parts.joinToString(" ") else shortcut.spokenReply.ifBlank { "Routine complete." }
            }
        }
        return computedReply to ok
    }

    private fun containsAny(text: String, vararg terms: String): Boolean =
        terms.any { text.contains(it) }

    private fun elapsedMs(startNanos: Long): Long =
        ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(1L)
}
