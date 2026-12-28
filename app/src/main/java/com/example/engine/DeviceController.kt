package com.example.engine

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DeviceController(private val context: Context) {

    @Volatile
    private var torchEnabled: Boolean = false

    fun isTorchOn(): Boolean = torchEnabled

    fun setTorch(enabled: Boolean): Pair<Boolean, String> {
        return runCatching {
            val cameraManager = context.getSystemService(CameraManager::class.java)
                ?: return false to "Camera service unavailable"
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false to "No flashlight hardware found on this device."
            cameraManager.setTorchMode(cameraId, enabled)
            torchEnabled = enabled
            true to if (enabled) "Flashlight ignited." else "Flashlight extinguished."
        }.getOrElse {
            false to "Flashlight unavailable: ${it.localizedMessage ?: "hardware error"}"
        }
    }

    fun toggleTorch(): Pair<Boolean, String> = setTorch(!torchEnabled)

    fun adjustVolume(deltaPercent: Int): String {
        val audio = context.getSystemService(AudioManager::class.java)
            ?: return "Audio manager unavailable."
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val step = ((max * deltaPercent) / 100.0).let {
            when {
                deltaPercent > 0 -> it.toInt().coerceAtLeast(1)
                deltaPercent < 0 -> it.toInt().coerceAtMost(-1)
                else -> 0
            }
        }
        val target = (current + step).coerceIn(0, max)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
        val pct = (target * 100) / max
        return "Volume set to $pct percent."
    }

    fun setVolumePercent(percent: Int): String {
        val audio = context.getSystemService(AudioManager::class.java)
            ?: return "Audio manager unavailable."
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val clamped = percent.coerceIn(0, 100)
        val target = ((clamped / 100f) * max).toInt().coerceIn(0, max)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
        return if (clamped == 0) "Audio muted." else "Volume set to $clamped percent."
    }

    fun getVolumePercent(): Int {
        val audio = context.getSystemService(AudioManager::class.java) ?: return 50
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        return (current * 100) / max
    }

    fun getBatteryPercent(): Int {
        val bm = context.getSystemService(BatteryManager::class.java) ?: return -1
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }

    fun getFormattedTime(): String =
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())

    fun getFormattedDate(): String =
        SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date())

    fun launchAppByName(rawQuery: String): Pair<Boolean, String> {
        val query = rawQuery.lowercase(Locale.getDefault()).trim()
        if (query.isBlank()) return false to "Tell me which app to open."

        // Direct system action shortcuts
        when {
            query in setOf("camera", "cam", "selfie") -> {
                val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return runCatching { context.startActivity(intent); true to "Opening camera." }
                    .getOrElse { false to "Could not open camera." }
            }
            query in setOf("settings", "setting") -> {
                val intent = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return true to "Opening phone settings."
            }
            query in setOf("dialer", "phone", "call") -> {
                val intent = Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return true to "Opening phone dialer."
            }
            query in setOf("messages", "sms", "message") -> {
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return runCatching { context.startActivity(intent); true to "Opening messages." }
                    .getOrElse { false to "Messaging app not found." }
            }
            query in setOf("gallery", "photos") -> {
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_GALLERY)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return runCatching { context.startActivity(intent); true to "Opening gallery." }
                    .getOrElse { false to "Gallery app not found." }
            }
            query in setOf("calculator", "calc") -> {
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return runCatching { context.startActivity(intent); true to "Opening calculator." }
                    .getOrElse { false to "Calculator app not found." }
            }
        }

        // Known package aliases + query installed launcher apps cleanly via <queries>
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = runCatching { pm.queryIntentActivities(mainIntent, 0) }.getOrDefault(emptyList())

        val aliasMap = mapOf(
            "youtube" to "youtube",
            "whatsapp" to "whatsapp",
            "instagram" to "instagram",
            "insta" to "instagram",
            "chrome" to "chrome",
            "browser" to "chrome",
            "spotify" to "spotify",
            "music" to "music",
            "maps" to "maps",
            "map" to "maps",
            "gmail" to "gmail",
            "mail" to "gmail",
            "clock" to "clock",
            "alarm" to "clock",
            "telegram" to "telegram",
            "play store" to "vending"
        )
        val targetToken = aliasMap[query] ?: query

        val exact = apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase(Locale.getDefault())
            val pkg = info.activityInfo.packageName.lowercase(Locale.getDefault())
            label == targetToken || label.contains(targetToken) || pkg.contains(targetToken)
        }

        if (exact != null) {
            val launchIntent = pm.getLaunchIntentForPackage(exact.activityInfo.packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return true to "Opening ${exact.loadLabel(pm)}."
            }
        }
        return false to "I couldn't find $rawQuery installed on this phone."
    }

    fun openSystemPanel(panel: String): String {
        val intent = when (panel.lowercase(Locale.getDefault())) {
            "wifi", "internet", "data", "network" -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                } else {
                    Intent(Settings.ACTION_WIFI_SETTINGS)
                }
            }
            "bluetooth", "bt" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            "brightness", "display", "screen" -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            "sound", "audio", "ring" -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_VOLUME)
                } else {
                    Intent(Settings.ACTION_SOUND_SETTINGS)
                }
            }
            "airplane", "flight" -> Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            "battery", "power" -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            "hotspot", "tether" -> Intent(Settings.ACTION_WIRELESS_SETTINGS)
            else -> Intent(Settings.ACTION_SETTINGS)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return runCatching {
            context.startActivity(intent)
            "Opening ${panel.replaceFirstChar { it.uppercase() }} controls."
        }.getOrElse {
            "Unable to open $panel settings."
        }
    }

    fun setTimerSeconds(seconds: Int, label: String = "DR.Strange Timer"): String {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(10))
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            val mins = seconds / 60
            if (mins >= 1) "Timer set for $mins minute${if (mins > 1) "s" else ""}." else "Timer set for $seconds seconds."
        }.getOrElse {
            "Clock app could not accept timer command."
        }
    }

    fun setAlarm(hour24: Int, minute: Int): String {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour24.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, "DR.Strange Ai Alarm")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            String.format(Locale.getDefault(), "Alarm portal prepared for %02d:%02d.", hour24, minute)
        }.getOrElse {
            "Clock app unavailable for alarms."
        }
    }

    fun lookupContactNameByNumber(phoneNumber: String): String? {
        if (phoneNumber.isBlank()) return null
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return null
        return runCatching {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phoneNumber)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    fun lookupPhoneByContactName(nameQuery: String): Pair<String, String>? {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return null
        return runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                arrayOf("%${nameQuery.trim()}%"),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0) to cursor.getString(1)
                } else null
            }
        }.getOrNull()
    }

    fun placeCall(targetNumber: String, directIfPermitted: Boolean = true): Pair<Boolean, String> {
        val cleaned = targetNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (cleaned.isBlank()) return false to "Invalid phone number."
        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        val action = if (directIfPermitted && hasCallPermission) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:$cleaned")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true to if (action == Intent.ACTION_CALL) "Calling $cleaned." else "Opening dialer for $cleaned."
        }.getOrElse {
            false to "Unable to initiate call."
        }
    }

    fun openBatteryOptimizationSettings() {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}
