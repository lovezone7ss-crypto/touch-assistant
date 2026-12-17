package com.example.device

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CameraPrivacyStatus(
    val isCameraActive: Boolean = false,
    val activeReason: String = "Off by default (Camera Privacy Lock active)",
    val lastStoppedAt: Long = 0L
)

object CameraPrivacyMonitor {
    private val _status = MutableStateFlow(CameraPrivacyStatus())
    val status: StateFlow<CameraPrivacyStatus> = _status.asStateFlow()

    fun markCameraStarted(reason: String = "Visible CameraX photo task") {
        _status.value = _status.value.copy(
            isCameraActive = true,
            activeReason = reason
        )
    }

    fun markCameraStopped(reason: String = "Camera session stopped") {
        _status.value = CameraPrivacyStatus(
            isCameraActive = false,
            activeReason = reason,
            lastStoppedAt = System.currentTimeMillis()
        )
    }
}
