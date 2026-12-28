package com.example.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.DrStrangeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.MessageDigest

class RemoteControlWebServer(
    private val context: Context,
    private val port: Int,
    private val onLostModeRequested: (message: String, adminName: String, adminPhone: String, ringSiren: Boolean) -> Unit,
    private val onLostModeCleared: () -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    fun start(): Boolean {
        if (acceptJob?.isActive == true) return true
        return runCatching {
            val socket = ServerSocket(port)
            socket.reuseAddress = true
            serverSocket = socket
            acceptJob = scope.launch {
                while (isActive && !socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: continue
                    launch { handleClient(client) }
                }
            }
            true
        }.getOrElse { err ->
            RemoteGuardStateBus.update {
                it.copy(lastError = "Port $port busy or blocked: ${err.localizedMessage}")
            }
            false
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    private suspend fun handleClient(socket: Socket) {
        socket.use { client ->
            runCatching {
                client.soTimeout = 6000
                val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.UTF_8))
                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                val method = parts[0].uppercase()
                val fullTarget = parts[1]
                val path = fullTarget.substringBefore("?")
                val query = fullTarget.substringAfter("?", "")

                var contentLength = 0
                while (true) {
                    val header = reader.readLine() ?: break
                    if (header.isEmpty()) break
                    if (header.lowercase().startsWith("content-length:")) {
                        contentLength = header.substringAfter(":").trim().toIntOrNull() ?: 0
                    }
                }

                val body = if (contentLength > 0 && contentLength < 65536) {
                    val buf = CharArray(contentLength)
                    var readTotal = 0
                    while (readTotal < contentLength) {
                        val r = reader.read(buf, readTotal, contentLength - readTotal)
                        if (r <= 0) break
                        readTotal += r
                    }
                    String(buf, 0, readTotal)
                } else ""

                val out = client.getOutputStream()
                when {
                    method == "OPTIONS" -> writeHttp(out, 204, "text/plain", "")
                    method == "GET" && (path == "/" || path == "/index.html") -> {
                        writeHttp(out, 200, "text/html; charset=utf-8", buildDashboardHtml())
                    }
                    method == "GET" && path == "/api/status" -> {
                        val pin = parseQueryParam(query, "pin")
                        val app = context.applicationContext as DrStrangeApp
                        val settings = app.repository.settings.first()
                        if (!isPinValid(pin, settings.adminPin)) {
                            writeHttp(out, 401, "application/json", """{"error":"Invalid Admin PIN"}""")
                            return
                        }
                        val payload = buildStatusJson(app)
                        writeHttp(out, 200, "application/json", payload.toString())
                    }
                    method == "POST" && path == "/api/action" -> {
                        val json = runCatching { JSONObject(body) }.getOrNull()
                        if (json == null) {
                            writeHttp(out, 400, "application/json", """{"error":"Invalid JSON"}""")
                            return
                        }
                        val app = context.applicationContext as DrStrangeApp
                        val settings = app.repository.settings.first()
                        val pin = json.optString("pin", "")
                        if (!isPinValid(pin, settings.adminPin)) {
                            RemoteGuardStateBus.addLog("AUTH_BLOCKED", "Rejected wrong PIN attempt", "REMOTE")
                            writeHttp(out, 401, "application/json", """{"error":"Invalid Admin PIN"}""")
                            return
                        }
                        val reply = executeRemoteAction(app, settings.adminName, settings.adminPhone, settings.lostRecoveryMessage, json)
                        val resp = JSONObject().apply {
                            put("ok", true)
                            put("reply", reply)
                        }
                        writeHttp(out, 200, "application/json", resp.toString())
                    }
                    else -> writeHttp(out, 404, "application/json", """{"error":"Not found"}""")
                }
            }
        }
    }

    private suspend fun executeRemoteAction(
        app: DrStrangeApp,
        defaultAdminName: String,
        defaultAdminPhone: String,
        defaultLostMsg: String,
        json: JSONObject
    ): String {
        val action = json.optString("action", "").lowercase()
        return when (action) {
            "lost_mode_on" -> {
                val msg = json.optString("message", "").ifBlank { defaultLostMsg }
                val adminName = json.optString("adminName", "").ifBlank { defaultAdminName }
                val adminPhone = json.optString("adminPhone", "").ifBlank { defaultAdminPhone }
                val ring = json.optBoolean("ring", true)
                onLostModeRequested(msg, adminName, adminPhone, ring)
                app.speechEngine.speak("Attention. This phone is in Lost Mode. $msg", force = true)
                RemoteGuardStateBus.addLog("LOST_MODE_ON", msg, "ADMIN PC/PHONE")
                "Lost Mode popup activated — Talk to Admin shown on phone."
            }
            "lost_mode_off" -> {
                onLostModeCleared()
                app.speechEngine.speak("Lost mode deactivated by admin.", force = true)
                RemoteGuardStateBus.addLog("LOST_MODE_OFF", "Admin unlocked Lost Mode", "ADMIN PC/PHONE")
                "Lost Mode cleared and siren silenced."
            }
            "siren_on" -> {
                app.sirenEngine.startSiren()
                RemoteGuardStateBus.update { it.copy(isSirenPlaying = true) }
                RemoteGuardStateBus.addLog("SIREN_ON", "Alarm siren started remotely", "ADMIN PC/PHONE")
                "High-volume siren started."
            }
            "siren_off" -> {
                app.sirenEngine.stopSiren()
                RemoteGuardStateBus.update { it.copy(isSirenPlaying = false) }
                RemoteGuardStateBus.addLog("SIREN_OFF", "Alarm siren silenced", "ADMIN PC/PHONE")
                "Siren stopped."
            }
            "torch_on" -> {
                val (_, msg) = app.deviceController.setTorch(true)
                RemoteGuardStateBus.addLog("TORCH_ON", msg, "ADMIN PC/PHONE")
                msg
            }
            "torch_off" -> {
                val (_, msg) = app.deviceController.setTorch(false)
                RemoteGuardStateBus.addLog("TORCH_OFF", msg, "ADMIN PC/PHONE")
                msg
            }
            "speak" -> {
                val text = json.optString("message", "").trim()
                if (text.isBlank()) "No message provided"
                else {
                    app.soundEngine.playCallAnnounceChime()
                    app.speechEngine.speak(text, force = true)
                    RemoteGuardStateBus.addLog("SPEAK", text, "ADMIN PC/PHONE")
                    "Spoken aloud on phone: \"$text\""
                }
            }
            "volume" -> {
                val pct = json.optInt("value", 70)
                val msg = app.deviceController.setVolumePercent(pct)
                RemoteGuardStateBus.addLog("VOLUME", msg, "ADMIN PC/PHONE")
                msg
            }
            "command" -> {
                val cmd = json.optString("command", "").trim()
                if (cmd.isBlank()) "Empty command"
                else {
                    val res = app.commandEngine.processCommand(cmd, source = "REMOTE")
                    app.soundEngine.playCommandExecuted()
                    app.speechEngine.speak(res.spokenReply)
                    RemoteGuardStateBus.addLog("AI_CMD", "$cmd → ${res.spokenReply}", "ADMIN PC/PHONE")
                    res.spokenReply
                }
            }
            else -> "Unknown action: $action"
        }
    }

    private fun buildStatusJson(app: DrStrangeApp): JSONObject {
        val bus = RemoteGuardStateBus.state.value
        val snap = app.cloudDeviceExecutor.getBestLocationSnapshot()
        return JSONObject().apply {
            put("model", "${Build.MANUFACTURER} ${Build.MODEL}")
            put("battery", app.deviceController.getBatteryPercent())
            put("torchOn", app.deviceController.isTorchOn())
            put("volume", app.deviceController.getVolumePercent())
            put("lostMode", bus.isLostModeActive)
            put("siren", app.sirenEngine.isPlaying.value)
            put("adminName", bus.adminName)
            put("adminPhone", bus.adminPhone)
            put("status", if (bus.isLostModeActive) "LOST MODE ACTIVE" else "PROTECTED")
            if (snap != null) {
                put("lat", snap.lat)
                put("lng", snap.lng)
                put("locSource", snap.source)
                put("locTimeMs", snap.timestampMs)
                put("locAccuracy", snap.accuracyMeters.toDouble())
            } else {
                put("lat", JSONObject.NULL)
                put("lng", JSONObject.NULL)
                put("locSource", "NONE")
                put("locTimeMs", 0L)
            }
        }
    }

    private fun isPinValid(provided: String, expected: String): Boolean {
        val a = provided.trim().toByteArray(Charsets.UTF_8)
        val b = expected.trim().toByteArray(Charsets.UTF_8)
        return a.isNotEmpty() && MessageDigest.isEqual(a, b)
    }

    private fun parseQueryParam(query: String, key: String): String {
        if (query.isBlank()) return ""
        return query.split("&").firstNotNullOfOrNull { pair ->
            val kv = pair.split("=", limit = 2)
            if (kv.size == 2 && kv[0] == key) {
                runCatching { URLDecoder.decode(kv[1], "UTF-8") }.getOrDefault(kv[1])
            } else null
        }.orEmpty()
    }

    private fun writeHttp(out: OutputStream, statusCode: Int, contentType: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val reason = when (statusCode) {
            200 -> "OK"
            204 -> "No Content"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            else -> "Not Found"
        }
        val headers = buildString {
            append("HTTP/1.1 $statusCode $reason\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n")
            append("Access-Control-Allow-Headers: Content-Type\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n\r\n")
        }.toByteArray(Charsets.UTF_8)
        out.write(headers)
        if (bytes.isNotEmpty()) out.write(bytes)
        out.flush()
    }

    private fun buildDashboardHtml(): String = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0,viewport-fit=cover">
<meta name="apple-mobile-web-app-capable" content="yes">
<meta name="apple-mobile-web-app-status-bar-style" content="black-translucent">
<meta name="apple-mobile-web-app-title" content="DR.Strange Ai">
<meta name="theme-color" content="#06040D">
<title>DR.Strange Ai — Admin Remote Portal (iOS / Android / PC)</title>
<style>
  :root{--bg:#06040D;--card:#130C26;--border:#442A7D;--accent:#B366FF;--mag:#E040FB;--cyan:#7DF9FF;--green:#34D399;--red:#FF4D6D;--text:#EFE6FF;--muted:#A799C7}
  *{box-sizing:border-box;font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif;-webkit-tap-highlight-color:transparent}
  body{margin:0;min-height:100vh;background:radial-gradient(circle at 50% 0%,#24104A 0%,var(--bg) 60%);color:var(--text);padding:max(18px,env(safe-area-inset-top)) max(18px,env(safe-area-inset-right)) max(22px,env(safe-area-inset-bottom)) max(18px,env(safe-area-inset-left))}
  .wrap{max-width:760px;margin:0 auto}
  .head{display:flex;align-items:center;justify-content:space-between;gap:12px;margin-bottom:16px}
  h1{margin:0;font-size:1.35rem;letter-spacing:1.6px;color:var(--accent)}
  .sub{font-size:.82rem;color:var(--cyan)}
  .card{background:rgba(19,12,38,.88);border:1px solid var(--border);border-radius:18px;padding:16px;margin-bottom:14px;box-shadow:0 0 28px rgba(157,78,221,.16)}
  .row{display:flex;gap:10px;flex-wrap:wrap;align-items:center}
  .stats{display:grid;grid-template-columns:repeat(auto-fit,minmax(130px,1fr));gap:10px;margin-bottom:14px}
  .stat{background:#0E081D;border:1px solid #2F1D57;border-radius:14px;padding:12px}
  .stat .k{font-size:.7rem;color:var(--muted);text-transform:uppercase;letter-spacing:1px}
  .stat .v{font-size:1.25rem;font-weight:700;margin-top:4px;color:var(--text)}
  input,textarea{width:100%;background:#0A0616;border:1px solid var(--border);color:var(--text);border-radius:12px;padding:12px;font-size:16px;outline:none}
  input:focus,textarea:focus{border-color:var(--cyan)}
  button{border:none;border-radius:12px;min-height:46px;padding:11px 16px;font-weight:700;cursor:pointer;color:#0E0520;background:var(--accent);transition:transform .1s;touch-action:manipulation}
  button:active{transform:scale(.97)}
  .btn-red{background:var(--red);color:#fff}
  .btn-green{background:var(--green)}
  .btn-cyan{background:var(--cyan)}
  .btn-dark{background:#1F143B;color:var(--text);border:1px solid var(--border)}
  .grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(150px,1fr));gap:10px}
  #log{font-size:.86rem;color:var(--cyan);min-height:20px;margin-top:8px}
  .hide{display:none}
  a{color:var(--cyan)}
</style>
</head>
<body>
<div class="wrap">
  <div class="head">
    <div><h1>DR.STRANGE AI</h1><div class="sub">ADMIN PC / PHONE REMOTE CONSOLE</div></div>
    <button class="btn-dark" onclick="refreshStatus()">Refresh</button>
  </div>
  <div class="card" id="loginCard">
    <h3 style="margin-top:0">Authenticate with Admin PIN</h3>
    <div class="row">
      <input id="pinInput" type="password" placeholder="Enter 6-digit Admin PIN" style="flex:1">
      <button onclick="connect()">Connect</button>
    </div>
    <div id="loginErr" style="color:var(--red);margin-top:8px;font-size:.85rem"></div>
  </div>
  <div id="panel" class="hide">
    <div class="stats">
      <div class="stat"><div class="k">Device</div><div class="v" id="sModel" style="font-size:.95rem">-</div></div>
      <div class="stat"><div class="k">Battery</div><div class="v" id="sBat">-</div></div>
      <div class="stat"><div class="k">Status</div><div class="v" id="sMode" style="font-size:.95rem">-</div></div>
      <div class="stat"><div class="k">Location</div><div class="v" id="sLoc" style="font-size:.85rem">-</div></div>
    </div>
    <div class="card">
      <h3 style="margin-top:0;color:var(--mag)">Lost Mode — "Talk to Admin" Popup</h3>
      <textarea id="lostMsg" rows="2" placeholder="This phone is lost. Please tap Talk to Admin to call the owner."></textarea>
      <div class="row" style="margin-top:10px">
        <button class="btn-red" onclick="triggerLost()">ACTIVATE LOST POPUP + SIREN</button>
        <button class="btn-green" onclick="send('lost_mode_off')">EXIT LOST MODE</button>
      </div>
    </div>
    <div class="card">
      <h3 style="margin-top:0">Quick Remote Controls</h3>
      <div class="grid">
        <button class="btn-red" onclick="send('siren_on')">Ring Loud Siren</button>
        <button class="btn-dark" onclick="send('siren_off')">Stop Siren</button>
        <button class="btn-cyan" onclick="send('torch_on')">Flashlight ON</button>
        <button class="btn-dark" onclick="send('torch_off')">Flashlight OFF</button>
      </div>
      <div class="row" style="margin-top:12px">
        <input id="speakInput" placeholder="Speak message out loud on lost phone..." style="flex:1">
        <button onclick="sendSpeak()">Speak</button>
      </div>
      <div class="row" style="margin-top:10px">
        <input id="cmdInput" placeholder="Run DR.Strange Ai command (e.g. open camera, volume 100)..." style="flex:1">
        <button class="btn-cyan" onclick="sendCmd()">Run</button>
      </div>
      <div id="log">Ready.</div>
    </div>
  </div>
</div>
<script>
let PIN = "";
async function connect(){
  PIN = document.getElementById('pinInput').value.trim();
  const ok = await refreshStatus();
  if(ok){
    document.getElementById('loginCard').classList.add('hide');
    document.getElementById('panel').classList.remove('hide');
    setInterval(refreshStatus, 5000);
  }
}
async function refreshStatus(){
  if(!PIN) return false;
  try{
    const r = await fetch('/api/status?pin='+encodeURIComponent(PIN));
    if(r.status===401){document.getElementById('loginErr').textContent='Invalid Admin PIN';return false;}
    const d = await r.json();
    document.getElementById('sModel').textContent = d.model || 'Android';
    document.getElementById('sBat').textContent = d.battery>=0 ? d.battery+'%' : 'N/A';
    document.getElementById('sMode').textContent = d.lostMode ? 'LOST MODE' : 'PROTECTED';
    document.getElementById('sMode').style.color = d.lostMode ? '#FF4D6D' : '#34D399';
    const locEl = document.getElementById('sLoc');
    if(d.lat!=null && d.lng!=null){
      const src = d.locSource || 'CACHED';
      locEl.innerHTML = '<a target="_blank" href="https://maps.google.com/?q='+d.lat+','+d.lng+'">Open Map ('+src+')</a>';
    } else { locEl.textContent = 'No Fix'; }
    return true;
  }catch(e){document.getElementById('log').textContent='Offline or unreachable';return false;}
}
async function send(action, extra={}){
  const r = await fetch('/api/action',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({pin:PIN,action,...extra})});
  const d = await r.json();
  document.getElementById('log').textContent = d.reply || d.error || 'Done';
  refreshStatus();
}
function triggerLost(){
  const msg = document.getElementById('lostMsg').value.trim();
  send('lost_mode_on',{message:msg,ring:true});
}
function sendSpeak(){
  const t = document.getElementById('speakInput').value.trim();
  if(t){send('speak',{message:t});document.getElementById('speakInput').value='';}
}
function sendCmd(){
  const c = document.getElementById('cmdInput').value.trim();
  if(c){send('command',{command:c});document.getElementById('cmdInput').value='';}
}
</script>
</body>
</html>
""".trimIndent()
}
