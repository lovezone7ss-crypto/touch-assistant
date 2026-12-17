package com.example.device

import android.Manifest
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
import android.os.Build
import android.provider.Settings
import android.telephony.TelephonyManager
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import java.text.DateFormat
import java.util.Date

data class DeviceTelemetry(
    val batteryPercent: Int,
    val isCharging: Boolean,
    val batteryTempC: Float,
    val deviceModel: String,
    val androidVersion: String,
    val isOnline: Boolean,
    val isCellularCallActive: Boolean,
    val mediaVolume: Int,
    val mediaVolumeMax: Int,
    val flashlightAvailable: Boolean,
    val flashlightOn: Boolean
)

data class InstalledAppSummary(
    val label: String,
    val packageName: String
)

data class LocalCommandExecutionResult(
    val handled: Boolean,
    val replyText: String = "",
    val requiresAccessibility: Boolean = false
)

class DeviceControlManager(private val context: Context) {

    private val appContext = context.applicationContext
    private var torchEnabled = false

    private val cameraManager: CameraManager?
        get() = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private val audioManager: AudioManager?
        get() = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    fun isNetworkOnline(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun isCellularCallActive(): Boolean {
        val audioMode = audioManager?.mode
        if (audioMode == AudioManager.MODE_IN_CALL || audioMode == AudioManager.MODE_IN_COMMUNICATION) {
            return true
        }
        val hasPhoneState = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPhoneState) {
            try {
                val tm = appContext.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                @Suppress("DEPRECATION")
                if (tm?.callState == TelephonyManager.CALL_STATE_OFFHOOK ||
                    tm?.callState == TelephonyManager.CALL_STATE_RINGING
                ) {
                    return true
                }
            } catch (_: SecurityException) {
            }
        }
        return false
    }

    fun readTelemetry(): DeviceTelemetry {
        val batteryIntent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val percent = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0

        val am = audioManager
        val vol = am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
        val maxVol = am?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15

        return DeviceTelemetry(
            batteryPercent = percent,
            isCharging = charging,
            batteryTempC = tempTenths / 10f,
            deviceModel = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            isOnline = isNetworkOnline(),
            isCellularCallActive = isCellularCallActive(),
            mediaVolume = vol,
            mediaVolumeMax = maxVol,
            flashlightAvailable = findFlashCameraId() != null,
            flashlightOn = torchEnabled
        )
    }

    private fun findFlashCameraId(): String? {
        val cm = cameraManager ?: return null
        return try {
            cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) {
            null
        }
    }

    fun setFlashlight(turnOn: Boolean): Result<Boolean> {
        val cm = cameraManager ?: return Result.failure(IllegalStateException("Camera service unavailable."))
        val cameraId = findFlashCameraId()
            ?: return Result.failure(IllegalStateException("No hardware flashlight found on this device."))
        return try {
            cm.setTorchMode(cameraId, turnOn)
            torchEnabled = turnOn
            Result.success(turnOn)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun adjustMediaVolume(delta: Int): Int {
        val am = audioManager ?: return 0
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = (current + delta).coerceIn(0, max)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
        return target
    }

    fun setMediaVolume(level: Int): Int {
        val am = audioManager ?: return 0
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = level.coerceIn(0, max)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        return target
    }

    fun dispatchMediaKey(keyCode: Int): Boolean {
        val am = audioManager ?: return false
        return try {
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openDisplayBrightnessSettings(): Boolean = try {
        val intent = Intent(Settings.ACTION_DISPLAY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }

    fun openCalculator(): Boolean {
        val appCalc = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_CALCULATOR)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            appContext.startActivity(appCalc)
            true
        } catch (_: Exception) {
            val fallbackPackages = listOf(
                "com.google.android.calculator",
                "com.android.calculator2",
                "com.sec.android.app.popupcalculator"
            )
            fallbackPackages.any { pkg -> openAppByPackage(pkg) }
        }
    }

    fun getInstalledLaunchableApps(): List<InstalledAppSummary> {
        val pm = appContext.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, 0)
        return resolved
            .map { info ->
                InstalledAppSummary(
                    label = info.loadLabel(pm).toString(),
                    packageName = info.activityInfo.packageName
                )
            }
            .filter { it.packageName != appContext.packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun openAppByQuery(nameQuery: String): String? {
        val lower = nameQuery.lowercase().trim()
        val match = getInstalledLaunchableApps().firstOrNull {
            it.label.lowercase().contains(lower) || it.packageName.lowercase().contains(lower)
        } ?: return null
        return if (openAppByPackage(match.packageName)) match.label else null
    }

    fun openAppByPackage(packageName: String): Boolean {
        return try {
            val launch = appContext.packageManager.getLaunchIntentForPackage(packageName) ?: return false
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(launch)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openDialer(phoneNumber: String = ""): Boolean {
        return try {
            val uri = if (phoneNumber.isBlank()) Uri.parse("tel:") else Uri.parse("tel:${Uri.encode(phoneNumber)}")
            val intent = Intent(Intent.ACTION_DIAL, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun initiatePhoneCall(phoneNumber: String): String {
        val cleaned = phoneNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (cleaned.isBlank()) {
            openDialer("")
            return "Opened the Android phone dialer (works independently of mobile data)."
        }
        val hasCallPerm = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        return if (hasCallPerm) {
            try {
                val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(cleaned)}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(intent)
                "Initiating cellular call to $cleaned via Android Telecom (does not depend on mobile data)."
            } catch (_: Exception) {
                openDialer(cleaned)
                "Opened dialer with $cleaned ready to call."
            }
        } else {
            openDialer(cleaned)
            "Opened phone dialer with $cleaned (grant Phone permission in Permission Center for direct one-tap calling)."
        }
    }

    fun composeSmsMessage(recipient: String = "", body: String = ""): Boolean {
        return try {
            val uri = Uri.parse("smsto:${Uri.encode(recipient)}")
            val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                if (body.isNotBlank()) putExtra("sms_body", body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openAppDetailsSettings(): Boolean = try {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", appContext.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }

    fun openAccessibilitySettings(): Boolean = try {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }

    fun openNotificationSettings(): Boolean = try {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, appContext.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
        true
    } catch (_: Exception) {
        openAppDetailsSettings()
    }

    fun openBatteryOptimizationSettings(): Boolean = try {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
        true
    } catch (_: Exception) {
        openAppDetailsSettings()
    }

    fun currentDateTimeSummary(): String {
        val now = Date()
        val dateStr = DateFormat.getDateInstance(DateFormat.FULL).format(now)
        val timeStr = DateFormat.getTimeInstance(DateFormat.SHORT).format(now)
        return "Current time is $timeStr on $dateStr."
    }

    fun tryHandleLocalDeviceCommand(
        rawPrompt: String,
        accessibilityNavigate: (String) -> Boolean
    ): LocalCommandExecutionResult {
        val lower = rawPrompt.lowercase().trim()

        return when {
            lower.contains("flashlight on") || lower.contains("turn on flashlight") || lower.contains("torch on") -> {
                val res = setFlashlight(true)
                LocalCommandExecutionResult(
                    true,
                    res.fold(
                        onSuccess = { "Flashlight turned ON." },
                        onFailure = { "Could not turn on flashlight: ${it.localizedMessage}" }
                    )
                )
            }

            lower.contains("flashlight off") || lower.contains("turn off flashlight") || lower.contains("torch off") -> {
                val res = setFlashlight(false)
                LocalCommandExecutionResult(
                    true,
                    res.fold(
                        onSuccess = { "Flashlight turned OFF." },
                        onFailure = { "Could not turn off flashlight: ${it.localizedMessage}" }
                    )
                )
            }

            lower.contains("volume up") || lower.contains("increase volume") -> {
                val newVol = adjustMediaVolume(2)
                LocalCommandExecutionResult(true, "Media volume increased to $newVol.")
            }

            lower.contains("volume down") || lower.contains("decrease volume") || lower.contains("lower volume") -> {
                val newVol = adjustMediaVolume(-2)
                LocalCommandExecutionResult(true, "Media volume decreased to $newVol.")
            }

            lower.contains("brightness") -> {
                openDisplayBrightnessSettings()
                LocalCommandExecutionResult(
                    true,
                    "Opened Android Display & Brightness settings (Android restricts ordinary apps from silently overriding system brightness without WRITE_SETTINGS)."
                )
            }

            lower.contains("battery") -> {
                val t = readTelemetry()
                val chargeLabel = if (t.isCharging) "Charging" else "Not charging"
                LocalCommandExecutionResult(
                    true,
                    "Battery level is ${t.batteryPercent}% ($chargeLabel, ${t.batteryTempC}°C)."
                )
            }

            lower.contains("device info") || lower.contains("phone info") -> {
                val t = readTelemetry()
                LocalCommandExecutionResult(
                    true,
                    "Device: ${t.deviceModel}\nOS: ${t.androidVersion}\nNetwork: ${if (t.isOnline) "Online" else "Offline"}\nCellular Call Active: ${if (t.isCellularCallActive) "Yes (independent of mobile data)" else "No"}"
                )
            }

            lower == "time" || lower.contains("what time") || lower.contains("current time") || lower.contains("what is the date") || lower.contains("today's date") -> {
                LocalCommandExecutionResult(true, currentDateTimeSummary())
            }

            lower.contains("open calculator") || lower == "calculator" -> {
                val ok = openCalculator()
                LocalCommandExecutionResult(
                    true,
                    if (ok) "Opened Calculator." else "Calculator app not found on this device."
                )
            }

            lower.contains("pause music") || lower.contains("play music") || lower.contains("play pause") -> {
                val ok = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                LocalCommandExecutionResult(true, if (ok) "Toggled media playback." else "Could not dispatch media key.")
            }

            lower.contains("next track") || lower.contains("next song") -> {
                val ok = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
                LocalCommandExecutionResult(true, if (ok) "Skipped to next media track." else "Could not skip track.")
            }

            lower.startsWith("call ") || lower.startsWith("dial ") -> {
                val target = rawPrompt.substringAfter(" ").trim()
                val digits = target.filter { it.isDigit() || it == '+' }
                val msg = if (digits.length >= 3) initiatePhoneCall(digits) else {
                    openDialer("")
                    "Opened phone dialer for \"$target\". Select your contact to place the cellular call."
                }
                LocalCommandExecutionResult(true, msg)
            }

            lower.startsWith("send message") || lower.startsWith("compose message") || lower.startsWith("text ") -> {
                val opened = composeSmsMessage("", rawPrompt.substringAfter("message").trim())
                LocalCommandExecutionResult(
                    true,
                    if (opened) "Opened your messaging composer with draft text for your approval before sending."
                    else "No SMS composer app found on this device."
                )
            }

            lower.startsWith("open ") -> {
                val appTarget = rawPrompt.substringAfter("open ").trim()
                val launched = openAppByQuery(appTarget)
                if (launched != null) {
                    LocalCommandExecutionResult(true, "Opened $launched.")
                } else {
                    LocalCommandExecutionResult(false)
                }
            }

            lower == "go back" || lower == "navigate back" || lower == "go home" || lower == "scroll down" || lower == "scroll up" -> {
                val ok = accessibilityNavigate(lower)
                LocalCommandExecutionResult(
                    handled = true,
                    replyText = if (ok) "Executed screen navigation action: $lower."
                    else "Screen automation requires enabling Touch AI Screen Automation in Android Accessibility Settings.",
                    requiresAccessibility = !ok
                )
            }

            else -> LocalCommandExecutionResult(false)
        }
    }
}
