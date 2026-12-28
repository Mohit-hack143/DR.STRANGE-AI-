package com.example.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class RemoteDeviceTelemetry(
    val model: String = "",
    val battery: Int = -1,
    val torchOn: Boolean = false,
    val volume: Int = 0,
    val lostMode: Boolean = false,
    val sirenPlaying: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val lastMessage: String = ""
)

data class RemoteClientResult<T>(
    val success: Boolean,
    val data: T? = null,
    val message: String = ""
)

class RemoteAdminClient {

    suspend fun fetchStatus(baseUrl: String, pin: String): RemoteClientResult<RemoteDeviceTelemetry> =
        withContext(Dispatchers.IO) {
            val cleanBase = normalizeBaseUrl(baseUrl)
            if (cleanBase.isBlank()) {
                return@withContext RemoteClientResult(false, message = "Enter a valid phone URL like http://192.168.1.20:8080")
            }
            runCatching {
                val url = URL("$cleanBase/api/status?pin=${java.net.URLEncoder.encode(pin.trim(), "UTF-8")}")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4500
                    readTimeout = 4500
                }
                val code = conn.responseCode
                val body = readBody(conn)
                conn.disconnect()
                if (code == 401) {
                    return@withContext RemoteClientResult(false, message = "Invalid Admin PIN")
                }
                if (code !in 200..299) {
                    return@withContext RemoteClientResult(false, message = "Remote error ($code): $body")
                }
                val json = JSONObject(body)
                val lat = if (json.has("lat") && !json.isNull("lat")) json.optDouble("lat") else null
                val lng = if (json.has("lng") && !json.isNull("lng")) json.optDouble("lng") else null
                RemoteClientResult(
                    success = true,
                    data = RemoteDeviceTelemetry(
                        model = json.optString("model", "Android Device"),
                        battery = json.optInt("battery", -1),
                        torchOn = json.optBoolean("torchOn", false),
                        volume = json.optInt("volume", 0),
                        lostMode = json.optBoolean("lostMode", false),
                        sirenPlaying = json.optBoolean("siren", false),
                        latitude = lat,
                        longitude = lng,
                        lastMessage = json.optString("status", "Connected")
                    ),
                    message = "Connected"
                )
            }.getOrElse {
                RemoteClientResult(false, message = "Cannot reach phone: ${it.localizedMessage ?: "network timeout"}")
            }
        }

    suspend fun sendAction(
        baseUrl: String,
        pin: String,
        action: String,
        message: String = "",
        command: String = "",
        adminName: String = "",
        adminPhone: String = "",
        value: Int? = null
    ): RemoteClientResult<String> = withContext(Dispatchers.IO) {
        val cleanBase = normalizeBaseUrl(baseUrl)
        if (cleanBase.isBlank()) {
            return@withContext RemoteClientResult(false, message = "Invalid remote phone URL")
        }
        runCatching {
            val payload = JSONObject().apply {
                put("pin", pin.trim())
                put("action", action)
                if (message.isNotBlank()) put("message", message)
                if (command.isNotBlank()) put("command", command)
                if (adminName.isNotBlank()) put("adminName", adminName)
                if (adminPhone.isNotBlank()) put("adminPhone", adminPhone)
                if (value != null) put("value", value)
            }
            val url = URL("$cleanBase/api/action")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = 5000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }
            val code = conn.responseCode
            val body = readBody(conn)
            conn.disconnect()
            if (code == 401) {
                return@withContext RemoteClientResult(false, message = "Rejected: Wrong Admin PIN")
            }
            if (code !in 200..299) {
                return@withContext RemoteClientResult(false, message = "Remote failed ($code)")
            }
            val json = runCatching { JSONObject(body) }.getOrNull()
            val reply = json?.optString("reply", "Executed") ?: "Executed"
            RemoteClientResult(true, data = reply, message = reply)
        }.getOrElse {
            RemoteClientResult(false, message = "Send failed: ${it.localizedMessage ?: "unreachable"}")
        }
    }

    private fun readBody(conn: HttpURLConnection): String {
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        if (stream == null) return ""
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
    }

    private fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isBlank()) return ""
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
    }
}
