package com.example.desktop

import android.util.Log
import com.example.data.model.LaptopTelemetry
import com.example.data.model.PairedDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val TAG = "LaptopBridgeClient"

/**
 * Authenticated WebSocket client connecting DENO Android to the Windows companion
 * (`desktop/deno_companion.py`). Includes replay-protected nonces, real telemetry,
 * and Wake-on-LAN UDP magic packet dispatch. Never fakes a connected device.
 */
class LaptopBridgeClient(
    private val onCommandFeedback: (String, Boolean) -> Unit
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private var socket: WebSocket? = null
    private var activeToken: String = ""

    private val _telemetry = MutableStateFlow(LaptopTelemetry())
    val telemetry: StateFlow<LaptopTelemetry> = _telemetry.asStateFlow()

    fun connect(device: PairedDevice, token: String) {
        disconnect()
        activeToken = token.trim()
        val scheme = if (device.useTls) "wss" else "ws"
        val url = "$scheme://${device.hostAddress.trim()}:${device.port}/ws"
        _telemetry.value = LaptopTelemetry(
            connected = false,
            deviceName = device.name,
            statusMessage = "Connecting to ${device.hostAddress}:${device.port}…"
        )
        val reqBuilder = Request.Builder().url(url)
        if (activeToken.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer $activeToken")
        }
        socket = client.newWebSocket(reqBuilder.build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _telemetry.value = _telemetry.value.copy(
                    connected = true,
                    deviceName = device.name,
                    lastHeartbeatMs = System.currentTimeMillis(),
                    statusMessage = "Connected"
                )
                sendCommand("system_stats", "")
                onCommandFeedback("Connected to ${device.name}.", true)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncomingMessage(text)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _telemetry.value = _telemetry.value.copy(
                    connected = false,
                    statusMessage = "Disconnected${if (reason.isNotBlank()) ": $reason" else ""}"
                )
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(TAG, "Laptop WebSocket failed: ${t.message}")
                val err = t.localizedMessage ?: "Connection refused or host unreachable"
                _telemetry.value = _telemetry.value.copy(
                    connected = false,
                    statusMessage = "Offline — $err"
                )
                onCommandFeedback("Laptop unreachable: $err", false)
            }
        })
    }

    fun disconnect() {
        try {
            socket?.close(1000, "User disconnected")
        } catch (_: Exception) {
        }
        socket = null
        _telemetry.value = LaptopTelemetry(connected = false, statusMessage = "Offline")
    }

    fun sendCommand(action: String, argument: String = "", confirmed: Boolean = false): Boolean {
        val ws = socket ?: return false
        val payload = JSONObject().apply {
            put("type", "command")
            put("action", action)
            put("argument", argument)
            put("confirmed", confirmed)
            put("nonce", UUID.randomUUID().toString())
            put("timestamp", System.currentTimeMillis())
            if (activeToken.isNotBlank()) put("token", activeToken)
        }
        return ws.send(payload.toString())
    }

    private fun handleIncomingMessage(raw: String) {
        try {
            val json = JSONObject(raw)
            when (json.optString("type")) {
                "telemetry" -> {
                    _telemetry.value = _telemetry.value.copy(
                        connected = true,
                        cpuPercent = json.optInt("cpu", 0),
                        ramPercent = json.optInt("ram", 0),
                        diskPercent = json.optInt("disk", 0),
                        batteryPercent = if (json.has("battery") && !json.isNull("battery")) json.optInt("battery") else null,
                        lastHeartbeatMs = System.currentTimeMillis(),
                        statusMessage = "Online"
                    )
                }
                "result" -> {
                    val ok = json.optBoolean("ok", false)
                    val message = json.optString("message", if (ok) "Done" else "Failed")
                    onCommandFeedback(message, ok)
                }
                "error" -> {
                    onCommandFeedback(json.optString("message", "Companion error"), false)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Malformed message from companion", e)
        }
    }

    suspend fun sendWakeOnLan(macAddress: String, broadcastIp: String = "255.255.255.255", port: Int = 9): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val cleaned = macAddress.replace(":", "").replace("-", "").trim()
                require(cleaned.length == 12) { "Invalid MAC address format (expected AA:BB:CC:DD:EE:FF)." }
                val macBytes = ByteArray(6) { i ->
                    cleaned.substring(i * 2, i * 2 + 2).toInt(16).toByte()
                }
                val packetBytes = ByteArray(6 + 16 * 6)
                for (i in 0 until 6) packetBytes[i] = 0xFF.toByte()
                for (i in 0 until 16) {
                    System.arraycopy(macBytes, 0, packetBytes, 6 + i * 6, 6)
                }
                DatagramSocket().use { socket ->
                    socket.broadcast = true
                    val address = InetAddress.getByName(broadcastIp)
                    socket.send(DatagramPacket(packetBytes, packetBytes.size, address, port))
                }
                Result.success("Wake-on-LAN magic packet sent to $macAddress.")
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
