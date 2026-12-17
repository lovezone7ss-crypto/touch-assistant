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
import android.provider.ContactsContract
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

data class ContactLookupMatch(
    val displayName: String,
    val phoneNumber: String
)

data class BrightnessControlResult(
    val appliedDirectly: Boolean,
    val openedSettings: Boolean,
    val currentPercent: Int?,
    val message: String
)

enum class PendingDeviceActionType {
    CALL_NUMBER,
    COMPOSE_MESSAGE,
    SHARE_TEXT
}

data class PendingDeviceConfirmation(
    val actionType: PendingDeviceActionType,
    val targetNameOrRecipient: String,
    val payloadText: String,
    val summaryTitle: String,
    val reason: String
)

data class LocalCommandExecutionResult(
    val handled: Boolean,
    val replyText: String = "",
    val requiresAccessibility: Boolean = false,
    val pendingConfirmation: PendingDeviceConfirmation? = null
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

    fun hasMicrophonePermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    fun hasCallPhonePermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun hasPostNotificationsPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun hasOverlayPermission(): Boolean = try {
        Settings.canDrawOverlays(appContext)
    } catch (_: Exception) {
        false
    }

    fun hasWriteSettingsPermission(): Boolean = try {
        Settings.System.canWrite(appContext)
    } catch (_: Exception) {
        false
    }

    fun hasNotificationListenerPermission(): Boolean {
        return try {
            val enabled = Settings.Secure.getString(
                appContext.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            enabled.split(":").any { component ->
                component.contains(appContext.packageName, ignoreCase = true)
            }
        } catch (_: Exception) {
            false
        }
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

    fun setMediaVolumePercent(percent: Int): Int {
        val am = audioManager ?: return 0
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = ((percent.coerceIn(0, 100) / 100f) * max).toInt().coerceIn(0, max)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
        return target
    }

    fun muteMediaVolume(): Int = setMediaVolume(0)

    fun readScreenBrightnessPercent(): Int? {
        return try {
            val raw = Settings.System.getInt(appContext.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
            ((raw.coerceIn(0, 255) / 255f) * 100).toInt()
        } catch (_: Exception) {
            null
        }
    }

    fun adjustScreenBrightness(valueOrDelta: Int, isAbsolutePercent: Boolean): BrightnessControlResult {
        val currentRaw = try {
            Settings.System.getInt(appContext.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        } catch (_: Exception) {
            128
        }
        if (hasWriteSettingsPermission()) {
            return try {
                val targetRaw = if (isAbsolutePercent) {
                    ((valueOrDelta.coerceIn(5, 100) / 100f) * 255f).toInt().coerceIn(10, 255)
                } else {
                    (currentRaw + valueOrDelta).coerceIn(10, 255)
                }
                Settings.System.putInt(
                    appContext.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
                Settings.System.putInt(
                    appContext.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS,
                    targetRaw
                )
                val pct = ((targetRaw / 255f) * 100).toInt()
                BrightnessControlResult(
                    appliedDirectly = true,
                    openedSettings = false,
                    currentPercent = pct,
                    message = "Screen brightness set to $pct%."
                )
            } catch (e: Exception) {
                val opened = openDisplayBrightnessSettings()
                BrightnessControlResult(
                    appliedDirectly = false,
                    openedSettings = opened,
                    currentPercent = readScreenBrightnessPercent(),
                    message = "Could not modify system brightness (${e.localizedMessage}). Opened Display & Brightness settings instead."
                )
            }
        }
        val opened = openDisplayBrightnessSettings()
        return BrightnessControlResult(
            appliedDirectly = false,
            openedSettings = opened,
            currentPercent = readScreenBrightnessPercent(),
            message = if (opened) {
                "Opened Android Display & Brightness settings. Direct brightness changes require granting 'Modify system settings' (WRITE_SETTINGS)."
            } else {
                "Direct brightness control requires 'Modify system settings' permission, and Display Settings could not be opened on this device."
            }
        )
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

    fun openWriteSettingsPermission(): Boolean = try {
        val intent = Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${appContext.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
        true
    } catch (_: Exception) {
        openDisplayBrightnessSettings()
    }

    fun openOverlayPermissionSettings(): Boolean = try {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${appContext.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
        true
    } catch (_: Exception) {
        openAppDetailsSettings()
    }

    fun openNotificationListenerSettings(): Boolean = try {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
        true
    } catch (_: Exception) {
        openNotificationSettings()
    }

    fun openCalculator(): Boolean {
        val appCalc = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_CALCULATOR)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            if (appCalc.resolveActivity(appContext.packageManager) != null) {
                appContext.startActivity(appCalc)
                true
            } else {
                val fallbackPackages = listOf(
                    "com.google.android.calculator",
                    "com.android.calculator2",
                    "com.sec.android.app.popupcalculator"
                )
                fallbackPackages.any { pkg -> openAppByPackage(pkg) }
            }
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
        if (lower.isBlank()) return null
        val apps = getInstalledLaunchableApps()
        val exact = apps.firstOrNull {
            it.label.equals(lower, ignoreCase = true) || it.packageName.equals(lower, ignoreCase = true)
        }
        val match = exact ?: apps.firstOrNull {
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

    fun lookupContactPhone(query: String): List<ContactLookupMatch> {
        val clean = query.trim()
        if (clean.isBlank() || !hasContactsPermission()) return emptyList()
        val matches = mutableListOf<ContactLookupMatch>()
        return try {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            appContext.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                arrayOf("%$clean%"),
                null
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext() && matches.size < 5) {
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val num = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                    if (name.isNotBlank() && num.isNotBlank()) {
                        matches.add(ContactLookupMatch(displayName = name, phoneNumber = num))
                    }
                }
            }
            matches
        } catch (_: Exception) {
            emptyList()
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
            val opened = openDialer("")
            return if (opened) {
                "Opened the Android phone dialer (works independently of mobile data)."
            } else {
                "Could not open a phone dialer app on this device."
            }
        }
        return if (hasCallPhonePermission()) {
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
            val opened = openDialer(cleaned)
            if (opened) {
                "Opened phone dialer with $cleaned (grant Phone permission in Permission Center for direct one-tap calling)."
            } else {
                "No phone dialer available on this device to dial $cleaned."
            }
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

    fun shareTextContent(text: String): Boolean {
        val clean = text.trim()
        if (clean.isBlank()) return false
        return try {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, clean)
            }
            val chooser = Intent.createChooser(send, "Share with Touch AI").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(chooser)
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

        // Calculator check before generic "open ..."
        val wantsCalculator = lower.contains("calculator") ||
            lower.contains("ক্যালকুলেটর") ||
            lower.contains("कैलकुलेटर") ||
            lower.contains("الآلة الحاسبة") ||
            lower.contains("calculadora")
        if (wantsCalculator && !lower.startsWith("calculate ")) {
            val ok = openCalculator()
            return LocalCommandExecutionResult(
                true,
                if (ok) "Opened Calculator." else "Calculator app not found on this device."
            )
        }

        // Flashlight ON (EN, BN, HI, AR, ES)
        val wantsTorchOn = (
            (lower.contains("flashlight") || lower.contains("torch") || lower.contains("টর্চ") ||
                lower.contains("ফ্ল্যাশলাইট") || lower.contains("टॉर्च") || lower.contains("फ्लैशलाइट") ||
                lower.contains("الكشاف") || lower.contains("linterna")) &&
                (lower.contains(" on") || lower.contains("turn on") || lower.contains("enable") ||
                    lower.contains("চালু") || lower.contains("অন") || lower.contains("জ্বালা") ||
                    lower.contains("चालू") || lower.contains("जलाओ") ||
                    lower.contains("تشغيل") || lower.contains("افتح") ||
                    lower.contains("encender") || lower.contains("prender"))
            ) || lower == "flashlight on" || lower == "torch on"
        if (wantsTorchOn) {
            val res = setFlashlight(true)
            return LocalCommandExecutionResult(
                true,
                res.fold(
                    onSuccess = { "Flashlight turned ON." },
                    onFailure = { "Could not turn on flashlight: ${it.localizedMessage}" }
                )
            )
        }

        // Flashlight OFF (EN, BN, HI, AR, ES)
        val wantsTorchOff = (
            (lower.contains("flashlight") || lower.contains("torch") || lower.contains("টর্চ") ||
                lower.contains("ফ্ল্যাশলাইট") || lower.contains("टॉर्च") || lower.contains("फ्लैशलाइट") ||
                lower.contains("الكشاف") || lower.contains("linterna")) &&
                (lower.contains(" off") || lower.contains("turn off") || lower.contains("disable") ||
                    lower.contains("বন্ধ") || lower.contains("অফ") || lower.contains("নিভা") ||
                    lower.contains("बंद") ||
                    lower.contains("اطفاء") || lower.contains("اغلق") ||
                    lower.contains("apagar"))
            ) || lower == "flashlight off" || lower == "torch off"
        if (wantsTorchOff) {
            val res = setFlashlight(false)
            return LocalCommandExecutionResult(
                true,
                res.fold(
                    onSuccess = { "Flashlight turned OFF." },
                    onFailure = { "Could not turn off flashlight: ${it.localizedMessage}" }
                )
            )
        }

        // Volume controls (EN, BN, HI, AR, ES)
        val mentionsVolume = lower.contains("volume") || lower.contains("ভলিউম") ||
            lower.contains("आवाज़") || lower.contains("वॉल्यूम") ||
            lower.contains("الصوت") || lower.contains("volumen")
        if (lower.contains("mute volume") || lower == "mute" || lower.contains("মিউট")) {
            muteMediaVolume()
            return LocalCommandExecutionResult(true, "Media volume muted (0).")
        }
        val volPctMatch = if (mentionsVolume) Regex("(\\d{1,3})\\s*%").find(lower) else null
        if (volPctMatch != null) {
            val pct = (volPctMatch.groupValues[1].toIntOrNull() ?: 50).coerceIn(0, 100)
            setMediaVolumePercent(pct)
            return LocalCommandExecutionResult(true, "Media volume set to $pct%.")
        }
        if (mentionsVolume && (lower.contains("up") || lower.contains("increase") || lower.contains("higher") ||
                lower.contains("বাড়া") || lower.contains("बढ़ा") || lower.contains("رفع") || lower.contains("subir"))
        ) {
            val newVol = adjustMediaVolume(2)
            return LocalCommandExecutionResult(true, "Media volume increased to $newVol.")
        }
        if (mentionsVolume && (lower.contains("down") || lower.contains("decrease") || lower.contains("lower") ||
                lower.contains("কমা") || lower.contains("कम") || lower.contains("خفض") || lower.contains("bajar"))
        ) {
            val newVol = adjustMediaVolume(-2)
            return LocalCommandExecutionResult(true, "Media volume decreased to $newVol.")
        }

        // Brightness controls (EN, BN, HI, AR, ES)
        if (lower.contains("brightness") || lower.contains("ব্রাইটনেস") || lower.contains("উজ্জ্বলতা") ||
            lower.contains("चमक") || lower.contains("ब्राइटनेस") || lower.contains("السطوع") || lower.contains("brillo")
        ) {
            val pctMatch = Regex("(\\d{1,3})\\s*%").find(lower)
            val result = when {
                pctMatch != null -> {
                    val pct = pctMatch.groupValues[1].toIntOrNull() ?: 50
                    adjustScreenBrightness(pct, isAbsolutePercent = true)
                }
                lower.contains("up") || lower.contains("increase") || lower.contains("higher") ||
                    lower.contains("বাড়া") || lower.contains("बढ़ा") || lower.contains("subir") ->
                    adjustScreenBrightness(40, isAbsolutePercent = false)
                lower.contains("down") || lower.contains("decrease") || lower.contains("lower") ||
                    lower.contains("dim") || lower.contains("কমা") || lower.contains("कम") || lower.contains("bajar") ->
                    adjustScreenBrightness(-40, isAbsolutePercent = false)
                else -> adjustScreenBrightness(0, isAbsolutePercent = false)
            }
            return LocalCommandExecutionResult(true, result.message)
        }

        // Battery telemetry (EN, BN, HI, AR, ES)
        if (lower.contains("battery") || lower.contains("ব্যাটারি") || lower.contains("बैटरी") ||
            lower.contains("البطارية") || lower.contains("batería") || lower.contains("bateria")
        ) {
            val t = readTelemetry()
            val chargeLabel = if (t.isCharging) "Charging" else "Not charging"
            return LocalCommandExecutionResult(
                true,
                "Battery level is ${t.batteryPercent}% ($chargeLabel, ${t.batteryTempC}°C)."
            )
        }

        // Device info
        if (lower.contains("device info") || lower.contains("phone info")) {
            val t = readTelemetry()
            return LocalCommandExecutionResult(
                true,
                "Device: ${t.deviceModel}\nOS: ${t.androidVersion}\nNetwork: ${if (t.isOnline) "Online" else "Offline"}\nCellular Call Active: ${if (t.isCellularCallActive) "Yes (independent of mobile data)" else "No"}"
            )
        }

        // Time and Date (EN, BN, HI, AR, ES)
        if (lower == "time" || lower.contains("what time") || lower.contains("current time") ||
            lower.contains("what is the date") || lower.contains("today's date") ||
            lower.contains("কয়টা বাজে") || lower.contains("সময়") || lower.contains("তারিখ") ||
            lower.contains("क्या समय") || lower.contains("आज की तारीख") ||
            lower.contains("كم الساعة") || lower.contains("ما التاريخ") ||
            lower.contains("qué hora") || lower.contains("fecha de hoy")
        ) {
            return LocalCommandExecutionResult(true, currentDateTimeSummary())
        }

        // Media Playback controls
        if (lower.contains("pause music") || lower.contains("play music") || lower.contains("play pause") ||
            lower.contains("resume music")
        ) {
            val ok = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            return LocalCommandExecutionResult(true, if (ok) "Toggled media playback." else "Could not dispatch media key.")
        }
        if (lower.contains("next track") || lower.contains("next song") || lower.contains("skip song")) {
            val ok = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            return LocalCommandExecutionResult(true, if (ok) "Skipped to next media track." else "Could not skip track.")
        }
        if (lower.contains("previous track") || lower.contains("previous song")) {
            val ok = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            return LocalCommandExecutionResult(true, if (ok) "Returned to previous media track." else "Could not dispatch media key.")
        }
        if (lower.contains("stop music") || lower.contains("stop media")) {
            val ok = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_STOP)
            return LocalCommandExecutionResult(true, if (ok) "Stopped media playback." else "Could not stop media playback.")
        }

        // Accessibility navigation / scroll / tap (EN, BN, HI, AR, ES)
        val mappedNavCommand = when {
            lower == "go back" || lower == "navigate back" || lower == "পছনে যাও" || lower == "वापस जाओ" || lower == "volver" -> "go back"
            lower == "go home" || lower == "হোমে যাও" || lower == "होम जाओ" || lower == "ir al inicio" -> "go home"
            lower == "scroll down" || lower.contains("নিচে স্ক্রল") || lower.contains("नीचे स्क्रॉल") ||
                lower.contains("مرر لأسفل") || lower.contains("desplazar abajo") -> "scroll down"
            lower == "scroll up" || lower.contains("উপরে স্ক্রল") || lower.contains("ऊपर स्क्रॉल") ||
                lower.contains("مرر لأعلى") || lower.contains("desplazar arriba") -> "scroll up"
            lower.startsWith("tap ") -> rawPrompt.trim()
            else -> null
        }
        if (mappedNavCommand != null) {
            val ok = accessibilityNavigate(mappedNavCommand)
            return LocalCommandExecutionResult(
                handled = true,
                replyText = if (ok) "Executed screen navigation action: $mappedNavCommand."
                else "Screen automation is inactive or target unavailable. Enable Touch AI Screen Automation in Automation Settings.",
                requiresAccessibility = !ok
            )
        }

        // Confirmation-gated Call / Dial
        if (lower.startsWith("call ") || lower.startsWith("dial ") ||
            lower.startsWith("কল কর") || lower.startsWith("कॉल करो") ||
            lower.startsWith("اتصل ب") || lower.startsWith("llamar a ")
        ) {
            val target = rawPrompt.substringAfter(" ").trim()
            val digits = target.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
            val resolvedMatch = if (digits.length < 3) lookupContactPhone(target).firstOrNull() else null
            val recipientNumber = when {
                digits.length >= 3 -> digits
                resolvedMatch != null -> resolvedMatch.phoneNumber
                else -> ""
            }
            val displayTarget = resolvedMatch?.let { "${it.displayName} (${it.phoneNumber})" } ?: target.ifBlank { "Phone Dialer" }
            val note = if (digits.length < 3 && resolvedMatch == null && !hasContactsPermission()) {
                "Contacts permission is not granted, so this will open the Android Dialer without reading contacts."
            } else {
                "Confirm before Touch AI opens the dialer / initiates this cellular call."
            }
            return LocalCommandExecutionResult(
                handled = true,
                replyText = "Call ready for $displayTarget. Confirm below to proceed.",
                pendingConfirmation = PendingDeviceConfirmation(
                    actionType = PendingDeviceActionType.CALL_NUMBER,
                    targetNameOrRecipient = recipientNumber.ifBlank { target },
                    payloadText = "",
                    summaryTitle = "Confirm Call Assistance",
                    reason = note
                )
            )
        }

        // Confirmation-gated Prepare / Compose / Send Message
        if (lower.startsWith("send message") || lower.startsWith("compose message") ||
            lower.startsWith("prepare a message") || lower.startsWith("prepare message") ||
            lower.startsWith("text ") || lower.contains("মেসেজ পাঠা") ||
            lower.contains("संदेश भेजो") || lower.contains("enviar mensaje") ||
            lower.contains("preparar mensaje")
        ) {
            val bodyDraft = rawPrompt
                .replace(Regex("^(send|compose|prepare( a)?)\\s+(sms\\s+)?message\\s*(to|for)?\\s*", RegexOption.IGNORE_CASE), "")
                .trim()
            return LocalCommandExecutionResult(
                handled = true,
                replyText = "Message draft prepared for your review. Touch AI will NEVER send messages automatically—confirm below to open your SMS composer.",
                pendingConfirmation = PendingDeviceConfirmation(
                    actionType = PendingDeviceActionType.COMPOSE_MESSAGE,
                    targetNameOrRecipient = "",
                    payloadText = bodyDraft,
                    summaryTitle = "Confirm Message Draft",
                    reason = "Review recipient and text before opening your Android messaging app."
                )
            )
        }

        // Confirmation-gated Share
        if (lower.startsWith("share ")) {
            val shareText = rawPrompt.substringAfter(" ").trim()
            if (shareText.isNotBlank()) {
                return LocalCommandExecutionResult(
                    handled = true,
                    replyText = "Share sheet prepared. Confirm below to share via Android.",
                    pendingConfirmation = PendingDeviceConfirmation(
                        actionType = PendingDeviceActionType.SHARE_TEXT,
                        targetNameOrRecipient = "Android Share Sheet",
                        payloadText = shareText,
                        summaryTitle = "Confirm Share Content",
                        reason = "Review the text below before sharing it to another app."
                    )
                )
            }
        }

        // Open Installed Application (EN, BN, HI, AR, ES)
        val openAppTarget = when {
            lower.startsWith("open ") -> rawPrompt.substringAfter("open ").trim()
            lower.startsWith("launch ") -> rawPrompt.substringAfter("launch ").trim()
            lower.startsWith("খোলো ") -> rawPrompt.substringAfter("খোলো ").trim()
            lower.startsWith("खोलो ") -> rawPrompt.substringAfter("खोलो ").trim()
            lower.startsWith("افتح ") -> rawPrompt.substringAfter("افتح ").trim()
            lower.startsWith("abrir ") -> rawPrompt.substringAfter("abrir ").trim()
            else -> null
        }
        if (!openAppTarget.isNullOrBlank()) {
            val cleanTarget = openAppTarget.trimEnd('.', '!', '?')
            val launched = openAppByQuery(cleanTarget)
            if (launched != null) {
                return LocalCommandExecutionResult(true, "Opened $launched.")
            }
            // If it looks like an explicit single-app launch request (no question mark, <= 3 words), report honestly
            if (!rawPrompt.contains("?") && cleanTarget.split(Regex("\\s+")).size <= 3) {
                return LocalCommandExecutionResult(
                    handled = true,
                    replyText = "Could not find an installed launchable app matching \"$cleanTarget\" on this device."
                )
            }
        }

        return LocalCommandExecutionResult(false)
    }
}
