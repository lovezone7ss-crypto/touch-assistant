package com.example.security

import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.ContextCompat
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

sealed interface CommandPolicyResult {
    data object Allowed : CommandPolicyResult
    data class BlockedDestructive(val reason: String, val protectedCategory: String) : CommandPolicyResult
    data class BlockedLockScreen(val reason: String) : CommandPolicyResult
    data class RequiresConfirmation(val reason: String) : CommandPolicyResult
}

object SecurityPolicyEngine {

    private val DESTRUCTIVE_VERBS = listOf(
        "delete", "remove", "erase", "wipe", "destroy", "purge", "clear all",
        "clear storage", "clear data", "clean up", "cleanup",
        "format", "factory reset", "reset phone", "uninstall", "shred",
        "মুছে ফেল", "ডিলিট", "সাফ কর", "রিসেট", "डिलीट", "हटाओ", "मिटाओ", "امسح", "احذف", "حذف", "eliminar", "borrar"
    )

    private val PROTECTED_TARGETS = mapOf(
        "photo" to "Gallery Photos",
        "photos" to "Gallery Photos",
        "gallery" to "Gallery Photos",
        "image" to "Gallery Photos",
        "video" to "Videos",
        "videos" to "Videos",
        "audio" to "Audio Recordings",
        "recording" to "Audio Recordings",
        "document" to "Documents",
        "documents" to "Documents",
        "pdf" to "PDF Files",
        "download" to "Downloads",
        "downloads" to "Downloads",
        "sd card" to "SD Card Storage",
        "sdcard" to "SD Card Storage",
        "file" to "Personal Files",
        "files" to "Personal Files",
        "folder" to "Personal Folders",
        "whatsapp" to "WhatsApp Messages",
        "imo" to "IMO Messages",
        "message" to "Messages",
        "messages" to "Messages",
        "chat" to "Chat Histories",
        "backup" to "Backups",
        "backups" to "Backups",
        "app data" to "Application Data",
        "application data" to "Application Data",
        "storage" to "User Storage",
        "cache" to "App Data",
        "system" to "Device System",
        "settings" to "System Settings",
        "phone" to "Device System",
        "device" to "Device System",
        "ছবি" to "Gallery Photos",
        "ফটো" to "Gallery Photos",
        "ফাইল" to "Personal Files",
        "মেসেজ" to "Messages",
        "ফ্যাক্টরি" to "Device System",
        "फोटो" to "Gallery Photos",
        "फ़ाइल" to "Personal Files",
        "संदेश" to "Messages",
        "رسائل" to "Messages",
        "ملفات" to "Personal Files",
        "fotos" to "Gallery Photos",
        "archivos" to "Personal Files"
    )

    private val LOCK_SCREEN_SAFE_KEYWORDS = listOf(
        "time", "date", "day", "battery", "flashlight", "torch", "light",
        "calculate", "calculator", "weather", "what is", "who is", "explain",
        "status",
        "সময়", "তারিখ", "ব্যাটারি", "টর্চ", "ফ্ল্যাশলাইট",
        "समय", "बैटरी", "टॉर्च", "الوقت", "البطارية", "hora", "batería", "linterna"
    )

    private val SENSITIVE_LOCK_KEYWORDS = listOf(
        "memory", "history", "message", "whatsapp", "imo", "photo", "gallery",
        "call", "dial", "file", "open ", "account", "sign out", "export", "automation",
        "notification", "what did i miss", "briefing", "contact", "share", "planner", "task", "book"
    )

    fun isDeviceLocked(context: Context): Boolean {
        val kg = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
        return kg.isKeyguardLocked
    }

    fun evaluateCommand(
        rawCommand: String,
        isDeviceCurrentlyLocked: Boolean,
        allowLockScreenSafeCommands: Boolean = true
    ): CommandPolicyResult {
        val lower = rawCommand.lowercase().trim()

        // 1. Non-Destructive Data Protection Policy (hard enforcement at command-execution layer)
        if (lower.contains("factory reset") || lower.contains("wipe device") ||
            lower.contains("clear app data") || lower.contains("reset phone") ||
            lower.contains("ফ্যাক্টরি রিসেট")
        ) {
            return CommandPolicyResult.BlockedDestructive(
                reason = "Blocked by Non-Destructive Data Protection: system wipes and app-data clearing are permanently prohibited.",
                protectedCategory = "Device & App Data"
            )
        }

        val hasDestructiveVerb = DESTRUCTIVE_VERBS.any { verb ->
            Regex("\\b${Regex.escape(verb)}\\b").containsMatchIn(lower) || lower.contains(verb)
        }
        if (hasDestructiveVerb) {
            val matchedTarget = PROTECTED_TARGETS.entries.firstOrNull { (k, _) ->
                lower.contains(k)
            }
            if (matchedTarget != null) {
                return CommandPolicyResult.BlockedDestructive(
                    reason = "Blocked by Non-Destructive Data Protection: Touch AI cannot delete, wipe, or destroy ${matchedTarget.value}. You can open or inspect them manually.",
                    protectedCategory = matchedTarget.value
                )
            }
        }

        // 2. Lock Screen Security Gate
        if (isDeviceCurrentlyLocked) {
            if (!allowLockScreenSafeCommands) {
                return CommandPolicyResult.BlockedLockScreen(
                    reason = "Lock-screen assistance is turned OFF in settings. Unlock the device with biometrics or device credentials to continue."
                )
            }
            val requestsSensitive = SENSITIVE_LOCK_KEYWORDS.any { lower.contains(it) }
            val isExplicitSafe = LOCK_SCREEN_SAFE_KEYWORDS.any { lower.contains(it) }
            if (requestsSensitive || !isExplicitSafe) {
                return CommandPolicyResult.BlockedLockScreen(
                    reason = "Lock-screen security active: unlock the device with biometrics or device credentials to access personal data, notifications, messages, or protected apps."
                )
            }
        }

        // 3. Security/Permission Dialog Auto-Approval Prevention
        if ((lower.contains("auto") || lower.contains("automatically")) &&
            (lower.contains("allow permission") || lower.contains("approve permission") || lower.contains("grant permission"))
        ) {
            return CommandPolicyResult.BlockedDestructive(
                reason = "Security policy blocks automatic permission dialog approval. Permissions must be granted explicitly by you.",
                protectedCategory = "Android Security Dialogs"
            )
        }

        return CommandPolicyResult.Allowed
    }

    fun isAutomationTargetProtected(nodeTextOrDescription: String): Boolean {
        val lower = nodeTextOrDescription.lowercase()
        val forbiddenLabels = listOf(
            "while using the app", "only this time", "allow all", "grant", "delete",
            "erase", "factory reset", "clear data", "clear storage", "uninstall",
            "confirm payment", "pay now", "purchase"
        )
        return forbiddenLabels.any { lower.contains(it) }
    }

    fun canAuthenticateWithBiometricsOrDeviceCredential(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val kg = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            return kg?.isDeviceSecure == true
        }
        val bm = context.getSystemService(Context.BIOMETRIC_SERVICE) as? BiometricManager ?: return false
        val authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            @Suppress("DEPRECATION")
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        }
        return bm.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun authenticateUser(
        context: Context,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onError("BiometricPrompt requires Android 9+.")
            return
        }
        try {
            val executor = ContextCompat.getMainExecutor(context)
            val builder = BiometricPrompt.Builder(context)
                .setTitle(title)
                .setSubtitle(subtitle)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
            } else {
                @Suppress("DEPRECATION")
                builder.setDeviceCredentialAllowed(true)
            }
            val prompt = builder.build()
            prompt.authenticate(
                CancellationSignal(),
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onError(errString?.toString() ?: "Authentication cancelled")
                    }

                    override fun onAuthenticationFailed() {
                        onError("Verification did not match. Try again.")
                    }
                }
            )
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Biometric authentication unavailable")
        }
    }
}

object KeystoreCrypto {
    private const val KEY_ALIAS = "TouchAiSecretKey"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    @Volatile
    private var testSecretKeyOverride: SecretKey? = null

    @androidx.annotation.VisibleForTesting
    internal fun setTestSecretKeyForUnitTests(key: SecretKey?) {
        testSecretKeyOverride = key
    }

    private fun getOrCreateKey(): SecretKey {
        testSecretKeyOverride?.let { return it }
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun encrypt(plainText: String): String {
        if (plainText.isBlank()) return ""
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + encrypted.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
            Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (_: Exception) {
            ""
        }
    }

    fun decrypt(cipherText: String): String {
        if (cipherText.isBlank()) return ""
        return try {
            val combined = Base64.decode(cipherText, Base64.NO_WRAP)
            if (combined.size <= 12) return ""
            val iv = combined.copyOfRange(0, 12)
            val encrypted = combined.copyOfRange(12, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }
}
