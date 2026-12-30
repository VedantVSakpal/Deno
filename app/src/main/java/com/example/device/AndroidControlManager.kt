package com.example.device

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DeviceDiagnostics(
    val batteryPercent: Int,
    val isCharging: Boolean,
    val networkLabel: String,
    val ramUsedMb: Long,
    val ramTotalMb: Long,
    val storageFreeGb: Double,
    val storageTotalGb: Double,
    val cpuCores: Int,
    val androidVersion: String,
    val flashlightAvailable: Boolean,
    val micPermissionGranted: Boolean,
    val contactsPermissionGranted: Boolean
)

data class OfflineResult(
    val handled: Boolean,
    val reply: String = "",
    val actionName: String = "Offline Command"
)

/**
 * Real native Android device control manager and zero-latency offline command engine.
 * Respects Android security policies — uses standard Intents/Roles and never bypasses OS restrictions.
 */
class AndroidControlManager(private val context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private var torchEnabled = false

    fun isTorchEnabled(): Boolean = torchEnabled

    fun getBatteryInfo(): Pair<Int, Boolean> {
        val intent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return pct to charging
    }

    fun getDiagnostics(): DeviceDiagnostics {
        val (pct, charging) = getBatteryInfo()
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork
        val caps = cm.getNetworkCapabilities(net)
        val networkLabel = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val totalMb = memInfo.totalMem / (1024L * 1024L)
        val usedMb = (memInfo.totalMem - memInfo.availMem) / (1024L * 1024L)

        val stat = StatFs(Environment.getDataDirectory().path)
        val freeGb = stat.availableBytes / (1024.0 * 1024.0 * 1024.0)
        val totalGb = stat.totalBytes / (1024.0 * 1024.0 * 1024.0)

        val hasFlash = findTorchCameraId() != null
        val micOk = ContextCompat.checkSelfPermission(
            appContext, android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val contactsOk = ContextCompat.checkSelfPermission(
            appContext, android.Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

        return DeviceDiagnostics(
            batteryPercent = pct,
            isCharging = charging,
            networkLabel = networkLabel,
            ramUsedMb = usedMb,
            ramTotalMb = totalMb,
            storageFreeGb = freeGb,
            storageTotalGb = totalGb,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            androidVersion = "Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})",
            flashlightAvailable = hasFlash,
            micPermissionGranted = micOk,
            contactsPermissionGranted = contactsOk
        )
    }

    private fun findTorchCameraId(): String? = try {
        cameraManager.cameraIdList.firstOrNull { id ->
            cameraManager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    } catch (_: Exception) {
        null
    }

    fun setFlashlight(enabled: Boolean): Result<String> = try {
        val camId = findTorchCameraId()
            ?: return Result.failure(IllegalStateException("Flashlight hardware unavailable on this device."))
        cameraManager.setTorchMode(camId, enabled)
        torchEnabled = enabled
        Result.success(if (enabled) "Flashlight turned on." else "Flashlight turned off.")
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun getMediaVolumePercent(): Int {
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return (cur * 100) / max
    }

    fun setMediaVolumePercent(percent: Int): Int {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = ((percent.coerceIn(0, 100) * max) / 100f).toInt().coerceIn(0, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        return getMediaVolumePercent()
    }

    fun adjustMediaVolume(deltaSteps: Int): Int {
        val direction = if (deltaSteps >= 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        repeat(kotlin.math.abs(deltaSteps).coerceAtMost(5)) {
            audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
        }
        return getMediaVolumePercent()
    }

    fun toggleMediaPlayPause(): Boolean = try {
        val down = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        val up = KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        audioManager.dispatchMediaKeyEvent(down)
        audioManager.dispatchMediaKeyEvent(up)
        true
    } catch (_: Exception) {
        false
    }

    fun openAlarm(hour: Int, minute: Int, message: String = "DENO Alarm"): Boolean = try {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, message)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }

    fun openTimer(seconds: Int, message: String = "DENO Timer"): Boolean = try {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
            putExtra(AlarmClock.EXTRA_MESSAGE, message)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }

    fun openCamera(): Boolean = launchIntent(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))

    fun openMaps(query: String = ""): Boolean {
        val uri = if (query.isBlank()) Uri.parse("geo:0,0")
        else Uri.parse("geo:0,0?q=${URLEncoder.encode(query, "UTF-8")}")
        return launchIntent(Intent(Intent.ACTION_VIEW, uri))
    }

    fun startNavigation(destination: String): Boolean {
        val uri = Uri.parse("google.navigation:q=${URLEncoder.encode(destination, "UTF-8")}")
        return launchIntent(Intent(Intent.ACTION_VIEW, uri)) || openMaps(destination)
    }

    fun openWifiSettings(): Boolean = launchIntent(Intent(Settings.ACTION_WIFI_SETTINGS))
    fun openBluetoothSettings(): Boolean = launchIntent(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    fun openBrightnessSettings(): Boolean = launchIntent(Intent(Settings.ACTION_DISPLAY_SETTINGS))
    fun openAssistantSettings(): Boolean = launchIntent(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
    fun openAppSettings(): Boolean = launchIntent(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", appContext.packageName, null))
    )

    fun dialNumber(number: String): Boolean {
        val cleaned = number.filter { it.isDigit() || it == '+' }
        return launchIntent(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")))
    }

    fun composeSms(phone: String, message: String): Boolean {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${phone.trim()}")).apply {
            putExtra("sms_body", message)
        }
        return launchIntent(intent)
    }

    fun composeWhatsApp(phoneDigits: String, message: String): Boolean {
        val encoded = URLEncoder.encode(message, "UTF-8")
        val target = if (phoneDigits.isNotBlank()) "https://wa.me/${phoneDigits.filter(Char::isDigit)}?text=$encoded"
        else "https://wa.me/?text=$encoded"
        return launchIntent(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
    }

    fun composeEmail(to: String, subject: String, body: String): Boolean {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:${Uri.encode(to)}")
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        return launchIntent(intent)
    }

    fun createCalendarEvent(title: String, description: String = ""): Boolean {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.Events.DESCRIPTION, description)
        }
        return launchIntent(intent)
    }

    fun shareText(text: String, title: String = "Share from DENO"): Boolean {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        return launchIntent(Intent.createChooser(sendIntent, title))
    }

    fun openUrl(url: String): Boolean {
        val safeUrl = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        return launchIntent(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
    }

    fun searchContacts(query: String): List<Pair<String, String>> {
        if (ContextCompat.checkSelfPermission(appContext, android.Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return emptyList()
        }
        val results = mutableListOf<Pair<String, String>>()
        try {
            val cursor = appContext.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                arrayOf("%$query%"),
                null
            )
            cursor?.use {
                while (it.moveToNext() && results.size < 10) {
                    val name = it.getString(0).orEmpty()
                    val num = it.getString(1).orEmpty()
                    if (name.isNotBlank()) results.add(name to num)
                }
            }
        } catch (_: Exception) {
        }
        return results
    }

    fun openAppByName(appName: String): Boolean {
        val query = appName.trim().lowercase()
        val pm = appContext.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(mainIntent, 0)
        val match = apps.firstOrNull { info ->
            info.loadLabel(pm).toString().lowercase().contains(query) ||
                info.activityInfo.packageName.lowercase().contains(query)
        } ?: return false
        val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName) ?: return false
        return launchIntent(launch)
    }

    private fun launchIntent(intent: Intent): Boolean = try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }

    /**
     * Zero-latency offline command interpreter (< 50ms, works with zero internet or AI quota).
     */
    fun tryExecuteOffline(rawInput: String, addressAs: String): OfflineResult {
        val text = rawInput.trim().lowercase()
            .removePrefix("hello deno").removePrefix("hey deno").removePrefix("deno")
            .trim(' ', ',', '.', '!')

        // Wake greeting
        if (text.isEmpty() || text in listOf("hi", "hello", "hey", "wake up")) {
            return OfflineResult(true, "Yes, $addressAs. How may I assist you?", "Wake Greeting")
        }

        // Time / Date / Day
        if ("time" in text && text.split(" ").size <= 6) {
            val now = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            return OfflineResult(true, "The current time is $now, $addressAs.", "Check Time")
        }
        if (("date" in text || "today" in text && "day" in text) && text.split(" ").size <= 6) {
            val today = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(Date())
            return OfflineResult(true, "Today is $today, $addressAs.", "Check Date")
        }
        if ("what day" in text) {
            val day = SimpleDateFormat("EEEE", Locale.getDefault()).format(Date())
            return OfflineResult(true, "Today is $day, $addressAs.", "Check Day")
        }

        // Battery
        if ("battery" in text) {
            val (pct, charging) = getBatteryInfo()
            val status = if (charging) "and currently charging" else "on battery power"
            return OfflineResult(true, "Your phone battery is at $pct percent $status, $addressAs.", "Battery Status")
        }

        // Flashlight
        if (("flashlight" in text || "torch" in text) && ("on" in text || "enable" in text)) {
            val res = setFlashlight(true)
            return OfflineResult(true, res.getOrElse { it.localizedMessage ?: "Flashlight unavailable." }, "Flashlight On")
        }
        if (("flashlight" in text || "torch" in text) && ("off" in text || "disable" in text)) {
            val res = setFlashlight(false)
            return OfflineResult(true, res.getOrElse { it.localizedMessage ?: "Flashlight unavailable." }, "Flashlight Off")
        }

        // Volume
        if ("volume up" in text || "increase volume" in text || "louder" in text) {
            val pct = adjustMediaVolume(2)
            return OfflineResult(true, "Media volume raised to $pct percent, $addressAs.", "Volume Up")
        }
        if ("volume down" in text || "decrease volume" in text || "quieter" in text) {
            val pct = adjustMediaVolume(-2)
            return OfflineResult(true, "Media volume lowered to $pct percent, $addressAs.", "Volume Down")
        }
        if ("mute" in text && "volume" in text || text == "mute") {
            setMediaVolumePercent(0)
            return OfflineResult(true, "Media audio muted, $addressAs.", "Mute Audio")
        }

        // Settings & quick apps
        if ("wifi settings" in text || "wi-fi settings" in text) {
            openWifiSettings()
            return OfflineResult(true, "Opening Wi-Fi settings, $addressAs.", "Wi-Fi Settings")
        }
        if ("bluetooth settings" in text) {
            openBluetoothSettings()
            return OfflineResult(true, "Opening Bluetooth settings, $addressAs.", "Bluetooth Settings")
        }
        if ("open camera" in text) {
            val ok = openCamera()
            return OfflineResult(true, if (ok) "Opening the camera, $addressAs." else "Could not open camera.", "Open Camera")
        }
        if (text.startsWith("open ") && "laptop" !in text && "pc" !in text && "windows" !in text) {
            val target = text.removePrefix("open ").trim()
            if (target == "maps" || target == "google maps") {
                openMaps()
                return OfflineResult(true, "Opening Google Maps, $addressAs.", "Open Maps")
            }
            if (openAppByName(target)) {
                return OfflineResult(true, "Opening $target, $addressAs.", "Open App")
            }
        }
        if ("pause music" in text || "play music" in text || "resume music" in text) {
            val ok = toggleMediaPlayPause()
            return OfflineResult(true, if (ok) "Toggled media playback, $addressAs." else "No active media session found.", "Media Control")
        }

        // Timer ("set timer for 5 minutes")
        Regex("timer.*?(\\d+)\\s*(second|sec|minute|min|hour|hr)").find(text)?.let { match ->
            val n = match.groupValues[1].toIntOrNull() ?: 60
            val unit = match.groupValues[2]
            val secs = when {
                unit.startsWith("hour") || unit == "hr" -> n * 3600
                unit.startsWith("min") -> n * 60
                else -> n
            }
            val ok = openTimer(secs)
            return OfflineResult(true, if (ok) "Timer set for $n $unit, $addressAs." else "Clock app did not accept the timer.", "Set Timer")
        }

        // Simple safe arithmetic ("calculate 24 * 7" or "what is 15 + 32")
        val mathCandidate = text
            .removePrefix("calculate").removePrefix("compute").removePrefix("what is").removePrefix("solve")
            .replace("times", "*").replace("multiplied by", "*").replace("plus", "+")
            .replace("minus", "-").replace("divided by", "/").replace("x", "*")
            .trim(' ', '?')
        if (mathCandidate.matches(Regex("[0-9.+\\-*/()\\s]{3,60}")) && mathCandidate.any { it in "+-*/" }) {
            evaluateMath(mathCandidate)?.let { ans ->
                val formatted = if (ans % 1.0 == 0.0) ans.toLong().toString() else String.format(Locale.US, "%.4f", ans).trimEnd('0').trimEnd('.')
                return OfflineResult(true, "The answer is $formatted, $addressAs.", "Calculator")
            }
        }

        return OfflineResult(handled = false)
    }

    // Safe recursive-descent arithmetic evaluator (never uses eval/ScriptEngine)
    private fun evaluateMath(expr: String): Double? = try {
        val clean = expr.replace(" ", "")
        object {
            var pos = 0
            fun parse(): Double {
                val value = parseExpression()
                if (pos < clean.length) throw IllegalArgumentException("Unexpected char")
                return value
            }
            fun parseExpression(): Double {
                var x = parseTerm()
                while (pos < clean.length) {
                    when (clean[pos]) {
                        '+' -> { pos++; x += parseTerm() }
                        '-' -> { pos++; x -= parseTerm() }
                        else -> return x
                    }
                }
                return x
            }
            fun parseTerm(): Double {
                var x = parseFactor()
                while (pos < clean.length) {
                    when (clean[pos]) {
                        '*' -> { pos++; x *= parseFactor() }
                        '/' -> {
                            pos++
                            val d = parseFactor()
                            if (d == 0.0) throw ArithmeticException("Division by zero")
                            x /= d
                        }
                        else -> return x
                    }
                }
                return x
            }
            fun parseFactor(): Double {
                if (pos >= clean.length) throw IllegalArgumentException("eof")
                if (clean[pos] == '+') { pos++; return parseFactor() }
                if (clean[pos] == '-') { pos++; return -parseFactor() }
                if (clean[pos] == '(') {
                    pos++
                    val v = parseExpression()
                    if (pos < clean.length && clean[pos] == ')') pos++
                    return v
                }
                val start = pos
                while (pos < clean.length && (clean[pos].isDigit() || clean[pos] == '.')) pos++
                return clean.substring(start, pos).toDouble()
            }
        }.parse()
    } catch (_: Exception) {
        null
    }
}
