package com.example.ai

import android.app.ActivityManager
import android.content.Context
import android.os.StatFs
import java.io.File

data class LocalModelAvailability(
    val freeStorageMb: Long,
    val totalRamMb: Long,
    val installedModelFileName: String?,
    val installedModelSizeMb: Long,
    val meetsMinimumHardware: Boolean,
    val modelEnabledByUser: Boolean,
    val honestStatusMessage: String
) {
    val isReadyForInference: Boolean
        get() = installedModelFileName != null && modelEnabledByUser && meetsMinimumHardware
}

class LocalModelManager(private val context: Context) {

    private val modelDir: File
        get() = File(context.filesDir, "local_models")

    fun inspectAvailability(userEnabled: Boolean): LocalModelAvailability {
        val freeMb = readFreeStorageMb()
        val ramMb = readTotalRamMb()
        val meetsHardware = freeMb >= 1024L && ramMb >= 3072L

        val dir = modelDir
        val installedFile = if (dir.exists() && dir.isDirectory) {
            dir.listFiles()?.firstOrNull { file ->
                file.isFile && (
                    file.name.endsWith(".gguf", ignoreCase = true) ||
                        file.name.endsWith(".tflite", ignoreCase = true) ||
                        file.name.endsWith(".task", ignoreCase = true)
                    ) && file.length() > 0L
            }
        } else null

        val sizeMb = if (installedFile != null) (installedFile.length() / (1024L * 1024L)).coerceAtLeast(1L) else 0L

        val message = when {
            installedFile == null ->
                "No optional on-device LLM model file is installed. Calculator, Date/Time, Device Control, Saved Books, and Memory Center operate 100% offline. General AI conversations require an active cloud provider or an imported compatible local model pack."
            !meetsHardware ->
                "Model pack '${installedFile.name}' found, but device free storage (${freeMb} MB) or RAM (${ramMb} MB) is below safe minimum (1024 MB free / 3072 MB RAM)."
            !userEnabled ->
                "Local model '${installedFile.name}' (${sizeMb} MB) is installed on device and currently disabled."
            else ->
                "Local model '${installedFile.name}' (${sizeMb} MB) is installed and ready, though lightweight on-device runtime depends on compatible runtime bindings."
        }

        return LocalModelAvailability(
            freeStorageMb = freeMb,
            totalRamMb = ramMb,
            installedModelFileName = installedFile?.name,
            installedModelSizeMb = sizeMb,
            meetsMinimumHardware = meetsHardware,
            modelEnabledByUser = userEnabled,
            honestStatusMessage = message
        )
    }

    fun removeInstalledModels(): Boolean {
        val dir = modelDir
        if (!dir.exists()) return true
        return dir.deleteRecursively()
    }

    private fun readFreeStorageMb(): Long = try {
        val stat = StatFs(context.filesDir.absolutePath)
        (stat.availableBlocksLong * stat.blockSizeLong) / (1024L * 1024L)
    } catch (_: Exception) {
        0L
    }

    private fun readTotalRamMb(): Long = try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        info.totalMem / (1024L * 1024L)
    } catch (_: Exception) {
        0L
    }
}
